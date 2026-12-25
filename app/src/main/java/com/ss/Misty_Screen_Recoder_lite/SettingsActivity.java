package com.ss.Misty_Screen_Recoder_lite;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.preference.PreferenceManager;

public class SettingsActivity extends AppCompatActivity {
    private static final String PRIVACY_POLICY_URL =
            "https://sshehan716.github.io/Misty-Screen-Recorder-Lite-Privacy-Policy";

    private SettingRow customRow, permissionRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        Toolbar toolbar = findViewById(R.id.settings_toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        ViewGroup list = findViewById(R.id.settings_list);
        SettingRow.addHeader(list, R.string.settings_recording);
        customRow = SettingRow.add(list, R.string.custom_quality,
                () -> startActivity(new Intent(this, CustomQualityActivity.class)));
        SettingRow.addSwitch(list, R.string.bubble_title, RecordingSettings.isDockEnabled(this), on -> {
            RecordingSettings.setDockEnabled(this, on);
            RecordingController.get(this).onDockPreferenceChanged(); // a recording in progress too
        }).summary(getString(R.string.setting_bubble_note));
        permissionRow = SettingRow.add(list, R.string.setting_bubble_permission, this::openOverlayPermission);

        SettingRow.addHeader(list, R.string.settings_app);
        boolean dark = PreferenceManager.getDefaultSharedPreferences(this).getBoolean("key_dark_mode", false);
        SettingRow.addSwitch(list, R.string.setting_dark, dark, this::setDarkTheme)
                .summary(getString(R.string.setting_dark_note));
        // No count here: this screen isn't behind the PIN
        SettingRow.add(list, R.string.private_vault, () -> startActivity(new Intent(this, VaultActivity.class)))
                .summary(getString(R.string.setting_vault_note));
        SettingRow.add(list, R.string.setting_rate, () -> ReviewPrompt.openStorePage(this))
                .summary(getString(R.string.setting_rate_note));
        SettingRow.add(list, R.string.setting_privacy, this::openPrivacyPolicy)
                .summary(getString(R.string.setting_privacy_note));
    }

    @Override
    protected void onResume() {
        super.onResume();
        customRow.summary(CustomQuality.summary(this));
        boolean allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);
        permissionRow.summary(getString(allowed ? R.string.setting_bubble_allowed : R.string.setting_bubble_not_allowed));
    }

    private void setDarkTheme(boolean dark) {
        PreferenceManager.getDefaultSharedPreferences(this).edit().putBoolean("key_dark_mode", dark).apply();
        // Recreates the open screens when the theme really changes
        AppCompatDelegate.setDefaultNightMode(dark
                ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
    }

    private void openOverlayPermission() {
        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())));
    }

    private void openPrivacyPolicy() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)));
        } catch (Exception e) {
            Toast.makeText(this, R.string.privacy_failed, Toast.LENGTH_SHORT).show();
        }
    }
}
