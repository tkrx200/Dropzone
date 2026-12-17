package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [TransferHistoryEntity::class], version = 1, exportSchema = false)
abstract class DropzoneDatabase : RoomDatabase() {
  abstract fun transferHistoryDao(): TransferHistoryDao

  companion object {
    @Volatile private var INSTANCE: DropzoneDatabase? = null

    fun getInstance(context: Context): DropzoneDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                DropzoneDatabase::class.java,
                "dropzone_history.db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
