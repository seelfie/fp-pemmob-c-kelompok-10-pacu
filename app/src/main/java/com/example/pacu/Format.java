package com.example.pacu;

import java.util.Locale;

public final class Format {
    private Format() {}

    public static final Locale ID = Locale.forLanguageTag("id-ID");

    public static String km(double km) { return String.format(Locale.US, "%.1f", km); }

    /** 370 detik/km -> 6'10" */
    public static String pace(Double sec) {
        if (sec == null || sec.isNaN() || sec <= 0) return "--";
        int t = (int) Math.round(sec);
        return (t / 60) + "'" + String.format(Locale.US, "%02d", t % 60) + "\"";
    }

    /** 1:16:40 atau 32:17 */
    public static String clock(long sec) {
        long h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        return h > 0 ? String.format(Locale.US, "%d:%02d:%02d", h, m, s)
                     : String.format(Locale.US, "%02d:%02d", m, s);
    }

    /** 57m 45s atau 3h 48m */
    public static String compact(long sec) {
        long h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        return h > 0 ? h + "h " + m + "m" : m + "m " + s + "s";
    }

    /** 3h 48m atau 45m */
    public static String compactHm(long sec) {
        long h = sec / 3600, m = (sec % 3600) / 60;
        return h > 0 ? h + "h " + m + "m" : m + "m";
    }
}
