package com.mydrone.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;

import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Guarda una captura del video en la galería del teléfono (Pictures/MyDrone). */
final class PhotoSaver {
    private static final String TAG = "PhotoSaver";

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    void save(Context context, Bitmap bitmap, Consumer<Boolean> done) {
        ContentResolver resolver = context.getApplicationContext().getContentResolver();
        worker.execute(() -> {
            boolean saved = write(resolver, bitmap);
            bitmap.recycle();
            main.post(() -> done.accept(saved));
        });
    }

    private boolean write(ContentResolver resolver, Bitmap bitmap) {
        String name = "drone_" + new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date()) + ".jpg";
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MyDrone");
        values.put(MediaStore.Images.Media.IS_PENDING, 1);
        Uri uri = null;
        try {
            uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                return false;
            }
            try (OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null || !bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) {
                    throw new IOException("No se pudo escribir la imagen");
                }
            }
            values.clear();
            values.put(MediaStore.Images.Media.IS_PENDING, 0);
            resolver.update(uri, values, null, null);
            return true;
        } catch (IOException | RuntimeException e) {
            Log.e(TAG, "Error al guardar la foto", e);
            if (uri != null) {
                resolver.delete(uri, null, null);
            }
            return false;
        }
    }
}
