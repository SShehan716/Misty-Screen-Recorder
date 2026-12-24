package com.ss.Misty_Screen_Recoder_lite;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.hardware.display.DisplayManager;
import android.media.MediaCodecInfo;
import android.util.DisplayMetrics;
import android.view.Display;

import androidx.preference.PreferenceManager;

import android.os.Build;

import com.hbisoft.hbrecorder.HBRecorder;
import com.hbisoft.hbrecorder.HBRecorderCodecInfo;

/**
 * Single source of truth for the user's saved recording quality.
 *
 * Both the in-app START button and the Quick Settings tile read the persisted
 * choices from here, so a recording started from either place uses the same
 * quality without the user having to pick it again.
 *
 * All values live in the default SharedPreferences. The "saved_*" keys hold the
 * Custom quality choices; {@link CustomQuality} lists and edits them.
 */
public final class RecordingSettings {

    /** 60 fps at 720p, for games. */
    public static final String QUALITY_SMOOTH = "smooth";
    /** The screen's own resolution at 30 fps, for apps and text. */
    public static final String QUALITY_SHARP = "sharp";
    /** 720p at 30 fps. */
    public static final String QUALITY_SMALL = "small";
    /** The user's own "saved_*" choices. */
    public static final String QUALITY_CUSTOM = "custom";

    static final String KEY_QUALITY = "record_quality";
    // Before v5: a Quick/Advanced mode plus an HD flag
    private static final String OLD_KEY_MODE = "record_settings_mode";
    private static final String OLD_KEY_QUICK_HD = "quick_quality_hd";
    static final String KEY_AUDIO_ENABLED = "audio_enabled";

    static final String KEY_ADV_ENCODER = "saved_encoder";
    static final String KEY_ADV_RESOLUTION = "saved_resolution";
    static final String KEY_ADV_FRAMERATE = "saved_framerate";
    static final String KEY_ADV_BITRATE = "saved_bitrate";
    static final String KEY_ADV_OUTPUT_FORMAT = "saved_output_format";
    static final String KEY_ADV_AUDIO_SOURCE = "saved_audio_source";

    private static final String KEY_SCHEMA = "record_settings_schema";
    private static final int SCHEMA_VERSION = 5;

    private RecordingSettings() {}

