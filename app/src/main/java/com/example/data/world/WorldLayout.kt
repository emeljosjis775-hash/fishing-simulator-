package com.example.data.world

import com.example.data.model.LocationCategory
import com.example.data.model.WaterBiome
import com.example.data.model.WorldLocation
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Single Source of Truth for the 3D Open World Geometry, Interactive Map,
 * Water Biomes, Roads, Buildings, Home Interior, NPC Routes, and Collisions.
 */
object WorldLayout {
    const val WORLD_HALF = 175f
    const val WATER_LEVEL_OCEAN = -0.35f
    const val WATER_LEVEL_RIVER = -0.25f
    const val WATER_LEVEL_LAKE = 2.6f

    // --- Home Blueprint (Center around x=-46, z=-30) ---
    const val HOME_X = -46f
    const val HOME_Z = -30f
    const val HOME_W = 14f   // X span: -53..-39
    const val HOME_D = 12f   // Z span: -36..-24
    const val GARAGE_X = -34f
    const val GARAGE_Z = -30f
    const val GARAGE_W = 10f // X span: -39..-29
    const val GARAGE_D = 9f  // Z span: -34.5..-25.5

    // Spawn inside Bedroom (West-North room of Home)
    const val SPAWN_X = -49.5f
    const val SPAWN_Z = -32.2f
    const val SPAWN_YAW = 1.1f

    data class RoadSegment(val x1: Float, val z1: Float, val x2: Float, val z2: Float, val width: Float, val isMain: Boolean = true)

    // Non-linear branching roads with central roundabout (0, -4)
    val ROUNDABOUT_X = 0f
    val ROUNDABOUT_Z = -4f
    val ROUNDABOUT_OUTER_R = 16f
    val ROUNDABOUT_INNER_R = 7.5f

    val roads: List<RoadSegment> = listOf(
        // Residential loop branching from West of Roundabout toward Player House & Neighbors
        RoadSegment(-16f, -4f, -34f, -4f, 8.5f, true),
        RoadSegment(-34f, -4f, -48f, -15f, 7.5f, false),
        RoadSegment(-48f, -15f, -68f, -15f, 7.0f, false),
        RoadSegment(-68f, -15f, -74f, -46f, 7.0f, false),
        RoadSegment(-74f, -46f, -34f, -46f, 7.0f, false),
        RoadSegment(-34f, -46f, -34f, -4f, 7.2f, false),
        // North-West Boulevard to Grand Plaza Mall & Parking
        RoadSegment(-11f, -15f, -24f, -52f, 9.5f, true),
        RoadSegment(-24f, -52f, -56f, -78f, 9.0f, true),
        RoadSegment(-56f, -78f, -28f, -96f, 8.0f, false),
        // North Boulevard to Gas Station crossroads & Toko Pancing district
        RoadSegment(0f, -20f, 0f, -58f, 9.5f, true),
        RoadSegment(0f, -58f, 34f, -70f, 8.5f, true),
        RoadSegment(34f, -70f, 52f, -52f, 8.0f, false),
        // Mountain Lake scenic winding road from Toko Pancing North-East
        RoadSegment(34f, -70f, 64f, -95f, 7.0f, false),
        RoadSegment(64f, -95f, 92f, -92f, 6.5f, false),
        // East Rural Road crossing River Bridge toward Rice Paddies & Pasar
        RoadSegment(16f, -4f, 44f, 4f, 8.5f, true),
        RoadSegment(44f, 4f, 78f, 12f, 8.0f, true), // passes across river bridge around x=66..76
        RoadSegment(78f, 12f, 108f, 4f, 7.0f, false),
        RoadSegment(78f, 12f, 95f, -32f, 6.5f, false),
        RoadSegment(95f, -32f, 52f, -52f, 6.5f, false),
        // South-West Coastal Highway to Workshop (Bengkel), Beach & Resort
        RoadSegment(0f, 12f, -14f, 48f, 9.5f, true),
        RoadSegment(-14f, 48f, -46f, 68f, 8.5f, true),
        RoadSegment(-46f, 68f, 0f, 82f, 8.5f, true),
        // South-East Harbor Road to Pier (Dermaga) & Pelabuhan
        RoadSegment(0f, 82f, 42f, 78f, 8.0f, true),
        RoadSegment(42f, 78f, 78f, 62f, 7.5f, false),
        RoadSegment(78f, 62f, 104f, 46f, 7.0f, false),
        // Side alley linking Mall to Gas Station
        RoadSegment(-24f, -52f, 0f, -58f, 7.2f, false)
    )

