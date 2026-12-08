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
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

public class ProgressViewModel extends AndroidViewModel {

    public static class ProgressState {
        public List<YearMonth> months = new ArrayList<>();
        public YearMonth month = YearMonth.now();
        public double[] dailyKm = new double[0];
        public RunStats.MonthSummary summary = new RunStats.MonthSummary(0, 0, 0);
        public int selectedDay = 1;
        public List<RunEntity> records = new ArrayList<>();
    }

    private final LiveData<List<RunEntity>> runs;
    private final MutableLiveData<YearMonth> month = new MutableLiveData<>(YearMonth.now());
    private final MutableLiveData<Integer> pickedDay = new MutableLiveData<>(null);
    private final MediatorLiveData<ProgressState> state = new MediatorLiveData<>();

    public ProgressViewModel(@NonNull Application app) {
        super(app);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = user != null ? user.getUid() : "";
        runs = AppDatabase.get(app).runDao().observeAll(uid);
        state.addSource(runs, r -> recompute());
        state.addSource(month, m -> recompute());
        state.addSource(pickedDay, d -> recompute());
    }

    public LiveData<ProgressState> getState() { return state; }

    public void selectMonth(YearMonth m) { pickedDay.setValue(null); month.setValue(m); }
    public void selectDay(int day) { pickedDay.setValue(day); }

    private void recompute() {
        List<RunEntity> list = runs.getValue();
        if (list == null) list = new ArrayList<>();
        YearMonth m = month.getValue() != null ? month.getValue() : YearMonth.now();

        ProgressState s = new ProgressState();
        s.month = m;
        s.months = RunStats.availableMonths(list, YearMonth.now());
        s.dailyKm = RunStats.dailyKm(list, m);
        s.summary = RunStats.monthSummary(list, m);
        s.records = RunStats.personalRecords(list);

        int def;
        if (m.equals(YearMonth.now())) {
            def = LocalDate.now().getDayOfMonth();
        } else {
            int best = 0;
            for (int i = 0; i < s.dailyKm.length; i++) if (s.dailyKm[i] > s.dailyKm[best]) best = i;
            def = best + 1;
        }
        Integer picked = pickedDay.getValue();
        s.selectedDay = Math.max(1, Math.min(s.dailyKm.length, picked != null ? picked : def));
        state.setValue(s);
    }
}
