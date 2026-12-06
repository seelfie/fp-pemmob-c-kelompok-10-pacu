package com.example.pacu;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.pacu.databinding.FragmentProfileBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class ProfileFragment extends Fragment {

    private FragmentProfileBinding b;
    private RunAdapter adapter;
    private String uid;
    private List<RunEntity> current = new ArrayList<>();

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentProfileBinding.inflate(inflater, container, false);
        uid = FirebaseAuth.getInstance().getUid();

        adapter = new RunAdapter(new RunAdapter.Listener() {
            @Override public void onOpen(RunEntity r) {
                startActivity(new Intent(requireContext(), RunDetailActivity.class).putExtra("id", r.id));
            }
            @Override public void onDelete(RunEntity r) {
                Dialogs.confirm(requireContext(), "Hapus aktivitas?", "\"" + r.title + "\" akan dihapus permanen.", "Hapus",
                        () -> AppDatabase.io.execute(() -> AppDatabase.get(requireContext()).runDao().delete(r)));
            }
        });
        b.rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.rv.setNestedScrollingEnabled(false);
        b.rv.setAdapter(adapter);

        AppDatabase.get(requireContext()).runDao().observeAll(uid).observe(getViewLifecycleOwner(), list -> {
            current = list;
            adapter.submit(list);
            b.tvCount.setText(list.size() + " Aktivitas");
            b.tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });

        b.btnEdit.setOnClickListener(v -> startActivity(new Intent(requireContext(), EditProfileActivity.class)));
        b.btnAi.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Rekomendasi AI")
                .setMessage("Fitur AI akan dihubungkan nanti.\n\nRingkasan 30 hari terakhir yang akan dikirim ke AI:\n\n"
                        + AiRecommender.summary(current))
                .setPositiveButton("OK", null).show());
        return b.getRoot();
    }

    @Override
    public void onResume() {
        super.onResume();
        MediaUtil.loadAvatar(b.ivAvatar, uid);
        FirebaseFirestore.getInstance().collection("users").document(uid).get().addOnSuccessListener(d -> {
            if (b == null) return;
            String name = d.getString("username");
            b.tvName.setText(name == null ? "" : name);
            adapter.setUser(name == null ? "" : name, uid);
        });
    }

    @Override public void onDestroyView() { super.onDestroyView(); b = null; }
}
