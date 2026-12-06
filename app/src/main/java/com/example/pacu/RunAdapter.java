package com.example.pacu;

import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pacu.databinding.ItemRunBinding;

import java.util.ArrayList;
import java.util.List;

/** Feed aktivitas ala media sosial. */
public class RunAdapter extends RecyclerView.Adapter<RunAdapter.VH> {

    public interface Listener { void onOpen(RunEntity r); void onDelete(RunEntity r); }

    private List<RunEntity> items = new ArrayList<>();
    private String username = "";
    private String uid = "";
    private final Listener listener;

    public RunAdapter(Listener l) { listener = l; }

    public void submit(List<RunEntity> list) { items = list; notifyDataSetChanged(); }
    public void setUser(String name, String uid) { this.username = name; this.uid = uid; notifyDataSetChanged(); }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(ItemRunBinding.inflate(LayoutInflater.from(p.getContext()), p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        RunEntity r = items.get(pos);
        ItemRunBinding b = h.b;
        MediaUtil.loadAvatar(b.ivAvatar, uid);
        b.tvUser.setText(username);
        String place = r.locationName == null ? "" : " • " + r.locationName;
        b.tvMeta.setText(DateFormat.format("d MMM yyyy • HH:mm", r.startTime) + place);
        b.tvTitle.setText(r.title);
        b.tvDist.setText(Fmt.km(r.distanceM) + " km");
        b.tvPace.setText(Fmt.pace(r.paceSecPerKm()) + " /km");
        b.route.setPoints(GeoUtil.decode(r.polyline));

        b.mediaRow.removeAllViews();
        if (r.media != null && !r.media.isEmpty()) {
            float d = b.getRoot().getResources().getDisplayMetrics().density;
            String[] uris = r.media.split("\\|");
            for (int i = 0; i < Math.min(uris.length, 4); i++) {
                ImageView iv = new ImageView(b.getRoot().getContext());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (72 * d), (int) (72 * d));
                lp.setMarginEnd((int) (6 * d));
                iv.setLayoutParams(lp);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                MediaUtil.bind(iv, uris[i]);
                b.mediaRow.addView(iv);
            }
        }
        b.getRoot().setOnClickListener(v -> listener.onOpen(r));
        b.btnMore.setOnClickListener(v -> Dialogs.activityMenu(v.getContext(), r.title,
                () -> listener.onOpen(r), () -> listener.onDelete(r)));
    }

    @Override public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final ItemRunBinding b;
        VH(ItemRunBinding binding) { super(binding.getRoot()); b = binding; }
    }
}
