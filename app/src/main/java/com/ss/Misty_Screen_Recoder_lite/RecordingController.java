package com.ss.Misty_Screen_Recoder_lite;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.widget.Toast;

import androidx.annotation.MainThread;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import com.hbisoft.hbrecorder.HBRecorder;
import com.hbisoft.hbrecorder.HBRecorderListener;
import com.hbisoft.hbrecorder.ScreenRecordService;
import com.hbisoft.hbrecorder.UnsavedRecordings;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import static com.hbisoft.hbrecorder.Constants.MAX_FILE_SIZE_REACHED_ERROR;
import static com.hbisoft.hbrecorder.Constants.SAVE_FAILED_ERROR;
import static com.hbisoft.hbrecorder.Constants.WARNING_LOW_STORAGE;
import static com.hbisoft.hbrecorder.Constants.WARNING_NO_AUDIO;
import static com.hbisoft.hbrecorder.Constants.SETTINGS_ERROR;

/**
 * App-wide owner of the single {@link HBRecorder}.
 *
 * The recording outlives MainActivity: the activity can be destroyed (Back,
 * swiped from Recents, reclaimed while the user plays a game) without stopping
 * the recording or losing its completion callback. Everything that must
 * happen for every recording lives here: output file, gallery finalisation,
 * the floating controls (shown per the user's Show/Hide choice), Quick
 * Settings tile state. MainActivity only
 * attaches a {@link Ui} for button state, dialogs and the consent retry.
 */
public final class RecordingController implements HBRecorderListener {

    /** Optional UI attached while MainActivity exists. All calls on the main thread. */
    public interface Ui {
        void onRecordingStarted();
        /** Recording ended normally or failed; reset buttons. */
        void onRecordingStopped();
        /** Ask for the consent dialog again; the next start uses safe defaults. */
        void onRetryWithSafeDefaults(String reason);
        void onRecordingError(int errorCode, String reason);
    }

    private static RecordingController instance;

    public static synchronized RecordingController get(Context context) {
        if (instance == null) {
            instance = new RecordingController(context.getApplicationContext());
        }
        return instance;
    }

    private final Context app;
    private final HBRecorder recorder;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Nullable private Ui ui;
    private boolean stopPending = false;
    private boolean recovering = false;
    private boolean startedFromTile = false;
    private boolean retryWithSafeDefaults = false;
    @Nullable private Uri outputUri;

    // Elapsed-time bookkeeping for the floating controls (excludes pauses)
    private long startedAtMs = 0;
    private boolean dockShown = false;
    private long pausedTotalMs = 0;
    private long pausedAtMs = 0;
    private boolean paused = false;

    private RecordingController(Context app) {
        this.app = app;
        this.recorder = new HBRecorder(app, this);
        recorder.setNotificationSmallIconVector(R.drawable.ic_tile_record);
    }

    @MainThread
    public void attachUi(@Nullable Ui ui) {
        this.ui = ui;
    }

    @MainThread
    public void detachUi(Ui ui) {
        if (this.ui == ui) this.ui = null;
    }

    /**
     * True from the moment recording really began until it ended or failed.
     * isRecording() is also true while the service is starting or shutting down.
     */
    public boolean hasStarted() {
        return startedAtMs != 0;
    }

    public boolean isRecording() {
        return recorder.isBusyRecording();
    }

    public boolean isStopPending() {
        // A recording stopped by the notification or the system is still being saved too
        return stopPending || ScreenRecordService.isSaving();
    }

    public boolean isRetryingWithSafeDefaults() {
        return retryWithSafeDefaults;
    }

    /** The user cancelled the consent dialog: forget a pending retry. */
    public void onConsentCancelled() {
        retryWithSafeDefaults = false;
    }

    /**
     * Starts recording with the projection consent result. Applies the saved
     * quality, or safe defaults on the one-off retry after a SETTINGS_ERROR.
     *
     * @param fromTile started from the Quick Settings tile: no floating controls,
     *                 since the tile and the notification already stop it.
     */
    @MainThread
    public void start(int resultCode, Intent consentData, boolean fromTile) {
        startedFromTile = fromTile;
        String mime = retryWithSafeDefaults
                ? RecordingSettings.applySafeDefaults(app, recorder)
                : RecordingSettings.applyTo(app, recorder);
        LogUtils.d("RecordingController", "Starting with "
                + (retryWithSafeDefaults ? "safe defaults" : RecordingSettings.getQuality(app) + " quality"));
        setOutput(mime);
        recorder.startScreenRecording(consentData, resultCode);
    }

    /** Stops the recording; completion arrives via HBRecorderOnComplete. */
    public void stop() {
        if (stopPending || !recorder.isBusyRecording()) return;
        stopPending = true;
        // stopService can take a moment; keep it off the main thread.
        new Thread(() -> {
            try {
                recorder.stopScreenRecording();
            } catch (Exception e) {
                LogUtils.e("RecordingController", "Error stopping recording: " + e.getMessage());
                main.post(() -> {
                    stopPending = false;
                    if (ui != null) ui.onRecordingStopped();
                });
            }
        }, "StopRecording").start();
    }

