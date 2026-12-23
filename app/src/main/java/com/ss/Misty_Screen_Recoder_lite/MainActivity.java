package com.ss.Misty_Screen_Recoder_lite;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

import java.util.ArrayList;

import static com.hbisoft.hbrecorder.Constants.MAX_FILE_SIZE_REACHED_ERROR;

/**
 * Main screen: quality tabs and the START/STOP button.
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
    private Button startbtn;
    private ViewPager2 viewPager;
    private QuickSettingsFragment quickSettingsFragment;
    private AdvancedSettingsFragment advancedSettingsFragment;

    // True while a Quick Settings tile start is in flight: once recording
    // starts we move the task back so the user returns to their game.
    private boolean moveToBackOnStart = false;
    // START is waiting for the user to come back from the overlay permission screen
    private boolean startAfterOverlay = false;

    private AlertDialog overlayPermissionDialog;
    private ChipGroup dockOptionGroup;
    private android.widget.TextView dockOptionSummary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        AppCompatDelegate.setDefaultNightMode(prefs.getBoolean("key_dark_mode", false)
                ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);

        setContentView(R.layout.activity_main);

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

        startbtn = findViewById(R.id.button_start);
        startbtn.setOnClickListener(v -> handleRecordingButtonClick());
        View recordingsButton = findViewById(R.id.button_recordings);
        if (recordingsButton != null) {
            recordingsButton.setOnClickListener(v ->
                    startActivity(new Intent(this, RecordingsActivity.class)));
        }
        updateButton();

        setupTabs();
        setupDockOption();

        // savedInstanceState: a recreated activity keeps the old intent; don't start twice
        if (savedInstanceState == null && isTileStartIntent(getIntent())) {
            startFromTile();
        }
    }

    private void setupTabs() {
        viewPager = findViewById(R.id.viewPager);
        TabLayout tabLayout = findViewById(R.id.tabLayout);

        quickSettingsFragment = new QuickSettingsFragment();
        advancedSettingsFragment = new AdvancedSettingsFragment();
        quickSettingsFragment.setOnSettingsChangedListener(new QuickSettingsFragment.OnSettingsChangedListener() {
            @Override
            public void onQualityChanged(boolean isHD) {
                // Persisted by the fragment; applied by RecordingSettings at start.
            }

            @Override
            public void onAudioChanged(boolean isEnabled) {
                if (advancedSettingsFragment != null) {
                    advancedSettingsFragment.setAudioEnabled(isEnabled);
                }
            }
        });

        ViewPagerAdapter adapter = new ViewPagerAdapter(this);
        adapter.addFragment(quickSettingsFragment, "Quick");
        adapter.addFragment(advancedSettingsFragment, "Advanced");
        viewPager.setAdapter(adapter);
        new TabLayoutMediator(tabLayout, viewPager,
                (tab, position) -> tab.setText(position == 0 ? "Quick" : "Advanced")).attach();

        // Reopen on the tab the user last used, and remember tab changes so the
        // tile records with the same Quick/Advanced choice.
        if (RecordingSettings.MODE_ADVANCED.equals(RecordingSettings.getMode(this))) {
            viewPager.setCurrentItem(1, false);
        }
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                RecordingSettings.setMode(MainActivity.this, position == 1
                        ? RecordingSettings.MODE_ADVANCED : RecordingSettings.MODE_QUICK);
            }
        });
    }

    /** "Floating controls: Show / Hide" row above the buttons. */
    private void setupDockOption() {
        dockOptionGroup = findViewById(R.id.dock_option_group);
        dockOptionSummary = findViewById(R.id.dock_option_summary);
        syncDockOption();
        dockOptionGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            boolean show = checkedIds.get(0) == R.id.dock_show_chip;
            if (show == RecordingSettings.isDockEnabled(this)) return;
            RecordingSettings.setDockEnabled(this, show);
            updateDockSummary(show);
            recording.onDockPreferenceChanged();
            if (show && !canDrawOverlays()) {
                showOverlayPermissionDialog();
            }
        });
    }

    private void syncDockOption() {
        if (dockOptionGroup == null) return;
        boolean show = RecordingSettings.isDockEnabled(this);
        dockOptionGroup.check(show ? R.id.dock_show_chip : R.id.dock_hide_chip);
        updateDockSummary(show);
    }

    private void updateDockSummary(boolean show) {
        if (dockOptionSummary != null) {
            dockOptionSummary.setText(show ? R.string.dock_option_summary_show : R.string.dock_option_summary_hide);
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

    private void handleRecordingButtonClick() {
        if (recording.isStopPending()) return;
        if (recording.isRecording()) {
            recording.stop();
            updateButton();
        } else {
            beginStart();
        }
    }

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
     * Shows the system MediaProjection consent dialog. The button switches to
     * STOP only once the user grants capture.
     */
    private void requestScreenCapture() {
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        if (mpm == null) return;
        startActivityForResult(mpm.createScreenCaptureIntent(), SCREEN_RECORD_REQUEST_CODE);
    }

    private void updateButton() {
        if (startbtn == null) return;
        if (recording.isStopPending()) {
            startbtn.setText(R.string.stopping_recording);
            startbtn.setEnabled(false);
        } else {
            startbtn.setText(recording.isRecording() ? R.string.stop_recording : R.string.start_recording);
            startbtn.setEnabled(true);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == SCREEN_RECORD_REQUEST_CODE) {
            if (resultCode == RESULT_OK && data != null) {
                recording.start(resultCode, data, moveToBackOnStart);
                startbtn.setText(R.string.stop_recording);
            } else {
                recording.onConsentCancelled();
                updateButton();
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
        updateButton();
        if (moveToBackOnStart) {
            moveToBackOnStart = false;
            moveTaskToBack(true);
        }
    }

    @Override
    public void onRecordingStopped() {
        updateButton();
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
        updateButton();
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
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

    // ---- Menu ------------------------------------------------------------------

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        if (id == R.id.action_recordings) {
            startActivity(new Intent(this, RecordingsActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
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
        syncDockOption();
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
        updateButton();
        recording.recoverUnsaved();
        syncDockOption(); // may have changed in Settings
        if (quickSettingsFragment != null) {
            try {
                quickSettingsFragment.refreshHDChipState();
            } catch (Exception e) {
                LogUtils.e("MainActivity", "Error refreshing HD chip state: " + e.getMessage());
            }
        }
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
        quickSettingsFragment = null;
        advancedSettingsFragment = null;
    }

    /** Advanced tab's audio checkbox changed: keep the Quick tab in step. */
    public void updateAudioState(boolean isEnabled) {
        if (quickSettingsFragment != null && !isDestroyed() && !isFinishing()) {
            try {
                quickSettingsFragment.setAudioEnabled(isEnabled);
            } catch (Exception e) {
                LogUtils.e("MainActivity", "Error setting audio state in quick settings fragment: " + e.getMessage());
            }
        }
    }

    private void showLongToast(final String msg) {
        Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_LONG).show();
    }
}
