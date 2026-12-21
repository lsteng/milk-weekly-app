package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ChildEntity::class, RedemptionEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class MilkWeeklyDatabase : RoomDatabase() {
    abstract fun childDao(): ChildDao
    abstract fun redemptionDao(): RedemptionDao

    companion object {
        @Volatile
        private var instance: MilkWeeklyDatabase? = null

        fun getInstance(context: Context): MilkWeeklyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MilkWeeklyDatabase::class.java,
                    "milk_weekly.db",
                ).build().also { instance = it }
            }
        }
    }
}
