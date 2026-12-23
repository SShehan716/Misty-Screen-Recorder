package com.hbisoft.hbrecorder;

import android.os.Build;

import androidx.annotation.RequiresApi;

public interface HBRecorderListener {
    void HBRecorderOnStart();
    void HBRecorderOnComplete();
    void HBRecorderOnError(int errorCode, String reason);
    @RequiresApi(api = Build.VERSION_CODES.N)
    void HBRecorderOnPause();
    @RequiresApi(api = Build.VERSION_CODES.N)
    void HBRecorderOnResume();
    /** Something the user should know, but the recording is fine. See Constants.WARNING_*. */
    default void HBRecorderOnWarning(int warningCode) {}
}
