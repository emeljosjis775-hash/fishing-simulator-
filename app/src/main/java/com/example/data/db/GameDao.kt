package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM player_save WHERE id = 1")
    fun observeSave(): Flow<PlayerSaveEntity?>

    @Query("SELECT * FROM player_save WHERE id = 1")
    suspend fun getSave(): PlayerSaveEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSave(save: PlayerSaveEntity)

    @Query("SELECT * FROM inventory_items")
    fun observeInventory(): Flow<List<InventoryItemEntity>>

    @Query("SELECT * FROM inventory_items")
    suspend fun getInventory(): List<InventoryItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInventoryItem(item: InventoryItemEntity)

    @Query("DELETE FROM inventory_items WHERE itemId = :itemId")
    suspend fun deleteInventoryItem(itemId: String)

    @Query("SELECT * FROM caught_fish ORDER BY uid DESC")
    fun observeAllCaughtFish(): Flow<List<CaughtFishEntity>>

    @Query("SELECT * FROM caught_fish WHERE inBag = 1 ORDER BY uid DESC")
    suspend fun getFishInBag(): List<CaughtFishEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFish(fish: CaughtFishEntity): Long

    @Query("UPDATE caught_fish SET inBag = 0 WHERE uid = :uid")
    suspend fun markFishSold(uid: Long)

    @Query("UPDATE caught_fish SET inBag = 0 WHERE inBag = 1")
    suspend fun markAllFishSold()

    @Query("SELECT * FROM vehicle_states")
    suspend fun getVehicleStates(): List<VehicleStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicleState(state: VehicleStateEntity)
}
