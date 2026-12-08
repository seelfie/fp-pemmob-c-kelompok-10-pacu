package com.example.pacu;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

/** Layar pembuka PACU: logo bergeser naik dari bawah, lalu teks muncul fade-in (~2 detik). */
@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DURATION_MS = 2000L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean navigated = false;
    private ImageView ivLogo;
    private TextView tvAppName;
    private TextView tvTagline;

    private final Runnable proceedTask = this::proceedNext;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        ivLogo = findViewById(R.id.ivLaunchLogo);
        tvAppName = findViewById(R.id.tvAppName);
        tvTagline = findViewById(R.id.tvTagline);

        float dp = getResources().getDisplayMetrics().density;

        // Logo muncul dari bawah sambil digeser naik ke posisinya
        ivLogo.setAlpha(0f);
        ivLogo.setTranslationY(90f * dp);
        ivLogo.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(700L)
                .setInterpolator(new DecelerateInterpolator(2f))
                .start();

        // Tulisan PACU & tagline muncul dengan efek fade bersih
        tvAppName.setAlpha(0f);
        tvAppName.animate()
                .alpha(1f)
                .setStartDelay(350L)
                .setDuration(550L)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        tvTagline.setAlpha(0f);
        tvTagline.animate()
                .alpha(1f)
                .setStartDelay(550L)
                .setDuration(550L)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        handler.postDelayed(proceedTask, SPLASH_DURATION_MS);
    }

    private void proceedNext() {
        if (navigated || isFinishing() || isDestroyed()) return;
        navigated = true;

        Class<?> target = FirebaseAuth.getInstance().getCurrentUser() != null
                ? MainActivity.class
                : OnboardingActivity.class;
        startActivity(new Intent(this, target));
        applyFadeTransition();
        finish();
    }

    @SuppressWarnings("deprecation")
    private void applyFadeTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, android.R.anim.fade_in, android.R.anim.fade_out);
        } else {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(proceedTask);
        if (ivLogo != null) ivLogo.animate().cancel();
        if (tvAppName != null) tvAppName.animate().cancel();
        if (tvTagline != null) tvTagline.animate().cancel();
        super.onDestroy();
    }
}
