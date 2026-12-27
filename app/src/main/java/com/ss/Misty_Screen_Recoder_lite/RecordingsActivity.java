package com.ss.Misty_Screen_Recoder_lite;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.format.Formatter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.lifecycle.Lifecycle;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * All recordings in a grid: play, trim, share, hide in the vault or delete.
 * Deleting waits for the Undo message to go away before the file is removed.
 */
public class RecordingsActivity extends AppCompatActivity implements RecordingsAdapter.Listener {
    private static final int REQUEST_MEDIA_PERMISSION = 4001;
    private static final int REQUEST_DELETE = 4002;
    private static final int UNDO_MS = 6000;

    private RecordingsAdapter adapter;
    private TextView countView;
    private RecyclerView recyclerView;
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    @Nullable private RecordingItem pendingDelete;
    @Nullable private Snackbar undoBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recordings);

        Toolbar toolbar = findViewById(R.id.recordings_toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setOnMenuItemClickListener(item -> {
            startActivity(new Intent(this, VaultActivity.class));
            return true;
        });

        countView = findViewById(R.id.recordings_count);
        recyclerView = findViewById(R.id.recordings_list);
        int columns = Math.max(2, getResources().getConfiguration().screenWidthDp / 200);
        recyclerView.setLayoutManager(new GridLayoutManager(this, columns));
        adapter = new RecordingsAdapter(R.layout.item_recording_grid, this);
        recyclerView.setAdapter(adapter);

        // Without the permission Android 10 to 12 only hide recordings from a previous
        // install, so ask once there and don't insist.
        if (!RecordingsLoader.hasPermission(this)
                && (!RecordingsLoader.canList(this) || shouldAskForOldRecordings())) {
            ActivityCompat.requestPermissions(this,
                    new String[]{RecordingsLoader.permission()}, REQUEST_MEDIA_PERMISSION);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadRecordings();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Leaving the screen ends the chance to undo
        if (undoBar != null) undoBar.dismiss();
        commitDelete();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        loader.shutdown();
        adapter.shutdown();
    }

    // ---------- permissions ----------

    private boolean shouldAskForOldRecordings() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        if (prefs.getBoolean("asked_media_permission", false)) return false;
        prefs.edit().putBoolean("asked_media_permission", true).apply();
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_MEDIA_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadRecordings();
            } else if (!RecordingsLoader.canList(this)) {
                Toast.makeText(this, R.string.media_permission_needed, Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    // ---------- data ----------

    private void loadRecordings() {
        if (loader.isShutdown() || !RecordingsLoader.canList(this)) return;
        loader.execute(() -> {
            List<RecordingItem> items = RecordingsLoader.load(this, Integer.MAX_VALUE);
            runOnUiThread(() -> {
                if (!isDestroyed()) show(items);
            });
        });
    }

    private void show(List<RecordingItem> items) {
        if (pendingDelete != null) {
            for (Iterator<RecordingItem> it = items.iterator(); it.hasNext(); ) {
                if (it.next().uri.equals(pendingDelete.uri)) it.remove();
            }
        }
        adapter.setItems(items);
        countView.setText(items.isEmpty() ? getString(R.string.recent_empty)
                : getResources().getQuantityString(R.plurals.recordings_count, items.size(), items.size()));
    }

    // ---------- item actions ----------

    @Override
    public void onItemClick(RecordingItem item) {
        startActivity(VideoPlayerActivity.intent(this, item));
    }

    @Override
    public void onItemMenuClick(RecordingItem item) {
        new ChoiceSheet(this, item.title(this))
                .action(getString(R.string.action_play),
                        item.durationMs > 0 ? RecordingItem.duration(item.durationMs) : null,
                        () -> onItemClick(item))
                .action(getString(R.string.action_trim), getString(R.string.note_trim),
                        () -> startActivity(TrimActivity.intent(this, item.uri, item.displayName)))
                .action(getString(R.string.action_share), Formatter.formatShortFileSize(this, item.sizeBytes),
                        () -> VideoPlayerActivity.share(this, item.uri))
                .action(getString(R.string.action_hide_vault), getString(R.string.note_hide), () -> chooseHide(item))
                .dangerAction(getString(R.string.action_delete), getString(R.string.note_delete), () -> deleteWithUndo(item))
                .show();
    }

    private void chooseHide(RecordingItem item) {
        // The vault needs a PIN before anything can be hidden.
        if (!PinManager.isPinSet(this)) {
            Toast.makeText(this, R.string.vault_set_pin_first, Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, VaultActivity.class));
            return;
        }
        new ChoiceSheet(this, getString(R.string.hide_title))
                .action(getString(R.string.hide_only), getString(R.string.hide_only_note), () -> hide(item, false))
                .action(getString(R.string.hide_and_encrypt), getString(R.string.hide_and_encrypt_note), () -> hide(item, true))
                .show();
    }

    private void hide(RecordingItem item, boolean encrypt) {
        Toast.makeText(this, R.string.vault_hiding, Toast.LENGTH_SHORT).show();
        VaultManager.getInstance(this).hideVideo(item.uri, item.displayName, encrypt, new VaultManager.Callback() {
            @Override
            public void onSuccess() {
                Toast.makeText(RecordingsActivity.this,
                        encrypt ? R.string.vault_hidden_encrypted : R.string.vault_hidden, Toast.LENGTH_SHORT).show();
                loadRecordings();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(RecordingsActivity.this,
                        getString(R.string.vault_hide_failed, message), Toast.LENGTH_LONG).show();
                loadRecordings();
            }
        });
    }

    // ---------- delete ----------

    /** Takes the recording off the list now; the file goes when Undo is no longer offered. */
    private void deleteWithUndo(RecordingItem item) {
        commitDelete(); // an earlier one still waiting
        pendingDelete = item;
        loadRecordings();
        Snackbar bar = Snackbar.make(recyclerView, R.string.recording_deleted, UNDO_MS);
        bar.setAction(R.string.undo, v -> {
            if (pendingDelete == item) pendingDelete = null;
            loadRecordings();
        });
        bar.addCallback(new Snackbar.Callback() {
            @Override
            public void onDismissed(Snackbar dismissed, int event) {
                if (pendingDelete == item) commitDelete();
            }
        });
        undoBar = bar;
        bar.show();
    }

    private void commitDelete() {
        RecordingItem item = pendingDelete;
        if (item == null) return;
        pendingDelete = null;
        boolean deleted = false;
        try {
            deleted = getContentResolver().delete(item.uri, null, null) > 0;
        } catch (SecurityException e) {
            // The video belongs to a previous install; only the system can ask for that.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    && getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
                try {
                    ArrayList<Uri> uris = new ArrayList<>();
                    uris.add(item.uri);
                    startIntentSenderForResult(
                            MediaStore.createDeleteRequest(getContentResolver(), uris).getIntentSender(),
                            REQUEST_DELETE, null, 0, 0, 0);
                    return;
                } catch (Exception ex) {
                    LogUtils.e("RecordingsActivity", "Delete request failed: " + ex.getMessage());
                }
            }
        }
        if (!deleted) {
            Toast.makeText(this, R.string.delete_failed, Toast.LENGTH_SHORT).show();
            loadRecordings();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_DELETE) loadRecordings();
    }
}
