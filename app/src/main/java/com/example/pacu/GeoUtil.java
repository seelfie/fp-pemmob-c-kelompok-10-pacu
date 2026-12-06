package com.example.pacu;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;

import com.google.android.gms.maps.model.LatLng;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GeoUtil {

    /** Jarak dua titik (meter) dengan rumus haversine. */
    public static double dist(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371000;
        double dLat = Math.toRadians(lat2 - lat1), dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /** Daftar titik -> teks "lat,lng;lat,lng" untuk disimpan di Room. */
    public static String encode(List<double[]> pts) {
        StringBuilder sb = new StringBuilder();
        for (double[] p : pts) {
            if (sb.length() > 0) sb.append(';');
            sb.append(String.format(Locale.US, "%.6f,%.6f", p[0], p[1]));
        }
        return sb.toString();
    }

    public static List<double[]> decode(String s) {
        List<double[]> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        for (String part : s.split(";")) {
            String[] ll = part.split(",");
            if (ll.length == 2) out.add(new double[]{Double.parseDouble(ll[0]), Double.parseDouble(ll[1])});
        }
        return out;
    }

    /** Decode polyline format Google (hasil Routes API). */
    public static List<double[]> decodeGooglePolyline(String enc) {
        List<double[]> out = new ArrayList<>();
        int index = 0, len = enc.length(), lat = 0, lng = 0;
        while (index < len) {
            int b, shift = 0, result = 0;
            do { b = enc.charAt(index++) - 63; result |= (b & 0x1f) << shift; shift += 5; } while (b >= 0x20);
            lat += ((result & 1) != 0) ? ~(result >> 1) : (result >> 1);
            shift = 0; result = 0;
            do { b = enc.charAt(index++) - 63; result |= (b & 0x1f) << shift; shift += 5; } while (b >= 0x20);
            lng += ((result & 1) != 0) ? ~(result >> 1) : (result >> 1);
            out.add(new double[]{lat / 1e5, lng / 1e5});
        }
        return out;
    }

    public static List<LatLng> toLatLng(List<double[]> pts) {
        List<LatLng> out = new ArrayList<>(pts.size());
        for (double[] p : pts) out.add(new LatLng(p[0], p[1]));
        return out;
    }

    /** Nama tempat dari koordinat (panggil di background thread). */
    public static String placeName(Context c, double lat, double lng) {
        try {
            List<Address> l = new Geocoder(c, new Locale("id", "ID")).getFromLocation(lat, lng, 1);
            if (l != null && !l.isEmpty()) {
                Address a = l.get(0);
                String p1 = a.getSubLocality() != null ? a.getSubLocality() : a.getLocality();
                String p2 = a.getAdminArea();
                if (p1 != null && p2 != null) return p1 + ", " + p2;
                if (p1 != null) return p1;
                if (p2 != null) return p2;
            }
        } catch (Exception ignored) { }
        return String.format(Locale.US, "%.4f, %.4f", lat, lng);
    }
}
