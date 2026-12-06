package com.example.pacu;

import android.database.Cursor;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class RunDao_Impl implements RunDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<RunEntity> __insertionAdapterOfRunEntity;

  private final EntityDeletionOrUpdateAdapter<RunEntity> __deletionAdapterOfRunEntity;

  private final SharedSQLiteStatement __preparedStmtOfDeleteAll;

  public RunDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfRunEntity = new EntityInsertionAdapter<RunEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `runs` (`id`,`userUid`,`title`,`tag`,`feeling`,`note`,`locationName`,`polyline`,`media`,`mapType`,`steps`,`distanceM`,`calories`,`durationSec`,`startTime`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement, final RunEntity entity) {
        statement.bindLong(1, entity.id);
        if (entity.userUid == null) {
          statement.bindNull(2);
        } else {
          statement.bindString(2, entity.userUid);
        }
        if (entity.title == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.title);
        }
        if (entity.tag == null) {
          statement.bindNull(4);
        } else {
          statement.bindString(4, entity.tag);
        }
        if (entity.feeling == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.feeling);
        }
        if (entity.note == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.note);
        }
        if (entity.locationName == null) {
          statement.bindNull(7);
        } else {
          statement.bindString(7, entity.locationName);
        }
        if (entity.polyline == null) {
          statement.bindNull(8);
        } else {
          statement.bindString(8, entity.polyline);
        }
        if (entity.media == null) {
          statement.bindNull(9);
        } else {
          statement.bindString(9, entity.media);
        }
        statement.bindLong(10, entity.mapType);
        statement.bindLong(11, entity.steps);
        statement.bindDouble(12, entity.distanceM);
        statement.bindDouble(13, entity.calories);
        statement.bindLong(14, entity.durationSec);
        statement.bindLong(15, entity.startTime);
      }
    };
    this.__deletionAdapterOfRunEntity = new EntityDeletionOrUpdateAdapter<RunEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "DELETE FROM `runs` WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement, final RunEntity entity) {
        statement.bindLong(1, entity.id);
      }
    };
    this.__preparedStmtOfDeleteAll = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM runs WHERE userUid = ?";
        return _query;
      }
    };
  }

  @Override
  public long insert(final RunEntity run) {
    __db.assertNotSuspendingTransaction();
    __db.beginTransaction();
    try {
      final long _result = __insertionAdapterOfRunEntity.insertAndReturnId(run);
      __db.setTransactionSuccessful();
      return _result;
    } finally {
      __db.endTransaction();
    }
  }

  @Override
  public void delete(final RunEntity run) {
    __db.assertNotSuspendingTransaction();
    __db.beginTransaction();
    try {
      __deletionAdapterOfRunEntity.handle(run);
      __db.setTransactionSuccessful();
    } finally {
      __db.endTransaction();
    }
  }

  @Override
  public void deleteAll(final String uid) {
    __db.assertNotSuspendingTransaction();
    final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteAll.acquire();
    int _argIndex = 1;
    if (uid == null) {
      _stmt.bindNull(_argIndex);
    } else {
      _stmt.bindString(_argIndex, uid);
    }
    try {
      __db.beginTransaction();
      try {
        _stmt.executeUpdateDelete();
        __db.setTransactionSuccessful();
      } finally {
        __db.endTransaction();
      }
    } finally {
      __preparedStmtOfDeleteAll.release(_stmt);
    }
  }

  @Override
  public LiveData<List<RunEntity>> observeAll(final String uid) {
    final String _sql = "SELECT * FROM runs WHERE userUid = ? ORDER BY startTime DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    if (uid == null) {
      _statement.bindNull(_argIndex);
    } else {
      _statement.bindString(_argIndex, uid);
    }
    return __db.getInvalidationTracker().createLiveData(new String[] {"runs"}, false, new Callable<List<RunEntity>>() {
      @Override
      @Nullable
      public List<RunEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfUserUid = CursorUtil.getColumnIndexOrThrow(_cursor, "userUid");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfTag = CursorUtil.getColumnIndexOrThrow(_cursor, "tag");
          final int _cursorIndexOfFeeling = CursorUtil.getColumnIndexOrThrow(_cursor, "feeling");
          final int _cursorIndexOfNote = CursorUtil.getColumnIndexOrThrow(_cursor, "note");
          final int _cursorIndexOfLocationName = CursorUtil.getColumnIndexOrThrow(_cursor, "locationName");
          final int _cursorIndexOfPolyline = CursorUtil.getColumnIndexOrThrow(_cursor, "polyline");
          final int _cursorIndexOfMedia = CursorUtil.getColumnIndexOrThrow(_cursor, "media");
          final int _cursorIndexOfMapType = CursorUtil.getColumnIndexOrThrow(_cursor, "mapType");
          final int _cursorIndexOfSteps = CursorUtil.getColumnIndexOrThrow(_cursor, "steps");
          final int _cursorIndexOfDistanceM = CursorUtil.getColumnIndexOrThrow(_cursor, "distanceM");
          final int _cursorIndexOfCalories = CursorUtil.getColumnIndexOrThrow(_cursor, "calories");
          final int _cursorIndexOfDurationSec = CursorUtil.getColumnIndexOrThrow(_cursor, "durationSec");
          final int _cursorIndexOfStartTime = CursorUtil.getColumnIndexOrThrow(_cursor, "startTime");
          final List<RunEntity> _result = new ArrayList<RunEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final RunEntity _item;
            _item = new RunEntity();
            _item.id = _cursor.getLong(_cursorIndexOfId);
            if (_cursor.isNull(_cursorIndexOfUserUid)) {
              _item.userUid = null;
            } else {
              _item.userUid = _cursor.getString(_cursorIndexOfUserUid);
            }
            if (_cursor.isNull(_cursorIndexOfTitle)) {
              _item.title = null;
            } else {
              _item.title = _cursor.getString(_cursorIndexOfTitle);
            }
            if (_cursor.isNull(_cursorIndexOfTag)) {
              _item.tag = null;
            } else {
              _item.tag = _cursor.getString(_cursorIndexOfTag);
            }
            if (_cursor.isNull(_cursorIndexOfFeeling)) {
              _item.feeling = null;
            } else {
              _item.feeling = _cursor.getString(_cursorIndexOfFeeling);
            }
            if (_cursor.isNull(_cursorIndexOfNote)) {
              _item.note = null;
            } else {
              _item.note = _cursor.getString(_cursorIndexOfNote);
            }
            if (_cursor.isNull(_cursorIndexOfLocationName)) {
              _item.locationName = null;
            } else {
              _item.locationName = _cursor.getString(_cursorIndexOfLocationName);
            }
            if (_cursor.isNull(_cursorIndexOfPolyline)) {
              _item.polyline = null;
            } else {
              _item.polyline = _cursor.getString(_cursorIndexOfPolyline);
            }
            if (_cursor.isNull(_cursorIndexOfMedia)) {
              _item.media = null;
            } else {
              _item.media = _cursor.getString(_cursorIndexOfMedia);
            }
            _item.mapType = _cursor.getInt(_cursorIndexOfMapType);
            _item.steps = _cursor.getInt(_cursorIndexOfSteps);
            _item.distanceM = _cursor.getDouble(_cursorIndexOfDistanceM);
            _item.calories = _cursor.getDouble(_cursorIndexOfCalories);
            _item.durationSec = _cursor.getLong(_cursorIndexOfDurationSec);
            _item.startTime = _cursor.getLong(_cursorIndexOfStartTime);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public RunEntity getById(final long id) {
    final String _sql = "SELECT * FROM runs WHERE id = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, id);
    __db.assertNotSuspendingTransaction();
    final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
    try {
      final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
      final int _cursorIndexOfUserUid = CursorUtil.getColumnIndexOrThrow(_cursor, "userUid");
      final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
      final int _cursorIndexOfTag = CursorUtil.getColumnIndexOrThrow(_cursor, "tag");
      final int _cursorIndexOfFeeling = CursorUtil.getColumnIndexOrThrow(_cursor, "feeling");
      final int _cursorIndexOfNote = CursorUtil.getColumnIndexOrThrow(_cursor, "note");
      final int _cursorIndexOfLocationName = CursorUtil.getColumnIndexOrThrow(_cursor, "locationName");
      final int _cursorIndexOfPolyline = CursorUtil.getColumnIndexOrThrow(_cursor, "polyline");
      final int _cursorIndexOfMedia = CursorUtil.getColumnIndexOrThrow(_cursor, "media");
      final int _cursorIndexOfMapType = CursorUtil.getColumnIndexOrThrow(_cursor, "mapType");
      final int _cursorIndexOfSteps = CursorUtil.getColumnIndexOrThrow(_cursor, "steps");
      final int _cursorIndexOfDistanceM = CursorUtil.getColumnIndexOrThrow(_cursor, "distanceM");
      final int _cursorIndexOfCalories = CursorUtil.getColumnIndexOrThrow(_cursor, "calories");
      final int _cursorIndexOfDurationSec = CursorUtil.getColumnIndexOrThrow(_cursor, "durationSec");
      final int _cursorIndexOfStartTime = CursorUtil.getColumnIndexOrThrow(_cursor, "startTime");
      final RunEntity _result;
      if (_cursor.moveToFirst()) {
        _result = new RunEntity();
        _result.id = _cursor.getLong(_cursorIndexOfId);
        if (_cursor.isNull(_cursorIndexOfUserUid)) {
          _result.userUid = null;
        } else {
          _result.userUid = _cursor.getString(_cursorIndexOfUserUid);
        }
        if (_cursor.isNull(_cursorIndexOfTitle)) {
          _result.title = null;
        } else {
          _result.title = _cursor.getString(_cursorIndexOfTitle);
        }
        if (_cursor.isNull(_cursorIndexOfTag)) {
          _result.tag = null;
        } else {
          _result.tag = _cursor.getString(_cursorIndexOfTag);
        }
        if (_cursor.isNull(_cursorIndexOfFeeling)) {
          _result.feeling = null;
        } else {
          _result.feeling = _cursor.getString(_cursorIndexOfFeeling);
        }
        if (_cursor.isNull(_cursorIndexOfNote)) {
          _result.note = null;
        } else {
          _result.note = _cursor.getString(_cursorIndexOfNote);
        }
        if (_cursor.isNull(_cursorIndexOfLocationName)) {
          _result.locationName = null;
        } else {
          _result.locationName = _cursor.getString(_cursorIndexOfLocationName);
        }
        if (_cursor.isNull(_cursorIndexOfPolyline)) {
          _result.polyline = null;
        } else {
          _result.polyline = _cursor.getString(_cursorIndexOfPolyline);
        }
        if (_cursor.isNull(_cursorIndexOfMedia)) {
          _result.media = null;
        } else {
          _result.media = _cursor.getString(_cursorIndexOfMedia);
        }
        _result.mapType = _cursor.getInt(_cursorIndexOfMapType);
        _result.steps = _cursor.getInt(_cursorIndexOfSteps);
        _result.distanceM = _cursor.getDouble(_cursorIndexOfDistanceM);
        _result.calories = _cursor.getDouble(_cursorIndexOfCalories);
        _result.durationSec = _cursor.getLong(_cursorIndexOfDurationSec);
        _result.startTime = _cursor.getLong(_cursorIndexOfStartTime);
      } else {
        _result = null;
      }
      return _result;
    } finally {
      _cursor.close();
      _statement.release();
    }
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
