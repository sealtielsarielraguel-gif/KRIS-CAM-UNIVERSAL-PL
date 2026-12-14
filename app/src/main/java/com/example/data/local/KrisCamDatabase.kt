package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [CameraEntity::class, EventLogEntity::class, RecordingEntity::class],
  version = 1,
  exportSchema = false
)
abstract class KrisCamDatabase : RoomDatabase() {
  abstract fun cameraDao(): CameraDao
  abstract fun eventLogDao(): EventLogDao
  abstract fun recordingDao(): RecordingDao

  companion object {
    @Volatile
    private var INSTANCE: KrisCamDatabase? = null

    fun getInstance(context: Context): KrisCamDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          KrisCamDatabase::class.java,
          "kris_cam_universal.db"
        ).build().also { INSTANCE = it }
      }
    }
  }
}
