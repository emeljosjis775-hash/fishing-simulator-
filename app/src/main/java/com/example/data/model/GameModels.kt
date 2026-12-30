package com.example.data.model

import androidx.compose.ui.graphics.Color

enum class GraphicsQuality(val label: String, val drawDistance: Float, val maxNpcs: Int, val rainCount: Int, val waterDetail: Int) {
    LOW("Low", 130f, 14, 70, 20),
    MEDIUM("Medium", 190f, 22, 140, 32),
    HIGH("High", 260f, 30, 240, 44),
    ULTRA("Ultra", 340f, 38, 360, 56)
}

enum class WeatherType(
    val label: String,
    val rainIntensity: Float,
    val fogDensity: Float,
    val windStrength: Float,
    val cloudiness: Float,
    val fishActivityBonus: Float
) {
    SUNNY("Cerah", 0f, 0.0022f, 0.25f, 0.0f, 1.0f),
    CLOUDY("Berawan", 0f, 0.0038f, 0.45f, 0.55f, 1.15f),
    LIGHT_RAIN("Hujan Ringan", 0.4f, 0.0052f, 0.65f, 0.72f, 1.3f),
    HEAVY_RAIN("Hujan Deras", 0.85f, 0.0075f, 1.0f, 0.88f, 1.05f),
    STORM("Badai", 1.0f, 0.0095f, 1.45f, 0.96f, 0.65f),
    FOG("Kabut", 0f, 0.0135f, 0.2f, 0.65f, 1.2f),
    WINDY("Angin Kencang", 0.05f, 0.0032f, 1.65f, 0.35f, 0.85f)
}

enum class TimePhase(val label: String) {
    MORNING("Pagi"),
    NOON("Siang"),
    EVENING("Sore"),
    NIGHT("Malam")
}

fun timePhaseForHour(hour: Float): TimePhase = when {
    hour in 5f..10.5f -> TimePhase.MORNING
    hour in 10.5f..15.5f -> TimePhase.NOON
    hour in 15.5f..18.8f -> TimePhase.EVENING
    else -> TimePhase.NIGHT
}

enum class WaterBiome(val label: String, val baseColorHex: Int) {
    NONE("Daratan", 0),
    RIVER("Sungai Desa", 0xFF287C7A.toInt()),
    LAKE("Danau Gunung", 0xFF1D6B82.toInt()),
    BEACH("Pantai Pasir", 0xFF2694A8.toInt()),
    OCEAN("Laut Lepas", 0xFF0E4D75.toInt())
}

enum class GearCategory(val label: String, val requiredForFishing: Boolean) {
    ROD("Joran", true),
    REEL("Reel", true),
    LINE("Senar", true),
    HOOK("Kail", true),
    BAIT("Umpan", true),
    TACKLE_BOX("Kotak", false),
    BOBBER("Pelampung", false),
    NET("Jaring", false),
    BAG("Tas", false),
    CHAIR("Kursi", false)
}

data class GearItem(
    val id: String,
    val name: String,
    val category: GearCategory,
    val quality: String,
    val powerSpec: Float,      // strength / lure attraction / capacity bonus
    val maxDurability: Int,
    val price: Int,
    val description: String,
    val preferredBiomes: Set<WaterBiome> = emptySet()
)

enum class FishRarity(val label: String, val color: Color, val mult: Float) {
    COMMON("Biasa", Color(0xFFA7C4CC), 1.0f),
    UNCOMMON("Menarik", Color(0xFF4FD1C5), 1.5f),
    RARE("Langka", Color(0xFFF5A623), 2.4f),
    EPIC("Epik", Color(0xFF9B72F2), 4.0f),
    LEGENDARY("Legendaris", Color(0xFFFF6B6B), 7.5f)
}

data class FishSpecies(
    val id: String,
    val name: String,
    val biomes: Set<WaterBiome>,
    val rarity: FishRarity,
    val minWeightKg: Float,
    val maxWeightKg: Float,
    val basePricePerKg: Int,
    val fightStrength: Float,  // 0.3..1.4
    val preferredTimes: Set<TimePhase>,
    val preferredWeather: Set<WeatherType>,
    val minDepth: Float,
    val colorRgb: Int,
    val favoriteBaitIds: Set<String>
)

