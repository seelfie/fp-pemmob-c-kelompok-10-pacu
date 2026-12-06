package com.example.pacu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import java.util.List;

/** View kecil yang menggambar jejak rute (tanpa Google Maps) untuk kartu di feed profil. */
public class RouteView extends View {
    private List<double[]> pts;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bg = new Paint();

    public RouteView(Context c, AttributeSet a) {
        super(c, a);
        float d = getResources().getDisplayMetrics().density;
        line.setColor(0xFFFCCA46); line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(5 * d); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
        bg.setColor(0xFFE8F1FB);
    }

    public void setPoints(List<double[]> p) { pts = p; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        c.drawRoundRect(0, 0, w, h, 12 * d, 12 * d, bg);
        if (pts == null || pts.size() < 2) return;
        double minLat = 999, maxLat = -999, minLng = 999, maxLng = -999;
        for (double[] p : pts) {
            minLat = Math.min(minLat, p[0]); maxLat = Math.max(maxLat, p[0]);
            minLng = Math.min(minLng, p[1]); maxLng = Math.max(maxLng, p[1]);
        }
        double cosLat = Math.cos(Math.toRadians((minLat + maxLat) / 2));
        double dx = Math.max((maxLng - minLng) * cosLat, 1e-6), dy = Math.max(maxLat - minLat, 1e-6);
        float pad = 20 * d;
        double scale = Math.min((w - 2 * pad) / dx, (h - 2 * pad) / dy);
        double offX = (w - dx * scale) / 2, offY = (h - dy * scale) / 2;
        Path path = new Path();
        float sx = 0, sy = 0, ex = 0, ey = 0;
        for (int i = 0; i < pts.size(); i++) {
            float x = (float) (offX + (pts.get(i)[1] - minLng) * cosLat * scale);
            float y = (float) (offY + (maxLat - pts.get(i)[0]) * scale);
            if (i == 0) { path.moveTo(x, y); sx = x; sy = y; } else path.lineTo(x, y);
            ex = x; ey = y;
        }
        c.drawPath(path, line);
        dot.setColor(0xFF2E9E4F); c.drawCircle(sx, sy, 5 * d, dot);
        dot.setColor(0xFF0B2545); c.drawCircle(ex, ey, 5 * d, dot);
    }
}
