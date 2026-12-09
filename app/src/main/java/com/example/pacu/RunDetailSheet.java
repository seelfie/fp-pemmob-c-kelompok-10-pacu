package com.example.pacu;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.example.pacu.databinding.SheetRunDetailBinding;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class RunDetailSheet {

    /** Dipanggil saat tombol "+ Foto" ditekan; host yang membuka pemilih foto. */
    public interface PhotoPicker { void pick(RunDetailSheet sheet); }

    private final Fragment host;
    private final RunEntity run;
    private final List<RunEntity> all;
    private final PhotoPicker picker;
    private final List<String> media = new ArrayList<>();
    private int selected = 0;

    private SheetRunDetailBinding b;
    private BottomSheetDialog dialog;

    public RunDetailSheet(Fragment host, RunEntity run, List<RunEntity> all, PhotoPicker picker) {
        this.host = host;
        this.run = run;
        this.all = all == null ? new ArrayList<>() : all;
        this.picker = picker;
        if (run.media != null) {
            for (String m : run.media.split("\\|")) if (!m.trim().isEmpty()) media.add(m.trim());
        }
    }

    /** Samakan gaya semua bottom sheet: latar transparan (supaya sudut bulat terlihat) + langsung terbuka penuh. */
    public static void styleSheet(BottomSheetDialog dlg) {
        dlg.setOnShowListener(d -> {
            View sheet = dlg.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                sheet.setBackgroundColor(Color.TRANSPARENT);
                BottomSheetBehavior<View> bh = BottomSheetBehavior.from(sheet);
                bh.setState(BottomSheetBehavior.STATE_EXPANDED);
                bh.setSkipCollapsed(true);
            }
        });
    }

    public void show() {
        Context ctx = host.requireContext();
        dialog = new BottomSheetDialog(ctx);
        b = SheetRunDetailBinding.inflate(LayoutInflater.from(ctx));
        dialog.setContentView(b.getRoot());
        styleSheet(dialog);

        b.tvTitle.setText(isBlank(run.title) ? "Lari" : run.title);
        b.tvSubtitle.setText(subtitle());
        b.tvAiScore.setText("AI Performance Score: " + score() + "/100");
        b.tvDetDistance.setText(Format.km(run.distanceKm()) + " km");
        b.tvDetDuration.setText(Format.clock(run.durationSec));
        b.tvDetPace.setText(Format.pace(run.paceSecPerKm()) + " /km");
        b.tvDetKcal.setText(Math.round(run.calories) + " kkal");

        b.routeDetail.setMapStyle(true);
        b.routeDetail.setFullWidth(true);
        b.routeDetail.setRoute(run.polyline);

        b.btnClose.setOnClickListener(v -> dialog.dismiss());
        b.tabPhoto.setOnClickListener(v -> selectTab(false));
        b.tabMap.setOnClickListener(v -> selectTab(true));
        b.btnAddPhoto.setOnClickListener(v -> { if (picker != null) picker.pick(this); });

        renderMedia();
        selectTab(false);
        dialog.show();
    }

    /** Dipanggil host setelah pengguna memilih foto/video baru. */
    public void addMedia(List<Uri> uris) {
        if (uris == null || uris.isEmpty() || b == null) return;
        Context ctx = host.requireContext();
        int firstNew = media.size();
        for (Uri u : uris) {
            try {
                ctx.getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) { }
            media.add(u.toString());
        }
        selected = firstNew;
        persist(ctx);
        renderMedia();
    }

    /** Simpan ke kolom `media` (dipisah "|") tanpa mengubah RunDao milik temanmu. */
    private void persist(Context ctx) {
        final String joined = TextUtils.join("|", media);
        run.media = joined;
        final long id = run.id;
        final AppDatabase db = AppDatabase.get(ctx);
        AppDatabase.io.execute(() -> {
            try {
                db.getOpenHelper().getWritableDatabase()
                        .execSQL("UPDATE runs SET media = ? WHERE id = ?", new Object[]{joined, id});
                db.getInvalidationTracker().refreshVersionsAsync();
            } catch (Exception ignored) { }
        });
    }

    /* ----------------------------- tampilan ----------------------------- */

    private void selectTab(boolean map) {
        b.panelPhoto.setVisibility(map ? View.GONE : View.VISIBLE);
        b.panelMap.setVisibility(map ? View.VISIBLE : View.GONE);
        styleTab(b.tabPhoto, b.tvTabPhoto, !map);
        styleTab(b.tabMap, b.tvTabMap, map);
    }

    private void styleTab(View tab, android.widget.TextView label, boolean on) {
        Context c = tab.getContext();
        tab.setBackgroundResource(on ? R.drawable.bg_tab_selected : 0);
        label.setTextColor(ContextCompat.getColor(c, on ? R.color.pacu_navy : R.color.pacu_muted));
        label.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void renderMedia() {
        Context ctx = b.getRoot().getContext();
        boolean has = !media.isEmpty();
        b.tvTabPhoto.setText("Foto Aktivitas (" + media.size() + ")");
        b.tvNoPhoto.setVisibility(has ? View.GONE : View.VISIBLE);
        b.ivMain.setVisibility(has ? View.VISIBLE : View.INVISIBLE);
        b.thumbScroll.setVisibility(has ? View.VISIBLE : View.GONE);
        if (!has) return;

        if (selected < 0 || selected >= media.size()) selected = 0;
        Glide.with(ctx).load(Uri.parse(media.get(selected))).centerCrop().into(b.ivMain);

        b.llThumbs.removeAllViews();
        for (int i = 0; i < media.size(); i++) {
            final int idx = i;
            MaterialCardView cv = new MaterialCardView(ctx);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44));
            lp.setMarginEnd(dp(ctx, 8));
            cv.setLayoutParams(lp);
            cv.setRadius(dp(ctx, 10));
            cv.setCardElevation(0);
            cv.setStrokeColor(ContextCompat.getColor(ctx, R.color.pacu_blue));
            cv.setStrokeWidth(i == selected ? dp(ctx, 2) : 0);

            ImageView iv = new ImageView(ctx);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cv.addView(iv, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            Glide.with(ctx).load(Uri.parse(media.get(i))).centerCrop().into(iv);

            cv.setOnClickListener(v -> { selected = idx; renderMedia(); });
            b.llThumbs.addView(cv);
        }
    }

    /* ------------------------------ data ------------------------------ */

    private String subtitle() {
        LocalDate d = RunStats.dateOf(run);
        LocalDate today = LocalDate.now();
        String day = d.equals(today) ? "Hari ini"
                : d.equals(today.minusDays(1)) ? "Kemarin"
                : d.format(DateTimeFormatter.ofPattern("d MMM yyyy", Format.ID));
        String time = Instant.ofEpochMilli(run.startTime).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("HH:mm z", Format.ID));
        StringBuilder sb = new StringBuilder(day).append(" • ").append(time);
        if (!isBlank(run.locationName)) sb.append(" • ").append(run.locationName.trim());
        return sb.toString();
    }

    private int score() {
        double km = 0; long sec = 0; int n = 0;
        for (RunEntity r : all) {
            if (r.id != run.id && r.distanceM > 0) { km += r.distanceKm(); sec += r.durationSec; n++; }
        }
        double distRatio = n > 0 && km > 0 ? run.distanceKm() / (km / n) : 1.0;
        double paceRatio = n > 0 && km > 0 && run.paceSecPerKm() > 0 ? (sec / km) / run.paceSecPerKm() : 1.0;
        double sc = 70 + 15 * clamp(distRatio - 1, -1, 1) + 15 * clamp(paceRatio - 1, -1, 1);
        return (int) Math.round(clamp(sc, 40, 100));
    }

    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
    private static boolean isBlank(@Nullable String s) { return s == null || s.trim().isEmpty(); }
    private static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density); }
}