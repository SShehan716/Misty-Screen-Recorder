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
    private static final int PERMISSION_REQUEST_CODE = 1001;
    private static final int MIC_FOR_START_REQUEST_CODE = 1002;
    private static final int NOTIFICATION_PERMISSION_REQUEST_CODE = 2001;
    private static final int OVERLAY_PERMISSION_REQUEST_CODE = 5678;
    private static final String STATE_MOVE_TO_BACK = "move_to_back_on_start";

    private RecordingController recording;
    private Button startbtn;
    private ViewPager2 viewPager;
    private QuickSettingsFragment quickSettingsFragment;
    private AdvancedSettingsFragment advancedSettingsFragment;

    // True while a Quick Settings tile start is in flight: once recording
    // starts we move the task back so the user returns to their game.
    private boolean moveToBackOnStart = false;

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
        }
        if (!recording.isRecording()) {
            // The user is looking at the real state now; a session left over
            // from a killed process must not swallow their next tile tap.
            RecordTileService.setSessionActive(this, false);
        }

        // Launched from the Quick Settings tile with everything already granted:
        // skip the permission/overlay prompts and go straight to the consent dialog.
        boolean tileAutoStart = isTileStartIntent(getIntent()) && hasTileStartPermissions();
        if (isTileStartIntent(getIntent()) && !tileAutoStart) {
            showLongToast(getString(R.string.tile_needs_permissions));
        }
        if (!tileAutoStart) {
            requestAllPermissions();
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

        if (tileAutoStart) {
            startFromTile();
        } else if (!isTileStartIntent(getIntent())) {
            checkOverlayPermissionOnStart();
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
            if (hasTileStartPermissions()) {
                startFromTile();
            } else {
                showLongToast(getString(R.string.tile_needs_permissions));
                requestAllPermissions();
            }
        }
    }

    private static boolean isTileStartIntent(@Nullable Intent intent) {
        return intent != null && RecordTileService.ACTION_START_FROM_TILE.equals(intent.getAction());
    }

    /** Permissions without which nothing can be recorded. The mic isn't one: see startWithMicCheck(). */
    private boolean hasTileStartPermissions() {
        return Build.VERSION.SDK_INT > Build.VERSION_CODES.P
                || ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Tile tap: show the system consent dialog, then record with saved settings. */
    private void startFromTile() {
        if (recording.isRecording() || recording.isStopPending()) {
            return;
        }
        moveToBackOnStart = true;
        startWithMicCheck();
    }

    private void requestAllPermissions() {
        ArrayList<String> permissionsToRequest = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.RECORD_AUDIO);
        }
        // Declared only up to Android 9 (maxSdkVersion 28); asking on 10 is always denied
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P
                && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!permissionsToRequest.isEmpty()) {
            ActivityCompat.requestPermissions(this, permissionsToRequest.toArray(new String[0]), PERMISSION_REQUEST_CODE);
        }
    }

    // ---- Start / stop --------------------------------------------------------

    private void handleRecordingButtonClick() {
        if (recording.isStopPending()) return;
        if (recording.isRecording()) {
            recording.stop();
            updateButton();
        } else {
            startWithMicCheck();
        }
    }

    /**
     * Asks for the mic permission (needed for system audio too) if audio is on.
     * If the user says no, the recording still starts, without sound.
     */
    private void startWithMicCheck() {
        if (!recording.hasRoomToRecord()) {
            moveToBackOnStart = false;
            showRecordingErrorDialog(getString(R.string.low_storage_title), getString(R.string.low_storage_message), null);
            return;
        }
        boolean audioOn = PreferenceManager.getDefaultSharedPreferences(this)
                .getBoolean(RecordingSettings.KEY_AUDIO_ENABLED, true);
        if (audioOn && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, MIC_FOR_START_REQUEST_CODE);
        } else {
            requestScreenCapture();
        }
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
                // RecordingController shows the floating controls on start if
                // the user chose "Show"; ask for the overlay permission if
                // that needs it (not on a tile start, the user is mid-game).
                if (!moveToBackOnStart && RecordingSettings.isDockEnabled(this) && !canDrawOverlays()) {
                    showOverlayPermissionDialog();
                }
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
                if (overlayPermissionDialog != null && overlayPermissionDialog.isShowing()) {
                    overlayPermissionDialog.dismiss();
                    overlayPermissionDialog = null;
                }
                recording.showDockIfEnabled();
            } else if (overlayPermissionDialog != null && overlayPermissionDialog.isShowing()) {
                Toast.makeText(this, "Permission not granted. Please enable it to use floating controls.", Toast.LENGTH_LONG).show();
            }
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
        if (requestCode == MIC_FOR_START_REQUEST_CODE) {
            // Empty results mean the request was interrupted, not answered
            if (grantResults.length > 0) requestScreenCapture();
            else moveToBackOnStart = false;
            return;
        }
        if (requestCode != PERMISSION_REQUEST_CODE && requestCode != NOTIFICATION_PERMISSION_REQUEST_CODE) {
            return;
        }
        for (int i = 0; i < permissions.length && i < grantResults.length; i++) {
            if (grantResults[i] == PackageManager.PERMISSION_GRANTED) continue;
            String denied = permissions[i];
            if (Manifest.permission.POST_NOTIFICATIONS.equals(denied)) {
                showLongToast("Notification permission denied. Please enable it in settings for full functionality.");
            } else if (Manifest.permission.RECORD_AUDIO.equals(denied)) {
                showLongToast("RECORD_AUDIO permission denied.");
            } else if (Manifest.permission.WRITE_EXTERNAL_STORAGE.equals(denied)) {
                showLongToast("WRITE_EXTERNAL_STORAGE permission denied.");
            } else {
                showLongToast("Permission denied: " + denied);
            }
        }
    }

    // ---- Floating dock / overlay permission ----------------------------------------

    private boolean canDrawOverlays() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);
    }

    private void showOverlayPermissionDialog() {
        if (isFinishing() || isDestroyed()) return;
        overlayPermissionDialog = new AlertDialog.Builder(this)
                .setTitle("Permission Required")
                .setMessage("This app needs 'Display over other apps' permission to show the floating recording controls. Please enable this permission to use all features.")
                .setCancelable(false)
                .setPositiveButton("Enable Permission", (dialog, which) -> {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName()));
                    startActivityForResult(intent, OVERLAY_PERMISSION_REQUEST_CODE);
                })
                .setNegativeButton("Cancel", (dialog, which) -> {
                    dialog.dismiss();
                    overlayPermissionDialog = null;
                    Toast.makeText(this, "Some features may not work without overlay permission", Toast.LENGTH_LONG).show();
                })
                .create();
        overlayPermissionDialog.show();
    }

    private void checkOverlayPermissionOnStart() {
        // Only needed for the floating controls; don't ask if they're hidden.
        if (RecordingSettings.isDockEnabled(this) && !canDrawOverlays()) {
            // Let the screen finish loading first
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (!canDrawOverlays()) showOverlayPermissionDialog();
            }, 1000);
        }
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
