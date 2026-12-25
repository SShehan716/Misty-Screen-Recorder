package com.ss.Misty_Screen_Recoder_lite;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.Toast;

import androidx.preference.PreferenceManager;

import com.google.android.play.core.review.ReviewManager;
import com.google.android.play.core.review.ReviewManagerFactory;

import java.util.concurrent.TimeUnit;

/**
 * Asks for a Play Store rating with Google's own in-app card. Play never tells us
 * whether the user has rated, and may decide not to show the card, so nothing may
 * depend on it appearing. Google's rules: no question of our own first ("Do you
 * like the app?"), and no button that opens the card. "Rate this app" in Settings
 * opens the store page instead.
 */
final class ReviewPrompt {
    static final int MIN_RECORDINGS = 3;
    static final long MIN_INSTALLED_MS = TimeUnit.DAYS.toMillis(3);
    static final long MIN_BETWEEN_MS = TimeUnit.DAYS.toMillis(30);

    private static final String KEY_RECORDINGS = "review_recordings_saved";
    private static final String KEY_LAST_ASKED = "review_last_asked";
    private static final String TAG = "ReviewPrompt";

    // The user has just watched a recording of theirs, and it played fine
    private static boolean goodMoment = false;

    private ReviewPrompt() {}

    static void onRecordingSaved(Context context) {
        SharedPreferences p = prefs(context);
        int count = p.getInt(KEY_RECORDINGS, 0);
        if (count < MIN_RECORDINGS) p.edit().putInt(KEY_RECORDINGS, count + 1).apply();
    }

    static void onRecordingWatched() {
        goodMoment = true;
    }

    /** Call when the home screen is shown and nothing is being recorded. */
    static void maybeAsk(Activity activity) {
        if (!goodMoment) return;
        goodMoment = false;
        SharedPreferences p = prefs(activity);
        if (!isDue(p.getInt(KEY_RECORDINGS, 0), installedAt(activity),
                p.getLong(KEY_LAST_ASKED, 0), System.currentTimeMillis())) return;

        ReviewManager manager = ReviewManagerFactory.create(activity);
        manager.requestReviewFlow().addOnCompleteListener(activity, request -> {
            if (!request.isSuccessful()) { // e.g. no Play Store; try again another time
                LogUtils.w(TAG, "Review not available: " + request.getException());
                return;
            }
            // Not over a dialog, another app or a recording started in the meantime
            if (activity.isFinishing() || !activity.hasWindowFocus()
                    || RecordingController.get(activity).isRecording()) return;
            p.edit().putLong(KEY_LAST_ASKED, System.currentTimeMillis()).apply();
            LogUtils.d(TAG, "Asking Play to show the review card");
            manager.launchReviewFlow(activity, request.getResult());
        });
    }

    static boolean isDue(int recordings, long installedAt, long lastAsked, long now) {
        return recordings >= MIN_RECORDINGS
                && now - installedAt >= MIN_INSTALLED_MS
                && (lastAsked == 0 || now - lastAsked >= MIN_BETWEEN_MS);
    }

    static void openStorePage(Context context) {
        // They may well rate there, so the card can wait a month too
        prefs(context).edit().putLong(KEY_LAST_ASKED, System.currentTimeMillis()).apply();
        String id = context.getPackageName();
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + id))
                    .setPackage("com.android.vending"));
        } catch (ActivityNotFoundException noPlayStore) {
            try {
                context.startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=" + id)));
            } catch (ActivityNotFoundException noBrowser) {
                Toast.makeText(context, R.string.rate_failed, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private static long installedAt(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).firstInstallTime;
        } catch (PackageManager.NameNotFoundException e) {
            return System.currentTimeMillis(); // can't happen for our own package
        }
    }

    private static SharedPreferences prefs(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }
}
