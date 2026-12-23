package com.hbisoft.hbrecorder;

public class Constants {
    public final static String MAX_FILE_SIZE_KEY = "maxFileSize";
    public final static String ERROR_REASON_KEY = "errorReason";
    public final static String ERROR_KEY = "error";
    public final static String ON_COMPLETE_KEY = "onComplete";
    public final static String ON_START_KEY = "onStart";
    public final static String ON_COMPLETE = "Uri was passed";
    public final static String ON_PAUSE_KEY = "onPause";
    public final static String ON_RESUME_KEY = "onResume";
    public final static String ON_PAUSE = "Paused";
    public final static String ON_RESUME = "Resumed";
    public final static int SETTINGS_ERROR = 38;
    public final static int MAX_FILE_SIZE_REACHED_ERROR = 48;
    /** The recording was captured but couldn't be written to its destination; it is kept for a retry. */
    public final static int SAVE_FAILED_ERROR = 58;
    public final static int GENERAL_ERROR = 100;
    public final static String WARNING_KEY = "warning";
    /** Audio was requested but this recording has none (permission denied or capture failed to start). */
    public final static int WARNING_NO_AUDIO = 1;
    /** The recording was stopped early while there was still room to save it. */
    public final static int WARNING_LOW_STORAGE = 2;
    public final static int ON_START = 111;
    public final static int NO_SPECIFIED_MAX_SIZE = 0;
}