    public void pause() {
        if (recorder.isBusyRecording() && !recorder.isRecordingPaused()) {
            recorder.pauseScreenRecording();
            markPaused();
        }
    }

    public void resume() {
        if (recorder.isBusyRecording() && recorder.isRecordingPaused()) {
            recorder.resumeScreenRecording();
            markResumed();
        }
    }

    // Also reached from the notification's Pause/Resume, via the recorder callbacks
    private void markPaused() {
        if (paused) return;
        paused = true;
        pausedAtMs = SystemClock.elapsedRealtime();
    }

    private void markResumed() {
        if (!paused) return;
        pausedTotalMs += SystemClock.elapsedRealtime() - pausedAtMs;
        paused = false;
    }

    public boolean isPaused() {
        return paused;
    }

    /** Recorded time so far, excluding pauses; 0 when not recording. */
    public long getElapsedMs() {
        if (startedAtMs == 0) return 0;
        long now = paused ? pausedAtMs : SystemClock.elapsedRealtime();
        return Math.max(0, now - startedAtMs - pausedTotalMs);
    }

    // ---- Storage ------------------------------------------------------------

    /** Below this there isn't room for even a short recording plus its final copy. */
    private static final long MIN_FREE_BYTES = 250L * 1024 * 1024;

    public boolean hasRoomToRecord() {
        return app.getFilesDir().getUsableSpace() >= MIN_FREE_BYTES;
    }

    /** Free space above the reserve {@link #hasRoomToRecord} keeps. */
    public long freeBytesForRecording() {
        return Math.max(0, app.getFilesDir().getUsableSpace() - MIN_FREE_BYTES);
    }