data class CaughtFish(
    val uid: Long,
    val speciesId: String,
    val name: String,
    val biomeLabel: String,
    val rarity: FishRarity,
    val weightKg: Float,
    val lengthCm: Int,
    val sellValue: Int,
    val caughtTimeLabel: String
)

enum class VehicleType(
    val id: String,
    val label: String,
    val isMotorcycle: Boolean,
    val topSpeed: Float,
    val accel: Float,
    val turnRate: Float,
    val fuelCapacity: Float,
    val fuelBurnRate: Float,
    val price: Int,
    val primaryColorRgb: Int,
    val engineBaseHz: Float,
    val length: Float,
    val width: Float,
    val height: Float
) {
    MATIC("matic", "Motor Matic", true, 16f, 9f, 2.8f, 18f, 0.22f, 0, 0xFF2896A8.toInt(), 92f, 1.8f, 0.72f, 1.05f),
    SPORT("sport", "Motor Sport", true, 26f, 15f, 3.1f, 24f, 0.36f, 380000, 0xFFE53935.toInt(), 125f, 2.0f, 0.76f, 1.02f),
    TRAIL("trail", "Motor Trail", true, 21f, 13f, 3.3f, 20f, 0.30f, 240000, 0xFFF5A623.toInt(), 108f, 2.05f, 0.78f, 1.22f),
    SEDAN("sedan", "Mobil Sedan", false, 23f, 11f, 2.0f, 45f, 0.38f, 0, 0xFFDDE5EA.toInt(), 68f, 4.2f, 1.85f, 1.38f),
    SUV("suv", "Mobil SUV", false, 21f, 9.5f, 1.8f, 65f, 0.48f, 520000, 0xFF2E4D42.toInt(), 58f, 4.6f, 2.02f, 1.78f),
    PICKUP("pickup", "Pickup Angkutan", false, 19f, 8.5f, 1.7f, 60f, 0.46f, 350000, 0xFF39659A.toInt(), 54f, 4.8f, 1.98f, 1.72f),
    OFFROAD("offroad", "Mobil Off-Road", false, 22f, 12f, 2.1f, 70f, 0.54f, 680000, 0xFFD97228.toInt(), 50f, 4.3f, 2.08f, 1.88f)
}

data class Outfit(
    val id: String,
    val name: String,
    val price: Int,
    val shirtColorRgb: Int,
    val pantsColorRgb: Int,
    val hatColorRgb: Int?
)

enum class LocationCategory(val label: String) {
    HOME("Rumah"),
    SHOP("Toko & Mall"),
    SERVICE("Layanan"),
    NATURE("Alam"),
    FISHING("Spot Mancing"),
    FOOD("Kuliner"),
    SOCIAL("Wisata")
}

data class WorldLocation(
    val id: String,
    val name: String,
    val subtitle: String,
    val x: Float,
    val z: Float,
    val category: LocationCategory,
    val biome: WaterBiome = WaterBiome.NONE,
    val recommendedHint: String = ""
)

data class InventoryEntry(
    val itemId: String,
    val quantity: Int,
    val durability: Int
)

sealed interface ActiveModal {
    data object None : ActiveModal
    data object Map : ActiveModal
    data object Inventory : ActiveModal
    data object TackleShop : ActiveModal
    data object Mall : ActiveModal
    data object Wardrobe : ActiveModal
    data object GarageVehicles : ActiveModal
    data object GasStation : ActiveModal
    data object Restaurant : ActiveModal
    data object Competition : ActiveModal
    data object Settings : ActiveModal
    data object Workshop : ActiveModal
    data class FishCaughtPopup(val fish: CaughtFish) : ActiveModal
    data class PhotoCard(val locationName: String, val weatherLabel: String, val timeLabel: String, val fishCount: Int) : ActiveModal
}

