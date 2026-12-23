package com.ss.Misty_Screen_Recoder_lite;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.appcompat.content.res.AppCompatResources;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;

import com.hbisoft.hbrecorder.HBRecorderCodecInfo;

import java.util.ArrayList;

public class AdvancedSettingsFragment extends Fragment {
    private AutoCompleteTextView encoderDropdown;
    private AutoCompleteTextView resolutionDropdown;
    private AutoCompleteTextView framerateDropdown;
    private AutoCompleteTextView bitrateDropdown;
    private AutoCompleteTextView outputFormatDropdown;
    private AutoCompleteTextView audioSourceDropdown;
    private CheckBox audioCheckbox;
    private OnSettingsChangedListener listener;

    // SharedPreferences keys
    private static final String PREF_AUDIO_ENABLED = "audio_enabled";

    public interface OnSettingsChangedListener {
        void onSettingsChanged();
    }

    public void setOnSettingsChangedListener(OnSettingsChangedListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_advanced_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        encoderDropdown = view.findViewById(R.id.encoder_dropdown);
        resolutionDropdown = view.findViewById(R.id.resolution_dropdown);
        framerateDropdown = view.findViewById(R.id.framerate_dropdown);
        bitrateDropdown = view.findViewById(R.id.bitrate_dropdown);
        outputFormatDropdown = view.findViewById(R.id.output_format_dropdown);
        audioSourceDropdown = view.findViewById(R.id.audio_source_dropdown);
        audioCheckbox = view.findViewById(R.id.advanced_audio_checkbox);

        setupDropdowns();
        setupListeners();
        loadAudioPreference();
    }

    @Override
    public void onResume() {
        super.onResume();
        // The Quick tab edits the same audio settings
        loadAudioPreference();
        restore(audioSourceDropdown, RecordingSettings.getAudioSource(requireContext()));
    }

    private void setupDropdowns() {
        HBRecorderCodecInfo codecInfo = new HBRecorderCodecInfo();
        codecInfo.setContext(requireContext());

        ArrayList<String> supportedFormats = codecInfo.getSupportedVideoFormats();
        if (supportedFormats == null || supportedFormats.isEmpty()) {
            Toast.makeText(requireContext(), "No supported video codecs found. Screen recording is not supported on this device.", Toast.LENGTH_LONG).show();
            // Optionally, disable the record button or settings here
            return;
        }

        // Video Encoder options (by supported MIME types) - User-friendly names
        ArrayList<String> encoders = new ArrayList<>();
        for (String format : supportedFormats) {
            if (format.equals("MPEG_4")) encoders.add("H264");
            if (format.equals("THREE_GPP")) encoders.add("H263");
        }
        if (encoders.isEmpty()) encoders.add("H264"); // fallback
        
        // Convert to user-friendly names
        ArrayList<String> userFriendlyEncoders = convertToUserFriendlyEncoders(encoders);
        ArrayAdapter<String> encoderAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, userFriendlyEncoders);
        encoderDropdown.setAdapter(encoderAdapter);
        encoderDropdown.setText(userFriendlyEncoders.get(0), false);

