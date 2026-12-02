package com.example.whch500control;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

import java.io.File;
import java.io.FileOutputStream;

public final class AlbumArtStore {

    private static final String FILE_NAME = "current_album_art.jpg";
    private static final int MAX_EDGE = 900;

    private AlbumArtStore() {}

    public static synchronized void save(Context context, Bitmap source) {
        if (source == null) {
            clear(context);
            return;
        }

        Bitmap scaled = null;

        try {
            int width = source.getWidth();
            int height = source.getHeight();

            float scale = Math.min(
                    1f,
                    (float) MAX_EDGE / Math.max(width, height)
            );

            if (scale < 1f) {
                scaled = Bitmap.createScaledBitmap(
                        source,
                        Math.max(1, Math.round(width * scale)),
                        Math.max(1, Math.round(height * scale)),
                        true
                );
            }

            Bitmap toSave = scaled != null ? scaled : source;

            File target = new File(
                    context.getFilesDir(),
                    FILE_NAME
            );

            try (FileOutputStream output =
                         new FileOutputStream(target)) {

                toSave.compress(
                        Bitmap.CompressFormat.JPEG,
                        95,
                        output
                );

                output.flush();
            }

        } catch (Exception ignored) {
        } finally {
            if (scaled != null
                    && scaled != source
                    && !scaled.isRecycled()) {
                scaled.recycle();
            }
        }
    }

    public static synchronized Bitmap loadForWidget(Context context) {

        File file = new File(
                context.getFilesDir(),
                FILE_NAME
        );

        if (!file.exists()) return null;

        Bitmap original = BitmapFactory.decodeFile(
                file.getAbsolutePath()
        );

        if (original == null) return null;

        Bitmap rounded = Bitmap.createBitmap(
                original.getWidth(),
                original.getHeight(),
                Bitmap.Config.ARGB_8888
        );

        Canvas canvas = new Canvas(rounded);

        Paint paint = new Paint(
                Paint.ANTI_ALIAS_FLAG |
                Paint.FILTER_BITMAP_FLAG
        );

        BitmapShader shader = new BitmapShader(
                original,
                Shader.TileMode.CLAMP,
                Shader.TileMode.CLAMP
        );

        paint.setShader(shader);

        float radius = Math.min(
                original.getWidth(),
                original.getHeight()
        ) * 0.045f;

        RectF bounds = new RectF(
                0,
                0,
                original.getWidth(),
                original.getHeight()
        );

        canvas.drawRoundRect(
                bounds,
                radius,
                radius,
                paint
        );

        original.recycle();

        return rounded;
    }

    public static synchronized void clear(Context context) {
        try {
            new File(
                    context.getFilesDir(),
                    FILE_NAME
            ).delete();
        } catch (Exception ignored) {
        }
    }
}
