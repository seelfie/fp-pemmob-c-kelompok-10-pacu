package com.example.pacu;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

public class OnboardingAdapter extends RecyclerView.Adapter<OnboardingAdapter.SlideHolder> {

    private final int[] slideDrawables = {
            R.drawable.slide_1,
            R.drawable.slide_2,
            R.drawable.slide_3,
            R.drawable.slide_4
    };

    @NonNull
    @Override
    public SlideHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_onboarding, parent, false);
        return new SlideHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull SlideHolder h, int position) {
        h.ivSlide.setImageResource(slideDrawables[position]);
    }

    @Override
    public int getItemCount() {
        return slideDrawables.length;
    }

    static class SlideHolder extends RecyclerView.ViewHolder {
        final ImageView ivSlide;

        SlideHolder(@NonNull View itemView) {
            super(itemView);
            ivSlide = itemView.findViewById(R.id.ivSlide);
        }
    }
}
