package com.ss.Misty_Screen_Recoder_lite;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.hbisoft.hbrecorder.HBRecorderCodecInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The five Custom quality choices: which values this device's encoder supports,
 * and the saved ones. {@link RecordingSettings} applies them when recording.
 * Values are saved as the labels earlier versions used.
 */
final class CustomQuality {
    static final String ENCODER = RecordingSettings.KEY_ADV_ENCODER;
    static final String RESOLUTION = RecordingSettings.KEY_ADV_RESOLUTION;
    static final String FRAMERATE = RecordingSettings.KEY_ADV_FRAMERATE;
    static final String BITRATE = RecordingSettings.KEY_ADV_BITRATE;
    static final String FORMAT = RecordingSettings.KEY_ADV_OUTPUT_FORMAT;

    /** Encoder first: the other lists depend on it. */
    static final String[] KEYS = {ENCODER, RESOLUTION, FRAMERATE, BITRATE, FORMAT};

    private static final String H264 = "H.264 (Best Compatibility)";
    private static final String H265 = "H.265 (Better Compression)";

    private CustomQuality() {}

    static String get(Context context, String key) {
        return prefs(context).getString(key, defaultValue(key));
    }

    static void set(Context context, String key, String value) {
        prefs(context).edit().putString(key, value).apply();
        keepSupported(context);
    }

    /** Replaces saved values the device can't record with, so what is shown is what is used. */
    static void keepSupported(Context context) {
        for (String key : KEYS) {
            String saved = get(context, key);
            String usable = closest(options(context, key), saved);
            if (!usable.equals(saved)) prefs(context).edit().putString(key, usable).apply();
        }
    }

    /** "H.264", "720p", "30 fps", "4 Mbps", "MP4". */
    static String display(String key, String value) {
        if (FRAMERATE.equals(key)) return value + " fps";
        int note = value.indexOf(" (");
        return note > 0 ? value.substring(0, note) : value;
    }

    static String summary(Context context) {
        StringBuilder sb = new StringBuilder();
        for (String key : new String[]{RESOLUTION, FRAMERATE, BITRATE, ENCODER, FORMAT}) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(display(key, get(context, key)));
        }
        return sb.toString();
    }

    /** Values the chosen encoder supports; never empty. */
    static String[] options(Context context, String key) {
        HBRecorderCodecInfo codecs = new HBRecorderCodecInfo();
        if (ENCODER.equals(key)) {
            // Some phones only have a software H.265 encoder that is too small for a screen
            return codecs.isSizeSupported(720, 1280, "video/hevc")
                    ? new String[]{H264, H265} : new String[]{H264};
        }
        if (FORMAT.equals(key)) return new String[]{"MP4 (Best Quality)", "3GP (Small File Size)"};

        String mime = "HEVC".equals(RecordingSettings.toTechnicalEncoder(get(context, ENCODER)))
                ? "video/hevc" : "video/avc";
        List<String> supported = new ArrayList<>();
        if (RESOLUTION.equals(key)) {
            for (String label : new String[]{"480p", "720p", "1080p", "1440p", "2160p"}) {
                int[] wh = RecordingSettings.orientedSize(RecordingSettings.resolutionShortSide(label), true);
                if (codecs.isSizeSupported(wh[0], wh[1], mime)) supported.add(label);
            }
        } else if (FRAMERATE.equals(key)) {
            int[] wh = RecordingSettings.orientedSize(
                    RecordingSettings.resolutionShortSide(get(context, RESOLUTION)), true);
            double max = codecs.getMaxSupportedFrameRate(wh[0], wh[1], mime);
            for (String label : new String[]{"24", "30", "60"}) {
                if (Integer.parseInt(label) <= max) supported.add(label);
            }
        } else {
            int max = codecs.getMaxSupportedBitrate(mime);
            for (String label : new String[]{"2 Mbps", "4 Mbps", "8 Mbps", "16 Mbps", "32 Mbps"}) {
                if (RecordingSettings.parseLeadingInt(label, 0) * 1_000_000 <= max) supported.add(label);
            }
        }
        if (supported.isEmpty()) supported.add(defaultValue(key));
        return supported.toArray(new String[0]);
    }

    /** The value itself, else the largest smaller number, else the first option. */
    static String closest(String[] options, String value) {
        if (Arrays.asList(options).contains(value)) return value;
        int wanted = RecordingSettings.parseLeadingInt(value, 0);
        String best = options[0];
        for (String option : options) {
            if (wanted > 0 && RecordingSettings.parseLeadingInt(option, 0) <= wanted) best = option;
        }
        return best;
    }

    // The same values RecordingSettings falls back to
    private static String defaultValue(String key) {
        if (ENCODER.equals(key)) return H264;
        if (RESOLUTION.equals(key)) return "720p";
        if (FRAMERATE.equals(key)) return "30";
        if (BITRATE.equals(key)) return "4 Mbps";
        return "MP4 (Best Quality)";
    }

    private static SharedPreferences prefs(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }
}
