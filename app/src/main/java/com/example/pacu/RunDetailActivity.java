package com.example.pacu;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.pacu.databinding.ActivityRunDetailBinding;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.List;
import java.util.Locale;

public class RunDetailActivity extends AppCompatActivity {

    private static final int[] TYPES = {GoogleMap.MAP_TYPE_NORMAL, GoogleMap.MAP_TYPE_SATELLITE,
            GoogleMap.MAP_TYPE_TERRAIN, GoogleMap.MAP_TYPE_HYBRID};
    private ActivityRunDetailBinding b;
    private RunEntity run;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityRunDetailBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        b.btnBack.setOnClickListener(v -> finish());

        String uid = FirebaseAuth.getInstance().getUid();
        MediaUtil.loadAvatar(b.ivAvatar, uid);
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(d -> b.tvUser.setText(d.getString("username")));

        long id = getIntent().getLongExtra("id", -1);
        AppDatabase.io.execute(() -> {
            RunEntity r = AppDatabase.get(this).runDao().getById(id);
            runOnUiThread(() -> { if (r == null) finish(); else { run = r; bind(); } });
        });
    }

    private void bind() {
        b.tvLocation.setText(DateFormat.format("d MMM yyyy, HH:mm", run.startTime) + " • " + run.locationName);
        b.tvTitle.setText(run.title);
        b.tvDist.setText(Fmt.km(run.distanceM) + " km");
        b.tvDur.setText(Fmt.dur(run.durationSec));
        b.tvCal.setText(Math.round(run.calories) + " kkal");
        b.tvPace.setText(Fmt.pace(run.paceSecPerKm()) + "/km");
        b.btnShare.setOnClickListener(v -> {
            String text = String.format(Locale.US, "%s: %s km dalam %s (pace %s/km) - dicatat dengan PACU",
                    run.title, Fmt.km(run.distanceM), Fmt.dur(run.durationSec), Fmt.pace(run.paceSecPerKm()));
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, text), "Bagikan aktivitas"));
        });

        List<double[]> pts = GeoUtil.decode(run.polyline);
        ((SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map)).getMapAsync(gm -> {
            gm.setMapType(TYPES[Math.min(run.mapType, 3)]);
            if (pts.size() < 2) return;
            gm.addPolyline(new PolylineOptions().addAll(GeoUtil.toLatLng(pts)).color(0xFFFCCA46).width(14));
            double[] s = pts.get(0), e = pts.get(pts.size() - 1);
            gm.addMarker(new MarkerOptions().position(new LatLng(s[0], s[1])).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
            gm.addMarker(new MarkerOptions().position(new LatLng(e[0], e[1])).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
            LatLngBounds.Builder lb = new LatLngBounds.Builder();
            for (double[] p : pts) lb.include(new LatLng(p[0], p[1]));
            gm.setPadding(0, 0, 0, (int) (320 * getResources().getDisplayMetrics().density));
            gm.setOnMapLoadedCallback(() -> gm.moveCamera(CameraUpdateFactory.newLatLngBounds(lb.build(), 80)));
        });
    }
}
