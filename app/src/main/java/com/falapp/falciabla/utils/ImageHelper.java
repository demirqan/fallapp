package com.falapp.falciabla.utils;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;


import androidx.exifinterface.media.ExifInterface;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ImageHelper {

    private static final String TAG = "ImageHelper";
    private static final int MAX_UPLOAD_DIMENSION = 2048;
    private static final int MAX_UPLOAD_BYTES = 2 * 1024 * 1024;

    private final Context context;

    public ImageHelper(Context context) {
        this.context = context.getApplicationContext();
    }

    public File createImageFile() throws IOException {
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date());
        File storageDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (storageDir == null) throw new IOException("Fotoğraf klasörü oluşturulamadı.");
        if (!storageDir.exists() && !storageDir.mkdirs()) {
            throw new IOException("Fotoğraf klasörüne erişilemiyor.");
        }
        return File.createTempFile("JPEG_" + timeStamp + "_", ".jpg", storageDir);
    }

    public Bitmap getBitmapFromUri(Uri uri) throws IOException {
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IOException("Fotoğraf açılamadı.");
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap bitmap = BitmapFactory.decodeStream(input, null, options);
            if (bitmap == null) throw new IOException("Fotoğraf çözümlenemedi.");
            return bitmap;
        }
    }

    public String saveBitmapToFile(Bitmap bitmap) {
        if (bitmap == null) return null;
        try {
            File imageFile = createImageFile();
            try (FileOutputStream output = new FileOutputStream(imageFile)) {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)) {
                    throw new IOException("Fotoğraf JPEG olarak kaydedilemedi.");
                }
                output.flush();
            }
            return imageFile.getAbsolutePath();
        } catch (IOException e) {
            Log.e(TAG, "Bitmap kayıt hatası", e);
            return null;
        }
    }

    public Bitmap resizeBitmap(Bitmap bitmap, int maxWidth, int maxHeight) {
        if (bitmap == null || maxWidth <= 0 || maxHeight <= 0) return bitmap;
        float scale = Math.min(1f, Math.min(
                (float) maxWidth / bitmap.getWidth(),
                (float) maxHeight / bitmap.getHeight()));
        if (scale >= 1f) return bitmap;
        int width = Math.max(1, Math.round(bitmap.getWidth() * scale));
        int height = Math.max(1, Math.round(bitmap.getHeight() * scale));
        return Bitmap.createScaledBitmap(bitmap, width, height, true);
    }

    public Bitmap fixImageOrientation(Bitmap bitmap, String imagePath) {
        if (bitmap == null || imagePath == null) return bitmap;
        try {
            ExifInterface exif = new ExifInterface(imagePath);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            Matrix matrix = new Matrix();
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90: matrix.postRotate(90); break;
                case ExifInterface.ORIENTATION_ROTATE_180: matrix.postRotate(180); break;
                case ExifInterface.ORIENTATION_ROTATE_270: matrix.postRotate(270); break;
                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: matrix.postScale(-1f, 1f); break;
                case ExifInterface.ORIENTATION_FLIP_VERTICAL: matrix.postScale(1f, -1f); break;
                default: return bitmap;
            }
            Bitmap transformed = Bitmap.createBitmap(bitmap, 0, 0,
                    bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            if (transformed != bitmap && !bitmap.isRecycled()) bitmap.recycle();
            return transformed;
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "EXIF yön bilgisi okunamadı; mevcut yön korunuyor.", e);
            return bitmap;
        }
    }

    /** Deprecated MediaStore path lookup retained for compatibility; new code should use ContentResolver streams. */
    @SuppressWarnings("deprecation")
    public String getRealPathFromUri(Uri uri) {
        if (uri == null) return null;
        String[] projection = {MediaStore.Images.Media.DATA};
        try (Cursor cursor = context.getContentResolver().query(uri, projection, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(MediaStore.Images.Media.DATA);
                if (index >= 0) return cursor.getString(index);
            }
        } catch (Exception e) {
            Log.d(TAG, "URI için doğrudan dosya yolu bulunamadı; stream kullanın.", e);
        }
        return null;
    }

    public Bitmap rotateBitmap(Bitmap bitmap, float degrees) {
        if (bitmap == null) return null;
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        return Bitmap.createBitmap(bitmap, 0, 0,
                bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }

    public Bitmap compressBitmap(Bitmap bitmap, int quality) {
        if (bitmap == null) return null;
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            int safeQuality = Math.max(1, Math.min(100, quality));
            bitmap.compress(Bitmap.CompressFormat.JPEG, safeQuality, output);
            byte[] bytes = output.toByteArray();
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            Log.e(TAG, "Bitmap sıkıştırma hatası", e);
            return bitmap;
        }
    }

    /**
     * Produces an EXIF-corrected JPEG no larger than 2048 px on its longest edge
     * and no larger than 2 MiB. The original file is not modified.
     */
    public File prepareImageForUpload(File source) throws IOException {
        if (source == null || !source.exists() || source.length() == 0L) {
            throw new IOException("Kaynak fotoğraf bulunamadı.");
        }

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(source.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Fotoğraf okunamadı veya desteklenmeyen formatta.");
        }

        int sampleSize = 1;
        while (Math.max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize)
                > MAX_UPLOAD_DIMENSION) {
            sampleSize *= 2;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded = BitmapFactory.decodeFile(source.getAbsolutePath(), options);
        if (decoded == null) throw new IOException("Fotoğraf çözümlenemedi.");

        Bitmap working = fixImageOrientation(decoded, source.getAbsolutePath());
        File parent = source.getParentFile();
        if (parent == null) parent = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (parent == null) {
            if (working != null && !working.isRecycled()) working.recycle();
            throw new IOException("Fotoğraf kayıt klasörü bulunamadı.");
        }

        File outputFile = File.createTempFile("AI_", ".jpg", parent);
        boolean success = false;
        try {
            int quality = 88;
            while (true) {
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                working.compress(Bitmap.CompressFormat.JPEG, quality, output);

                if (output.size() <= MAX_UPLOAD_BYTES) {
                    try (FileOutputStream stream = new FileOutputStream(outputFile)) {
                        output.writeTo(stream);
                        stream.flush();
                    }
                    success = true;
                    return outputFile;
                }

                if (quality > 65) {
                    quality -= 5;
                    continue;
                }

                int currentMax = Math.max(working.getWidth(), working.getHeight());
                if (currentMax <= 640) {
                    throw new IOException("Fotoğraf 2 MB sınırına indirilemedi.");
                }

                float scale = Math.min(0.85f, Math.max(0.55f, (float) MAX_UPLOAD_DIMENSION / currentMax * 0.80f));
                int newWidth = Math.max(1, Math.round(working.getWidth() * scale));
                int newHeight = Math.max(1, Math.round(working.getHeight() * scale));
                Bitmap smaller = Bitmap.createScaledBitmap(working, newWidth, newHeight, true);
                if (smaller != working && !working.isRecycled()) working.recycle();
                working = smaller;
                quality = 86;
            }
        } finally {
            if (working != null && !working.isRecycled()) working.recycle();
            if (decoded != working && decoded != null && !decoded.isRecycled()) decoded.recycle();
            if (!success && outputFile.exists()) outputFile.delete();
        }
    }
}