    data class BuildingDef(
        val id: String,
        val name: String,
        val x: Float,
        val z: Float,
        val w: Float,
        val d: Float,
        val h: Float,
        val colorRgb: Int,
        val roofColorRgb: Int,
        val yaw: Float = 0f,
        val enterable: Boolean = false,
        val signColorRgb: Int = 0xFFF5A623.toInt()
    )

    val buildings: List<BuildingDef> = listOf(
        // Neighbor houses in residential complex
        BuildingDef("house_n1", "Rumah Tetangga A", -62f, -30f, 9f, 8f, 5.2f, 0xFFE9DFD0.toInt(), 0xFF9C513B.toInt()),
        BuildingDef("house_n2", "Rumah Tetangga B", -54f, -58f, 10f, 8.5f, 5.6f, 0xFFD9E3E8.toInt(), 0xFF496272.toInt()),
        BuildingDef("house_n3", "Rumah Tetangga C", -82f, -30f, 8.5f, 8f, 4.9f, 0xFFF1E4C9.toInt(), 0xFFB06D3B.toInt()),
        // City center landmarks
        BuildingDef("mall", "Grand Plaza Mall", -58f, -92f, 34f, 22f, 11.5f, 0xFFDDE5EA.toInt(), 0xFF335C6E.toInt(), 0.25f, true, 0xFF4FD1C5.toInt()),
        BuildingDef("tackle_shop", "Toko Pancing Bahari", 38f, -58f, 14f, 10f, 5.8f, 0xFFEEE2CC.toInt(), 0xFF1F7A8C.toInt(), -0.35f, true, 0xFFF5A623.toInt()),
        BuildingDef("sport_shop", "Toko Outdoor & Sport", 20f, -84f, 13f, 10f, 6.2f, 0xFFCFE0DC.toInt(), 0xFF2D594F.toInt(), 0.1f, false, 0xFF28C76F.toInt()),
        BuildingDef("gas_station", "Pom Bensin Utama", -6f, -44f, 16f, 12f, 5.0f, 0xFFF4F4F4.toInt(), 0xFFD64545.toInt(), 0f, false, 0xFFE53935.toInt()),
        BuildingDef("workshop", "Bengkel Jaya Motor", -28f, 36f, 14f, 10f, 5.6f, 0xFFCFD6DC.toInt(), 0xFF3D4B56.toInt(), 0.35f, false, 0xFFF5A623.toInt()),
        BuildingDef("cafe", "Kafe Taman Senja", 14f, 22f, 11f, 9f, 4.8f, 0xFFF5EBDC.toInt(), 0xFF6B4F3A.toInt(), -0.25f, true, 0xFFF5A623.toInt()),
        BuildingDef("restaurant", "Restoran Rasa Laut", -4f, 66f, 15f, 11f, 5.4f, 0xFFEEDCC8.toInt(), 0xFFB8543B.toInt(), 0.1f, true, 0xFFEF5A5A.toInt()),
        BuildingDef("electronic", "Toko Elektronik", -28f, -72f, 13f, 10f, 7.0f, 0xFFC7D5E0.toInt(), 0xFF2E4761.toInt(), 0.2f, false, 0xFF4FD1C5.toInt()),
        BuildingDef("clothing", "Butik Pakaian", -4f, -78f, 11f, 9.5f, 6.6f, 0xFFF1E3E6.toInt(), 0xFF754E5A.toInt(), -0.1f, false, 0xFFF5A623.toInt()),
        // Countryside (Pedesaan)
        BuildingDef("market", "Pasar Tradisional", 94f, -8f, 22f, 14f, 5.2f, 0xFFEBD9B9.toInt(), 0xFF9E5A38.toInt(), -0.15f, true, 0xFF28C76F.toInt()),
        BuildingDef("warung", "Warung Mbak Sari", 44f, 14f, 9f, 7f, 4.0f, 0xFFE2CCA8.toInt(), 0xFF8C4A2F.toInt(), 0.2f, false, 0xFFF5A623.toInt()),
        BuildingDef("village_h1", "Rumah Desa 1", 98f, 24f, 9f, 7.5f, 4.5f, 0xFFD9C09A.toInt(), 0xFF7D4932.toInt(), 0.1f),
        BuildingDef("village_h2", "Rumah Desa 2", 114f, -18f, 8.5f, 7f, 4.4f, 0xFFE7D3B3.toInt(), 0xFF8F5436.toInt(), -0.25f),
        BuildingDef("village_h3", "Rumah Desa 3", 88f, -44f, 9f, 7.5f, 4.5f, 0xFFE4D8C1.toInt(), 0xFF735038.toInt(), 0.3f),
        // Beach Resort & Harbor
        BuildingDef("resort", "Resort Pantai Biru", -54f, 82f, 18f, 11f, 7.5f, 0xFFF7F0E4.toInt(), 0xFF2B8C99.toInt(), 0.2f, false, 0xFF4FD1C5.toInt()),
        BuildingDef("harbor_hq", "Gudang Pelabuhan", 56f, 82f, 16f, 10f, 6.2f, 0xFFC5D0D8.toInt(), 0xFF395870.toInt(), -0.2f, false, 0xFFF5A623.toInt()),
        BuildingDef("camp_cabin", "Pos Camping Danau", 100f, -104f, 9f, 7f, 4.2f, 0xFFB88C5D.toInt(), 0xFF4D6B48.toInt(), 0.4f)
    )

