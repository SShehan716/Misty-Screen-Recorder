package com.hbisoft.hbrecorder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FramePacerTest {

    private static int kept(int sourceHz, int fps, long jitterNs) {
        FramePacer pacer = new FramePacer(fps);
        int kept = 0;
        for (int i = 0; i < sourceHz * 10; i++) {
            long t = 5_000_000_000L + i * 1_000_000_000L / sourceHz + (i % 2 == 0 ? jitterNs : -jitterNs);
            if (pacer.accept(t)) kept++;
        }
        return kept;
    }

    @Test
    public void limitsToTheChosenRate() {
        assertEquals(300, kept(60, 30, 0), 1);
        assertEquals(240, kept(60, 24, 0), 1);
        assertEquals(600, kept(120, 60, 0), 1);
        assertEquals(300, kept(90, 30, 0), 1);
    }

    @Test
    public void keepsEveryFrameAtTheSameRateDespiteJitter() {
        assertEquals(600, kept(60, 60, 0), 1);
        assertEquals(600, kept(60, 60, 900_000), 1);
    }

    @Test
    public void holdKeepsTheLastPictureThenGoesOn() {
        FramePacer pacer = new FramePacer(30);
        pacer.holdUntil(1_000_000_000L); // nothing recorded yet: must not delay the first frame
        assertTrue(pacer.accept(0));
        pacer.holdUntil(1_000_000_000L);
        assertFalse(pacer.accept(500_000_000L));
        assertEquals(500_000_000L, pacer.untilDueNs(500_000_000L));
        assertTrue(pacer.accept(1_000_000_000L));
        assertFalse(pacer.accept(1_010_000_000L));
        assertTrue(pacer.accept(1_033_333_334L));
    }

    @Test
    public void slowSourceIsUntouchedAndIdleTimeIsNotCaughtUp() {
        assertEquals(150, kept(15, 30, 0));
        FramePacer pacer = new FramePacer(30);
        assertTrue(pacer.accept(0));
        assertTrue(pacer.accept(10_000_000_000L));
        assertEquals(33_333_333L, pacer.untilDueNs(10_000_000_000L));
    }
}
