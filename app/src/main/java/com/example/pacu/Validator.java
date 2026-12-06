package com.example.pacu;

import android.util.Patterns;

import java.util.Locale;
import java.util.regex.Pattern;

/** Kumpulan aturan validasi. Return null = valid, selain itu = pesan error. */
public class Validator {

    private static final int USERNAME_MAX = 30;
    private static final Pattern USERNAME_CHARS = Pattern.compile("^[A-Za-z0-9._]+$");
    private static final Pattern HAS_UPPER = Pattern.compile(".*[A-Z].*");
    private static final Pattern HAS_LOWER = Pattern.compile(".*[a-z].*");
    private static final Pattern HAS_DIGIT = Pattern.compile(".*[0-9].*");
    private static final Pattern HAS_SYMBOL = Pattern.compile(".*[^A-Za-z0-9\\s].*");

    public static String checkUsername(String username) {
        if (username == null || username.isEmpty()) return "Username wajib diisi";
        if (username.length() > USERNAME_MAX) return "Username maksimal 30 karakter";
        if (!USERNAME_CHARS.matcher(username).matches())
            return "Username hanya boleh huruf, angka, titik (.), dan underscore (_), tanpa spasi";
        if (username.contains("..")) return "Username tidak boleh punya dua titik berurutan";
        if (username.endsWith(".")) return "Username tidak boleh diakhiri titik";
        String sisa = username.substring(1); // semua huruf setelah huruf pertama
        if (!sisa.equals(sisa.toLowerCase(Locale.ROOT)))
            return "Huruf kapital hanya boleh di huruf pertama";
        return null;
    }

    public static String checkEmail(String email) {
        if (email == null || email.isEmpty()) return "Email wajib diisi";
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches())
            return "Format email tidak valid, contoh: nama@gmail.com";
        return null;
    }

    /** Aturan password untuk DAFTAR (ketat). */
    public static String checkPassword(String password) {
        if (password == null || password.isEmpty()) return "Password wajib diisi";
        if (password.length() < 8) return "Password minimal 8 karakter";
        if (!HAS_UPPER.matcher(password).matches()) return "Password harus punya minimal 1 huruf besar";
        if (!HAS_LOWER.matcher(password).matches()) return "Password harus punya minimal 1 huruf kecil";
        if (!HAS_DIGIT.matcher(password).matches()) return "Password harus punya minimal 1 angka";
        if (!HAS_SYMBOL.matcher(password).matches()) return "Password harus punya minimal 1 simbol (contoh: ! @ # _)";
        return null;
    }

    /** Untuk LOGIN: cukup tidak kosong (aturan ketat hanya saat membuat password). */
    public static String checkLoginPassword(String password) {
        if (password == null || password.isEmpty()) return "Password wajib diisi";
        return null;
    }
}
