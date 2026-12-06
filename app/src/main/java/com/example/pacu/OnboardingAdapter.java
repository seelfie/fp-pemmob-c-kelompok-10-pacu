package com.example.pacu;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

public class OnboardingAdapter extends RecyclerView.Adapter<OnboardingAdapter.SlideHolder> {

    private final String[] titles;
    private final String[] descs;
    // kartu contoh UI untuk tiap slide
    private final int[] mockLayouts = {
            R.layout.mock_stats, R.layout.mock_map, R.layout.mock_dashboard, R.layout.mock_history
    };

    public OnboardingAdapter(Context context) {
        titles = context.getResources().getStringArray(R.array.onb_titles);
        descs = context.getResources().getStringArray(R.array.onb_descs);
    }

    @NonNull @Override
    public SlideHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_onboarding, parent, false);
        return new SlideHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull SlideHolder h, int position) {
        h.tvTitle.setText(titles[position]);
        h.tvDesc.setText(descs[position]);
        h.tvChip.setVisibility(position == 0 ? View.VISIBLE : View.GONE);
        h.mockContainer.removeAllViews();
        LayoutInflater.from(h.itemView.getContext()).inflate(mockLayouts[position], h.mockContainer, true);
    }

    @Override public int getItemCount() { return titles.length; }

    static class SlideHolder extends RecyclerView.ViewHolder {
        final TextView tvTitle, tvDesc, tvChip;
        final FrameLayout mockContainer;

        SlideHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvDesc = itemView.findViewById(R.id.tvDesc);
            tvChip = itemView.findViewById(R.id.tvChip);
            mockContainer = itemView.findViewById(R.id.mockContainer);
        }
    }
}
