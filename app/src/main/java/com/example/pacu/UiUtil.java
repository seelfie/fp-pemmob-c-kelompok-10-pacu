package com.example.pacu;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import com.google.android.material.textfield.TextInputLayout;

/** Fungsi bantu UI yang dipakai banyak layar. */
public class UiUtil {

    /** Satu aturan validasi: terima teks, balikin pesan error (atau null). */
    public interface Rule {
        String check(String input);
    }

    /** Munculkan/hilangkan pesan error saat pengguna mengetik. */
    public static void liveValidate(TextInputLayout layout, EditText editText, Rule rule) {
        editText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (s.length() == 0) {
                    layout.setError(null); // kolom kosong: jangan cerewet dulu
                } else {
                    layout.setError(rule.check(s.toString().trim()));
                }
            }
        });
    }

    public static String text(EditText et) {
        return et.getText() == null ? "" : et.getText().toString();
    }
}
