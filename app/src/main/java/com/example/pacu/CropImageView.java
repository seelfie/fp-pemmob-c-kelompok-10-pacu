package com.example.pacu;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

/** Interactive pan & zoom image cropper dengan preview lingkaran untuk foto profil. */
public class CropImageView extends View {

    private Bitmap bitmap;
    private final Matrix matrix = new Matrix();
    private final float[] values = new float[9];
    private final Paint imgPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint scrimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scrimPath = new Path();
    private final RectF cropRect = new RectF();

    private float minScale = 1f, maxScale = 6f;
    private float lastX, lastY;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private final ScaleGestureDetector scaleDetector;

    public CropImageView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        scrimPaint.setColor(0xA60B2545);
        scrimPaint.setStyle(Paint.Style.FILL);
        ringPaint.setColor(ContextCompat.getColor(context, R.color.pacu_yellow));
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(2.5f * getResources().getDisplayMetrics().density);

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                applyScale(d.getScaleFactor(), d.getFocusX(), d.getFocusY());
                return true;
            }
        });
    }

    public void setBitmap(Bitmap bm) {
        this.bitmap = bm;
        resetTransform();
        invalidate();
    }

    public void zoomBy(float factor) {
        if (bitmap == null || cropRect.isEmpty()) return;
        applyScale(factor, cropRect.centerX(), cropRect.centerY());
    }

    public void rotate90() {
        if (bitmap == null) return;
        Matrix r = new Matrix();
        r.postRotate(90);
        Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), r, true);
        if (rotated != bitmap) bitmap.recycle();
        bitmap = rotated;
        resetTransform();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float size = Math.min(w, h) * 0.78f;
        float cx = w / 2f, cy = h / 2f;
        cropRect.set(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f);
        resetTransform();
    }

    private void resetTransform() {
        if (bitmap == null || cropRect.isEmpty()) return;
        float bw = bitmap.getWidth(), bh = bitmap.getHeight();
        float cw = cropRect.width(), ch = cropRect.height();
        minScale = Math.max(cw / bw, ch / bh);
        maxScale = minScale * 6f;
        matrix.reset();
        matrix.postScale(minScale, minScale);
        float dx = cropRect.centerX() - (bw * minScale) / 2f;
        float dy = cropRect.centerY() - (bh * minScale) / 2f;
        matrix.postTranslate(dx, dy);
        clampTranslation();
    }

    private void applyScale(float factor, float fx, float fy) {
        if (bitmap == null) return;
        float cur = currentScale();
        float target = Math.max(minScale, Math.min(maxScale, cur * factor));
        float realFactor = target / cur;
        matrix.postScale(realFactor, realFactor, fx, fy);
        clampTranslation();
        invalidate();
    }

    private float currentScale() {
        matrix.getValues(values);
        return values[Matrix.MSCALE_X];
    }

    private void clampTranslation() {
        if (bitmap == null || cropRect.isEmpty()) return;
        RectF bounds = new RectF(0, 0, bitmap.getWidth(), bitmap.getHeight());
        matrix.mapRect(bounds);
        float dx = 0, dy = 0;
        if (bounds.left > cropRect.left) dx = cropRect.left - bounds.left;
        else if (bounds.right < cropRect.right) dx = cropRect.right - bounds.right;
        if (bounds.top > cropRect.top) dy = cropRect.top - bounds.top;
        else if (bounds.bottom < cropRect.bottom) dy = cropRect.bottom - bounds.bottom;
        matrix.postTranslate(dx, dy);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (bitmap == null) return false;
        scaleDetector.onTouchEvent(ev);
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                activePointerId = ev.getPointerId(0);
                lastX = ev.getX();
                lastY = ev.getY();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!scaleDetector.isInProgress()) {
                    int idx = ev.findPointerIndex(activePointerId);
                    if (idx >= 0) {
                        float x = ev.getX(idx), y = ev.getY(idx);
                        matrix.postTranslate(x - lastX, y - lastY);
                        clampTranslation();
                        lastX = x;
                        lastY = y;
                        invalidate();
                    }
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                int upIdx = ev.getActionIndex();
                if (ev.getPointerId(upIdx) == activePointerId) {
                    int newIdx = upIdx == 0 ? 1 : 0;
                    activePointerId = ev.getPointerId(newIdx);
                    lastX = ev.getX(newIdx);
                    lastY = ev.getY(newIdx);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                activePointerId = MotionEvent.INVALID_POINTER_ID;
                return true;
        }
        return super.onTouchEvent(ev);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(Color.parseColor("#0B2545"));
        if (bitmap != null) canvas.drawBitmap(bitmap, matrix, imgPaint);
        if (!cropRect.isEmpty()) {
            scrimPath.reset();
            scrimPath.setFillType(Path.FillType.EVEN_ODD);
            scrimPath.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
            scrimPath.addOval(cropRect, Path.Direction.CCW);
            canvas.drawPath(scrimPath, scrimPaint);
            canvas.drawOval(cropRect, ringPaint);
        }
    }

    /** Render area yang dipilih di dalam cropRect menjadi bitmap persegi outSize x outSize. */
    public @Nullable Bitmap cropSquare(int outSize) {
        if (bitmap == null || cropRect.isEmpty()) return null;
        Bitmap out = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Matrix m = new Matrix(matrix);
        m.postTranslate(-cropRect.left, -cropRect.top);
        float s = outSize / cropRect.width();
        m.postScale(s, s);
        c.drawBitmap(bitmap, m, imgPaint);
        return out;
    }
}
