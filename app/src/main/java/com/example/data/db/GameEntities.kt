package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_save")
data class PlayerSaveEntity(
    @PrimaryKey val id: Int = 1,
    val cash: Int,
    val energy: Int,
    val posX: Float,
    val posZ: Float,
    val yaw: Float,
    val timeOfDayHour: Float,
    val dayCount: Int,
    val weatherName: String,
    val equippedOutfitId: String,
    val ownedOutfitsCsv: String,
    val ownedVehiclesCsv: String,
    val drawerCashTaken: Boolean,
    val garageGearTaken: Boolean,
    val equippedRodId: String,
    val equippedReelId: String,
    val equippedLineId: String,
    val equippedHookId: String,
    val equippedBaitId: String,
    val equippedBoxId: String,
    val equippedBobberId: String,
    val equippedNetId: String,
    val equippedBagId: String,
    val equippedChairId: String,
    val graphicsQualityName: String,
    val soundEnabled: Boolean,
    val competitionBestKg: Float,
    val competitionScoreCount: Int
)

@Entity(tableName = "inventory_items")
data class InventoryItemEntity(
    @PrimaryKey val itemId: String,
    val quantity: Int,
    val durability: Int
)

@Entity(tableName = "caught_fish")
data class CaughtFishEntity(
    @PrimaryKey(autoGenerate = true) val uid: Long = 0,
    val speciesId: String,
    val name: String,
    val biomeLabel: String,
    val rarityName: String,
    val weightKg: Float,
    val lengthCm: Int,
    val sellValue: Int,
    val caughtTimeLabel: String,
    val inBag: Boolean // false = sold/archived in collection only
)

@Entity(tableName = "vehicle_states")
data class VehicleStateEntity(
    @PrimaryKey val vehicleId: String,
    val x: Float,
    val z: Float,
    val yaw: Float,
    val fuel: Float
)
