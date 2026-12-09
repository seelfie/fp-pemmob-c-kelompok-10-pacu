package com.example.pacu;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;
import androidx.core.content.ContextCompat;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.ServiceCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.Granularity;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

/** Foreground Service: GPS (dengan filter Kalman anti-drift) + penghitung langkah. */
public class RunService extends Service implements SensorEventListener {

    public static final String ACTION_START = "pacu.start", ACTION_PAUSE = "pacu.pause",
            ACTION_RESUME = "pacu.resume", ACTION_STOP = "pacu.stop";
    private static final String CHANNEL = "pacu_run";

    private FusedLocationProviderClient fused;
    private LocationCallback callback;
    private SensorManager sm;
    private PowerManager.WakeLock wakeLock;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final KalmanFilter kalman = new KalmanFilter(2.8f);
    private double lastLat = Double.NaN, lastLng = Double.NaN;
    private long lastLocTime, lastStepMs, lastMotionMs, lastGyroNs;
    private boolean nativeSteps;
    private long counterBaseline = -1;
    private float rotationRate;
    private boolean gyroAvailable;

    private boolean canReadSteps() {
        return Build.VERSION.SDK_INT < 29 || ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED;
    }

    private final Runnable timer = new Runnable() {
        @Override public void run() {
            if (!RunTracker.running) return;
            if (!RunTracker.paused) RunTracker.elapsedSec++;
            RunTracker.notifyTick();
            handler.postDelayed(this, 1000);
        }
    };

