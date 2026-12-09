package com.example.pacu;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class DashboardViewModel extends AndroidViewModel {

    public static class DashboardState {
        public boolean loaded;
        public RunStats.TodayStats today = new RunStats.TodayStats(0, 0, 0, null);
        public double[] weekKm = new double[7];
        public double[] weekKcal = new double[7];
        public double[] weekPace = new double[7];
        public RunStats.WeekSummary week = new RunStats.WeekSummary(0, 0);
        public List<RunEntity> recent = new ArrayList<>();
        public List<RunStats.RecordEvent> records = new ArrayList<>();
        public DailyChallenge challenge;
        public List<RunEntity> all = new ArrayList<>();
    }

    private final LiveData<List<RunEntity>> runs;
    private final MutableLiveData<DailyChallenge> challenge = new MutableLiveData<>();
    private final MediatorLiveData<DashboardState> state = new MediatorLiveData<>();
    private boolean challengeRequested = false;

    public DashboardViewModel(@NonNull Application app) {
        super(app);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = user != null ? user.getUid() : "";
        runs = AppDatabase.get(app).runDao().observeAll(uid);

        state.addSource(runs, list -> {
            if (!challengeRequested && list != null) {
                challengeRequested = true;
                new DailyChallengeGenerator(app).getToday(
                        RunStats.summary30Days(list, LocalDate.now()), challenge::setValue);
            }
            recompute();
        });
        state.addSource(challenge, c -> recompute());
    }

    public LiveData<DashboardState> getState() { return state; }

    private void recompute() {
        List<RunEntity> list = runs.getValue();
        DashboardState s = new DashboardState();
        s.loaded = list != null;
        s.challenge = challenge.getValue();
        if (list == null) list = new ArrayList<>();
        s.all = list;

        LocalDate today = LocalDate.now();
        List<RunEntity> week = RunStats.thisWeek(list, today);
        s.today = RunStats.today(list, today);
        s.weekKm = RunStats.last7Days(list, today, RunStats::sumKm);
        s.weekKcal = RunStats.last7Days(list, today, l -> {
            double k = 0; for (RunEntity r : l) k += r.calories; return k;
        });
        s.weekPace = RunStats.last7Days(list, today, l -> {
            Double p = RunStats.avgPace(l); return p == null ? 0 : p;
        });
        s.week = new RunStats.WeekSummary(week.size(), RunStats.sumKm(week));
        s.recent = week.size() > 3 ? new ArrayList<>(week.subList(0, 3)) : week;
        s.records = RunStats.detectRecords(list, today);
        state.setValue(s);
    }
}