package com.example.pacu;

import android.content.Context;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.example.pacu.databinding.FragmentDashboardBinding;
import com.example.pacu.databinding.ItemRecentRunBinding;
import com.example.pacu.databinding.SheetStatDetailBinding;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.NumberFormat;
import java.time.LocalDate;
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
        /** Foto profil ditekan. Default: buka tab Profil (sama dengan onSeeAllActivities). */
        default void onOpenProfile() { onSeeAllActivities(); }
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
    private DashboardViewModel.DashboardState lastState;
    private RunDetailSheet pendingSheet;

    /** Pemilih foto/video untuk tombol "+ Foto" di modal detail aktivitas. */
    private final ActivityResultLauncher<String[]> pickMedia = registerForActivityResult(
            new ActivityResultContracts.OpenMultipleDocuments(),
            uris -> { if (pendingSheet != null && uris != null) pendingSheet.addMedia(uris); });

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

        b.ivAvatar.setOnClickListener(v -> { if (listener != null) listener.onOpenProfile(); });
        b.btnBell.setOnClickListener(v -> showRecordsDialog());
        b.btnStartChallenge.setOnClickListener(v -> {
            if (challenge != null && listener != null) listener.onStartChallenge(challenge.targetMinutes);
        });
        b.btnEmptyStart.setOnClickListener(v -> { if (listener != null) listener.onStartRun(); });
        b.tvStatsAll.setOnClickListener(v -> { if (listener != null) listener.onSeeAllStats(); });
        b.tvActivitiesAll.setOnClickListener(v -> { if (listener != null) listener.onSeeAllActivities(); });

        b.cardDistance.setOnClickListener(v -> showStatSheet(0));
        b.cardKcal.setOnClickListener(v -> showStatSheet(1));
        b.cardPace.setOnClickListener(v -> showStatSheet(2));
        b.cardWeek.setOnClickListener(v -> { if (listener != null) listener.onSeeAllActivities(); });

        DashboardViewModel vm = new ViewModelProvider(this).get(DashboardViewModel.class);
        vm.getState().observe(getViewLifecycleOwner(), this::render);
    }

    /** Foto profil, atau avatar default kalau belum ada foto. */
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
        lastState = s;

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
            row.getRoot().setOnClickListener(v -> openRunDetail(r));
            b.llRecentRows.addView(row.getRoot());
        }
    }

    /* ------------------------ modal detail aktivitas ------------------------ */

    private void openRunDetail(RunEntity r) {
        List<RunEntity> all = lastState != null ? lastState.all : new ArrayList<RunEntity>();
        RunDetailSheet sheet = new RunDetailSheet(this, r, all, sh -> {
            pendingSheet = sh;
            pickMedia.launch(new String[]{"image/*", "video/*"});
        });
        sheet.show();
    }

    /* -------------------------- modal detail statistik -------------------------- */

    private void showStatSheet(int type) {
        if (lastState == null) return;
        DashboardViewModel.DashboardState s = lastState;
        NumberFormat nf = NumberFormat.getInstance(Format.ID);

        String title, value, caption, l1, v1, l2, v2;
        double[] bars;
        if (type == 0) {
            title = "Jarak & Steps";
            value = Format.km(s.today.km) + " km";
            caption = nf.format(s.today.steps) + " langkah hari ini";
            bars = s.weekKm;
            double total = sum(s.weekKm);
            l1 = "TOTAL 7 HARI"; v1 = Format.km(total) + " km";
            l2 = "RATA-RATA / HARI"; v2 = Format.km(total / 7.0) + " km";
        } else if (type == 1) {
            title = "Kalori";
            value = s.today.kcal + " kkal";
            caption = "dibakar hari ini";
            bars = s.weekKcal;
            double total = sum(s.weekKcal);
            l1 = "TOTAL 7 HARI"; v1 = Math.round(total) + " kkal";
            l2 = "RATA-RATA / HARI"; v2 = Math.round(total / 7.0) + " kkal";
        } else {
            title = "Average Pace";
            value = Format.pace(s.today.avgPaceSec) + " /km";
            caption = "rata-rata hari ini (grafik: kecepatan)";
            bars = new double[7];
            double best = 0, sumPace = 0;
            int cnt = 0;
            for (int i = 0; i < 7; i++) {
                double p = s.weekPace[i];
                if (p > 0) {
                    bars[i] = 3600.0 / p;
                    sumPace += p;
                    cnt++;
                    if (best == 0 || p < best) best = p;
                }
            }
            l1 = "TERCEPAT 7 HARI"; v1 = best > 0 ? Format.pace(best) + " /km" : "--";
            l2 = "RATA-RATA 7 HARI"; v2 = cnt > 0 ? Format.pace(sumPace / cnt) + " /km" : "--";
        }

        Context ctx = requireContext();
        BottomSheetDialog dlg = new BottomSheetDialog(ctx);
        SheetStatDetailBinding sb = SheetStatDetailBinding.inflate(LayoutInflater.from(ctx));
        dlg.setContentView(sb.getRoot());
        RunDetailSheet.styleSheet(dlg);

        sb.tvStatTitle.setText(title);
        sb.tvStatValue.setText(value);
        sb.tvStatCaption.setText(caption);
        sb.tvTile1Label.setText(l1);
        sb.tvTile1Value.setText(v1);
        sb.tvTile2Label.setText(l2);
        sb.tvTile2Value.setText(v2);
        sb.miniBars.setValues(bars);

        sb.llDays.removeAllViews();
        for (int i = 0; i < 7; i++) {
            TextView tv = new TextView(ctx);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(10);
            tv.setTextColor(ContextCompat.getColor(ctx, R.color.pacu_muted));
            tv.setText(LocalDate.now().minusDays(6 - i).getDayOfWeek().getDisplayName(TextStyle.SHORT, Format.ID));
            sb.llDays.addView(tv);
        }

        sb.btnStatClose.setOnClickListener(v -> dlg.dismiss());
        sb.btnStatProgress.setOnClickListener(v -> {
            dlg.dismiss();
            if (listener != null) listener.onSeeAllStats();
        });
        dlg.show();
    }

    private static double sum(double[] a) {
        double t = 0;
        for (double v : a) t += v;
        return t;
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