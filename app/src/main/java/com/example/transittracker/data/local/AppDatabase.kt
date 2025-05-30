package com.example.transittracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.transittracker.data.model.LocationData
import com.example.transittracker.utils.Constants

@Database(entities = [LocationData::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun locationDao(): LocationDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    Constants.DATABASE_NAME
                )
                // Add migrations here if schema changes in the future
                .fallbackToDestructiveMigration() // Not ideal for production, but fine for now
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
} 