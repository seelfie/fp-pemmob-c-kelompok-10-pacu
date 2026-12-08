package com.example.pacu;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.pacu.databinding.ActivityMainBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/** Wadah 4 tab: Profil, Dashboard, Lari, Progress. */
public class MainActivity extends AppCompatActivity implements DashboardFragment.Listener {

    private ActivityMainBinding b;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) { // sesi hilang
            Intent i = new Intent(this, OnboardingActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
            return;
        }
        b = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.bottomNav.setOnItemSelectedListener(item -> { show(item.getItemId()); return true; });
        if (savedInstanceState == null) b.bottomNav.setSelectedItemId(R.id.nav_dashboard);
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent i) {
        if (b != null && "profile".equals(i.getStringExtra("tab"))) b.bottomNav.setSelectedItemId(R.id.nav_profile);
    }

    private void show(int id) {
        Fragment f;
        if (id == R.id.nav_profile) f = new ProfileFragment();
        else if (id == R.id.nav_run) f = new RunFragment();
        else if (id == R.id.nav_progress) f = new ProgressFragment();
        else f = DashboardFragment.newInstance(username(), photoUrl());
        getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commit();
    }

    /* ---- data profil untuk header Dashboard ---- */

    private String username() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) return "";
        String name = u.getDisplayName();
        if (name != null && !name.trim().isEmpty()) return name;
        String email = u.getEmail();
        return email != null && email.contains("@") ? email.substring(0, email.indexOf('@')) : "Pelari";
    }

    private String photoUrl() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        Uri p = u == null ? null : u.getPhotoUrl();
        return p == null ? null : p.toString();
    }

    /* ---- navigasi dari tombol di Dashboard ---- */

    @Override public void onStartChallenge(int targetMinutes) { b.bottomNav.setSelectedItemId(R.id.nav_run); }
    @Override public void onStartRun() { b.bottomNav.setSelectedItemId(R.id.nav_run); }
    @Override public void onSeeAllStats() { b.bottomNav.setSelectedItemId(R.id.nav_progress); }
    @Override public void onSeeAllActivities() { b.bottomNav.setSelectedItemId(R.id.nav_profile); }
}