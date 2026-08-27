package com.nanzhufeng.expensecapture.data.privacy

import android.os.Handler
import android.os.Looper
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerVisibility
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 受保护账单的唯一会话开关。它绝不持久化“已解锁”状态，因此应用退到后台或重启后
 * 必然重新回到默认隐藏视图。
 */
class PrivateLedgerAccessController(
    private val unlockDurationMillis: Long = DEFAULT_UNLOCK_DURATION_MILLIS,
    private val mainHandler: Handler = Handler(Looper.getMainLooper())
) {
    private val _visibility = MutableStateFlow(LedgerVisibility.DEFAULT)
    val visibility: StateFlow<LedgerVisibility> = _visibility.asStateFlow()

    private val expiry = Runnable { lock() }

    fun unlock() {
        mainHandler.removeCallbacks(expiry)
        _visibility.value = LedgerVisibility.FULL
        mainHandler.postDelayed(expiry, unlockDurationMillis)
    }

    fun lock() {
        mainHandler.removeCallbacks(expiry)
        _visibility.value = LedgerVisibility.DEFAULT
    }

    companion object {
        const val DEFAULT_UNLOCK_DURATION_MILLIS = 30 * 60 * 1_000L
    }
}
