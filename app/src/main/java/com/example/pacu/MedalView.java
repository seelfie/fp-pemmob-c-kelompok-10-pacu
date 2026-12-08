package com.example.pacu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.pacu.R;

/** Medali heksagon bernomor (emas / perak / perunggu). */
public class MedalView extends View {
    private int rank = 1;
    private int color;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public MedalView(Context c, @Nullable AttributeSet a) {
        super(c, a);
        color = ContextCompat.getColor(c, R.color.pacu_yellow);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        text.setTextSize(20 * getResources().getDisplayMetrics().scaledDensity);
    }

    public void setMedal(int rank, int color) { this.rank = rank; this.color = color; invalidate(); }

    private void hex(float cx, float cy, float r) {
        path.reset();
        for (int i = 0; i < 6; i++) {
            double ang = Math.toRadians(60.0 * i - 90.0);
            float x = cx + (float) (r * Math.cos(ang)), y = cy + (float) (r * Math.sin(ang));
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }

    @Override protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy);
        fill.setColor(color);
        hex(cx, cy, r);
        canvas.drawPath(path, fill);
        fill.setColor(0xFFFFFFFF);
        hex(cx, cy, r * 0.78f);
        canvas.drawPath(path, fill);
        text.setColor(rank == 1 ? ContextCompat.getColor(getContext(), R.color.pacu_navy) : color);
        canvas.drawText(String.valueOf(rank), cx, cy - (text.ascent() + text.descent()) / 2f, text);
    }
}
