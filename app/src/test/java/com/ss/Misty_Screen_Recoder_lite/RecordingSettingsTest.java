package com.ss.Misty_Screen_Recoder_lite;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Pure-JVM checks for the label parsing that feeds the recorder. */
public class RecordingSettingsTest {

    @Test
    public void parseLeadingInt_readsNumberPrefix() {
        assertEquals(8, RecordingSettings.parseLeadingInt("8 Mbps", 4));
        assertEquals(1080, RecordingSettings.parseLeadingInt("1080p", 720));
        assertEquals(60, RecordingSettings.parseLeadingInt("60", 30));
        assertEquals(4, RecordingSettings.parseLeadingInt("Auto", 4));
        assertEquals(30, RecordingSettings.parseLeadingInt(null, 30));
    }

    @Test
    public void resolutionShortSide_rejectsUnknownLabels() {
        assertEquals(1080, RecordingSettings.resolutionShortSide("1080p"));
        assertEquals(480, RecordingSettings.resolutionShortSide("480p"));
        assertEquals(720, RecordingSettings.resolutionShortSide("999p"));
        assertEquals(720, RecordingSettings.resolutionShortSide("1280x720 legacy"));
    }

    @Test
    public void orientedSize_matchesScreenOrientation() {
        assertArrayEquals(new int[]{1080, 1920}, RecordingSettings.orientedSize(1080, true));
        assertArrayEquals(new int[]{1920, 1080}, RecordingSettings.orientedSize(1080, false));
        assertArrayEquals(new int[]{360, 640}, RecordingSettings.orientedSize(360, true));
        assertArrayEquals(new int[]{480, 854}, RecordingSettings.orientedSize(480, true));
    }

    @Test
    public void screenShapedSize_followsScreenAspect() {
        assertArrayEquals(new int[]{720, 1600}, RecordingSettings.screenShapedSize(720, true, 1080, 2400));
        assertArrayEquals(new int[]{1600, 720}, RecordingSettings.screenShapedSize(720, false, 2400, 1080));
        assertArrayEquals(new int[]{720, 1280}, RecordingSettings.screenShapedSize(720, true, 1080, 1920));
        assertArrayEquals(new int[]{720, 1280}, RecordingSettings.screenShapedSize(720, true, 0, 0));
    }

    @Test
    public void encoderAndFormatLabels_mapToRecorderValues() {
        assertEquals("H264", RecordingSettings.toTechnicalEncoder("H.264 (Best Compatibility)"));
        assertEquals("H264", RecordingSettings.toTechnicalEncoder("VP8 (Web Optimized)"));
        assertEquals("H264", RecordingSettings.toTechnicalEncoder("H.263 (Legacy Support)"));
        assertEquals("HEVC", RecordingSettings.toTechnicalEncoder("H.265 (Better Compression)"));

        assertEquals("MPEG_4", RecordingSettings.toTechnicalFormat("MP4 (Best Quality)"));
        assertEquals("MPEG_4", RecordingSettings.toTechnicalFormat("WebM (Web Optimized)"));
        assertEquals("THREE_GPP", RecordingSettings.toTechnicalFormat("3GP (Small File Size)"));
        // Raw formats the recorder can't put in the gallery fall back to MP4
        assertEquals("MPEG_4", RecordingSettings.toTechnicalFormat("MPEG_2_TS"));
        assertEquals("video/3gpp", RecordingSettings.mimeFor("THREE_GPP"));
    }

    @Test
    public void fixedQualities_smallMakesTheSmallestFile() {
        int[] p720 = {720, 1280};
        // Smooth keeps the bitrate the old HD option had
        assertEquals(4_608_000, RecordingSettings.bitrateFor(RecordingSettings.QUALITY_SMOOTH, p720));
        assertEquals(2_304_000, RecordingSettings.bitrateFor(RecordingSettings.QUALITY_SMALL, p720));
        assertEquals(6_220_800, RecordingSettings.bitrateFor(RecordingSettings.QUALITY_SHARP, new int[]{1080, 1920}));
    }

    @Test
    public void sharpShortSide_isTheScreensOwnUpTo1440() {
        assertEquals(1080, RecordingSettings.sharpShortSide(1080, 2400));
        assertEquals(1080, RecordingSettings.sharpShortSide(2400, 1080));
        assertEquals(1344, RecordingSettings.sharpShortSide(1344, 2992));
        assertEquals(1440, RecordingSettings.sharpShortSide(2160, 3840));
        assertEquals(720, RecordingSettings.sharpShortSide(720, 1600));
    }

    @Test
    public void shortSideFor_keepsTheScreensShape() {
        assertEquals(864, RecordingSettings.shortSideFor(1920, 1080, 2400));
        assertArrayEquals(new int[]{864, 1920}, RecordingSettings.screenShapedSize(864, true, 1080, 2400));
        assertEquals(1072, RecordingSettings.shortSideFor(1920, 1080, 1920));
        assertEquals(0, RecordingSettings.shortSideFor(1920, 0, 0));
    }

    @Test
    public void oldTabs_becomeOneQualityChoice() {
        assertEquals("custom", RecordingSettings.qualityFromOldPrefs("advanced", true));
        assertEquals("smooth", RecordingSettings.qualityFromOldPrefs("quick", true));
        assertEquals("small", RecordingSettings.qualityFromOldPrefs("quick", false));
        assertEquals("smooth", RecordingSettings.qualityFromOldPrefs(null, true)); // fresh install
    }

    @Test
    public void customChoices_fallBackToTheNearestSupportedOne() {
        String[] res = {"480p", "720p", "1080p"};
        assertEquals("1080p", CustomQuality.closest(res, "1080p"));
        assertEquals("1080p", CustomQuality.closest(res, "2160p"));
        assertEquals("480p", CustomQuality.closest(new String[]{"480p"}, "720p"));
        assertEquals("720p", CustomQuality.closest(new String[]{"720p"}, "480p"));
        assertEquals("MP4 (Best Quality)", CustomQuality.closest(new String[]{"MP4 (Best Quality)"}, "WebM"));
    }

    @Test
    public void recordedAt_isReadFromTheFileName() {
        long at = RecordingItem.recordedAt("2026-12-23-10-22-05.mp4", 5);
        assertEquals(at, RecordingItem.recordedAt("Recovered-2026-12-23-10-22-05.mp4", 5));
        assertEquals(at, RecordingItem.recordedAt("2026-12-23-10-22-05_trimmed_1798000000000.mp4", 5));
        assertEquals(5, RecordingItem.recordedAt("holiday.mp4", 5));
        assertEquals(5, RecordingItem.recordedAt(null, 5));
    }

    @Test
    public void audioSourceLabels_mapToRecorderValues() {
        assertEquals("SYSTEM", RecordingSettings.mapAudioSourceName("System audio"));
        assertEquals("SYSTEM_AND_MIC", RecordingSettings.mapAudioSourceName("System + Mic"));
        assertEquals("MIC", RecordingSettings.mapAudioSourceName("Microphone"));
        assertEquals("MIC", RecordingSettings.mapAudioSourceName(null));
        assertEquals("VOICE_CALL", RecordingSettings.mapAudioSourceName("Voice Call"));
    }
}
