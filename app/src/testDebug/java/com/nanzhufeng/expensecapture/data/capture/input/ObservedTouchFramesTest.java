package com.nanzhufeng.expensecapture.data.capture.input;

import org.junit.Test;
import static org.junit.Assert.*;

public class ObservedTouchFramesTest {
    @Test public void repeatedIdenticalCoordinatesRemainUsableAcrossTrackingIds() {
        ObservedTouchFrames frames = new ObservedTouchFrames(10000, 10000);
        for (int i = 0; i < 3; i++) {
            long t = 1000 + i * 1000;
            assertFalse(frames.accept(new long[] {t, 2, 0, i*2, 3000, 7000, 1, i*2+1, 6000, 7000}));
            assertFalse(frames.accept(new long[] {t+200, 2, 0, i*2, 3000, 5500, 1, i*2+1, 6000, 5500}));
            assertTrue(frames.accept(new long[] {t+300, 2, 0, -1, 3000, 5500, 1, -1, 6000, 5500}));
        }
    }
    @Test public void coordinateChangeOnReleaseIsNotLost() {
        ObservedTouchFrames frames = new ObservedTouchFrames(10000, 10000);
        frames.accept(new long[] {1000, 2, 0, 1, 3000, 7000, 1, 2, 6000, 7000});
        assertTrue(frames.accept(new long[] {1300, 2, 0, -1, 3000, 5500, 1, -1, 6000, 5500}));
    }
}
