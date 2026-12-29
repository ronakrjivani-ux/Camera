package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [PhotoEntry::class], version = 1, exportSchema = false)
abstract class ApertureDatabase : RoomDatabase() {
    abstract fun photoDao(): PhotoDao

    companion object {
        @Volatile
        private var instance: ApertureDatabase? = null

        fun getInstance(context: Context): ApertureDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApertureDatabase::class.java,
                    "aperture_library.db",
                ).build().also { instance = it }
            }
    }
}
