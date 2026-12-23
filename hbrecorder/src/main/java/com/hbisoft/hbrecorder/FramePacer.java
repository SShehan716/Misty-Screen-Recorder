package com.hbisoft.hbrecorder;

/** Decides which frames to keep so the output never exceeds a frame rate. */
final class FramePacer {
    private final long intervalNs;
    private final long toleranceNs;
    private long nextDueNs = Long.MIN_VALUE;

    FramePacer(int fps) {
        intervalNs = 1_000_000_000L / Math.max(1, fps);
        // Display frames jitter around the vsync grid; without slack a 60 Hz
        // source recorded at 60 fps would lose every frame that is a bit early.
        toleranceNs = intervalNs / 8;
    }

    /** True if the frame should be recorded. */
    boolean accept(long timestampNs) {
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
        return nextDueNs == Long.MIN_VALUE ? 0 : Math.max(0, nextDueNs - nowNs);
    }
}
