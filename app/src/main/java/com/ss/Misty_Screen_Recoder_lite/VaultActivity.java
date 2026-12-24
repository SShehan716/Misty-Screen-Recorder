package com.ss.Misty_Screen_Recoder_lite;

import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateUtils;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Private vault: a PIN keypad, then the hidden videos. Vault items can be
 * played (decrypting to a temporary file first if needed), restored to the
 * gallery, or permanently deleted.
 */
public class VaultActivity extends AppCompatActivity implements RecordingsAdapter.Listener {
    private static final int MIN_PIN_LENGTH = 4;
    private static final int PLAY_REQUEST_CODE = 1;
    private static final String[] KEYS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "delete", "0", "ok"};

    private enum Step { UNLOCK, CREATE, REPEAT }

    private RecordingsAdapter adapter;
    private View pinView, contentView;
    private TextView pinTitle, pinDots, pinMessage, noteView;
    private GridLayout keypad;
    private Button okKey;
    private MenuItem changePinItem;
    private boolean unlocked = false;
    private boolean playing = false; // our own player is on top, so onStop isn't leaving
    @Nullable private Dialog openDialog;

    private Step step;
    private final StringBuilder pin = new StringBuilder();
    private boolean typing; // the last digit came from a hardware keyboard
    @Nullable private String firstPin; // while repeating a new one
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable lockCountdown = this::showLock;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vault);
        // Keep vault contents out of the recents screen and screenshots.
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);

        Toolbar toolbar = findViewById(R.id.vault_toolbar);
        toolbar.setNavigationOnClickListener(v -> back());
        // Not onBackPressed(): Android 16 no longer calls it for the Back gesture
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                back();
            }
        });
        changePinItem = toolbar.getMenu().add(R.string.change_pin);
        changePinItem.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        changePinItem.setOnMenuItemClickListener(item -> {
            askFor(Step.CREATE, R.string.pin_create_note);
            return true;
        });

        pinView = findViewById(R.id.vault_pin);
        pinTitle = findViewById(R.id.pin_title);
        pinDots = findViewById(R.id.pin_dots);
        pinMessage = findViewById(R.id.pin_message);
        contentView = findViewById(R.id.vault_content);
        noteView = findViewById(R.id.vault_note);
        RecyclerView recyclerView = findViewById(R.id.vault_list);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RecordingsAdapter(R.layout.item_recording, this);
        recyclerView.setAdapter(adapter);
        buildKeypad();

        if (PinManager.isPinSet(this)) {
            askFor(Step.UNLOCK, R.string.pin_enter_note);
        } else {
            askFor(Step.CREATE, R.string.pin_create_note);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        adapter.shutdown();
        // Remove decrypted playback copies whenever the vault closes.
        VaultManager.getInstance(this).clearPlaybackCache();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!playing && !isFinishing() && !isChangingConfigurations()) lock();
    }

    /** Home or Recents. onStop() can come a second or more later. */
    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (!playing) lock();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PLAY_REQUEST_CODE) return;
        playing = false;
        if (resultCode == VideoPlayerActivity.RESULT_LEFT_APP) lock();
    }

    /** The user left the app: ask for the PIN again. */
    private void lock() {
        if (!unlocked) return;
        unlocked = false;
        if (openDialog != null) openDialog.dismiss();
        adapter.setItems(new ArrayList<>());
        VaultManager.getInstance(this).clearPlaybackCache();
        askFor(Step.UNLOCK, R.string.pin_enter_note);
    }

    /** Back while changing the PIN returns to the videos; otherwise it leaves the vault. */
    private void back() {
        if (unlocked && pinView.getVisibility() == View.VISIBLE) {
            showContent();
        } else {
            finish();
        }
    }

    // ---------- PIN ----------

    private void buildKeypad() {
        keypad = findViewById(R.id.pin_keys);
        for (String key : KEYS) {
            Button button = (Button) LayoutInflater.from(this).inflate(R.layout.item_pin_key, keypad, false);
            if (key.equals("ok")) {
                okKey = button;
                button.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.button_primary));
                button.setTextColor(ContextCompat.getColor(this, R.color.white));
                button.setTextSize(16);
            } else if (key.equals("delete")) {
                button.setText(R.string.action_delete);
                button.setBackgroundTintList(ContextCompat.getColorStateList(this, android.R.color.transparent));
                button.setTextSize(16);
            } else {
                button.setText(key);
            }
            button.setOnClickListener(v -> press(key));
            keypad.addView(button);
        }
    }

    private void askFor(Step step, int message) {
        this.step = step;
        pin.setLength(0);
        if (step != Step.REPEAT) firstPin = null;
        contentView.setVisibility(View.GONE);
        pinView.setVisibility(View.VISIBLE);
        changePinItem.setVisible(false);
        pinTitle.setText(step == Step.UNLOCK ? R.string.pin_enter
                : step == Step.CREATE ? R.string.pin_create : R.string.pin_repeat);
        okKey.setText(step == Step.UNLOCK ? R.string.pin_open
                : step == Step.CREATE ? R.string.pin_next : R.string.pin_save);
        if (message == 0) pinMessage.setText(null);
        else pinMessage.setText(message);
        showDots();
        if (step == Step.UNLOCK) showLock();
    }

    /** After too many wrong PINs: disables the keypad and counts down. */
    private void showLock() {
        handler.removeCallbacks(lockCountdown);
        long waitMs = PinManager.lockRemainingMs(this);
        boolean wasLocked = !okKey.isEnabled();
        for (int i = 0; i < keypad.getChildCount(); i++) {
            keypad.getChildAt(i).setEnabled(waitMs <= 0);
            keypad.getChildAt(i).setAlpha(waitMs <= 0 ? 1f : 0.4f);
        }
        if (waitMs > 0) {
            pinTitle.setText(R.string.pin_locked);
            pinMessage.setText(getString(R.string.pin_locked_note, DateUtils.formatElapsedTime((waitMs + 999) / 1000)));
            handler.postDelayed(lockCountdown, 1000);
        } else if (wasLocked) {
            pinTitle.setText(R.string.pin_enter);
            pinMessage.setText(R.string.pin_enter_note);
        }
    }

    private void press(String key) {
        if (key.equals("ok")) {
            submit();
            return;
        }
        if (!key.equals("delete")) {
            pin.append(key);
        } else if (pin.length() > 0) {
            pin.setLength(pin.length() - 1);
        }
        showDots();
    }

    private void showDots() {
        StringBuilder dots = new StringBuilder();
        for (int i = 0; i < pin.length(); i++) dots.append('\u2022');
        pinDots.setText(dots);
        pinDots.setContentDescription(getResources().getQuantityString(
                R.plurals.pin_digits_entered, pin.length(), pin.length()));
    }

    private void submit() {
        String entered = pin.toString();
        if (entered.length() < MIN_PIN_LENGTH) {
            pinMessage.setText(R.string.pin_too_short);
            return;
        }
        if (step == Step.UNLOCK) {
            if (PinManager.verifyPin(this, entered)) {
                showContent();
            } else {
                askFor(Step.UNLOCK, R.string.pin_wrong);
            }
        } else if (step == Step.CREATE) {
            firstPin = entered;
            askFor(Step.REPEAT, 0);
        } else if (entered.equals(firstPin)) {
            PinManager.setPin(this, entered);
            Toast.makeText(this, R.string.pin_saved, Toast.LENGTH_SHORT).show();
            showContent();
        } else {
            askFor(Step.CREATE, R.string.pin_mismatch);
        }
    }

    /** Typing on a hardware keyboard. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && pinView.getVisibility() == View.VISIBLE && okKey.isEnabled()) {
            char c = event.getNumber();
            int code = event.getKeyCode();
            if (c >= '0' && c <= '9') {
                typing = true;
                press(String.valueOf(c));
                return true;
            }
            if (code == KeyEvent.KEYCODE_DEL) {
                press("delete");
                return true;
            }
            // Otherwise Enter presses the focused key, for people moving around with the arrows
            if (typing && (code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                typing = false;
                submit();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void showContent() {
        unlocked = true;
        firstPin = null;
        pin.setLength(0);
        pinView.setVisibility(View.GONE);
        contentView.setVisibility(View.VISIBLE);
        changePinItem.setVisible(true);
        loadVaultItems();
    }

    // ---------- data ----------

    private void loadVaultItems() {
        if (!unlocked) return;
        List<VaultManager.VaultItem> vaultItems = VaultManager.getInstance(this).listItems();
        List<RecordingItem> items = new ArrayList<>();
        for (VaultManager.VaultItem vaultItem : vaultItems) {
            RecordingItem item = new RecordingItem();
            item.vaultItem = vaultItem;
            item.file = vaultItem.getFile(this);
            item.displayName = vaultItem.originalName;
            item.sizeBytes = vaultItem.sizeBytes;
            item.dateAddedMs = vaultItem.dateAdded;
            item.encrypted = vaultItem.encrypted;
            items.add(item);
        }
        adapter.setItems(items);
        noteView.setText(items.isEmpty() ? R.string.vault_empty : R.string.vault_note);
    }

    // ---------- item actions ----------

    @Override
    public void onItemClick(RecordingItem item) {
        playItem(item);
    }

    @Override
    public void onItemMenuClick(RecordingItem item) {
        openDialog = new ChoiceSheet(this, item.title(this))
                .action(getString(R.string.action_play), null, () -> playItem(item))
                .action(getString(R.string.action_restore), getString(R.string.note_restore), () -> restoreItem(item))
                .dangerAction(getString(R.string.action_delete), getString(R.string.note_delete), () -> confirmDelete(item))
                .show();
    }

    private void playItem(RecordingItem item) {
        if (item.encrypted) {
            Toast.makeText(this, R.string.vault_decrypting, Toast.LENGTH_SHORT).show();
        }
        VaultManager.getInstance(this).preparePlayback(item.vaultItem, new VaultManager.FileCallback() {
            @Override
            public void onSuccess(java.io.File file) {
                if (!unlocked || isDestroyed()) { // left while it was decrypting
                    VaultManager.getInstance(VaultActivity.this).clearPlaybackCache();
                    return;
                }
                playing = true;
                startActivityForResult(VideoPlayerActivity.intent(VaultActivity.this, Uri.fromFile(file), item), PLAY_REQUEST_CODE);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(VaultActivity.this, getString(R.string.vault_play_failed, message), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void restoreItem(RecordingItem item) {
        Toast.makeText(this, R.string.vault_restoring, Toast.LENGTH_SHORT).show();
        VaultManager.getInstance(this).restoreVideo(item.vaultItem, new VaultManager.Callback() {
            @Override
            public void onSuccess() {
                Toast.makeText(VaultActivity.this, R.string.vault_restored, Toast.LENGTH_SHORT).show();
                loadVaultItems();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(VaultActivity.this, getString(R.string.vault_restore_failed, message), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void confirmDelete(RecordingItem item) {
        openDialog = new AlertDialog.Builder(this)
                .setTitle(R.string.action_delete)
                .setMessage(getString(R.string.delete_confirm, item.title(this)))
                .setPositiveButton(R.string.action_delete, (dialog, which) ->
                        VaultManager.getInstance(this).deleteVideo(item.vaultItem, new VaultManager.Callback() {
                            @Override
                            public void onSuccess() {
                                Toast.makeText(VaultActivity.this, R.string.deleted, Toast.LENGTH_SHORT).show();
                                loadVaultItems();
                            }

                            @Override
                            public void onError(String message) {
                                Toast.makeText(VaultActivity.this, R.string.delete_failed, Toast.LENGTH_SHORT).show();
                            }
                        }))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
