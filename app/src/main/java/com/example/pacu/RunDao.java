package com.example.pacu;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface RunDao {
    @Insert long insert(RunEntity run);
    @Delete void delete(RunEntity run);

    @Query("SELECT * FROM runs WHERE userUid = :uid ORDER BY startTime DESC")
    LiveData<List<RunEntity>> observeAll(String uid);

    @Query("SELECT * FROM runs WHERE id = :id LIMIT 1")
    RunEntity getById(long id);

    @Query("DELETE FROM runs WHERE userUid = :uid")
    void deleteAll(String uid);
}
