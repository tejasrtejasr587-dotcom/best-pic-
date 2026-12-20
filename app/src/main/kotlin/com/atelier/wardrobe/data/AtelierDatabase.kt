package com.atelier.wardrobe.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [UserProfileEntity::class, GarmentEntity::class, SavedOutfitEntity::class, WearLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AtelierDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun garmentDao(): GarmentDao
    abstract fun savedOutfitDao(): SavedOutfitDao
    abstract fun wearLogDao(): WearLogDao

    companion object {
        @Volatile private var instance: AtelierDatabase? = null

        fun get(context: Context): AtelierDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AtelierDatabase::class.java,
                    "atelier.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
