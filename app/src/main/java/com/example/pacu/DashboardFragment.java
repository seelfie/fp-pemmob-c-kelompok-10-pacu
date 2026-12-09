package com.example.pacu;

import android.content.Context;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.example.pacu.R;
import com.example.pacu.databinding.FragmentDashboardBinding;
import com.example.pacu.databinding.ItemRecentRunBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.NumberFormat;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DashboardFragment extends Fragment {

    /** Diimplementasi oleh Activity host (navigasi antar tab). */
    public interface Listener {
        void onStartChallenge(int targetMinutes);
        void onStartRun();
        void onSeeAllStats();
        void onSeeAllActivities();
    }

    private static final String ARG_USERNAME = "username";
    private static final String ARG_PHOTO = "photo";

    public static DashboardFragment newInstance(String username, @Nullable String photoUrl) {
        DashboardFragment f = new DashboardFragment();
        Bundle b = new Bundle();
        b.putString(ARG_USERNAME, username);
        b.putString(ARG_PHOTO, photoUrl);
        f.setArguments(b);
        return f;
    }

    private FragmentDashboardBinding b;
    private Listener listener;
    private DailyChallenge challenge;
    private List<RunStats.RecordEvent> records = new ArrayList<>();

    @Override public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof Listener) listener = (Listener) context;
    }

    @Override public void onDetach() { super.onDetach(); listener = null; }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentDashboardBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Bundle args = getArguments();
        String username = args != null ? args.getString(ARG_USERNAME, "") : "";
        String photo = args != null ? args.getString(ARG_PHOTO) : null;
        b.tvUsername.setText(username);
        b.routeWeek.setMapStyle(true);
        bindAvatar(photo);

        b.tvStatsAll.setPaintFlags(b.tvStatsAll.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        b.tvActivitiesAll.setPaintFlags(b.tvActivitiesAll.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);

        b.btnBell.setOnClickListener(v -> showRecordsDialog());
        b.btnStartChallenge.setOnClickListener(v -> {
            if (challenge != null && listener != null) listener.onStartChallenge(challenge.targetMinutes);
        });
        b.btnEmptyStart.setOnClickListener(v -> { if (listener != null) listener.onStartRun(); });
        b.tvStatsAll.setOnClickListener(v -> { if (listener != null) listener.onSeeAllStats(); });
        b.tvActivitiesAll.setOnClickListener(v -> { if (listener != null) listener.onSeeAllActivities(); });

        DashboardViewModel vm = new ViewModelProvider(this).get(DashboardViewModel.class);
        vm.getState().observe(getViewLifecycleOwner(), this::render);
    }

    /** Foto profil, atau avatar default (ikon orang) kalau belum ada foto. */
    private void bindAvatar(@Nullable String photoUrl) {
        ImageView iv = b.ivAvatar;
        if (photoUrl == null || photoUrl.trim().isEmpty()) {
            iv.setPadding(0, 0, 0, 0);
            ImageViewCompat.setImageTintList(iv, null);
            iv.setImageResource(R.drawable.ic_avatar_default);
        } else {
            iv.setPadding(0, 0, 0, 0);
            ImageViewCompat.setImageTintList(iv, null);
            Glide.with(this).load(photoUrl).centerCrop().into(iv);
        }
    }

    private void render(DashboardViewModel.DashboardState s) {
        if (s == null || b == null) return;

        // header
        b.dotBell.setVisibility(s.records.isEmpty() ? View.GONE : View.VISIBLE);
        records = s.records;

        // daily challenge
        challenge = s.challenge;
        if (s.challenge == null) {
            b.tvChallengeTitle.setText("Menyiapkan tantangan...");
            b.tvChallengeDesc.setText("Tantangan harianmu sedang dibuat oleh AI.");
            b.chipTarget.setVisibility(View.GONE);
            b.btnStartChallenge.setEnabled(false);
        } else {
            b.tvChallengeTitle.setText(s.challenge.title);
            b.tvChallengeDesc.setText(s.challenge.description);
            b.tvTarget.setText("Target " + s.challenge.targetMinutes + " menit");
            b.chipTarget.setVisibility(View.VISIBLE);
            b.btnStartChallenge.setEnabled(true);
        }

        // today stats
        NumberFormat nf = NumberFormat.getInstance(Format.ID);
        b.tvKm.setText(Format.km(s.today.km) + " km");
        b.tvSteps.setText(nf.format(s.today.steps) + " langkah");
        b.sparkKm.setValues(s.weekKm);
        b.tvKcal.setText(s.today.kcal + " kkal");
        b.barsKcal.setValues(s.weekKcal);
        b.tvPace.setText(Format.pace(s.today.avgPaceSec));
        b.sparkPace.setValues(nonZero(s.weekPace));
        b.tvTodayEmpty.setVisibility(s.loaded && s.today.isEmpty() ? View.VISIBLE : View.GONE);

        // recent activities
        boolean empty = s.loaded && s.recent.isEmpty();
        b.emptyRecent.setVisibility(empty ? View.VISIBLE : View.GONE);
        b.recentContainer.setVisibility(!empty && !s.recent.isEmpty() ? View.VISIBLE : View.GONE);
        b.tvWeekSub.setText(s.week.count + " aktivitas • " + Format.km(s.week.km) + " km");
        b.routeWeek.setRoute(s.recent.isEmpty() ? null : s.recent.get(0).polyline);
        b.llRecentRows.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (RunEntity r : s.recent) {
            ItemRecentRunBinding row = ItemRecentRunBinding.inflate(inflater, b.llRecentRows, false);
            LocalTime t = RunStats.timeOf(r);
            String day = RunStats.dateOf(r).getDayOfWeek().getDisplayName(TextStyle.FULL, Format.ID);
            row.tvTitle.setText(r.title == null || r.title.trim().isEmpty() ? "Lari" : r.title);
            row.tvWhen.setText(day + " • " + String.format(Locale.US, "%02d.%02d", t.getHour(), t.getMinute()));
            row.tvKmRow.setText(Format.km(r.distanceKm()) + " km");
            row.tvDur.setText(Format.clock(r.durationSec));
            row.routeThumb.setRoute(r.polyline);
            b.llRecentRows.addView(row.getRoot());
        }
    }

    private double[] nonZero(double[] v) {
        List<Double> l = new ArrayList<>();
        for (double d : v) if (d > 0) l.add(d);
        double[] out = new double[l.size()];
        for (int i = 0; i < out.length; i++) out[i] = l.get(i);
        return out;
    }

    private void showRecordsDialog() {
        String msg;
        if (records.isEmpty()) {
            msg = "Belum ada rekor baru. Terus lari untuk memecahkan rekormu!";
        } else {
            StringBuilder sb = new StringBuilder();
            for (RunStats.RecordEvent e : records) sb.append("• ").append(recordMessage(e)).append("\n");
            msg = sb.toString().trim();
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Notifikasi Rekor")
                .setMessage(msg)
                .setPositiveButton("Tutup", null)
                .show();
    }

    private String recordMessage(RunStats.RecordEvent e) {
        String periode;
        switch (e.period) {
            case WEEK: periode = "minggu ini"; break;
            case MONTH: periode = "bulan ini"; break;
            default: periode = "sepanjang masa";
        }
        return e.type == RunStats.RecordType.LONGEST
                ? "Rekor jarak terjauh " + periode + ": " + Format.km(e.run.distanceKm()) + " km"
                : "Rekor pace tercepat " + periode + ": " + Format.pace(e.run.paceSecPerKm()) + " /km";
    }

    @Override public void onDestroyView() { super.onDestroyView(); b = null; }
}