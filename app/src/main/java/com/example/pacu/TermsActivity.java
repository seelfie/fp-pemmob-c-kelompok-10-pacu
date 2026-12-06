package com.example.pacu;

import android.os.Bundle;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.pacu.databinding.ActivityTermsBinding;

public class TermsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityTermsBinding binding = ActivityTermsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());

        String[] titles = getResources().getStringArray(R.array.terms_titles);
        String[] bodies = getResources().getStringArray(R.array.terms_bodies);

        // Satu judul + satu paragraf per pasal
        for (int i = 0; i < titles.length; i++) {
            binding.content.addView(makeText(titles[i], 16, true, R.color.pacu_navy, i == 0 ? 0 : 20));
            binding.content.addView(makeText(bodies[i], 14, false, R.color.pacu_text_secondary, 6));
        }
    }

    private TextView makeText(String text, int sp, boolean bold, int colorRes, int topMarginDp) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(ContextCompat.getColor(this, colorRes));
        if (bold) tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setLineSpacing(0, 1.2f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(topMarginDp * getResources().getDisplayMetrics().density);
        tv.setLayoutParams(lp);
        return tv;
    }
}
