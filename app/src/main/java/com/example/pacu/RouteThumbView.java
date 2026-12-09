package com.example.pacu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class RouteThumbView extends View {

    private final List<double[]> pts = new ArrayList<>();
    private boolean mapStyle = false;
    private boolean fullWidth = false;

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint patch = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint river = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint road = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint route = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pin = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinDot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path rp = new Path();
    private final Path tmp = new Path();
    private final RectF rect = new RectF();
    private final float d;

    public RouteThumbView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        d = getResources().getDisplayMetrics().density;
        int yellow = ContextCompat.getColor(c, R.color.pacu_yellow);
        int navy = ContextCompat.getColor(c, R.color.pacu_navy);

        bg.setColor(0xFFEEF2F6);
        patch.setColor(0xFFD6EBCB);
        river.setColor(0xFFD3E5F5);
        river.setStyle(Paint.Style.STROKE);
        river.setStrokeCap(Paint.Cap.ROUND);
        road.setColor(0xFFFFFFFF);
        road.setStyle(Paint.Style.STROKE);
        road.setStrokeWidth(1.4f * d);

        route.setColor(yellow);
        route.setStyle(Paint.Style.STROKE);
        route.setStrokeCap(Paint.Cap.ROUND);
        route.setStrokeJoin(Paint.Join.ROUND);

        ringFill.setColor(0xFFFFFFFF);
        ringStroke.setColor(navy);
        ringStroke.setStyle(Paint.Style.STROKE);
        ringStroke.setStrokeWidth(2.2f * d);
        pin.setColor(navy);
        pinDot.setColor(yellow);
    }

    public void setMapStyle(boolean on) { mapStyle = on; invalidate(); }

    /** true -> rute memakai seluruh lebar (untuk modal detail), bukan hanya sisi kanan. */
    public void setFullWidth(boolean on) { fullWidth = on; invalidate(); }

    /** Format: "lat,lng;lat,lng;..." (boleh null/kosong). */
    public void setRoute(@Nullable String polyline) {
        pts.clear();
        if (polyline != null && !polyline.trim().isEmpty()) {
            for (String p : polyline.split(";")) {
                String[] ll = p.split(",");
                if (ll.length < 2) continue;
                try {
                    pts.add(new double[]{Double.parseDouble(ll[0].trim()), Double.parseDouble(ll[1].trim())});
                } catch (NumberFormatException ignored) { }
            }
        }
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        drawBackground(canvas, w, h);

        float pad = (mapStyle ? 14 : 9) * d;
        float l = (mapStyle && !fullWidth) ? w * 0.42f : pad;
        float r = w - pad;
        float t = (mapStyle ? 26 : 9) * d;
        float b = h - pad;
        if (r - l < 10 || b - t < 10) return;

        List<float[]> xy = project(l, t, r, b);
        route.setStrokeWidth((mapStyle ? 3.2f : 2.6f) * d);

        rp.reset();
        int step = Math.max(1, xy.size() / 300);
        for (int i = 0; i < xy.size(); i += step) {
            float[] p = xy.get(i);
            if (i == 0) rp.moveTo(p[0], p[1]); else rp.lineTo(p[0], p[1]);
        }
        float[] last = xy.get(xy.size() - 1);
        rp.lineTo(last[0], last[1]);
        canvas.drawPath(rp, route);

        if (mapStyle) {
            float[] s = xy.get(0);
            canvas.drawCircle(s[0], s[1], 5 * d, ringFill);
            canvas.drawCircle(s[0], s[1], 5 * d, ringStroke);
            drawPin(canvas, last[0], last[1]);
        }
    }

    private void drawBackground(Canvas canvas, float w, float h) {
        canvas.drawRect(0, 0, w, h, bg);
        rect.set(-0.06f * w, 0.60f * h, 0.20f * w, 1.30f * h);
        canvas.drawOval(rect, patch);
        rect.set(0.46f * w, -0.40f * h, 0.64f * w, 0.30f * h);
        canvas.drawOval(rect, patch);
        rect.set(0.74f * w, 0.62f * h, 1.02f * w, 1.40f * h);
        canvas.drawOval(rect, patch);

        river.setStrokeWidth(Math.max(5 * d, 0.05f * w));
        tmp.reset();
        tmp.moveTo(0.92f * w, -0.05f * h);
        tmp.quadTo(1.02f * w, 0.50f * h, 0.84f * w, 1.05f * h);
        canvas.drawPath(tmp, river);

        canvas.drawLine(0, 0.38f * h, w, 0.26f * h, road);
        canvas.drawLine(0.30f * w, 0, 0.46f * w, h, road);
        canvas.drawLine(0, 0.82f * h, w, 0.70f * h, road);
    }

    private void drawPin(Canvas canvas, float ex, float ey) {
        float rr = 7 * d, cy = ey - 12 * d;
        canvas.drawCircle(ex, cy, rr, pin);
        tmp.reset();
        tmp.moveTo(ex - rr * 0.78f, cy + rr * 0.62f);
        tmp.lineTo(ex, ey);
        tmp.lineTo(ex + rr * 0.78f, cy + rr * 0.62f);
        tmp.close();
        canvas.drawPath(tmp, pin);
        canvas.drawCircle(ex, cy, 3 * d, pinDot);
    }

    /** Ubah koordinat GPS jadi piksel dalam kotak (l,t,r,b), bentuk rute dijaga (tidak melar). */
    private List<float[]> project(float l, float t, float r, float b) {
        List<float[]> out = new ArrayList<>();
        float aw = r - l, ah = b - t;

        if (pts.size() >= 2) {
            double latSum = 0;
            for (double[] p : pts) latSum += p[0];
            double cos = Math.cos(Math.toRadians(latSum / pts.size()));
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
            double minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
            for (double[] p : pts) {
                double x = p[1] * cos, y = -p[0];
                minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                minY = Math.min(minY, y); maxY = Math.max(maxY, y);
            }
            double spanX = maxX - minX, spanY = maxY - minY;
            if (spanX > 1e-7 || spanY > 1e-7) {
                double s = Math.min(spanX > 1e-9 ? aw / spanX : Double.MAX_VALUE,
                        spanY > 1e-9 ? ah / spanY : Double.MAX_VALUE);
                float ox = l + (float) ((aw - spanX * s) / 2.0);
                float oy = t + (float) ((ah - spanY * s) / 2.0);
                for (double[] p : pts) {
                    out.add(new float[]{ox + (float) ((p[1] * cos - minX) * s),
                            oy + (float) ((-p[0] - minY) * s)});
                }
                return out;
            }
        }
        // kurva contoh bila rute belum ada
        int n = 36;
        for (int i = 0; i <= n; i++) {
            double u = i / (double) n;
            float x = l + aw * (float) u;
            float y = t + ah * (float) (0.5 - 0.36 * Math.sin(u * Math.PI * 1.9 + 0.5) * (1 - 0.25 * u));
            out.add(new float[]{x, y});
        }
        return out;
    }
}