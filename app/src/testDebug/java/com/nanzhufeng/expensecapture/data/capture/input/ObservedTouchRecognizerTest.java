package com.nanzhufeng.expensecapture.data.capture.input;

import org.junit.Test;
import static org.junit.Assert.*;

public class ObservedTouchRecognizerTest {
    private final ObservedTouchRecognizer recognizer = new ObservedTouchRecognizer(10000, 10000);
    private int triggers;

    private void event(long t, int type, int code, int value) {
        if (recognizer.accept(t, type, code, value)) triggers++;
    }
    private void frame(long t) { event(t, 0, 0, 0); }
    private void down(long t, int slot, int id, int x, int y) {
        event(t, 3, 47, slot); event(t, 3, 57, id);
        event(t, 3, 53, x); event(t, 3, 54, y);
    }
    private void move(long t, int slot, int x, int y) {
        event(t, 3, 47, slot); event(t, 3, 53, x); event(t, 3, 54, y);
    }
    private void up(long t, int slot) { event(t, 3, 47, slot); event(t, 3, 57, -1); }
    private void swipe(int startY) {
        down(100, 0, 1, 3000, startY); frame(100);
        down(180, 1, 2, 6000, startY + 100); frame(180);
        move(300, 0, 3100, startY - 1400); move(300, 1, 6100, startY - 1300); frame(300);
        assertEquals("No trigger before release", 0, triggers);
        up(350, 0); frame(350); up(370, 1); frame(370);
    }
    @Test public void lowerHalfAwayFromEdgeTriggersExactlyOnceAfterRelease() {
        swipe(5800); frame(400); assertEquals(1, triggers);
    }
    @Test public void ordinaryTapDoesNotTrigger() {
        down(100, 0, 1, 3000, 7000); frame(100); up(160, 0); frame(160);
        assertEquals(0, triggers);
    }
    @Test public void oneFingerScrollDoesNotTrigger() {
        down(100, 0, 1, 3000, 7000); frame(100);
        move(250, 0, 3000, 4000); frame(250); up(300, 0); frame(300);
        assertEquals(0, triggers);
    }
    @Test public void thirdFingerInvalidatesWholeGesture() {
        down(100, 0, 1, 3000, 7000); down(100, 1, 2, 6000, 7000); frame(100);
        down(150, 2, 3, 8000, 7000); frame(150); up(180, 2); frame(180);
        move(250, 0, 3000, 4000); move(250, 1, 6000, 4000); frame(250);
        up(300, 0); up(300, 1); frame(300); assertEquals(0, triggers);
    }
    @Test public void lateSecondFingerDoesNotConvertExistingScroll() {
        down(100, 0, 1, 3000, 7000); frame(100);
        move(350, 0, 3000, 6000); frame(350);
        down(600, 1, 2, 6000, 7000); frame(600);
        move(800, 0, 3000, 4000); move(800, 1, 6000, 4000); frame(800);
        up(850, 0); up(850, 1); frame(850); assertEquals(0, triggers);
    }
    @Test public void droppedInputCannotProduceCapture() {
        down(100, 0, 1, 3000, 7000); down(100, 1, 2, 6000, 7000); frame(100);
        event(200, 0, 3, 0);
        move(250, 0, 3000, 4000); move(250, 1, 6000, 4000); frame(250);
        up(300, 0); up(300, 1); frame(300); assertEquals(0, triggers);
    }
    @Test public void horizontalSwipeDoesNotTrigger() {
        down(100, 0, 1, 3000, 7000); down(100, 1, 2, 6000, 7000); frame(100);
        move(250, 0, 5500, 5500); move(250, 1, 8500, 5500); frame(250);
        up(300, 0); up(300, 1); frame(300); assertEquals(0, triggers);
    }
}
