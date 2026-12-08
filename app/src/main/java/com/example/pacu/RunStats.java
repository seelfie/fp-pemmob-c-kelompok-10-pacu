package com.example.pacu;


import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class RunStats {
    private RunStats() {}

    /* ------------------------------- model ------------------------------- */

    public static class TodayStats {
        public final double km; public final int steps; public final int kcal; public final Double avgPaceSec;
        public TodayStats(double km, int steps, int kcal, Double avgPaceSec) {
            this.km = km; this.steps = steps; this.kcal = kcal; this.avgPaceSec = avgPaceSec;
        }
        public boolean isEmpty() { return km == 0.0 && steps == 0 && kcal == 0; }
    }

    public static class WeekSummary {
        public final int count; public final double km;
        public WeekSummary(int count, double km) { this.count = count; this.km = km; }
    }

    public static class MonthSummary {
        public final double km; public final long durationSec; public final int count;
        public MonthSummary(double km, long durationSec, int count) {
            this.km = km; this.durationSec = durationSec; this.count = count;
        }
    }

    public enum RecordPeriod { ALL_TIME, MONTH, WEEK }
    public enum RecordType { LONGEST, FASTEST }

    public static class RecordEvent {
        public final RecordPeriod period; public final RecordType type; public final RunEntity run;
        public RecordEvent(RecordPeriod p, RecordType t, RunEntity r) { period = p; type = t; run = r; }
    }

    /* ------------------------------ helpers ------------------------------ */

    public static LocalDate dateOf(RunEntity r) {
        return Instant.ofEpochMilli(r.startTime).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    public static LocalTime timeOf(RunEntity r) {
        return Instant.ofEpochMilli(r.startTime).atZone(ZoneId.systemDefault()).toLocalTime();
    }

    public interface Selector { double apply(List<RunEntity> runs); }

    public static Double avgPace(List<RunEntity> runs) {
        double km = 0; long sec = 0;
        for (RunEntity r : runs) { km += r.distanceKm(); sec += r.durationSec; }
        return km > 0 ? sec / km : null;
    }

    public static double sumKm(List<RunEntity> runs) {
        double km = 0; for (RunEntity r : runs) km += r.distanceKm(); return km;
    }

    public static LocalDate weekStart(LocalDate today) {
        return today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /* ------------------------------ dashboard ----------------------------- */

    public static TodayStats today(List<RunEntity> runs, LocalDate today) {
        List<RunEntity> t = new ArrayList<>();
        for (RunEntity r : runs) if (dateOf(r).equals(today)) t.add(r);
        int steps = 0; double kcal = 0;
        for (RunEntity r : t) { steps += r.steps; kcal += r.calories; }
        return new TodayStats(sumKm(t), steps, (int) Math.round(kcal), avgPace(t));
    }

    /** Aktivitas Senin..hari ini, terbaru dulu. */
    public static List<RunEntity> thisWeek(List<RunEntity> runs, LocalDate today) {
        LocalDate start = weekStart(today);
        List<RunEntity> out = new ArrayList<>();
        for (RunEntity r : runs) {
            LocalDate d = dateOf(r);
            if (!d.isBefore(start) && !d.isAfter(today)) out.add(r);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.startTime, a.startTime));
        return out;
    }

    /** 7 hari terakhir (paling lama -> hari ini), untuk sparkline. */
    public static double[] last7Days(List<RunEntity> runs, LocalDate today, Selector sel) {
        double[] out = new double[7];
        for (int i = 0; i < 7; i++) {
            LocalDate day = today.minusDays(6 - i);
            List<RunEntity> l = new ArrayList<>();
            for (RunEntity r : runs) if (dateOf(r).equals(day)) l.add(r);
            out[i] = sel.apply(l);
        }
        return out;
    }

    /**
     * Deteksi rekor dari lari TERBARU (maks 7 hari lalu) untuk notifikasi dashboard.
     * Per tipe hanya periode terluas yang dilaporkan (all time > bulan > minggu).
     * Lari pertama tidak dianggap rekor. Pace tercepat hanya untuk lari >= 1 km.
     */
    public static List<RecordEvent> detectRecords(List<RunEntity> runs, LocalDate today) {
        List<RecordEvent> out = new ArrayList<>();
        if (runs.isEmpty()) return out;
        RunEntity latest = runs.get(0);
        for (RunEntity r : runs) if (r.startTime > latest.startTime) latest = r;
        LocalDate d = dateOf(latest);
        if (d.isBefore(today.minusDays(7))) return out;

        LocalDate[] starts = {LocalDate.MIN, today.withDayOfMonth(1), weekStart(today)};
        RecordPeriod[] periods = {RecordPeriod.ALL_TIME, RecordPeriod.MONTH, RecordPeriod.WEEK};

        for (RecordType type : RecordType.values()) {
            for (int i = 0; i < 3; i++) {
                if (d.isBefore(starts[i])) continue;
                List<RunEntity> peers = new ArrayList<>();
                for (RunEntity p : runs) {
                    if (p.id != latest.id && p.distanceM > 0 && !dateOf(p).isBefore(starts[i])) peers.add(p);
                }
                boolean isRecord = false;
                if (type == RecordType.LONGEST) {
                    if (!peers.isEmpty()) {
                        double max = 0;
                        for (RunEntity p : peers) max = Math.max(max, p.distanceM);
                        isRecord = latest.distanceM > max;
                    }
                } else if (latest.distanceKm() >= 1.0) {
                    Double best = null;
                    for (RunEntity p : peers) {
                        if (p.distanceKm() >= 1.0 && (best == null || p.paceSecPerKm() < best)) best = p.paceSecPerKm();
                    }
                    isRecord = best != null && latest.paceSecPerKm() < best;
                }
                if (isRecord) { out.add(new RecordEvent(periods[i], type, latest)); break; }
            }
        }
        return out;
    }

    /** Ringkasan teks 30 hari terakhir untuk prompt AI. */
    public static String summary30Days(List<RunEntity> runs, LocalDate today) {
        List<RunEntity> r = new ArrayList<>();
        for (RunEntity e : runs) if (!dateOf(e).isBefore(today.minusDays(30))) r.add(e);
        if (r.isEmpty()) return "Pengguna belum lari dalam 30 hari terakhir (pemula / jarang lari).";
        double avgKm = sumKm(r) / r.size();
        double perWeek = r.size() / 4.3;
        return String.format(Locale.US,
                "30 hari terakhir: %d lari (~%.1fx/minggu), rata-rata jarak %.1f km, rata-rata pace %s /km.",
                r.size(), perWeek, avgKm, Format.pace(avgPace(r)));
    }

    /* ------------------------------- progress ------------------------------ */

    /** Total km per hari dalam satu bulan (index 0 = tanggal 1). */
    public static double[] dailyKm(List<RunEntity> runs, YearMonth ym) {
        double[] arr = new double[ym.lengthOfMonth()];
        for (RunEntity r : runs) {
            LocalDate d = dateOf(r);
            if (YearMonth.from(d).equals(ym)) arr[d.getDayOfMonth() - 1] += r.distanceKm();
        }
        return arr;
    }

    public static MonthSummary monthSummary(List<RunEntity> runs, YearMonth ym) {
        double km = 0; long sec = 0; int n = 0;
        for (RunEntity r : runs) {
            if (YearMonth.from(dateOf(r)).equals(ym)) { km += r.distanceKm(); sec += r.durationSec; n++; }
        }
        return new MonthSummary(km, sec, n);
    }

    public static List<YearMonth> availableMonths(List<RunEntity> runs, YearMonth now) {
        Set<YearMonth> set = new HashSet<>();
        set.add(now);
        for (RunEntity r : runs) set.add(YearMonth.from(dateOf(r)));
        List<YearMonth> list = new ArrayList<>(set);
        Collections.sort(list, Collections.reverseOrder());
        return list;
    }

    /**
     * Top 3 all-time: jarak terjauh dulu; kalau jaraknya sama (toleransi 10 m)
     * diurutkan dari pace tercepat.
     */
    public static List<RunEntity> personalRecords(List<RunEntity> runs) {
        List<RunEntity> l = new ArrayList<>();
        for (RunEntity r : runs) if (r.distanceM > 0) l.add(r);
        Collections.sort(l, (a, b) -> {
            int da = (int) Math.round(a.distanceM / 10.0);
            int db = (int) Math.round(b.distanceM / 10.0);
            if (da != db) return Integer.compare(db, da);
            return Double.compare(a.paceSecPerKm(), b.paceSecPerKm());
        });
        return l.size() > 3 ? new ArrayList<>(l.subList(0, 3)) : l;
    }
}
