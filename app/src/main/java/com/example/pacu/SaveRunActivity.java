package com.example.pacu;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.pacu.databinding.ActivitySaveRunBinding;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.firebase.auth.FirebaseAuth;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class SaveRunActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final int[] TYPES = {GoogleMap.MAP_TYPE_NORMAL, GoogleMap.MAP_TYPE_SATELLITE,
            GoogleMap.MAP_TYPE_TERRAIN, GoogleMap.MAP_TYPE_HYBRID};
    static final String[] TYPE_NAMES = {"Normal", "Satelit", "Terrain", "Hybrid"};
    static final String[] TAGS = {"Lomba", "Olahraga", "Recovery", "Family time", "Running date", "Event"};
    static final String[] FEELINGS = {"Sangat berat", "Berat", "Biasa saja", "Enak", "Sangat enak"};

    private ActivitySaveRunBinding b;
    private GoogleMap map;
    private List<double[]> pts;
    private int mapIdx = 0;
    private String tag = null, feeling = null;
    private final List<String> media = new ArrayList<>();

    private final ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                for (Uri u : uris) {
                    try { getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
                    catch (Exception ignored) { }
                    media.add(u.toString());
                }
                b.tvMediaCount.setText(media.isEmpty() ? "" : media.size() + " dipilih");
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivitySaveRunBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        synchronized (RunTracker.points) { pts = new ArrayList<>(RunTracker.points); }
        if (pts.isEmpty()) { finish(); return; }

        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        b.etTitle.setText(hour < 10 ? "Lari Pagi" : hour < 15 ? "Lari Siang" : hour < 18 ? "Lari Sore" : "Lari Malam");

        ((SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map)).getMapAsync(this);

        b.btnBack.setOnClickListener(v -> askDiscard());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { askDiscard(); }
        });
        b.rowMedia.setOnClickListener(v -> picker.launch(new String[]{"image/*", "video/*"}));
        b.rowMapType.setOnClickListener(v -> Dialogs.choice(this, "Tipe Peta", TYPE_NAMES, i -> {
            mapIdx = i; b.tvMapType.setText(TYPE_NAMES[i]);
            if (map != null) map.setMapType(TYPES[i]);
        }));
        b.rowTag.setOnClickListener(v -> Dialogs.choice(this, "Tag Aktivitas", TAGS, i -> { tag = TAGS[i]; b.tvTag.setText(tag); }));
        b.rowFeeling.setOnClickListener(v -> Dialogs.choice(this, "Bagaimana rasanya aktivitas tersebut?", FEELINGS, i -> { feeling = FEELINGS[i]; b.tvFeeling.setText(feeling); }));
        b.btnSave.setOnClickListener(v -> save());
    }

    @Override
    public void onMapReady(GoogleMap gm) {
        map = gm;
        map.addPolyline(new PolylineOptions().addAll(GeoUtil.toLatLng(pts)).color(0xFFFCCA46).width(14));
        double[] s = pts.get(0), e = pts.get(pts.size() - 1);
        map.addMarker(new MarkerOptions().position(new LatLng(s[0], s[1])).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
        map.addMarker(new MarkerOptions().position(new LatLng(e[0], e[1])).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
        LatLngBounds.Builder lb = new LatLngBounds.Builder();
        for (double[] p : pts) lb.include(new LatLng(p[0], p[1]));
        map.setOnMapLoadedCallback(() -> map.moveCamera(CameraUpdateFactory.newLatLngBounds(lb.build(), 80)));
    }

    private void askDiscard() {
        Dialogs.confirm(this, "Buang aktivitas?", "Data lari ini tidak akan disimpan.", "Buang", () -> {
            RunTracker.reset(); RunTracker.route = null; finish();
        });
    }

    private void save() {
        String title = b.etTitle.getText().toString().trim();
        if (title.isEmpty()) { b.etTitle.setError("Judul wajib diisi"); return; }
        b.btnSave.setEnabled(false);

        RunEntity r = new RunEntity();
        r.userUid = FirebaseAuth.getInstance().getUid();
        r.title = title;
        r.tag = tag; r.feeling = feeling;
        r.note = b.etNote.getText().toString().trim();
        r.polyline = GeoUtil.encode(pts);
        r.media = String.join("|", media);
        r.mapType = mapIdx;
        r.distanceM = RunTracker.distM;
        r.durationSec = RunTracker.elapsedSec;
        r.calories = RunTracker.calories();
        r.steps = RunTracker.steps;
        r.startTime = RunTracker.startTime;
        double[] s = pts.get(0);

        AppDatabase.io.execute(() -> {
            r.locationName = GeoUtil.placeName(this, s[0], s[1]);
            AppDatabase.get(this).runDao().insert(r);
            runOnUiThread(() -> {
                RunTracker.reset(); RunTracker.route = null;
                Intent i = new Intent(this, MainActivity.class).putExtra("tab", "profile")
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
                finish();
            });
        });
    }
}
