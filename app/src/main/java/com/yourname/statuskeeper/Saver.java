package com.yourname.statuskeeper;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Copies a status into Pictures/StatusKeeper or Movies/StatusKeeper. */
final class Saver {
    private static final String FOLDER = "StatusKeeper";

    /** Returns false if this file was already saved. */
    static boolean save(Context context, Status status) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        Uri collection = status.isVideo()
                ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String root = status.isVideo() ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES;

        try (Cursor c = resolver.query(collection, new String[]{MediaStore.MediaColumns._ID},
                MediaStore.MediaColumns.DISPLAY_NAME + "=?", new String[]{status.name}, null)) {
            if (c != null && c.moveToFirst()) return false;
        } catch (SecurityException ignored) {
            // Android 9 and older without read access: skip the duplicate check.
        }

        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, status.name);
        values.put(MediaStore.MediaColumns.MIME_TYPE, status.mime);

        File legacyFile = null;
        if (Build.VERSION.SDK_INT >= 29) {
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, root + "/" + FOLDER);
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(root), FOLDER);
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("Cannot create folder");
            legacyFile = new File(dir, status.name);
            if (legacyFile.exists()) return false;
            values.put(MediaStore.MediaColumns.DATA, legacyFile.getAbsolutePath());
        }

        Uri target = null;
        if (legacyFile == null) {
            target = resolver.insert(collection, values);
            if (target == null) throw new IOException("Cannot create file");
        }

        try (InputStream in = resolver.openInputStream(status.uri);
             OutputStream out = legacyFile != null
                     ? new FileOutputStream(legacyFile) : resolver.openOutputStream(target)) {
            if (in == null || out == null) throw new IOException("Cannot open file");
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
        } catch (IOException | RuntimeException e) {
            if (target != null) resolver.delete(target, null, null);
            if (legacyFile != null) legacyFile.delete();
            throw e;
        }

        if (legacyFile != null) {
            resolver.insert(collection, values);
        } else {
            ContentValues done = new ContentValues();
            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
            resolver.update(target, done, null, null);
        }
        return true;
    }
}
