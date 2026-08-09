package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * 支付成功页的共享结构适配器。
 *
 * 这类页面没有“商户：/实付：”标签，而是用顶部大号实扣、商户与原金额同排、
 * 优惠行和交易方式表达一次付款。商家、实扣和平台按各自证据独立输出；底部广告、
 * 领券和推荐品牌不参与商家或金额裁决，也不能单独决定平台。
 */
internal data class ScreenshotPaymentSuccessPageEvidence(
    val merchant: ScreenshotFieldEvidence<String>?,
    val chargedAmount: ScreenshotFieldEvidence<Double>?,
    val platform: ScreenshotFieldEvidence<ScreenshotPlatform>?
)

internal object ScreenshotPaymentSuccessPageEvidenceExtractor {
    fun extract(candidates: List<OcrTextCandidate>): ScreenshotPaymentSuccessPageEvidence? {
        val scoped = ScreenshotOrderDetailScope.scope(candidates)
        val lines = scoped
            .flatMap(OcrTextCandidate::textVariants)
            .flatMap(String::lines)
            .map(::normalize)
            .filter(String::isNotBlank)
            .distinct()
        val success = lines.firstOrNull { line -> successLabels.any(line::contains) } ?: return null

        val payment = scoped.mapNotNull(::spatialPaymentEvidence)
            .maxWithOrNull(
                compareBy<PaymentEvidence> { it.chargedAmount != null }
                    .thenBy(PaymentEvidence::chargedVisualHeight)
            )
            ?: textualPaymentEvidence(lines)
        val platform = alipayPlatformEvidence(lines, success)
        if (payment == null && platform == null) return null

        return ScreenshotPaymentSuccessPageEvidence(
            merchant = payment?.let { evidence -> ScreenshotFieldEvidence(
                value = evidence.merchant,
                snippets = evidence.merchantSnippets,
                confidence = 9
            ) },
            chargedAmount = payment?.chargedAmount?.let { amount -> ScreenshotFieldEvidence(
                value = amount,
                snippets = payment.amountSnippets,
                confidence = 9
            ) },
            platform = platform
        )
    }

    /**
     * 支付宝来源采用可替换组合：结果状态之外，至少要有一项支付宝结果页语义并由
     * 交易方式或第二项支付宝语义交叉支持。优惠、奖励和付款方式都不是单独门槛。
     */
    private fun alipayPlatformEvidence(
        lines: List<String>,
        success: String
    ): ScreenshotFieldEvidence<ScreenshotPlatform>? {
        val alipaySpecific = alipayResultLabels.mapNotNull { label ->
            lines.firstOrNull { line -> line.contains(label) }
        }.distinct()
        val transactionPresentation = lines.firstOrNull { line ->
            paymentMethodLabels.any(line::contains)
        }
        val corroborated = alipaySpecific.size >= 2 ||
            (alipaySpecific.isNotEmpty() && transactionPresentation != null)
        if (!corroborated) return null
        return ScreenshotFieldEvidence(
            value = ScreenshotPlatform.ALIPAY,
            snippets = (listOf(success) + alipaySpecific + listOfNotNull(transactionPresentation)).distinct(),
            confidence = 9
        )
    }

    private fun spatialPaymentEvidence(candidate: OcrTextCandidate): PaymentEvidence? {
        if (candidate.lines.isEmpty()) return null
        val normalized = candidate.lines.map { box -> box to normalize(box.text) }
        val successLine = normalized.firstOrNull { (_, text) -> successLabels.any(text::contains) }?.first
            ?: return null
        val discountLabel = normalized.firstOrNull { (_, text) -> discountLabels.any(text::contains) }?.first

        val signedAmounts = normalized.mapNotNull { (box, text) ->
            text.signedCurrencyAmount()?.let { amount -> SpatialAmount(box, text, amount) }
        }
        val merchantAndOriginal = signedAmounts
            .asSequence()
            .filter { amount ->
                amount.value > 0.0 &&
                    amount.box.top > successLine.bottom
            }
            .mapNotNull { original ->
                normalized
                    .asSequence()
                    .filter { (box, text) ->
                        box.right <= original.box.left &&
                            box.sameRow(original.box) &&
                            text.toPaymentMerchant() != null
                    }
                    .maxByOrNull { (box, _) -> box.right }
                    ?.let { (merchantBox, merchantText) ->
                        MerchantOriginalRow(
                            merchant = merchantText.toPaymentMerchant() ?: return@let null,
                            merchantBox = merchantBox,
                            original = original
                        )
                    }
            }
            .firstOrNull()
            ?: return null
        val discountAmount = discountLabel?.let { label ->
            signedAmounts
                .filter { amount -> amount.value < 0.0 && amount.box.sameRow(label) }
                .minByOrNull { amount -> abs(amount.box.centerY - label.centerY) }
        }
        val charged = signedAmounts
            .filter { amount ->
                amount.value > 0.0 &&
                    amount.box.top >= successLine.bottom &&
                    amount.box.bottom < merchantAndOriginal.merchantBox.top
            }
            .filter { amount ->
                amountsReconcile(
                    charged = amount.value,
                    original = merchantAndOriginal.original.value,
                    discount = discountAmount?.let { abs(it.value) }
                )
            }
            .maxByOrNull { amount -> amount.box.height }

        return PaymentEvidence(
            merchant = merchantAndOriginal.merchant,
            chargedAmount = charged?.value,
            merchantSnippets = listOf(
                merchantAndOriginal.merchantBox.text,
                merchantAndOriginal.original.text
            ),
            amountSnippets = listOf(
                charged?.text,
                merchantAndOriginal.original.text
            ).filterNotNull() + listOfNotNull(discountAmount?.text),
            chargedVisualHeight = charged?.box?.height ?: 0
        )
    }