    val locations: List<WorldLocation> = listOf(
        WorldLocation("home", "Rumah Pemain", "Kamar Tidur, Dapur & Garasi", HOME_X, HOME_Z, LocationCategory.HOME, recommendedHint = "Ambil alat pancing di Garasi"),
        WorldLocation("garage", "Garasi & Rak Pancing", "Kendaraan & Penyimpanan Alat", GARAGE_X, GARAGE_Z, LocationCategory.HOME, recommendedHint = "Siapkan joran, reel, senar, kail, umpan"),
        WorldLocation("mall", "Grand Plaza Mall", "Belanja, Pakaian, Elektronik & Makan", -58f, -92f, LocationCategory.SHOP),
        WorldLocation("tackle_shop", "Toko Pancing Bahari", "Beli alat & jual ikan hasil tangkapan", 38f, -58f, LocationCategory.SHOP),
        WorldLocation("gas_station", "Pom Bensin Utama", "Isi bahan bakar kendaraan", -6f, -44f, LocationCategory.SERVICE),
        WorldLocation("workshop", "Bengkel Jaya Motor", "Servis & beli kendaraan baru", -28f, 36f, LocationCategory.SERVICE),
        WorldLocation("cafe", "Kafe Taman Senja", "Minum kopi & pulihkan stamina", 14f, 22f, LocationCategory.FOOD),
        WorldLocation("restaurant", "Restoran Rasa Laut", "Makan siang & makan malam", -4f, 66f, LocationCategory.FOOD),
        WorldLocation("market", "Pasar Tradisional", "Pasar desa & jual ikan segar", 94f, -8f, LocationCategory.SHOP),
        WorldLocation("park", "Taman Kota", "Air mancur, bangku & area bermain", 16f, -28f, LocationCategory.SOCIAL),
        WorldLocation("resort", "Resort Pantai Biru", "Wisata pantai & area santai", -54f, 82f, LocationCategory.SOCIAL),
        WorldLocation("camping", "Camping Ground Danau", "Tenda, api unggun & bukit pinus", 106f, -108f, LocationCategory.NATURE),
        // Fishing Spots
        WorldLocation("spot_river_bridge", "Sungai Jembatan Desa", "Spot air tawar — Nila, Lele, Gurame", 64f, 18f, LocationCategory.FISHING, WaterBiome.RIVER, "Terbaik: Pagi & Sore (Cacing/Pelet)"),
        WorldLocation("spot_river_north", "Hulu Sungai Sawah", "Spot air tenang dekat persawahan", 62f, -28f, LocationCategory.FISHING, WaterBiome.RIVER, "Terbaik: Hujan Ringan (Lele/Baung)"),
        WorldLocation("spot_lake_dock", "Dermaga Danau Gunung", "Air terjun — Mas, Gabus, Koi, Arwana", 108f, -82f, LocationCategory.FISHING, WaterBiome.LAKE, "Terbaik: Pagi/Malam & Kabut"),
        WorldLocation("spot_beach_pier", "Dermaga Pantai Pasir", "Pantai selatan — Kembung, Kakap, Kerapu", 8f, 108f, LocationCategory.FISHING, WaterBiome.BEACH, "Terbaik: Sore (Udang Hidup)"),
        WorldLocation("spot_harbor", "Pelabuhan Laut Lepas", "Dermaga dalam — Barakuda, Pari, Tuna", 54f, 104f, LocationCategory.FISHING, WaterBiome.OCEAN, "Wajib Joran/Senar Kuat & Lure"),
        WorldLocation("spot_island", "Pulau Kecil Karang", "Spot langka lepas pantai", -28f, 134f, LocationCategory.FISHING, WaterBiome.OCEAN, "Favorit Tuna & Pari Bintik")
    )