        // Output format options (supported video formats) - User-friendly names
        ArrayList<String> userFriendlyFormats = convertToUserFriendlyFormats(supportedFormats);
        ArrayAdapter<String> formatAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, userFriendlyFormats);
        outputFormatDropdown.setAdapter(formatAdapter);
        outputFormatDropdown.setText(userFriendlyFormats.get(0), false);

        // Resolution options (filter by isSizeSupported) - test with multiple formats
        String[] allResolutions = {"480p", "720p", "1080p", "1440p", "2160p"};
        ArrayList<String> supportedResolutions = new ArrayList<>();
        
        // Test with multiple formats to get better resolution support
        String[] testFormats = {"video/avc", "video/hevc"};
        
        for (String res : allResolutions) {
            int w = 480, h = 854;  // Default for 480p
            if (res.equals("720p")) { w = 720; h = 1280; }
            if (res.equals("1080p")) { w = 1080; h = 1920; }
            if (res.equals("1440p")) { w = 1440; h = 2560; }
            if (res.equals("2160p")) { w = 2160; h = 3840; }
            
            boolean resolutionSupported = false;
            
            // Test with multiple formats
            for (String format : testFormats) {
                try {
                    if (codecInfo.isSizeSupported(w, h, format)) {
                        resolutionSupported = true;
                        if (BuildConfig.DEBUG) {
                            LogUtils.d("AdvancedSettingsFragment", "Resolution " + res + " (" + w + "x" + h + ") supported with format: " + format);
                        }
                        break;
                    }
                } catch (Exception e) {
                    if (BuildConfig.DEBUG) {
                        LogUtils.d("AdvancedSettingsFragment", "Error testing resolution " + res + " with format " + format + ": " + e.getMessage());
                    }
                }
            }
            
            if (resolutionSupported) {
                supportedResolutions.add(res);
            } else {
                if (BuildConfig.DEBUG) {
                    LogUtils.d("AdvancedSettingsFragment", "Resolution " + res + " (" + w + "x" + h + ") not supported with any format");
                }
            }
        }
        
        if (supportedResolutions.isEmpty()) {
            supportedResolutions.add("720p");
            if (BuildConfig.DEBUG) {
                LogUtils.w("AdvancedSettingsFragment", "No resolutions detected, using 720p fallback");
            }
        }
        
        ArrayAdapter<String> resolutionAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, supportedResolutions);
        resolutionDropdown.setAdapter(resolutionAdapter);
        resolutionDropdown.setText(supportedResolutions.get(0), false);

        // Frame rate options (filter by getMaxSupportedFrameRate) - improved detection
        String[] allFramerates = {"24", "30", "60"};
        ArrayList<String> supportedFramerates = new ArrayList<>();
        
        // Test each frame rate individually with different resolutions
        for (String fr : allFramerates) {
            double requestedFps = Double.parseDouble(fr);
            boolean frameRateSupported = false;
            
            // Test with multiple resolutions to see if this frame rate is supported
            int[] testResolutions = {
                720, 1280,   // 720p
                1080, 1920,  // 1080p
                1440, 2560   // 1440p
            };
            
            for (int i = 0; i < testResolutions.length; i += 2) {
                int testWidth = testResolutions[i];
                int testHeight = testResolutions[i + 1];
                
                try {
                    double maxFps = codecInfo.getMaxSupportedFrameRate(testWidth, testHeight, "video/avc");
                    
                    if (BuildConfig.DEBUG) {
                        LogUtils.d("AdvancedSettingsFragment", "Frame rate " + fr + " - Test resolution: " + testWidth + "x" + testHeight + " - Max supported: " + maxFps + " - Supported: " + (requestedFps <= maxFps));
                    }
                    
                    if (requestedFps <= maxFps) {
                        frameRateSupported = true;
                        break; // If supported at any resolution, we can use this frame rate
                    }
                } catch (Exception e) {
                    if (BuildConfig.DEBUG) {
                        LogUtils.d("AdvancedSettingsFragment", "Error testing frame rate " + fr + " at " + testWidth + "x" + testHeight + ": " + e.getMessage());
                    }
                }
            }
            
            if (frameRateSupported) {
                supportedFramerates.add(fr);
                if (BuildConfig.DEBUG) {
                    LogUtils.d("AdvancedSettingsFragment", "Frame rate " + fr + " is supported");
                }
            } else {
                if (BuildConfig.DEBUG) {
                    LogUtils.d("AdvancedSettingsFragment", "Frame rate " + fr + " is NOT supported");
                }
            }
        }
        
        if (supportedFramerates.isEmpty()) {
            supportedFramerates.add("30");
            LogUtils.w("AdvancedSettingsFragment", "No frame rates detected, using 30 FPS fallback");
        }
        
        ArrayAdapter<String> framerateAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, supportedFramerates);
        framerateDropdown.setAdapter(framerateAdapter);
        framerateDropdown.setText(supportedFramerates.get(0), false);

        // Bitrate options (filter by getMaxSupportedBitrate) - test with multiple formats
        String[] allBitrates = {"2 Mbps", "4 Mbps", "8 Mbps", "16 Mbps", "32 Mbps"};
        ArrayList<String> supportedBitrates = new ArrayList<>();
        
        // Try multiple formats to get the best bitrate support
        int maxBitrate = 0;
        String bestFormatForBitrate = "video/avc";
        
        // Test with different formats to find the highest supported bitrate
        String[] bitrateTestFormats = {"video/avc", "video/hevc"};
        
        for (String format : bitrateTestFormats) {
            try {
                int bitrate = codecInfo.getMaxSupportedBitrate(format);
                if (bitrate > maxBitrate) {
                    maxBitrate = bitrate;
                    bestFormatForBitrate = format;
                }
                if (BuildConfig.DEBUG) {
                    LogUtils.d("AdvancedSettingsFragment", "Format " + format + " - Max bitrate: " + bitrate + " bps (" + (bitrate/1000000) + " Mbps)");
                }
            } catch (Exception e) {
                if (BuildConfig.DEBUG) {
                    LogUtils.d("AdvancedSettingsFragment", "Format " + format + " - Error getting bitrate: " + e.getMessage());
                }
            }
        }
        
        if (BuildConfig.DEBUG) {
            LogUtils.d("AdvancedSettingsFragment", "Best format for bitrate: " + bestFormatForBitrate + " - Max bitrate: " + maxBitrate + " bps (" + (maxBitrate/1000000) + " Mbps)");
        }
        
        for (String br : allBitrates) {
            int val = Integer.parseInt(br.split(" ")[0]) * 1000000;
            
            if (BuildConfig.DEBUG) {
                LogUtils.d("AdvancedSettingsFragment", "Bitrate " + br + " (" + val + " bps) - Supported: " + (val <= maxBitrate));
            }
            
            if (val <= maxBitrate) {
                supportedBitrates.add(br);
            }
        }
        
        if (supportedBitrates.isEmpty()) {
            supportedBitrates.add("4 Mbps");
            LogUtils.w("AdvancedSettingsFragment", "No bitrates detected, using 4 Mbps fallback");
        }
        
        ArrayAdapter<String> bitrateAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, supportedBitrates);
        bitrateDropdown.setAdapter(bitrateAdapter);
        bitrateDropdown.setText(supportedBitrates.get(0), false);

        // Audio source options - mic / system audio / both (system needs Android 10+)
        String[] audioSources = RecordingSettings.getAudioSourceOptions();
        ArrayAdapter<String> audioSourceAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, audioSources);
        audioSourceDropdown.setAdapter(audioSourceAdapter);
        audioSourceDropdown.setText(audioSources[0], false);

        restoreSavedSelections();
    }

    /**
     * Put the user's previously saved choices back into the dropdowns. Values the
     * device no longer supports are skipped, leaving the detected default.
     */
    private void restoreSavedSelections() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(requireContext());
        // Defaults (nothing saved yet) match RecordingSettings' fallbacks rather than
        // the first list item, which can be 480p / 2 Mbps / MPEG_2_TS.
        restore(encoderDropdown, prefs.getString(RecordingSettings.KEY_ADV_ENCODER, "H.264 (Best Compatibility)"));
        restore(resolutionDropdown, prefs.getString(RecordingSettings.KEY_ADV_RESOLUTION, "720p"));
        restore(framerateDropdown, prefs.getString(RecordingSettings.KEY_ADV_FRAMERATE, "30"));
        restore(bitrateDropdown, prefs.getString(RecordingSettings.KEY_ADV_BITRATE, "4 Mbps"));
        restore(outputFormatDropdown, prefs.getString(RecordingSettings.KEY_ADV_OUTPUT_FORMAT, "MP4 (Best Quality)"));
        restore(audioSourceDropdown, prefs.getString(RecordingSettings.KEY_ADV_AUDIO_SOURCE, null));
        // Persist what is shown, so a recording (including one from the tile)
        // uses exactly the values on screen even if the user never touched them.
        saveSettings();
    }

    private static void restore(AutoCompleteTextView dropdown, @Nullable String saved) {
        if (saved == null || dropdown.getAdapter() == null) return;
        for (int i = 0; i < dropdown.getAdapter().getCount(); i++) {
            if (saved.equals(String.valueOf(dropdown.getAdapter().getItem(i)))) {
                dropdown.setText(saved, false);
                return;
            }
        }
    }

    // Choices are only persisted here; RecordingSettings applies them to the
    // recorder right before each recording.
    private void setupListeners() {
        encoderDropdown.setOnItemClickListener((parent, view, position, id) -> onDropdownChanged());
        resolutionDropdown.setOnItemClickListener((parent, view, position, id) -> onDropdownChanged());
        framerateDropdown.setOnItemClickListener((parent, view, position, id) -> onDropdownChanged());
        bitrateDropdown.setOnItemClickListener((parent, view, position, id) -> onDropdownChanged());
        outputFormatDropdown.setOnItemClickListener((parent, view, position, id) -> onDropdownChanged());
        audioSourceDropdown.setOnItemClickListener((parent, view, position, id) -> onDropdownChanged());

        audioCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            saveAudioPreference(isChecked);
            notifySettingsChanged();
            // Keep the Quick tab's checkbox in step
            if (getActivity() instanceof MainActivity && isAdded() && !isDetached()) {
                ((MainActivity) getActivity()).updateAudioState(isChecked);
            }
        });
    }

    private void onDropdownChanged() {
        saveSettings();
        notifySettingsChanged();
    }

    /** Quick tab's audio checkbox changed. No-op if the value is the same. */
    public void setAudioEnabled(boolean enabled) {
        if (audioCheckbox != null && isAdded() && audioCheckbox.isChecked() != enabled) {
            audioCheckbox.setChecked(enabled);
        }
    }

    private void notifySettingsChanged() {
        if (listener != null) {
            listener.onSettingsChanged();
        }
    }

    private void loadAudioPreference() {
        // Check if fragment is attached and has context
        if (!isAdded() || getContext() == null) {
            return;
        }
        
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        // Default to true (enabled) for first install, then use saved preference
        boolean audioEnabled = prefs.getBoolean(PREF_AUDIO_ENABLED, true);
        audioCheckbox.setChecked(audioEnabled);
        
        if (BuildConfig.DEBUG) {
            LogUtils.d("AdvancedSettingsFragment", "Audio preference loaded: " + audioEnabled);
        }
    }
    
    private void saveAudioPreference(boolean enabled) {
        // Check if fragment is attached and has context
        if (!isAdded() || getContext() == null) {
            return;
        }
        
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        prefs.edit().putBoolean(PREF_AUDIO_ENABLED, enabled).apply();
    }
    
    private void saveSettings() {
        // Check if fragment is attached and has context
        if (!isAdded() || getContext() == null) {
            return;
        }
        
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        SharedPreferences.Editor editor = prefs.edit();
        
        // Save all current settings
        editor.putString("saved_encoder", encoderDropdown.getText().toString());
        editor.putString("saved_resolution", resolutionDropdown.getText().toString().replace(" 🔒", ""));
        editor.putString("saved_framerate", framerateDropdown.getText().toString().replace(" 🔒", ""));
        editor.putString("saved_bitrate", bitrateDropdown.getText().toString().replace(" 🔒", ""));
        editor.putString("saved_output_format", outputFormatDropdown.getText().toString());
        editor.putString("saved_audio_source", audioSourceDropdown.getText().toString());
        
        editor.apply();
        
        if (BuildConfig.DEBUG) {
            LogUtils.d("AdvancedSettingsFragment", "Settings saved successfully");
        }
    }
    
    public void refreshAudioControlsState() {
        // No audio unlock logic, always enabled
    }

    private void updateAudioControlsState() {
        // No audio unlock logic, always enabled
    }
    