    /**
     * Finishes recordings that couldn't be saved earlier (storage was full, or
     * the process was killed while saving). They stay on disk until there is room.
     */
    @MainThread
    public void recoverUnsaved() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || recovering || isRecording() || isStopPending()) return;
        recovering = true;
        new Thread(() -> {
            int saved = 0;
            try {
                for (File video : UnsavedRecordings.list(app)) {
                    if (app.getFilesDir().getUsableSpace() < UnsavedRecordings.sizeOf(video) + MIN_FREE_BYTES) continue;
                    if (saveRecovered(video)) saved++;
                }
            } finally {
                final int count = saved;
                main.post(() -> {
                    recovering = false;
                    if (count > 0) toast(app.getResources().getQuantityString(R.plurals.recordings_recovered, count, count));
                });
            }
        }, "RecoverUnsaved").start();
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private boolean saveRecovered(File video) {
        ContentResolver cr = app.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/HBRecorder");
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, "Recovered-"
                + new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.getDefault()).format(new Date(video.lastModified())));
        values.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
        values.put(MediaStore.Video.Media.IS_PENDING, 1);
        Uri uri = null;
        try {
            uri = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) return false;
            try (ParcelFileDescriptor pfd = cr.openFileDescriptor(uri, "rw")) {
                if (pfd == null) throw new java.io.IOException("Cannot open output");
                UnsavedRecordings.save(video, pfd.getFileDescriptor());
            }
            values.clear();
            values.put(MediaStore.Video.Media.IS_PENDING, 0);
            cr.update(uri, values, null, null);
            UnsavedRecordings.delete(video);
            return true;
        } catch (Exception e) {
            LogUtils.e("RecordingController", "Could not recover " + video.getName() + ": " + e.getMessage());
            if (uri != null) cr.delete(uri, null, null);
            return false;
        }
    }

    // ---- Floating controls -------------------------------------------------

    /** Shows the floating controls if the user chose "Show" and overlays are allowed. */
    public void showDockIfEnabled() {
        if (!recorder.isBusyRecording() || !RecordingSettings.isDockEnabled(app)) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(app)) return;
        try {
            app.startService(new Intent(app, FloatingDockService.class));
            dockShown = true;
        } catch (Exception e) {
            LogUtils.e("RecordingController", "Error starting floating dock: " + e.getMessage());
        }
    }

    /** Whether the floating controls are up for the current recording. */
    public boolean isDockShown() {
        return dockShown;
    }

    /** The user dropped them on "hide": they stay away for this recording only. */
    void onDockHidden() {
        dockShown = false;
    }

    /** The Show/Hide option changed: apply it to a recording in progress too. */
    public void onDockPreferenceChanged() {
        if (RecordingSettings.isDockEnabled(app)) {
            showDockIfEnabled();
        } else {
            stopFloatingDock();
        }
    }

    // ---- Output file -------------------------------------------------------

    private void setOutput(String mime) {
        String filename = new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.getDefault())
                .format(new Date());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/HBRecorder");
            values.put(MediaStore.Video.Media.TITLE, filename);
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
            values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
            outputUri = app.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
            // The file name must match TITLE/DISPLAY_NAME
            recorder.setFileName(filename);
            recorder.setOutputUri(outputUri);
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "HBRecorder");
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            recorder.setOutputPath(dir.getAbsolutePath());
        }
    }

    /** Clears IS_PENDING (Q+) or scans the file so it shows up in the gallery. */
    private void publishToGallery() {
        final Uri uri = outputUri;
        final boolean wasUriSet = recorder.wasUriSet();
        final String filePath = recorder.getFilePath();
        new Thread(() -> {
            try {
                if (wasUriSet && uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Video.Media.IS_PENDING, 0);
                    int rows = app.getContentResolver().update(uri, values, null, null);
                    LogUtils.d("RecordingController", "Gallery URI updated. Rows affected: " + rows);
                } else if (filePath != null) {
                    MediaScannerConnection.scanFile(app, new String[]{filePath}, null, null);
                }
            } catch (Exception e) {
                LogUtils.e("RecordingController", "Error updating gallery: " + e.getMessage(), e);
                main.post(() -> toast("Recording saved, but gallery update failed"));
            }
        }, "PublishRecording").start();
    }

    /**
     * A recording that fails to start leaves its MediaStore entry behind as a
     * 0-byte video. Remove it, but only when empty, so a partial recording
     * from a mid-recording error is kept.
     */
    private void discardEmptyOutput() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || outputUri == null) return;
        final Uri uri = outputUri;
        final ContentResolver cr = app.getContentResolver();
        new Thread(() -> {
            try {
                long size;
                // "rw": a start refused before the file was opened has no file yet, and "r" fails
                try (ParcelFileDescriptor pfd = cr.openFileDescriptor(uri, "rw")) {
                    size = pfd != null ? pfd.getStatSize() : -1;
                }
                if (size == 0) {
                    cr.delete(uri, null, null);
                    LogUtils.d("RecordingController", "Removed empty output after failed start: " + uri);
                }
            } catch (Exception e) {
                LogUtils.w("RecordingController", "Could not check failed output: " + e.getMessage());
            }
        }, "DiscardEmptyOutput").start();
    }

    // ---- HBRecorder callbacks (main thread) ---------------------------------

    @Override
    public void HBRecorderOnStart() {
        LogUtils.d("HBRecorder", "HBRecorderOnStart called");
        RecordTileService.setSessionActive(app, true);
        RecordTileService.requestUpdate(app, true);
        startedAtMs = SystemClock.elapsedRealtime();
        pausedTotalMs = 0;
        paused = false;
        if (!startedFromTile) showDockIfEnabled();
        if (ui != null) ui.onRecordingStarted();
    }

    @Override
    public void HBRecorderOnComplete() {
        RecordTileService.setSessionActive(app, false);
        RecordTileService.requestUpdate(app, false);
        stopPending = false;
        retryWithSafeDefaults = false;
        resetTiming();
        stopFloatingDock();
        toast(app.getString(R.string.recording_saved));
        ReviewPrompt.onRecordingSaved(app);
        publishToGallery();
        if (ui != null) ui.onRecordingStopped();
    }

    @Override
    public void HBRecorderOnError(int errorCode, String reason) {
        LogUtils.e("HBRecorderOnError", "Error code: " + errorCode + ", reason: " + reason);
        RecordTileService.setSessionActive(app, false);
        RecordTileService.requestUpdate(app, false);
        stopPending = false;
        resetTiming();
        stopFloatingDock();
        discardEmptyOutput();

        if (errorCode == SETTINGS_ERROR && !retryWithSafeDefaults && ui != null) {
            // The consent dialog needs an activity, so a retry is only possible
            // while MainActivity is around (it always is right after a start).
            retryWithSafeDefaults = true;
            ui.onRetryWithSafeDefaults(reason);
            return;
        }
        retryWithSafeDefaults = false;
        if (ui != null) {
            ui.onRecordingStopped();
            ui.onRecordingError(errorCode, reason);
        } else if (errorCode == MAX_FILE_SIZE_REACHED_ERROR) {
            toast("Recording stopped: file size limit reached. The recording has been saved.");
        } else if (errorCode == SAVE_FAILED_ERROR) {
            toast(app.getString(R.string.save_failed_message));
        } else {
            toast("Recording stopped because of an error. Please try again.");
        }
    }

    @Override
    public void HBRecorderOnPause() {
        markPaused();
    }

    @Override
    public void HBRecorderOnResume() {
        markResumed();
    }

    @Override
    public void HBRecorderOnWarning(int warningCode) {
        if (warningCode == WARNING_NO_AUDIO) {
            toast(app.getString(R.string.warning_no_audio));
        } else if (warningCode == WARNING_LOW_STORAGE) {
            toast(app.getString(R.string.warning_low_storage));
        }
    }

    private void resetTiming() {
        startedAtMs = 0;
        pausedTotalMs = 0;
        paused = false;
    }

    private void stopFloatingDock() {
        dockShown = false;
        try {
            app.stopService(new Intent(app, FloatingDockService.class));
        } catch (Exception e) {
            LogUtils.e("RecordingController", "Error stopping floating dock: " + e.getMessage());
        }
    }

    private void toast(String msg) {
        Toast.makeText(app, msg, Toast.LENGTH_LONG).show();
    }
}
