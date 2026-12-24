package com.ss.Misty_Screen_Recoder_lite;

import android.os.Bundle;
import android.view.ViewGroup;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import java.util.HashMap;
import java.util.Map;

/** Encoder, resolution, frame rate, bitrate and file format for the Custom quality. */
public class CustomQualityActivity extends AppCompatActivity {
    private final Map<String, SettingRow> rows = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_custom_quality);
        Toolbar toolbar = findViewById(R.id.custom_toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        CustomQuality.keepSupported(this);
        ViewGroup list = findViewById(R.id.custom_list);
        for (String key : CustomQuality.KEYS) {
            rows.put(key, SettingRow.add(list, title(key), () -> choose(key)));
        }
        showValues();

        findViewById(R.id.custom_use).setOnClickListener(v -> {
            RecordingSettings.setQuality(this, RecordingSettings.QUALITY_CUSTOM);
            finish();
        });
    }

    private void showValues() {
        for (String key : CustomQuality.KEYS) {
            rows.get(key).summary(CustomQuality.display(key, CustomQuality.get(this, key)));
        }
    }

    private void choose(String key) {
        ChoiceSheet sheet = new ChoiceSheet(this, getString(title(key)));
        String now = CustomQuality.get(this, key);
        String[] options = CustomQuality.options(this, key);
        boolean numbers = !key.equals(CustomQuality.ENCODER) && !key.equals(CustomQuality.FORMAT);
        for (int i = 0; i < options.length; i++) {
            // Largest first, as in "1080p, 720p, 480p"
            String option = options[numbers ? options.length - 1 - i : i];
            sheet.choice(CustomQuality.display(key, option), note(key, option), option.equals(now), () -> {
                CustomQuality.set(this, key, option);
                showValues(); // the others may have had to change too
            });
        }
        sheet.show();
    }

    private static int title(String key) {
        if (key.equals(CustomQuality.ENCODER)) return R.string.custom_encoder;
        if (key.equals(CustomQuality.RESOLUTION)) return R.string.custom_resolution;
        if (key.equals(CustomQuality.FRAMERATE)) return R.string.custom_framerate;
        if (key.equals(CustomQuality.BITRATE)) return R.string.custom_bitrate;
        return R.string.custom_format;
    }

    private String note(String key, String option) {
        if (key.equals(CustomQuality.ENCODER)) {
            return getString(option.startsWith("H.265") ? R.string.note_h265 : R.string.note_h264);
        }
        if (key.equals(CustomQuality.FORMAT)) {
            return getString(option.startsWith("3GP") ? R.string.note_3gp : R.string.note_mp4);
        }
        if (key.equals(CustomQuality.FRAMERATE)) {
            if (option.equals("60")) return getString(R.string.note_fps_high);
            if (option.equals("30")) return getString(R.string.note_fps_low);
        }
        if (key.equals(CustomQuality.BITRATE)) {
            if (option.equals("16 Mbps")) return getString(R.string.note_bitrate_high);
            if (option.equals("2 Mbps")) return getString(R.string.note_bitrate_low);
        }
        return null;
    }
}
