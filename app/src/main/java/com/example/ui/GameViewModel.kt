package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.GameAudioEngine
import com.example.data.db.GameDatabase
import com.example.data.db.GameRepository
import com.example.data.db.PlayerSaveEntity
import com.example.data.model.ActiveModal
import com.example.data.model.CaughtFish
import com.example.data.model.FishingStage
import com.example.data.model.FishingState
import com.example.data.model.FoodMenu
import com.example.data.model.GameCatalog
import com.example.data.model.GearCategory
import com.example.data.model.GraphicsQuality
import com.example.data.model.InventoryEntry
import com.example.data.model.Outfit
import com.example.data.model.VehicleRuntime
import com.example.data.model.VehicleType
import com.example.data.model.WaterBiome
import com.example.data.model.WeatherType
import com.example.data.model.WorldLocation
import com.example.data.model.timePhaseForHour
import com.example.data.world.WorldLayout
import com.example.engine.DynamicWorldSim
import com.example.engine.RenderSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

data class InteractPrompt(
    val label: String,
    val subtitle: String,
    val actionId: String
)

data class GameUiState(
    val showTitleScreen: Boolean = true,
    val cash: Int = 150000,
    val energy: Int = 90,
    val dayCount: Int = 1,
    val timeOfDayHour: Float = 7.25f,
    val weather: WeatherType = WeatherType.SUNNY,
    val quality: GraphicsQuality = GraphicsQuality.HIGH,
    val soundEnabled: Boolean = true,
    val playerX: Float = WorldLayout.SPAWN_X,
    val playerZ: Float = WorldLayout.SPAWN_Z,
    val playerYaw: Float = WorldLayout.SPAWN_YAW,
    val areaLabel: String = "Kamar Tidur — Rumah Pemain",
    val firstPerson: Boolean = false,
    val drivingVehicle: VehicleRuntime? = null,
    val speedKmh: Int = 0,
    val waypoint: WorldLocation? = null,
    val waypointDistanceM: Int = 0,
    val interactPrompt: InteractPrompt? = null,
    val toastMessage: String? = null,
    val activeModal: ActiveModal = ActiveModal.None,
    val inventory: List<InventoryEntry> = emptyList(),
    val equippedGear: Map<GearCategory, String> = emptyMap(),
    val fishBag: List<CaughtFish> = emptyList(),
    val fishCollection: List<CaughtFish> = emptyList(),
    val ownedOutfits: Set<String> = setOf("casual"),
    val equippedOutfitId: String = "casual",
    val ownedVehicles: Set<String> = setOf("matic", "sedan"),
    val vehiclesSnapshot: List<VehicleRuntime> = emptyList(),
    val fishingState: FishingState = FishingState(),
    val nearbyWaterBiome: WaterBiome = WaterBiome.NONE,
    val drawerCashTaken: Boolean = false,
    val garageGearTaken: Boolean = false,
    val competitionBestKg: Float = 0f,
    val competitionCount: Int = 0,
    val hasSavedGame: Boolean = false
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = GameRepository(GameDatabase.getInstance(application).gameDao())
    val audio = GameAudioEngine()
    val worldSim = DynamicWorldSim()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    // --- Real-time 60fps simulation thread fields (read by OpenGL renderer without allocation spam) ---
    @Volatile var moveX = 0f
    @Volatile var moveY = 0f
    @Volatile var isRunning = false
    @Volatile var steerInput = 0f
    @Volatile var throttleInput = 0f
    @Volatile var isChargingCast = false

    private var playerX = WorldLayout.SPAWN_X
    private var playerY = 0.2f
    private var playerZ = WorldLayout.SPAWN_Z
    private var playerYaw = WorldLayout.SPAWN_YAW
    private var velY = 0f
    private var onGround = true
    private var walkAnim = 0f
    private var camYaw = WorldLayout.SPAWN_YAW
    private var camPitch = 0.14f
    private var firstPerson = false

    private var frontDoorOpen = false
    private var frontDoorAngle = 0f
    private var garageDoorOpen = false
    private var garageDoorLift = 0f

    private var timeHour = 7.25f
    private var dayCount = 1
    private var weather = WeatherType.SUNNY
    private var weatherTimer = 110f
    private var lightningFlash = 0f
    private var quality = GraphicsQuality.HIGH

    private var drivingVehicleId: String? = null
    private val vehicles = mutableListOf<VehicleRuntime>()

    private var fishingState = FishingState()
    private var fishBiteTimer = 0f
    private var fishApproachTimer = 0f
    private var activeFishSpeciesId = ""
    private var castFlyTimer = 0f

    private var uiSyncAccum = 0f
    private var autoSaveAccum = 0f
    private var toastClearTimer = 0f
    private val rng = Random(System.currentTimeMillis())

    init {
        initDefaultVehicles()
        loadFromDb()
    }

    private fun initDefaultVehicles() {
        vehicles.clear()
        val spawns = mapOf(
            VehicleType.MATIC to Triple(-36.5f, -29.5f, 0f),
            VehicleType.SEDAN to Triple(-32.2f, -29.5f, 0f),
            VehicleType.SPORT to Triple(-23f, 38f, 0.35f),
            VehicleType.TRAIL to Triple(102f, -99f, 0.4f),
            VehicleType.SUV to Triple(-48f, -72f, 0.1f),
            VehicleType.PICKUP to Triple(86f, -4f, -1.3f),
            VehicleType.OFFROAD to Triple(-32f, 40f, 0.4f)
        )
        VehicleType.entries.forEach { t ->
            val (sx, sz, syaw) = spawns[t] ?: Triple(-34f, -22f, 0f)
            val owned = t == VehicleType.MATIC || t == VehicleType.SEDAN
            vehicles += VehicleRuntime(
                type = t, owned = owned, x = sx, y = WorldLayout.walkableHeight(sx, sz), z = sz, yaw = syaw
            )
        }
    }

    private fun loadFromDb() {
        viewModelScope.launch {
            val save = repo.getOrInitSave()
            val inv = repo.getInventory().map { InventoryEntry(it.itemId, it.quantity, it.durability) }
            val vStates = repo.getVehicleStates().associateBy { it.vehicleId }

            playerX = save.posX
            playerZ = save.posZ
            playerY = WorldLayout.walkableHeight(playerX, playerZ)
            playerYaw = save.yaw
            camYaw = save.yaw
            timeHour = save.timeOfDayHour
            dayCount = save.dayCount
            weather = runCatching { WeatherType.valueOf(save.weatherName) }.getOrDefault(WeatherType.SUNNY)
            quality = runCatching { GraphicsQuality.valueOf(save.graphicsQualityName) }.getOrDefault(GraphicsQuality.HIGH)
            audio.enabled = save.soundEnabled

            val ownedVehs = save.ownedVehiclesCsv.split(',').filter { it.isNotBlank() }.toSet()
            for (i in vehicles.indices) {
                val cur = vehicles[i]
                val st = vStates[cur.type.id]
                vehicles[i] = cur.copy(
                    owned = ownedVehs.contains(cur.type.id),
                    x = st?.x ?: cur.x,
                    y = WorldLayout.walkableHeight(st?.x ?: cur.x, st?.z ?: cur.z),
                    z = st?.z ?: cur.z,
                    yaw = st?.yaw ?: cur.yaw,
                    fuel = st?.fuel ?: cur.type.fuelCapacity
                )
            }

            val equipped = mutableMapOf<GearCategory, String>()
            if (save.equippedRodId.isNotBlank()) equipped[GearCategory.ROD] = save.equippedRodId
            if (save.equippedReelId.isNotBlank()) equipped[GearCategory.REEL] = save.equippedReelId
            if (save.equippedLineId.isNotBlank()) equipped[GearCategory.LINE] = save.equippedLineId
            if (save.equippedHookId.isNotBlank()) equipped[GearCategory.HOOK] = save.equippedHookId
            if (save.equippedBaitId.isNotBlank()) equipped[GearCategory.BAIT] = save.equippedBaitId
            if (save.equippedBoxId.isNotBlank()) equipped[GearCategory.TACKLE_BOX] = save.equippedBoxId
            if (save.equippedBobberId.isNotBlank()) equipped[GearCategory.BOBBER] = save.equippedBobberId
            if (save.equippedNetId.isNotBlank()) equipped[GearCategory.NET] = save.equippedNetId
            if (save.equippedBagId.isNotBlank()) equipped[GearCategory.BAG] = save.equippedBagId
            if (save.equippedChairId.isNotBlank()) equipped[GearCategory.CHAIR] = save.equippedChairId

            _uiState.update {
                it.copy(
                    cash = save.cash,
                    energy = save.energy,
                    dayCount = save.dayCount,
                    timeOfDayHour = timeHour,
                    weather = weather,
                    quality = quality,
                    soundEnabled = save.soundEnabled,
                    inventory = inv,
                    equippedGear = equipped,
                    ownedOutfits = save.ownedOutfitsCsv.split(',').filter { s -> s.isNotBlank() }.toSet().ifEmpty { setOf("casual") },
                    equippedOutfitId = save.equippedOutfitId,
                    ownedVehicles = ownedVehs,
                    drawerCashTaken = save.drawerCashTaken,
                    garageGearTaken = save.garageGearTaken,
                    competitionBestKg = save.competitionBestKg,
                    competitionCount = save.competitionScoreCount,
                    hasSavedGame = save.garageGearTaken || save.cash != 150000 || save.dayCount > 1,
                    vehiclesSnapshot = vehicles.toList()
                )
            }
            pushToast("Selamat datang! Siapkan perlengkapan pancing di Garasi sebelum pergi memancing.")
        }

        // Observe fish bag & collection reactively from Room
        viewModelScope.launch {
            repo.fishFlow.collect { all ->
                val bag = all.filter { it.inBag }.map { repo.toDomainFish(it) }
                val col = all.map { repo.toDomainFish(it) }.distinctBy { it.speciesId }
                _uiState.update { it.copy(fishBag = bag, fishCollection = col) }
            }
        }
    }

    fun startOrResumeGame() {
        audio.playClick()
        _uiState.update { it.copy(showTitleScreen = false) }
    }

    fun rotateCamera(dx: Float, dy: Float) {
        camYaw -= dx * 0.0065f
        camPitch = (camPitch + dy * 0.0045f).coerceIn(-0.45f, 0.65f)
        if (drivingVehicleId == null && fishingState.stage == FishingStage.IDLE && hypot(moveX, moveY) < 0.1f) {
            playerYaw = camYaw
        }
    }

    fun toggleCameraMode() {
        audio.playClick()
        firstPerson = !firstPerson
        _uiState.update { it.copy(firstPerson = firstPerson) }
    }

    fun jump() {
        if (drivingVehicleId == null && onGround && fishingState.stage == FishingStage.IDLE) {
            velY = 6.2f
            onGround = false
            audio.playClick()
        }
    }

    fun honkHorn() {
        val veh = drivingVehicleId?.let { id -> vehicles.find { it.type.id == id } } ?: return
        audio.playHorn(veh.type.isMotorcycle)
        pushToast("Tin tin! (${veh.type.label})")
    }

    fun toggleHeadlights() {
        val idx = vehicles.indexOfFirst { it.type.id == drivingVehicleId }
        if (idx >= 0) {
            val v = vehicles[idx]
            vehicles[idx] = v.copy(headlightsOn = !v.headlightsOn)
            audio.playClick()
        }
    }

    fun setModal(modal: ActiveModal) {
        audio.playClick()
        _uiState.update { it.copy(activeModal = modal) }
    }

    fun setWaypoint(loc: WorldLocation?) {
        audio.playClick()
        _uiState.update { it.copy(waypoint = loc) }
        if (loc != null) pushToast("Waypoint dipasang: ${loc.name}")
    }

    fun setGraphicsQuality(q: GraphicsQuality) {
        quality = q
        _uiState.update { it.copy(quality = q) }
        saveNow()
        pushToast("Kualitas grafis: ${q.label}")
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        audio.enabled = next
        _uiState.update { it.copy(soundEnabled = next) }
        saveNow()
    }

    fun advanceTimeHours(hours: Float) {
        timeHour += hours
        while (timeHour >= 24f) {
            timeHour -= 24f
            dayCount++
        }
        saveNow()
        pushToast("Waktu maju ke ${formatTime(timeHour)} (${timePhaseForHour(timeHour).label})")
    }

    fun cycleWeatherManual(w: WeatherType) {
        weather = w
        weatherTimer = 140f
        _uiState.update { it.copy(weather = w) }
        saveNow()
        pushToast("Cuaca berubah: ${w.label}")
    }

    fun capturePhoto() {
        audio.playClick()
        val s = _uiState.value
        _uiState.update {
            it.copy(
                activeModal = ActiveModal.PhotoCard(
                    locationName = s.areaLabel,
                    weatherLabel = s.weather.label,
                    timeLabel = formatTime(s.timeOfDayHour),
                    fishCount = s.fishCollection.size
                )
            )
        }
    }

    // --- Context Interaction ---
    fun triggerInteract() {
        val prompt = _uiState.value.interactPrompt ?: return
        audio.playClick()
        when (prompt.actionId) {
            "front_door" -> {
                frontDoorOpen = !frontDoorOpen
                audio.playDoorToggle()
                pushToast(if (frontDoorOpen) "Pintu rumah dibuka." else "Pintu rumah ditutup.")
            }
            "garage_door" -> {
                garageDoorOpen = !garageDoorOpen
                audio.playDoorToggle()
                pushToast(if (garageDoorOpen) "Pintu garasi dibuka!" else "Pintu garasi ditutup.")
            }
            "take_drawer_cash" -> {
                if (!_uiState.value.drawerCashTaken) {
                    _uiState.update { it.copy(cash = it.cash + 50000, drawerCashTaken = true) }
                    saveNow()
                    pushToast("Mengambil uang saku Rp 50.000 dari laci!")
                }
            }
            "wardrobe" -> setModal(ActiveModal.Wardrobe)
            "bed_sleep" -> {
                timeHour = 6.5f
                dayCount++
                _uiState.update { it.copy(energy = 100, dayCount = dayCount, timeOfDayHour = timeHour) }
                saveNow()
                pushToast("Tidur nyenyak! Selamat pagi, energi 100%.")
            }
            "garage_tackle" -> claimStarterGear()
            "enter_vehicle_nearest" -> enterNearestVehicle()
            "tackle_shop" -> setModal(ActiveModal.TackleShop)
            "mall" -> setModal(ActiveModal.Mall)
            "gas_station" -> setModal(ActiveModal.GasStation)
            "workshop" -> setModal(ActiveModal.Workshop)
            "restaurant", "cafe", "warung" -> setModal(ActiveModal.Restaurant)
            "market" -> sellAllFish()
            "competition" -> setModal(ActiveModal.Competition)
            "npc_talk" -> pushToast("Warga lokal: \"Coba memancing saat Pagi/Sore atau hujan ringan, ikannya lebih aktif!\"")
        }
    }

    private fun claimStarterGear() {
        val starter = listOf(
            "rod_bamboo" to 1, "reel_basic" to 1, "line_nylon" to 1,
            "hook_small" to 1, "bait_worm" to 12, "bait_pellet" to 6,
            "box_std" to 1, "bobber_glow" to 1, "net_std" to 1, "bag_std" to 1
        )
        viewModelScope.launch {
            val newInv = _uiState.value.inventory.toMutableList()
            val eq = _uiState.value.equippedGear.toMutableMap()
            for ((id, qty) in starter) {
                val spec = GameCatalog.gearById(id) ?: continue
                val existingIdx = newInv.indexOfFirst { it.itemId == id }
                if (existingIdx < 0) {
                    val entry = InventoryEntry(id, qty, spec.maxDurability)
                    newInv += entry
                    repo.upsertInventoryItem(id, qty, spec.maxDurability)
                }
                if (!eq.containsKey(spec.category) || spec.category == GearCategory.BAIT) {
                    if (!eq.containsKey(spec.category)) eq[spec.category] = id
                }
            }
            _uiState.update {
                it.copy(
                    inventory = newInv,
                    equippedGear = eq,
                    garageGearTaken = true
                )
            }
            saveNow()
            pushToast("Perlengkapan pancing lengkap diambil & siap digunakan!")
        }
    }

    fun equipGear(itemId: String) {
        val item = GameCatalog.gearById(itemId) ?: return
        val hasIt = _uiState.value.inventory.any { it.itemId == itemId && it.quantity > 0 }
        if (!hasIt) return
        _uiState.update { it.copy(equippedGear = it.equippedGear + (item.category to itemId)) }
        audio.playClick()
        saveNow()
        pushToast("Memakai ${item.name}")
    }

    fun buyGear(itemId: String) {
        val item = GameCatalog.gearById(itemId) ?: return
        if (_uiState.value.cash < item.price) {
            pushToast("Uang belum cukup untuk ${item.name}.")
            return
        }
        viewModelScope.launch {
            val list = _uiState.value.inventory.toMutableList()
            val addQty = if (item.category == GearCategory.BAIT) 10 else 1
            val idx = list.indexOfFirst { it.itemId == itemId }
            val updated = if (idx >= 0) {
                list[idx].copy(quantity = list[idx].quantity + addQty, durability = item.maxDurability)
            } else {
                InventoryEntry(itemId, addQty, item.maxDurability)
            }
            if (idx >= 0) list[idx] = updated else list += updated
            repo.upsertInventoryItem(itemId, updated.quantity, updated.durability)

            val eq = _uiState.value.equippedGear.toMutableMap()
            eq[item.category] = itemId
            _uiState.update {
                it.copy(
                    cash = it.cash - item.price,
                    inventory = list,
                    equippedGear = eq
                )
            }
            audio.playCatchFanfare()
            saveNow()
            pushToast("Berhasil membeli ${item.name}!")
        }
    }

    fun sellFish(fish: CaughtFish) {
        viewModelScope.launch {
            repo.markFishSold(fish.uid)
            _uiState.update { it.copy(cash = it.cash + fish.sellValue) }
            audio.playClick()
            saveNow()
            pushToast("Terjual ${fish.name} (+Rp ${formatRupiah(fish.sellValue)})")
        }
    }

    fun sellAllFish() {
        val bag = _uiState.value.fishBag
        if (bag.isEmpty()) {
            pushToast("Tas ikan masih kosong.")
            return
        }
        val total = bag.sumOf { it.sellValue }
        viewModelScope.launch {
            repo.markAllFishSold()
            _uiState.update { it.copy(cash = it.cash + total) }
            audio.playCatchFanfare()
            saveNow()
            pushToast("Menjual ${bag.size} ikan (+Rp ${formatRupiah(total)})!")
        }
    }

    fun buyOrEquipOutfit(outfit: Outfit) {
        val owned = _uiState.value.ownedOutfits
        if (owned.contains(outfit.id)) {
            _uiState.update { it.copy(equippedOutfitId = outfit.id) }
            saveNow()
            pushToast("Memakai ${outfit.name}")
        } else if (_uiState.value.cash >= outfit.price) {
            _uiState.update {
                it.copy(
                    cash = it.cash - outfit.price,
                    ownedOutfits = it.ownedOutfits + outfit.id,
                    equippedOutfitId = outfit.id
                )
            }
            audio.playCatchFanfare()
            saveNow()
            pushToast("Membeli & memakai ${outfit.name}!")
        } else {
            pushToast("Uang belum cukup untuk pakaian ini.")
        }
    }

    fun buyFood(foodId: String) {
        val f = FoodMenu.find { it.id == foodId } ?: return
        if (_uiState.value.cash < f.price) {
            pushToast("Uang tidak cukup.")
            return
        }
        _uiState.update {
            it.copy(
                cash = it.cash - f.price,
                energy = (it.energy + f.energyGain).coerceAtMost(100)
            )
        }
        audio.playClick()
        saveNow()
        pushToast("Menikmati ${f.name}! Energi +${f.energyGain}%")
    }

    // --- Vehicles ---
    fun toggleEnterExitVehicle() {
        if (drivingVehicleId != null) {
            exitVehicle()
        } else {
            enterNearestVehicle()
        }
    }

    private fun enterNearestVehicle() {
        val near = vehicles
            .filter { it.owned }
            .minByOrNull { hypot(it.x - playerX, it.z - playerZ) }
        if (near != null && hypot(near.x - playerX, near.z - playerZ) < 6.5f) {
            val idx = vehicles.indexOfFirst { it.type == near.type }
            if (idx >= 0) {
                if (near.fuel <= 0.1f) {
                    pushToast("Bensin habis! Isi bensin di Pom Bensin.")
                }
                vehicles[idx] = near.copy(engineOn = true, doorOpen = 0.85f)
                drivingVehicleId = near.type.id
                fishingState = FishingState()
                audio.startEngineLoop(near.type.engineBaseHz, near.type.isMotorcycle)
                _uiState.update { it.copy(drivingVehicle = vehicles[idx], fishingState = fishingState) }
                pushToast("Naik ${near.type.label} — mesin menyala!")
            }
        } else {
            pushToast("Dekati kendaraan milikmu di Garasi/parkiran.")
        }
    }

    fun exitVehicle() {
        val idx = vehicles.indexOfFirst { it.type.id == drivingVehicleId }
        if (idx >= 0) {
            val v = vehicles[idx]
            vehicles[idx] = v.copy(speed = 0f, engineOn = false, doorOpen = 0.85f)
            playerX = v.x - cos(v.yaw) * 2.1f
            playerZ = v.z + sin(v.yaw) * 2.1f
            playerY = WorldLayout.walkableHeight(playerX, playerZ)
        }
        drivingVehicleId = null
        audio.stopEngineLoop()
        _uiState.update { it.copy(drivingVehicle = null, speedKmh = 0) }
        saveNow()
    }

    fun buyVehicle(type: VehicleType) {
        if (_uiState.value.ownedVehicles.contains(type.id)) {
            pushToast("Kamu sudah memiliki ${type.label}.")
            return
        }
        if (_uiState.value.cash < type.price) {
            pushToast("Uang belum cukup untuk ${type.label}.")
            return
        }
        val idx = vehicles.indexOfFirst { it.type == type }
        if (idx >= 0) {
            vehicles[idx] = vehicles[idx].copy(owned = true, fuel = type.fuelCapacity)
        }
        _uiState.update {
            it.copy(
                cash = it.cash - type.price,
                ownedVehicles = it.ownedVehicles + type.id,
                vehiclesSnapshot = vehicles.toList()
            )
        }
        audio.playCatchFanfare()
        saveNow()
        pushToast("Selamat! ${type.label} kini menjadi milikmu!")
    }

    fun refuelVehicles() {
        val cost = 45000
        if (_uiState.value.cash < cost) {
            pushToast("Uang tidak cukup (Rp 45.000).")
            return
        }
        for (i in vehicles.indices) {
            if (vehicles[i].owned) vehicles[i] = vehicles[i].copy(fuel = vehicles[i].type.fuelCapacity)
        }
        _uiState.update { it.copy(cash = it.cash - cost, vehiclesSnapshot = vehicles.toList()) }
        audio.playCatchFanfare()
        saveNow()
        pushToast("Semua kendaraan terisi bensin penuh!")
    }

    fun repairAllGear() {
        val cost = 30000
        if (_uiState.value.cash < cost) {
            pushToast("Uang tidak cukup untuk servis.")
            return
        }
        viewModelScope.launch {
            val repaired = _uiState.value.inventory.map { e ->
                val maxD = GameCatalog.gearById(e.itemId)?.maxDurability ?: e.durability
                repo.upsertInventoryItem(e.itemId, e.quantity, maxD)
                e.copy(durability = maxD)
            }
            _uiState.update { it.copy(cash = it.cash - cost, inventory = repaired) }
            audio.playCatchFanfare()
            saveNow()
            pushToast("Alat pancing & kendaraan telah diservis penuh!")
        }
    }

    // --- Realistic Fishing System (NO guaranteed fish!) ---
    fun missingRequiredGear(): List<String> {
        val eq = _uiState.value.equippedGear
        val inv = _uiState.value.inventory
        val missing = mutableListOf<String>()
        for (cat in GearCategory.entries) {
            if (!cat.requiredForFishing) continue
            val id = eq[cat]
            val ok = id != null && inv.any { it.itemId == id && it.quantity > 0 }
            if (!ok) missing += cat.label
        }
        return missing
    }

    fun onCastButtonDown() {
        if (drivingVehicleId != null) {
            pushToast("Turun dari kendaraan dulu untuk memancing.")
            return
        }
        val missing = missingRequiredGear()
        if (missing.isNotEmpty()) {
            pushToast("Perlengkapan belum lengkap! Kurang: ${missing.joinToString(", ")}. Ambil di Garasi.")
            return
        }
        val water = WorldLayout.findWaterAhead(playerX, playerZ, playerYaw, 20f)
        if (water == null) {
            pushToast("Dekati sungai, danau, pantai, atau dermaga untuk memancing!")
            return
        }
        isChargingCast = true
        fishingState = FishingState(
            stage = FishingStage.CHARGING,
            castPower = 0.2f,
            activeBiome = water.first,
            statusText = "Tahan untuk mengatur jarak lemparan..."
        )
        _uiState.update { it.copy(fishingState = fishingState) }
    }

    fun onCastButtonUp() {
        if (!isChargingCast) return
        isChargingCast = false
        val power = fishingState.castPower.coerceIn(0.25f, 1f)
        val castDist = 6f + power * 11f
        val bx = playerX + sin(playerYaw) * castDist
        val bz = playerZ + cos(playerYaw) * castDist
        val biome = WorldLayout.getWaterBiome(bx, bz)
        if (biome == WaterBiome.NONE) {
            // Fallback snap to nearest water ahead
            val water = WorldLayout.findWaterAhead(playerX, playerZ, playerYaw, 20f)
            if (water == null) {
                cancelFishing()
                pushToast("Umpan jatuh di daratan! Arahkan ke air.")
                return
            }
            launchBobber(water.first, water.second, water.third)
        } else {
            launchBobber(biome, bx, bz)
        }
    }

    private fun launchBobber(biome: WaterBiome, bx: Float, bz: Float) {
        val by = WorldLayout.waterSurfaceY(biome)
        val depth = WorldLayout.waterDepthAt(bx, bz)
        audio.playSplash()
        castFlyTimer = 0.45f
        fishApproachTimer = 3.5f + rng.nextFloat() * 5.5f
        fishBiteTimer = 0f
        activeFishSpeciesId = ""
        fishingState = FishingState(
            stage = FishingStage.CASTING,
            bobberX = bx,
            bobberY = by,
            bobberZ = bz,
            activeBiome = biome,
            activeDepth = depth,
            statusText = "Melempar umpan ke ${biome.label} (${"%.1f".format(depth)}m)..."
        )
        _uiState.update { it.copy(fishingState = fishingState) }
    }

    fun setReelingHold(holding: Boolean) {
        if (fishingState.stage == FishingStage.BITE && holding) {
            // Player strikes in time! Start realistic tension fight!
            fishingState = fishingState.copy(
                stage = FishingStage.REELING,
                isReelingHold = true,
                lineTension = 0.32f,
                fishProgress = 0.22f,
                statusText = "STRIKE! Tahan & lepas agar senar tidak putus!"
            )
            _uiState.update { it.copy(fishingState = fishingState) }
            return
        }
        fishingState = fishingState.copy(isReelingHold = holding)
    }

    fun cancelFishing() {
        isChargingCast = false
        fishingState = FishingState()
        _uiState.update { it.copy(fishingState = fishingState) }
    }

    private fun consumeOneBait() {
        val baitId = _uiState.value.equippedGear[GearCategory.BAIT] ?: return
        viewModelScope.launch {
            val inv = _uiState.value.inventory.toMutableList()
            val idx = inv.indexOfFirst { it.itemId == baitId }
            if (idx >= 0) {
                val cur = inv[idx]
                val nextQty = (cur.quantity - 1).coerceAtLeast(0)
                if (nextQty == 0) inv.removeAt(idx) else inv[idx] = cur.copy(quantity = nextQty)
                repo.upsertInventoryItem(baitId, nextQty, cur.durability)
                _uiState.update { it.copy(inventory = inv) }
            }
        }
    }

    private fun pickRealisticFishOutcome(): com.example.data.model.FishSpecies? {
        val biome = fishingState.activeBiome
        val phase = timePhaseForHour(timeHour)
        val baitId = _uiState.value.equippedGear[GearCategory.BAIT] ?: ""
        val rodPower = GameCatalog.gearById(_uiState.value.equippedGear[GearCategory.ROD] ?: "")?.powerSpec ?: 1f
        val hookPower = GameCatalog.gearById(_uiState.value.equippedGear[GearCategory.HOOK] ?: "")?.powerSpec ?: 1f
        val baitSpec = GameCatalog.gearById(baitId)

        // Filter candidates living in this biome and reachable at this depth
        val candidates = GameCatalog.fishSpecies.filter {
            it.biomes.contains(biome) && fishingState.activeDepth >= it.minDepth * 0.6f
        }
        if (candidates.isEmpty()) return null

        // Real chance NO fish bites (weather/time/bait mismatch lowers chance!)
        val baitMatchBonus = if (baitSpec?.preferredBiomes?.contains(biome) == true) 0.25f else -0.10f
        val timeBonus = if (candidates.any { it.preferredTimes.contains(phase) }) 0.14f else -0.10f
        val biteProb = (0.48f * weather.fishActivityBonus + baitMatchBonus + timeBonus + (rodPower - 1f) * 0.08f).coerceIn(0.20f, 0.88f)
        if (rng.nextFloat() > biteProb) return null

        // Weighted species selection favoring time, weather & favorite bait
        val weighted = candidates.map { sp ->
            var w = when (sp.rarity) {
                com.example.data.model.FishRarity.COMMON -> 5.0f
                com.example.data.model.FishRarity.UNCOMMON -> 2.8f
                com.example.data.model.FishRarity.RARE -> 1.4f
                com.example.data.model.FishRarity.EPIC -> 0.55f
                com.example.data.model.FishRarity.LEGENDARY -> 0.18f
            }
            if (sp.preferredTimes.contains(phase)) w *= 1.85f
            if (sp.preferredWeather.contains(weather)) w *= 1.65f
            if (sp.favoriteBaitIds.contains(baitId)) w *= 1.9f
            if (sp.rarity.mult >= 2.4f && hookPower >= 1.35f) w *= 1.4f
            sp to w
        }
        val total = weighted.sumOf { it.second.toDouble() }.toFloat()
        var pick = rng.nextFloat() * total
        for ((sp, w) in weighted) {
            pick -= w
            if (pick <= 0f) return sp
        }
        return candidates.first()
    }

    private fun landCaughtFish() {
        val sp = GameCatalog.speciesById(activeFishSpeciesId) ?: return
        val w = sp.minWeightKg + rng.nextFloat() * (sp.maxWeightKg - sp.minWeightKg)
        val weight = (w * 100f).roundToInt() / 100f
        val length = (18f + weight * 14f).roundToInt().coerceIn(14, 190)
        val sell = (weight * sp.basePricePerKg * sp.rarity.mult).roundToInt().coerceAtLeast(15000)

        val fish = CaughtFish(
            uid = 0,
            speciesId = sp.id,
            name = sp.name,
            biomeLabel = fishingState.activeBiome.label,
            rarity = sp.rarity,
            weightKg = weight,
            lengthCm = length,
            sellValue = sell,
            caughtTimeLabel = "Hari $dayCount ${formatTime(timeHour)}"
        )
        audio.playCatchFanfare()
        consumeOneBait()
        fishingState = FishingState()

        viewModelScope.launch {
            val id = repo.insertCaughtFish(fish)
            val savedFish = fish.copy(uid = id)
            val best = max(_uiState.value.competitionBestKg, weight)
            _uiState.update {
                it.copy(
                    fishingState = fishingState,
                    activeModal = ActiveModal.FishCaughtPopup(savedFish),
                    energy = (it.energy - 3).coerceAtLeast(10),
                    competitionBestKg = best,
                    competitionCount = it.competitionCount + 1
                )
            }
            saveNow()
        }
    }

    // --- Real-Time Fixed Simulation Step called from OpenGL Renderer Thread ---
    fun stepSimulation(dt: Float) {
        if (_uiState.value.showTitleScreen) {
            worldSim.step(dt, timeHour, false, 0f, 0f, quality.maxNpcs)
            return
        }

        // Day/night progression (~1 game minute per real 1.1s)
        timeHour += dt * 0.015f
        if (timeHour >= 24f) {
            timeHour -= 24f
            dayCount++
        }

        // Dynamic Weather shifts
        weatherTimer -= dt
        if (weatherTimer <= 0f) {
            val list = WeatherType.entries
            weather = list[rng.nextInt(list.size)]
            weatherTimer = 85f + rng.nextFloat() * 90f
            pushToast("Perubahan cuaca: ${weather.label}")
        }
        if (weather == WeatherType.STORM && rng.nextFloat() < dt * 0.25f) {
            lightningFlash = 0.9f
        } else {
            lightningFlash = (lightningFlash - dt * 2.8f).coerceAtLeast(0f)
        }

        // Smooth door animations
        val targetDoorA = if (frontDoorOpen) 85f else 0f
        frontDoorAngle += (targetDoorA - frontDoorAngle) * min(1f, dt * 6f)
        val targetLift = if (garageDoorOpen) 1f else 0f
        garageDoorLift += (targetLift - garageDoorLift) * min(1f, dt * 4f)

        // Toast fadeout
        if (toastClearTimer > 0f) {
            toastClearTimer -= dt
            if (toastClearTimer <= 0f) _uiState.update { it.copy(toastMessage = null) }
        }

        // --- Vehicle OR On-Foot Movement ---
        val activeIdx = vehicles.indexOfFirst { it.type.id == drivingVehicleId }
        if (activeIdx >= 0) {
            var v = vehicles[activeIdx]
            val t = v.type
            val doorNext = (v.doorOpen - dt * 2.4f).coerceAtLeast(0f)
            val accel = if (v.fuel > 0.05f) throttleInput else 0f
            var spd = v.speed
            if (accel > 0f) {
                spd += t.accel * accel * dt
            } else if (accel < 0f) {
                spd += t.accel * accel * 1.15f * dt
            } else {
                spd *= (1f - dt * 2.2f).coerceAtLeast(0f)
            }
            spd = spd.coerceIn(-t.topSpeed * 0.35f, t.topSpeed)
            val steerTarget = steerInput * 0.7f
            val newSteer = v.steerAngle + (steerTarget - v.steerAngle) * min(1f, dt * 7f)
            var yaw = v.yaw
            if (kotlin.math.abs(spd) > 0.4f) {
                val dirSign = if (spd >= 0f) 1f else -1f
                yaw += steerInput * t.turnRate * dirSign * min(1f, kotlin.math.abs(spd) / 6f) * dt
            }
            val nx = v.x + sin(yaw) * spd * dt
            val nz = v.z + cos(yaw) * spd * dt
            val (rx, rz) = WorldLayout.resolveCollision(nx, nz, 1.35f, frontDoorOpen, garageDoorOpen)
            val ry = WorldLayout.walkableHeight(rx, rz)
            val burn = kotlin.math.abs(spd) / t.topSpeed * t.fuelBurnRate * dt
            val susp = if (kotlin.math.abs(spd) > 1f) sin(System.currentTimeMillis() * 0.015f).toFloat() * 0.025f else 0f
            v = v.copy(
                x = rx, y = ry, z = rz, yaw = yaw,
                speed = spd, steerAngle = newSteer,
                wheelSpin = v.wheelSpin + spd * dt * 2.2f,
                fuel = (v.fuel - burn).coerceAtLeast(0f),
                doorOpen = doorNext,
                suspensionOffset = susp
            )
            vehicles[activeIdx] = v
            playerX = rx; playerY = ry; playerZ = rz; playerYaw = yaw
            camYaw = yaw
            audio.updateEngine(t.engineBaseHz, kotlin.math.abs(spd) / t.topSpeed, t.isMotorcycle)
        } else if (fishingState.stage == FishingStage.IDLE) {
            val mag = hypot(moveX, moveY)
            if (mag > 0.08f) {
                val speed = (if (isRunning) 7.4f else 4.2f) * min(1f, mag)
                val sinC = sin(camYaw)
                val cosC = cos(camYaw)
                // moveY positive = forward, moveX positive = right
                val forwardX = sinC * moveY + (-cosC) * (-moveX)
                val forwardZ = cosC * moveY + sinC * (-moveX)
                val len = hypot(forwardX, forwardZ).coerceAtLeast(1e-4f)
                val dx = (forwardX / len) * speed * dt
                val dz = (forwardZ / len) * speed * dt
                val (rx, rz) = WorldLayout.resolveCollision(playerX + dx, playerZ + dz, 0.45f, frontDoorOpen, garageDoorOpen)
                playerX = rx; playerZ = rz
                playerYaw = kotlin.math.atan2(dx, dz)
                walkAnim += dt * (if (isRunning) 11f else 7.2f)
            }
            // Gravity & Jumping
            val groundY = WorldLayout.walkableHeight(playerX, playerZ)
            if (!onGround || playerY > groundY + 0.01f) {
                velY -= 16f * dt
                playerY += velY * dt
                if (playerY <= groundY) {
                    playerY = groundY
                    velY = 0f
                    onGround = true
                }
            } else {
                playerY = groundY
            }
        }

        // --- Fishing Simulation State Machine ---
        stepFishing(dt)

        // --- Dynamic World (NPCs, Traffic, Fish) ---
        val bobActive = fishingState.stage in setOf(FishingStage.WAITING, FishingStage.APPROACHING, FishingStage.BITE)
        worldSim.step(dt, timeHour, bobActive, fishingState.bobberX, fishingState.bobberZ, quality.maxNpcs)

        // Periodic Compose HUD sync (~12Hz for smooth low-overhead HUD)
        uiSyncAccum += dt
        if (uiSyncAccum >= 0.08f) {
            uiSyncAccum = 0f
            syncUiState()
        }

        autoSaveAccum += dt
        if (autoSaveAccum >= 25f) {
            autoSaveAccum = 0f
            saveNow()
        }
    }

    private fun stepFishing(dt: Float) {
        when (fishingState.stage) {
            FishingStage.CHARGING -> {
                if (isChargingCast) {
                    val np = (fishingState.castPower + dt * 0.85f).coerceAtMost(1f)
                    fishingState = fishingState.copy(castPower = np)
                }
            }
            FishingStage.CASTING -> {
                castFlyTimer -= dt
                if (castFlyTimer <= 0f) {
                    fishingState = fishingState.copy(
                        stage = FishingStage.WAITING,
                        statusText = "Menunggu ikan mendekat..."
                    )
                }
            }
            FishingStage.WAITING -> {
                fishApproachTimer -= dt
                if (fishApproachTimer <= 0f) {
                    val sp = pickRealisticFishOutcome()
                    if (sp == null) {
                        val outcome = rng.nextInt(3)
                        when (outcome) {
                            0 -> {
                                fishingState = fishingState.copy(statusText = "Belum ada ikan mendekat... bersabar ya.")
                                fishApproachTimer = 3.5f + rng.nextFloat() * 4.5f
                            }
                            1 -> {
                                fishingState = fishingState.copy(statusText = "Ikan hanya mencium umpan lalu pergi.")
                                fishApproachTimer = 4.0f + rng.nextFloat() * 4.0f
                            }
                            else -> {
                                consumeOneBait()
                                audio.playSnapOrMiss()
                                fishingState = FishingState()
                                pushToast("Umpan habis dicuri ikan kecil! Lempar ulang.")
                            }
                        }
                    } else {
                        activeFishSpeciesId = sp.id
                        fishBiteTimer = 2.4f + rng.nextFloat() * 1.4f
                        fishingState = fishingState.copy(
                            stage = FishingStage.APPROACHING,
                            hookingFishName = sp.name,
                            statusText = "Ada pergerakan di dekat pelampung!"
                        )
                    }
                }
            }
            FishingStage.APPROACHING -> {
                fishBiteTimer -= dt
                if (fishBiteTimer <= 0f) {
                    audio.playBiteAlert()
                    fishBiteTimer = 2.8f // Window to strike!
                    fishingState = fishingState.copy(
                        stage = FishingStage.BITE,
                        statusText = "GIGITAN! TEKAN & TAHAN TARIK!"
                    )
                }
            }
            FishingStage.BITE -> {
                fishBiteTimer -= dt
                if (fishBiteTimer <= 0f) {
                    audio.playSnapOrMiss()
                    consumeOneBait()
                    fishingState = FishingState()
                    pushToast("Ikan terlepas karena terlambat ditarik.")
                }
            }
            FishingStage.REELING -> {
                val sp = GameCatalog.speciesById(activeFishSpeciesId)
                val linePower = GameCatalog.gearById(_uiState.value.equippedGear[GearCategory.LINE] ?: "")?.powerSpec ?: 1f
                val reelPower = GameCatalog.gearById(_uiState.value.equippedGear[GearCategory.REEL] ?: "")?.powerSpec ?: 1f
                val fight = sp?.fightStrength ?: 0.5f

                var tens = fishingState.lineTension
                var prog = fishingState.fishProgress
                val fishPullBurst = if (sin(System.currentTimeMillis() * 0.004) > 0.35) 1.35f else 0.72f

                if (fishingState.isReelingHold) {
                    tens += dt * (0.58f * fight * fishPullBurst / linePower)
                    prog += dt * (0.28f * reelPower / (0.6f + fight * 0.5f))
                } else {
                    tens -= dt * 0.55f
                    prog -= dt * 0.14f * fight
                }

                if (tens >= 1.0f) {
                    audio.playSnapOrMiss()
                    consumeOneBait()
                    fishingState = FishingState()
                    pushToast("Senar putus! Terlalu kencang menarik ikan kuat.")
                } else if (prog <= 0f) {
                    audio.playSnapOrMiss()
                    consumeOneBait()
                    fishingState = FishingState()
                    pushToast("Ikan berhasil meloloskan diri!")
                } else if (prog >= 1.0f) {
                    landCaughtFish()
                } else {
                    fishingState = fishingState.copy(
                        lineTension = tens.coerceIn(0f, 1f),
                        fishProgress = prog.coerceIn(0f, 1f),
                        statusText = if (tens > 0.75f) "AWAS! Senar hampir putus — Lepas!" else "Tarik perlahan!"
                    )
                }
            }
            FishingStage.IDLE -> {}
        }
    }

    private fun syncUiState() {
        val veh = drivingVehicleId?.let { id -> vehicles.find { it.type.id == id } }
        val area = computeAreaLabel(playerX, playerZ)
        val prompt = if (drivingVehicleId == null && fishingState.stage == FishingStage.IDLE) findNearestPrompt() else null
        val nearWater = if (drivingVehicleId == null) WorldLayout.findWaterAhead(playerX, playerZ, playerYaw, 18f)?.first ?: WaterBiome.NONE else WaterBiome.NONE
        val wp = _uiState.value.waypoint
        val wpDist = if (wp != null) hypot(wp.x - playerX, wp.z - playerZ).roundToInt() else 0

        _uiState.update {
            it.copy(
                timeOfDayHour = timeHour,
                dayCount = dayCount,
                weather = weather,
                playerX = playerX,
                playerZ = playerZ,
                playerYaw = playerYaw,
                areaLabel = area,
                drivingVehicle = veh,
                speedKmh = veh?.let { v -> (kotlin.math.abs(v.speed) * 3.6f).roundToInt() } ?: 0,
                waypointDistanceM = wpDist,
                interactPrompt = prompt,
                fishingState = fishingState,
                nearbyWaterBiome = nearWater,
                vehiclesSnapshot = vehicles.toList()
            )
        }
    }

    private fun computeAreaLabel(x: Float, z: Float): String = when {
        WorldLayout.isInsidePlayerHouse(x, z) -> when {
            x < -46f && z < -30f -> "Kamar Tidur — Rumah Pemain"
            x < -46f && z >= -30f -> "Kamar Mandi — Rumah Pemain"
            x >= -46f && z < -30f -> "Dapur — Rumah Pemain"
            else -> "Ruang Tamu — Rumah Pemain"
        }
        WorldLayout.isInsideGarage(x, z) -> "Garasi Pribadi"
        hypot(x - (-58f), z - (-92f)) < 22f -> "Grand Plaza Mall"
        hypot(x - 38f, z - (-58f)) < 11f -> "Toko Pancing Bahari"
        hypot(x - (-6f), z - (-44f)) < 11f -> "Pom Bensin Utama"
        hypot(x - 94f, z - (-8f)) < 15f -> "Pasar Tradisional"
        hypot(x - 16f, z - (-28f)) < 12f -> "Taman Kota"
        hypot(x - 14f, z - 22f) < 10f -> "Kafe Taman Senja"
        hypot(x - (-4f), z - 66f) < 12f -> "Restoran Rasa Laut"
        hypot(x - (-28f), z - 36f) < 12f -> "Bengkel Jaya Motor"
        WorldLayout.isOnBridge(x, z) -> "Jembatan Sungai Desa"
        hypot(x - WorldLayout.ROUNDABOUT_X, z - WorldLayout.ROUNDABOUT_Z) < 19f -> "Bundaran Pusat Kota"
        hypot(x - WorldLayout.ISLAND_X, z - WorldLayout.ISLAND_Z) < 20f -> "Pulau Kecil Karang"
        hypot(x - WorldLayout.LAKE_X, z - WorldLayout.LAKE_Z) < 34f -> "Danau Gunung & Air Terjun"
        z > WorldLayout.shorelineZ(x) - 10f -> if (x > 35f) "Pelabuhan Laut Lepas" else "Pantai Pasir & Dermaga"
        x > 80f -> "Pedesaan & Sawah"
        x < -30f && z > -64f && z < -12f -> "Kompleks Perumahan"
        else -> "Jalan Raya Kota"
    }

    private fun findNearestPrompt(): InteractPrompt? {
        // Home interiors & doors
        if (hypot(playerX - (-49.2f), playerZ - (-34.2f)) < 2.3f && !_uiState.value.drawerCashTaken) {
            return InteractPrompt("Ambil Uang", "Laci meja (+Rp 50.000)", "take_drawer_cash")
        }
        if (hypot(playerX - (-48.3f), playerZ - (-34.5f)) < 2.3f) {
            return InteractPrompt("Buka Lemari", "Ganti pakaian & outfit", "wardrobe")
        }
        if (hypot(playerX - (-50.8f), playerZ - (-33.5f)) < 2.3f) {
            return InteractPrompt("Tidur / Istirahat", "Pulihkan energi & ke pagi hari", "bed_sleep")
        }
        if (hypot(playerX - (-45.6f), playerZ - (-24f)) < 2.8f) {
            return InteractPrompt(if (frontDoorOpen) "Tutup Pintu" else "Buka Pintu", "Pintu Utama Rumah", "front_door")
        }
        if (hypot(playerX - (-34f), playerZ - (-25.5f)) < 3.6f) {
            return InteractPrompt(if (garageDoorOpen) "Tutup Garasi" else "Buka Garasi", "Pintu Garasi", "garage_door")
        }
        if (hypot(playerX - (-37.5f), playerZ - (-32.4f)) < 3.1f) {
            return InteractPrompt(
                if (_uiState.value.garageGearTaken) "Isi Ulang Alat" else "Ambil Alat Pancing",
                "Rak Perlengkapan Garasi", "garage_tackle"
            )
        }
        // Nearest owned vehicle
        val nearVeh = vehicles.filter { it.owned }.minByOrNull { hypot(it.x - playerX, it.z - playerZ) }
        if (nearVeh != null && hypot(nearVeh.x - playerX, nearVeh.z - playerZ) < 4.5f) {
            return InteractPrompt("Naik ${nearVeh.type.label}", "Bensin ${(nearVeh.fuel / nearVeh.type.fuelCapacity * 100).roundToInt()}%", "enter_vehicle_nearest")
        }
        // POIs
        if (hypot(playerX - 38f, playerZ - (-58f)) < 8.5f) return InteractPrompt("Toko Pancing", "Beli alat & jual ikan", "tackle_shop")
        if (hypot(playerX - (-58f), playerZ - (-92f)) < 17f) return InteractPrompt("Masuk Mall", "Pakaian, Elektronik & Resto", "mall")
        if (hypot(playerX - (-6f), playerZ - (-44f)) < 9f) return InteractPrompt("Pom Bensin", "Isi bahan bakar penuh", "gas_station")
        if (hypot(playerX - (-28f), playerZ - 36f) < 9.5f) return InteractPrompt("Bengkel", "Servis & beli kendaraan", "workshop")
        if (hypot(playerX - 14f, playerZ - 22f) < 7.5f) return InteractPrompt("Kafe Senja", "Beli kopi & makanan", "cafe")
        if (hypot(playerX - (-4f), playerZ - 66f) < 9f) return InteractPrompt("Restoran", "Makan seafood & pulihkan energi", "restaurant")
        if (hypot(playerX - 94f, playerZ - (-8f)) < 12f) return InteractPrompt("Pasar Tradisional", "Jual semua ikan tangkapan", "market")
        if (hypot(playerX - 53f, playerZ - 102f) < 6f) return InteractPrompt("Kompetisi Mancing", "Lihat rekor tangkapan", "competition")

        // Talk to nearby NPC
        val nearNpc = worldSim.npcs.firstOrNull { hypot(it.x - playerX, it.z - playerZ) < 3.2f }
        if (nearNpc != null) {
            return InteractPrompt("Bicara: ${nearNpc.name}", "Tanya tips memancing", "npc_talk")
        }
        return null
    }

    fun buildRenderSnapshot(): RenderSnapshot {
        val outfit = GameCatalog.outfits.find { it.id == _uiState.value.equippedOutfitId } ?: GameCatalog.outfits.first()
        return RenderSnapshot(
            playerX = playerX,
            playerY = playerY,
            playerZ = playerZ,
            playerYaw = playerYaw,
            playerWalkAnim = walkAnim,
            playerMoving = hypot(moveX, moveY) > 0.08f && drivingVehicleId == null && fishingState.stage == FishingStage.IDLE,
            shirtColorRgb = outfit.shirtColorRgb,
            pantsColorRgb = outfit.pantsColorRgb,
            hatColorRgb = outfit.hatColorRgb,
            camYaw = camYaw,
            camPitch = camPitch,
            firstPerson = firstPerson,
            drivingVehicleId = drivingVehicleId,
            vehicles = vehicles.toList(),
            timeOfDayHour = timeHour,
            weather = weather,
            quality = quality,
            frontDoorAngle = frontDoorAngle,
            garageDoorLift = garageDoorLift,
            fishingState = fishingState,
            waypointX = _uiState.value.waypoint?.x,
            waypointZ = _uiState.value.waypoint?.z,
            lightningFlash = lightningFlash
        )
    }

    fun saveNow() {
        val s = _uiState.value
        val eq = s.equippedGear
        viewModelScope.launch {
            repo.savePlayer(
                PlayerSaveEntity(
                    id = 1,
                    cash = s.cash,
                    energy = s.energy,
                    posX = playerX,
                    posZ = playerZ,
                    yaw = playerYaw,
                    timeOfDayHour = timeHour,
                    dayCount = dayCount,
                    weatherName = weather.name,
                    equippedOutfitId = s.equippedOutfitId,
                    ownedOutfitsCsv = s.ownedOutfits.joinToString(","),
                    ownedVehiclesCsv = s.ownedVehicles.joinToString(","),
                    drawerCashTaken = s.drawerCashTaken,
                    garageGearTaken = s.garageGearTaken,
                    equippedRodId = eq[GearCategory.ROD] ?: "",
                    equippedReelId = eq[GearCategory.REEL] ?: "",
                    equippedLineId = eq[GearCategory.LINE] ?: "",
                    equippedHookId = eq[GearCategory.HOOK] ?: "",
                    equippedBaitId = eq[GearCategory.BAIT] ?: "",
                    equippedBoxId = eq[GearCategory.TACKLE_BOX] ?: "",
                    equippedBobberId = eq[GearCategory.BOBBER] ?: "",
                    equippedNetId = eq[GearCategory.NET] ?: "",
                    equippedBagId = eq[GearCategory.BAG] ?: "",
                    equippedChairId = eq[GearCategory.CHAIR] ?: "",
                    graphicsQualityName = quality.name,
                    soundEnabled = s.soundEnabled,
                    competitionBestKg = s.competitionBestKg,
                    competitionScoreCount = s.competitionCount
                )
            )
            vehicles.forEach { v ->
                repo.upsertVehicleState(v.type.id, v.x, v.z, v.yaw, v.fuel)
            }
        }
    }

    private fun pushToast(msg: String) {
        toastClearTimer = 3.8f
        _uiState.update { it.copy(toastMessage = msg) }
    }

    override fun onCleared() {
        saveNow()
        audio.release()
        super.onCleared()
    }
}

fun formatTime(hour: Float): String {
    val h = hour.toInt() % 24
    val m = ((hour - hour.toInt()) * 60f).toInt().coerceIn(0, 59)
    return "%02d:%02d".format(h, m)
}

fun formatRupiah(amount: Int): String {
    val s = amount.toString()
    val sb = StringBuilder()
    var count = 0
    for (i in s.length - 1 downTo 0) {
        sb.append(s[i])
        count++
        if (count % 3 == 0 && i != 0) sb.append('.')
    }
    return sb.reverse().toString()
}
