package com.example.pacu;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.pacu.databinding.ActivityRegisterBinding;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class RegisterActivity extends AppCompatActivity {

    private ActivityRegisterBinding binding;
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        UiUtil.liveValidate(binding.tilUsername, binding.etUsername, Validator::checkUsername);
        UiUtil.liveValidate(binding.tilEmail, binding.etEmail, Validator::checkEmail);
        UiUtil.liveValidate(binding.tilPassword, binding.etPassword, Validator::checkPassword);

        setupTermsLink();

        binding.btnRegister.setOnClickListener(v -> attemptRegister());
        binding.tvGoLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }

    /** Ubah kata "syarat dan ketentuan" jadi link yang bisa diklik. */
    private void setupTermsLink() {
        String full = "Saya setuju dengan syarat dan ketentuan";
        String link = "syarat dan ketentuan";
        SpannableString span = new SpannableString(full);
        int start = full.indexOf(link);
        span.setSpan(new ClickableSpan() {
            @Override public void onClick(@NonNull View widget) {
                startActivity(new Intent(RegisterActivity.this, TermsActivity.class));
            }
            @Override public void updateDrawState(@NonNull TextPaint ds) {
                ds.setColor(ContextCompat.getColor(RegisterActivity.this, R.color.pacu_navy));
                ds.setUnderlineText(true);
                ds.setFakeBoldText(true);
            }
        }, start, start + link.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        binding.tvTerms.setText(span);
        binding.tvTerms.setMovementMethod(LinkMovementMethod.getInstance());
    }

    private void attemptRegister() {
        String username = UiUtil.text(binding.etUsername).trim();
        String email = UiUtil.text(binding.etEmail).trim();
        String password = UiUtil.text(binding.etPassword);

        String uErr = Validator.checkUsername(username);
        String eErr = Validator.checkEmail(email);
        String pErr = Validator.checkPassword(password);
        binding.tilUsername.setError(uErr);
        binding.tilEmail.setError(eErr);
        binding.tilPassword.setError(pErr);
        if (uErr != null || eErr != null || pErr != null) return;

        if (!binding.cbTerms.isChecked()) {
            Snackbar.make(binding.getRoot(), "Centang persetujuan syarat dan ketentuan dulu ya", Snackbar.LENGTH_LONG).show();
            return;
        }

        setLoading(true);
        String key = username.toLowerCase(Locale.ROOT); // "Rafa" dan "rafa" dianggap sama

        // 1) Cek username sudah dipakai atau belum
        db.collection("usernames").document(key).get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                setLoading(false);
                Snackbar.make(binding.getRoot(), "Gagal memeriksa username. Cek koneksi internetmu.", Snackbar.LENGTH_LONG).show();
                return;
            }
            if (task.getResult().exists()) {
                setLoading(false);
                binding.tilUsername.setError("Username sudah dipakai, coba yang lain");
                return;
            }
            // 2) Buat akun di Firebase Auth
            auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(authTask -> {
                if (!authTask.isSuccessful()) {
                    setLoading(false);
                    showAuthError(authTask.getException());
                    return;
                }
                // 3) Simpan profil ke Firestore
                saveProfile(authTask.getResult().getUser(), username, key, email);
            });
        });
    }


    private void saveProfile(FirebaseUser user, String username, String key, String email) {
        Map<String, Object> userDoc = new HashMap<>();
        userDoc.put("uid", user.getUid());
        userDoc.put("username", username);
        userDoc.put("email", email);
        userDoc.put("weightKg", null);
        userDoc.put("createdAt", FieldValue.serverTimestamp());

        Map<String, Object> nameDoc = new HashMap<>();
        nameDoc.put("uid", user.getUid());

        WriteBatch batch = db.batch();
        batch.set(db.collection("users").document(user.getUid()), userDoc);
        batch.set(db.collection("usernames").document(key), nameDoc);

        batch.commit().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {

                // Mengakhiri sesi login otomatis setelah registrasi
                auth.signOut();

                // Arahkan pengguna ke halaman Login
                Intent i = new Intent(RegisterActivity.this, LoginActivity.class);

                // Kirim email agar bisa diisi otomatis di halaman Login
                i.putExtra("registered_email", email);

                // Bersihkan halaman registrasi dari back stack
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK);

                startActivity(i);
                finish();

            } else {
                user.delete();

                setLoading(false);

                binding.tilUsername.setError(
                        "Username baru saja dipakai orang lain atau terjadi kesalahan. Coba lagi."
                );
            }
        });
    }


    private void showAuthError(Exception e) {
        if (e instanceof FirebaseAuthUserCollisionException) {
            binding.tilEmail.setError("Akun dengan email ini sudah terdaftar. Silakan masuk.");
        } else if (e instanceof FirebaseAuthWeakPasswordException) {
            binding.tilPassword.setError("Password terlalu lemah");
        } else if (e instanceof FirebaseNetworkException) {
            Snackbar.make(binding.getRoot(), "Tidak ada koneksi internet", Snackbar.LENGTH_LONG).show();
        } else {
            Snackbar.make(binding.getRoot(), "Pendaftaran gagal, coba lagi", Snackbar.LENGTH_LONG).show();
        }
    }

    private void setLoading(boolean loading) {
        binding.btnRegister.setEnabled(!loading);
        binding.btnRegister.setText(loading ? "Memproses..." : "Daftar");
    }
}
