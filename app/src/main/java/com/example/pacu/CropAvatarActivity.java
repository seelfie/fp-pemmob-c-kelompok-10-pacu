package com.example.pacu;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.pacu.databinding.ActivityCropAvatarBinding;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Layar potong & pilih area foto profil sebelum disimpan. */
public class CropAvatarActivity extends AppCompatActivity {

    public static final String EXTRA_URI = "uri";
    public static final String EXTRA_PATH = "path";

    private ActivityCropAvatarBinding b;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityCropAvatarBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.btnBack.setOnClickListener(v -> finish());
        b.btnCancel.setOnClickListener(v -> finish());
        b.btnZoomIn.setOnClickListener(v -> b.cropView.zoomBy(1.25f));
        b.btnZoomOut.setOnClickListener(v -> b.cropView.zoomBy(0.8f));
        b.btnRotate.setOnClickListener(v -> b.cropView.rotate90());

        String uriStr = getIntent().getStringExtra(EXTRA_URI);
        if (uriStr == null) { finish(); return; }
        Bitmap bm = decodeScaled(Uri.parse(uriStr));
        if (bm == null) {
            Toast.makeText(this, "Gagal memuat foto", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        b.cropView.setBitmap(bm);

        b.btnSave.setOnClickListener(v -> {
            Bitmap cropped = b.cropView.cropSquare(512);
            if (cropped == null) return;
            try {
                File f = new File(getFilesDir(), "avatar_" + System.currentTimeMillis() + ".jpg");
                try (FileOutputStream out = new FileOutputStream(f)) {
                    cropped.compress(Bitmap.CompressFormat.JPEG, 90, out);
                }
                cropped.recycle();
                setResult(RESULT_OK, new Intent().putExtra(EXTRA_PATH, f.getAbsolutePath()));
                finish();
            } catch (Exception e) {
                Toast.makeText(this, "Gagal menyimpan foto", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private @Nullable Bitmap decodeScaled(Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
            int sample = 1;
            while (maxDim / sample > 2048) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bm;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                bm = BitmapFactory.decodeStream(in, null, opts);
            }
            if (bm == null) return null;

            int rot = 0;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in != null) {
                    int orient = new ExifInterface(in).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                    if (orient == ExifInterface.ORIENTATION_ROTATE_90) rot = 90;
                    else if (orient == ExifInterface.ORIENTATION_ROTATE_180) rot = 180;
                    else if (orient == ExifInterface.ORIENTATION_ROTATE_270) rot = 270;
                }
            } catch (Exception ignored) { }

            if (rot == 0) return bm;
            Matrix m = new Matrix();
            m.postRotate(rot);
            Bitmap rotated = Bitmap.createBitmap(bm, 0, 0, bm.getWidth(), bm.getHeight(), m, true);
            if (rotated != bm) bm.recycle();
            return rotated;
        } catch (Exception e) {
            return null;
        }
    }
}