    @Nullable @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_STOP : intent.getAction();
        if (ACTION_START.equals(action)) startRun();
        else if (ACTION_PAUSE.equals(action)) {
            RunTracker.paused = true;
            counterBaseline = -1;
            lastStepMs = lastMotionMs = 0;
            lastLat = Double.NaN;
            kalman.reset();
            RunTracker.notifyTick();
        } else if (ACTION_RESUME.equals(action)) {
            RunTracker.paused = false;
            counterBaseline = -1;
            lastStepMs = lastMotionMs = 0;
            lastLat = Double.NaN;
            kalman.reset();
            RunTracker.notifyTick();
        } else stopRun();
        return START_NOT_STICKY;
    }

    private void startRun() {
        if (RunTracker.running) return;
        createChannel();
        int serviceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION;
        if (Build.VERSION.SDK_INT >= 34 && canReadSteps()) {
            serviceType |= ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH;
        }
        ServiceCompat.startForeground(this, 1, buildNotification(), serviceType);

        RunTracker.running = true;
        RunTracker.paused = false;
        RunTracker.startTime = System.currentTimeMillis();
        lastLat = Double.NaN;
        kalman.reset();

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pacu:run");
        wakeLock.acquire(4 * 60 * 60 * 1000L);

        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        nativeSteps = false;
        gyroAvailable = false;
        counterBaseline = -1;
        lastStepMs = lastMotionMs = lastGyroNs = 0;
        rotationRate = 0;
        if (sm != null) {
            Sensor acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (acc != null) sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME);
            Sensor gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
            if (gyro != null) gyroAvailable = sm.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME);
            Sensor step = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
            if (step != null && canReadSteps()) {
                try { nativeSteps = sm.registerListener(this, step, SensorManager.SENSOR_DELAY_NORMAL); }
                catch (SecurityException ignored) { nativeSteps = false; }
            }
        }
        Log.i("PACU_Sensors", "Step source: " + (nativeSteps ? "TYPE_STEP_COUNTER" : "accelerometer fallback")
                + "; Gyroscope active: " + gyroAvailable);

        fused = LocationServices.getFusedLocationProviderClient(this);
        callback = new LocationCallback() {
            @Override public void onLocationResult(LocationResult result) {
                for (Location l : result.getLocations()) onLocation(l);
            }
        };
        LocationRequest req = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500)
                .setMinUpdateIntervalMillis(1000)
                .setMinUpdateDistanceMeters(1.5f)
                .setGranularity(Granularity.GRANULARITY_FINE)
                .build();
        try { fused.requestLocationUpdates(req, callback, Looper.getMainLooper()); }
        catch (SecurityException e) { stopRun(); return; }

        handler.removeCallbacks(timer);
        handler.postDelayed(timer, 1000);
    }

    private void onLocation(Location l) {
        if (!RunTracker.running || RunTracker.paused) return;
        float acc = l.hasAccuracy() ? l.getAccuracy() : 25f;
        float maxAcc = Double.isNaN(lastLat) ? 22f : 16f;
        if (acc > maxAcc) return; // tolak fix GPS yang terlalu meleset

        // Jika GPS melaporkan diam dan tidak ada langkah terdeteksi saat akurasi sedang, tahan drift
        long now = SystemClock.elapsedRealtime();
        boolean recentStep = (lastStepMs > 0 && now - lastStepMs < 3500)
                || (lastMotionMs > 0 && now - lastMotionMs < 3500);
        if (!Double.isNaN(lastLat) && l.hasSpeed() && l.getSpeed() < 0.45f && !recentStep && acc > 6f) {
            return;
        }

        double[] filtered = kalman.process(l.getLatitude(), l.getLongitude(), Math.max(acc, 2.5f), l.getTime());
        double fLat = filtered[0], fLng = filtered[1];
        RunTracker.lat = fLat;
        RunTracker.lng = fLng;

        if (!Double.isNaN(lastLat)) {
            double d = GeoUtil.dist(lastLat, lastLng, fLat, fLng);
            double dt = Math.max((l.getTime() - lastLocTime) / 1000.0, 1.0);
            double minMove = Math.max(3.0, Math.min(8.0, acc * 0.45));
            double speed = d / dt;
            if (d >= minMove && speed <= 9.5) { // maks ~34 km/jam (lari manusia)
                RunTracker.distM += d;
                RunTracker.points.add(new double[]{fLat, fLng});
                lastLat = fLat;
                lastLng = fLng;
                lastLocTime = l.getTime();
            }
        } else {
            RunTracker.points.add(new double[]{fLat, fLng});
            lastLat = fLat;
            lastLng = fLng;
            lastLocTime = l.getTime();
        }
        checkRouteDone(fLat, fLng);
        RunTracker.notifyTick();
    }

    private void checkRouteDone(double lat, double lng) {
        java.util.List<double[]> route = RunTracker.route;
        if (route == null || route.size() < 2 || RunTracker.routeDone) return;
        double[] end = route.get(route.size() - 1);
        if (GeoUtil.dist(lat, lng, end[0], end[1]) < 30) {
            RunTracker.routeDone = true;
            Notification n = new NotificationCompat.Builder(this, CHANNEL)
                    .setSmallIcon(R.drawable.ic_flag).setContentTitle("Rute selesai!")
                    .setContentText("Kamu sudah sampai di tujuan. Lari tetap direkam sampai kamu tekan Finish.")
                    .setAutoCancel(true).build();
            try { NotificationManagerCompat.from(this).notify(2, n); } catch (SecurityException ignored) { }
        }
    }

    /** Native counter is primary; accelerometer + gyro provide motion evidence and fallback. */
    @Override public void onSensorChanged(SensorEvent e) {
        if (!RunTracker.running) return;
        int type = e.sensor.getType();
        long now = SystemClock.elapsedRealtime();
        if (type == Sensor.TYPE_STEP_COUNTER) {
            long current = (long) e.values[0];
            if (RunTracker.paused) { counterBaseline = -1; return; }
            if (counterBaseline >= 0 && current >= counterBaseline) {
                long delta = current - counterBaseline;
                if (delta > 0) {
                    RunTracker.steps += (int) Math.min(delta, Integer.MAX_VALUE - (long) RunTracker.steps);
                    lastStepMs = now;
                    RunTracker.notifyTick();
                }
            }
            counterBaseline = current;
            return;
        }
        if (RunTracker.paused || e.values.length < 3) return;
        float mag = (float) Math.sqrt(e.values[0] * e.values[0]
                + e.values[1] * e.values[1] + e.values[2] * e.values[2]);
        if (type == Sensor.TYPE_GYROSCOPE) {
            rotationRate = mag;
            lastGyroNs = e.timestamp;
            return;
        }
        if (type != Sensor.TYPE_ACCELEROMETER) return;
        float dyn = Math.abs(mag - SensorManager.GRAVITY_EARTH);
        // Heuristic: very fast phone rotation can cause false acceleration peaks.
        boolean gyroFresh = gyroAvailable && lastGyroNs > 0
                && Math.abs(e.timestamp - lastGyroNs) < 250_000_000L;
        boolean excessiveRotation = gyroFresh && rotationRate > 6.0f;
        if (dyn > 3.0f && !excessiveRotation && now - lastMotionMs > 300) {
            lastMotionMs = now;
            if (!nativeSteps) {
                RunTracker.steps++;
                lastStepMs = now;
            }
        }
    }
    @Override public void onAccuracyChanged(Sensor s, int a) { }

    private void stopRun() {
        RunTracker.running = false;
        handler.removeCallbacks(timer);
        if (fused != null && callback != null) fused.removeLocationUpdates(callback);
        if (sm != null) sm.unregisterListener(this);
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void createChannel() {
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Perekaman lari", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, RunActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_run)
                .setContentTitle("PACU sedang merekam")
                .setContentText("Aktivitas larimu sedang direkam")
                .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(pi).build();
    }

    @Override public void onDestroy() { super.onDestroy(); if (RunTracker.running) stopRun(); }

    /** Filter Kalman 2D sederhana untuk menghaluskan jitter GPS. */
    private static class KalmanFilter {
        private final float q;
        private double lat, lng;
        private float variance = -1f;
        private long timeMs;

        KalmanFilter(float qMetersPerSec) { this.q = qMetersPerSec; }

        void reset() { variance = -1f; }

        double[] process(double newLat, double newLng, float accuracy, long newTimeMs) {
            if (variance < 0f) {
                lat = newLat;
                lng = newLng;
                variance = accuracy * accuracy;
                timeMs = newTimeMs;
            } else {
                long dtMs = Math.max(0L, newTimeMs - timeMs);
                if (dtMs > 0) {
                    variance += (dtMs / 1000f) * q * q;
                    timeMs = newTimeMs;
                }
                float k = variance / (variance + accuracy * accuracy);
                lat += k * (newLat - lat);
                lng += k * (newLng - lng);
                variance *= (1f - k);
            }
            return new double[]{lat, lng};
        }
    }
}
