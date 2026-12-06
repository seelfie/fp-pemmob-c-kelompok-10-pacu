package com.example.pacu;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.pacu.databinding.FragmentRunBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleConsumer;

/** Tab Lari: pilih lari dengan rute / rute bebas. Berat badan wajib terisi dulu. */
public class RunFragment extends Fragment {

    private FragmentRunBinding b;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentRunBinding.inflate(inflater, container, false);
        b.cardRoute.setOnClickListener(v -> withWeight(w -> {
            Intent i = new Intent(requireContext(), RouteSelectActivity.class);
            i.putExtra("weight", w);
            startActivity(i);
        }));
        b.cardFree.setOnClickListener(v -> withWeight(w -> {
            Intent i = new Intent(requireContext(), RunActivity.class);
            i.putExtra("weight", w);
            startActivity(i);
        }));
        return b.getRoot();
    }

    private DocumentReference userDoc() {
        return FirebaseFirestore.getInstance().collection("users").document(FirebaseAuth.getInstance().getUid());
    }

    /** Jalankan 'next' hanya kalau berat badan sudah ada; kalau belum, minta isi dulu. */
    private void withWeight(DoubleConsumer next) {
        userDoc().get().addOnSuccessListener(doc -> {
            Double w = doc.getDouble("weightKg");
            if (w != null && w > 0) { next.accept(w); return; }
            Dialogs.form(requireContext(), R.drawable.ic_weight, "Isi berat badan dulu",
                    "Berat badan dipakai untuk menghitung kalori. Kamu belum bisa mulai lari sebelum mengisinya.",
                    new String[]{"Berat badan (kg)"},
                    new int[]{InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL},
                    null, "Simpan", false, (v, til, dlg) -> {
                        double kg;
                        try { kg = Double.parseDouble(v[0].replace(',', '.')); }
                        catch (Exception e) { til[0].setError("Masukkan angka"); return; }
                        if (kg < 20 || kg > 300) { til[0].setError("Berat badan harus 20 - 300 kg"); return; }
                        Map<String, Object> m = new HashMap<>();
                        m.put("weightKg", kg);
                        userDoc().set(m, SetOptions.merge()).addOnSuccessListener(x -> { dlg.dismiss(); next.accept(kg); })
                                .addOnFailureListener(e -> til[0].setError("Gagal menyimpan, cek koneksi"));
                    });
        }).addOnFailureListener(e ->
                Toast.makeText(requireContext(), "Gagal memuat profil, cek koneksi", Toast.LENGTH_LONG).show());
    }
}
