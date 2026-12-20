package com.atelier.wardrobe.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Long = 1L,
    val name: String,
    val email: String,
    val passwordSaltB64: String,
    val passwordHashB64: String,
    val profileType: String,      // FEMALE | MALE | UNISEX
    val undertone: String,        // WARM | COOL | NEUTRAL
    val laneOrder: String = "",   // comma-separated lane ids
    val boldness: Int = 50,       // 0..100, Bold threshold
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "garment")
data class GarmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerEmail: String,
    val name: String,
    val slotGroup: String,        // lane id, e.g. top / bottom / full_dress / footwear / ...
    val subCategory: String,
    val imageUri: String,
    val cutoutUri: String? = null,
    val primaryHex: String,
    val secondaryHex: String? = null,
    val metalFinish: String? = null,   // GOLD | SILVER | ROSE | null
    val pattern: String = "SOLID",     // SOLID | STRIPE | CHECK | FLORAL | PRINT | LOUD
    val fabric: String = "COTTON",     // COTTON | LINEN | SILK | WOOL | DENIM | SUEDE | SYNTHETIC
    val fit: String = "REGULAR",       // SLIM | REGULAR | RELAXED
    val neckline: String? = null,      // CREW | V | SCOOP | COLLAR | BOAT | HALTER
    val sleeve: String? = null,        // SLEEVELESS | SHORT | THREE_QUARTER | FULL
    val occasions: String = "",        // comma separated: WORK|CASUAL|FORMAL|PARTY|SPORT
    val weather: String = "ANY",      // ANY | HOT | MILD | COLD
    val rainSafe: Boolean = true,
    val formality: Int = 55,           // 0..100
    val brand: String? = null,
    val size: String? = null,
    val price: Double? = null,
    val tags: String = "",
    val note: String? = null,
    val laundryStatus: String = "CLEAN", // CLEAN | LAUNDRY
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_outfit")
data class SavedOutfitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerEmail: String,
    val title: String,
    val garmentIds: String,        // comma separated
    val score: Int,
    val rationale: String,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "wear_log")
data class WearLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerEmail: String,
    val garmentId: Long,
    val wornAt: Long = System.currentTimeMillis()
)
