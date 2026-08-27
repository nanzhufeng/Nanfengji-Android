package com.nanzhufeng.expensecapture.data.importexport

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.FileNotFoundException
import java.io.InputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine

data class OcrLineBox(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val height: Int = (bottom - top).coerceAtLeast(1)
    val centerY: Int = (top + bottom) / 2
}

data class OcrTextCandidate(
    val text: String,
    val spatialText: String,
    val lines: List<OcrLineBox>,
    val origin: OcrRecognitionEvidence = OcrRecognitionEvidence()
) {
    fun textVariants(): List<String> =
        listOf(text, spatialText)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
}

/** Keeps very tall dark ledger images within a bounded OCR pass budget. */
internal object LongScreenshotOcrPolicy {
    fun tilePreprocessKinds(isMostlyDark: Boolean): List<OcrPreprocessKind> =
        if (isMostlyDark) {
            listOf(
                OcrPreprocessKind.DARK_LEDGER_CROP,
                OcrPreprocessKind.DARK_HIGH_CONTRAST
            )
        } else {
            listOf(
                OcrPreprocessKind.SCALED,
                OcrPreprocessKind.HIGH_CONTRAST
            )
        }

    fun shouldRunDetailPass(sourceWidth: Int, isMostlyDark: Boolean): Boolean =
        sourceWidth >= 1600 && !isMostlyDark

    /** 明亮长截图中，商家与订单信息都很窄；全图分块会遗漏这两条关键证据。 */
    fun shouldRunFocusedOrderCrops(
        sourceWidth: Int,
        sourceHeight: Int,
        isMostlyDark: Boolean
    ): Boolean = sourceWidth >= 1600 && sourceHeight > 3200 && !isMostlyDark
}

object ImageTextRecognizer {
    private val promptRecognizerMutex = Mutex()
    private val promptRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    private data class OcrBitmapInput(
        val bitmap: Bitmap,
        val preprocessKind: OcrPreprocessKind,
        val segmentIndex: Int,
        val segmentCount: Int,
        val segmentTop: Int,
        val segmentBottom: Int,
        val sourceImageWidth: Int,
        val sourceImageHeight: Int,
        val sourceRect: OcrSourceRect
    ) {
        fun origin(recognizerKind: OcrRecognizerKind): OcrRecognitionEvidence =
            OcrRecognitionEvidence(
                recognizerKind = recognizerKind,
                preprocessKind = preprocessKind,
                segmentIndex = segmentIndex,
                segmentCount = segmentCount,
                segmentTop = segmentTop,
                segmentBottom = segmentBottom,
                sourceImageWidth = sourceImageWidth,
                sourceImageHeight = sourceImageHeight,
                sourceCropLeft = sourceRect.left,
                sourceCropTop = sourceRect.top,
                sourceCropRight = sourceRect.right,
                sourceCropBottom = sourceRect.bottom,
                inputImageWidth = bitmap.width,
                inputImageHeight = bitmap.height
            )
    }

    suspend fun recognizeFromUri(context: Context, uri: Uri): String {
        return mergeRecognizedLines(recognizeTextCandidatesFromUri(context, uri))
    }

