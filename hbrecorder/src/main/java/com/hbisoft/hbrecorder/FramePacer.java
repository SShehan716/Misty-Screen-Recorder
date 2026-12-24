package com.hbisoft.hbrecorder;

/** Decides which frames to keep so the output never exceeds a frame rate. */
final class FramePacer {
    private final long intervalNs;
    private final long toleranceNs;
    private long nextDueNs = Long.MIN_VALUE;
    private long heldUntilNs = Long.MIN_VALUE;

    FramePacer(int fps) {
        intervalNs = 1_000_000_000L / Math.max(1, fps);
        // Display frames jitter around the vsync grid; without slack a 60 Hz
        // source recorded at 60 fps would lose every frame that is a bit early.
        toleranceNs = intervalNs / 8;
    }

    /** True if the frame should be recorded. */
    boolean accept(long timestampNs) {
        if (timestampNs < heldUntilNs) return false;
        if (nextDueNs != Long.MIN_VALUE && timestampNs + toleranceNs < nextDueNs) return false;
        if (nextDueNs == Long.MIN_VALUE || timestampNs - nextDueNs > intervalNs) {
            nextDueNs = timestampNs + intervalNs; // first frame, or the screen was idle
        } else {
            nextDueNs += intervalNs; // stay on the grid so the average is exact
        }
        return true;
    }

    /** Nanoseconds until the next frame may be recorded. */
    long untilDueNs(long nowNs) {
        return Math.max(0, Math.max(due(nextDueNs, nowNs), due(heldUntilNs, nowNs)));
    }

    /** Keeps the last recorded picture until then. Does nothing before the first one. */
    void holdUntil(long untilNs) {
        if (nextDueNs != Long.MIN_VALUE) heldUntilNs = untilNs;
    }

    private static long due(long atNs, long nowNs) {
        return atNs == Long.MIN_VALUE ? 0 : atNs - nowNs;
    }
}
