package com.example.pacu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.pacu.R;

/**
 * Grafik "Kilometer Harian": sumbu X = tanggal dalam bulan, sumbu Y = total km per hari.
 * Tap / geser horizontal untuk memilih hari.
 */
public class DailyKmChartView extends View {

    public interface OnDayListener { void onDay(int day); }

    private double[] values = new double[0];
    private int selectedDay = 1;
    private OnDayListener listener;

    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint areaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pointFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pointStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chip = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path line = new Path();
    private final Path area = new Path();
    private final RectF rect = new RectF();

    private final float d;
    private final int navy, blue, yellow, gray, muted;

    public DailyKmChartView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        d = getResources().getDisplayMetrics().density;
        navy = ContextCompat.getColor(c, R.color.pacu_navy);
        blue = ContextCompat.getColor(c, R.color.pacu_blue);
        yellow = ContextCompat.getColor(c, R.color.pacu_yellow);
        gray = ContextCompat.getColor(c, R.color.pacu_gray);
        muted = ContextCompat.getColor(c, R.color.pacu_muted);

        grid.setColor(gray); grid.setStrokeWidth(d);
        linePaint.setColor(navy); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2.5f * d); linePaint.setStrokeCap(Paint.Cap.ROUND); linePaint.setStrokeJoin(Paint.Join.ROUND);
        pointStroke.setColor(navy); pointStroke.setStyle(Paint.Style.STROKE); pointStroke.setStrokeWidth(1.5f * d);
        pointFill.setColor(yellow);
        float sp = getResources().getDisplayMetrics().scaledDensity;
        axisText.setColor(muted); axisText.setTextSize(10 * sp);
        selText.setColor(navy); selText.setTextSize(10 * sp); selText.setTextAlign(Paint.Align.CENTER);
        selText.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        chip.setColor(yellow);
    }

    public void setOnDayListener(OnDayListener l) { listener = l; }

    public void setData(double[] values, int selectedDay) {
        this.values = values == null ? new double[0] : values;
        this.selectedDay = selectedDay;
        invalidate();
    }

    private float left() { return 36 * d; }
    private float right() { return 8 * d; }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int n = values.length;
        if (n < 2) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                getParent().requestDisallowInterceptTouchEvent(true);
                float step = (getWidth() - left() - right()) / (n - 1);
                int day = Math.max(1, Math.min(n, Math.round((e.getX() - left()) / step) + 1));
                if (day != selectedDay) { selectedDay = day; invalidate(); }
                if (listener != null) listener.onDay(day);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
        }
        return super.onTouchEvent(e);
    }

    @Override protected void onDraw(Canvas canvas) {
        int n = values.length;
        if (n < 2) return;
        float left = left(), right = right(), top = 10 * d, bottom = 26 * d;
        float w = getWidth() - left - right, h = getHeight() - top - bottom;

        double maxV = 0;
        for (double v : values) maxV = Math.max(maxV, v);
        double yMax = Math.max(3.0, Math.ceil(maxV / 3.0) * 3.0);

        // grid + label Y
        for (int k = 0; k <= 3; k++) {
            double v = yMax * k / 3;
            float gy = top + h * (1f - (float) (v / yMax));
            canvas.drawLine(left, gy, getWidth() - right, gy, grid);
            canvas.drawText(Math.round(v) + " km", 0, gy - (axisText.ascent() + axisText.descent()) / 2f, axisText);
        }

        // area + garis
        area.reset(); line.reset();
        area.moveTo(x(0, left, w, n), y(0, top, h, yMax));
        for (int i = 0; i < n; i++) {
            float px = x(i, left, w, n), py = y(values[i], top, h, yMax);
            area.lineTo(px, py);
            if (i == 0) line.moveTo(px, py); else line.lineTo(px, py);
        }
        area.lineTo(x(n - 1, left, w, n), y(0, top, h, yMax));
        area.close();
        areaPaint.setShader(new LinearGradient(0, top, 0, top + h, (blue & 0x00FFFFFF) | 0x38000000, 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawPath(area, areaPaint);
        canvas.drawPath(line, linePaint);

        // titik
        for (int i = 0; i < n; i++) {
            float px = x(i, left, w, n), py = y(values[i], top, h, yMax);
            if (values[i] > 0) canvas.drawCircle(px, py, 3.5f * d, pointFill);
            canvas.drawCircle(px, py, 3.5f * d, pointStroke);
        }

        // hari terpilih
        int si = Math.max(0, Math.min(n - 1, selectedDay - 1));
        float sx = x(si, left, w, n), sy = y(values[si], top, h, yMax);
        Paint sel = new Paint(Paint.ANTI_ALIAS_FLAG);
        sel.setColor((yellow & 0x00FFFFFF) | 0x80000000); sel.setStrokeWidth(1.5f * d);
        canvas.drawLine(sx, top, sx, top + h, sel);
        sel.setColor((yellow & 0x00FFFFFF) | 0x59000000);
        canvas.drawCircle(sx, sy, 11 * d, sel);
        canvas.drawCircle(sx, sy, 5 * d, pointFill);
        canvas.drawCircle(sx, sy, 5 * d, pointStroke);

        // label X: 1, 4, 7, ... + hari terpilih
        float baseY = getHeight() - bottom + 6 * d - axisText.ascent();
        axisText.setTextAlign(Paint.Align.CENTER);
        for (int day = 1; day <= n; day++) {
            boolean isSel = day == selectedDay;
            if (!isSel && ((day - 1) % 3 != 0 || Math.abs(day - selectedDay) <= 1)) continue;
            float cx = x(day - 1, left, w, n);
            String s = String.valueOf(day);
            if (isSel) {
                float tw = selText.measureText(s);
                rect.set(cx - tw / 2f - 6 * d, baseY + selText.ascent() - 2 * d,
                         cx + tw / 2f + 6 * d, baseY + selText.descent() + 2 * d);
                canvas.drawRoundRect(rect, 6 * d, 6 * d, chip);
                canvas.drawText(s, cx, baseY, selText);
            } else {
                canvas.drawText(s, cx, baseY, axisText);
            }
        }
        axisText.setTextAlign(Paint.Align.LEFT);
    }

    private float x(int i, float left, float w, int n) { return left + w * i / (n - 1); }
    private float y(double v, float top, float h, double yMax) { return top + h * (1f - (float) (v / yMax)); }
}