    // River center X as a smooth winding spline of Z
    fun riverCenterX(z: Float): Float {
        return 71f + 10f * sin(z * 0.042f) + 5f * cos(z * 0.095f)
    }

    fun riverHalfWidth(z: Float): Float {
        return 8.5f + 2.0f * sin(z * 0.06f)
    }

    // Distance to Mountain Lake center
    const val LAKE_X = 122f
    const val LAKE_Z = -84f
    const val LAKE_RX = 28f
    const val LAKE_RZ = 22f

    // Island center in Ocean
    const val ISLAND_X = -28f
    const val ISLAND_Z = 142f
    const val ISLAND_R = 16f

    // Beach shoreline Z smoothly curving
    fun shorelineZ(x: Float): Float {
        return 93f + 6f * sin(x * 0.032f) + 3.5f * cos(x * 0.07f)
    }

    fun getBridgeDeckY(): Float = 1.6f

    fun isOnBridge(x: Float, z: Float): Boolean {
        return x in 56f..86f && z in 4f..19f
    }

    fun isOnPier(x: Float, z: Float): Boolean {
        // Beach Pier (x: 4..12, z: 88..118)
        if (x in 4f..12f && z in 88f..118f) return true
        // Harbor Pier (x: 48..58, z: 86..112)
        if (x in 48f..58f && z in 86f..112f) return true
        // Lake Dock (x: 96..112, z: -87..-80)
        if (x in 96f..112f && z in -87f..-80f) return true
        // Island Jetty
        if (x in -32f..-24f && z in 122f..136f) return true
        return false
    }

    fun getWaterBiome(x: Float, z: Float): WaterBiome {
        // Small island stays dry
        if (hypot(x - ISLAND_X, z - ISLAND_Z) < ISLAND_R - 2.5f) return WaterBiome.NONE
        // Ocean & Beach south of shoreline
        val shoreZ = shorelineZ(x)
        if (z > shoreZ + 22f) return WaterBiome.OCEAN
        if (z > shoreZ) return WaterBiome.BEACH
        // Mountain lake
        val lx = (x - LAKE_X) / LAKE_RX
        val lz = (z - LAKE_Z) / LAKE_RZ
        if (lx * lx + lz * lz < 1.0f) return WaterBiome.LAKE
        // Winding River (from z=-66 to shoreZ+5)
        if (z in -66f..(shoreZ + 4f)) {
            val rx = riverCenterX(z)
            if (abs(x - rx) < riverHalfWidth(z)) return WaterBiome.RIVER
        }
        return WaterBiome.NONE
    }

    fun waterSurfaceY(biome: WaterBiome): Float = when (biome) {
        WaterBiome.LAKE -> WATER_LEVEL_LAKE
        WaterBiome.RIVER -> WATER_LEVEL_RIVER
        WaterBiome.BEACH, WaterBiome.OCEAN -> WATER_LEVEL_OCEAN
        WaterBiome.NONE -> -10f
    }

    fun waterDepthAt(x: Float, z: Float): Float {
        val biome = getWaterBiome(x, z)
        if (biome == WaterBiome.NONE) return 0f
        return max(0.35f, waterSurfaceY(biome) - rawGroundHeight(x, z))
    }

