package com.nanzhufeng.expensecapture.data.capture.input

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.*
import com.nanzhufeng.expensecapture.data.capture.ObservedCaptureConnection
import com.nanzhufeng.expensecapture.data.capture.ShortcutProbeOwner

/** Isolated-emulator bridge. Not packaged in Release, no command execution or raw-input endpoint. */
class RawTouchProbeProvider : ContentProvider() {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var lastBegin = "none"
    @Volatile private var lastComplete = "none"
    override fun onCreate() = true
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        check(Binder.getCallingUid() == 2000) { "Shell only" }
        check(Build.PRODUCT == "sdk_gphone64_arm64") { "Isolated emulator only" }
        if (method == "input-snapshot") {
            val done = java.util.concurrent.CountDownLatch(1)
            var result: Bundle? = null
            main.post {
                try { result = com.nanzhufeng.expensecapture.debug.InputIsolationPreviewActivity.current?.snapshot() }
                finally { done.countDown() }
            }
            check(done.await(2, java.util.concurrent.TimeUnit.SECONDS)) { "Recipient unavailable" }
            return requireNotNull(result) { "Open isolated recipient first" }
        }
        val probe = (requireNotNull(context).applicationContext as ShortcutProbeOwner).shortcutProbe
        if (method == "snapshot") return Bundle().apply {
            val state = probe.state.value
            putInt("accepted", state.captureAcceptedCount)
            putInt("captured", state.capturedWindowCount)
            putBoolean("connected", state.connected)
            putBoolean("busy", state.captureBusy)
            putBoolean("enabled", state.enabled)
            putBoolean("consent", state.consentAccepted)
            putString("begin", lastBegin)
            putString("complete", lastComplete)
            putString("result", state.lastCaptureMessage)
        }
        if (method == "prepare") {
            main.post { probe.acceptAndEnable() }
            return Bundle().apply { putBoolean("queued", true) }
        }
        require(method in setOf("begin", "complete", "cancel"))
        val parts = requireNotNull(arg).split(":")
        require(parts.size == 2 && parts[0].matches(Regex("[0-9a-f-]{36}")))
        val at = parts[1].toLong()
        // Queued is transport delivery, not gesture admission or screenshot success.
        main.post {
            val gate = ObservedCaptureConnection.gate
            if (gate == null) {
                if (method == "begin") lastBegin = "no_connection" else lastComplete = "no_connection"
                return@post
            }
            when (method) {
                "begin" -> gate.begin(parts[0], at)
                "complete" -> gate.complete(parts[0], at)
                "cancel" -> gate.cancel(parts[0])
            }
            if (method == "begin") lastBegin = gate.lastDecision
            if (method == "complete") lastComplete = gate.lastDecision
        }
        return Bundle().apply { putBoolean("queued", true) }
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
