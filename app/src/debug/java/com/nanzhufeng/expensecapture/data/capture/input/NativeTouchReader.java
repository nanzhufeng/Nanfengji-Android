package com.nanzhufeng.expensecapture.data.capture.input;

/** Full slot snapshots, backed by read-only evdev. Loaded from the same installed APK. */
final class NativeTouchReader implements AutoCloseable {
    static {
        String apk = System.getenv("CLASSPATH");
        if (apk == null || !apk.startsWith("/data/app/") || !apk.endsWith("/base.apk")) {
            throw new IllegalStateException("Requires installed APK activation");
        }
        System.load(apk + "!/lib/arm64-v8a/libnanfeng_touch_probe.so");
    }
    private long handle;
    NativeTouchReader(String device) { handle = open(device); }
    int[] axes() { return axes(handle); }
    long[] next() { return next(handle); }
    @Override public void close() { if (handle != 0) { close(handle); handle = 0; } }
    private static native long open(String device);
    private static native int[] axes(long handle);
    private static native long[] next(long handle);
    private static native void close(long handle);
}
