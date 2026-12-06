package com.example.pacu;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

/** Kerangka tab yang belum dikerjakan. */
public class PlaceholderFragment extends Fragment {

    public static PlaceholderFragment of(String title, String msg) {
        PlaceholderFragment f = new PlaceholderFragment();
        Bundle a = new Bundle();
        a.putString("title", title); a.putString("msg", msg);
        f.setArguments(a);
        return f;
    }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        TextView tv = new TextView(requireContext());
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(48, 48, 48, 48);
        tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.pacu_navy));
        tv.setTextSize(16);
        tv.setText(getArguments().getString("title") + "\n\n" + getArguments().getString("msg"));
        return tv;
    }
}
