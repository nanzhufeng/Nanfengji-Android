package com.nanzhufeng.expensecapture.data.capture.input;

import android.os.Process;
import java.util.concurrent.TimeUnit;

/**
 * Debug-only, bounded capability probe loaded from this app's own APK with app_process.
 * Never starts automatically or owns input. Optional isolated bridge invokes the existing capture use case.
 * Stdout contains counts only; raw coordinates remain in memory and are never logged or sent over IPC.
 */
public final class RawTouchProbe {
    public static void main(String[] args) throws Exception {
        if (Process.myUid() != 2000 || (args.length != 4 && args.length != 5) || !args[0].matches("/dev/input/event[0-9]{1,3}")) {
            throw new IllegalArgumentException("Requires explicit shell-only touch probe arguments");
        }
        int durationSeconds = Integer.parseInt(args[3]);
        if (durationSeconds < 1 || durationSeconds > 120) throw new IllegalArgumentException("Bounded lifetime required");
        int events = 0, gestures = 0;
        boolean bridge = args.length == 5 && "capture".equals(args[4]);
        String gestureId = null;
        try (NativeTouchReader input = new NativeTouchReader(args[0])) {
            int[] axes = input.axes();
            if (axes[0] != Integer.parseInt(args[1]) || axes[1] != Integer.parseInt(args[2])) {
                throw new IllegalStateException("Touch geometry changed");
            }
            ObservedTouchFrames frames = new ObservedTouchFrames(axes[0], axes[1]);
            ObservedTouchRecognizer recognizer = frames.recognizer;
            long deadline = android.os.SystemClock.uptimeMillis() + durationSeconds * 1000L;
            System.out.println("READY uid=" + Process.myUid() + " pid=" + Process.myPid());
            while (android.os.SystemClock.uptimeMillis() < deadline) {
                long[] frame = input.next();
                if (frame == null) continue;
                long millis = frame[0];
                events++;
                boolean completed = frames.accept(frame);
                if (bridge && gestureId == null && recognizer.isTrackingTwoFingers()) {
                    gestureId = java.util.UUID.randomUUID().toString();
                    notifyApp("begin", gestureId, millis);
                }
                if (completed) {
                    gestures++;
                    System.out.println("GESTURE count=" + gestures);
                    if (bridge && gestureId != null) notifyApp("complete", gestureId, millis);
                    gestureId = null;
                } else if (!recognizer.hasActiveContacts() && gestureId != null) {
                    notifyApp("cancel", gestureId, millis);
                    gestureId = null;
                }
            }
        } finally {
            System.out.println("STOP frames=" + events + " gestures=" + gestures);
        }
    }

    private static void notifyApp(String method, String id, long at) throws Exception {
        java.lang.Process command = new ProcessBuilder("/system/bin/content", "call", "--uri",
            "content://com.nanzhufeng.expensecapture.raw-touch-probe", "--method", method, "--arg", id + ":" + at)
            .redirectOutput(new java.io.File("/dev/null")).redirectError(new java.io.File("/dev/null")).start();
        try {
            if (!command.waitFor(2, TimeUnit.SECONDS) || command.exitValue() != 0) {
                throw new IllegalStateException("Gesture bridge unavailable");
            }
        } finally { command.destroy(); }
    }
}
