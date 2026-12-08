package com.example.pacu;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Satu baris = satu aktivitas lari yang sudah disimpan. */
@Entity(tableName = "runs")
public class RunEntity {
    @PrimaryKey(autoGenerate = true) public long id;
    public String userUid, title, tag, feeling, note, locationName;
    public String polyline;   // "lat,lng;lat,lng;..."
    public String media;      // uri dipisah "|"
    public int mapType;       // indeks tipe peta
    public int steps;
    public double distanceM, calories;
    public long durationSec, startTime;

    public double paceSecPerKm() {
        return distanceM > 10 ? durationSec / (distanceM / 1000.0) : 0;
    }
    public double distanceKm() { return distanceM / 1000.0; }
}
