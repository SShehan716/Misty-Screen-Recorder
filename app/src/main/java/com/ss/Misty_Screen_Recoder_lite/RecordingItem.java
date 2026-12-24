package com.ss.Misty_Screen_Recoder_lite;

import android.content.Context;
import android.net.Uri;
import android.text.format.DateUtils;
import android.text.format.Formatter;

import java.io.File;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A video shown in the recordings library or the vault list. */
public class RecordingItem {
    // RecordingController names files this way; trimmed and recovered copies keep it
    private static final Pattern NAME_DATE = Pattern.compile("[0-9]{4}(-[0-9]{2}){5}");

    public Uri uri;                       // MediaStore uri (gallery items)
    public File file;                     // vault file (vault items)
    public VaultManager.VaultItem vaultItem; // set for vault items
    public String displayName;
    public long durationMs;
    public long sizeBytes;
    public long dateAddedMs;
    public boolean encrypted;

    public boolean isVaultItem() {
        return vaultItem != null;
    }

    /** "Today, 10:22", "Yesterday, 21:40", "20 Dec, 14:30"; the file name if there is no date. */
    public String title(Context context) {
        long at = recordedAt(displayName, dateAddedMs);
        if (at <= 0) return displayName;
        if (DateUtils.isToday(at)) {
            return context.getString(R.string.date_today, time(context, at));
        }
        if (DateUtils.isToday(at + DateUtils.DAY_IN_MILLIS)) {
            return context.getString(R.string.date_yesterday, time(context, at));
        }
        return DateUtils.formatDateTime(context, at, DateUtils.FORMAT_SHOW_DATE
                | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_MONTH);
    }

    /** Size, plus what sets this copy apart. */
    public String details(Context context) {
        StringBuilder sb = new StringBuilder();
        if (sizeBytes > 0) sb.append(Formatter.formatShortFileSize(context, sizeBytes));
        if (displayName != null && displayName.contains("_trimmed_")) {
            append(sb, context.getString(R.string.detail_trimmed));
        }
        if (isVaultItem()) {
            append(sb, context.getString(encrypted ? R.string.detail_encrypted : R.string.detail_hidden));
        }
        return sb.toString();
    }

    /** "0:42", "12:36", "1:02:03". */
    static String duration(long ms) {
        String text = DateUtils.formatElapsedTime(ms / 1000);
        return text.length() == 5 && text.startsWith("0") ? text.substring(1) : text;
    }

    private static void append(StringBuilder sb, String text) {
        if (sb.length() > 0) sb.append(", ");
        sb.append(text);
    }

    private static String time(Context context, long at) {
        return DateUtils.formatDateTime(context, at, DateUtils.FORMAT_SHOW_TIME);
    }

    /** When it was recorded, from the file name; hiding or restoring a video changes its added date. */
    static long recordedAt(String name, long fallback) {
        if (name == null) return fallback;
        Matcher m = NAME_DATE.matcher(name);
        if (!m.find()) return fallback;
        try {
            return new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.US).parse(m.group()).getTime();
        } catch (ParseException e) {
            return fallback;
        }
    }
}
