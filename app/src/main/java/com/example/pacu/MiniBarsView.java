package com.example.pacu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.pacu.R;

/** Bar mini 7 hari untuk kartu kalori. Bar terakhir (hari ini) berwarna kuning. */
public class MiniBarsView extends View {
    private double[] values = new double[0];
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float d;
    private final int yellow, gray;

    public MiniBarsView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        d = getResources().getDisplayMetrics().density;
        yellow = ContextCompat.getColor(c, R.color.pacu_yellow);
        gray = ContextCompat.getColor(c, R.color.pacu_gray);
    }

    public void setValues(double[] v) { values = v == null ? new double[0] : v; invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        int n = values.length;
        if (n == 0) return;
        double max = 0;
        for (double v : values) max = Math.max(max, v);
        if (max <= 0) max = 1;
        float gap = 3 * d, bw = (getWidth() - gap * (n - 1)) / n, h = getHeight();
        for (int i = 0; i < n; i++) {
            float bh = Math.max(3 * d, (float) (h * values[i] / max));
            bar.setColor(i == n - 1 && values[i] > 0 ? yellow : gray);
            float left = i * (bw + gap);
            rect.set(left, h - bh, left + bw, h);
            canvas.drawRoundRect(rect, 2 * d, 2 * d, bar);
        }
    }
}
