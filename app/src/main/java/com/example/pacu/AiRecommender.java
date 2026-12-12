package com.example.pacu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Builds the running history sent to the PACU training recommendation model. */
public class AiRecommender {

    public static final String INSTRUCTION =
            "Kamu pelatih lari. Buat rencana latihan 1 minggu dalam bahasa Indonesia berdasarkan data ini. "
                    + "Naikkan jarak maksimal 10% dari rata-rata. Jika jarang berlari, mulai dari jarak dan pace ringan yang masuk akal.";

    public static String summary(List<RunEntity> all) {
        long now = System.currentTimeMillis();
        long since = now - 30L * 24 * 3600 * 1000;
        long midpoint = now - 15L * 24 * 3600 * 1000;
        List<RunEntity> recent = new ArrayList<>();
        double totalDistance = 0, longest = 0;
        long totalDuration = 0;
        for (RunEntity run : all) {
            if (run.startTime < since || run.startTime > now || run.distanceM <= 0 || run.durationSec <= 0) continue;
            recent.add(run);
            totalDistance += run.distanceM;
            totalDuration += run.durationSec;
            longest = Math.max(longest, run.distanceM);
        }
        if (recent.isEmpty()) return "Belum ada lari valid dalam 30 hari terakhir.\n\n" + plan(recent);

        int earlierCount = 0, latestCount = 0;
        double earlierDistance = 0, latestDistance = 0;
        long earlierDuration = 0, latestDuration = 0;
        double fastest = Double.MAX_VALUE;
        for (RunEntity run : recent) {
            double pace = run.paceSecPerKm();
            fastest = Math.min(fastest, pace);
            if (run.startTime < midpoint) {
                earlierCount++; earlierDistance += run.distanceM; earlierDuration += run.durationSec;
            } else {
                latestCount++; latestDistance += run.distanceM; latestDuration += run.durationSec;
            }
        }
        Collections.sort(recent, Comparator.comparingLong(r -> r.startTime));
        StringBuilder sessions = new StringBuilder();
        int first = Math.max(0, recent.size() - 10);
        for (int i = first; i < recent.size(); i++) {
            RunEntity run = recent.get(i);
            sessions.append(String.format(Locale.US, "\n- %.2f km, pace %s/km", run.distanceKm(), Fmt.pace(run.paceSecPerKm())));
        }
        double avgPace = totalDuration / (totalDistance / 1000.0);
        String periodTrend = trend(earlierCount, earlierDistance, earlierDuration, latestCount, latestDistance, latestDuration);
        String facts = String.format(Locale.US,
                "Ringkasan lari 30 hari terakhir (dibandingkan dalam dua periode 15 hari):\n"
                        + "Jumlah sesi: %d (%.1f per minggu)\nTotal jarak: %.2f km\nRata-rata jarak per sesi: %.2f km\n"
                        + "Jarak terjauh: %.2f km\nPace rata-rata tertimbang: %s/km\nPace tercepat: %s/km\n"
                        + "Perubahan 15 hari terakhir dibanding 15 hari sebelumnya: %s\n"
                        + "Detail hingga 10 sesi terbaru (urut waktu):%s",
                recent.size(), recent.size() / (30.0 / 7.0), totalDistance / 1000.0,
                totalDistance / recent.size() / 1000.0, longest / 1000.0, Fmt.pace(avgPace),
                Fmt.pace(fastest), periodTrend, sessions);
        return facts + "\n\n" + plan(recent);
    }

    /** Rule-based recommendations keep the requested training targets consistent even when AI is unavailable. */
    public static String plan(List<RunEntity> all) {
        long since = System.currentTimeMillis() - 30L * 24 * 3600 * 1000;
        List<RunEntity> recent = new ArrayList<>();
        double distanceM = 0;
        double longestM = 0;
        long durationSec = 0;
        for (RunEntity run : all) {
            if (run.startTime >= since && run.startTime <= System.currentTimeMillis()
                    && run.distanceM > 0 && run.durationSec > 0) {
                recent.add(run);
                distanceM += run.distanceM;
                longestM = Math.max(longestM, run.distanceM);
                durationSec += run.durationSec;
            }
        }
        Collections.sort(recent, Comparator.comparingLong(r -> r.startTime));
        List<String> advice = new ArrayList<>();
        double weeklyKm = distanceM / 1000.0 / 30.0 * 7.0;
        double nextTarget = (Math.floor(weeklyKm / 5.0) + 1.0) * 5.0;
        if (weeklyKm < 5.0) {
            advice.add(String.format(Locale.US,
                    "- Target jarak total %.0f km minggu ini, dibagi ke beberapa sesi santai.", nextTarget));
        } else {
            advice.add(String.format(Locale.US,
                    "- Jarak mingguanmu sekitar %.1f km. Naikkan bertahap menuju %.0f km total minggu ini.", weeklyKm, nextTarget));
        }
        if (durationSec > 0 && distanceM > 0) {
            double pace = durationSec / (distanceM / 1000.0);
            if (pace >= 6 * 60) {
                advice.add("- Coba tingkatkan pace secara bertahap menuju " + Fmt.pace(pace - 60) + "/km.");
            }
            if (longestM >= 5000 && pace < 6 * 60) {
                advice.add("- Kamu sudah kuat berlari 5 km atau lebih dengan pace di bawah 6 menit/km. Coba Trail Run untuk variasi rute dan tantangan.");
            }
        }
        boolean longGap = false;
        for (int i = 1; i < recent.size(); i++) {
            if (recent.get(i).startTime - recent.get(i - 1).startTime > 7L * 24 * 3600 * 1000) {
                longGap = true;
                break;
            }
        }
        if (longGap) advice.add("- Jeda antarlarimu sempat lebih dari 7 hari. Coba jadwalkan lari ringan secara rutin setiap minggu.");
        if (advice.isEmpty()) advice.add("- Pertahankan latihanmu dan sisipkan satu hari istirahat di antara sesi.");
        StringBuilder result = new StringBuilder("Saran untuk minggu ini:\n");
        for (String item : advice) result.append(item).append('\n');
        return result.toString().trim();
    }

    private static String trend(int oldCount, double oldDistance, long oldDuration,
                                int newCount, double newDistance, long newDuration) {
        if (oldCount == 0 || newCount == 0) return "data belum cukup untuk membandingkan kedua periode";
        double oldAvgPace = oldDuration / (oldDistance / 1000.0);
        double newAvgPace = newDuration / (newDistance / 1000.0);
        double distanceChange = (newDistance - oldDistance) / oldDistance * 100.0;
        double paceChange = (oldAvgPace - newAvgPace) / oldAvgPace * 100.0;
        return String.format(Locale.US, "jarak %.0f%%, pace %s%.0f%% (jumlah sesi %d ke %d)",
                distanceChange, paceChange >= 0 ? "lebih cepat " : "lebih lambat ", Math.abs(paceChange), oldCount, newCount);
    }
}
