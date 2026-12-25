package com.ss.Misty_Screen_Recoder_lite;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReviewPromptTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final long LONG_AGO = NOW - 10 * ReviewPrompt.MIN_BETWEEN_MS;

    @Test
    public void asksOnlyAfterEnoughUse() {
        assertTrue(ReviewPrompt.isDue(3, LONG_AGO, 0, NOW));
        assertFalse(ReviewPrompt.isDue(2, LONG_AGO, 0, NOW));
        assertFalse(ReviewPrompt.isDue(3, NOW - ReviewPrompt.MIN_INSTALLED_MS + 1, 0, NOW));
        assertTrue(ReviewPrompt.isDue(3, NOW - ReviewPrompt.MIN_INSTALLED_MS, 0, NOW));
    }

    @Test
    public void waitsBetweenAsks() {
        assertFalse(ReviewPrompt.isDue(3, LONG_AGO, NOW - 1, NOW));
        assertFalse(ReviewPrompt.isDue(3, LONG_AGO, NOW - ReviewPrompt.MIN_BETWEEN_MS + 1, NOW));
        assertTrue(ReviewPrompt.isDue(3, LONG_AGO, NOW - ReviewPrompt.MIN_BETWEEN_MS, NOW));
    }
}
