package com.ss.Misty_Screen_Recoder_lite;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FloatingDockFormatTest {
    @Test
    public void formatElapsed_minutesThenHours() {
        assertEquals("00:00", FloatingDockService.formatElapsed(0));
        assertEquals("00:59", FloatingDockService.formatElapsed(59_999));
        assertEquals("02:13", FloatingDockService.formatElapsed(133_000));
        assertEquals("1:00:05", FloatingDockService.formatElapsed(3_605_000));
    }
}
