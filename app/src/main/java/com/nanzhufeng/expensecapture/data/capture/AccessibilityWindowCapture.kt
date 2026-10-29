package com.nanzhufeng.expensecapture.data.capture

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.Region
import android.graphics.RegionIterator
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.view.Display
import androidx.annotation.RequiresApi
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** On-demand platform adapter. Display capture is limited to a single active user shortcut. */
@RequiresApi(34)
@OptIn(ExperimentalCoroutinesApi::class)
internal class AccessibilityWindowCapture(private val service: AccessibilityService) {
    internal fun target(displayId: Int): WindowCaptureTarget {
        val snapshot = snapshot(displayId)
        return WindowCaptureTargetPolicy.select(snapshot.windows, displayId) ?: run {
            if (screenCaptureAllowed(snapshot)) {
                throw MissingApplicationWindow(SingleShotScreenRequest(snapshot, SystemClock.uptimeMillis() + 5_000))
            }
            error("当前页面状态无法安全采集")
        }
    }

    private fun snapshot(displayId: Int): ScreenCaptureSnapshot {
        check(!service.getSystemService(KeyguardManager::class.java).isKeyguardLocked) { "请先解锁手机" }
        val display = service.getSystemService(DisplayManager::class.java).getDisplay(displayId)
        check(display != null && display.isValid && display.state == Display.STATE_ON &&
            display.displayId == service.getSystemService(android.view.WindowManager::class.java).defaultDisplay.displayId &&
            service.getSystemService(DisplayManager::class.java).getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).none { it.displayId == displayId }) { "当前屏幕暂不支持采集" }
        val windows = service.windowsOnAllDisplays.get(displayId).orEmpty().map { window ->
            val bounds = Rect().also(window::getBoundsInScreen)
            val region = Region().also(window::getRegionInScreen)
            val regions = buildList {
                val iterator = RegionIterator(region)
                val part = Rect()
                while (iterator.next(part)) add(CaptureWindowRegion(part.left, part.top, part.right, part.bottom))
            }
            val root = window.root
            val pkg = root?.packageName?.toString().orEmpty()
            root?.recycle()
            WindowCaptureTarget(window.id, displayId, pkg, window.type, window.isActive,
                window.isFocused, window.layer, bounds.left, bounds.top, bounds.right, bounds.bottom, display.rotation, regions)
        }
        val size = android.graphics.Point().also(display::getRealSize)
        return ScreenCaptureSnapshot(displayId, display.rotation, size.x, size.y, windows)
    }

    private fun withoutOwnNotice(snapshot: ScreenCaptureSnapshot) = snapshot.copy(windows = snapshot.windows
        .filterNot { it.type == 4 && it.packageName == service.packageName }
        .sortedBy { it.layer }.mapIndexed { index, window -> window.copy(layer = index) })

    private fun screenCaptureAllowed(snapshot: ScreenCaptureSnapshot): Boolean =
        snapshot.windows.none { it.type == 1 || it.type == 2 ||
            (it.type == 3 && it.bottom - it.top > snapshot.height / 3) }

    suspend fun captureCurrentScreen(request: SingleShotScreenRequest, stillCurrent: () -> Boolean): ByteArray {
        request.consume(SystemClock.uptimeMillis())
        val expected = withoutOwnNotice(request.snapshot)
        fun validate() {
            check(stillCurrent()) { "页面已变化，请重试" }
            val current = snapshot(expected.displayId)
            check(screenCaptureAllowed(current) && withoutOwnNotice(current) == expected) { "页面已变化，请重试" }
            check(current.windows.none { it.type == 4 && it.packageName == service.packageName }) { "提示未收起，请重试" }
        }
        validate()
        return captureBitmap(::validate) { callback ->
            service.takeScreenshot(expected.displayId, service.mainExecutor, callback)
        }
    }

    suspend fun capture(displayId: Int, expectedTarget: WindowCaptureTarget? = null): ByteArray {
        val before = target(displayId)
        check(expectedTarget == null || before == expectedTarget) { "页面已变化，请重试" }
        return captureBitmap({ check(runCatching { target(displayId) }.getOrNull() == before) { "页面已变化，请重试" } }) { callback ->
            service.takeScreenshotOfWindow(before.id, service.mainExecutor, callback)
        }
    }

    private suspend fun captureBitmap(validate: () -> Unit, request: (AccessibilityService.TakeScreenshotCallback) -> Unit): ByteArray {
        val requestedAt = SystemClock.uptimeMillis()
        val bitmap = withTimeout(5_000) {
            suspendCancellableCoroutine<Bitmap> { continuation ->
                request(
                    object : AccessibilityService.TakeScreenshotCallback {
                        override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                            val buffer = result.hardwareBuffer
                            var wrapped: Bitmap? = null
                            var copy: Bitmap? = null
                            try {
                                if (!continuation.isActive) return
                                validate()
                                check(result.timestamp >= requestedAt) { "页面已变化，请重试" }
                                check(buffer.width.toLong() * buffer.height <= 12_000_000L) { "页面过大，无法采集" }
                                wrapped = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                                copy = wrapped?.copy(Bitmap.Config.ARGB_8888, false) ?: error("无法读取页面图像")
                                val pixels = checkNotNull(copy)
                                continuation.resume(pixels) { pixels.recycle() }
                                copy = null // Ownership transferred to the awaiting coroutine.
                            } catch (error: Exception) {
                                if (continuation.isActive) continuation.resumeWithException(error)
                            } finally {
                                copy?.recycle(); wrapped?.recycle(); buffer.close()
                            }
                        }
                        override fun onFailure(errorCode: Int) {
                            val message = when (errorCode) {
                                AccessibilityService.ERROR_TAKE_SCREENSHOT_SECURE_WINDOW -> "此页面受系统保护，无法采集"
                                AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT -> "操作太快，请稍后再试"
                                AccessibilityService.ERROR_TAKE_SCREENSHOT_NO_ACCESSIBILITY_ACCESS -> "请重新开启南枫记服务"
                                else -> "采集未完成，请重试"
                            }
                            if (continuation.isActive) continuation.resumeWithException(IllegalStateException(message))
                        }
                    })
            }
        }
        android.util.Log.i("NanfengCaptureTiming", "stage=platform_screenshot durationMs=${SystemClock.uptimeMillis() - requestedAt}")
        val encodeStarted = SystemClock.uptimeMillis()
        return try {
            withContext(Dispatchers.Default) {
                val output = ByteArrayOutputStream()
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "无法保存页面图像" }
                output.toByteArray()
            }
        } finally {
            android.util.Log.i("NanfengCaptureTiming", "stage=png_encode durationMs=${SystemClock.uptimeMillis() - encodeStarted}")
            bitmap.recycle()
        }
    }
}