    /** Exact terrain elevation including river bed, lake basin, mountains, island, beach slope */
    fun rawGroundHeight(x: Float, z: Float): Float {
        var h = 0f

        // Rolling hills in far North & North-East behind lake (waterfall cliff!)
        if (z < -70f) {
            val t = (-70f - z) / 80f
            h += t * t * 14f
        }
        // Waterfall mountain ridge NE of lake
        val cliffDist = hypot(x - 142f, z + 114f)
        if (cliffDist < 42f) {
            val k = 1f - cliffDist / 42f
            h += k * k * 16f
        }
        // Gentle west hills
        if (x < -95f) {
            val t = (-95f - x) / 60f
            h += t * t * 10f
        }
        // Slight rolling natural variation outside flat town center
        val centerDist = hypot(x, z)
        if (centerDist > 55f) {
            val f = min(1f, (centerDist - 55f) / 60f)
            h += f * (0.65f * sin(x * 0.045f) * cos(z * 0.045f) + 0.35f * sin(x * 0.09f + z * 0.07f))
        }

        // Flatten Player Home & Town pads cleanly
        if (x in -92f..55f && z in -106f..86f) {
            h *= 0.12f
        }

        // Beach slope down to ocean
        val shoreZ = shorelineZ(x)
        if (z > shoreZ - 14f) {
            val t = (z - (shoreZ - 14f)) / 42f
            h -= min(1.0f, t) * 3.8f
        }

        // Small Island rising out of ocean
        val islandDist = hypot(x - ISLAND_X, z - ISLAND_Z)
        if (islandDist < ISLAND_R + 6f) {
            val t = max(0f, 1f - islandDist / (ISLAND_R + 6f))
            h = max(h, -2.5f + t * 5.2f)
        }

        // River carved bed
        if (z in -66f..(shoreZ + 6f)) {
            val dx = abs(x - riverCenterX(z))
            val hw = riverHalfWidth(z)
            if (dx < hw + 5f) {
                val blend = max(0f, 1f - dx / (hw + 5f))
                h -= blend * 2.4f
            }
        }

        // Mountain Lake basin
        val lx = (x - LAKE_X) / (LAKE_RX + 6f)
        val lz = (z - LAKE_Z) / (LAKE_RZ + 6f)
        val lDist = sqrt(lx * lx + lz * lz)
        if (lDist < 1.25f) {
            val blend = max(0f, 1f - lDist / 1.25f)
            h = h * (1f - blend) + 0.8f * blend
            if (lDist < 0.85f) {
                h -= (0.85f - lDist) * 1.4f
            }
        }

        return h
    }

    /** Walkable height accounting for bridges and piers */
    fun walkableHeight(x: Float, z: Float): Float {
        var h = rawGroundHeight(x, z)
        if (isOnBridge(x, z)) h = max(h, getBridgeDeckY())
        if (isOnPier(x, z)) {
            val deck = if (z < -60f) WATER_LEVEL_LAKE + 0.55f else WATER_LEVEL_OCEAN + 0.95f
            h = max(h, deck)
        }
        return h
    }

    fun isInsidePlayerHouse(x: Float, z: Float): Boolean {
        return x in (HOME_X - HOME_W / 2f)..(HOME_X + HOME_W / 2f) &&
               z in (HOME_Z - HOME_D / 2f)..(HOME_Z + HOME_D / 2f)
    }

    fun isInsideGarage(x: Float, z: Float): Boolean {
        return x in (GARAGE_X - GARAGE_W / 2f)..(GARAGE_X + GARAGE_W / 2f) &&
               z in (GARAGE_Z - GARAGE_D / 2f)..(GARAGE_Z + GARAGE_D / 2f)
    }

    fun distToSegment(px: Float, pz: Float, s: RoadSegment): Float {
        val dx = s.x2 - s.x1
        val dz = s.z2 - s.z1
        val len2 = dx * dx + dz * dz
        if (len2 < 0.001f) return hypot(px - s.x1, pz - s.z1)
        val t = max(0f, min(1f, ((px - s.x1) * dx + (pz - s.z1) * dz) / len2))
        return hypot(px - (s.x1 + t * dx), pz - (s.z1 + t * dz))
    }

    fun isOnRoad(x: Float, z: Float): Boolean {
        val rDist = hypot(x - ROUNDABOUT_X, z - ROUNDABOUT_Z)
        if (rDist in ROUNDABOUT_INNER_R..ROUNDABOUT_OUTER_R) return true
        for (s in roads) {
            if (distToSegment(x, z, s) <= s.width * 0.5f) return true
        }
        return false
    }

    /** Check if a road/building prevents tree spawning */
    fun isClearForTree(x: Float, z: Float): Boolean {
        if (abs(x) > WORLD_HALF - 8f || abs(z) > WORLD_HALF - 8f) return false
        if (getWaterBiome(x, z) != WaterBiome.NONE) return false
        if (isOnRoad(x, z)) return false
        if (hypot(x - ROUNDABOUT_X, z - ROUNDABOUT_Z) < ROUNDABOUT_OUTER_R + 4f) return false
        // Player house & garage & yard
        if (x in -58f..-24f && z in -40f..-18f) return false
        // Rice paddy zone stays clear
        if (x in 100f..146f && z in 12f..54f) return false
        // Check buildings padding
        for (b in buildings) {
            val pad = max(b.w, b.d) * 0.65f + 2.5f
            if (abs(x - b.x) < pad && abs(z - b.z) < pad) return false
        }
        return true
    }

