package com.example.pacu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

public class SparklineView extends View {
    private double[] values = new double[0];
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint flat = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path area = new Path();
    private final float d;
    private final int yellow;

    public SparklineView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        d = getResources().getDisplayMetrics().density;
        yellow = ContextCompat.getColor(c, R.color.pacu_yellow);
        line.setColor(yellow);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2 * d);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        dot.setColor(ContextCompat.getColor(c, R.color.pacu_navy));
        dot.setStyle(Paint.Style.STROKE);
        dot.setStrokeWidth(1.5f * d);
        dotFill.setColor(yellow);
        flat.setColor(ContextCompat.getColor(c, R.color.pacu_gray));
        flat.setStrokeWidth(2 * d);
        flat.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setValues(double[] v) { values = v == null ? new double[0] : v; invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight(), pad = 4 * d, ih = h - 2 * pad;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        boolean allZero = true;
        for (double v : values) { min = Math.min(min, v); max = Math.max(max, v); if (v != 0) allZero = false; }
        if (values.length < 2 || allZero) {
            canvas.drawLine(0, h - pad, w, h - pad, flat);
            return;
        }
        double range = max - min > 0 ? max - min : 1;
        float rx = w - 4 * d;               // sisakan ruang untuk titik terakhir
        path.reset(); area.reset();
        float firstX = 0, lastX = 0, lastY = 0;
        for (int i = 0; i < values.length; i++) {
            float x = rx * i / (values.length - 1);
            float y = pad + ih * (1f - (float) ((values[i] - min) / range));
            if (i == 0) { path.moveTo(x, y); area.moveTo(x, h); area.lineTo(x, y); firstX = x; }
            else { path.lineTo(x, y); area.lineTo(x, y); }
            lastX = x; lastY = y;
        }
        area.lineTo(lastX, h); area.lineTo(firstX, h); area.close();
        fill.setShader(new LinearGradient(0, 0, 0, h, (yellow & 0x00FFFFFF) | 0x66000000,
                (yellow & 0x00FFFFFF), Shader.TileMode.CLAMP));
        canvas.drawPath(area, fill);
        canvas.drawPath(path, line);
        canvas.drawCircle(lastX, lastY, 3 * d, dotFill);
        canvas.drawCircle(lastX, lastY, 3 * d, dot);
    }
}