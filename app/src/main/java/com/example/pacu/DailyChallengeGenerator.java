package com.example.pacu;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;

import org.json.JSONObject;

import java.time.LocalDate;
import java.util.concurrent.Executor;

/**
 * Daily Challenge via Firebase AI Logic (Gemini). API key tidak ada di kode aplikasi.
 * Hasil di-cache per hari; kalau offline / gagal, pakai tantangan default.
 * Callback SELALU dipanggil di main thread.
 */
public class DailyChallengeGenerator {

    public interface Callback { void onResult(DailyChallenge challenge); }
    public interface RecommendationCallback {
        void onResult(String recommendation, boolean generatedByAi);
    }

    private final SharedPreferences prefs;
    private final Executor mainExecutor;
    private GenerativeModelFutures model;

    public DailyChallengeGenerator(Context context) {
        prefs = context.getSharedPreferences("daily_challenge", Context.MODE_PRIVATE);
        mainExecutor = ContextCompat.getMainExecutor(context);
    }

    public void getToday(String runSummary, Callback cb) {
        String today = LocalDate.now().toString();
        if (today.equals(prefs.getString("date", null))) {
            DailyChallenge cached = parse(prefs.getString("json", null));
            if (cached != null) { cb.onResult(cached); return; }
        }
        try {
            if (model == null) {
                GenerativeModel gm = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                        .generativeModel("gemini-2.5-flash");
                model = GenerativeModelFutures.from(gm);
            }
            Content prompt = new Content.Builder().addText(buildPrompt(runSummary)).build();
            ListenableFuture<GenerateContentResponse> future = model.generateContent(prompt);
            Futures.addCallback(future, new FutureCallback<GenerateContentResponse>() {
                @Override public void onSuccess(GenerateContentResponse result) {
                    String raw = result.getText();
                    DailyChallenge c = parse(raw);
                    if (c != null) {
                        prefs.edit().putString("date", today).putString("json", raw).apply();
                        cb.onResult(c);
                    } else {
                        cb.onResult(fallback());
                    }
                }
                @Override public void onFailure(@NonNull Throwable t) { cb.onResult(fallback()); }
            }, mainExecutor);
        } catch (Exception e) {
            cb.onResult(fallback());
        }
    }

    /** Menghasilkan rencana latihan mingguan memakai model Gemini yang sama dengan tantangan harian. */
    public void getRecommendation(String runSummary, RecommendationCallback cb) {
        String today = LocalDate.now().toString();
        String cacheKey = "recommendation_" + today + "_" + Integer.toHexString(runSummary.hashCode());
        String cached = prefs.getString(cacheKey, null);
        if (cached != null) { cb.onResult(cached, true); return; }

        try {
            if (model == null) {
                GenerativeModel gm = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                        .generativeModel("gemini-2.5-flash");
                model = GenerativeModelFutures.from(gm);
            }
            String promptText = "Kamu pelatih lari untuk aplikasi PACU. Buat rekomendasi latihan satu minggu "
                    + "dalam Bahasa Indonesia berdasarkan ringkasan jarak dan pace lari 30 hari ini:\n" + runSummary + "\n\n"
                    + "Ikuti aturan wajib ini: hitung jarak mingguan dari data sebulan. Jika di bawah 5 km, sarankan target total 5 km minggu ini; "
                    + "untuk target selanjutnya gunakan kelipatan 5 km berikutnya (10, 15, 20, 25, dan seterusnya), dibagi ke beberapa sesi. "
                    + "Jika pace rata-rata 8 menit/km, sarankan target 7 menit/km; jika 7, sarankan 6, dan turunkan target satu menit secara bertahap. "
                    + "Jika jeda antaraktivitas lebih dari 7 hari, sarankan jadwal lari rutin untuk meningkatkan konsistensi. "
                    + "Jika salah satu lari mencapai minimal 5 km dan pace rata-rata di bawah 6 menit/km, sarankan mencoba Trail Run. "
                    + "Hanya sebutkan saran yang sesuai data, jangan mengarang. Jawab dalam Bahasa Indonesia dengan poin singkat dan ramah.";
            Content prompt = new Content.Builder().addText(promptText).build();
            ListenableFuture<GenerateContentResponse> future = model.generateContent(prompt);
            Futures.addCallback(future, new FutureCallback<GenerateContentResponse>() {
                @Override public void onSuccess(GenerateContentResponse result) {
                    String text = result.getText();
                    if (text == null || text.trim().isEmpty()) {
                        cb.onResult(recommendationFallback(runSummary), false);
                    } else {
                        String recommendation = text.trim();
                        prefs.edit().putString(cacheKey, recommendation).apply();
                        cb.onResult(recommendation, true);
                    }
                }
                @Override public void onFailure(@NonNull Throwable t) {
                    cb.onResult(recommendationFallback(runSummary), false);
                }
            }, mainExecutor);
        } catch (Exception e) {
            cb.onResult(recommendationFallback(runSummary), false);
        }
    }

    private String recommendationFallback(String runSummary) {
        int planStart = runSummary.lastIndexOf("Saran untuk minggu ini:");
        return planStart >= 0 ? runSummary.substring(planStart) : "• Mulai dengan lari santai dan tingkatkan jarak secara bertahap.";
    }

    private String buildPrompt(String summary) {
        return "Kamu pelatih lari untuk aplikasi PACU. Buat SATU tantangan lari harian dalam Bahasa Indonesia.\n"
                + "Data pengguna: " + summary + "\n"
                + "Aturan: kalau pengguna jarang/belum lari, buat tantangan ringan (10-20 menit, santai). "
                + "Kalau rutin, boleh 25-45 menit. Judul maksimal 4 kata + durasi (contoh: \"Easy Run 20 Menit\"). "
                + "Deskripsi satu kalimat, maksimal 90 karakter.\n"
                + "Balas HANYA JSON tanpa teks lain: "
                + "{\"title\":\"...\",\"description\":\"...\",\"targetMinutes\":20}";
    }

    private DailyChallenge parse(String raw) {
        if (raw == null) return null;
        try {
            String clean = raw.replace("```json", "").replace("```", "").trim();
            JSONObject json = new JSONObject(clean);
            int minutes = Math.max(10, Math.min(90, json.getInt("targetMinutes")));
            return new DailyChallenge(json.getString("title"), json.getString("description"), minutes);
        } catch (Exception e) {
            return null;
        }
    }

    private DailyChallenge fallback() {
        return new DailyChallenge("Easy Run 20 Menit",
                "Lari santai selama 20 menit untuk menjaga konsistensi latihan.", 20);
    }
}
