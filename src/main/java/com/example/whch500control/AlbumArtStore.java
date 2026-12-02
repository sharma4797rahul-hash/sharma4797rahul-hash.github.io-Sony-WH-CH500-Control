package com.example.whch500control;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Stores the current track artwork for the home-screen widget.
 * The widget reads a small, blurred copy so the image stays lightweight.
 */
public final class AlbumArtStore {
    private static final String FILE_NAME = "current_album_art.jpg";

    private AlbumArtStore() { }

    public static synchronized void save(Context context, Bitmap source) {
        if (source == null) {
            clear(context);
            return;
        }

        File target = new File(context.getFilesDir(), FILE_NAME);
        try (FileOutputStream output = new FileOutputStream(target)) {
            Bitmap scaled = Bitmap.createScaledBitmap(source, 420, 420, true);
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, output);
            output.flush();
            if (scaled != source && !scaled.isRecycled()) scaled.recycle();
        } catch (Exception ignored) {
            // The app and widget continue using the Arctic Cyber fallback.
        }
    }

    public static synchronized Bitmap loadForWidget(Context context) {
        File source = new File(context.getFilesDir(), FILE_NAME);
        if (!source.exists()) return null;

        Bitmap original = BitmapFactory.decodeFile(source.getAbsolutePath());
        if (original == null) return null;

        // Downsample then enlarge to create a soft background without a
        // costly real-time blur operation.
        Bitmap small = Bitmap.createScaledBitmap(original, 32, 32, true);
        Bitmap blurred = Bitmap.createScaledBitmap(small, 480, 270, true);

        if (small != original && !small.isRecycled()) small.recycle();
        if (original != blurred && !original.isRecycled()) original.recycle();
        return blurred;
    }

    public static synchronized void clear(Context context) {
        try {
            new File(context.getFilesDir(), FILE_NAME).delete();
        } catch (Exception ignored) {
        }
    }
}
