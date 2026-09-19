package com.nanzhufeng.expensecapture.data.capture.input;

import org.junit.Test;
import static org.junit.Assert.*;

public class ObservedTouchStreamTest {
    @Test public void oppoOuterScreenUsesItsOwnAxesNotEmulatorAxes() {
        ObservedTouchStream stream = new ObservedTouchStream();
        stream.accept("GEOMETRY 1 0 11399 0 26159 10");
        assertFalse(stream.accept(frame(1000, 14400, true)));
        assertTrue("55 percent height must be inside the lower half", stream.isTrackingTwoFingers());
        assertFalse(stream.accept(frame(1200, 11200, true)));
        assertTrue(stream.accept(frame(1300, 11200, false)));
    }

    @Test public void oppoInnerScreenUsesItsOwnAxesNotEmulatorAxes() {
        ObservedTouchStream stream = new ObservedTouchStream();
        stream.accept("GEOMETRY 1 0 22479 0 24799 10");
        stream.accept(frame(1000, 13650, true));
        assertTrue(stream.isTrackingTwoFingers());
        stream.accept(frame(1200, 10650, true));
        assertTrue(stream.accept(frame(1300, 10650, false)));
    }

    @Test(expected = IllegalArgumentException.class) public void framesWithoutGeometryNeverUseAHiddenFallback() {
        new ObservedTouchStream().accept(frame(1000, 14400, true));
    }

    @Test public void geometryChangeDuringGestureRejectsTheWholeStream() {
        ObservedTouchStream stream = new ObservedTouchStream();
        stream.accept("GEOMETRY 1 0 11399 0 26159 10");
        stream.accept(frame(1000, 14400, true));
        try { stream.accept("GEOMETRY 1 0 22479 0 24799 10"); fail(); }
        catch (IllegalArgumentException expected) { assertFalse(stream.isTrackingTwoFingers()); }
        try { stream.accept(frame(1300, 11200, false)); fail(); }
        catch (IllegalStateException expected) { assertFalse(stream.hasActiveContacts()); }
    }

    @Test(expected = IllegalArgumentException.class) public void malformedSlotCountStopsInsteadOfTruncating() {
        ObservedTouchStream stream = new ObservedTouchStream();
        stream.accept("GEOMETRY 1 0 11399 0 26159 10");
        stream.accept("FRAME 1000 2 0 1 3500 14400 1 2 7000 14400");
    }

    @Test(expected = IllegalArgumentException.class) public void zeroRangeIsNotADevice() {
        new ObservedTouchStream().accept("GEOMETRY 1 0 0 0 26159 10");
    }

    @Test public void outerScreenUpperHalfDoesNotAccidentallyQualify() {
        ObservedTouchStream stream = new ObservedTouchStream();
        stream.accept("GEOMETRY 1 0 11399 0 26159 10");
        stream.accept(frame(1000, 12800, true));
        assertFalse(stream.isTrackingTwoFingers());
        stream.accept(frame(1200, 9600, true));
        assertFalse(stream.accept(frame(1300, 9600, false)));
    }

    private static String frame(long at, int y, boolean down) {
        StringBuilder out = new StringBuilder("FRAME ").append(at).append(" 10");
        for (int i = 0; i < 10; i++) out.append(' ').append(i).append(' ')
            .append(down && i < 2 ? i + 1 : -1).append(' ')
            .append(i == 0 ? 3500 : 7000).append(' ').append(y);
        return out.toString();
    }
}
