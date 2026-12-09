package com.example.pacu;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.pacu.databinding.ActivityRunBinding;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.CameraPosition;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

public class RunActivity extends AppCompatActivity implements OnMapReadyCallback, SensorEventListener {

    private static final int[] TYPES = {GoogleMap.MAP_TYPE_NORMAL, GoogleMap.MAP_TYPE_SATELLITE,
            GoogleMap.MAP_TYPE_TERRAIN, GoogleMap.MAP_TYPE_HYBRID};
    private static final String[] TYPE_NAMES = {"Normal", "Satelit", "Terrain", "Hybrid"};

    private ActivityRunBinding b;
    private GoogleMap map;
    private Polyline trace;
    private List<double[]> route;
    private double weight = 60;
    private boolean runUi, locked, autoLocked, isNear, doneShown, follow = true;
    private int mapIdx = 0;
    private long lastGeo = 0;
    private SensorManager sm;
    private Sensor prox;

    private final ActivityResultLauncher<String[]> permLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), r -> {
                if (hasLoc()) enableLocation();
                else Snackbar.make(b.getRoot(), "Izin lokasi dibutuhkan untuk berlari", Snackbar.LENGTH_LONG).show();
            });

    private final ActivityResultLauncher<String> stepPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) Toast.makeText(this, "Izin langkah ditolak; memakai akselerometer", Toast.LENGTH_SHORT).show();
                if (hasLoc() && !runUi && !isFinishing()) startCountdown();
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityRunBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        weight = getIntent().getDoubleExtra("weight", 60);
        String enc = getIntent().getStringExtra("route");
        runUi = RunTracker.running;
        route = runUi ? RunTracker.route : (enc == null ? null : GeoUtil.decodeGooglePolyline(enc));

        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sm != null) prox = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY);

        ((SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map)).getMapAsync(this);
        if (!hasLoc()) permLauncher.launch(permissions());

        b.btnStart.setOnClickListener(v -> {
            if (!hasLoc()) { permLauncher.launch(permissions()); return; }
            if (Build.VERSION.SDK_INT >= 29 && sm != null
                    && sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION)
                    != PackageManager.PERMISSION_GRANTED) {
                stepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION);
                return;
            }
            startCountdown();
        });
        b.btnLayers.setOnClickListener(v -> {
            mapIdx = (mapIdx + 1) % TYPES.length;
            if (map != null) map.setMapType(TYPES[mapIdx]);
            Toast.makeText(this, "Peta: " + TYPE_NAMES[mapIdx], Toast.LENGTH_SHORT).show();
        });
        b.btn3d.setOnClickListener(v -> {
            if (map == null) return;
            CameraPosition cp = map.getCameraPosition();
            map.animateCamera(CameraUpdateFactory.newCameraPosition(
                    new CameraPosition.Builder(cp).tilt(cp.tilt > 0 ? 0 : 60).build()));
        });
        b.btnMyLoc.setOnClickListener(v -> { follow = true; recenter(); });

        b.btnPause.setOnClickListener(v -> sendToService(RunTracker.paused ? RunService.ACTION_RESUME : RunService.ACTION_PAUSE));
        b.btnFinish.setOnClickListener(v -> Dialogs.confirm(this, R.drawable.ic_flag, "Selesaikan lari?",
                "Setelah ini kamu bisa mengisi detail aktivitas sebelum menyimpan.", "Selesai", false, this::finishRun));
        b.btnLock.setOnClickListener(v -> setLocked(true, false));
        b.lockOverlay.setOnClickListener(v -> { /* tahan layar untuk membuka kunci */ });
        b.lockOverlay.setOnLongClickListener(v -> { setLocked(false, false); return true; });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (locked) return;
                if (runUi) Toast.makeText(RunActivity.this, "Tekan Finish untuk mengakhiri lari", Toast.LENGTH_SHORT).show();
                else finish();
            }
        });

        RunTracker.tick.observe(this, t -> render());
        showRunUi(runUi);
    }

    private String[] permissions() {
        return Build.VERSION.SDK_INT >= 33
                ? new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS}
                : new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION};
    }

    private boolean hasLoc() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    // ---------- Peta ----------
    @Override
    public void onMapReady(GoogleMap gm) {
        map = gm;
        map.getUiSettings().setZoomControlsEnabled(false);
        map.getUiSettings().setAllGesturesEnabled(!locked);
        map.setOnCameraMoveStartedListener(reason -> {
            if (reason == GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE) follow = false;
        });
        if (hasLoc()) enableLocation();

        if (route != null && route.size() > 1) {
            map.addPolyline(new PolylineOptions().addAll(GeoUtil.toLatLng(route)).color(0xFF13315C).width(12));
            double[] s = route.get(0), e = route.get(route.size() - 1);
            map.addMarker(new MarkerOptions().position(new LatLng(s[0], s[1])).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
            map.addMarker(new MarkerOptions().position(new LatLng(e[0], e[1])).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
            LatLngBounds.Builder lb = new LatLngBounds.Builder();
            for (double[] p : route) lb.include(new LatLng(p[0], p[1]));
            map.setOnMapLoadedCallback(() -> map.moveCamera(CameraUpdateFactory.newLatLngBounds(lb.build(), 150)));
        }
        trace = map.addPolyline(new PolylineOptions().color(0xFFFCCA46).width(14).zIndex(2));
        if (RunTracker.running) render();
    }

    @SuppressLint("MissingPermission")
    private void enableLocation() {
        if (map == null || !hasLoc()) return;
        map.setMyLocationEnabled(true);
        map.getUiSettings().setMyLocationButtonEnabled(false);
        LocationServices.getFusedLocationProviderClient(this)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(l -> {
                    if (l == null) return;
                    if (route == null) map.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(l.getLatitude(), l.getLongitude()), 17));
                    updateLabel(l.getLatitude(), l.getLongitude());
                });
    }

    private void recenter() {
        if (map != null && !Double.isNaN(RunTracker.lat))
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(RunTracker.lat, RunTracker.lng), 17));
        else enableLocation();
    }

    private void updateLabel(double lat, double lng) {
        long now = System.currentTimeMillis();
        if (now - lastGeo < 20000) return;
        lastGeo = now;
        new Thread(() -> {
            String name = GeoUtil.placeName(this, lat, lng);
            runOnUiThread(() -> b.tvLocation.setText(name));
        }).start();
    }

    // ---------- Alur lari ----------
    private void startCountdown() {
        b.btnStart.setEnabled(false);
        b.countdown.setVisibility(View.VISIBLE);
        new CountDownTimer(3000, 1000) {
            @Override public void onTick(long ms) { b.tvCountdown.setText(String.valueOf(ms / 1000 + 1)); }
            @Override public void onFinish() { b.countdown.setVisibility(View.GONE); beginRun(); }
        }.start();
    }

    private void beginRun() {
        RunTracker.reset();
        RunTracker.weightKg = weight;
        RunTracker.route = route;
        Intent i = new Intent(this, RunService.class).setAction(RunService.ACTION_START);
        ContextCompat.startForegroundService(this, i);
        runUi = true;
        follow = true;
        showRunUi(true);
        if (isNear && !locked) setLocked(true, true);
    }

    private void showRunUi(boolean running) {
        b.btnStart.setVisibility(running ? View.GONE : View.VISIBLE);
        b.btnStart.setEnabled(!locked);
        b.panelWrap.setVisibility(running ? View.VISIBLE : View.GONE);
        if (running && isNear && !locked) setLocked(true, true);
    }

    private void sendToService(String action) {
        startService(new Intent(this, RunService.class).setAction(action));
    }

    private void finishRun() {
        sendToService(RunService.ACTION_STOP);
        RunTracker.running = false;
        if (RunTracker.distM < 20) {
            Toast.makeText(this, "Lari terlalu pendek, tidak disimpan", Toast.LENGTH_LONG).show();
            RunTracker.reset();
            finish();
            return;
        }
        startActivity(new Intent(this, SaveRunActivity.class));
        finish();
    }

    private void render() {
        if (!runUi) return;
        b.tvDuration.setText(Fmt.dur(RunTracker.elapsedSec));
        b.tvDist.setText(Fmt.km(RunTracker.distM));
        b.tvCal.setText(String.valueOf(Math.round(RunTracker.calories())));
        b.tvPace.setText(Fmt.pace(RunTracker.paceSecPerKm()));
        b.ivPause.setImageResource(RunTracker.paused ? R.drawable.ic_play : R.drawable.ic_pause);
        b.tvPauseLabel.setText(RunTracker.paused ? "Lanjut" : "Pause");

        if (map != null && trace != null) {
            List<double[]> copy;
            synchronized (RunTracker.points) { copy = new ArrayList<>(RunTracker.points); }
            trace.setPoints(GeoUtil.toLatLng(copy));
            if (follow && !Double.isNaN(RunTracker.lat))
                map.animateCamera(CameraUpdateFactory.newLatLng(new LatLng(RunTracker.lat, RunTracker.lng)));
        }
        if (!Double.isNaN(RunTracker.lat)) updateLabel(RunTracker.lat, RunTracker.lng);
        if (RunTracker.routeDone && !doneShown) {
            doneShown = true;
            Snackbar.make(b.getRoot(), "Kamu sudah menyelesaikan rute! Lari tetap jalan, tekan Finish jika sudah selesai.", Snackbar.LENGTH_INDEFINITE)
                    .setAction("OK", v -> { }).show();
        }
    }

    // ---------- Lock mode ----------
    private void setLocked(boolean lock, boolean auto) {
        locked = lock;
        autoLocked = lock && auto;
        b.lockOverlay.setVisibility(lock ? View.VISIBLE : View.GONE);
        b.tvLockTitle.setText(autoLocked ? "Mode Kantong Aktif" : "Layar Terkunci");
        b.tvLockDesc.setText(autoLocked
                ? "Keluarkan HP dari kantong atau tahan layar ini untuk membuka"
                : "Tahan layar ini untuk membuka kunci");

        boolean enabled = !lock;
        b.btnPause.setEnabled(enabled);
        b.btnFinish.setEnabled(enabled);
        b.btnLock.setEnabled(enabled);
        b.btnLayers.setEnabled(enabled);
        b.btn3d.setEnabled(enabled);
        b.btnMyLoc.setEnabled(enabled);
        b.btnStart.setEnabled(enabled);
        if (map != null) map.getUiSettings().setAllGesturesEnabled(enabled);
    }

    /** Sensor proximity: HP masuk kantong -> lock otomatis; keluar kantong -> buka (hanya kalau lock-nya otomatis). */
    @Override public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() != Sensor.TYPE_PROXIMITY) return;
        float maxRange = prox != null ? prox.getMaximumRange() : 5f;
        float threshold = maxRange > 0f ? Math.min(5f, maxRange) : 1f;
        isNear = e.values[0] == 0f || e.values[0] < threshold;
        if (isNear && runUi && !locked) setLocked(true, true);
        else if (!isNear && locked && autoLocked) setLocked(false, false);
    }
    @Override public void onAccuracyChanged(Sensor s, int a) { }

    @Override protected void onResume() {
        super.onResume();
        if (sm != null && prox != null) sm.registerListener(this, prox, SensorManager.SENSOR_DELAY_UI);
    }

    @Override protected void onPause() {
        super.onPause();
        if (sm != null) sm.unregisterListener(this);
    }
}
