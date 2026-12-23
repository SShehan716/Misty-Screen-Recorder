package com.hbisoft.hbrecorder;

import android.content.Context;
import android.os.Build;

import androidx.annotation.RequiresApi;

import java.io.File;
import java.io.FileDescriptor;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Temp video/audio pairs of system-audio recordings. Normally deleted once the
 * final file is written; a pair that is still here afterwards belongs to a
 * recording that couldn't be saved (storage full, or the process was killed
 * while saving) and can be finished later with {@link #save}.
 *
 * Kept in the files dir, not the cache: the system empties the cache exactly
 * when storage runs low.
 */
public final class UnsavedRecordings {
    private static final String VIDEO_PREFIX = "video_";

    private UnsavedRecordings() {
    }

    private static File dir(Context context) {
        File dir = new File(context.getFilesDir(), "unsaved_recordings");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return dir;
    }

    static File videoFile(Context context, long stamp) {
        return new File(dir(context), VIDEO_PREFIX + stamp + ".mp4");
    }

    static File audioFile(Context context, long stamp) {
        return new File(dir(context), "audio_" + stamp + ".m4a");
    }

    private static File audioFor(File video) {
        String stamp = video.getName().replace(VIDEO_PREFIX, "").replace(".mp4", "");
        return new File(video.getParentFile(), "audio_" + stamp + ".m4a");
    }

    /**
     * Recoverable videos. Files that were never finalized can't be played by
     * anything and are deleted. Don't call while recording or saving.
     */
    public static List<File> list(Context context) {
        List<File> result = new ArrayList<>();
        File[] files = dir(context).listFiles();
        if (files == null) return result;
        for (File f : files) {
            if (!f.getName().startsWith(VIDEO_PREFIX)) {
                // Audio whose video is gone
                String video = f.getName().replace("audio_", VIDEO_PREFIX).replace(".m4a", ".mp4");
                //noinspection ResultOfMethodCallIgnored
                if (!new File(f.getParentFile(), video).exists()) f.delete();
            } else if (AvMuxer.isReadable(f.getAbsolutePath())) {
                result.add(f);
            } else {
                delete(f);
            }
        }
        return result;
    }

    /** Bytes the finished file will need. */
    public static long sizeOf(File video) {
        return video.length() + audioFor(video).length();
    }

    /** Writes the finished recording. The temp files are kept; see {@link #delete}. */
    @RequiresApi(api = Build.VERSION_CODES.O)
    public static void save(File video, FileDescriptor out) throws IOException {
        File audio = audioFor(video);
        boolean hasAudio = audio.exists() && AvMuxer.isReadable(audio.getAbsolutePath());
        AvMuxer.mux(video.getAbsolutePath(), hasAudio ? audio.getAbsolutePath() : null, out);
    }

    public static void delete(File video) {
        //noinspection ResultOfMethodCallIgnored
        video.delete();
        //noinspection ResultOfMethodCallIgnored
        audioFor(video).delete();
    }
}
