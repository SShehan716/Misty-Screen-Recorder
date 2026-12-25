package com.ss.Misty_Screen_Recoder_lite;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.graphics.Color;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static com.hbisoft.hbrecorder.Constants.MAX_FILE_SIZE_REACHED_ERROR;

/**
 * Main screen: the record button, the Quality/Sound/Bubble choices and the
 * newest recordings; a full-screen timer while recording.
 *
 * The recorder itself lives in {@link RecordingController} so a recording
 * survives this activity being destroyed. This class only handles UI,
 * runtime permissions and the MediaProjection consent dialog (which needs an
 * activity).
 */
public class MainActivity extends AppCompatActivity implements RecordingController.Ui {
    private static final int SCREEN_RECORD_REQUEST_CODE = 1000;
    private static final int START_PERMISSIONS_REQUEST_CODE = 1001;
    private static final int OVERLAY_PERMISSION_REQUEST_CODE = 5678;
    private static final String STATE_MOVE_TO_BACK = "move_to_back_on_start";
    private static final String STATE_START_AFTER_OVERLAY = "start_after_overlay";
    private static final String PREF_ASKED_NOTIFICATIONS = "asked_notification_permission";

    private RecordingController recording;
    private View homeView, recordingView, startButton, recentEmpty;
    private TextView startLabel, spaceLeft, qualityValue, soundValue, bubbleValue;
    private TextView recordingStatus, recordingInfo, recordingTime, recordingHint;
    private MaterialButton pauseButton, stopButton;
    private RecordingsAdapter recentAdapter;

    private static final int RECENT_COUNT = 4;
    private static final long TICK_MS = 250;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final Runnable tick = this::onTick;
    private final Runnable loadHome = this::loadHome;
    private final ContentObserver galleryObserver = new ContentObserver(handler) {
        @Override
        public void onChange(boolean selfChange) {
            // Several arrive while a recording is being added; load once
            handler.removeCallbacks(loadHome);
            handler.postDelayed(loadHome, 300);
        }
    };

    // Between consent and the recorder reporting the start, retries included
    private boolean starting = false;
    // True while a Quick Settings tile start is in flight: once recording
    // starts we move the task back so the user returns to their game.
    private boolean moveToBackOnStart = false;
    // START is waiting for the user to come back from the overlay permission screen
    private boolean startAfterOverlay = false;

    private AlertDialog overlayPermissionDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        AppCompatDelegate.setDefaultNightMode(prefs.getBoolean("key_dark_mode", false)
                ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);

        setContentView(R.layout.activity_main);
        drawBehindSystemBars();

        recording = RecordingController.get(this);
        recording.attachUi(this);
        if (savedInstanceState != null) {
            // e.g. rotated between consent and the recording actually starting
            moveToBackOnStart = savedInstanceState.getBoolean(STATE_MOVE_TO_BACK, false);
            startAfterOverlay = savedInstanceState.getBoolean(STATE_START_AFTER_OVERLAY, false);
        }
        if (!recording.isRecording()) {
            // The user is looking at the real state now; a session left over
            // from a killed process must not swallow their next tile tap.
            RecordTileService.setSessionActive(this, false);
        }

        setupViews();