/**
     * Convert technical format names to user-friendly names
     */
    private ArrayList<String> convertToUserFriendlyFormats(ArrayList<String> supportedFormats) {
        ArrayList<String> userFriendlyFormats = new ArrayList<>();
        
        for (String format : supportedFormats) {
            switch (format) {
                case "MPEG_4":
                    userFriendlyFormats.add("MP4 (Best Quality)");
                    break;
                case "THREE_GPP":
                    userFriendlyFormats.add("3GP (Small File Size)");
                    break;
                default:
                    // Other containers (WebM, MPEG-TS) can't hold our AAC audio or
                    // aren't accepted by the gallery
                    break;
            }
        }
        if (userFriendlyFormats.isEmpty()) userFriendlyFormats.add("MP4 (Best Quality)");
        
        return userFriendlyFormats;
    }
    
/**
     * Convert technical encoder names to user-friendly names
     */
    private ArrayList<String> convertToUserFriendlyEncoders(ArrayList<String> encoders) {
        ArrayList<String> userFriendlyEncoders = new ArrayList<>();
        
        for (String encoder : encoders) {
            switch (encoder) {
                case "H264":
                    userFriendlyEncoders.add("H.264 (Best Compatibility)");
                    break;
                case "H265":
                    userFriendlyEncoders.add("H.265 (Better Compression)");
                    break;
                case "H263":
                    userFriendlyEncoders.add("H.263 (Legacy Support)");
                    break;
                default:
                    userFriendlyEncoders.add(encoder); // Keep original if unknown
                    break;
            }
        }
        
        return userFriendlyEncoders;
    }
}
