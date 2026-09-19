package com.nanzhufeng.expensecapture.data.capture

import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class FlexibleTwoFingerSwipeUpPolicyTest {
    private fun policy() = FlexibleTwoFingerSwipeUpPolicy(displayHeight = 2_616, density = 2.75f)

    @Test fun `two finger upward swipe may start anywhere in lower forty five percent`() {
        val policy = policy()
        assertEquals(TouchGestureDecision.WAIT, policy.onMotionEvent(MotionEvent.ACTION_DOWN,
            listOf(TouchPointer(0, 430f, 1_500f))))
        assertEquals(TouchGestureDecision.WAIT, policy.onMotionEvent(MotionEvent.ACTION_POINTER_DOWN,
            listOf(TouchPointer(0, 430f, 1_500f), TouchPointer(1, 710f, 1_540f))))
        assertEquals(TouchGestureDecision.TRIGGER, policy.onMotionEvent(MotionEvent.ACTION_MOVE,
            listOf(TouchPointer(0, 440f, 1_240f), TouchPointer(1, 700f, 1_280f))))
    }

    @Test fun `upper screen touch delegates immediately`() {
        assertEquals(TouchGestureDecision.DELEGATE, policy().onMotionEvent(MotionEvent.ACTION_DOWN,
            listOf(TouchPointer(0, 430f, 1_100f))))
    }

    @Test fun `quick lower screen tap is replayed instead of lost`() {
        val policy = policy()
        assertEquals(TouchGestureDecision.WAIT, policy.onMotionEvent(MotionEvent.ACTION_DOWN,
            listOf(TouchPointer(0, 980f, 2_470f))))
        assertEquals(TouchGestureDecision.REPLAY_TAP, policy.onMotionEvent(MotionEvent.ACTION_UP,
            listOf(TouchPointer(0, 981f, 2_469f))))
    }

    @Test fun `lower screen single finger scroll delegates as soon as it moves`() {
        val policy = policy()
        policy.onMotionEvent(MotionEvent.ACTION_DOWN, listOf(TouchPointer(0, 430f, 1_800f)))
        assertEquals(TouchGestureDecision.DELEGATE, policy.onMotionEvent(MotionEvent.ACTION_MOVE,
            listOf(TouchPointer(0, 430f, 1_760f))))
    }

    @Test fun `stationary lower screen finger delegates after short grace period`() {
        val policy = policy()
        policy.onMotionEvent(MotionEvent.ACTION_DOWN, listOf(TouchPointer(0, 430f, 1_800f)))
        assertEquals(TouchGestureDecision.DELEGATE, policy.onSecondFingerTimeout())
    }

    @Test fun `horizontal downward and three finger gestures delegate without capture`() {
        fun startedPolicy(): FlexibleTwoFingerSwipeUpPolicy = policy().also {
            it.onMotionEvent(MotionEvent.ACTION_DOWN, listOf(TouchPointer(0, 430f, 1_800f)))
            it.onMotionEvent(MotionEvent.ACTION_POINTER_DOWN,
                listOf(TouchPointer(0, 430f, 1_800f), TouchPointer(1, 710f, 1_850f)))
        }
        assertEquals(TouchGestureDecision.DELEGATE, startedPolicy().onMotionEvent(MotionEvent.ACTION_MOVE,
            listOf(TouchPointer(0, 650f, 1_790f), TouchPointer(1, 930f, 1_840f))))
        assertEquals(TouchGestureDecision.DELEGATE, startedPolicy().onMotionEvent(MotionEvent.ACTION_MOVE,
            listOf(TouchPointer(0, 430f, 1_900f), TouchPointer(1, 710f, 1_950f))))
        assertEquals(TouchGestureDecision.DELEGATE, startedPolicy().onMotionEvent(MotionEvent.ACTION_POINTER_DOWN,
            listOf(TouchPointer(0, 430f, 1_800f), TouchPointer(1, 710f, 1_850f), TouchPointer(2, 570f, 1_900f))))
    }

    @Test fun `two finger tap is not replayed as a one finger click`() {
        val policy = policy()
        policy.onMotionEvent(MotionEvent.ACTION_DOWN, listOf(TouchPointer(0, 430f, 1_800f)))
        policy.onMotionEvent(MotionEvent.ACTION_POINTER_DOWN,
            listOf(TouchPointer(0, 430f, 1_800f), TouchPointer(1, 710f, 1_850f)))
        assertEquals(TouchGestureDecision.DELEGATE, policy.onMotionEvent(MotionEvent.ACTION_POINTER_UP,
            listOf(TouchPointer(0, 430f, 1_800f), TouchPointer(1, 710f, 1_850f))))
    }
}
