package com.example.pacu;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(entities = {RunEntity.class}, version = 1, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    public abstract RunDao runDao();

    private static volatile AppDatabase instance;
    /** Room tidak boleh dipanggil di main thread, jadi tulis/hapus lewat executor ini. */
    public static final ExecutorService io = Executors.newSingleThreadExecutor();

    public static AppDatabase get(Context c) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(c.getApplicationContext(), AppDatabase.class, "pacu.db").build();
                }
            }
        }
        return instance;
    }
}