    suspend fun recognizeTextCandidatesFromUri(context: Context, uri: Uri): List<String> {
        return recognizeOcrCandidatesFromUri(context, uri)
            .flatMap { it.textVariants() }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    suspend fun recognizeOcrCandidatesFromUri(
        context: Context,
        uri: Uri,
        fastScreenshotMode: Boolean = false,
        onPreliminaryCandidates: ((List<OcrTextCandidate>) -> Unit)? = null
    ): List<OcrTextCandidate> = recognizeOcrCandidatesFromInput(
        open = {
            context.contentResolver.openInputStream(uri)
                ?: throw FileNotFoundException("无法打开图片: $uri")
        },
        fastScreenshotMode = fastScreenshotMode,
        onPreliminaryCandidates = onPreliminaryCandidates
    )

    suspend fun recognizeOcrCandidatesFromInput(
        open: () -> InputStream,
        fastScreenshotMode: Boolean = false,
        onPreliminaryCandidates: ((List<OcrTextCandidate>) -> Unit)? = null
    ): List<OcrTextCandidate> {
        val sourceBounds = readBitmapBounds(open)
        val shouldRecognizeSourceImage = sourceBounds
            ?.let { (width, height) -> height <= 3200 && height <= width * 3 }
            ?: true
        val sourceBitmap = if (shouldRecognizeSourceImage) {
            runCatching { open().use(BitmapFactory::decodeStream) }.getOrNull()
        } else {
            null
        }
        val sourceImage = sourceBitmap?.let { InputImage.fromBitmap(it, 0) }
        val chineseRecognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        val latinRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val candidates = mutableListOf<OcrTextCandidate>()
            val errors = mutableListOf<Throwable>()

            suspend fun recognizeImage(image: InputImage, origin: OcrRecognitionEvidence) {
                runCatching { chineseRecognizer.processToOcrCandidate(image, origin.copy(recognizerKind = OcrRecognizerKind.CHINESE)) }
                    .onSuccess { candidate -> if (candidate.hasReadableText()) candidates += candidate }
                    .onFailure { errors += it }
                runCatching { latinRecognizer.processToOcrCandidate(image, origin.copy(recognizerKind = OcrRecognizerKind.LATIN)) }
                    .onSuccess { candidate -> if (candidate.hasReadableText()) candidates += candidate }
                    .onFailure { errors += it }
            }

            sourceImage?.let { image ->
                recognizeImage(
                    image,
                    OcrRecognitionEvidence(
                        preprocessKind = OcrPreprocessKind.SOURCE,
                        segmentIndex = 1,
                        segmentTop = 0,
                        segmentBottom = sourceBounds?.second ?: 0,
                        sourceImageWidth = sourceBounds?.first ?: 0,
                        sourceImageHeight = sourceBounds?.second ?: 0
                    )
                )
                if (fastScreenshotMode) onPreliminaryCandidates?.invoke(candidates.toList())
            }
            recognizeEnhancedBitmapCandidates(open, fastScreenshotMode) { input ->
                recognizeImage(InputImage.fromBitmap(input.bitmap, 0), input.origin(OcrRecognizerKind.UNKNOWN))
            }

            val distinctCandidates = candidates
                .distinctBy { listOf(it.text, it.spatialText, it.lines.joinToString("|") { line -> line.text }, it.origin).joinToString("\n") }
            if (distinctCandidates.isNotEmpty()) distinctCandidates else {
                errors.firstOrNull()?.let { throw it }
                emptyList()
            }
        } finally {
            chineseRecognizer.close()
            latinRecognizer.close()
            sourceBitmap?.recycle()
        }
    }

    /**
     * 空闲时预热 ML Kit 的中文模型。预热使用独立 client，绝不能占用真实截图
     * [promptRecognizerMutex]；即使预热尚未完成，当前截图也可立即进入快速识别。
     */
    suspend fun warmPromptPreflightRecognizer(): Boolean {
        if (promptRecognizerMutex.isLocked) return false
        // ML Kit 文本识别要求输入宽高至少为 32px。
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val warmupRecognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        try {
            warmupRecognizer.processToOcrCandidate(
                InputImage.fromBitmap(bitmap, 0),
                OcrRecognitionEvidence(
                    recognizerKind = OcrRecognizerKind.CHINESE,
                    preprocessKind = OcrPreprocessKind.SOURCE,
                    segmentIndex = 1,
                    segmentCount = 1,
                    segmentTop = 0,
                    segmentBottom = bitmap.height,
                    sourceImageWidth = bitmap.width,
                    sourceImageHeight = bitmap.height
                )
            )
            return true
        } finally {
            warmupRecognizer.close()
            bitmap.recycle()
        }
    }

