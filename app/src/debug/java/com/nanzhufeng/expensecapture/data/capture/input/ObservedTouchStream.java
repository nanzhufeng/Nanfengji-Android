package com.nanzhufeng.expensecapture.data.capture.input;

/** Private native pipe boundary. Raw frames are neither persisted nor logged. */
public final class ObservedTouchStream {
    private ObservedTouchFrames frames;
    private int slots;
    private long timeMillis;
    private boolean failed;

    public boolean accept(String line) {
        if (failed) throw new IllegalStateException("Input stream already rejected");
        try {
            if (line.length() > 8192) throw new IllegalArgumentException("Oversized input frame");
            if (line.startsWith("GEOMETRY ")) {
                String[] values = line.split(" ");
                if (frames != null || values.length != 7 || !values[1].equals("1"))
                    throw new IllegalArgumentException("Unexpected input geometry");
                int minX = Integer.parseInt(values[2]), maxX = Integer.parseInt(values[3]);
                int minY = Integer.parseInt(values[4]), maxY = Integer.parseInt(values[5]);
                slots = Integer.parseInt(values[6]);
                if (minX != 0 || minY != 0 || maxX <= 0 || maxY <= 0 || maxX > 1000000 || maxY > 1000000 || slots < 2 || slots > 32)
                    throw new IllegalArgumentException("Unsupported input geometry");
                frames = new ObservedTouchFrames(maxX, maxY);
                return false;
            }
            if (!line.startsWith("FRAME ")) return false;
            if (frames == null) throw new IllegalArgumentException("Missing input geometry");
            String[] values = line.substring(6).split(" ");
            if (values.length != 2 + slots * 4) throw new IllegalArgumentException("Input slot count changed");
            long[] frame = new long[values.length];
            for (int i = 0; i < values.length; i++) frame[i] = Long.parseLong(values[i]);
            if (frame[1] != slots || frame[0] < timeMillis) throw new IllegalArgumentException("Inconsistent input frame");
            timeMillis = frame[0];
            return frames.accept(frame);
        } catch (RuntimeException failure) {
            failed = true;
            frames = null;
            // Do not include native message contents (coordinates) in diagnostics.
            throw new IllegalArgumentException("Rejected native input stream");
        }
    }
    public long timeMillis() { return timeMillis; }
    public boolean isTrackingTwoFingers() { return frames != null && frames.recognizer.isTrackingTwoFingers(); }
    public boolean hasActiveContacts() { return frames != null && frames.recognizer.hasActiveContacts(); }
}
