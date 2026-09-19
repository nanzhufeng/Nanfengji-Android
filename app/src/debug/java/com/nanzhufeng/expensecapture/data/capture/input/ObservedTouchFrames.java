package com.nanzhufeng.expensecapture.data.capture.input;

import java.util.Arrays;

/** Converts full per-slot snapshots into the recognizer's event seam without losing unchanged axes. */
public final class ObservedTouchFrames {
    public final ObservedTouchRecognizer recognizer;
    private final int[] ids = new int[32];
    public ObservedTouchFrames(int maxX, int maxY) {
        recognizer = new ObservedTouchRecognizer(maxX, maxY);
        Arrays.fill(ids, -1);
    }
    public boolean accept(long[] frame) {
        if (frame.length < 2 || frame[1] < 1 || frame[1] > 32 || frame.length != 2 + frame[1] * 4) {
            throw new IllegalArgumentException("Invalid touch frame");
        }
        long at = frame[0];
        for (int i = 0; i < frame[1]; i++) {
            int slot = (int)frame[2 + i*4], id = (int)frame[3 + i*4];
            int x = (int)frame[4 + i*4], y = (int)frame[5 + i*4];
            if (slot != i) throw new IllegalArgumentException("Invalid slot order");
            recognizer.accept(at, 3, 47, slot);
            if (ids[slot] >= 0 && ids[slot] != id) {
                recognizer.accept(at, 3, 53, x); recognizer.accept(at, 3, 54, y);
                recognizer.accept(at, 3, 57, -1);
            }
            if (id >= 0) {
                if (ids[slot] != id) recognizer.accept(at, 3, 57, id);
                recognizer.accept(at, 3, 53, x); recognizer.accept(at, 3, 54, y);
            }
            ids[slot] = id;
        }
        return recognizer.accept(at, 0, 0, 0);
    }
}
