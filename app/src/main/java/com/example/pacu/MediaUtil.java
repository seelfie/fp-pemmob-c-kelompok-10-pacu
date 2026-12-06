package com.example.pacu;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.util.Size;
import android.widget.ImageView;

import java.io.File;

public class MediaUtil {

    /** Tampilkan foto/video (thumbnail) ke ImageView. */
    public static void bind(ImageView iv, String uriStr) {
        try {
            Uri uri = Uri.parse(uriStr);
            String type = iv.getContext().getContentResolver().getType(uri);
            if (type != null && type.startsWith("video") && Build.VERSION.SDK_INT >= 29) {
                iv.setImageBitmap(iv.getContext().getContentResolver().loadThumbnail(uri, new Size(256, 256), null));
            } else {
                iv.setImageURI(uri);
            }
        } catch (Exception e) {
            iv.setImageResource(R.drawable.ic_run);
        }
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("pacu", Context.MODE_PRIVATE);
    }

    /** Foto profil: kalau belum ada, pakai avatar default. */
    public static void loadAvatar(ImageView iv, String uid) {
        String path = prefs(iv.getContext()).getString("photo_" + uid, null);
        if (path != null && new File(path).exists()) iv.setImageURI(Uri.fromFile(new File(path)));
        else iv.setImageResource(R.drawable.ic_avatar_default);
    }
}
