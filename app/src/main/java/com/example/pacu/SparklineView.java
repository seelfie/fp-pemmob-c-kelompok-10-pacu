package com.example.pacu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.pacu.R;

/** Garis mini tren (sparkline) untuk kartu Today Stats. */
public class SparklineView extends View {
    private double[] values = new double[0];
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint flat = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float d;

    public SparklineView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        d = getResources().getDisplayMetrics().density;
        line.setColor(ContextCompat.getColor(c, R.color.pacu_yellow));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2 * d);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        dot.setColor(ContextCompat.getColor(c, R.color.pacu_navy));
        flat.setColor(ContextCompat.getColor(c, R.color.pacu_gray));
        flat.setStrokeWidth(2 * d);
        flat.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setValues(double[] v) { values = v == null ? new double[0] : v; invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight(), pad = 3 * d, ih = h - 2 * pad;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        boolean allZero = true;
        for (double v : values) { min = Math.min(min, v); max = Math.max(max, v); if (v != 0) allZero = false; }
        if (values.length < 2 || allZero) {
            canvas.drawLine(0, h - pad, w, h - pad, flat);
            return;
        }
        double range = max - min > 0 ? max - min : 1;
        path.reset();
        float lastY = 0;
        for (int i = 0; i < values.length; i++) {
            float x = w * i / (values.length - 1);
            float y = pad + ih * (1f - (float) ((values[i] - min) / range));
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            lastY = y;
        }
        canvas.drawPath(path, line);
        canvas.drawCircle(w - 2 * d, lastY, 3 * d, dot);
    }
}
