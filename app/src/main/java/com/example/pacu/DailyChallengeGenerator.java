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
