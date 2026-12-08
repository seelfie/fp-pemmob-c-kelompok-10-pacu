package com.example.pacu;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.pacu.databinding.ActivityLoginBinding;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        auth = FirebaseAuth.getInstance();
        String registeredEmail = getIntent().getStringExtra("registered_email");

        if (registeredEmail != null) {
            binding.etEmail.setText(registeredEmail);
        }

        UiUtil.liveValidate(binding.tilEmail, binding.etEmail, Validator::checkEmail);

        binding.btnLogin.setOnClickListener(v -> attemptLogin());
        binding.tvForgot.setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));
        binding.tvGoRegister.setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
            finish();
        });
    }

    private void attemptLogin() {
        String email = UiUtil.text(binding.etEmail).trim();
        String password = UiUtil.text(binding.etPassword);

        String eErr = Validator.checkEmail(email);
        String pErr = Validator.checkLoginPassword(password);
        binding.tilEmail.setError(eErr);
        binding.tilPassword.setError(pErr);
        if (eErr != null || pErr != null) return;

        setLoading(true);
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
            setLoading(false);
            if (task.isSuccessful()) {
                Intent i = new Intent(this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
            } else {
                showAuthError(task.getException());
            }
        });
    }

    private void showAuthError(Exception e) {
        if (e instanceof FirebaseAuthInvalidCredentialsException
                || e instanceof FirebaseAuthInvalidUserException) {
            // Pesan sengaja dibuat sama: tidak membocorkan apakah email terdaftar
            binding.tilPassword.setError("Email atau password salah");
        } else if (e instanceof FirebaseNetworkException) {
            Snackbar.make(binding.getRoot(), "Tidak ada koneksi internet", Snackbar.LENGTH_LONG).show();
        } else if (e instanceof FirebaseTooManyRequestsException) {
            Snackbar.make(binding.getRoot(), "Terlalu banyak percobaan. Coba lagi beberapa menit lagi.", Snackbar.LENGTH_LONG).show();
        } else {
            Snackbar.make(binding.getRoot(), "Gagal masuk, coba lagi", Snackbar.LENGTH_LONG).show();
        }
    }

    private void setLoading(boolean loading) {
        binding.btnLogin.setEnabled(!loading);
        binding.btnLogin.setText(loading ? "Memproses..." : "Masuk");
    }
}
