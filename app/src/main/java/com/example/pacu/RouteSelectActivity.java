package com.example.pacu;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pacu.databinding.ActivityRouteSelectBinding;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.gms.tasks.Tasks;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pilih rute awal/akhir lewat search bar dengan rekomendasi lokasi (seperti Google Maps)
 * maupun langsung ketuk / geser pin di peta, lalu hitung rute lewat Google Routes API.
 */
public class RouteSelectActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String MY_LOC = "Lokasi saya";
    private enum Target { START, END }

    private ActivityRouteSelectBinding b;
    private GoogleMap map;
    private Marker startMarker, endMarker;
    private Polyline routePolyline;

    private double weight = 60;
    private int paceSec = 420; // default 7:00 /km
    private String routeEnc;
    private double routeDistM;

    private LatLng startLatLng, endLatLng, myCurrentLatLng;
    private Target pickTarget = Target.END;
    private Target activeSearchField = Target.END;
    private boolean suppressTextEvents = false;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;
    private final AtomicInteger searchSeq = new AtomicInteger(0);
    private SuggestionAdapter suggestionAdapter;

    private final ActivityResultLauncher<String> permLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok -> {
                if (ok) initUserLocationOnMap();
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityRouteSelectBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        weight = getIntent().getDoubleExtra("weight", 60);

        SupportMapFragment mf = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        if (mf != null) mf.getMapAsync(this);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }

        suggestionAdapter = new SuggestionAdapter(this::onSuggestionClicked);
        b.rvSuggestions.setLayoutManager(new LinearLayoutManager(this));
        b.rvSuggestions.setAdapter(suggestionAdapter);

        b.btnBack.setOnClickListener(v -> finish());
        b.btnMyLoc.setOnClickListener(v -> selectMyLocationAsStart());
        b.btnPickStartOnMap.setOnClickListener(v -> setPickTarget(Target.START));
        b.btnPickEndOnMap.setOnClickListener(v -> setPickTarget(Target.END));

        b.btnPaceMinus.setOnClickListener(v -> {
            paceSec = Math.max(180, paceSec - 15);
            refreshEstimate();
        });
        b.btnPacePlus.setOnClickListener(v -> {
            paceSec = Math.min(900, paceSec + 15);
            refreshEstimate();
        });
        b.btnGo.setOnClickListener(v -> {
            hideSuggestions();
            hideKeyboard();
            if (routeEnc == null) computeRoute();
            else openMap();
        });

        setupSearchField(b.etStart, Target.START);
        setupSearchField(b.etEnd, Target.END);
        setPickTarget(Target.END);
        refreshEstimate();
    }

    private void setupSearchField(EditText et, Target field) {
        et.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                activeSearchField = field;
                setPickTarget(field);
                String q = et.getText().toString().trim();
                if (q.length() >= 2 && !q.equalsIgnoreCase(MY_LOC)) {
                    scheduleSearch(q, field);
                } else {
                    hideSuggestions();
                }
            }
        });
        et.setOnClickListener(v -> {
            activeSearchField = field;
            setPickTarget(field);
        });
        et.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                hideSuggestions();
                hideKeyboard();
                if (!b.etEnd.getText().toString().trim().isEmpty()) computeRoute();
                return true;
            }
            return false;
        });
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable e) {
                if (suppressTextEvents) return;
                invalidateRoute();
                if (field == Target.START) startLatLng = null;
                else endLatLng = null;

                String q = e.toString().trim();
                if (q.length() < 2 || q.equalsIgnoreCase(MY_LOC)) {
                    if (pendingSearch != null) searchHandler.removeCallbacks(pendingSearch);
                    hideSuggestions();
                    return;
                }
                activeSearchField = field;
                scheduleSearch(q, field);
            }
        });
    }

    private void setPickTarget(Target target) {
        pickTarget = target;
        if (target == Target.START) {
            b.btnPickStartOnMap.setBackgroundResource(R.drawable.bg_badge_yellow);
            b.btnPickEndOnMap.setBackgroundResource(R.drawable.bg_row);
            b.tvMapHint.setText("Ketuk peta: Rute Awal");
        } else {
            b.btnPickStartOnMap.setBackgroundResource(R.drawable.bg_row);
            b.btnPickEndOnMap.setBackgroundResource(R.drawable.bg_badge_yellow);
            b.tvMapHint.setText("Ketuk peta: Rute Akhir");
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        map = googleMap;
        map.getUiSettings().setZoomControlsEnabled(false);
        map.getUiSettings().setMyLocationButtonEnabled(false);
        map.setPadding(0, 420, 0, 320);

        // Default kamera ke Indonesia / Surabaya sebelum lokasi GPS didapat
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(-7.2575, 112.7521), 13f));
        initUserLocationOnMap();

        map.setOnMapClickListener(latLng -> {
            hideSuggestions();
            hideKeyboard();
            applyPointFromMap(pickTarget, latLng, true);
        });

        map.setOnMarkerDragListener(new GoogleMap.OnMarkerDragListener() {
            @Override public void onMarkerDragStart(@NonNull Marker marker) { hideSuggestions(); }
            @Override public void onMarkerDrag(@NonNull Marker marker) { }
            @Override public void onMarkerDragEnd(@NonNull Marker marker) {
                if (marker.equals(startMarker)) {
                    applyPointFromMap(Target.START, marker.getPosition(), false);
                } else if (marker.equals(endMarker)) {
                    applyPointFromMap(Target.END, marker.getPosition(), false);
                }
            }
        });
    }

    @SuppressLint("MissingPermission")
    private void initUserLocationOnMap() {
        if (map == null || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) return;
        map.setMyLocationEnabled(true);
        LocationServices.getFusedLocationProviderClient(this)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(loc -> {
                    if (loc == null) return;
                    myCurrentLatLng = new LatLng(loc.getLatitude(), loc.getLongitude());
                    if (startLatLng == null && MY_LOC.equalsIgnoreCase(b.etStart.getText().toString().trim())) {
                        startLatLng = myCurrentLatLng;
                        updateMarker(Target.START, startLatLng, "Rute Awal (Lokasi Saya)");
                    }
                    if (endLatLng == null) {
                        map.animateCamera(CameraUpdateFactory.newLatLngZoom(myCurrentLatLng, 15f));
                    }
                });
    }

    private void selectMyLocationAsStart() {
        hideSuggestions();
        hideKeyboard();
        setTextQuietly(b.etStart, MY_LOC);
        invalidateRoute();
        if (myCurrentLatLng != null) {
            startLatLng = myCurrentLatLng;
            updateMarker(Target.START, startLatLng, "Rute Awal (Lokasi Saya)");
            if (map != null) map.animateCamera(CameraUpdateFactory.newLatLngZoom(startLatLng, 15f));
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            return;
        }
        b.tvStatus.setVisibility(View.GONE);
        LocationServices.getFusedLocationProviderClient(this)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(loc -> {
                    if (loc == null) {
                        showError("Lokasi GPS belum tersedia");
                        return;
                    }
                    myCurrentLatLng = new LatLng(loc.getLatitude(), loc.getLongitude());
                    startLatLng = myCurrentLatLng;
                    updateMarker(Target.START, startLatLng, "Rute Awal (Lokasi Saya)");
                    if (map != null) map.animateCamera(CameraUpdateFactory.newLatLngZoom(startLatLng, 15f));
                });
    }

    private void applyPointFromMap(Target target, LatLng latLng, boolean autoSwitchNext) {
        invalidateRoute();
        b.tvStatus.setVisibility(View.GONE);
        if (target == Target.START) {
            startLatLng = latLng;
            updateMarker(Target.START, latLng, "Rute Awal");
            setTextQuietly(b.etStart, String.format(Locale.US, "%.5f, %.5f", latLng.latitude, latLng.longitude));
            reverseGeocodeIntoField(latLng, b.etStart);
            if (autoSwitchNext && endLatLng == null) setPickTarget(Target.END);
        } else {
            endLatLng = latLng;
            updateMarker(Target.END, latLng, "Rute Akhir");
            setTextQuietly(b.etEnd, String.format(Locale.US, "%.5f, %.5f", latLng.latitude, latLng.longitude));
            reverseGeocodeIntoField(latLng, b.etEnd);
        }
    }

    private void reverseGeocodeIntoField(LatLng latLng, EditText targetField) {
        new Thread(() -> {
            String label = detailedPlaceName(latLng.latitude, latLng.longitude);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                setTextQuietly(targetField, label);
            });
        }).start();
    }

    private String detailedPlaceName(double lat, double lng) {
        try {
            List<Address> list = new Geocoder(this, new Locale("id", "ID")).getFromLocation(lat, lng, 1);
            if (list != null && !list.isEmpty()) {
                Address a = list.get(0);
                String line0 = a.getAddressLine(0);
                if (line0 != null && !line0.trim().isEmpty()) {
                    String[] parts = line0.split(",");
                    if (parts.length >= 2) return parts[0].trim() + ", " + parts[1].trim();
                    return line0.trim();
                }
            }
        } catch (Exception ignored) { }
        return GeoUtil.placeName(this, lat, lng);
    }

    private void updateMarker(Target target, LatLng latLng, String title) {
        if (map == null || latLng == null) return;
        if (target == Target.START) {
            if (startMarker != null) startMarker.remove();
            startMarker = map.addMarker(new MarkerOptions()
                    .position(latLng)
                    .title(title)
                    .draggable(true)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
        } else {
            if (endMarker != null) endMarker.remove();
            endMarker = map.addMarker(new MarkerOptions()
                    .position(latLng)
                    .title(title)
                    .draggable(true)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
        }
    }

    private void setTextQuietly(EditText et, String text) {
        suppressTextEvents = true;
        et.setText(text);
        et.setSelection(text.length());
        suppressTextEvents = false;
    }

    private void invalidateRoute() {
        routeEnc = null;
        if (routePolyline != null) {
            routePolyline.remove();
            routePolyline = null;
        }
        b.cardEstimate.setVisibility(View.GONE);
        b.btnGo.setText("Hitung Rute");
    }

    private void scheduleSearch(String query, Target field) {
        if (pendingSearch != null) searchHandler.removeCallbacks(pendingSearch);
        final int reqId = searchSeq.incrementAndGet();
        b.cardSuggestions.setVisibility(View.VISIBLE);
        b.tvSearchingHint.setVisibility(View.VISIBLE);
        pendingSearch = () -> new Thread(() -> {
            List<PlaceSuggestion> results = fetchLocationSuggestions(query);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || reqId != searchSeq.get()) return;
                b.tvSearchingHint.setVisibility(View.GONE);
                if (results.isEmpty() || activeSearchField != field) {
                    hideSuggestions();
                } else {
                    suggestionAdapter.submit(results);
                    b.cardSuggestions.setVisibility(View.VISIBLE);
                }
            });
        }).start();
        searchHandler.postDelayed(pendingSearch, 320);
    }

    private List<PlaceSuggestion> fetchLocationSuggestions(String query) {
        List<PlaceSuggestion> out = fetchGooglePlacesAutocomplete(query);
        if (!out.isEmpty()) return out;
        out = fetchNominatimSuggestions(query);
        if (!out.isEmpty()) return out;
        return fetchGeocoderSuggestions(query);
    }

    private List<PlaceSuggestion> fetchGooglePlacesAutocomplete(String query) {
        List<PlaceSuggestion> out = new ArrayList<>();
        if (BuildConfig.MAPS_API_KEY == null || BuildConfig.MAPS_API_KEY.isEmpty()) return out;
        try {
            JSONObject body = new JSONObject()
                    .put("input", query)
                    .put("languageCode", "id")
                    .put("regionCode", "ID");
            LatLng bias = myCurrentLatLng != null ? myCurrentLatLng : new LatLng(-7.2575, 112.7521);
            body.put("locationBias", new JSONObject().put("circle", new JSONObject()
                    .put("center", new JSONObject()
                            .put("latitude", bias.latitude)
                            .put("longitude", bias.longitude))
                    .put("radius", 30000.0)));

            HttpURLConnection c = (HttpURLConnection) new URL("https://places.googleapis.com/v1/places:autocomplete").openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(4500);
            c.setReadTimeout(4500);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("X-Goog-Api-Key", BuildConfig.MAPS_API_KEY);
            c.setDoOutput(true);
            try (OutputStream os = c.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (c.getResponseCode() >= 400) return out;

            BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);

            JSONArray arr = new JSONObject(sb.toString()).optJSONArray("suggestions");
            if (arr == null) return out;
            for (int i = 0; i < arr.length() && out.size() < 5; i++) {
                JSONObject pred = arr.getJSONObject(i).optJSONObject("placePrediction");
                if (pred == null) continue;
                String placeId = pred.optString("placeId", "");
                JSONObject sf = pred.optJSONObject("structuredFormat");
                String title = sf != null && sf.optJSONObject("mainText") != null
                        ? sf.optJSONObject("mainText").optString("text", "")
                        : "";
                String sub = sf != null && sf.optJSONObject("secondaryText") != null
                        ? sf.optJSONObject("secondaryText").optString("text", "")
                        : "";
                if (title.isEmpty() && pred.optJSONObject("text") != null) {
                    title = pred.optJSONObject("text").optString("text", "");
                }
                if (!title.isEmpty() && !placeId.isEmpty()) {
                    out.add(new PlaceSuggestion(title, sub, placeId, null));
                }
            }
        } catch (Exception ignored) { }
        return out;
    }

    private LatLng fetchGooglePlaceLatLng(String placeId) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(
                    "https://places.googleapis.com/v1/places/" + URLEncoder.encode(placeId, "UTF-8")).openConnection();
            c.setRequestMethod("GET");
            c.setConnectTimeout(4500);
            c.setReadTimeout(4500);
            c.setRequestProperty("X-Goog-Api-Key", BuildConfig.MAPS_API_KEY);
            c.setRequestProperty("X-Goog-FieldMask", "location");
            if (c.getResponseCode() >= 400) return null;

            BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            JSONObject loc = new JSONObject(sb.toString()).optJSONObject("location");
            if (loc == null) return null;
            return new LatLng(loc.getDouble("latitude"), loc.getDouble("longitude"));
        } catch (Exception ignored) {
            return null;
        }
    }

    private List<PlaceSuggestion> fetchNominatimSuggestions(String query) {
        List<PlaceSuggestion> out = new ArrayList<>();
        try {
            String urlStr = "https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=5&accept-language=id&countrycodes=id&q="
                    + URLEncoder.encode(query, "UTF-8");
            if (myCurrentLatLng != null) {
                double d = 0.25;
                urlStr += String.format(Locale.US, "&viewbox=%.4f,%.4f,%.4f,%.4f",
                        myCurrentLatLng.longitude - d, myCurrentLatLng.latitude + d,
                        myCurrentLatLng.longitude + d, myCurrentLatLng.latitude - d);
            }
            HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
            c.setRequestMethod("GET");
            c.setConnectTimeout(4500);
            c.setReadTimeout(4500);
            c.setRequestProperty("User-Agent", "PACU-RunningApp-Android/1.0");
            if (c.getResponseCode() >= 400) return out;

            BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);

            JSONArray arr = new JSONArray(sb.toString());
            for (int i = 0; i < arr.length() && out.size() < 5; i++) {
                JSONObject o = arr.getJSONObject(i);
                double lat = o.getDouble("lat");
                double lon = o.getDouble("lon");
                String display = o.optString("display_name", "");
                String name = o.optString("name", "");
                if (name.isEmpty() && !display.isEmpty()) {
                    int idx = display.indexOf(',');
                    name = idx > 0 ? display.substring(0, idx).trim() : display;
                }
                String sub = display.startsWith(name + ",")
                        ? display.substring(name.length() + 1).trim()
                        : display;
                out.add(new PlaceSuggestion(name, sub, null, new LatLng(lat, lon)));
            }
        } catch (Exception ignored) { }
        return out;
    }

    private List<PlaceSuggestion> fetchGeocoderSuggestions(String query) {
        List<PlaceSuggestion> out = new ArrayList<>();
        try {
            List<Address> list = new Geocoder(this, new Locale("id", "ID")).getFromLocationName(query, 5);
            if (list == null) return out;
            for (Address a : list) {
                String full = a.getAddressLine(0);
                String title = a.getFeatureName() != null ? a.getFeatureName()
                        : (full != null ? full : query);
                String sub = full != null ? full : "";
                out.add(new PlaceSuggestion(title, sub, null, new LatLng(a.getLatitude(), a.getLongitude())));
            }
        } catch (Exception ignored) { }
        return out;
    }

    private void onSuggestionClicked(PlaceSuggestion item) {
        final Target field = activeSearchField;
        hideSuggestions();
        hideKeyboard();
        invalidateRoute();
        b.tvStatus.setVisibility(View.GONE);

        String displayLabel = item.subtitle != null && !item.subtitle.isEmpty()
                ? item.title + ", " + item.subtitle
                : item.title;
        EditText targetEt = field == Target.START ? b.etStart : b.etEnd;
        setTextQuietly(targetEt, displayLabel);

        if (item.latLng != null) {
            applyResolvedSuggestion(field, item.title, item.latLng);
        } else if (item.placeId != null) {
            new Thread(() -> {
                LatLng ll = fetchGooglePlaceLatLng(item.placeId);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (ll != null) applyResolvedSuggestion(field, item.title, ll);
                    else showError("Gagal mengambil koordinat lokasi tersebut");
                });
            }).start();
        }
    }

    private void applyResolvedSuggestion(Target field, String title, LatLng ll) {
        if (field == Target.START) {
            startLatLng = ll;
            updateMarker(Target.START, ll, title);
        } else {
            endLatLng = ll;
            updateMarker(Target.END, ll, title);
        }
        if (map != null) map.animateCamera(CameraUpdateFactory.newLatLngZoom(ll, 15.5f));
    }

    private void hideSuggestions() {
        b.cardSuggestions.setVisibility(View.GONE);
        b.tvSearchingHint.setVisibility(View.GONE);
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
        }
    }

    private void showError(String msg) {
        b.tvStatus.setText(msg);
        b.tvStatus.setVisibility(View.VISIBLE);
    }

    private void refreshEstimate() {
        b.tvPace.setText(Fmt.pace(paceSec) + " /km");
        if (routeEnc != null) {
            b.tvDist.setText(String.format(Locale.US, "%.2f km", routeDistM / 1000.0));
            long min = Math.round(routeDistM / 1000.0 * paceSec / 60.0);
            b.tvTime.setText("± " + min + " menit");
        }
    }

    private void computeRoute() {
        String s = b.etStart.getText().toString().trim();
        String e = b.etEnd.getText().toString().trim();
        if (e.isEmpty() && endLatLng == null) {
            showError("Isi atau ketuk titik rute akhir di peta dulu");
            return;
        }
        if (s.isEmpty() && startLatLng == null) {
            s = MY_LOC;
            setTextQuietly(b.etStart, s);
        }

        final String startText = s;
        final String endText = e;
        final LatLng fixedStart = startLatLng;
        final LatLng fixedEnd = endLatLng;

        b.tvStatus.setVisibility(View.GONE);
        b.btnGo.setEnabled(false);
        b.btnGo.setText("Menghitung...");

        new Thread(() -> {
            String error = null;
            LatLng aLl = fixedStart;
            LatLng zLl = fixedEnd;
            try {
                if (aLl == null) aLl = resolve(startText);
                if (zLl == null) zLl = resolve(endText);
                if (aLl == null) error = "Rute awal tidak ditemukan";
                else if (zLl == null) error = "Rute akhir tidak ditemukan";
                else error = callRoutesApi(new double[]{aLl.latitude, aLl.longitude}, new double[]{zLl.latitude, zLl.longitude});
            } catch (Exception ex) {
                error = "Gagal menghitung rute: " + ex.getMessage();
            }
            final String err = error;
            final LatLng finalA = aLl;
            final LatLng finalZ = zLl;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                b.btnGo.setEnabled(true);
                if (err != null) {
                    showError(err);
                    b.btnGo.setText("Hitung Rute");
                    return;
                }
                startLatLng = finalA;
                endLatLng = finalZ;
                updateMarker(Target.START, finalA, "Rute Awal");
                updateMarker(Target.END, finalZ, "Rute Akhir");
                drawRoutePreview();
                b.cardEstimate.setVisibility(View.VISIBLE);
                b.btnGo.setText("Mulai Lari dengan Rute");
                refreshEstimate();
            });
        }).start();
    }

    private void drawRoutePreview() {
        if (map == null || routeEnc == null) return;
        if (routePolyline != null) routePolyline.remove();
        List<LatLng> pts = GeoUtil.toLatLng(GeoUtil.decodeGooglePolyline(routeEnc));
        if (pts.isEmpty()) return;
        routePolyline = map.addPolyline(new PolylineOptions()
                .addAll(pts)
                .width(12f)
                .color(ContextCompat.getColor(this, R.color.pacu_navy)));
        LatLngBounds.Builder builder = LatLngBounds.builder();
        for (LatLng p : pts) builder.include(p);
        try {
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 120));
        } catch (Exception ignored) { }
    }

    /** Teks alamat -> koordinat (jalan di background thread). */
    private LatLng resolve(String text) throws Exception {
        if (text.equalsIgnoreCase(MY_LOC)) {
            if (myCurrentLatLng != null) return myCurrentLatLng;
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
                return null;
            Location l = Tasks.await(LocationServices.getFusedLocationProviderClient(this)
                    .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null));
            if (l == null) return null;
            myCurrentLatLng = new LatLng(l.getLatitude(), l.getLongitude());
            return myCurrentLatLng;
        }
        List<Address> r = new Geocoder(this, new Locale("id", "ID")).getFromLocationName(text, 1);
        if (r != null && !r.isEmpty()) return new LatLng(r.get(0).getLatitude(), r.get(0).getLongitude());

        List<PlaceSuggestion> nom = fetchNominatimSuggestions(text);
        if (!nom.isEmpty() && nom.get(0).latLng != null) return nom.get(0).latLng;
        return null;
    }

    /** Return null kalau sukses, atau pesan error. Coba Google Routes API lalu fallback ke OSRM pedestrian routing. */
    private String callRoutesApi(double[] a, double[] z) throws Exception {
        try {
            JSONObject body = new JSONObject()
                    .put("origin", new JSONObject().put("location", new JSONObject().put("latLng",
                            new JSONObject().put("latitude", a[0]).put("longitude", a[1]))))
                    .put("destination", new JSONObject().put("location", new JSONObject().put("latLng",
                            new JSONObject().put("latitude", z[0]).put("longitude", z[1]))))
                    .put("travelMode", "WALK");

            HttpURLConnection c = (HttpURLConnection) new URL("https://routes.googleapis.com/directions/v2:computeRoutes").openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(5000);
            c.setReadTimeout(5000);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("X-Goog-Api-Key", BuildConfig.MAPS_API_KEY);
            c.setRequestProperty("X-Goog-FieldMask", "routes.distanceMeters,routes.duration,routes.polyline.encodedPolyline");
            c.setDoOutput(true);
            try (OutputStream os = c.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = c.getResponseCode();
            if (code < 400) {
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                JSONArray routes = new JSONObject(sb.toString()).optJSONArray("routes");
                if (routes != null && routes.length() > 0) {
                    JSONObject r0 = routes.getJSONObject(0);
                    routeDistM = r0.optDouble("distanceMeters", 0);
                    routeEnc = r0.getJSONObject("polyline").getString("encodedPolyline");
                    return null;
                }
            }
        } catch (Exception ignored) { }

        // Fallback ke OSRM pedestrian routing (tidak membutuhkan Google Routes API key)
        String osrmUrl = String.format(Locale.US,
                "https://router.project-osrm.org/route/v1/foot/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=polyline",
                a[1], a[0], z[1], z[0]);
        HttpURLConnection oc = (HttpURLConnection) new URL(osrmUrl).openConnection();
        oc.setRequestMethod("GET");
        oc.setConnectTimeout(6000);
        oc.setReadTimeout(6000);
        oc.setRequestProperty("User-Agent", "PACU-RunningApp-Android/1.0");
        int oCode = oc.getResponseCode();
        BufferedReader obr = new BufferedReader(new InputStreamReader(
                oCode >= 400 ? oc.getErrorStream() : oc.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder osb = new StringBuilder();
        String oLine;
        while ((oLine = obr.readLine()) != null) osb.append(oLine);

        if (oCode < 400) {
            JSONObject obj = new JSONObject(osb.toString());
            if ("Ok".equalsIgnoreCase(obj.optString("code"))) {
                JSONArray routes = obj.optJSONArray("routes");
                if (routes != null && routes.length() > 0) {
                    JSONObject r0 = routes.getJSONObject(0);
                    routeDistM = r0.optDouble("distance", 0);
                    routeEnc = r0.getString("geometry");
                    return null;
                }
            }
        }
        return "Rute darat tidak ditemukan antara kedua titik tersebut";
    }

    private void openMap() {
        Intent i = new Intent(this, RunActivity.class);
        i.putExtra("route", routeEnc);
        i.putExtra("weight", weight);
        startActivity(i);
        finish();
    }

    private static final class PlaceSuggestion {
        final String title;
        final String subtitle;
        final String placeId;
        final LatLng latLng;

        PlaceSuggestion(String title, String subtitle, String placeId, LatLng latLng) {
            this.title = title;
            this.subtitle = subtitle;
            this.placeId = placeId;
            this.latLng = latLng;
        }
    }

    private interface OnSuggestionClickListener {
        void onClick(PlaceSuggestion item);
    }

    private static final class SuggestionAdapter extends RecyclerView.Adapter<SuggestionAdapter.VH> {
        private final List<PlaceSuggestion> items = new ArrayList<>();
        private final OnSuggestionClickListener listener;

        SuggestionAdapter(OnSuggestionClickListener listener) {
            this.listener = listener;
        }

        void submit(List<PlaceSuggestion> next) {
            items.clear();
            items.addAll(next);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_place_suggestion, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            PlaceSuggestion item = items.get(position);
            h.title.setText(item.title);
            if (item.subtitle == null || item.subtitle.isEmpty()) {
                h.subtitle.setVisibility(View.GONE);
            } else {
                h.subtitle.setVisibility(View.VISIBLE);
                h.subtitle.setText(item.subtitle);
            }
            h.itemView.setOnClickListener(v -> listener.onClick(item));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static final class VH extends RecyclerView.ViewHolder {
            final TextView title, subtitle;

            VH(@NonNull View v) {
                super(v);
                title = v.findViewById(R.id.tvPlaceTitle);
                subtitle = v.findViewById(R.id.tvPlaceSubtitle);
            }
        }
    }
}
