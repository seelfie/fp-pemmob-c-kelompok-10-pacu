package com.example.pacu;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

/**
 * Splash PACU:
 * 0-750 ms    : logo PACU tampil di background terang.
 * 750-1500 ms : pelari keluar dari logo.
 * 1500-3800ms : background navy, pelari berlari di tempat,
 *               teks Loading muncul bertahap.
 * Setelah itu : pengguna login menuju MainActivity,
 *               pengguna belum login menuju OnboardingActivity.
 */
@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {

    private static final long ANIMATION_DURATION_MS = 3800L;

    private ValueAnimator animator;
    private boolean destroyed = false;
    private boolean navigated = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN
        );

        SplashAnimationView splashView = new SplashAnimationView();
        setContentView(splashView);

        animator = ValueAnimator.ofFloat(0f, ANIMATION_DURATION_MS);
        animator.setDuration(ANIMATION_DURATION_MS);
        animator.setInterpolator(new LinearInterpolator());

        animator.addUpdateListener(animation -> {
            if (!destroyed) {
                splashView.setAnimationTime((float) animation.getAnimatedValue());
            }
        });

        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                proceedNext();
            }
        });

        animator.start();
    }

    private void proceedNext() {
        if (navigated || destroyed || isFinishing()) return;
        navigated = true;

        Class<?> destination = FirebaseAuth.getInstance().getCurrentUser() != null
                ? MainActivity.class
                : OnboardingActivity.class;

        startActivity(new Intent(SplashActivity.this, destination));
        applyFadeTransition();
        finish();
    }

    @SuppressWarnings("deprecation")
    private void applyFadeTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                    OVERRIDE_TRANSITION_OPEN,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
            );
        } else {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (animator != null) {
            animator.removeAllListeners();
            animator.removeAllUpdateListeners();
            animator.cancel();
        }
        super.onDestroy();
    }

    private class SplashAnimationView extends View {

        private final Bitmap originalLogo = BitmapFactory.decodeResource(
                getResources(), R.drawable.pacu_splash_original
        );
        private final Bitmap logoWithoutRunner = BitmapFactory.decodeResource(
                getResources(), R.drawable.pacu_splash_base
        );

        private final Bitmap[] runnerFrames = new Bitmap[]{
                BitmapFactory.decodeResource(getResources(), R.drawable.pacu_runner_0),
                BitmapFactory.decodeResource(getResources(), R.drawable.pacu_runner_1),
                BitmapFactory.decodeResource(getResources(), R.drawable.pacu_runner_2),
                BitmapFactory.decodeResource(getResources(), R.drawable.pacu_runner_3),
                BitmapFactory.decodeResource(getResources(), R.drawable.pacu_runner_4),
                BitmapFactory.decodeResource(getResources(), R.drawable.pacu_runner_5),
                BitmapFactory.decodeResource(getResources(), R.drawable.pacu_runner_6),
                BitmapFactory.decodeResource(getResources(), R.drawable.pacu_runner_7)
        };

        private final Paint bitmapPaint = new Paint(
                Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG
        );
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private final String[] loadingSteps = new String[]{
                "L", "Lo", "Loa", "Load", "Loadi", "Loadin", "Loading", "Loading..."
        };

        private float animationTime = 0f;

        SplashAnimationView() {
            super(SplashActivity.this);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);

            textPaint.setColor(Color.rgb(252, 202, 70));
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(android.graphics.Typeface.create(
                    "sans-serif", android.graphics.Typeface.BOLD_ITALIC
            ));
        }

        void setAnimationTime(float time) {
            animationTime = time;
            invalidate();
        }

        private float dp(float value) {
            return value * getResources().getDisplayMetrics().density;
        }

        private float clamp(float value) {
            return Math.max(0f, Math.min(1f, value));
        }

        private void drawBitmap(
                Canvas canvas,
                Bitmap bitmap,
                float left,
                float top,
                float width,
                float height,
                float alpha
        ) {
            if (bitmap == null || bitmap.isRecycled()) return;

            bitmapPaint.setAlpha(Math.round(clamp(alpha) * 255f));
            RectF destination = new RectF(left, top, left + width, top + height);
            canvas.drawBitmap(bitmap, null, destination, bitmapPaint);
            bitmapPaint.setAlpha(255);
        }

        private String getLoadingText() {
            if (animationTime < 1500f) return "";

            // Satu tahap teks muncul setiap 220 ms, seiring frame pelari berganti.
            int index = (int) ((animationTime - 1500f) / 220f);
            index = Math.max(0, Math.min(index, loadingSteps.length - 1));
            return loadingSteps[index];
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            float viewWidth = getWidth();
            float viewHeight = getHeight();
            if (viewWidth <= 0f || viewHeight <= 0f) return;

            float logoSize = Math.min(viewWidth * 0.65f, viewHeight * 0.42f);
            float logoLeft = (viewWidth - logoSize) / 2f;
            float logoTop = (viewHeight - logoSize) / 2f;

            // PHASE 1: logo PACU asli muncul.
            if (animationTime < 750f) {
                canvas.drawColor(Color.rgb(244, 250, 255));
                float alpha = clamp((animationTime - 100f) / 400f);
                drawBitmap(
                        canvas, originalLogo,
                        logoLeft, logoTop, logoSize, logoSize, alpha
                );
                return;
            }

            // PHASE 2: logo tanpa pelari, lalu pelari keluar dari logo.
            if (animationTime < 1500f) {
                canvas.drawColor(Color.rgb(244, 250, 255));
                drawBitmap(
                        canvas, logoWithoutRunner,
                        logoLeft, logoTop, logoSize, logoSize, 1f
                );

                float progress = clamp((animationTime - 750f) / 750f);
                float startX = logoLeft + logoSize * 0.59f;
                float endX = viewWidth * 0.78f;
                float startY = logoTop + logoSize * 0.34f;
                float endY = viewHeight * 0.50f;

                float runnerX = startX + (endX - startX) * progress;
                float runnerY = startY + (endY - startY) * progress;
                int frameIndex = ((int) ((animationTime - 750f) / 85f)) % runnerFrames.length;
                Bitmap runner = runnerFrames[frameIndex];

                float runnerSize = dp(58);
                drawBitmap(
                        canvas, runner,
                        runnerX - runnerSize / 2f,
                        runnerY - runnerSize / 2f,
                        runnerSize, runnerSize, 1f
                );
                return;
            }

            // PHASE 3: layar navy, teks diketik bertahap, pelari terus berlari.
            canvas.drawColor(Color.rgb(11, 37, 69));

            float centerY = viewHeight * 0.50f;
            float textCenterX = viewWidth * 0.39f;
            float runnerCenterX = viewWidth * 0.79f;

            textPaint.setTextSize(dp(23));
            String loadingText = getLoadingText();
            Paint.FontMetrics metrics = textPaint.getFontMetrics();
            float textBaseline = centerY - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(loadingText, textCenterX, textBaseline, textPaint);

            // Delapan frame berulang membuat gerakan kaki dan tangan terlihat berlari.
            int frameIndex = ((int) ((animationTime - 1500f) / 90f)) % runnerFrames.length;
            Bitmap runner = runnerFrames[frameIndex];

            float bobX = (float) Math.sin((animationTime - 1500f) / 120f) * dp(2.5f);
            float bobY = (float) Math.sin((animationTime - 1500f) / 75f) * dp(2f);
            float runnerSize = dp(58);

            drawBitmap(
                    canvas, runner,
                    runnerCenterX - runnerSize / 2f + bobX,
                    centerY - runnerSize / 2f + bobY,
                    runnerSize, runnerSize, 1f
            );
        }
    }
}