enum class FishingStage {
    IDLE,
    CHARGING,
    CASTING,
    WAITING,
    APPROACHING,
    BITE,
    REELING
}

data class FishingState(
    val stage: FishingStage = FishingStage.IDLE,
    val castPower: Float = 0f,
    val bobberX: Float = 0f,
    val bobberY: Float = 0f,
    val bobberZ: Float = 0f,
    val lineTension: Float = 0f,     // 0..1 (>=1 snaps line!)
    val fishProgress: Float = 0f,    // 0..1 (>=1 lands fish!)
    val statusText: String = "",
    val activeBiome: WaterBiome = WaterBiome.NONE,
    val activeDepth: Float = 0f,
    val hookingFishName: String = "",
    val isReelingHold: Boolean = false
)

data class VehicleRuntime(
    val type: VehicleType,
    val owned: Boolean,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val speed: Float = 0f,
    val steerAngle: Float = 0f,
    val wheelSpin: Float = 0f,
    val fuel: Float = type.fuelCapacity,
    val engineOn: Boolean = false,
    val headlightsOn: Boolean = false,
    val doorOpen: Float = 0f,
    val suspensionOffset: Float = 0f
)

object GameCatalog {
    val gearItems: List<GearItem> = listOf(
        // Joran (Rods)
        GearItem("rod_bamboo", "Joran Bambu Klasik", GearCategory.ROD, "Pemula", 1.0f, 100, 0, "Lentur dan ringan untuk sungai kecil."),
        GearItem("rod_carbon", "Joran Carbon Pro", GearCategory.ROD, "Menengah", 1.45f, 160, 140000, "Kuat untuk danau dan pinggir pantai."),
        GearItem("rod_ocean", "Joran Laut Titanium", GearCategory.ROD, "Sultan", 2.0f, 240, 320000, "Tahan tarikan ikan besar laut lepas."),
        // Reel
        GearItem("reel_basic", "Reel Spinning 2000", GearCategory.REEL, "Pemula", 1.0f, 100, 0, "Putaran halus untuk ikan kecil-menengah."),
        GearItem("reel_fast", "Reel High-Speed 4000", GearCategory.REEL, "Menengah", 1.4f, 150, 110000, "Tarikan stabil dan anti-macet."),
        GearItem("reel_heavy", "Reel DeepSea 8000", GearCategory.REEL, "Premium", 1.95f, 220, 260000, "Drag kuat untuk pertarungan epik."),
        // Senar (Lines)
        GearItem("line_nylon", "Senar Nilon 6lb", GearCategory.LINE, "Pemula", 1.0f, 80, 0, "Cukup untuk ikan air tawar kecil."),
        GearItem("line_braid", "Senar PE Braided 20lb", GearCategory.LINE, "Kuat", 1.55f, 150, 65000, "Anti putus dan sensitif terhadap gigitan."),
        GearItem("line_fluoro", "Senar Fluorocarbon 40lb", GearCategory.LINE, "Pro", 2.1f, 210, 150000, "Hampir tak terlihat di air jernih."),
        // Kail (Hooks)
        GearItem("hook_small", "Kail Micro #6", GearCategory.HOOK, "Standar", 1.0f, 90, 0, "Cocok untuk Nila, Tawes, dan ikan kecil."),
        GearItem("hook_med", "Kail Karbon #2", GearCategory.HOOK, "Tajam", 1.35f, 130, 35000, "Mengunci gigitan Gurame & Kakap."),
        GearItem("hook_big", "Kail Baja Laut #4/0", GearCategory.HOOK, "Monster", 1.8f, 180, 85000, "Khusus Barakuda, Kerapu, dan Tuna."),
        // Umpan (Baits)
        GearItem("bait_worm", "Umpan Cacing Segar", GearCategory.BAIT, "Alami", 1.15f, 1, 12000, "Favorit ikan sungai & danau.", setOf(WaterBiome.RIVER, WaterBiome.LAKE)),
        GearItem("bait_pellet", "Umpan Pelet Harum", GearCategory.BAIT, "Racikan", 1.25f, 1, 18000, "Daya tarik tinggi untuk Mas & Patin.", setOf(WaterBiome.RIVER, WaterBiome.LAKE)),
        GearItem("bait_shrimp", "Umpan Udang Hidup", GearCategory.BAIT, "Segar", 1.55f, 1, 32000, "Jitu untuk pantai, dermaga & laut.", setOf(WaterBiome.BEACH, WaterBiome.OCEAN)),
        GearItem("bait_lure", "Minnow Lure Berkilau", GearCategory.BAIT, "Buatan", 1.75f, 15, 78000, "Menarik predator besar di semua perairan.", setOf(WaterBiome.LAKE, WaterBiome.BEACH, WaterBiome.OCEAN)),
        // Pendukung
        GearItem("box_std", "Kotak Perlengkapan", GearCategory.TACKLE_BOX, "Standar", 1.1f, 200, 0, "Menjaga kail & umpan tetap rapi."),
        GearItem("bobber_glow", "Pelampung Neon", GearCategory.BOBBER, "Terang", 1.15f, 180, 0, "Mudah dilihat saat hujan & malam hari."),
        GearItem("net_std", "Jaring Ikan Lipat", GearCategory.NET, "Standar", 1.2f, 180, 0, "Mencegah ikan lepas di detik akhir."),
        GearItem("bag_std", "Tas Penyimpanan 15 Slot", GearCategory.BAG, "Standar", 15f, 200, 0, "Membawa hasil tangkapan lebih banyak."),
        GearItem("bag_big", "Tas Kulit Ekspedisi 30 Slot", GearCategory.BAG, "Besar", 30f, 300, 145000, "Kapasitas ekstra untuk kompetisi memancing."),
        GearItem("chair_camp", "Kursi Pancing Lipat", GearCategory.CHAIR, "Nyaman", 1.15f, 250, 95000, "Meningkatkan kesabaran saat menunggu gigitan.")
    )

