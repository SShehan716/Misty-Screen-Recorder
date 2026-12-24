package com.ss.Misty_Screen_Recoder_lite;

import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import androidx.preference.PreferenceManager;

import com.hbisoft.hbrecorder.ScreenRecordService;

/**
 * Quick Settings tile: start/stop a recording from the notification shade.
 *
 * Start: Android requires the system screen-capture consent dialog for every
 * MediaProjection session, and that needs an Activity. The tile launches
 * MainActivity with {@link #ACTION_START_FROM_TILE}; MainActivity asks for
 * consent, hands the result to {@link RecordingController} (which owns the
 * HBRecorder) and moves itself to the back so the user lands in their game.
 *
 * Stop: {@link RecordingController#stop()}, which stops ScreenRecordService
 * like the notification's Stop action; the controller's callbacks still fire.
 */
public class RecordTileService extends TileService {

    public static final String ACTION_START_FROM_TILE =
            "com.ss.Misty_Screen_Recoder_lite.action.START_FROM_TILE";

    // The bound instance while SystemUI is listening; requestListeningState is a
    // no-op in that window, so updates must go straight to the live tile.
    private static RecordTileService listeningInstance;

    /** Refresh the tile from the live service state (main thread). */
    public static void requestUpdate(Context context) {
        requestUpdate(context, null);
    }

    /**
     * Refresh the tile (main thread). Pass the known state from recorder callbacks:
     * on completion the service may still be listed as running for a moment.
     */
    public static void requestUpdate(Context context, Boolean recording) {
        RecordTileService live = listeningInstance;
        if (live != null) {
            if (recording != null) live.updateTile(recording);
            else live.updateTile();
            return;
        }
        try {
            TileService.requestListeningState(context,
                    new ComponentName(context, RecordTileService.class));
        } catch (Exception e) {
            LogUtils.e("RecordTileService", "requestListeningState failed: " + e.getMessage());
        }
    }

    static boolean isRecording(Context context) {
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return false;
        // getRunningServices still reports the caller's own services.
        for (ActivityManager.RunningServiceInfo info : manager.getRunningServices(Integer.MAX_VALUE)) {
            if (ScreenRecordService.class.getName().equals(info.service.getClassName())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        updateTile();
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        listeningInstance = this;
        updateTile();
    }

    @Override
    public void onStopListening() {
        if (listeningInstance == this) listeningInstance = null;
        super.onStopListening();
    }

    @Override
    public void onDestroy() {
        if (listeningInstance == this) listeningInstance = null;
        super.onDestroy();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (isRecording(this)) {
            RecordingController.get(this).stop();
            updateTile(false);
            return;
        }
        if (consumeStaleSession(this)) {
            // A recording was running when the app process died, so nobody
            // could update the tile and it kept saying "Recording". The user
            // meant "stop": just correct the tile instead of starting anew.
            updateTile(false);
            return;
        }
        if (isLocked()) {
            unlockAndRun(this::launchRecorder);
        } else {
            launchRecorder();
        }
    }

    private static final String KEY_SESSION_ACTIVE = "tile_recording_session_active";

    /**
     * Marks whether a recording session is running. Set on start and cleared
     * on completion or error by RecordingController; if the process dies in
     * between, it stays set, which is how a stale "Recording" tile is detected.
     * (The tile's own state can't be used: SystemUI calls onStartListening,
     * which resyncs it, before onClick.)
     */
    static void setSessionActive(Context context, boolean active) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putBoolean(KEY_SESSION_ACTIVE, active).apply();
    }

    /** True (once) if a session was marked active but nothing is recording. */
    private static boolean consumeStaleSession(Context context) {
        if (!PreferenceManager.getDefaultSharedPreferences(context).getBoolean(KEY_SESSION_ACTIVE, false)) {
            return false;
        }
        setSessionActive(context, false);
        return true;
    }

    private void launchRecorder() {
        Intent intent = new Intent(this, MainActivity.class)
                .setAction(ACTION_START_FROM_TILE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PendingIntent pi = PendingIntent.getActivity(this, 0, intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            startActivityAndCollapse(pi);
        } else {
            startActivityAndCollapseLegacy(intent);
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated") // only called below Android 14
    @SuppressWarnings("deprecation")
    private void startActivityAndCollapseLegacy(Intent intent) {
        startActivityAndCollapse(intent);
    }

    private void updateTile() {
        updateTile(isRecording(this));
    }

    private void updateTile(boolean recording) {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setState(recording ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setIcon(Icon.createWithResource(this,
                recording ? R.drawable.ic_tile_stop : R.drawable.ic_tile_record));
        tile.setLabel(getString(R.string.tile_label));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(getString(recording ? R.string.tile_subtitle_recording
                    : R.string.tile_subtitle_idle));
        }
        tile.setContentDescription(getString(recording ? R.string.tile_desc_stop
                : R.string.tile_desc_start));
        tile.updateTile();
    }
}
