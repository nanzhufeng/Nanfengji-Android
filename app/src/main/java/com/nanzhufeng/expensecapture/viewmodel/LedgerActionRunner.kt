package com.nanzhufeng.expensecapture.viewmodel

import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/** One action per row; only committed mutation results become feedback. */
internal class LedgerActionRunner(
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    val pending = MutableStateFlow<Set<Long>>(emptySet())
    private val resultChannel = Channel<LedgerMutationResult>(Channel.BUFFERED)
    val results = resultChannel.receiveAsFlow()

    fun run(id: Long, action: suspend () -> LedgerMutationResult): Job? {
        if (id in pending.value) return null
        pending.value = pending.value + id
        return scope.launch {
            try {
                val result = withContext(dispatcher) { action() }
                resultChannel.send(result)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                resultChannel.send(LedgerMutationResult.Rejected("操作未完成，请重试"))
            } finally {
                pending.value = pending.value - id
            }
        }
    }
}
