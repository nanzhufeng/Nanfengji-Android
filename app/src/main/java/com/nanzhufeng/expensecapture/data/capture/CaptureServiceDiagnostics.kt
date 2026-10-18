package com.nanzhufeng.expensecapture.data.capture

import android.content.Context
import android.content.ComponentName
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject

internal enum class CaptureServiceEvent { PROCESS_STARTED, SYSTEM_CHANGED, SERVICE_CONNECTED, SERVICE_UNBOUND, SERVICE_DESTROYED, FEEDBACK_INTERRUPTED, CONTROLLER_FAILED, CONTROLLER_RECOVERED, SHORTCUT_RECEIVED }
internal data class CaptureServiceSnapshot(
    val event: CaptureServiceEvent, val authorized: Boolean?, val gestureAssigned: Boolean?,
    val serviceConnected: Boolean, val userEnabled: Boolean,
    val volumeKeysAssigned: Boolean?, val consentAccepted: Boolean,
    val atMillis: Long, val uptimeMillis: Long, val pid: Int
)

/** Device-local, bounded metadata only. Never writes system settings or restores permission.
 * apply() keeps disk I/O off the callback thread; sudden process death can lose the last event.
 */
internal class CaptureServiceDiagnostics(private val context: Context) : AutoCloseable {
    private val preferences = context.getSharedPreferences("capture_service_diagnostics", Context.MODE_PRIVATE)
    private val resolver = context.contentResolver
    private var registered = false
    private var connected = false
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            if (registered) record(CaptureServiceEvent.SYSTEM_CHANGED)
        }
    }

    fun start() {
        if (registered) return
        record(CaptureServiceEvent.PROCESS_STARTED)
        runCatching {
            listOf(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, Settings.Secure.ACCESSIBILITY_ENABLED,
                "accessibility_gesture_targets", "accessibility_shortcut_target_service").forEach {
                resolver.registerContentObserver(Settings.Secure.getUriFor(it), false, observer)
            }
            registered = true
        }.onFailure { runCatching { resolver.unregisterContentObserver(observer) } }
    }

    fun record(event: CaptureServiceEvent) {
        // Diagnostics must never turn a platform/read/storage error into a service crash.
        runCatching {
            synchronized(lock) {
                when (event) {
                    CaptureServiceEvent.PROCESS_STARTED, CaptureServiceEvent.SERVICE_UNBOUND,
                    CaptureServiceEvent.SERVICE_DESTROYED -> connected = false
                    CaptureServiceEvent.SERVICE_CONNECTED -> connected = true
                    else -> Unit
                }
                val component = ComponentName(context, ScreenCaptureAccessibilityService::class.java)
                fun selected(key: String): Boolean? = runCatching {
                    Settings.Secure.getString(resolver, key).orEmpty().split(':')
                        .mapNotNull(ComponentName::unflattenFromString).any { it == component }
                }.getOrNull()
                val selected = selected(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                val master = runCatching {
                    Settings.Secure.getInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1
                }.getOrNull()
                val authorized = when {
                    selected == false || master == false -> false
                    selected == true && master == true -> true
                    else -> null
                }
                val choice = context.getSharedPreferences("system_shortcut_probe", Context.MODE_PRIVATE)
                val row = CaptureServiceSnapshot(event, authorized, selected("accessibility_gesture_targets"),
                    connected, choice.getBoolean("enabled", false), selected("accessibility_shortcut_target_service"),
                    choice.getBoolean("consent_v2", false), System.currentTimeMillis(), SystemClock.elapsedRealtime(), Process.myPid())
                val rows = snapshots()
                // Other applications can update the same list. Retain only our own changes.
                val last = rows.lastOrNull()
                if (event == CaptureServiceEvent.SYSTEM_CHANGED && last != null &&
                    last.copy(event = row.event, atMillis = row.atMillis, uptimeMillis = row.uptimeMillis, pid = row.pid) == row) return
                val json = JSONArray()
                (rows + row).takeLast(64).forEach {
                    json.put(JSONObject().put("event", it.event.name).put("authorized", it.authorized ?: JSONObject.NULL)
                        .put("gesture", it.gestureAssigned ?: JSONObject.NULL).put("volume", it.volumeKeysAssigned ?: JSONObject.NULL)
                        .put("connected", it.serviceConnected).put("enabled", it.userEnabled).put("consent", it.consentAccepted)
                        .put("at", it.atMillis).put("uptime", it.uptimeMillis).put("pid", it.pid))
                }
                preferences.edit().putString("recent", json.toString()).apply()
            }
        }
    }

    fun snapshots(): List<CaptureServiceSnapshot> = synchronized(lock) {
        runCatching {
            val array = JSONArray(preferences.getString("recent", "[]"))
            (maxOf(0, array.length() - 64) until array.length()).map { index ->
                val row = array.getJSONObject(index)
                fun boolean(key: String): Boolean? = if (row.isNull(key)) null else row.getBoolean(key)
                CaptureServiceSnapshot(CaptureServiceEvent.valueOf(row.getString("event")), boolean("authorized"),
                    boolean("gesture"), row.getBoolean("connected"), row.getBoolean("enabled"), boolean("volume"),
                    row.getBoolean("consent"), row.getLong("at"), row.getLong("uptime"), row.getInt("pid"))
            }
        }.getOrDefault(emptyList())
    }

    override fun close() {
        registered = false
        runCatching { resolver.unregisterContentObserver(observer) }
    }

    private companion object { val lock = Any() }
}
