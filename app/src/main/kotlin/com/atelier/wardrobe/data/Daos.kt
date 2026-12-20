package com.atelier.wardrobe.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Query("SELECT * FROM user_profile WHERE email = :email LIMIT 1")
    suspend fun byEmail(email: String): UserProfileEntity?

    @Query("SELECT * FROM user_profile ORDER BY createdAt ASC")
    suspend fun all(): List<UserProfileEntity>

    @Query("SELECT * FROM user_profile ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<UserProfileEntity>>
}

@Dao
interface GarmentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(garment: GarmentEntity): Long

    @Query("SELECT * FROM garment WHERE ownerEmail = :email ORDER BY createdAt DESC")
    fun observeFor(email: String): Flow<List<GarmentEntity>>

    @Query("SELECT * FROM garment WHERE ownerEmail = :email ORDER BY createdAt DESC")
    suspend fun allFor(email: String): List<GarmentEntity>

    @Query("SELECT * FROM garment WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): GarmentEntity?

    @Query("DELETE FROM garment WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE garment SET laundryStatus = :status WHERE id = :id")
    suspend fun setLaundry(id: Long, status: String)
}

@Dao
interface SavedOutfitDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(outfit: SavedOutfitEntity): Long

    @Query("SELECT * FROM saved_outfit WHERE ownerEmail = :email ORDER BY savedAt DESC")
    fun observeFor(email: String): Flow<List<SavedOutfitEntity>>

    @Query("DELETE FROM saved_outfit WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface WearLogDao {
    @Insert
    suspend fun insert(log: WearLogEntity)

    @Query("SELECT * FROM wear_log WHERE ownerEmail = :email ORDER BY wornAt DESC")
    suspend fun allFor(email: String): List<WearLogEntity>

    @Query("SELECT * FROM wear_log WHERE ownerEmail = :email ORDER BY wornAt DESC")
    fun observeFor(email: String): Flow<List<WearLogEntity>>

    @Query("SELECT * FROM wear_log WHERE ownerEmail = :email AND garmentId = :garmentId ORDER BY wornAt DESC")
    suspend fun forGarment(email: String, garmentId: Long): List<WearLogEntity>

    @Query("SELECT * FROM wear_log WHERE ownerEmail = :email AND wornAt >= :since ORDER BY wornAt DESC")
    suspend fun since(email: String, since: Long): List<WearLogEntity>
}