        // savedInstanceState: a recreated activity keeps the old intent; don't start twice
        if (savedInstanceState == null && isTileStartIntent(getIntent())) {
            startFromTile();
        }
    }

    private void setupViews() {
        homeView = findViewById(R.id.home_view);
        recordingView = findViewById(R.id.recording_view);
        startButton = findViewById(R.id.button_start);
        startLabel = findViewById(R.id.start_label);
        spaceLeft = findViewById(R.id.space_left);
        qualityValue = findViewById(R.id.tile_quality_value);
        soundValue = findViewById(R.id.tile_sound_value);
        bubbleValue = findViewById(R.id.tile_bubble_value);
        recentEmpty = findViewById(R.id.recent_empty);
        recordingStatus = findViewById(R.id.recording_status);
        recordingInfo = findViewById(R.id.recording_info);
        recordingTime = findViewById(R.id.recording_time);
        recordingHint = findViewById(R.id.recording_hint);
        pauseButton = findViewById(R.id.button_pause);
        stopButton = findViewById(R.id.button_stop);

        startButton.setOnClickListener(v -> {
            if (!recording.isRecording() && !recording.isStopPending()) beginStart();
        });
        stopButton.setOnClickListener(v -> {
            recording.stop();
            updateScreen();
        });
        pauseButton.setOnClickListener(v -> {
            if (recording.isPaused()) recording.resume();
            else recording.pause();
            updateScreen();
        });
        findViewById(R.id.button_vault).setOnClickListener(v -> open(VaultActivity.class));
        findViewById(R.id.button_settings).setOnClickListener(v -> open(SettingsActivity.class));
        findViewById(R.id.button_recordings).setOnClickListener(v -> open(RecordingsActivity.class));
        findViewById(R.id.tile_quality).setOnClickListener(v -> chooseQuality());
        findViewById(R.id.tile_sound).setOnClickListener(v -> chooseSound());
        findViewById(R.id.tile_bubble).setOnClickListener(v -> chooseBubble());

        recentAdapter = new RecordingsAdapter(R.layout.item_recent, new RecordingsAdapter.Listener() {
            @Override
            public void onItemClick(RecordingItem item) {
                startActivity(VideoPlayerActivity.intent(MainActivity.this, item));
            }

            @Override
            public void onItemMenuClick(RecordingItem item) {
                // no menu on the home screen
            }
        });
        ((RecyclerView) findViewById(R.id.recent_list)).setAdapter(recentAdapter);
    }

    private void open(Class<?> screen) {
        startActivity(new Intent(this, screen));
    }

    /** The recording screen's colour fills the whole display, so both views pad themselves. */
    private void drawBehindSystemBars() {
        Window window = getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(Color.TRANSPARENT);
        // Dark navigation icons need Android 8.1; keep the default black bar before that
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) window.setNavigationBarColor(Color.TRANSPARENT);
        View root = findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            homeView.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            recordingView.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    // ---- Home: choices -------------------------------------------------------

    private void chooseQuality() {
        String now = RecordingSettings.getQuality(this);
        ChoiceSheet sheet = new ChoiceSheet(this, getString(R.string.quality));
        addQuality(sheet, now, RecordingSettings.QUALITY_SMOOTH, R.string.quality_smooth, R.string.quality_smooth_note);
        addQuality(sheet, now, RecordingSettings.QUALITY_SHARP, R.string.quality_sharp, R.string.quality_sharp_note);
        addQuality(sheet, now, RecordingSettings.QUALITY_SMALL, R.string.quality_small, R.string.quality_small_note);
        addQuality(sheet, now, RecordingSettings.QUALITY_CUSTOM, R.string.quality_custom, R.string.quality_custom_note);
        sheet.show();
    }

    private void addQuality(ChoiceSheet sheet, String now, String quality, int name, int note) {
        sheet.choice(getString(name), getString(note), quality.equals(now), () -> {
            RecordingSettings.setQuality(this, quality);
            updateChoices();
            loadHome(); // the space left depends on it
            if (RecordingSettings.QUALITY_CUSTOM.equals(quality)) open(CustomQualityActivity.class);
        });
    }

    private void chooseSound() {
        String now = RecordingSettings.isAudioEnabled(this) ? currentSound() : null;
        ChoiceSheet sheet = new ChoiceSheet(this, getString(R.string.sound));
        if (RecordingSettings.getAudioSourceOptions().length > 1) { // needs Android 10
            addSound(sheet, now, "System audio", R.string.sound_system, R.string.sound_system_note);
        }
        addSound(sheet, now, "Microphone", R.string.sound_mic, R.string.sound_mic_note);
        if (RecordingSettings.getAudioSourceOptions().length > 1) {
            addSound(sheet, now, "System + Mic", R.string.sound_both, R.string.sound_both_note);
        }
        sheet.choice(getString(R.string.sound_off), getString(R.string.sound_off_note), now == null, () -> {
            RecordingSettings.setAudioEnabled(this, false);
            updateChoices();
            loadHome();
        });
        sheet.show();
    }

    private void addSound(ChoiceSheet sheet, String now, String source, int name, int note) {
        sheet.choice(getString(name), getString(note), source.equals(now), () -> {
            RecordingSettings.setAudioSource(this, source);
            RecordingSettings.setAudioEnabled(this, true);
            updateChoices();
            loadHome();
        });
    }

    /** The saved source; values from old versions ("Voice Call") are kinds of microphone. */
    private String currentSound() {
        String source = RecordingSettings.getAudioSource(this);
        return "System audio".equals(source) || "System + Mic".equals(source) ? source : "Microphone";
    }

    private void chooseBubble() {
        boolean shown = RecordingSettings.isDockEnabled(this);
        new ChoiceSheet(this, getString(R.string.bubble_title))
                .choice(getString(R.string.bubble_shown), getString(R.string.bubble_shown_note), shown, () -> setBubble(true))
                .choice(getString(R.string.bubble_hidden), getString(R.string.bubble_hidden_note), !shown, () -> setBubble(false))
                .show();
    }

    private void setBubble(boolean show) {
        RecordingSettings.setDockEnabled(this, show);
        updateChoices();
        recording.onDockPreferenceChanged();
        if (show && !canDrawOverlays()) showOverlayPermissionDialog();
    }

    private void updateChoices() {
        int quality, sound;
        switch (RecordingSettings.getQuality(this)) {
            case RecordingSettings.QUALITY_SHARP: quality = R.string.quality_sharp; break;
            case RecordingSettings.QUALITY_SMALL: quality = R.string.quality_small; break;
            case RecordingSettings.QUALITY_CUSTOM: quality = R.string.quality_custom; break;
            default: quality = R.string.quality_smooth;
        }
        if (!RecordingSettings.isAudioEnabled(this)) {
            sound = R.string.sound_off;
        } else switch (currentSound()) {
            case "System audio": sound = R.string.sound_system; break;
            case "System + Mic": sound = R.string.sound_both; break;
            default: sound = R.string.sound_mic;
        }
        qualityValue.setText(quality);
        soundValue.setText(sound);
        bubbleValue.setText(RecordingSettings.isDockEnabled(this) ? R.string.bubble_shown : R.string.bubble_hidden);
    }

    // ---- Home: space left and newest recordings ------------------------------

    private void loadHome() {
        if (loader.isShutdown()) return;
        loader.execute(() -> {
            long seconds = RecordingSettings.estimateSecondsLeft(this, recording.freeBytesForRecording());
            List<RecordingItem> items = RecordingsLoader.load(this, RECENT_COUNT);
            handler.post(() -> {
                if (isDestroyed()) return;
                long minutes = seconds / 60;
                spaceLeft.setText(minutes < 1 ? getString(R.string.space_left_none)
                        : minutes < 60 ? getString(R.string.space_left_minutes, minutes)
                        : getString(R.string.space_left_hours, minutes / 60));
                recentAdapter.setItems(items);
                recentEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    // ---- Home / recording screen ---------------------------------------------

    /** Shows the home or the recording screen, whichever matches the recorder. */
    private void updateScreen() {
        boolean saving = recording.isStopPending();
        boolean showRecording = saving || recording.hasStarted();
        homeView.setVisibility(showRecording ? View.GONE : View.VISIBLE);
        recordingView.setVisibility(showRecording ? View.VISIBLE : View.GONE);
        startButton.setEnabled(!starting);
        startLabel.setText(starting ? R.string.starting : R.string.tap_to_record);

        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), recordingView);
        bars.setAppearanceLightStatusBars(!showRecording && !night);
        bars.setAppearanceLightNavigationBars(!showRecording && !night);

        handler.removeCallbacks(tick);
        if (!showRecording) return;

        boolean paused = recording.isPaused();
        recordingView.setBackgroundResource(paused ? R.color.record_screen_paused : R.color.record_screen);
        recordingStatus.setText(saving ? R.string.saving : paused ? R.string.paused : R.string.recording);
        recordingInfo.setText(getString(R.string.recording_info, getString(qualityInfo()), getString(soundInfo())));
        recordingHint.setText(recording.isDockShown()
                ? R.string.leave_hint_bubble : R.string.leave_hint);
        pauseButton.setText(paused ? R.string.resume : R.string.pause);
        pauseButton.setEnabled(!saving);
        stopButton.setEnabled(!saving);
        pauseButton.setAlpha(saving ? 0.4f : 1f);
        stopButton.setAlpha(saving ? 0.4f : 1f);
        shownPaused = paused;
        shownSaving = saving;
        shownDock = recording.isDockShown();
        showTime();
        handler.postDelayed(tick, TICK_MS);
    }

    private boolean shownPaused, shownSaving, shownDock;

    private void onTick() {
        // Paused or stopped from the bubble, the notification or the tile
        if (recording.isPaused() != shownPaused || recording.isStopPending() != shownSaving
                || recording.isDockShown() != shownDock) {
            updateScreen();
            return;
        }
        showTime();
        handler.postDelayed(tick, TICK_MS);
    }

    private void showTime() {
        // The recorder's clock runs on while the file is being saved
        if (shownSaving && recordingTime.length() > 0) return;
        String time = FloatingDockService.formatElapsed(recording.getElapsedMs());
        if (time.startsWith("0")) time = time.substring(1); // "0:42"; the bubble keeps "00:42"
        if (!time.contentEquals(recordingTime.getText())) recordingTime.setText(time);
    }

    private int qualityInfo() {
        if (recording.isRetryingWithSafeDefaults()) return R.string.info_safe;
        switch (RecordingSettings.getQuality(this)) {
            case RecordingSettings.QUALITY_SHARP: return R.string.info_sharp;
            case RecordingSettings.QUALITY_SMALL: return R.string.info_small;
            case RecordingSettings.QUALITY_CUSTOM: return R.string.info_custom;
            default: return R.string.info_smooth;
        }
    }

    private int soundInfo() {
        if (!RecordingSettings.isAudioEnabled(this) || !isGranted(Manifest.permission.RECORD_AUDIO)) {
            return R.string.info_sound_off;
        }
        if (recording.isRetryingWithSafeDefaults()) return R.string.info_sound_mic;
        switch (currentSound()) {
            case "System audio": return R.string.info_sound_system;
            case "System + Mic": return R.string.info_sound_both;
            default: return R.string.info_sound_mic;
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (isTileStartIntent(intent)) {
            startFromTile();
        }
    }

    private static boolean isTileStartIntent(@Nullable Intent intent) {
        return intent != null && RecordTileService.ACTION_START_FROM_TILE.equals(intent.getAction());
    }

    /** Tile tap: show the system consent dialog, then record with saved settings. */
    private void startFromTile() {
        if (recording.isRecording() || recording.isStopPending()) {
            return;
        }
        moveToBackOnStart = true;
        beginStart();
    }

    // ---- Start / stop --------------------------------------------------------

    /**
     * START or tile tap. Permissions are asked for here, when the user can see
     * why, rather than all at once on first launch.
     */
    private void beginStart() {
        if (!recording.hasRoomToRecord()) {
            moveToBackOnStart = false;
            showRecordingErrorDialog(getString(R.string.low_storage_title), getString(R.string.low_storage_message), null);
            return;
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        ArrayList<String> missing = new ArrayList<>();
        // Needed for system audio too. If refused, the recording has no sound.
        if (prefs.getBoolean(RecordingSettings.KEY_AUDIO_ENABLED, true) && !isGranted(Manifest.permission.RECORD_AUDIO)) {
            missing.add(Manifest.permission.RECORD_AUDIO);
        }
        if (needsStoragePermission()) {
            missing.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        // Optional (the recording controls notification), so ask only once
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isGranted(Manifest.permission.POST_NOTIFICATIONS)
                && !prefs.getBoolean(PREF_ASKED_NOTIFICATIONS, false)) {
            prefs.edit().putBoolean(PREF_ASKED_NOTIFICATIONS, true).apply();
            missing.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (missing.isEmpty()) {
            continueStart();
        } else {
            ActivityCompat.requestPermissions(this, missing.toArray(new String[0]), START_PERMISSIONS_REQUEST_CODE);
        }
    }

    private boolean isGranted(String permission) {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
    }

    /** Android 9 and older can't save a video without it. */
    private boolean needsStoragePermission() {
        return Build.VERSION.SDK_INT <= Build.VERSION_CODES.P && !isGranted(Manifest.permission.WRITE_EXTERNAL_STORAGE);
    }

    /** Permission questions are answered: offer the floating controls, then the consent dialog. */
    private void continueStart() {
        if (needsStoragePermission()) {
            moveToBackOnStart = false;
            showRecordingErrorDialog(getString(R.string.storage_permission_title), getString(R.string.storage_permission_message), null);
            return;
        }
        // A tile recording has no floating controls
        if (!moveToBackOnStart && RecordingSettings.isDockEnabled(this) && !canDrawOverlays()) {
            startAfterOverlay = true;
            showOverlayPermissionDialog();
            return;
        }
        requestScreenCapture();
    }

    /**
     * Shows the system MediaProjection consent dialog. The recording screen
     * appears once the recorder has started.
     */
    private void requestScreenCapture() {
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        if (mpm == null) return;
        // Android 14+ would otherwise preselect "one app", which records nothing else
        Intent consent = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                ? mpm.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
                : mpm.createScreenCaptureIntent();
        startActivityForResult(consent, SCREEN_RECORD_REQUEST_CODE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == SCREEN_RECORD_REQUEST_CODE) {
            if (resultCode == RESULT_OK && data != null) {
                starting = true;
                updateScreen();
                recording.start(resultCode, data, moveToBackOnStart);
            } else {
                starting = false;
                recording.onConsentCancelled();
                updateScreen();
                if (moveToBackOnStart) {
                    // User cancelled the consent dialog: return them to their app
                    moveToBackOnStart = false;
                    moveTaskToBack(true);
                }
            }
        } else if (requestCode == OVERLAY_PERMISSION_REQUEST_CODE) {
            if (canDrawOverlays()) {
                recording.showDockIfEnabled(); // turned on during a recording
            } else {
                hideDockWithoutPermission();
            }
            resumeStartAfterOverlay();
        }
    }

    // ---- RecordingController.Ui ---------------------------------------------

    @Override
    public void onRecordingStarted() {
        starting = false;
        updateScreen();
        if (moveToBackOnStart) {
            moveToBackOnStart = false;
            moveTaskToBack(true);
        }
    }

    @Override
    public void onRecordingStopped() {
        starting = false;
        updateScreen();
        loadHome();
    }

    @Override
    public void onRetryWithSafeDefaults(String reason) {
        // Keep moveToBackOnStart: a tile start should still return to the game.
        String message = getString(R.string.settings_not_supported_message);
        if (reason != null && !reason.trim().isEmpty() && BuildConfig.DEBUG) {
            message += ":\n" + reason;
        }
        showLongToast(message);
        showLongToast("Retrying with safe settings...");
        starting = true; // still on the way; the failed recorder may take a moment to go
        updateScreen();
        handler.postDelayed(() -> {
            if (!isFinishing() && !isDestroyed()) requestScreenCapture();
        }, 1000);
    }

    @Override
    public void onRecordingError(int errorCode, String reason) {
        moveToBackOnStart = false;
        if (errorCode == MAX_FILE_SIZE_REACHED_ERROR) {
            showRecordingErrorDialog("File Size Limit Reached",
                    "Recording stopped because the file size limit was reached. The recording has been saved.", null);
        } else if (errorCode == com.hbisoft.hbrecorder.Constants.SAVE_FAILED_ERROR) {
            showRecordingErrorDialog(getString(R.string.save_failed_title), getString(R.string.save_failed_message), null);
        } else if (errorCode == com.hbisoft.hbrecorder.Constants.SETTINGS_ERROR) {
            showRecordingErrorDialog("Recording Settings Error",
                    "Unable to start recording with current settings. Please try different settings or restart the app.", reason);
        } else {
            showRecordingErrorDialog("Recording Error", getUserFriendlyErrorMessage(reason), reason);
        }
    }

    private String getUserFriendlyErrorMessage(String technicalReason) {
        if (technicalReason == null) {
            return "An unexpected error occurred during recording. Please try again.";
        }
        String lowerReason = technicalReason.toLowerCase();
        if (lowerReason.contains("permission")) {
            return "Permission denied. Please check app permissions and try again.";
        } else if (lowerReason.contains("storage") || lowerReason.contains("space")) {
            return "Not enough storage space. Please free up space and try again.";
        } else if (lowerReason.contains("codec") || lowerReason.contains("encoder")) {
            return "Video encoding error. Please try different quality settings.";
        } else if (lowerReason.contains("audio")) {
            return "Audio recording error. Try disabling audio recording or check microphone permissions.";
        }
        return "Recording failed due to a technical issue. Please try again.";
    }

    private void showRecordingErrorDialog(String title, String message, String technicalDetails) {
        if (isFinishing() || isDestroyed()) {
            showLongToast(message);
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", (dialog, which) -> dialog.dismiss());
        if (technicalDetails != null && BuildConfig.DEBUG) {
            builder.setNeutralButton("Technical Details", (dialog, which) ->
                    new AlertDialog.Builder(this)
                            .setTitle("Technical Details")
                            .setMessage(technicalDetails)
                            .setPositiveButton("OK", null)
                            .show());
        }
        builder.show();
    }

    // ---- Permissions -------------------------------------------------------------

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != START_PERMISSIONS_REQUEST_CODE) return;
        if (grantResults.length > 0) {
            continueStart();
        } else {
            moveToBackOnStart = false; // interrupted, not answered
        }
    }

    // ---- Floating dock / overlay permission ----------------------------------------

    private boolean canDrawOverlays() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);
    }

    private void showOverlayPermissionDialog() {
        if (isFinishing() || isDestroyed()) return;
        overlayPermissionDialog = new AlertDialog.Builder(this)
                .setTitle(R.string.overlay_permission_title)
                .setMessage(R.string.overlay_permission_message)
                .setCancelable(false)
                .setPositiveButton(R.string.overlay_permission_allow, (dialog, which) -> {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName()));
                    startActivityForResult(intent, OVERLAY_PERMISSION_REQUEST_CODE);
                })
                .setNegativeButton(R.string.overlay_permission_skip, (dialog, which) -> {
                    hideDockWithoutPermission();
                    resumeStartAfterOverlay();
                })
                .create();
        overlayPermissionDialog.show();
    }

    /** "Show" can't work without the permission; switch to "Hide" so we don't ask every time. */
    private void hideDockWithoutPermission() {
        RecordingSettings.setDockEnabled(this, false);
        updateChoices();
    }

    private void resumeStartAfterOverlay() {
        if (!startAfterOverlay) return;
        startAfterOverlay = false;
        requestScreenCapture();
    }

    // ---- Lifecycle -------------------------------------------------------------------

    @Override
    protected void onResume() {
        super.onResume();
        updateScreen();
        updateChoices(); // may have changed in Settings
        recording.recoverUnsaved();
    }

    /** Not in onResume(): Play can answer before the window has focus, and then we don't ask. */
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !starting && !recording.isRecording() && !recording.isStopPending()) {
            ReviewPrompt.maybeAsk(this);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (RecordingsLoader.canList(this)) {
            getContentResolver().registerContentObserver(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, galleryObserver);
        }
        loadHome();
    }

    @Override
    protected void onStop() {
        super.onStop();
        getContentResolver().unregisterContentObserver(galleryObserver);
        handler.removeCallbacks(loadHome);
        handler.removeCallbacks(tick);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_MOVE_TO_BACK, moveToBackOnStart);
        outState.putBoolean(STATE_START_AFTER_OVERLAY, startAfterOverlay);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // The recording and the floating dock deliberately keep running: the
        // recording belongs to RecordingController, not to this screen.
        recording.detachUi(this);
        if (overlayPermissionDialog != null) {
            overlayPermissionDialog.dismiss();
            overlayPermissionDialog = null;
        }
        handler.removeCallbacksAndMessages(null);
        loader.shutdown();
        recentAdapter.shutdown();
    }

    private void showLongToast(final String msg) {
        Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_LONG).show();
    }
}
