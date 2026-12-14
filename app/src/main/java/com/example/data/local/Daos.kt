package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CameraDao {
  @Query("SELECT * FROM cameras ORDER BY isFavorite DESC, createdAt DESC")
  fun observeAll(): Flow<List<CameraEntity>>

  @Query("SELECT * FROM cameras WHERE id = :id")
  suspend fun getById(id: Long): CameraEntity?

  @Query("SELECT * FROM cameras WHERE id = :id")
  fun observeById(id: Long): Flow<CameraEntity?>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: CameraEntity): Long

  @Update
  suspend fun update(entity: CameraEntity)

  @Query("DELETE FROM cameras WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("UPDATE cameras SET status = :status, lastLatencyMs = :latencyMs, lastCheckedAt = :checkedAt WHERE id = :id")
  suspend fun updateStatus(id: Long, status: String, latencyMs: Long?, checkedAt: Long)

  @Query("UPDATE cameras SET isFavorite = :favorite WHERE id = :id")
  suspend fun updateFavorite(id: Long, favorite: Boolean)

  @Query("UPDATE cameras SET encryptedPassword = ''")
  suspend fun clearAllPasswords()
}

@Dao
interface EventLogDao {
  @Query("SELECT * FROM event_logs ORDER BY timestamp DESC LIMIT 500")
  fun observeRecent(): Flow<List<EventLogEntity>>

  @Insert
  suspend fun insert(entity: EventLogEntity): Long

  @Query("DELETE FROM event_logs")
  suspend fun clearAll()
}

@Dao
interface RecordingDao {
  @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<RecordingEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: RecordingEntity): Long

  @Query("DELETE FROM recordings WHERE id = :id")
  suspend fun deleteById(id: Long)
}