    /**
     * One-time cleanup for upgrades. Before v2 the Advanced fragment wrote every
     * dropdown whenever the encoder or audio source changed, but never restored
     * them, so saved resolution/fps/bitrate/format were usually just the first
     * list entries (e.g. 480p / 2 Mbps) and were ignored at record time anyway.
     * Now that they are honored, drop them rather than silently downgrade quality.
     */
    public static void migrate(Context context) {
        SharedPreferences p = prefs(context);
        int schema = p.getInt(KEY_SCHEMA, 1);
        if (schema >= SCHEMA_VERSION) return;
        SharedPreferences.Editor e = p.edit();
        if (schema < 2) {
            e.remove(KEY_ADV_RESOLUTION)
                    .remove(KEY_ADV_FRAMERATE)
                    .remove(KEY_ADV_BITRATE)
                    .remove(KEY_ADV_OUTPUT_FORMAT);
        }
        if (schema < 3) {
            // v3: MainActivity's hidden duplicate settings UI is gone. Its prefs
            // file and the Advanced tab's second audio flag were never read for
            // recording; "audio_enabled" is the only audio on/off setting.
            e.remove("saved_audio_enabled");
            context.getSharedPreferences("ScreenRecorderSettings", Context.MODE_PRIVATE)
                    .edit().clear().apply();
            context.getSharedPreferences("AppPreferences", Context.MODE_PRIVATE)
                    .edit().remove("hasAudioPermissions").apply();
        }
        if (schema < 4) {
            // v4: WebM/VP8 is gone (the recorder's AAC audio can't be stored in it).
            // H.263 is too: it can't encode even the smallest size offered (480p).
            String encoder = p.getString(KEY_ADV_ENCODER, "");
            if (encoder.contains("VP8") || encoder.contains("H.263")) e.remove(KEY_ADV_ENCODER);
            if (p.getString(KEY_ADV_OUTPUT_FORMAT, "").contains("WebM")) e.remove(KEY_ADV_OUTPUT_FORMAT);
        }
        if (schema < 5) {
            // v5: one Quality choice instead of the Quick/Advanced tabs
            if (!p.contains(KEY_QUALITY)) {
                e.putString(KEY_QUALITY, qualityFromOldPrefs(
                        p.getString(OLD_KEY_MODE, null), p.getBoolean(OLD_KEY_QUICK_HD, true)));
            }
            e.remove(OLD_KEY_MODE).remove(OLD_KEY_QUICK_HD);
        }
        e.putInt(KEY_SCHEMA, SCHEMA_VERSION).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    static String qualityFromOldPrefs(String mode, boolean hd) {
        if ("advanced".equals(mode)) return QUALITY_CUSTOM;
        return hd ? QUALITY_SMOOTH : QUALITY_SMALL;
    }

    /** One of the QUALITY_ values. */
    public static String getQuality(Context context) {
        String saved = prefs(context).getString(KEY_QUALITY, QUALITY_SMOOTH);
        switch (saved) {
            case QUALITY_SHARP: case QUALITY_SMALL: case QUALITY_CUSTOM:
                return saved;
            default:
                return QUALITY_SMOOTH;
        }
    }

    public static void setQuality(Context context, String quality) {
        prefs(context).edit().putString(KEY_QUALITY, quality).apply();
    }

    public static boolean isAudioEnabled(Context context) {
        return prefs(context).getBoolean(KEY_AUDIO_ENABLED, true);
    }

    public static void setAudioEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_AUDIO_ENABLED, enabled).apply();
    }

    /** "Floating controls: Show / Hide" while recording. Key predates RecordingSettings. */
    static final String KEY_DOCK_ENABLED = "key_floating_dock_enabled";

    public static boolean isDockEnabled(Context context) {
        return prefs(context).getBoolean(KEY_DOCK_ENABLED, true);
    }

    public static void setDockEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_DOCK_ENABLED, enabled).apply();
    }

    /**
     * Applies every saved setting to the recorder. Call right before
     * {@code hbRecorder.startScreenRecording(...)}.
     *
     * @return the MIME type of the output, for the MediaStore entry.
     */
    public static String applyTo(Context context, HBRecorder recorder) {
        SharedPreferences p = prefs(context);
        recorder.isAudioEnabled(p.getBoolean(KEY_AUDIO_ENABLED, true));
        recorder.setAudioSource(mapAudioSourceName(
                p.getString(KEY_ADV_AUDIO_SOURCE, "Microphone")));
        recorder.setAudioBitrate(AUDIO_BITRATE);
        recorder.setAudioSamplingRate(44100);
        // Explicit bitrate/fps; without this HBRecorder ignores them.
        recorder.enableCustomSettings();

        Video v = resolveVideo(context);
        recorder.setVideoEncoder(v.encoder);
        recorder.setOutputFormat(v.format);
        setDimensions(recorder, v.size);
        recorder.recordHDVideo(Math.min(v.size[0], v.size[1]) >= 720);
        recorder.setVideoFrameRate(v.fps);
        recorder.setVideoBitrate(v.bitrate);
        return mimeFor(v.format);
    }

    private static final int AUDIO_BITRATE = 128000;

    private static final class Video {
        String encoder = "H264";
        String format = "MPEG_4";
        int[] size; // {width, height}
        int fps;
        int bitrate;
    }

    /** The video settings the saved quality stands for on this device. */
    private static Video resolveVideo(Context context) {
        SharedPreferences p = prefs(context);
        boolean portrait = context.getResources().getConfiguration().orientation
                != Configuration.ORIENTATION_LANDSCAPE;
        Video v = new Video();
        switch (getQuality(context)) {
            case QUALITY_CUSTOM:
                v.format = toTechnicalFormat(p.getString(KEY_ADV_OUTPUT_FORMAT, "MP4"));
                v.encoder = toTechnicalEncoder(p.getString(KEY_ADV_ENCODER, "H.264"));
                v.size = recordingSize(context,
                        resolutionShortSide(p.getString(KEY_ADV_RESOLUTION, "720p")), portrait, v.encoder);
                v.fps = parseLeadingInt(p.getString(KEY_ADV_FRAMERATE, "30"), 30);
                v.bitrate = parseLeadingInt(p.getString(KEY_ADV_BITRATE, "4 Mbps"), 4) * 1_000_000;
                break;
            case QUALITY_SHARP:
                v.size = sharpSize(context, portrait);
                v.fps = 30;
                v.bitrate = bitrateFor(QUALITY_SHARP, v.size);
                break;
            case QUALITY_SMALL:
                v.size = recordingSize(context, 720, portrait, v.encoder);
                v.fps = 30;
                v.bitrate = bitrateFor(QUALITY_SMALL, v.size);
                break;
            default:
                v.size = recordingSize(context, 720, portrait, v.encoder);
                v.fps = 60;
                v.bitrate = bitrateFor(QUALITY_SMOOTH, v.size);
                break;
        }
        return v;
    }

    /**
     * Bitrate for the fixed qualities, from the frame's pixels: about 5.8, 7.8
     * and 2.9 Mbps for Smooth, Sharp and Small on a 1080x2400 screen.
     */
    static int bitrateFor(String quality, int[] size) {
        int pixels = size[0] * size[1];
        if (QUALITY_SHARP.equals(quality)) return 3 * pixels;
        return QUALITY_SMALL.equals(quality) ? 5 * pixels / 2 : 5 * pixels;
    }

    /**
     * Roughly how many seconds of recording fit in the free space with the saved
     * settings. Asks the encoder what it supports, so call it off the main thread.
     */
    public static long estimateSecondsLeft(Context context, long freeBytes) {
        boolean audio = isAudioEnabled(context);
        long bits = resolveVideo(context).bitrate + (audio ? AUDIO_BITRATE : 0);
        // System audio is saved from a temporary copy of the same size
        boolean needsCopy = audio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && mapAudioSourceName(getAudioSource(context)).startsWith("SYSTEM");
        return Math.max(0, freeBytes) * 8 / bits / (needsCopy ? 2 : 1);
    }

    /**
     * Safe, widely supported settings for the one-off retry after a
     * SETTINGS_ERROR: H.264/MP4, 720p in the screen's orientation, 30 fps,
     * 4 Mbps, microphone audio. Does not overwrite the user's saved choices.
     *
     * @return the MIME type of the output.
     */
    public static String applySafeDefaults(Context context, HBRecorder recorder) {
        boolean portrait = context.getResources().getConfiguration().orientation
                != Configuration.ORIENTATION_LANDSCAPE;
        recorder.isAudioEnabled(prefs(context).getBoolean(KEY_AUDIO_ENABLED, true));
        recorder.setAudioSource("MIC");
        recorder.setAudioBitrate(128000);
        recorder.setAudioSamplingRate(44100);
        recorder.enableCustomSettings();
        recorder.setVideoEncoder("H264");
        recorder.setOutputFormat("MPEG_4");
        recorder.recordHDVideo(true);
        setDimensions(recorder, orientedSize(720, portrait));
        recorder.setVideoFrameRate(30);
        recorder.setVideoBitrate(4_000_000);
        return "video/mp4";
    }

    /** Audio source values, as saved. System audio needs Android 10+. */
    public static String[] getAudioSourceOptions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return new String[]{"Microphone", "System audio", "System + Mic"};
        }
        return new String[]{"Microphone"};
    }

    public static String getAudioSource(Context context) {
        return prefs(context).getString(KEY_ADV_AUDIO_SOURCE, "Microphone");
    }

    public static void setAudioSource(Context context, String label) {
        prefs(context).edit().putString(KEY_ADV_AUDIO_SOURCE, label).apply();
    }

    /** Maps an audio label to the value HBRecorder expects. */
    public static String mapAudioSourceName(String displayName) {
        if (displayName == null) return "MIC";
        switch (displayName) {
            case "System audio":
                return "SYSTEM";
            case "System + Mic":
                return "SYSTEM_AND_MIC";
            case "Voice Call": // legacy saved value
                return "VOICE_CALL";
            case "Default": // legacy saved value
                return "DEFAULT";
            case "Microphone":
            default:
                return "MIC";
        }
    }

    /**
     * Frame size with the screen's own shape, so there are no black bars.
     * Falls back to 16:9 when the encoder can't handle it (some budget phones
     * stop at 1920x1088).
     */
    private static int[] recordingSize(Context context, int shortSide, boolean portrait, String encoder) {
        DisplayMetrics m = screenMetrics(context);
        int[] fallback = orientedSize(shortSide, portrait);
        if (m == null) return fallback;
        int[] size = screenShapedSize(shortSide, portrait, m.widthPixels, m.heightPixels);
        return isEncodable(size, "HEVC".equals(encoder) ? "video/hevc" : "video/avc") ? size : fallback;
    }

    /**
     * The screen's own resolution (at most 1440p), or the largest frame of the same
     * shape the encoder takes. Many phones stop at 1920 pixels on the long side.
     */
    private static int[] sharpSize(Context context, boolean portrait) {
        DisplayMetrics m = screenMetrics(context);
        if (m != null) {
            int own = sharpShortSide(m.widthPixels, m.heightPixels);
            int fits1920 = shortSideFor(1920, m.widthPixels, m.heightPixels);
            for (int shortSide : new int[]{own, 1080, fits1920}) {
                if (shortSide > own || shortSide <= 720) continue;
                int[] size = screenShapedSize(shortSide, portrait, m.widthPixels, m.heightPixels);
                if (isEncodable(size, "video/avc")) return size;
            }
        }
        return recordingSize(context, 720, portrait, "H264");
    }

    /** The short side (a multiple of 16) of a screen-shaped frame with this long side. */
    static int shortSideFor(int longSide, int screenW, int screenH) {
        return longSide * Math.min(screenW, screenH) / Math.max(1, Math.max(screenW, screenH)) / 16 * 16;
    }

    static int sharpShortSide(int screenW, int screenH) {
        return Math.min(1440, Math.min(screenW, screenH)) / 8 * 8;
    }

    private static DisplayMetrics screenMetrics(Context context) {
        DisplayManager dm = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
        Display display = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
        if (display == null) return null;
        DisplayMetrics m = new DisplayMetrics();
        display.getRealMetrics(m);
        return m;
    }

    /** {width, height} with the given short side and the screen's aspect ratio. */
    static int[] screenShapedSize(int shortSide, boolean portrait, int screenW, int screenH) {
        int screenShort = Math.min(screenW, screenH);
        int screenLong = Math.max(screenW, screenH);
        if (screenShort <= 0) return orientedSize(shortSide, portrait);
        // Multiples of 16 (one macroblock): some encoders corrupt the edge otherwise
        int longSide = Math.round((float) shortSide * screenLong / screenShort / 16f) * 16;
        return portrait ? new int[]{shortSide, longSide} : new int[]{longSide, shortSide};
    }

    private static boolean isEncodable(int[] size, String mime) {
        try {
            // MediaRecorder uses the first encoder listed for the type
            MediaCodecInfo codec = new HBRecorderCodecInfo().selectVideoCodec(mime);
            return codec != null && codec.getCapabilitiesForType(mime).getVideoCapabilities()
                    .isSizeSupported(size[0], size[1]);
        } catch (Exception e) {
            return false;
        }
    }

    private static void setDimensions(HBRecorder recorder, int[] wh) {
        // HBRecorder.setScreenDimensions takes (height, width).
        recorder.setScreenDimensions(wh[1], wh[0]);
    }

    /** Returns {width, height} for a 16:9 frame matching the screen orientation. */
    static int[] orientedSize(int shortSide, boolean portrait) {
        int longSide = shortSide == 480 ? 854 : Math.round(shortSide * 16f / 9f);
        return portrait ? new int[]{shortSide, longSide} : new int[]{longSide, shortSide};
    }

    static int resolutionShortSide(String label) {
        int value = parseLeadingInt(label, 720);
        switch (value) {
            case 480: case 720: case 1080: case 1440: case 2160:
                return value;
            default:
                return 720;
        }
    }

    static int parseLeadingInt(String s, int fallback) {
        if (s == null) return fallback;
        StringBuilder digits = new StringBuilder();
        for (char c : s.trim().toCharArray()) {
            if (Character.isDigit(c)) digits.append(c);
            else break;
        }
        try {
            return digits.length() == 0 ? fallback : Integer.parseInt(digits.toString());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    static String toTechnicalEncoder(String label) {
        if (label == null) return "H264";
        if (label.contains("H.265") || label.contains("H265") || label.contains("HEVC")) return "HEVC";
        return "H264";
    }

    static String toTechnicalFormat(String label) {
        if (label == null) return "MPEG_4";
        if (label.contains("3GP") || label.contains("THREE_GPP")) return "THREE_GPP";
        return "MPEG_4";
    }

    static String mimeFor(String technicalFormat) {
        switch (technicalFormat) {
            case "THREE_GPP": return "video/3gpp";
            default: return "video/mp4";
        }
    }
}