    /** Resolve simple circular collision against solid non-enterable buildings & home exterior walls */
    fun resolveCollision(
        x: Float,
        z: Float,
        radius: Float,
        frontDoorOpen: Boolean,
        garageDoorOpen: Boolean
    ): Pair<Float, Float> {
        var nx = x.coerceIn(-WORLD_HALF + 6f, WORLD_HALF - 6f)
        var nz = z.coerceIn(-WORLD_HALF + 6f, WORLD_HALF - 6f)

        // Prevent walking into deep ocean/lake water unless on pier/bridge
        if (!isOnBridge(nx, nz) && !isOnPier(nx, nz)) {
            val biome = getWaterBiome(nx, nz)
            if (biome != WaterBiome.NONE && waterDepthAt(nx, nz) > 0.9f) {
                // Soft push back slightly toward dry land
                if (biome == WaterBiome.BEACH || biome == WaterBiome.OCEAN) {
                    val shoreZ = shorelineZ(nx)
                    if (hypot(nx - ISLAND_X, nz - ISLAND_Z) > ISLAND_R) {
                        nz = min(nz, shoreZ + 2.2f)
                    }
                }
            }
        }

        // Solid buildings (except enterable interiors leave open doorway fronts)
        for (b in buildings) {
            if (b.id == "mall" || b.id == "tackle_shop") continue // walkable interior zones!
            val hw = b.w * 0.5f + radius
            val hd = b.d * 0.5f + radius
            val dx = nx - b.x
            val dz = nz - b.z
            if (abs(dx) < hw && abs(dz) < hd) {
                val pushX = hw - abs(dx)
                val pushZ = hd - abs(dz)
                if (pushX < pushZ) {
                    nx = if (dx > 0) b.x + hw else b.x - hw
                } else {
                    nz = if (dz > 0) b.z + hd else b.z - hd
                }
            }
        }

        // Front door of player house (south wall z = -24, x = -47..-44)
        val homeSouth = HOME_Z + HOME_D / 2f
        if (!frontDoorOpen && abs(nz - homeSouth) < radius + 0.3f && nx in -48.0f..-43.8f) {
            nz = if (nz >= homeSouth) homeSouth + radius + 0.3f else homeSouth - radius - 0.3f
        }
        // Garage door (south wall z = -25.5, x = -37.2..-30.8)
        val garSouth = GARAGE_Z + GARAGE_D / 2f
        if (!garageDoorOpen && abs(nz - garSouth) < radius + 0.3f && nx in -37.6f..-30.4f) {
            nz = if (nz >= garSouth) garSouth + radius + 0.3f else garSouth - radius - 0.3f
        }

        return nx to nz
    }

    /** Ambient road loop waypoints for moving NPC traffic */
    val trafficLoops: List<List<Pair<Float, Float>>> = listOf(
        listOf(
            -12f to -4f, -34f to -4f, -34f to -46f, -74f to -46f,
            -68f to -15f, -48f to -15f, -34f to -4f, -12f to -4f
        ),
        listOf(
            0f to -18f, 0f to -58f, 34f to -70f, 52f to -52f,
            95f to -32f, 78f to 12f, 44f to 4f, 16f to -4f, 0f to -18f
        ),
        listOf(
            0f to 12f, -14f to 48f, -46f to 68f, 0f to 82f,
            42f to 78f, 78f to 62f, 42f to 78f, 0f to 82f, 0f to 12f
        )
    )

    /** Determine closest water biome within cast distance ahead of player */
    fun findWaterAhead(px: Float, pz: Float, yaw: Float, maxDist: Float = 18f): Triple<WaterBiome, Float, Float>? {
        val dirX = sin(yaw)
        val dirZ = cos(yaw)
        var d = 3f
        while (d <= maxDist) {
            val tx = px + dirX * d
            val tz = pz + dirZ * d
            val biome = getWaterBiome(tx, tz)
            if (biome != WaterBiome.NONE) {
                return Triple(biome, tx, tz)
            }
            d += 1.5f
        }
        // Fallback radial check if player stands right beside shore
        for (a in 0 until 8) {
            val ang = a * (Math.PI.toFloat() / 4f)
            val tx = px + sin(ang) * 7.5f
            val tz = pz + cos(ang) * 7.5f
            val biome = getWaterBiome(tx, tz)
            if (biome != WaterBiome.NONE) {
                return Triple(biome, tx, tz)
            }
        }
        return null
    }
}
