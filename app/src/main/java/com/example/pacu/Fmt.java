package com.example.pacu;

import java.util.Locale;

public class Fmt {
    private static final Locale ID = new Locale("id", "ID");

    public static String km(double meters) { return String.format(ID, "%.2f", meters / 1000.0); }

    public static String pace(double secPerKm) {
        if (secPerKm <= 0 || Double.isNaN(secPerKm) || Double.isInfinite(secPerKm)) return "--'--\"";
        int s = (int) Math.round(secPerKm);
        return (s / 60) + "'" + String.format(Locale.US, "%02d", s % 60) + "\"";
    }

    public static String dur(long sec) {
        long h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        return h > 0 ? String.format(Locale.US, "%d:%02d:%02d", h, m, s)
                     : String.format(Locale.US, "%02d:%02d", m, s);
    }
}
