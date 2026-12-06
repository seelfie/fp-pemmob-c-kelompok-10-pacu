package com.example.pacu;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.function.IntConsumer;

/** BottomSheet dialogs bergaya PACU (#0B2545, #13315C, #FCCA46, #F4FAFF, #E0E0E0). */
public class Dialogs {

    public interface Submit {
        void onSubmit(String[] values, TextInputLayout[] fields, BottomSheetDialog dialog);
    }

    public static void form(Context c, String title, String subtitle, String[] hints, int[] types,
                            String[] initial, String positive, boolean danger, Submit submit) {
        form(c, danger ? R.drawable.ic_delete : R.drawable.ic_edit, title, subtitle, hints, types, initial, positive, danger, submit);
    }

    public static void form(Context c, @DrawableRes int iconRes, String title, String subtitle,
                            String[] hints, int[] types, String[] initial, String positive,
                            boolean danger, Submit submit) {
        float d = c.getResources().getDisplayMetrics().density;
        BottomSheetDialog dlg = new BottomSheetDialog(c, R.style.Theme_PACU_BottomSheet);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        LinearLayout root = createSheetRoot(c, d);

        if (danger) {
            ImageView iv = createBadgeIcon(c, d, iconRes, true);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams((int) (48 * d), (int) (48 * d));
            root.addView(iv, ilp);

            TextView tvTitle = createTitle(c, title);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = (int) (14 * d);
            root.addView(tvTitle, tlp);
        } else {
            LinearLayout header = new LinearLayout(c);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            ImageView iv = createBadgeIcon(c, d, iconRes, false);
            header.addView(iv, new LinearLayout.LayoutParams((int) (44 * d), (int) (44 * d)));

            TextView tvTitle = createTitle(c, title);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tlp.setMarginStart((int) (12 * d));
            header.addView(tvTitle, tlp);
            root.addView(header);
        }

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(c);
            tvSub.setText(subtitle);
            tvSub.setTextColor(ContextCompat.getColor(c, R.color.pacu_navy_2));
            tvSub.setTextSize(14);
            tvSub.setLineSpacing(2 * d, 1f);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.topMargin = (int) (8 * d);
            root.addView(tvSub, slp);
        }

