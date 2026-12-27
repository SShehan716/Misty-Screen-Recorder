package com.hbisoft.hbrecorder;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.Icon;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;

import androidx.annotation.RequiresApi;

import android.os.Looper;
import android.os.ResultReceiver;
import android.util.Log;

import java.io.FileDescriptor;
import java.sql.Date;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.Objects;

import static com.hbisoft.hbrecorder.Constants.ERROR_KEY;
import static com.hbisoft.hbrecorder.Constants.ERROR_REASON_KEY;
import static com.hbisoft.hbrecorder.Constants.GENERAL_ERROR;
import static com.hbisoft.hbrecorder.Constants.MAX_FILE_SIZE_REACHED_ERROR;
import static com.hbisoft.hbrecorder.Constants.MAX_FILE_SIZE_KEY;
import static com.hbisoft.hbrecorder.Constants.NO_SPECIFIED_MAX_SIZE;
import static com.hbisoft.hbrecorder.Constants.ON_COMPLETE;
import static com.hbisoft.hbrecorder.Constants.ON_COMPLETE_KEY;
import static com.hbisoft.hbrecorder.Constants.ON_PAUSE;
import static com.hbisoft.hbrecorder.Constants.ON_PAUSE_KEY;
import static com.hbisoft.hbrecorder.Constants.ON_RESUME;
import static com.hbisoft.hbrecorder.Constants.ON_RESUME_KEY;
import static com.hbisoft.hbrecorder.Constants.ON_START;
import static com.hbisoft.hbrecorder.Constants.ON_START_KEY;
import static com.hbisoft.hbrecorder.Constants.SAVE_FAILED_ERROR;
import static com.hbisoft.hbrecorder.Constants.WARNING_KEY;
import static com.hbisoft.hbrecorder.Constants.WARNING_LOW_STORAGE;
import static com.hbisoft.hbrecorder.Constants.WARNING_NO_AUDIO;
import static com.hbisoft.hbrecorder.Constants.SETTINGS_ERROR;

/**
 * Created by HBiSoft on 13 Aug 2019
 * Copyright (c) 2019 . All rights reserved.
 */

public class ScreenRecordService extends Service {

    private static final String TAG = "ScreenRecordService";
    private long maxFileSize = NO_SPECIFIED_MAX_SIZE;
    private boolean hasMaxFileBeenReached = false;
    private int mScreenWidth;
    private int mScreenHeight;
    private int mScreenDensity;
    private int mResultCode;
    private Intent mResultData;
    private boolean isVideoHD;
    private boolean isAudioEnabled;
    private String path;

    private String outputFormat;

    private MediaProjection mMediaProjection;
    private MediaRecorder mMediaRecorder;
    private VirtualDisplay mVirtualDisplay;
    private FrameRelay frameRelay;

    // The screen is in the other orientation than the video frame
    private boolean screenTurned = false;
    // Recorded time in the video's own orientation / turned, to pick the way up at the end
    private long uprightMs = 0;
    private long turnedMs = 0;
    private long orientationSinceMs = 0;

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override
        public void onDisplayAdded(int displayId) {
        }

        @Override
        public void onDisplayRemoved(int displayId) {
        }

