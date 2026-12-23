package com.ss.Misty_Screen_Recoder_lite;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PinManagerTest {

    @Test
    public void lockDuration_growsAfterFiveWrongPins() {
        assertEquals(0, PinManager.lockDurationMs(0));
        assertEquals(0, PinManager.lockDurationMs(4));
        assertEquals(30_000, PinManager.lockDurationMs(5));
        assertEquals(60_000, PinManager.lockDurationMs(6));
        assertEquals(3_600_000, PinManager.lockDurationMs(12));
        assertEquals(3_600_000, PinManager.lockDurationMs(1000));
    }
}
