package com.example.pacu;

import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Data lari yang sedang berjalan. Ditulis oleh RunService, dibaca oleh layar. */
public class RunTracker {
    public static final MutableLiveData<Integer> tick = new MutableLiveData<>();
    private static int counter = 0;

    public static volatile boolean running, paused, routeDone;
    public static volatile double distM, lat = Double.NaN, lng = Double.NaN, weightKg = 60;
    public static volatile long elapsedSec, startTime;
    public static volatile int steps;
    public static final List<double[]> points = Collections.synchronizedList(new ArrayList<>());
    public static volatile List<double[]> route; // rute rekomendasi (boleh null)

    public static void reset() {
        running = false; paused = false; routeDone = false;
        distM = 0; elapsedSec = 0; steps = 0; startTime = 0;
        lat = Double.NaN; lng = Double.NaN;
        points.clear();
    }

    public static double calories() { return weightKg * (distM / 1000.0) * 1.036; }
    public static double paceSecPerKm() { return distM > 10 ? elapsedSec / (distM / 1000.0) : 0; }
    public static void notifyTick() { tick.postValue(++counter); }
}
