package com.ss.Misty_Screen_Recoder_lite;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Build;
import android.provider.MediaStore;

import androidx.annotation.WorkerThread;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

/** Finds this app's recordings in the gallery, newest first. */
final class RecordingsLoader {

    private RecordingsLoader() {}

    static String permission() {
        return Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    /**
     * Nothing to ask for on Android 13+: Google Play allows READ_MEDIA_VIDEO only for
     * gallery-like apps, so recordings from a previous install aren't listed there.
     */
    static boolean hasPermission(Context context) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(context, permission()) == PackageManager.PERMISSION_GRANTED;
    }

    /** Android 10+ lets an app see the videos it created without permission. */
    static boolean canList(Context context) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || hasPermission(context);
    }

    @WorkerThread
    static List<RecordingItem> load(Context context, int limit) {
        List<RecordingItem> items = new ArrayList<>();
        if (!canList(context)) return items;
        String[] projection = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_ADDED
        };

        String selection;
        String[] selectionArgs;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = MediaStore.Video.Media.RELATIVE_PATH + " LIKE ?";
            selectionArgs = new String[]{"%HBRecorder%"};
        } else {
            selection = MediaStore.Video.Media.DATA + " LIKE ?";
            selectionArgs = new String[]{"%/HBRecorder/%"};
        }

        try (Cursor cursor = context.getContentResolver().query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection, selection, selectionArgs,
                MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                int durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION);
                int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE);
                int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED);
                while (items.size() < limit && cursor.moveToNext()) {
                    RecordingItem item = new RecordingItem();
                    item.uri = ContentUris.withAppendedId(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cursor.getLong(idCol));
                    item.displayName = cursor.getString(nameCol);
                    item.durationMs = cursor.getLong(durCol);
                    item.sizeBytes = cursor.getLong(sizeCol);
                    item.dateAddedMs = cursor.getLong(dateCol) * 1000L;
                    items.add(item);
                }
            }
        } catch (Exception e) {
            LogUtils.e("RecordingsLoader", "Failed to load recordings: " + e.getMessage());
        }
        return items;
    }
}
