package com.nanzhufeng.expensecapture.data.capture

import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.max

internal enum class TouchGestureDecision { WAIT, DELEGATE, REPLAY_TAP, TRIGGER }

internal data class TouchPointer(val id: Int, val x: Float, val y: Float)

/**
 * Recognises the capture gesture before ordinary lower-screen touches are delegated. A quick
 * one-finger tap ends before Android can enter delegation, so it is reported separately for an
 * exact-coordinate replay after the interaction returns to STATE_CLEAR.
 */
internal class FlexibleTwoFingerSwipeUpPolicy(
    private val displayHeight: Int,
    density: Float,
) {
    private val movementSlop = max(8f * density, displayHeight * 0.008f)
    private val triggerDistance = max(64f * density, displayHeight * 0.06f)
    private val starts = linkedMapOf<Int, TouchPointer>()
    private var maximumPointerCount = 0
    private var terminalDecision: TouchGestureDecision? = null

    fun onMotionEvent(actionMasked: Int, pointers: List<TouchPointer>): TouchGestureDecision {
        terminalDecision?.let { return TouchGestureDecision.WAIT }
        maximumPointerCount = max(maximumPointerCount, pointers.size)
        return when (actionMasked) {
            MotionEvent.ACTION_DOWN -> begin(pointers)
            MotionEvent.ACTION_POINTER_DOWN -> addPointer(pointers)
            MotionEvent.ACTION_MOVE -> move(pointers)
            MotionEvent.ACTION_POINTER_UP -> finish(TouchGestureDecision.DELEGATE)
            MotionEvent.ACTION_UP -> finish(
                if (maximumPointerCount == 1 && stayedWithinTapSlop(pointers.singleOrNull())) {
                    TouchGestureDecision.REPLAY_TAP
                } else {
                    TouchGestureDecision.DELEGATE
                }
            )
            MotionEvent.ACTION_CANCEL -> finish(TouchGestureDecision.DELEGATE)
            else -> TouchGestureDecision.WAIT
        }
    }

    fun onSecondFingerTimeout(): TouchGestureDecision {
        if (terminalDecision != null || maximumPointerCount != 1) return TouchGestureDecision.WAIT
        return finish(TouchGestureDecision.DELEGATE)
    }

    fun reset() {
        starts.clear()
        maximumPointerCount = 0
        terminalDecision = null
    }

    private fun begin(pointers: List<TouchPointer>): TouchGestureDecision {
        reset()
        maximumPointerCount = pointers.size
        val pointer = pointers.singleOrNull() ?: return finish(TouchGestureDecision.DELEGATE)
        starts[pointer.id] = pointer
        return if (pointer.y in startBand()) TouchGestureDecision.WAIT
        else finish(TouchGestureDecision.DELEGATE)
    }

    private fun addPointer(pointers: List<TouchPointer>): TouchGestureDecision {
        if (pointers.size != 2) return finish(TouchGestureDecision.DELEGATE)
        pointers.forEach { starts.putIfAbsent(it.id, it) }
        return if (starts.size == 2 && starts.values.all { it.y in startBand() }) {
            TouchGestureDecision.WAIT
        } else {
            finish(TouchGestureDecision.DELEGATE)
        }
    }

    private fun move(pointers: List<TouchPointer>): TouchGestureDecision {
        if (pointers.size == 1) {
            return if (stayedWithinTapSlop(pointers.single())) TouchGestureDecision.WAIT
            else finish(TouchGestureDecision.DELEGATE)
        }
        if (pointers.size != 2 || starts.size != 2) return finish(TouchGestureDecision.DELEGATE)

        val movements = pointers.map { current ->
            val start = starts[current.id] ?: return finish(TouchGestureDecision.DELEGATE)
            (start.y - current.y) to abs(current.x - start.x)
        }
        val minimumUpward = movements.minOf { it.first }
        val maximumHorizontal = movements.maxOf { it.second }
        if (minimumUpward >= triggerDistance && maximumHorizontal <= minimumUpward * HORIZONTAL_TOLERANCE) {
            return finish(TouchGestureDecision.TRIGGER)
        }
        if (minimumUpward < -movementSlop || maximumHorizontal >= triggerDistance) {
            return finish(TouchGestureDecision.DELEGATE)
        }
        return TouchGestureDecision.WAIT
    }

    private fun stayedWithinTapSlop(pointer: TouchPointer?): Boolean {
        pointer ?: return false
        val start = starts[pointer.id] ?: return false
        return abs(pointer.x - start.x) < movementSlop && abs(pointer.y - start.y) < movementSlop
    }

    private fun finish(decision: TouchGestureDecision): TouchGestureDecision {
        terminalDecision = decision
        return decision
    }

    private fun startBand(): ClosedFloatingPointRange<Float> =
        (displayHeight * START_BAND_TOP_FRACTION)..displayHeight.toFloat()

    companion object {
        internal const val START_BAND_TOP_FRACTION = 0.55f
        internal const val SECOND_FINGER_GRACE_MILLIS = 140L
        private const val HORIZONTAL_TOLERANCE = 0.9f
    }
}
