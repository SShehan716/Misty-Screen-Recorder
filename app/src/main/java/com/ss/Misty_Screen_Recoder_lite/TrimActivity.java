package com.ss.Misty_Screen_Recoder_lite;

import android.media.MediaMetadataRetriever;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.slider.Slider;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Simple video editor: pick a start/end range and save a lossless
 * trimmed copy next to the original recording.
 */
public class TrimActivity extends AppCompatActivity {
    private static final String EXTRA_URI = "extra_uri";
    private static final String EXTRA_NAME = "extra_name";

    private static final float MIN_LENGTH_SEC = 1f;

    private ExoPlayer player;
    private Slider startSlider, endSlider;
    private TextView rangeLabel, lengthLabel;
    private ProgressBar progressBar;
    private MaterialButton saveButton;

    private Uri sourceUri;
    private String sourceName;
    private long durationMs;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    static Intent intent(Context context, Uri uri, String name) {
        return new Intent(context, TrimActivity.class)
                .putExtra(EXTRA_URI, uri.toString())
                .putExtra(EXTRA_NAME, name);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        arrange(newConfig);
    }

    /** Video above the controls in portrait, beside them in landscape. */
    private void arrange(Configuration config) {
        boolean landscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout content = findViewById(R.id.trim_content);
        content.setOrientation(landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        View video = findViewById(R.id.trim_player_view), controls = findViewById(R.id.trim_controls);
        LinearLayout.LayoutParams v = (LinearLayout.LayoutParams) video.getLayoutParams();
        v.width = landscape ? 0 : ViewGroup.LayoutParams.MATCH_PARENT;
        v.height = landscape ? ViewGroup.LayoutParams.MATCH_PARENT : 0;
        video.setLayoutParams(v);
        LinearLayout.LayoutParams c = (LinearLayout.LayoutParams) controls.getLayoutParams();
        c.width = landscape ? 0 : ViewGroup.LayoutParams.MATCH_PARENT;
        c.height = landscape ? ViewGroup.LayoutParams.MATCH_PARENT : ViewGroup.LayoutParams.WRAP_CONTENT;
        c.weight = landscape ? 1 : 0;
        controls.setLayoutParams(c);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trim);

        Toolbar toolbar = findViewById(R.id.trim_toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        String uriString = getIntent().getStringExtra(EXTRA_URI);
        sourceName = getIntent().getStringExtra(EXTRA_NAME);
        if (uriString == null) {
            finish();
            return;
        }
        sourceUri = Uri.parse(uriString);

        startSlider = findViewById(R.id.trim_start);
        endSlider = findViewById(R.id.trim_end);
        lengthLabel = findViewById(R.id.trim_length_label);
        rangeLabel = findViewById(R.id.trim_range_label);
        progressBar = findViewById(R.id.trim_progress);
        saveButton = findViewById(R.id.trim_save_button);
        PlayerView playerView = findViewById(R.id.trim_player_view);
        arrange(getResources().getConfiguration());

        player = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(player);
        player.setMediaItem(MediaItem.fromUri(sourceUri));
        player.prepare();

        durationMs = readDurationMs();
        if (durationMs <= 0) {
            Toast.makeText(this, R.string.trim_load_failed, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        float durationSec = Math.max(1f, durationMs / 1000f);
        for (Slider slider : new Slider[]{startSlider, endSlider}) {
            slider.setValue(0f);
            slider.setValueTo(durationSec);
            slider.setLabelFormatter(value -> RecordingItem.duration((long) (value * 1000)));
        }
        endSlider.setValue(durationSec);
        // The handles keep at least a second between them
        startSlider.addOnChangeListener((slider, value, fromUser) -> {
            float latest = Math.max(0f, endSlider.getValue() - MIN_LENGTH_SEC);
            if (value > latest) slider.setValue(latest);
            onRangeChanged(slider.getValue(), fromUser);
        });
        endSlider.addOnChangeListener((slider, value, fromUser) -> {
            float earliest = Math.min(durationSec, startSlider.getValue() + MIN_LENGTH_SEC);
            if (value < earliest) slider.setValue(earliest);
            onRangeChanged(slider.getValue(), fromUser);
        });
        updateRangeLabel();

        saveButton.setOnClickListener(v -> saveTrimmed());
    }

    private long readDurationMs() {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(this, sourceUri);
            String duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            return duration != null ? Long.parseLong(duration) : 0;
        } catch (Exception e) {
            LogUtils.e("TrimActivity", "Duration read failed: " + e.getMessage());
            return 0;
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
            }
        }
    }

    /** Shows the picture at the handle being moved. */
    private void onRangeChanged(float previewSec, boolean fromUser) {
        updateRangeLabel();
        if (fromUser && player != null) player.seekTo((long) (previewSec * 1000));
    }

    private void updateRangeLabel() {
        float start = startSlider.getValue();
        float end = endSlider.getValue();
        rangeLabel.setText(getString(R.string.trim_range,
                RecordingItem.duration((long) (start * 1000)), RecordingItem.duration((long) (end * 1000))));
        lengthLabel.setText(getString(R.string.trim_length, RecordingItem.duration(((long) end - (long) start) * 1000)));
    }

    private void saveTrimmed() {
        float startSec = startSlider.getValue();
        float endSec = endSlider.getValue();
        if (endSec - startSec < MIN_LENGTH_SEC - 0.01f) {
            Toast.makeText(this, R.string.trim_too_short, Toast.LENGTH_SHORT).show();
            return;
        }

        saveButton.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        if (player != null) player.pause();

        long startUs = (long) (startSec * 1_000_000L);
        long endUs = (long) (endSec * 1_000_000L);

        executor.execute(() -> {
            try {
                String savedName = TrimUtils.trim(this, sourceUri, startUs, endUs, sourceName);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    saveButton.setEnabled(true);
                    Toast.makeText(this, getString(R.string.trim_saved, savedName), Toast.LENGTH_LONG).show();
                    finish();
                });
            } catch (Exception e) {
                LogUtils.e("TrimActivity", "Trim failed: " + e.getMessage());
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    saveButton.setEnabled(true);
                    Toast.makeText(this, getString(R.string.trim_failed, e.getMessage()), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) {
            player.release();
            player = null;
        }
        executor.shutdown();
    }
}
