package com.nanzhufeng.expensecapture.data.capture

import android.app.Activity
import android.os.Bundle
import android.view.Display
import android.widget.Toast
import androidx.annotation.RequiresApi

/** No window or replacement screenshot path: the system dispatches to the already bound worker.
 * Empty task affinity is essential: the system uses NEW_TASK, and NoDisplay alone would
 * bring the existing ledger task in front of the source app before finishing this activity.
 * The exported alias is protected by BIND_ACCESSIBILITY_SERVICE; the activity itself is private.
 */
@RequiresApi(34)
class CaptureShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val state = (application as? ShortcutProbeOwner)?.shortcutProbe?.state?.value
            // A NoDisplay activity may not have an associated visual Context/display yet.
            val displayId = runCatching { display?.displayId }.getOrNull() ?: Display.DEFAULT_DISPLAY
            val access = readCaptureSystemAccess(this)
            val accepted = state?.enabled == true && state.consentAccepted && access.serviceEnabled == true &&
                runCatching {
                    CaptureShortcutConnection.request(displayId)
                }.onFailure {
                    android.util.Log.w("NanfengOneShot", "stable-shortcut-unavailable kind=${it.javaClass.simpleName}")
                }.getOrDefault(false)
            if (!accepted) {
                val message = if (state?.enabled != true || !state.consentAccepted) "一键采集未开启"
                    else if (access.serviceEnabled == false) "采集未授权，请在南枫记开启一键采集"
                    else if (access.serviceEnabled == null) "无法确认采集授权，请在南枫记检查设置"
                    else "采集服务未连接，请在南枫记检查一键采集"
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            }
        } finally {
            // Theme.NoDisplay must finish before onResume; it must never replace the source window.
            finish()
        }
    }
}

/** Process-local, owner-scoped dispatch. No queued capture, setting writes or service restarts. */
internal object CaptureShortcutConnection {
    private var owner: Any? = null
    private var capture: ((Int) -> Boolean)? = null
    private var stopWorker: (() -> Unit)? = null

    fun connect(owner: Any, stop: () -> Unit = {}, capture: (Int) -> Boolean) {
        this.owner = owner
        this.capture = capture
        this.stopWorker = stop
    }

    fun request(displayId: Int): Boolean = capture?.invoke(displayId) ?: false

    fun stop() {
        val shutdown = stopWorker
        owner = null
        capture = null
        stopWorker = null
        shutdown?.invoke()
    }

    fun disconnect(owner: Any) {
        if (this.owner === owner) {
            this.owner = null
            capture = null
            stopWorker = null
        }
    }
}