        TextInputLayout[] tils = new TextInputLayout[hints.length];
        TextInputEditText[] ets = new TextInputEditText[hints.length];
        for (int i = 0; i < hints.length; i++) {
            TextView lbl = new TextView(c);
            lbl.setText(hints[i]);
            lbl.setTextColor(ContextCompat.getColor(c, R.color.pacu_navy));
            lbl.setTextSize(13);
            lbl.setTypeface(null, android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            llp.topMargin = (int) ((i == 0 ? 16 : 12) * d);
            root.addView(lbl, llp);

            tils[i] = new TextInputLayout(new androidx.appcompat.view.ContextThemeWrapper(c, R.style.Widget_PACU_TextInput),
                    null, 0);
            tils[i].setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
            tils[i].setBoxBackgroundColor(Color.WHITE);
            float r = 24 * d;
            tils[i].setBoxCornerRadii(r, r, r, r);
            tils[i].setBoxStrokeColor(ContextCompat.getColor(c, R.color.pacu_navy));
            tils[i].setHintEnabled(false);
            tils[i].setErrorIconDrawable(null);

            ets[i] = new TextInputEditText(tils[i].getContext());
            ets[i].setInputType(types[i]);
            ets[i].setTextColor(ContextCompat.getColor(c, R.color.pacu_navy));
            ets[i].setTextSize(15);
            ets[i].setPadding((int) (18 * d), (int) (14 * d), (int) (18 * d), (int) (14 * d));
            if (initial != null && initial[i] != null) {
                ets[i].setText(initial[i]);
                ets[i].setSelection(ets[i].getText() != null ? ets[i].getText().length() : 0);
            }
            boolean isPw = (types[i] & InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0;
            if (isPw) {
                tils[i].setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
                tils[i].setEndIconTintList(ContextCompat.getColorStateList(c, R.color.pacu_navy));
            }
            tils[i].addView(ets[i], new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            flp.topMargin = (int) (6 * d);
            root.addView(tils[i], flp);
        }

        MaterialButton[] btns = addButtonRow(c, d, root, "Batal", positive, danger);
        btns[0].setOnClickListener(v -> dlg.dismiss());
        btns[1].setOnClickListener(v -> {
            String[] vals = new String[ets.length];
            for (int i = 0; i < ets.length; i++) {
                vals[i] = ets[i].getText() == null ? "" : ets[i].getText().toString();
                tils[i].setError(null);
            }
            submit.onSubmit(vals, tils, dlg);
        });

        dlg.setContentView(root);
        dlg.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dlg.show();
    }

    public static void confirm(Context c, String title, String msg, String positive, Runnable onYes) {
        boolean isDelete = title.toLowerCase().contains("hapus") || positive.toLowerCase().contains("hapus");
        confirm(c, isDelete ? R.drawable.ic_delete : R.drawable.ic_flag, title, msg, positive, false, onYes);
    }

    public static void confirm(Context c, @DrawableRes int iconRes, String title, String msg,
                               String positive, boolean danger, Runnable onYes) {
        float d = c.getResources().getDisplayMetrics().density;
        BottomSheetDialog dlg = new BottomSheetDialog(c, R.style.Theme_PACU_BottomSheet);
        LinearLayout root = createSheetRoot(c, d);

        ImageView iv = createBadgeIcon(c, d, iconRes, danger);
        root.addView(iv, new LinearLayout.LayoutParams((int) (48 * d), (int) (48 * d)));

        TextView tvTitle = createTitle(c, title);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = (int) (14 * d);
        root.addView(tvTitle, tlp);

        if (msg != null && !msg.isEmpty()) {
            TextView tvMsg = new TextView(c);
            tvMsg.setText(msg);
            tvMsg.setTextColor(ContextCompat.getColor(c, R.color.pacu_navy_2));
            tvMsg.setTextSize(14);
            tvMsg.setLineSpacing(2 * d, 1f);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            mlp.topMargin = (int) (8 * d);
            root.addView(tvMsg, mlp);
        }

        MaterialButton[] btns = addButtonRow(c, d, root, "Batal", positive, danger);
        btns[0].setOnClickListener(v -> dlg.dismiss());
        btns[1].setOnClickListener(v -> {
            dlg.dismiss();
            onYes.run();
        });

        dlg.setContentView(root);
        dlg.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dlg.show();
    }

    public static void choice(Context c, String title, String[] items, IntConsumer onPick) {
        float d = c.getResources().getDisplayMetrics().density;
        BottomSheetDialog dlg = new BottomSheetDialog(c, R.style.Theme_PACU_BottomSheet);
        LinearLayout root = createSheetRoot(c, d);

        TextView tvTitle = createTitle(c, title);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = (int) (10 * d);
        root.addView(tvTitle, tlp);

        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView row = new TextView(c);
            row.setText(items[i]);
            row.setTextColor(ContextCompat.getColor(c, R.color.pacu_navy));
            row.setTextSize(15);
            row.setTypeface(null, android.graphics.Typeface.BOLD);
            row.setPadding((int) (16 * d), (int) (14 * d), (int) (16 * d), (int) (14 * d));
            row.setBackgroundResource(R.drawable.bg_row);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> {
                dlg.dismiss();
                onPick.accept(idx);
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = (int) (8 * d);
            root.addView(row, rlp);
        }

        MaterialButton btnCancel = new MaterialButton(
                new androidx.appcompat.view.ContextThemeWrapper(c, R.style.Widget_PACU_Button_SheetCancel),
                null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        styleCancelBtn(c, d, btnCancel, "Batal");
        btnCancel.setOnClickListener(v -> dlg.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (48 * d));
        clp.topMargin = (int) (16 * d);
        root.addView(btnCancel, clp);

        dlg.setContentView(root);
        dlg.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dlg.show();
    }

    /** Sheet menu khusus untuk opsi aktivitas lari (termasuk Hapus Aktivitas). */
    public static void activityMenu(Context c, String runTitle, Runnable onOpen, Runnable onDelete) {
        float d = c.getResources().getDisplayMetrics().density;
        BottomSheetDialog dlg = new BottomSheetDialog(c, R.style.Theme_PACU_BottomSheet);
        LinearLayout root = createSheetRoot(c, d);

        TextView tvTitle = createTitle(c, runTitle == null || runTitle.isEmpty() ? "Opsi Aktivitas" : runTitle);
        root.addView(tvTitle);

        TextView tvSub = new TextView(c);
        tvSub.setText("Pilih tindakan untuk aktivitas lari ini.");
        tvSub.setTextColor(ContextCompat.getColor(c, R.color.pacu_navy_2));
        tvSub.setTextSize(13);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = (int) (4 * d);
        slp.bottomMargin = (int) (12 * d);
        root.addView(tvSub, slp);

        root.addView(createActionRow(c, d, R.drawable.ic_map, "Lihat Detail Rute", false, () -> {
            dlg.dismiss();
            onOpen.run();
        }));

        LinearLayout delRow = createActionRow(c, d, R.drawable.ic_delete, "Hapus Aktivitas", true, () -> {
            dlg.dismiss();
            onDelete.run();
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = (int) (10 * d);
        root.addView(delRow, dlp);

        MaterialButton btnCancel = new MaterialButton(c);
        styleCancelBtn(c, d, btnCancel, "Batal");
        btnCancel.setOnClickListener(v -> dlg.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (48 * d));
        clp.topMargin = (int) (16 * d);
        root.addView(btnCancel, clp);

        dlg.setContentView(root);
        dlg.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dlg.show();
    }

    private static LinearLayout createActionRow(Context c, float d, @DrawableRes int iconRes,
                                              String text, boolean highlightDelete, Runnable onClick) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding((int) (14 * d), (int) (12 * d), (int) (14 * d), (int) (12 * d));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(16 * d);
        bg.setStroke((int) (1 * d), ContextCompat.getColor(c, R.color.pacu_grey));
        row.setBackground(bg);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        ImageView iv = new ImageView(c);
        iv.setImageResource(iconRes);
        iv.setPadding((int) (8 * d), (int) (8 * d), (int) (8 * d), (int) (8 * d));
        iv.setBackgroundResource(R.drawable.bg_badge_yellow);
        iv.setColorFilter(ContextCompat.getColor(c, R.color.pacu_navy));
        row.addView(iv, new LinearLayout.LayoutParams((int) (36 * d), (int) (36 * d)));

        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(ContextCompat.getColor(c, R.color.pacu_navy));
        tv.setTextSize(15);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart((int) (12 * d));
        row.addView(tv, tlp);

        if (highlightDelete) {
            TextView pill = new TextView(c);
            pill.setText("Hapus");
            pill.setTextColor(ContextCompat.getColor(c, R.color.pacu_navy));
            pill.setTextSize(12);
            pill.setTypeface(null, android.graphics.Typeface.BOLD);
            pill.setPadding((int) (12 * d), (int) (6 * d), (int) (12 * d), (int) (6 * d));
            GradientDrawable pbg = new GradientDrawable();
            pbg.setColor(ContextCompat.getColor(c, R.color.pacu_yellow));
            pbg.setCornerRadius(14 * d);
            pill.setBackground(pbg);
            row.addView(pill);
        }
        return row;
    }

    private static LinearLayout createSheetRoot(Context c, float d) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.bg_bottom_sheet);
        root.setPadding((int) (24 * d), (int) (12 * d), (int) (24 * d), (int) (24 * d));

        View handle = new View(c);
        handle.setBackgroundResource(R.drawable.bg_sheet_handle);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams((int) (42 * d), (int) (4 * d));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = (int) (18 * d);
        root.addView(handle, hlp);
        return root;
    }

    private static ImageView createBadgeIcon(Context c, float d, @DrawableRes int iconRes, boolean danger) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(iconRes);
        iv.setPadding((int) (10 * d), (int) (10 * d), (int) (10 * d), (int) (10 * d));
        iv.setBackgroundResource(danger ? R.drawable.bg_badge_red : R.drawable.bg_badge_yellow);
        iv.setColorFilter(ContextCompat.getColor(c, danger ? R.color.pacu_error : R.color.pacu_navy));
        return iv;
    }

    private static TextView createTitle(Context c, String title) {
        TextView tv = new TextView(c);
        tv.setText(title);
        tv.setTextColor(ContextCompat.getColor(c, R.color.pacu_navy));
        tv.setTextSize(20);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        return tv;
    }

    private static MaterialButton[] addButtonRow(Context c, float d, LinearLayout root,
                                                 String cancelText, String positiveText, boolean danger) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = (int) (22 * d);

        MaterialButton btnCancel = new MaterialButton(c);
        styleCancelBtn(c, d, btnCancel, cancelText);
        LinearLayout.LayoutParams lpLeft = new LinearLayout.LayoutParams(0, (int) (48 * d), 1f);
        lpLeft.setMarginEnd((int) (10 * d));
        row.addView(btnCancel, lpLeft);

        MaterialButton btnOk = new MaterialButton(c);
        btnOk.setText(positiveText);
        btnOk.setAllCaps(false);
        btnOk.setTextSize(15);
        btnOk.setTypeface(null, android.graphics.Typeface.BOLD);
        btnOk.setCornerRadius((int) (24 * d));
        btnOk.setInsetTop(0);
        btnOk.setInsetBottom(0);
        btnOk.setElevation(0);
        btnOk.setBackgroundTintList(ContextCompat.getColorStateList(c, danger ? R.color.pacu_error : R.color.pacu_yellow));
        btnOk.setTextColor(ContextCompat.getColor(c, danger ? R.color.white : R.color.pacu_navy));
        LinearLayout.LayoutParams lpRight = new LinearLayout.LayoutParams(0, (int) (48 * d), 1f);
        row.addView(btnOk, lpRight);

        root.addView(row, rlp);
        return new MaterialButton[]{btnCancel, btnOk};
    }

    private static void styleCancelBtn(Context c, float d, MaterialButton btn, String text) {
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextSize(15);
        btn.setTypeface(null, android.graphics.Typeface.BOLD);
        btn.setCornerRadius((int) (24 * d));
        btn.setInsetTop(0);
        btn.setInsetBottom(0);
        btn.setElevation(0);
        btn.setBackgroundTintList(ContextCompat.getColorStateList(c, R.color.white));
        btn.setStrokeColor(ContextCompat.getColorStateList(c, R.color.pacu_grey));
        btn.setStrokeWidth((int) (1.5f * d));
        btn.setTextColor(ContextCompat.getColor(c, R.color.pacu_navy));
    }
}
