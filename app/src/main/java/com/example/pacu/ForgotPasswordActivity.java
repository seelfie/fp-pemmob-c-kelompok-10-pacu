package com.example.pacu;

import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.pacu.databinding.ActivityForgotPasswordBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;

public class ForgotPasswordActivity extends AppCompatActivity {

    private ActivityForgotPasswordBinding binding;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityForgotPasswordBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        UiUtil.liveValidate(binding.tilEmail, binding.etEmail, Validator::checkEmail);
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnSend.setOnClickListener(v -> sendReset());
    }

    private void sendReset() {
        String email = UiUtil.text(binding.etEmail).trim();
        String err = Validator.checkEmail(email);
        binding.tilEmail.setError(err);
        if (err != null) return;

        binding.btnSend.setEnabled(false);
        binding.btnSend.setText("Mengirim...");

        // Firebase yang mengirim emailnya, aplikasi hanya "memencet tombolnya"
        FirebaseAuth.getInstance().sendPasswordResetEmail(email).addOnCompleteListener(task -> {
            binding.btnSend.setEnabled(true);
            binding.btnSend.setText("Kirim Link Reset");
            if (task.getException() instanceof FirebaseNetworkException) {
                Snackbar.make(binding.getRoot(), "Tidak ada koneksi internet", Snackbar.LENGTH_LONG).show();
                return;
            }
            // Pesan dibuat netral supaya tidak membocorkan email mana yang terdaftar
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Cek emailmu")
                    .setMessage("Jika email tersebut terdaftar, link untuk membuat password baru sudah dikirim. Cek juga folder spam.")
                    .setPositiveButton("OK", (d, w) -> finish())
                    .show();
        });
    }
}
