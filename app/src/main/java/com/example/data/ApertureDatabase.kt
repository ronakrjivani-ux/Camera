package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [PhotoEntry::class], version = 2, exportSchema = false)
abstract class ApertureDatabase : RoomDatabase() {
    abstract fun photoDao(): PhotoDao

    companion object {
        @Volatile
        private var instance: ApertureDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE photos ADD COLUMN clarity REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE photos ADD COLUMN denoise REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE photos ADD COLUMN upscaleFactorName TEXT NOT NULL DEFAULT 'NATIVE'")
            }
        }

        fun getInstance(context: Context): ApertureDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApertureDatabase::class.java,
                    "aperture_library.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