    private fun textualPaymentEvidence(lines: List<String>): PaymentEvidence? {
        val merchantAndOriginal = lines.mapIndexedNotNull { index, line ->
            textualMerchantOriginalRow(line)?.copy(lineIndex = index)
        }.firstOrNull()
            ?: lines.windowed(size = 2, step = 1, partialWindows = false)
                .mapIndexedNotNull { index, pair ->
                    val merchant = pair[0].toPaymentMerchant() ?: return@mapIndexedNotNull null
                    val original = pair[1].currencyAmounts().singleOrNull()?.takeIf { it > 0.0 }
                        ?: return@mapIndexedNotNull null
                    TextMerchantOriginalRow(
                        merchant = merchant,
                        originalAmount = original,
                        snippet = pair.joinToString(" | "),
                        lineIndex = index
                    )
                }
                .firstOrNull()
            ?: return null
        val discountAmount = lines.asSequence()
            .filter { line -> discountLabels.any(line::contains) }
            .mapNotNull { line ->
                line.currencyAmounts().firstOrNull { amount -> amount < 0.0 }?.let { amount -> line to amount }
            }
            .firstOrNull()
        val charged = lines.take(merchantAndOriginal.lineIndex).asSequence()
            .flatMap { line -> line.currencyAmounts().asSequence().map { amount -> line to amount } }
            .filter { (_, amount) -> amount > 0.0 }
            .firstOrNull { (_, amount) ->
                amountsReconcile(
                    charged = amount,
                    original = merchantAndOriginal.originalAmount,
                    discount = discountAmount?.let { abs(it.second) }
                )
            }
        return PaymentEvidence(
            merchant = merchantAndOriginal.merchant,
            chargedAmount = charged?.second,
            merchantSnippets = listOf(merchantAndOriginal.snippet),
            amountSnippets = listOfNotNull(charged?.first, merchantAndOriginal.snippet) +
                listOfNotNull(discountAmount?.first),
            chargedVisualHeight = 0
        )
    }

    private fun textualMerchantOriginalRow(line: String): TextMerchantOriginalRow? {
        val segments = line.split('|', '｜').map(::normalize).filter(String::isNotBlank)
        if (segments.size < 2) return null
        val amountSegment = segments.firstOrNull { segment ->
            segment.currencyAmounts().singleOrNull()?.let { it > 0.0 } == true
        } ?: return null
        val original = amountSegment.currencyAmounts().single()
        val merchant = segments.firstNotNullOfOrNull { segment -> segment.toPaymentMerchant() } ?: return null
        return TextMerchantOriginalRow(merchant, original, line)
    }

    private fun String.toPaymentMerchant(): String? {
        val value = normalize(this)
            .replace(Regex("^(?:商户全称|商家|收款方|商户)\\s*[:：]?\\s*"), "")
            .trim('>', '＞', '〉', '<', '＜', 'く', '‹')
            .trim()
        if (value.length !in 2..48 || value.currencyAmounts().isNotEmpty()) return null
        if (successLabels.any(value::contains)) return null
        return value.takeIf(ScreenshotMerchantTextRoleClassifier::canBecomeMerchant)
    }

    private fun OcrLineBox.sameRow(other: OcrLineBox): Boolean =
        // 一倍行高足以容忍 OCR 基线漂移；两倍会把顶部大号实扣与下方“商家 + 原金额”
        // 错认成同一行，导致实扣被当作原金额而无法完成优惠核算。
        abs(centerY - other.centerY) <= maxOf(height, other.height)

    private fun String.signedCurrencyAmount(): Double? = currencyAmountPattern.find(this)
        ?.let { match ->
            match.groupValues[2]
                .replace('．', '.')
                .toDoubleOrNull()
                ?.let { amount -> if (match.groupValues[1].isBlank()) amount else -amount }
        }

    private fun String.currencyAmounts(): List<Double> = currencyAmountPattern.findAll(this)
        .mapNotNull { match ->
            match.groupValues[2]
                .replace('．', '.')
                .toDoubleOrNull()
                ?.let { amount -> if (match.groupValues[1].isBlank()) amount else -amount }
        }
        .toList()

    private fun amountsReconcile(charged: Double, original: Double, discount: Double?): Boolean =
        if (discount == null) {
            charged.toCents() == original.toCents()
        } else {
            charged.toCents() + discount.toCents() == original.toCents()
        }

    private fun Double.toCents(): Long = (this * 100.0).roundToLong()

    private fun normalize(value: String): String = value
        .replace('．', '.')
        .replace('，', ',')
        .replace(Regex("\\s+"), " ")
        .trim()

    private data class SpatialAmount(val box: OcrLineBox, val text: String, val value: Double)
    private data class MerchantOriginalRow(
        val merchant: String,
        val merchantBox: OcrLineBox,
        val original: SpatialAmount
    )
    private data class TextMerchantOriginalRow(
        val merchant: String,
        val originalAmount: Double,
        val snippet: String,
        val lineIndex: Int = -1
    )
    private data class PaymentEvidence(
        val merchant: String,
        val chargedAmount: Double?,
        val merchantSnippets: List<String>,
        val amountSnippets: List<String>,
        val chargedVisualHeight: Int
    )

    private val successLabels = listOf("支付成功", "付款成功")
    private val discountLabels = listOf("优惠", "立减", "红包", "折扣", "减免")
    private val paymentMethodLabels = listOf("交易方式", "付款方式")
    private val alipayResultLabels = listOf(
        "百次立减", "账单贴纸", "学分", "一键领", "支付宝红包", "支付宝优惠"
    )
    private val currencyAmountPattern = Regex("([-−–—]?)\\s*[¥￥Yy]\\s*(\\d+(?:[.．]\\d{1,2}))")
}
