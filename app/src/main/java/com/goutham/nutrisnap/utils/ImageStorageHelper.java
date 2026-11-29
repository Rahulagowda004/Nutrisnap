package com.goutham.nutrisnap.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.UUID;

public class ImageStorageHelper {
    public static File createEmptyImageFile(Context context) throws Exception {
        File dir = new File(context.getFilesDir(), "meals");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "meal_" + UUID.randomUUID() + ".jpg");
    }

    public static String copyAndCompress(Context context, Uri uri) throws Exception {
        File target = createEmptyImageFile(context);
        InputStream input = context.getContentResolver().openInputStream(uri);
        Bitmap bitmap = BitmapFactory.decodeStream(input);
        if (input != null) input.close();
        if (bitmap == null) throw new Exception("Unsupported image");
        int max = 1280;
        float scale = Math.min(1f, (float) max / Math.max(bitmap.getWidth(), bitmap.getHeight()));
        Bitmap resized = scale < 1f
                ? Bitmap.createScaledBitmap(bitmap, (int) (bitmap.getWidth() * scale),
                (int) (bitmap.getHeight() * scale), true)
                : bitmap;
        try (FileOutputStream out = new FileOutputStream(target)) {
            resized.compress(Bitmap.CompressFormat.JPEG, 82, out);
        }
        if (resized != bitmap) resized.recycle();
        bitmap.recycle();
        return target.getAbsolutePath();
    }

    public static byte[] readCompressedBytes(String path) throws Exception {
        Bitmap bitmap = BitmapFactory.decodeFile(path);
        if (bitmap == null) throw new Exception("Missing image");
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 78, stream);
        bitmap.recycle();
        return stream.toByteArray();
    }
}
