package com.example.pacu;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import com.example.pacu.databinding.ActivityOnboardingBinding;
import com.google.firebase.auth.FirebaseAuth;

public class OnboardingActivity extends AppCompatActivity {

    private static final int SLIDE_COUNT = 4;
    private ActivityOnboardingBinding binding;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Sudah login? Lewati slide, langsung ke aplikasi.
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        binding = ActivityOnboardingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.pager.setAdapter(new OnboardingAdapter(this));
        buildDots();
        selectDot(0);

        binding.pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override public void onPageSelected(int position) {
                selectDot(position);
                binding.btnNext.setText(position == SLIDE_COUNT - 1 ? "Mulai" : "Lanjut");
            }
        });

        binding.btnNext.setOnClickListener(v -> {
            int now = binding.pager.getCurrentItem();
            if (now < SLIDE_COUNT - 1) binding.pager.setCurrentItem(now + 1);
            else goToWelcome();
        });
        binding.tvSkip.setOnClickListener(v -> goToWelcome());
    }

    private void goToWelcome() {
        startActivity(new Intent(this, WelcomeActivity.class));
        finish();
    }

    private void buildDots() {
        for (int i = 0; i < SLIDE_COUNT; i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(8), dp(8));
            lp.setMargins(dp(4), 0, dp(4), 0);
            dot.setLayoutParams(lp);
            binding.dots.addView(dot);
        }
    }

    private void selectDot(int position) {
        for (int i = 0; i < binding.dots.getChildCount(); i++) {
            binding.dots.getChildAt(i).setBackgroundResource(
                    i == position ? R.drawable.dot_active : R.drawable.dot_inactive);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