    fun gearById(id: String): GearItem? = gearItems.find { it.id == id }

    val outfits: List<Outfit> = listOf(
        Outfit("casual", "Kaos Santai Laut", 0, 0xFF28A49B.toInt(), 0xFF2B3A4A.toInt(), null),
        Outfit("angler", "Rompi Pemancing Pro", 75000, 0xFFC59B47.toInt(), 0xFF3E4A3D.toInt(), 0xFF5A6550.toInt()),
        Outfit("jacket", "Jaket Urban Mall", 120000, 0xFF36454F.toInt(), 0xFF1F2730.toInt(), 0xFFE8E8E8.toInt()),
        Outfit("resort", "Kemeja Tropis Pantai", 95000, 0xFFE66C52.toInt(), 0xFFD9C6A5.toInt(), 0xFFEED38B.toInt()),
        Outfit("raincoat", "Mantel Hujan Kuning", 85000, 0xFFE5BE2A.toInt(), 0xFF23303D.toInt(), 0xFFE5BE2A.toInt())
    )

    val fishSpecies: List<FishSpecies> = listOf(
        // Sungai (River)
        FishSpecies("nila", "Ikan Nila", setOf(WaterBiome.RIVER, WaterBiome.LAKE), FishRarity.COMMON, 0.3f, 1.4f, 28000, 0.35f, setOf(TimePhase.MORNING, TimePhase.NOON, TimePhase.EVENING), setOf(WeatherType.SUNNY, WeatherType.CLOUDY, WeatherType.LIGHT_RAIN), 0.5f, 0xFF8FA6A0.toInt(), setOf("bait_worm", "bait_pellet")),
        FishSpecies("lele", "Ikan Lele", setOf(WaterBiome.RIVER), FishRarity.COMMON, 0.4f, 2.2f, 26000, 0.45f, setOf(TimePhase.EVENING, TimePhase.NIGHT), setOf(WeatherType.LIGHT_RAIN, WeatherType.HEAVY_RAIN, WeatherType.CLOUDY, WeatherType.FOG), 0.6f, 0xFF434E4B.toInt(), setOf("bait_worm")),
        FishSpecies("tawes", "Ikan Tawes", setOf(WaterBiome.RIVER), FishRarity.COMMON, 0.25f, 1.1f, 24000, 0.30f, setOf(TimePhase.MORNING, TimePhase.NOON), setOf(WeatherType.SUNNY, WeatherType.CLOUDY), 0.4f, 0xFFC5D0C8.toInt(), setOf("bait_pellet", "bait_worm")),
        FishSpecies("gurame", "Gurame Merah", setOf(WaterBiome.RIVER, WaterBiome.LAKE), FishRarity.UNCOMMON, 0.8f, 3.2f, 45000, 0.58f, setOf(TimePhase.MORNING, TimePhase.EVENING), setOf(WeatherType.SUNNY, WeatherType.CLOUDY, WeatherType.FOG), 0.8f, 0xFFD98757.toInt(), setOf("bait_pellet", "bait_worm")),
        FishSpecies("baung", "Ikan Baung", setOf(WaterBiome.RIVER), FishRarity.RARE, 1.0f, 4.5f, 68000, 0.72f, setOf(TimePhase.NIGHT, TimePhase.EVENING), setOf(WeatherType.LIGHT_RAIN, WeatherType.HEAVY_RAIN, WeatherType.STORM), 1.0f, 0xFF7B6F52.toInt(), setOf("bait_worm", "bait_lure")),
        // Danau (Lake)
        FishSpecies("mas", "Ikan Mas", setOf(WaterBiome.LAKE, WaterBiome.RIVER), FishRarity.COMMON, 0.5f, 2.8f, 35000, 0.48f, setOf(TimePhase.MORNING, TimePhase.NOON), setOf(WeatherType.SUNNY, WeatherType.CLOUDY), 0.8f, 0xFFE5A243.toInt(), setOf("bait_pellet")),
        FishSpecies("gabus", "Ikan Gabus", setOf(WaterBiome.LAKE, WaterBiome.RIVER), FishRarity.UNCOMMON, 0.9f, 3.8f, 52000, 0.65f, setOf(TimePhase.MORNING, TimePhase.EVENING, TimePhase.NIGHT), setOf(WeatherType.FOG, WeatherType.CLOUDY, WeatherType.LIGHT_RAIN), 0.9f, 0xFF53614E.toInt(), setOf("bait_lure", "bait_worm")),
        FishSpecies("patin", "Ikan Patin", setOf(WaterBiome.LAKE), FishRarity.UNCOMMON, 1.2f, 5.5f, 48000, 0.70f, setOf(TimePhase.NOON, TimePhase.EVENING, TimePhase.NIGHT), setOf(WeatherType.CLOUDY, WeatherType.LIGHT_RAIN, WeatherType.HEAVY_RAIN), 1.1f, 0xFFA2AEB5.toInt(), setOf("bait_pellet", "bait_worm")),
        FishSpecies("koi_emas", "Koi Emas Danau", setOf(WaterBiome.LAKE), FishRarity.EPIC, 1.5f, 4.8f, 115000, 0.88f, setOf(TimePhase.MORNING, TimePhase.EVENING), setOf(WeatherType.FOG, WeatherType.SUNNY, WeatherType.LIGHT_RAIN), 1.2f, 0xFFFF983F.toInt(), setOf("bait_pellet", "bait_lure")),
        FishSpecies("arwana", "Arwana Super Red", setOf(WaterBiome.LAKE), FishRarity.LEGENDARY, 2.0f, 5.2f, 210000, 1.15f, setOf(TimePhase.NIGHT, TimePhase.MORNING), setOf(WeatherType.FOG, WeatherType.LIGHT_RAIN, WeatherType.STORM), 1.5f, 0xFFE84838.toInt(), setOf("bait_lure", "bait_shrimp")),
        // Pantai & Dermaga (Beach)
        FishSpecies("kembung", "Ikan Kembung", setOf(WaterBiome.BEACH), FishRarity.COMMON, 0.25f, 0.9f, 32000, 0.38f, setOf(TimePhase.MORNING, TimePhase.NOON), setOf(WeatherType.SUNNY, WeatherType.WINDY), 0.8f, 0xFF81B2C9.toInt(), setOf("bait_shrimp")),
        FishSpecies("bandeng", "Ikan Bandeng", setOf(WaterBiome.BEACH), FishRarity.COMMON, 0.5f, 2.1f, 38000, 0.52f, setOf(TimePhase.MORNING, TimePhase.EVENING), setOf(WeatherType.SUNNY, WeatherType.CLOUDY), 0.9f, 0xFFB8C7D1.toInt(), setOf("bait_pellet", "bait_shrimp")),
        FishSpecies("kakap", "Kakap Merah", setOf(WaterBiome.BEACH, WaterBiome.OCEAN), FishRarity.RARE, 1.5f, 6.2f, 75000, 0.82f, setOf(TimePhase.EVENING, TimePhase.NIGHT, TimePhase.MORNING), setOf(WeatherType.CLOUDY, WeatherType.LIGHT_RAIN, WeatherType.SUNNY), 1.2f, 0xFFDF4D48.toInt(), setOf("bait_shrimp", "bait_lure")),
        FishSpecies("kerapu", "Kerapu Karang", setOf(WaterBiome.BEACH, WaterBiome.OCEAN), FishRarity.RARE, 1.8f, 7.5f, 88000, 0.92f, setOf(TimePhase.NOON, TimePhase.EVENING), setOf(WeatherType.SUNNY, WeatherType.CLOUDY), 1.5f, 0xFF8F744A.toInt(), setOf("bait_shrimp", "bait_lure")),
        // Laut (Ocean)
        FishSpecies("barakuda", "Barakuda Perak", setOf(WaterBiome.OCEAN, WaterBiome.BEACH), FishRarity.EPIC, 3.0f, 11.5f, 95000, 1.08f, setOf(TimePhase.MORNING, TimePhase.EVENING, TimePhase.NIGHT), setOf(WeatherType.WINDY, WeatherType.CLOUDY, WeatherType.LIGHT_RAIN), 1.6f, 0xFF9EB4BF.toInt(), setOf("bait_lure", "bait_shrimp")),
        FishSpecies("pari", "Ikan Pari Bintik", setOf(WaterBiome.OCEAN), FishRarity.EPIC, 4.0f, 14.0f, 82000, 1.15f, setOf(TimePhase.NIGHT, TimePhase.EVENING), setOf(WeatherType.FOG, WeatherType.LIGHT_RAIN, WeatherType.STORM), 1.8f, 0xFF516E7C.toInt(), setOf("bait_shrimp")),
        FishSpecies("tuna", "Tuna Sirip Kuning", setOf(WaterBiome.OCEAN), FishRarity.LEGENDARY, 8.0f, 24.0f, 120000, 1.32f, setOf(TimePhase.MORNING, TimePhase.NOON, TimePhase.EVENING), setOf(WeatherType.SUNNY, WeatherType.WINDY, WeatherType.CLOUDY), 2.0f, 0xFF2B679E.toInt(), setOf("bait_lure", "bait_shrimp"))
    )

    fun speciesById(id: String): FishSpecies? = fishSpecies.find { it.id == id }
}

data class MenuFoodItem(
    val id: String,
    val name: String,
    val place: String,
    val price: Int,
    val energyGain: Int,
    val description: String
)

val FoodMenu = listOf(
    MenuFoodItem("nasi_goreng", "Nasi Goreng Nelayan", "Restoran Mall", 32000, 45, "Memulihkan tenaga + fokus memancing."),
    MenuFoodItem("kopi_susu", "Es Kopi Susu Senja", "Kafe Taman", 22000, 25, "Menambah stamina berjalan & berlari."),
    MenuFoodItem("bakso", "Bakso Ikan Hangat", "Warung Desa", 18000, 35, "Cocok saat hujan & malam hari."),
    MenuFoodItem("sate_ikan", "Sate Laut Bakar", "Resort Pantai", 42000, 60, "Energi penuh + mood bahagia.")
)
