package com.nanzhufeng.expensecapture.viewmodel

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App 内所有相对日期读取的唯一墙上时钟。
 *
 * [refresh] 供生命周期恢复立即校准，[monitor] 提供前台驻留和系统未触发生命周期时的兜底。
 */
class AppCurrentDateClock(
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private val _currentDate = MutableStateFlow(readCurrentDate())
    val currentDate: StateFlow<LocalDate> = _currentDate.asStateFlow()

    fun refresh() {
        _currentDate.value = readCurrentDate()
    }

    suspend fun monitor() {
        currentDateFlow(zoneId = zoneId, nowMillis = nowMillis).collect(_currentDate)
    }

    private fun readCurrentDate(): LocalDate =
        Instant.ofEpochMilli(nowMillis()).atZone(zoneId).toLocalDate()
}