    suspend fun recognizePromptPreflightCandidatesFromInput(
        open: () -> InputStream,
        onInputReady: (() -> Unit)? = null,
        onRecognizerAcquired: (() -> Unit)? = null
    ): List<OcrTextCandidate> {
        val source = open().use(BitmapFactory::decodeStream) ?: return emptyList()
        val probe = source.scaledForPromptPreflight()
        onInputReady?.invoke()
        return try {
            promptRecognizerMutex.withLock {
                onRecognizerAcquired?.invoke()
                val candidate = promptRecognizer.processToOcrCandidate(
                    InputImage.fromBitmap(probe, 0),
                    OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.CHINESE,
                        preprocessKind = OcrPreprocessKind.SOURCE,
                        segmentIndex = 1,
                        segmentCount = 1,
                        segmentTop = 0,
                        segmentBottom = source.height,
                        sourceImageWidth = source.width,
                        sourceImageHeight = source.height,
                        inputImageWidth = probe.width,
                        inputImageHeight = probe.height
                    )
                )
                listOf(candidate).filter { it.hasReadableText() }
            }
        } finally {
            if (probe !== source) probe.recycle()
            source.recycle()
        }
    }

    suspend fun <T> collectTextCandidatesSafely(
        inputs: List<T>,
        firstRecognizer: suspend (T) -> List<String>,
        secondRecognizer: suspend (T) -> List<String>
    ): List<String> {
        val candidates = mutableListOf<String>()
        val errors = mutableListOf<Throwable>()
        inputs.forEach { input ->
            runCatching { firstRecognizer(input) }
                .onSuccess { candidates += it }
                .onFailure { errors += it }
            runCatching { secondRecognizer(input) }
                .onSuccess { candidates += it }
                .onFailure { errors += it }
        }
        val distinctCandidates = candidates
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        if (distinctCandidates.isNotEmpty()) return distinctCandidates
        errors.firstOrNull()?.let { throw it }
        return emptyList()
    }

    private fun OcrTextCandidate.hasReadableText(): Boolean =
        text.isNotBlank() || spatialText.isNotBlank() || lines.any { it.text.isNotBlank() }

    private fun readBitmapBounds(open: () -> InputStream): Pair<Int, Int>? =
        open().use { input ->
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, options)
            if (options.outWidth > 0 && options.outHeight > 0) {
                options.outWidth to options.outHeight
            } else {
                null
            }
        }

    private suspend fun recognizeEnhancedBitmapCandidates(
        open: () -> InputStream,
        fastScreenshotMode: Boolean = false,
        recognizeBitmap: suspend (OcrBitmapInput) -> Unit
    ) {
        val source = open().use { input ->
            BitmapFactory.decodeStream(input)
        } ?: return

        suspend fun recognizeAndRecycle(
            bitmap: Bitmap,
            preprocessKind: OcrPreprocessKind,
            segmentIndex: Int = 1,
            segmentCount: Int = 1,
            segmentTop: Int = 0,
            segmentBottom: Int = source.height,
            sourceRect: OcrSourceRect = OcrSourceRect(0, segmentTop, source.width, segmentBottom)
        ) {
            try {
                recognizeBitmap(
                    OcrBitmapInput(
                        bitmap = bitmap,
                        preprocessKind = preprocessKind,
                        segmentIndex = segmentIndex,
                        segmentCount = segmentCount,
                        segmentTop = segmentTop,
                        segmentBottom = segmentBottom,
                        sourceImageWidth = source.width,
                        sourceImageHeight = source.height,
                        sourceRect = sourceRect
                    )
                )
            } finally {
                bitmap.recycle()
            }
        }

        try {
            val sourceIsMostlyDark = source.isMostlyDark()

            if (fastScreenshotMode && !source.isLongScreenshot()) {
                // 自动截图优先识别订单底部总额：保留原图识别，跳过通用导入所需的多轮全图增强。
                val paymentTotalRect = source.paymentTotalSourceRect()
                val paymentTotalCrop = source.cropSourceRect(paymentTotalRect)
                val paymentTotalScaled = paymentTotalCrop.scaledForOcr(forceScale = 3.2f)
                val paymentTotalHighContrast = paymentTotalScaled.toHighContrast()
                paymentTotalCrop.recycle()
                recognizeAndRecycle(
                    paymentTotalScaled,
                    OcrPreprocessKind.PAYMENT_TOTAL_CROP,
                    sourceRect = paymentTotalRect
                )
                recognizeAndRecycle(
                    paymentTotalHighContrast,
                    OcrPreprocessKind.PAYMENT_TOTAL_CROP,
                    sourceRect = paymentTotalRect
                )
                return
            }

            suspend fun recognizeTileVariants(
                tile: Bitmap,
                segmentIndex: Int,
                segmentCount: Int,
                segmentTop: Int,
                segmentBottom: Int
            ) {
                val tileIsMostlyDark = tile.isMostlyDark()
                val preprocessKinds = LongScreenshotOcrPolicy.tilePreprocessKinds(tileIsMostlyDark)
                if (OcrPreprocessKind.DARK_LEDGER_CROP in preprocessKinds) {
                    val localCropRect = tile.darkLedgerCropRect()
                    val croppedTile = tile.cropSourceRect(localCropRect)
                    val croppedSourceRect = OcrSourceRect(
                        left = localCropRect.left,
                        top = segmentTop + localCropRect.top,
                        right = localCropRect.right,
                        bottom = segmentTop + localCropRect.bottom
                    )
                    val croppedScaledTile = croppedTile.scaledForOcr()
                    val croppedDarkHighContrastTile = if (OcrPreprocessKind.DARK_HIGH_CONTRAST in preprocessKinds) {
                        croppedScaledTile.toDarkScreenHighContrast()
                    } else {
                        null
                    }
                    croppedTile.recycle()
                    recognizeAndRecycle(
                        croppedScaledTile,
                        OcrPreprocessKind.DARK_LEDGER_CROP,
                        segmentIndex,
                        segmentCount,
                        segmentTop,
                        segmentBottom,
                        croppedSourceRect
                    )
                    croppedDarkHighContrastTile?.let { bitmap ->
                        recognizeAndRecycle(
                            bitmap,
                            OcrPreprocessKind.DARK_HIGH_CONTRAST,
                            segmentIndex,
                            segmentCount,
                            segmentTop,
                            segmentBottom,
                            croppedSourceRect
                        )
                    }
                }
                if (OcrPreprocessKind.SCALED in preprocessKinds) {
                    val scaledTile = tile.scaledForOcr()
                    val highContrastTile = if (OcrPreprocessKind.HIGH_CONTRAST in preprocessKinds) {
                        scaledTile.toHighContrast()
                    } else {
                        null
                    }
                    recognizeAndRecycle(scaledTile, OcrPreprocessKind.SCALED, segmentIndex, segmentCount, segmentTop, segmentBottom)
                    highContrastTile?.let { bitmap ->
                        recognizeAndRecycle(bitmap, OcrPreprocessKind.HIGH_CONTRAST, segmentIndex, segmentCount, segmentTop, segmentBottom)
                    }
                }
                tile.recycle()
            }

            if (source.isLongScreenshot()) {
                if (sourceIsMostlyDark) {
                    // 月份、总额和条数位于长图顶部，单独放大，避免整块缩放后把 78 读成 3。
                    val topHeight = (source.width * 1.15f).toInt().coerceIn(1, source.height)
                    val top = Bitmap.createBitmap(source, 0, 0, source.width, topHeight)
                    val scaledTop = top.scaledForOcr(forceScale = 2.5f)
                    val highContrastTop = scaledTop.toDarkScreenHighContrast()
                    top.recycle()
                    val topSourceRect = OcrSourceRect(0, 0, source.width, topHeight)
                    recognizeAndRecycle(scaledTop, OcrPreprocessKind.LONG_TOP, 1, 1, 0, topHeight, topSourceRect)
                    recognizeAndRecycle(highContrastTop, OcrPreprocessKind.LONG_TOP, 1, 1, 0, topHeight, topSourceRect)
                }
                if (LongScreenshotOcrPolicy.shouldRunFocusedOrderCrops(
                        sourceWidth = source.width,
                        sourceHeight = source.height,
                        isMostlyDark = sourceIsMostlyDark
                    )
                ) {
                    // 订单页的商家在顶部窄行，订单时间和配送服务在底部窄区；
                    // 分别放大，只补齐页面直接可见文字，不合并或推断任何金额。
                    val headerSourceRect = source.longOrderHeaderSourceRect()
                    val header = source.cropSourceRect(headerSourceRect)
                    val scaledHeader = header.scaledForOcr(forceScale = 2f)
                    header.recycle()
                    recognizeAndRecycle(
                        scaledHeader,
                        OcrPreprocessKind.LONG_ORDER_HEADER,
                        sourceRect = headerSourceRect
                    )

                    val orderInfoSourceRect = source.longOrderInfoSourceRect()
                    val orderInfo = source.cropSourceRect(orderInfoSourceRect)
                    val scaledOrderInfo = orderInfo.scaledForOcr(forceScale = 2f)
                    orderInfo.recycle()
                    recognizeAndRecycle(
                        scaledOrderInfo,
                        OcrPreprocessKind.LONG_ORDER_INFO,
                        sourceRect = orderInfoSourceRect
                    )
                }
                source.forEachLongScreenshotTile { tile, index, count, top, bottom ->
                    recognizeTileVariants(tile, index, count, top, bottom)
                }
                if (LongScreenshotOcrPolicy.shouldRunDetailPass(source.width, sourceIsMostlyDark)) {
                    val detailTileHeight = (source.width * 1.5f).toInt()
                        .coerceIn(1200, 2200)
                        .coerceAtMost(source.height)
                    source.forEachLongScreenshotTile(tileHeight = detailTileHeight) { tile, index, count, top, bottom ->
                        val scaledTile = tile.scaledForOcr()
                        tile.recycle()
                        recognizeAndRecycle(scaledTile, OcrPreprocessKind.LONG_DETAIL, index, count, top, bottom)
                    }
                }
                return
            }

            if (sourceIsMostlyDark) {
                val croppedSourceRect = source.darkLedgerCropRect()
                val cropped = source.cropSourceRect(croppedSourceRect)
                val croppedScaled = cropped.scaledForOcr()
                val croppedDarkHighContrast = croppedScaled.toDarkScreenHighContrast()
                cropped.recycle()
                recognizeAndRecycle(
                    croppedScaled,
                    OcrPreprocessKind.DARK_LEDGER_CROP,
                    sourceRect = croppedSourceRect
                )
                recognizeAndRecycle(
                    croppedDarkHighContrast,
                    OcrPreprocessKind.DARK_HIGH_CONTRAST,
                    sourceRect = croppedSourceRect
                )
            }

            val scaled = source.scaledForOcr()
            val highContrast = scaled.toHighContrast()
            val darkHighContrast = if (sourceIsMostlyDark) scaled.toDarkScreenHighContrast() else null
            recognizeAndRecycle(scaled, OcrPreprocessKind.SCALED)
            recognizeAndRecycle(highContrast, OcrPreprocessKind.HIGH_CONTRAST)
            darkHighContrast?.let { recognizeAndRecycle(it, OcrPreprocessKind.DARK_HIGH_CONTRAST) }

            // 外卖/支付订单的合计通常位于截图底部。单独裁剪并放大，避免小数点在整图 OCR 时丢失。
            val paymentTotalRect = source.paymentTotalSourceRect()
            val paymentTotalCrop = source.cropSourceRect(paymentTotalRect)
            val paymentTotalScaled = paymentTotalCrop.scaledForOcr(forceScale = 3.2f)
            val paymentTotalHighContrast = paymentTotalScaled.toHighContrast()
            paymentTotalCrop.recycle()
            recognizeAndRecycle(
                paymentTotalScaled,
                OcrPreprocessKind.PAYMENT_TOTAL_CROP,
                sourceRect = paymentTotalRect
            )
            recognizeAndRecycle(
                paymentTotalHighContrast,
                OcrPreprocessKind.PAYMENT_TOTAL_CROP,
                sourceRect = paymentTotalRect
            )

            val sourceBinary = if (sourceIsMostlyDark) source.toDarkScreenHighContrast() else source.toHighContrast()
            val binaryScaled = sourceBinary.scaledForOcr(filter = false, forceScale = 8f)
            sourceBinary.recycle()
            recognizeAndRecycle(binaryScaled, if (sourceIsMostlyDark) OcrPreprocessKind.DARK_HIGH_CONTRAST else OcrPreprocessKind.HIGH_CONTRAST)
        } finally {
            source.recycle()
        }
    }

    private fun Bitmap.scaledForOcr(filter: Boolean = true, forceScale: Float? = null): Bitmap {
        val maxSide = maxOf(width, height)
        val preferredScale = forceScale ?: when {
            maxSide < 600 -> 6f
            maxSide < 1200 -> 3f
            else -> 1.5f
        }
        val maxOutputSide = 3200f
        val scale = minOf(preferredScale, maxOutputSide / width.toFloat(), maxOutputSide / height.toFloat())
            .coerceAtLeast(0.2f)
        val targetWidth = (width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(scaled)
        canvas.drawColor(Color.WHITE)
        val flags = Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or if (filter) Paint.FILTER_BITMAP_FLAG else 0
        val paint = Paint(flags)
        canvas.scale(scale, scale)
        canvas.drawBitmap(this, 0f, 0f, paint)
        return scaled
    }

    private fun Bitmap.scaledForPromptPreflight(): Bitmap {
        // Find N5 外屏为 1140×2616。旧实现按最长边压到 1600，实际文字宽度只剩
        // 约 697px，订单角色容易漏读并退化为等待完整 OCR。快速通道现在优先保持
        // 原生文字宽度，同时以总像素上限约束内存和识别耗时。
        val widthScale = PROMPT_PREFLIGHT_MAX_WIDTH.toFloat() / width.toFloat()
        val pixelScale = sqrt(
            PROMPT_PREFLIGHT_MAX_PIXELS.toDouble() /
                (width.toDouble() * height.toDouble())
        ).toFloat()
        val scale = minOf(1f, widthScale, pixelScale)
        if (scale >= 0.999f) return this
        return Bitmap.createScaledBitmap(
            this,
            (width * scale).toInt().coerceAtLeast(1),
            (height * scale).toInt().coerceAtLeast(1),
            true
        )
    }

    private const val PROMPT_PREFLIGHT_MAX_WIDTH = 1_200
    private const val PROMPT_PREFLIGHT_MAX_PIXELS = 3_200_000

    private suspend fun Bitmap.forEachLongScreenshotTile(
        tileHeight: Int = (width * 2).coerceIn(1400, 2600).coerceAtMost(height),
        recognizeTile: suspend (Bitmap, Int, Int, Int, Int) -> Unit
    ) {
        if (!isLongScreenshot()) return
        // 日期卡片可能跨越分块边界；较大的重叠保证下一块仍包含日期头和完整明细行。
        val overlap = (tileHeight * 0.38f).toInt().coerceAtLeast(420)
        val step = (tileHeight - overlap).coerceAtLeast(1)
        val tops = mutableListOf<Int>()
        var top = 0
        while (top < height) {
            val actualTop = if (top + tileHeight >= height) (height - tileHeight).coerceAtLeast(0) else top
            tops += actualTop
            if (actualTop + tileHeight >= height) break
            top += step
        }
        tops.distinct().forEachIndexed { index, actualTop ->
            val tile = Bitmap.createBitmap(this, 0, actualTop, width, tileHeight)
            recognizeTile(tile, index + 1, tops.distinct().size, actualTop, actualTop + tileHeight)
        }
    }

    private fun Bitmap.isLongScreenshot(): Boolean =
        height > 3200 || height > width * 3

    private fun Bitmap.toHighContrast(): Bitmap {
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        getPixels(pixels, 0, width, 0, 0, width, height)
        for (index in pixels.indices) {
            val pixel = pixels[index]
            val gray = (Color.red(pixel) * 0.299f + Color.green(pixel) * 0.587f + Color.blue(pixel) * 0.114f).toInt()
            val value = if (gray < 232) 0 else 255
            pixels[index] = Color.rgb(value, value, value)
        }
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        return output
    }

    private fun Bitmap.darkLedgerCropRect(): OcrSourceRect {
        val cropLeft = (width * 0.08f).toInt().coerceAtLeast(0)
        val cropRight = (width * 0.08f).toInt().coerceAtLeast(0)
        val cropTop = (height * 0.005f).toInt().coerceAtLeast(0)
        val cropBottom = (height * 0.005f).toInt().coerceAtLeast(0)
        return OcrSourceRect(
            left = cropLeft,
            top = cropTop,
            right = (width - cropRight).coerceAtLeast(cropLeft + 1),
            bottom = (height - cropBottom).coerceAtLeast(cropTop + 1)
        )
    }

    private fun Bitmap.paymentTotalSourceRect(): OcrSourceRect {
        val top = (height * 0.68f).toInt().coerceIn(0, height - 1)
        val bottom = (height * 0.98f).toInt().coerceIn(top + 1, height)
        return OcrSourceRect(0, top, width, bottom)
    }

    private fun Bitmap.cropSourceRect(rect: OcrSourceRect): Bitmap = Bitmap.createBitmap(
        this,
        rect.left,
        rect.top,
        rect.width,
        rect.height
    )

    private fun Bitmap.longOrderHeaderSourceRect(): OcrSourceRect {
        val top = (height * 0.05f).toInt().coerceIn(0, height - 1)
        val bottom = (height * 0.43f).toInt().coerceIn(top + 1, height)
        val right = (width * 0.8f).toInt().coerceIn(1, width)
        return OcrSourceRect(0, top, right, bottom)
    }

    private fun Bitmap.longOrderInfoSourceRect(): OcrSourceRect {
        val top = (height * 0.7f).toInt().coerceIn(0, height - 1)
        val right = (width * 0.82f).toInt().coerceIn(1, width)
        return OcrSourceRect(0, top, right, height)
    }

    private fun Bitmap.toDarkScreenHighContrast(): Bitmap {
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        getPixels(pixels, 0, width, 0, 0, width, height)
        for (index in pixels.indices) {
            val pixel = pixels[index]
            val gray = (Color.red(pixel) * 0.299f + Color.green(pixel) * 0.587f + Color.blue(pixel) * 0.114f).toInt()
            val value = if (gray >= 96) 0 else 255
            pixels[index] = Color.rgb(value, value, value)
        }
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        return output
    }

    private fun Bitmap.isMostlyDark(): Boolean {
        val xStep = (width / 24).coerceAtLeast(1)
        val yStep = (height / 48).coerceAtLeast(1)
        var sampled = 0
        var dark = 0
        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val pixel = getPixel(x, y)
                val gray = (Color.red(pixel) * 0.299f + Color.green(pixel) * 0.587f + Color.blue(pixel) * 0.114f).toInt()
                if (gray < 96) dark++
                sampled++
                x += xStep
            }
            y += yStep
        }
        return sampled > 0 && dark.toFloat() / sampled.toFloat() >= 0.55f
    }

    fun mergeSpatialTextLinesForLedger(lines: List<OcrLineBox>): String {
        val rows = mutableListOf<MutableList<OcrLineBox>>()
        lines.asSequence()
            .map { it.copy(text = it.text.trim()) }
            .filter { it.text.isNotBlank() }
            .sortedWith(compareBy<OcrLineBox> { it.centerY }.thenBy { it.left })
            .forEach { line ->
                val row = rows.lastOrNull { existing ->
                    existing.any { it.isSameVisualRow(line) }
                }
                if (row != null) {
                    row += line
                } else {
                    rows += mutableListOf(line)
                }
            }

        return rows.asSequence()
            .map { row -> row.sortedBy { it.left }.joinToString(" | ") { it.text } }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")
    }

    private suspend fun TextRecognizer.processToTextCandidates(image: InputImage): List<String> =
        suspendCancellableCoroutine { continuation ->
            process(image)
                .addOnSuccessListener { result ->
                    continuation.resume(
                        listOf(
                            result.text,
                            result.toSpatialLedgerText()
                        ).map { it.trim() }
                            .filter { it.isNotBlank() }
                            .distinct()
                    )
                }
                .addOnFailureListener { error ->
                    continuation.resumeWithException(error)
                }
        }

    private suspend fun TextRecognizer.processToOcrCandidate(
        image: InputImage,
        origin: OcrRecognitionEvidence
    ): OcrTextCandidate =
        suspendCancellableCoroutine { continuation ->
            process(image)
                .addOnSuccessListener { result ->
                    val localLines = result.toOcrLineBoxes()
                    val lines = origin.coordinateTransformOrNull()
                        ?.let { transform -> localLines.map(transform::toSource) }
                        ?: localLines
                    continuation.resume(
                        OcrTextCandidate(
                            text = result.text.trim(),
                            spatialText = mergeSpatialTextLinesForLedger(lines),
                            lines = lines,
                            origin = origin
                        )
                    )
                }
                .addOnFailureListener { error ->
                    continuation.resumeWithException(error)
                }
        }

    private fun Text.toSpatialLedgerText(): String =
        mergeSpatialTextLinesForLedger(toOcrLineBoxes())

    private fun Text.toOcrLineBoxes(): List<OcrLineBox> =
        textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                line.boundingBox?.let { box ->
                    OcrLineBox(
                        text = line.text,
                        left = box.left,
                        top = box.top,
                        right = box.right,
                        bottom = box.bottom
                    )
                } ?: mergeOcrBounds(
                    bounds = line.elements.mapNotNull { element ->
                        element.boundingBox?.let { box ->
                            OcrLineBox(
                                text = element.text,
                                left = box.left,
                                top = box.top,
                                right = box.right,
                                bottom = box.bottom
                            )
                        }
                    },
                    text = line.text
                )
            }
        }

    private fun OcrRecognitionEvidence.coordinateTransformOrNull(): OcrCoordinateTransform? {
        if (sourceImageWidth <= 0 || sourceImageHeight <= 0 || inputImageWidth <= 0 || inputImageHeight <= 0) {
            return null
        }
        return OcrCoordinateTransform(
            sourceWidth = sourceImageWidth,
            sourceHeight = sourceImageHeight,
            sourceRect = OcrSourceRect(
                left = sourceCropLeft,
                top = sourceCropTop,
                right = sourceCropRight,
                bottom = sourceCropBottom
            ),
            inputWidth = inputImageWidth,
            inputHeight = inputImageHeight
        )
    }

    private fun OcrLineBox.isSameVisualRow(other: OcrLineBox): Boolean {
        val overlap = min(bottom, other.bottom) - max(top, other.top)
        val minHeight = min(height, other.height).coerceAtLeast(1)
        val centerTolerance = max(10, (minHeight * 0.7f).toInt())
        return overlap >= (minHeight * 0.35f).toInt() ||
            abs(centerY - other.centerY) <= centerTolerance
    }

    private fun mergeRecognizedLines(texts: List<String>): String {
        val lines = linkedSetOf<String>()
        texts.flatMap { it.lines() }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { lines += it }
        return lines.joinToString("\n")
    }
}
