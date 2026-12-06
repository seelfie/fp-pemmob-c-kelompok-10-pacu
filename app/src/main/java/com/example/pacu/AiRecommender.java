package com.example.pacu;

import java.util.List;
import java.util.Locale;

/**
 * Tahap 1 (sudah jalan): menyusun ringkasan 30 hari terakhir dari Room.
 * Tahap 2 (nanti): kirim ringkasan + instruksi ini ke Gemini lewat Firebase AI Logic.
 */
public class AiRecommender {

    public static final String INSTRUCTION =
            "Kamu pelatih lari. Buat rencana latihan 1 minggu dalam bahasa Indonesia berdasarkan data ini. "
                    + "Naikkan jarak maksimal 10% dari rata-rata. Jika jarang berlari, mulai dari jarak dan pace ringan yang masuk akal.";

    public static String summary(List<RunEntity> all) {
        long since = System.currentTimeMillis() - 30L * 24 * 3600 * 1000;
        int n = 0; double dist = 0, longest = 0; long dur = 0;
        for (RunEntity r : all) {
            if (r.startTime < since) continue;
            n++; dist += r.distanceM; dur += r.durationSec; longest = Math.max(longest, r.distanceM);
        }
        if (n == 0) return "Belum ada lari dalam 30 hari terakhir.";
        double avgPace = dist > 0 ? dur / (dist / 1000.0) : 0;
        return String.format(Locale.US,
                "Jumlah lari: %d (sekitar %.1f per minggu)\nRata-rata jarak: %.2f km\nLari terjauh: %.2f km\nPace rata-rata: %s /km",
                n, n / 4.3, dist / n / 1000.0, longest / 1000.0, Fmt.pace(avgPace));
    }
}