        @Override
        public void onDisplayChanged(int displayId) {
            if (displayId != android.view.Display.DEFAULT_DISPLAY) return;
            updateScreenOrientation();
            // The display can still report the old rotation at this point. Normally
            // onConfigurationChanged() follows with the new one; this is the backup.
            mainHandler.removeCallbacks(orientationRecheck);
            mainHandler.postDelayed(orientationRecheck, 300);
        }
    };
    private final Runnable orientationRecheck = this::updateScreenOrientation;

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateScreenOrientation();
    }
    private String name;
    private int audioBitrate;
    private int audioSamplingRate;
    private static String filePath;
    private static String fileName;
    private int audioSourceAsInt;
    private int videoEncoderAsInt;
    private boolean isCustomSettingsEnabled;
    private int videoFrameRate;
    private int videoBitrate;
    private int outputFormatAsInt;
    private int orientationHint;

    public final static String BUNDLED_LISTENER = "listener";
    private Uri returnedUri = null;
    private Intent mIntent;

    // Internal (system) audio capture — Android 10+
    private boolean internalAudioMode = false;
    private boolean internalAudioWithMic = false;
    private InternalAudioCapture internalAudioCapture;
    private java.io.File internalTempVideo;
    private java.io.File internalTempAudio;

    private static final int NOTIFICATION_ID = 101;
    private static final String CHANNEL_ID = "recording_controls";
    /** Free space kept in hand so the file can still be finalized. */
    private static final long STORAGE_RESERVE_BYTES = 100L * 1024 * 1024;
    private static final long STORAGE_CHECK_MS = 3000;

    /** True while a finished system-audio recording is being written in the background. */
    private static volatile boolean saving = false;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean recordingStarted = false;
    private boolean recordingPaused = false;
    /** One failure can surface several times (video and audio encoder); report the first only. */
    private boolean errorReported = false;
    // Elapsed time shown in the notification, excluding pauses
    private long recordedMs = 0;
    private long runningSinceMs = 0;
    private Notification.Builder notificationBuilder;
    private String stopButtonText;

    private final MediaProjection.Callback projectionCallback = new MediaProjection.Callback() {
        @Override
        public void onStop() {
            // The system or the user ended the capture (status bar chip, Cast
            // tile, another capture app, screen lock on Android 15+). No more
            // frames or audio will come, so finish and save what we have.
            Log.i(TAG, "Projection ended by the system; saving the recording");
            stopSelf();
        }
    };

    private final Runnable storageCheck = new Runnable() {
        @Override
        public void run() {
            long needed = STORAGE_RESERVE_BYTES;
            if (internalAudioMode) {
                // The final file is written next to the temp files, so it needs the same again
                needed += internalTempVideo.length() + internalTempAudio.length();
            }
            if (getFilesDir().getUsableSpace() < needed) {
                Log.w(TAG, "Storage almost full; stopping while the recording can still be saved");
                sendWarning(WARNING_LOW_STORAGE);
                stopSelf();
                return;
            }
            mainHandler.postDelayed(this, STORAGE_CHECK_MS);
        }
    };

    public static boolean isSaving() {
        return saving;
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public int onStartCommand(final Intent intent, int flags, int startId) {
        boolean isAction = false;

        //Check if there was an action called
        if (intent != null) {

            if (intent.getAction() != null) {
                isAction = true;
            }

            //If there was an action, check what action it was
            //Called when recording should be paused or resumed
            if (isAction && !recordingStarted) {
                // Stale notification button: there is nothing to pause or resume
                stopSelf(startId);
                return Service.START_NOT_STICKY;
            }
            if (isAction) {
                //Pause Recording
                if (intent.getAction().equals("pause")) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        pauseRecording();
                    }
                }
                //Resume Recording
                else if (intent.getAction().equals("resume")) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        resumeRecording();
                    }
                }
            }
            //Start Recording
            else {
                //Get intent extras
                hasMaxFileBeenReached = false;
                mIntent = intent;
                maxFileSize = intent.getLongExtra(MAX_FILE_SIZE_KEY, NO_SPECIFIED_MAX_SIZE);
                byte[] notificationSmallIcon = intent.getByteArrayExtra("notificationSmallBitmap");
                int notificationSmallVector = intent.getIntExtra("notificationSmallVector", 0);
                String notificationTitle = intent.getStringExtra("notificationTitle");
                String notificationDescription = intent.getStringExtra("notificationDescription");
                stopButtonText = intent.getStringExtra("notificationButtonText");
                orientationHint = intent.getIntExtra("orientation", 400);
                mResultCode = intent.getIntExtra("code", -1);
                mResultData = intent.getParcelableExtra("data");
                mScreenWidth = intent.getIntExtra("width", 0);
                mScreenHeight = intent.getIntExtra("height", 0);

                if (intent.getStringExtra("mUri") != null) {
                    returnedUri = Uri.parse(intent.getStringExtra("mUri"));
                }

                if (mScreenHeight == 0 || mScreenWidth == 0) {
                    HBRecorderCodecInfo hbRecorderCodecInfo = new HBRecorderCodecInfo();
                    hbRecorderCodecInfo.setContext(this);
                    mScreenHeight = hbRecorderCodecInfo.getMaxSupportedHeight();
                    mScreenWidth = hbRecorderCodecInfo.getMaxSupportedWidth();
                }

                mScreenDensity = intent.getIntExtra("density", 1);
                isVideoHD = intent.getBooleanExtra("quality", true);
                boolean audioRequested = intent.getBooleanExtra("audio", true);
                // Without the permission Android 14+ throws when a service starts with
                // the microphone type, and older versions can't open the source at all.
                isAudioEnabled = audioRequested && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                        == android.content.pm.PackageManager.PERMISSION_GRANTED;
                path = intent.getStringExtra("path");
                name = intent.getStringExtra("fileName");
                String audioSource = intent.getStringExtra("audioSource");
                String videoEncoder = intent.getStringExtra("videoEncoder");
                videoFrameRate = intent.getIntExtra("videoFrameRate", 30);
                videoBitrate = intent.getIntExtra("videoBitrate", 40000000);

                internalAudioMode = false;
                internalAudioWithMic = false;
                if (audioSource != null && isAudioEnabled) {
                    boolean wantsSystemAudio = "SYSTEM".equals(audioSource) || "SYSTEM_AND_MIC".equals(audioSource);
                    if (wantsSystemAudio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        internalAudioMode = true;
                        internalAudioWithMic = "SYSTEM_AND_MIC".equals(audioSource);
                    } else if (wantsSystemAudio) {
                        // Playback capture needs Android 10; fall back to the microphone
                        setAudioSourceAsInt("MIC");
                    } else {
                        setAudioSourceAsInt(audioSource);
                    }
                }
                if (videoEncoder != null) {
                    setvideoEncoderAsInt(videoEncoder);
                }

                filePath = name;
                if (isAudioEnabled) {
                    audioBitrate = intent.getIntExtra("audioBitrate", 128000);
                    audioSamplingRate = intent.getIntExtra("audioSamplingRate", 44100);
                }
                outputFormat = intent.getStringExtra("outputFormat");
                if (outputFormat != null) {
                    setOutputFormatAsInt(outputFormat);
                }

                isCustomSettingsEnabled = intent.getBooleanExtra("enableCustomSettings", false);

                //Set notification bitrate if developer did not
                if (audioBitrate == 0) {
                    if (isAudioEnabled) {
                        audioBitrate = 128000;
                    }
                }
                //Set notification sampling rate if developer did not
                if (audioSamplingRate == 0) {
                    if (isAudioEnabled) {
                        audioSamplingRate = 44100;
                    }
                }
                //Set notification title if developer did not
                if (notificationTitle == null || notificationTitle.equals("")) {
                    notificationTitle = getString(R.string.stop_recording_notification_title);
                }
                //Set notification description if developer did not
                if (notificationDescription == null || notificationDescription.equals("")) {
                    notificationDescription = getString(R.string.stop_recording_notification_message);
                }

                buildNotification(notificationTitle, notificationDescription,
                        notificationSmallIcon, notificationSmallVector);
                try {
                    startFgs(NOTIFICATION_ID, notificationBuilder.build());
                } catch (SecurityException e) {
                    // The system refused the capture itself: report it instead of crashing
                    Log.e(TAG, "Foreground start refused: " + e.getMessage());
                    sendError(GENERAL_ERROR, Log.getStackTraceString(e));
                    stopSelf();
                    return Service.START_NOT_STICKY;
                }

                if (returnedUri == null) {
                    if (path == null) {
                        path = String.valueOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES));
                    }
                }

                //Init MediaRecorder
                try {
                    initRecorder();
                } catch (Exception e) {
                    ResultReceiver receiver = intent.getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
                    Bundle bundle = new Bundle();
                    bundle.putInt(ERROR_KEY, SETTINGS_ERROR);
                    bundle.putString(ERROR_REASON_KEY, Log.getStackTraceString(e));
                    if (receiver != null) {
                        receiver.send(Activity.RESULT_OK, bundle);
                    }
                    // Report one error and stop here: the later steps depend on
                    // this one and would each fail and report again.
                    return Service.START_NOT_STICKY;
                }

                //Init MediaProjection
                try {
                    initMediaProjection();
                } catch (Exception e) {
                    ResultReceiver receiver = intent.getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
                    Bundle bundle = new Bundle();
                    bundle.putString(ERROR_REASON_KEY, Log.getStackTraceString(e));
                    if (receiver != null) {
                        receiver.send(Activity.RESULT_OK, bundle);
                    }
                    // Report one error and stop here: the later steps depend on
                    // this one and would each fail and report again.
                    return Service.START_NOT_STICKY;
                }

                //Init VirtualDisplay
                try {
                    initVirtualDisplay();
                } catch (Exception e) {
                    ResultReceiver receiver = intent.getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
                    Bundle bundle = new Bundle();
                    bundle.putString(ERROR_REASON_KEY, Log.getStackTraceString(e));
                    if (receiver != null) {
                        receiver.send(Activity.RESULT_OK, bundle);
                    }
                    // Report one error and stop here: the later steps depend on
                    // this one and would each fail and report again.
                    return Service.START_NOT_STICKY;
                }

                mMediaRecorder.setOnErrorListener(new MediaRecorder.OnErrorListener() {
                    @Override
                    public void onError(MediaRecorder mediaRecorder, int what, int extra) {
                        if (what == 268435556 && hasMaxFileBeenReached) {
                            // Benign error b/c recording is too short and has no frames. See SO: https://stackoverflow.com/questions/40616466/mediarecorder-stop-failed-1007
                            return;
                        }
                        if (errorReported) return;
                        errorReported = true;
                        ResultReceiver receiver = intent.getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
                        Bundle bundle = new Bundle();
                        bundle.putInt(ERROR_KEY, SETTINGS_ERROR);
                        bundle.putString(ERROR_REASON_KEY, String.valueOf(what));
                        if (receiver != null) {
                            receiver.send(Activity.RESULT_OK, bundle);
                        }
                    }
                });

                mMediaRecorder.setOnInfoListener(new MediaRecorder.OnInfoListener() {
                    @Override
                    public void onInfo(MediaRecorder mr, int what, int extra) {
                        if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED) {
                            hasMaxFileBeenReached = true;
                            Log.i(TAG, String.format(Locale.US, "onInfoListen what : %d | extra %d", what, extra));
                            ResultReceiver receiver = intent.getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
                            Bundle bundle = new Bundle();
                            bundle.putInt(ERROR_KEY, MAX_FILE_SIZE_REACHED_ERROR);
                            bundle.putString(ERROR_REASON_KEY, getString(R.string.max_file_reached));
                            if (receiver != null) {
                                receiver.send(Activity.RESULT_OK, bundle);
                            }
                        }
                    }
                });

                //Start Recording
                try {
                    mMediaRecorder.start();

                    // Start system-audio capture alongside the video recording
                    if (internalAudioMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startInternalAudioCapture();
                    }
                    recordingStarted = true;
                    orientationSinceMs = android.os.SystemClock.elapsedRealtime();
                    runningSinceMs = android.os.SystemClock.elapsedRealtime();
                    updateNotification();
                    mainHandler.postDelayed(storageCheck, STORAGE_CHECK_MS);
                    boolean hasAudio = isAudioEnabled && (!internalAudioMode || internalAudioCapture != null);

                    ResultReceiver receiver = intent.getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
                    Bundle bundle = new Bundle();
                    bundle.putInt(ON_START_KEY, ON_START);
                    if (audioRequested && !hasAudio) {
                        bundle.putInt(WARNING_KEY, WARNING_NO_AUDIO);
                    }
                    if (receiver != null) {
                        receiver.send(Activity.RESULT_OK, bundle);
                    }
                } catch (Exception e) {
                    // From the tests I've done, this can happen if another application is using the mic or if an unsupported video encoder was selected
                    ResultReceiver receiver = intent.getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
                    Bundle bundle = new Bundle();
                    bundle.putInt(ERROR_KEY, SETTINGS_ERROR);
                    bundle.putString(ERROR_REASON_KEY, Log.getStackTraceString(e));
                    if (receiver != null) {
                        receiver.send(Activity.RESULT_OK, bundle);
                    }
                }
            }
        } else {
            stopSelf(startId);
        }

        // Never restart after process death: the projection consent is gone
        return Service.START_NOT_STICKY;
    }

    //Pause Recording
    @RequiresApi(api = Build.VERSION_CODES.N)
    private void pauseRecording(){
        if (recordingPaused) return;
        mMediaRecorder.pause();
        countOrientationTime();
        recordingPaused = true;
        recordedMs += android.os.SystemClock.elapsedRealtime() - runningSinceMs;
        updateNotification();
        if (internalAudioCapture != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            internalAudioCapture.pause();
        }
        ResultReceiver receiver = mIntent.getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
        Bundle bundle = new Bundle();
        bundle.putString(ON_PAUSE_KEY, ON_PAUSE);
        if (receiver != null) {
            receiver.send(Activity.RESULT_OK, bundle);
        }
    }

    //Resume Recording
    @RequiresApi(api = Build.VERSION_CODES.N)
    private void resumeRecording(){
        if (!recordingPaused) return;
        mMediaRecorder.resume();
        countOrientationTime();
        recordingPaused = false;
        runningSinceMs = android.os.SystemClock.elapsedRealtime();
        updateNotification();
        if (internalAudioCapture != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            internalAudioCapture.resume();
        }
        ResultReceiver receiver = mIntent.getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
        Bundle bundle = new Bundle();
        bundle.putString(ON_RESUME_KEY, ON_RESUME);
        if (receiver != null) {
            receiver.send(Activity.RESULT_OK, bundle);
        }
    }

    //Set output format as int based on what developer has provided
    //It is important to provide one of the following and nothing else.
    private void setOutputFormatAsInt(String outputFormat) {
        switch (outputFormat) {
            case "DEFAULT":
                outputFormatAsInt = 0;
                break;
            case "THREE_GPP":
                outputFormatAsInt = 1;
                break;
            case "AMR_NB":
                outputFormatAsInt = 3;
                break;
            case "AMR_WB":
                outputFormatAsInt = 4;
                break;
            case "AAC_ADTS":
                outputFormatAsInt = 6;
                break;
            case "MPEG_2_TS":
                outputFormatAsInt = 8;
                break;
            case "WEBM":
                outputFormatAsInt = 9;
                break;
            case "OGG":
                outputFormatAsInt = 11;
                break;
            case "MPEG_4":
            default:
                outputFormatAsInt = 2;
        }
    }

    private String getExtension(String outputFormat) {
        switch (outputFormat) {
            case "THREE_GPP":
                return ".3gp";
            case "AMR_NB":
                return ".amr";
            case "AMR_WB":
                return ".amr";
            case "AAC_ADTS":
                return ".aac";
            case "MPEG_2_TS":
                return ".ts";
            case "WEBM":
                return ".webm";
            case "OGG":
                return ".ogg";
            default:
                return ".mp4"; // Default to .mp4 for unknown formats
        }
    }

    //Set video encoder as int based on what developer has provided
    //It is important to provide one of the following and nothing else.
    private void setvideoEncoderAsInt(String encoder) {
        switch (encoder) {
            case "DEFAULT":
                videoEncoderAsInt = 0;
                break;
            case "H263":
                videoEncoderAsInt = 1;
                break;
            case "H264":
                videoEncoderAsInt = 2;
                break;
            case "MPEG_4_SP":
                videoEncoderAsInt = 3;
                break;
            case "VP8":
                videoEncoderAsInt = 4;
                break;
            case "HEVC":
                videoEncoderAsInt = 5;
                break;
        }
    }

    //Set audio source as int based on what developer has provided
    //It is important to provide one of the following and nothing else.
    private void setAudioSourceAsInt(String audioSource) {
        switch (audioSource) {
            case "DEFAULT":
                audioSourceAsInt = 0;
                break;
            case "MIC":
                audioSourceAsInt = 1;
                break;
            case "VOICE_UPLINK":
                audioSourceAsInt = 2;
                break;
            case "VOICE_DOWNLINK":
                audioSourceAsInt = 3;
                break;
            case "VOICE_CALL":
                audioSourceAsInt = 4;
                break;
            case "CAMCODER":
                audioSourceAsInt = 5;
                break;
            case "VOICE_RECOGNITION":
                audioSourceAsInt = 6;
                break;
            case "VOICE_COMMUNICATION":
                audioSourceAsInt = 7;
                break;
            case "REMOTE_SUBMIX":
                audioSourceAsInt = 8;
                break;
            case "UNPROCESSED":
                audioSourceAsInt = 9;
                break;
            case "VOICE_PERFORMANCE":
                audioSourceAsInt = 10;
                break;
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void initMediaProjection() {
        mMediaProjection = ((MediaProjectionManager) Objects.requireNonNull(getSystemService(Context.MEDIA_PROJECTION_SERVICE))).getMediaProjection(mResultCode, mResultData);
        mMediaProjection.registerCallback(projectionCallback, mainHandler);
    }

    //Return the output file path as string
    public static String getFilePath() {
        return filePath;
    }

    //Return the name of the output file
    public static String getFileName() {
        return fileName;
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void initRecorder() throws Exception {
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.getDefault());
        Date curDate = new Date(System.currentTimeMillis());
        String curTime = formatter.format(curDate).replace(" ", "");
        String videoQuality = "HD";
        if (!isVideoHD) {
            videoQuality = "SD";
        }
        if (name == null) {
            name = videoQuality + curTime;
        }

        filePath = path + "/" + name + ".mp4";

        fileName = name + ".mp4";

        mMediaRecorder = new MediaRecorder();

        // In internal-audio mode the MediaRecorder handles video only; audio is
        // captured separately via AudioPlaybackCapture and muxed in afterwards.
        if (isAudioEnabled && !internalAudioMode) {
            mMediaRecorder.setAudioSource(audioSourceAsInt);
        }
        mMediaRecorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
        mMediaRecorder.setOutputFormat(outputFormatAsInt);

        if (orientationHint != 400){
            mMediaRecorder.setOrientationHint(orientationHint);
        }

        if (isAudioEnabled && !internalAudioMode) {
            mMediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mMediaRecorder.setAudioEncodingBitRate(audioBitrate);
            mMediaRecorder.setAudioSamplingRate(audioSamplingRate);
        }

        mMediaRecorder.setVideoEncoder(videoEncoderAsInt);

        if (internalAudioMode) {
            // Video goes to a temp file; the final destination is written during muxing.
            if (outputFormat != null && returnedUri == null) {
                filePath = path + "/" + name + getExtension(outputFormat);
                fileName = name + getExtension(outputFormat);
            }
            // Unique per recording: a new recording can start while the previous
            // one is still being muxed in the background.
            long stamp = System.currentTimeMillis();
            internalTempVideo = UnsavedRecordings.videoFile(this, stamp);
            internalTempAudio = UnsavedRecordings.audioFile(this, stamp);
            //noinspection ResultOfMethodCallIgnored
            internalTempVideo.delete();
            //noinspection ResultOfMethodCallIgnored
            internalTempAudio.delete();
            mMediaRecorder.setOutputFile(internalTempVideo.getAbsolutePath());
        } else if (returnedUri != null) {
            try {
                ContentResolver contentResolver = getContentResolver();
                FileDescriptor inputPFD = Objects.requireNonNull(contentResolver.openFileDescriptor(returnedUri, "rw")).getFileDescriptor();
                mMediaRecorder.setOutputFile(inputPFD);
            } catch (Exception e) {
                ResultReceiver receiver = mIntent.getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
                Bundle bundle = new Bundle();
                bundle.putString(ERROR_REASON_KEY, Log.getStackTraceString(e));
                if (receiver != null) {
                    receiver.send(Activity.RESULT_OK, bundle);
                }
            }
        }else{
            if (outputFormat!=null){
                filePath = path + "/" + name + getExtension(outputFormat);
                fileName = name + getExtension(outputFormat);
            }else {
                filePath = path + "/" + name + ".mp4";
                fileName = name + ".mp4";
            }
            mMediaRecorder.setOutputFile(filePath);
        }
        mMediaRecorder.setVideoSize(mScreenWidth, mScreenHeight);

        if (!isCustomSettingsEnabled) {
            if (!isVideoHD) {
                mMediaRecorder.setVideoEncodingBitRate(12000000);
                mMediaRecorder.setVideoFrameRate(30);
            } else {
                mMediaRecorder.setVideoEncodingBitRate(5 * mScreenWidth * mScreenHeight);
                mMediaRecorder.setVideoFrameRate(60); //after setVideoSource(), setOutFormat()
            }
        } else {
            mMediaRecorder.setVideoEncodingBitRate(videoBitrate);
            mMediaRecorder.setVideoFrameRate(videoFrameRate);
        }

        // Catch approaching file limit
        if ( maxFileSize > NO_SPECIFIED_MAX_SIZE) {
            mMediaRecorder.setMaxFileSize(maxFileSize); // in bytes
        }

        mMediaRecorder.prepare();

    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void initVirtualDisplay() {
        if (mMediaProjection == null) {
            Log.d(TAG, "initVirtualDisplay: " + " Media projection is not initialized properly.");
            return;
        }
        android.view.Surface target;
        int fps = isCustomSettingsEnabled ? videoFrameRate : isVideoHD ? 60 : 30;
        FrameRelay relay = new FrameRelay(mMediaRecorder.getSurface(), mScreenWidth, mScreenHeight, fps);
        try {
            target = relay.start();
            frameRelay = relay;
        } catch (Exception e) {
            // Still record: just without the frame rate limit and with black bars on rotation
            Log.e(TAG, "Frame relay unavailable, recording directly: " + e.getMessage());
            relay.release();
            target = mMediaRecorder.getSurface();
        }
        mVirtualDisplay = mMediaProjection.createVirtualDisplay(TAG, mScreenWidth, mScreenHeight, mScreenDensity, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, target, null, null);
        if (frameRelay != null) {
            ((DisplayManager) getSystemService(Context.DISPLAY_SERVICE)).registerDisplayListener(displayListener, mainHandler);
            updateScreenOrientation();
        }
    }

    private void updateScreenOrientation() {
        if (frameRelay == null || mVirtualDisplay == null) return;
        android.view.Display display = ((DisplayManager) getSystemService(Context.DISPLAY_SERVICE))
                .getDisplay(android.view.Display.DEFAULT_DISPLAY);
        android.view.Display.Mode mode = display.getMode(); // size in the natural orientation
        int rotation = display.getRotation();
        boolean sideways = rotation == android.view.Surface.ROTATION_90 || rotation == android.view.Surface.ROTATION_270;
        boolean landscape = (mode.getPhysicalWidth() > mode.getPhysicalHeight()) != sideways;
        boolean turned = landscape != (mScreenWidth > mScreenHeight);
        if (turned == screenTurned) return;
        countOrientationTime();
        screenTurned = turned;
        // Detached while the sizes change: otherwise a frame can mix the old and new
        // size (cropped picture), and it stays until something on the screen moves.
        mVirtualDisplay.setSurface(null);
        frameRelay.setTurned(turned);
        mVirtualDisplay.resize(turned ? mScreenHeight : mScreenWidth, turned ? mScreenWidth : mScreenHeight, mScreenDensity);
        mVirtualDisplay.setSurface(frameRelay.getInput());
    }

    /** Adds the time since the last call to the current orientation. Pauses don't count. */
    private void countOrientationTime() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (recordingStarted && !recordingPaused) {
            if (screenTurned) turnedMs += now - orientationSinceMs;
            else uprightMs += now - orientationSinceMs;
        }
        orientationSinceMs = now;
    }

    /**
     * If most of the recording was made in the other orientation (e.g. started
     * from a portrait screen, then a landscape game), make that part play upright.
     */
    private void applyBestRotation() {
        if (turnedMs <= uprightMs) return;
        int degrees = mScreenHeight >= mScreenWidth ? 270 : 90; // undoes FrameRelay's turn
        try {
            boolean done;
            if (!internalAudioMode && returnedUri != null) {
                try (android.os.ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(returnedUri, "rw");
                     java.io.FileInputStream in = new java.io.FileInputStream(pfd.getFileDescriptor());
                     java.io.FileOutputStream out = new java.io.FileOutputStream(pfd.getFileDescriptor())) {
                    done = Mp4Rotation.set(in.getChannel(), out.getChannel(), degrees);
                }
            } else {
                // With system audio the temp video is turned; muxing keeps its rotation
                String file = internalAudioMode ? internalTempVideo.getAbsolutePath() : filePath;
                try (java.io.RandomAccessFile f = new java.io.RandomAccessFile(file, "rw")) {
                    done = Mp4Rotation.set(f.getChannel(), f.getChannel(), degrees);
                }
            }
            if (!done) Log.w(TAG, "No video track header to rotate");
        } catch (Exception e) {
            Log.e(TAG, "Could not set the rotation: " + e.getMessage());
        }
    }

    private void buildNotification(String title, String text, byte[] iconPng, int iconRes) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            // Default importance keeps it out of the collapsed "Silent" section, so
            // Stop is one swipe away; no sound, so nothing leaks into the recording.
            // The old channel can't be raised in code, hence a new id.
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    getString(R.string.recording_channel_name), NotificationManager.IMPORTANCE_DEFAULT);
            channel.setSound(null, null);
            channel.enableVibration(false);
            channel.enableLights(false);
            channel.setShowBadge(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            manager.createNotificationChannel(channel);
            manager.deleteNotificationChannel("001");
            notificationBuilder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            notificationBuilder = new Notification.Builder(this);
        }
        if (iconPng != null) {
            Bitmap bmp = BitmapFactory.decodeByteArray(iconPng, 0, iconPng.length);
            notificationBuilder.setSmallIcon(Icon.createWithBitmap(bmp));
        } else {
            notificationBuilder.setSmallIcon(iconRes != 0 ? iconRes : R.drawable.icon);
        }
        notificationBuilder.setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentTitle(title)
                .setContentText(text)
                .setCategory(Notification.CATEGORY_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            notificationBuilder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (launch != null) {
            notificationBuilder.setContentIntent(PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE));
        }
        setNotificationActions();
    }

    /** Pause/Resume and Stop. MediaStyle keeps both visible when collapsed. */
    private void setNotificationActions() {
        PendingIntent stop = PendingIntent.getBroadcast(this, 0,
                new Intent(this, NotificationReceiver.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent pauseResume = PendingIntent.getService(this, 0,
                new Intent(this, ScreenRecordService.class).setAction(recordingPaused ? "resume" : "pause"),
                PendingIntent.FLAG_IMMUTABLE);
        Notification.Action pauseAction = new Notification.Action.Builder(
                Icon.createWithResource(this, recordingPaused ? R.drawable.hb_ic_resume : R.drawable.hb_ic_pause),
                getString(recordingPaused ? R.string.recording_resume : R.string.recording_pause),
                pauseResume).build();
        Notification.Action stopAction = new Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.hb_ic_stop),
                stopButtonText != null ? stopButtonText : getString(R.string.recording_stop), stop).build();
        notificationBuilder.setActions(pauseAction, stopAction)
                .setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0, 1));
    }

    private void updateNotification() {
        if (notificationBuilder == null) return;
        setNotificationActions();
        notificationBuilder.setShowWhen(!recordingPaused)
                .setUsesChronometer(!recordingPaused)
                .setWhen(System.currentTimeMillis() - recordedMs);
        if (recordingPaused) {
            notificationBuilder.setSubText(getString(R.string.recording_paused));
        } else {
            notificationBuilder.setSubText(null);
        }
        ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE))
                .notify(NOTIFICATION_ID, notificationBuilder.build());
    }

    private void startFgs(int notificationId, Notification notificaton) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE){
            if (isAudioEnabled) {
                try {
                    startForeground(notificationId, notificaton, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION | ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
                    return;
                } catch (SecurityException e) {
                    // The microphone can be blocked even with the permission granted
                    // (app op, app not in front): record without sound instead.
                    Log.w(TAG, "Microphone refused, recording without sound: " + e.getMessage());
                    isAudioEnabled = false;
                    internalAudioMode = false;
                    internalAudioWithMic = false;
                }
            }
            startForeground(notificationId, notificaton, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(notificationId, notificaton, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(notificationId, notificaton);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void onDestroy() {
        super.onDestroy();
        mainHandler.removeCallbacks(storageCheck);

        // Stop audio capture before the projection is torn down
        final InternalAudioCapture capture = internalAudioCapture;
        internalAudioCapture = null;
        if (capture != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            capture.requestStop();
        }

        countOrientationTime();
        resetAll();
        if (recordingStarted) applyBestRotation();

        if (internalAudioMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Finishing the audio and muxing take seconds for long recordings;
            // doing it here on the main thread froze the app (ANR risk).
            saving = true;
            new Thread(() -> {
                try {
                    if (capture != null) {
                        capture.stop();
                    }
                    muxInternalAudio(capture);
                } finally {
                    saving = false;
                    callOnComplete();
                }
            }, "HBRecorderMux").start();
        } else {
            callOnComplete();
        }
    }

    /**
     * Starts AudioPlaybackCapture. The RECORD_AUDIO permission is verified at
     * runtime below; the lint suppression only quiets its static flow analysis.
     */
    @android.annotation.SuppressLint("MissingPermission")
    @RequiresApi(api = Build.VERSION_CODES.Q)
    private void startInternalAudioCapture() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "RECORD_AUDIO permission not granted; recording video only");
            return;
        }
        try {
            internalAudioCapture = new InternalAudioCapture(mMediaProjection,
                    internalAudioWithMic, audioSamplingRate, audioBitrate, internalTempAudio);
            internalAudioCapture.start();
        } catch (Exception audioError) {
            Log.e(TAG, "System audio capture failed to start, continuing without audio: " + audioError.getMessage());
            internalAudioCapture = null;
        }
    }

    /**
     * Combines the video-only temp recording with the captured system audio
     * into the final destination (content Uri or file path).
     */
    @RequiresApi(api = Build.VERSION_CODES.Q)
    private void muxInternalAudio(InternalAudioCapture capture) {
        String audioPath = null;
        if (capture != null && capture.hasAudio()) {
            audioPath = internalTempAudio.getAbsolutePath();
        }

        if (internalTempVideo == null || !internalTempVideo.exists() || internalTempVideo.length() == 0) {
            Log.e(TAG, "muxInternalAudio: temp video missing, nothing to write");
            deleteTempFiles();
            if (recordingStarted && !errorReported) sendError(GENERAL_ERROR, "Nothing was recorded");
            return;
        }
        if (!AvMuxer.isReadable(internalTempVideo.getAbsolutePath())) {
            // Stopped before the first frame was written: there is no video
            deleteTempFiles();
            if (recordingStarted && !errorReported) sendError(GENERAL_ERROR, "Nothing was recorded");
            return;
        }

        boolean saved;
        try {
            if (returnedUri != null) {
                android.os.ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(returnedUri, "rw");
                if (pfd == null) throw new java.io.IOException("Cannot open output Uri");
                try {
                    AvMuxer.mux(internalTempVideo.getAbsolutePath(), audioPath, pfd.getFileDescriptor());
                } finally {
                    pfd.close();
                }
            } else {
                AvMuxer.mux(internalTempVideo.getAbsolutePath(), audioPath, filePath);
            }
            saved = true;
            Log.d(TAG, "muxInternalAudio: final file written (audio track: " + (audioPath != null) + ")");
        } catch (Exception e) {
            Log.e(TAG, "muxInternalAudio failed, falling back to video-only copy: " + e.getMessage());
            saved = copyVideoOnlyFallback();
            if (saved && audioPath != null) sendWarning(WARNING_NO_AUDIO);
        }

        if (saved) {
            deleteTempFiles();
        } else {
            // Never throw the only copy away: UnsavedRecordings can finish it later
            emptyOutput();
            sendError(SAVE_FAILED_ERROR, "The recording could not be written");
        }
    }

    private void deleteTempFiles() {
        //noinspection ResultOfMethodCallIgnored
        if (internalTempVideo != null) internalTempVideo.delete();
        //noinspection ResultOfMethodCallIgnored
        if (internalTempAudio != null) internalTempAudio.delete();
    }

    /** Drops a partly written output so it isn't mistaken for a finished video. */
    private void emptyOutput() {
        if (returnedUri == null) return;
        try {
            java.io.OutputStream out = getContentResolver().openOutputStream(returnedUri, "rwt");
            if (out != null) out.close();
        } catch (Exception e) {
            Log.e(TAG, "Could not clear the partial output: " + e.getMessage());
        }
    }

    private void sendError(int code, String reason) {
        Bundle bundle = new Bundle();
        bundle.putInt(ERROR_KEY, code);
        bundle.putString(ERROR_REASON_KEY, reason);
        send(bundle);
    }

    private void sendWarning(int code) {
        Bundle bundle = new Bundle();
        bundle.putInt(WARNING_KEY, code);
        send(bundle);
    }

    private void send(Bundle bundle) {
        ResultReceiver receiver = mIntent == null ? null
                : mIntent.<ResultReceiver>getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
        if (receiver != null) receiver.send(Activity.RESULT_OK, bundle);
    }

    private boolean copyVideoOnlyFallback() {
        try {
            java.io.InputStream in = new java.io.FileInputStream(internalTempVideo);
            java.io.OutputStream out;
            if (returnedUri != null) {
                out = getContentResolver().openOutputStream(returnedUri, "rwt");
            } else {
                out = new java.io.FileOutputStream(filePath);
            }
            if (out == null) throw new java.io.IOException("Cannot open output");
            try {
                byte[] buffer = new byte[64 * 1024];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
                out.flush();
            } finally {
                in.close();
                out.close();
            }
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Video-only fallback copy failed: " + e.getMessage());
            return false;
        }
    }

    private void callOnComplete() {
        if ( mIntent != null ) {
            ResultReceiver receiver = mIntent.getParcelableExtra(ScreenRecordService.BUNDLED_LISTENER);
            Bundle bundle = new Bundle();
            bundle.putString(ON_COMPLETE_KEY, ON_COMPLETE);
            if (receiver != null) {
                receiver.send(Activity.RESULT_OK, bundle);
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void resetAll() {
        stopForeground(true);
        if (mVirtualDisplay != null) {
            mVirtualDisplay.release();
            mVirtualDisplay = null;
        }
        if (frameRelay != null) {
            ((DisplayManager) getSystemService(Context.DISPLAY_SERVICE)).unregisterDisplayListener(displayListener);
            mainHandler.removeCallbacks(orientationRecheck);
            frameRelay.release();
            frameRelay = null;
        }
        if (mMediaRecorder != null) {
            mMediaRecorder.setOnErrorListener(null);
            mMediaRecorder.reset();
        }
        if (mMediaProjection != null) {
            // Our own stop, not the system's
            mMediaProjection.unregisterCallback(projectionCallback);
            mMediaProjection.stop();
            mMediaProjection = null;
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
