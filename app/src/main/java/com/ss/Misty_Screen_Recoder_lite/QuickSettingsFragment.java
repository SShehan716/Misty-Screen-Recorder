package com.ss.Misty_Screen_Recoder_lite;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

public class QuickSettingsFragment extends Fragment {
    private ChipGroup qualityChipGroup;
    private CheckBox audioCheckbox;
    private ChipGroup audioSourceGroup;
    private Chip hdChip;
    private Chip sdChip;
    private OnSettingsChangedListener listener;

    // SharedPreferences keys
    private static final String PREF_AUDIO_ENABLED = "audio_enabled";

    public interface OnSettingsChangedListener {
        void onQualityChanged(boolean isHD);
        void onAudioChanged(boolean isEnabled);
    }

    public void setOnSettingsChangedListener(OnSettingsChangedListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_quick_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        qualityChipGroup = view.findViewById(R.id.quality_chip_group);
        audioCheckbox = view.findViewById(R.id.audio_checkbox);
        hdChip = view.findViewById(R.id.hd_chip);
        sdChip = view.findViewById(R.id.sd_chip);

        hdChip.setChipIconVisible(false);
        // Restore the saved quality before listeners attach, so it isn't re-picked every time
        (RecordingSettings.isQuickHd(requireContext()) ? hdChip : sdChip).setChecked(true);
        setupAudioSource(view);
        setupListeners();
        loadAudioPreference();
    }

    @Override
    public void onResume() {
        super.onResume();
        // The Advanced tab edits the same settings
        loadAudioPreference();
        syncAudioSource();
    }

    /** Mic / System audio / System + Mic; a single option (Android 9 and older) needs no choice. */
    private void setupAudioSource(View view) {
        audioSourceGroup = view.findViewById(R.id.audio_source_group);
        String[] options = RecordingSettings.getAudioSourceOptions();
        if (options.length < 2) {
            audioSourceGroup.setVisibility(View.GONE);
            return;
        }
        for (int i = 0; i < audioSourceGroup.getChildCount(); i++) {
            Chip chip = (Chip) audioSourceGroup.getChildAt(i);
            chip.setTag(options[i]);
            chip.setText(options[i]);
        }
        syncAudioSource();
        audioSourceGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty() || getContext() == null) return;
            RecordingSettings.setAudioSource(getContext(), (String) group.findViewById(checkedIds.get(0)).getTag());
        });
    }

    private void syncAudioSource() {
        if (audioSourceGroup == null || audioSourceGroup.getVisibility() == View.GONE) return;
        View match = audioSourceGroup.findViewWithTag(RecordingSettings.getAudioSource(requireContext()));
        // Legacy values ("Voice Call") have no chip; leave none selected
        if (match != null) audioSourceGroup.check(match.getId());
        updateAudioSourceEnabled(audioCheckbox.isChecked());
    }

    private void updateAudioSourceEnabled(boolean enabled) {
        for (int i = 0; i < audioSourceGroup.getChildCount(); i++) {
            audioSourceGroup.getChildAt(i).setEnabled(enabled);
        }
    }

    private void setupListeners() {
        qualityChipGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == View.NO_ID) return;
            if (getContext() != null) {
                RecordingSettings.setQuickHd(getContext(), checkedId == R.id.hd_chip);
            }
            if (listener != null) {
                listener.onQualityChanged(checkedId == R.id.hd_chip);
            }
        });

        audioCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (listener != null) {
                listener.onAudioChanged(isChecked);
            }
            saveAudioPreference(isChecked);
            updateAudioSourceEnabled(isChecked);
        });
    }

    private void loadAudioPreference() {
        if (!isAdded() || getContext() == null) {
            return;
        }

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        // Default to true (enabled) for first install, then use saved preference
        boolean audioEnabled = prefs.getBoolean(PREF_AUDIO_ENABLED, true);
        audioCheckbox.setChecked(audioEnabled);

        if (BuildConfig.DEBUG) {
            LogUtils.d("QuickSettingsFragment", "Audio preference loaded: " + audioEnabled);
        }
    }

    private void saveAudioPreference(boolean enabled) {
        if (!isAdded() || getContext() == null) {
            return;
        }

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        prefs.edit().putBoolean(PREF_AUDIO_ENABLED, enabled).apply();
    }

    public void setQuality(boolean isHD) {
        if (getView() != null && isAdded() && !isDetached()) {
            try {
                Chip chip = getView().findViewById(isHD ? R.id.hd_chip : R.id.sd_chip);
                if (chip != null) {
                    chip.setChecked(true);
                }
            } catch (Exception e) {
                LogUtils.e("QuickSettingsFragment", "Error setting quality: " + e.getMessage());
            }
        }
    }

    public void setAudioEnabled(boolean enabled) {
        if (audioCheckbox != null && isAdded() && !isDetached()) {
            try {
                audioCheckbox.setChecked(enabled);
            } catch (Exception e) {
                LogUtils.e("QuickSettingsFragment", "Error setting audio enabled: " + e.getMessage());
            }
        }
    }

    public void refreshHDChipState() {
        // HD is always available now; nothing to refresh.
    }
}
