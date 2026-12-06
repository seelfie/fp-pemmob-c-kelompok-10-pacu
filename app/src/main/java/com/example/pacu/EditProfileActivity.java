package com.example.pacu;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.pacu.databinding.ActivityEditProfileBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class EditProfileActivity extends AppCompatActivity {

    private static final int T_TEXT = InputType.TYPE_CLASS_TEXT;
    private static final int T_EMAIL = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
    private static final int T_PASS = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    private static final int T_NUM = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;

    private ActivityEditProfileBinding b;
    private FirebaseUser user;
    private FirebaseFirestore db;
    private String uid, username = "";
    private Double weight;
    private TextView tvUsername, tvEmail, tvWeight;

    private final ActivityResultLauncher<Intent> cropLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), res -> {
                if (res.getResultCode() == RESULT_OK && res.getData() != null) {
                    String path = res.getData().getStringExtra(CropAvatarActivity.EXTRA_PATH);
                    if (path != null) {
                        MediaUtil.prefs(this).edit().putString("photo_" + uid, path).apply();
                        MediaUtil.loadAvatar(b.ivAvatar, uid);
                    }
                }
            });

    private final ActivityResultLauncher<String> photoPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    cropLauncher.launch(new Intent(this, CropAvatarActivity.class)
                            .putExtra(CropAvatarActivity.EXTRA_URI, uri.toString()));
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityEditProfileBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        user = FirebaseAuth.getInstance().getCurrentUser();
        db = FirebaseFirestore.getInstance();
        uid = user.getUid();

        b.btnBack.setOnClickListener(v -> finish());
        b.avatarBox.setOnClickListener(v -> photoPicker.launch("image/*"));

        tvUsername = addRow("Username", this::editUsername, false);
        tvEmail = addRow("Email", this::editEmail, false);
        addRow("Password", this::editPassword, false).setText("••••••••");
        tvWeight = addRow("Berat Badan (kg)", this::editWeight, false);
        addRow("Hapus Akun", this::deleteAccount, true).setText("");

        tvEmail.setText(user.getEmail());
        b.btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            goStart();
        });
        MediaUtil.loadAvatar(b.ivAvatar, uid);
        loadUser();
    }

    private void loadUser() {
        db.collection("users").document(uid).get().addOnSuccessListener(d -> {
            username = d.getString("username") == null ? "" : d.getString("username");
            weight = d.getDouble("weightKg");
            tvUsername.setText(username);
            tvWeight.setText(weight == null ? "Belum diisi" : String.format(Locale.US, "%.1f", weight));
        });
    }

    private TextView addRow(String label, Runnable onClick, boolean danger) {
        View row = LayoutInflater.from(this).inflate(R.layout.row_setting, b.rows, false);
        TextView l = row.findViewById(R.id.tvLabel), v = row.findViewById(R.id.tvValue);
        l.setText(label);
        if (danger) l.setTextColor(ContextCompat.getColor(this, R.color.pacu_error));
        row.setOnClickListener(x -> onClick.run());
        b.rows.addView(row);
        return v;
    }

    // ---------- Ubah data ----------
    private void editUsername() {
        Dialogs.form(this, R.drawable.ic_person_outline, "Ubah Username",
                "Username akan ditampilkan pada profil publik Anda.",
                new String[]{"Username"}, new int[]{T_TEXT}, new String[]{username}, "Simpan", false, (v, til, dlg) -> {
                    String n = v[0].trim();
                    String err = Validator.checkUsername(n);
                    if (err != null) { til[0].setError(err); return; }
                    String oldKey = username.toLowerCase(Locale.ROOT), newKey = n.toLowerCase(Locale.ROOT);
                    if (oldKey.equals(newKey)) { // hanya ganti huruf besar/kecil
                        db.collection("users").document(uid).update("username", n)
                                .addOnSuccessListener(x -> { dlg.dismiss(); loadUser(); });
                        return;
                    }
                    db.collection("usernames").document(newKey).get().addOnSuccessListener(doc -> {
                        if (doc.exists()) { til[0].setError("Username sudah dipakai"); return; }
                        Map<String, Object> m = new HashMap<>();
                        m.put("uid", uid);
                        WriteBatch wb = db.batch();
                        wb.set(db.collection("usernames").document(newKey), m);
                        wb.delete(db.collection("usernames").document(oldKey));
                        wb.update(db.collection("users").document(uid), "username", n);
                        wb.commit().addOnSuccessListener(x -> { dlg.dismiss(); loadUser(); })
                                .addOnFailureListener(e -> til[0].setError("Gagal menyimpan, coba lagi"));
                    }).addOnFailureListener(e -> til[0].setError("Gagal memeriksa username"));
                });
    }

    private void editEmail() {
        Dialogs.form(this, R.drawable.ic_email, "Ubah Email",
                "Gunakan alamat email aktif untuk keamanan akun.",
                new String[]{"Email baru", "Password saat ini"}, new int[]{T_EMAIL, T_PASS}, null, "Simpan", false, (v, til, dlg) -> {
                    String err = Validator.checkEmail(v[0].trim());
                    if (err != null) { til[0].setError(err); return; }
                    reauth(v[1], til[1], () -> user.verifyBeforeUpdateEmail(v[0].trim()).addOnCompleteListener(t -> {
                        dlg.dismiss();
                        new MaterialAlertDialogBuilder(this).setTitle(t.isSuccessful() ? "Cek emailmu" : "Gagal")
                                .setMessage(t.isSuccessful()
                                        ? "Link verifikasi dikirim ke email baru. Email berubah setelah kamu klik link tersebut."
                                        : "Email tidak bisa diubah (mungkin sudah dipakai akun lain).")
                                .setPositiveButton("OK", null).show();
                    }));
                });
    }

    private void editPassword() {
        Dialogs.form(this, R.drawable.ic_lock, "Ubah Password",
                "Buat password baru yang kuat minimal 8 karakter.",
                new String[]{"Password Lama", "Password Baru"}, new int[]{T_PASS, T_PASS}, null, "Simpan", false, (v, til, dlg) -> {
                    String err = Validator.checkPassword(v[1]);
                    if (err != null) { til[1].setError(err); return; }
                    reauth(v[0], til[0], () -> user.updatePassword(v[1]).addOnCompleteListener(t -> {
                        if (t.isSuccessful()) { dlg.dismiss(); Toast.makeText(this, "Password diubah", Toast.LENGTH_SHORT).show(); }
                        else til[1].setError("Gagal mengubah password");
                    }));
                });
    }

    private void editWeight() {
        Dialogs.form(this, R.drawable.ic_weight, "Ubah Berat Badan",
                "Dipakai untuk menghitung kalori.",
                new String[]{"Berat badan (kg)"}, new int[]{T_NUM},
                new String[]{weight == null ? "" : String.format(Locale.US, "%.1f", weight)}, "Simpan", false, (v, til, dlg) -> {
                    double kg;
                    try { kg = Double.parseDouble(v[0].replace(',', '.')); }
                    catch (Exception e) { til[0].setError("Masukkan angka"); return; }
                    if (kg < 20 || kg > 300) { til[0].setError("Berat badan harus 20 - 300 kg"); return; }
                    db.collection("users").document(uid).update("weightKg", kg)
                            .addOnSuccessListener(x -> { dlg.dismiss(); loadUser(); });
                });
    }

    private void deleteAccount() {
        Dialogs.form(this, R.drawable.ic_delete, "Hapus Akun?",
                "Tindakan ini bersifat permanen. Semua data profil, riwayat, dan preferensi Anda akan dihapus secara permanen. Masukkan password untuk melanjutkan.",
                new String[]{"Password"}, new int[]{T_PASS}, null, "Ya, Hapus", true, (v, til, dlg) ->
                        reauth(v[0], til[0], () -> {
                            WriteBatch wb = db.batch();
                            wb.delete(db.collection("users").document(uid));
                            wb.delete(db.collection("usernames").document(username.toLowerCase(Locale.ROOT)));
                            wb.commit().addOnCompleteListener(t -> AppDatabase.io.execute(() -> {
                                AppDatabase.get(this).runDao().deleteAll(uid);
                                runOnUiThread(() -> user.delete().addOnCompleteListener(d -> {
                                    if (d.isSuccessful()) goStart();
                                    else Toast.makeText(this, "Gagal menghapus akun, coba lagi", Toast.LENGTH_LONG).show();
                                }));
                            }));
                        }));
    }

    /** Firebase mewajibkan login ulang (cek password) untuk aksi sensitif. */
    private void reauth(String password, TextInputLayout errField, Runnable ok) {
        if (password.isEmpty()) { errField.setError("Password wajib diisi"); return; }
        AuthCredential c = EmailAuthProvider.getCredential(user.getEmail(), password);
        user.reauthenticate(c).addOnCompleteListener(t -> {
            if (t.isSuccessful()) ok.run(); else errField.setError("Password salah");
        });
    }

    private void goStart() {
        Intent i = new Intent(this, OnboardingActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
    }
}
