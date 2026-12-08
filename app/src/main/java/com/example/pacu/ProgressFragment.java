package com.example.pacu;

import android.graphics.Color;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.pacu.R;
import com.example.pacu.databinding.FragmentProgressBinding;
import com.example.pacu.databinding.ItemRecordBinding;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class ProgressFragment extends Fragment {

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", Format.ID);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("d MMM yyyy", Format.ID);
    private static final DateTimeFormatter SHORT_FMT = DateTimeFormatter.ofPattern("d MMM", Format.ID);

    private FragmentProgressBinding b;
    private ProgressViewModel vm;
    private List<YearMonth> months = new ArrayList<>();

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentProgressBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(ProgressViewModel.class);
        b.chart.setOnDayListener(vm::selectDay);
        b.tvMonth.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(requireContext(), b.tvMonth);
            for (int i = 0; i < months.size(); i++) menu.getMenu().add(0, i, i, months.get(i).format(MONTH_FMT));
            menu.setOnMenuItemClickListener(item -> { vm.selectMonth(months.get(item.getItemId())); return true; });
            menu.show();
        });
        vm.getState().observe(getViewLifecycleOwner(), this::render);
    }

    private void render(ProgressViewModel.ProgressState s) {
        if (s == null || b == null) return;
        months = s.months;
        b.tvMonth.setText(s.month.format(MONTH_FMT) + "  ▾");

        b.tvDistance.setText(Format.km(s.summary.km) + " km");
        b.tvTime.setText(Format.compactHm(s.summary.durationSec));
        b.tvCount.setText(String.valueOf(s.summary.count));

        // chip hari terpilih: "● 18 Des | 8.4 km"
        double km = s.selectedDay >= 1 && s.selectedDay <= s.dailyKm.length ? s.dailyKm[s.selectedDay - 1] : 0;
        String head = "● " + s.month.atDay(Math.max(1, s.selectedDay)).format(SHORT_FMT) + " | ";
        String val = Format.km(km) + " km";
        SpannableStringBuilder sb = new SpannableStringBuilder(head + val);
        int start = head.length();
        sb.setSpan(new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.pacu_yellow)),
                start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.tvSelected.setText(sb);

        b.tvChartEmpty.setVisibility(s.summary.count == 0 ? View.VISIBLE : View.GONE);
        b.chart.setData(s.dailyKm, s.selectedDay);

        renderRecords(s.records);
    }

    private void renderRecords(List<RunEntity> records) {
        b.llRecords.removeAllViews();
        int[] colors = {
                ContextCompat.getColor(requireContext(), R.color.pacu_yellow),
                Color.parseColor("#9FB3CC"),
                Color.parseColor("#B5723D")
        };
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < 3; i++) {
            ItemRecordBinding rb = ItemRecordBinding.inflate(inflater, b.llRecords, false);
            RunEntity r = i < records.size() ? records.get(i) : null;
            rb.medal.setMedal(i + 1, colors[i]);
            rb.getRoot().setBackgroundResource(i == 0 ? R.drawable.bg_record_first : R.drawable.bg_record);
            rb.tvRecKm.setText(r != null ? Format.km(r.distanceKm()) + " km" : "-- km");
            rb.tvRecTime.setText(r != null ? Format.compact(r.durationSec) : "--");
            rb.tvRecDate.setText(r != null ? RunStats.dateOf(r).format(DATE_FMT) : "--");
            b.llRecords.addView(rb.getRoot());
        }
        b.tvRecordsEmpty.setVisibility(records.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override public void onDestroyView() { super.onDestroyView(); b = null; }
}
