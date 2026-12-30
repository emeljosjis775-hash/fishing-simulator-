package com.example.data.db

import com.example.data.model.CaughtFish
import com.example.data.model.FishRarity
import com.example.data.model.GraphicsQuality
import com.example.data.model.WeatherType
import com.example.data.world.WorldLayout
import kotlinx.coroutines.flow.Flow

class GameRepository(private val dao: GameDao) {
    val saveFlow: Flow<PlayerSaveEntity?> = dao.observeSave()
    val inventoryFlow: Flow<List<InventoryItemEntity>> = dao.observeInventory()
    val fishFlow: Flow<List<CaughtFishEntity>> = dao.observeAllCaughtFish()

    suspend fun getOrInitSave(): PlayerSaveEntity {
        val existing = dao.getSave()
        if (existing != null) return existing
        val fresh = PlayerSaveEntity(
            id = 1,
            cash = 150000,
            energy = 90,
            posX = WorldLayout.SPAWN_X,
            posZ = WorldLayout.SPAWN_Z,
            yaw = WorldLayout.SPAWN_YAW,
            timeOfDayHour = 7.25f, // crisp morning spawn at home!
            dayCount = 1,
            weatherName = WeatherType.SUNNY.name,
            equippedOutfitId = "casual",
            ownedOutfitsCsv = "casual",
            ownedVehiclesCsv = "matic,sedan",
            drawerCashTaken = false,
            garageGearTaken = false,
            // Player starts WITHOUT equipped fishing gear -> must prep in Garage!
            equippedRodId = "",
            equippedReelId = "",
            equippedLineId = "",
            equippedHookId = "",
            equippedBaitId = "",
            equippedBoxId = "",
            equippedBobberId = "",
            equippedNetId = "",
            equippedBagId = "",
            equippedChairId = "",
            graphicsQualityName = GraphicsQuality.HIGH.name,
            soundEnabled = true,
            competitionBestKg = 0f,
            competitionScoreCount = 0
        )
        dao.upsertSave(fresh)
        return fresh
    }

    suspend fun savePlayer(entity: PlayerSaveEntity) = dao.upsertSave(entity)

    suspend fun getInventory(): List<InventoryItemEntity> = dao.getInventory()

    suspend fun upsertInventoryItem(itemId: String, qty: Int, durability: Int) {
        if (qty <= 0) {
            dao.deleteInventoryItem(itemId)
        } else {
            dao.upsertInventoryItem(InventoryItemEntity(itemId, qty, durability))
        }
    }

    suspend fun insertCaughtFish(fish: CaughtFish): Long {
        return dao.insertFish(
            CaughtFishEntity(
                speciesId = fish.speciesId,
                name = fish.name,
                biomeLabel = fish.biomeLabel,
                rarityName = fish.rarity.name,
                weightKg = fish.weightKg,
                lengthCm = fish.lengthCm,
                sellValue = fish.sellValue,
                caughtTimeLabel = fish.caughtTimeLabel,
                inBag = true
            )
        )
    }

    suspend fun markFishSold(uid: Long) = dao.markFishSold(uid)

    suspend fun markAllFishSold() = dao.markAllFishSold()

    suspend fun getVehicleStates(): List<VehicleStateEntity> = dao.getVehicleStates()

    suspend fun upsertVehicleState(id: String, x: Float, z: Float, yaw: Float, fuel: Float) {
        dao.upsertVehicleState(VehicleStateEntity(id, x, z, yaw, fuel))
    }

    fun toDomainFish(e: CaughtFishEntity): CaughtFish = CaughtFish(
        uid = e.uid,
        speciesId = e.speciesId,
        name = e.name,
        biomeLabel = e.biomeLabel,
        rarity = runCatching { FishRarity.valueOf(e.rarityName) }.getOrDefault(FishRarity.COMMON),
        weightKg = e.weightKg,
        lengthCm = e.lengthCm,
        sellValue = e.sellValue,
        caughtTimeLabel = e.caughtTimeLabel
    )
}
