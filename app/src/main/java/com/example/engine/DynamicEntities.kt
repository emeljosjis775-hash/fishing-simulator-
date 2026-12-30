package com.example.engine

import com.example.data.model.TimePhase
import com.example.data.model.WaterBiome
import com.example.data.model.timePhaseForHour
import com.example.data.world.WorldLayout
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class NpcActivity {
    WALKING,
    JOGGING,
    FISHING,
    SITTING_CAFE,
    SHOPPING,
    TALKING,
    PHONE
}

class NpcEntity(
    val id: Int,
    var name: String,
    var x: Float,
    var z: Float,
    var yaw: Float,
    val heightScale: Float,
    val shirtColorRgb: Int,
    val pantsColorRgb: Int,
    val skinColorRgb: Int,
    val hatColorRgb: Int?,
    var activity: NpcActivity,
    val homeX: Float,
    val homeZ: Float,
    var targetX: Float,
    var targetZ: Float,
    var animPhase: Float,
    var stateTimer: Float
)

class TrafficCar(
    val loopIndex: Int,
    var waypointIndex: Int,
    var x: Float,
    var z: Float,
    var yaw: Float,
    val speed: Float,
    val colorRgb: Int,
    val isMotorcycle: Boolean
)

class SwimmingFish(
    val biome: WaterBiome,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    val centerX: Float,
    val centerZ: Float,
    val radius: Float,
    val colorRgb: Int,
    val scale: Float,
    var speed: Float,
    var phase: Float
)

class DynamicWorldSim {
    val npcs = mutableListOf<NpcEntity>()
    val traffic = mutableListOf<TrafficCar>()
    val fishList = mutableListOf<SwimmingFish>()
    private val rng = Random(77)

    init {
        spawnNpcs()
        spawnTraffic()
        spawnFish()
    }

    private fun spawnNpcs() {
        val skins = intArrayOf(0xFFD9A67D.toInt(), 0xFFC58D62.toInt(), 0xFFE8BE9E.toInt(), 0xFFB07B52.toInt())
        val shirts = intArrayOf(
            0xFF28A49B.toInt(), 0xFFE66C52.toInt(), 0xFF3E6B99.toInt(), 0xFFF5A623.toInt(),
            0xFF8E6BB8.toInt(), 0xFF4CAF50.toInt(), 0xFFE57373.toInt(), 0xFF455A64.toInt(),
            0xFFECEFF1.toInt(), 0xFF795548.toInt()
        )
        val pants = intArrayOf(0xFF2B3A4A.toInt(), 0xFF3F464D.toInt(), 0xFF5C4E3E.toInt(), 0xFF263238.toInt())
        val names = listOf(
            "Budi", "Siti", "Andi", "Rina", "Pak Joko", "Bu Ani", "Dedi", "Maya", "Rizky", "Tari",
            "Agus", "Dewi", "Fajar", "Nadia", "Hendra", "Wulan", "Eko", "Putri", "Bayu", "Lina",
            "Rama", "Vina", "Tono", "Sari", "Dimas", "Ayu", "Yusuf", "Kartika", "Ilham", "Bella",
            "Arif", "Citra", "Yoga", "Shinta", "Guntur", "Nisa", "Reza", "Melati"
        )

        val anchorSpots = listOf(
            // Fishermen by River, Lake & Pier
            Triple(62f, 18f, NpcActivity.FISHING),
            Triple(60f, -24f, NpcActivity.FISHING),
            Triple(105f, -82f, NpcActivity.FISHING),
            Triple(8f, 114f, NpcActivity.FISHING),
            Triple(53f, 108f, NpcActivity.FISHING),
            // Mall shoppers
            Triple(-56f, -89f, NpcActivity.SHOPPING),
            Triple(-62f, -87f, NpcActivity.SHOPPING),
            Triple(-52f, -84f, NpcActivity.WALKING),
            Triple(-48f, -79f, NpcActivity.PHONE),
            // Tackle shop keeper & visitors
            Triple(38f, -59f, NpcActivity.TALKING),
            Triple(36f, -54f, NpcActivity.SHOPPING),
            // Park & Cafe
            Triple(14f, 25f, NpcActivity.SITTING_CAFE),
            Triple(16f, 26f, NpcActivity.SITTING_CAFE),
            Triple(12f, -26f, NpcActivity.JOGGING),
            Triple(20f, -24f, NpcActivity.TALKING),
            Triple(18f, -31f, NpcActivity.PHONE),
            // Market & Village
            Triple(92f, -6f, NpcActivity.TALKING),
            Triple(97f, -5f, NpcActivity.SHOPPING),
            Triple(89f, -10f, NpcActivity.WALKING),
            Triple(44f, 18f, NpcActivity.SITTING_CAFE),
            // Restaurant & Beach
            Triple(-4f, 70f, NpcActivity.SITTING_CAFE),
            Triple(-1f, 71f, NpcActivity.TALKING),
            Triple(-32f, 89f, NpcActivity.WALKING),
            Triple(-18f, 92f, NpcActivity.JOGGING),
            // Residential street pedestrians
            Triple(-38f, -16f, NpcActivity.WALKING),
            Triple(-56f, -18f, NpcActivity.WALKING),
            Triple(-6f, -18f, NpcActivity.WALKING),
            Triple(22f, -6f, NpcActivity.WALKING),
            Triple(-22f, -48f, NpcActivity.WALKING),
            Triple(12f, -64f, NpcActivity.WALKING),
            Triple(102f, -104f, NpcActivity.TALKING),
            Triple(48f, 84f, NpcActivity.WALKING),
            Triple(-48f, 74f, NpcActivity.WALKING),
            Triple(78f, 16f, NpcActivity.WALKING),
            Triple(-14f, 44f, NpcActivity.PHONE),
            Triple(34f, -68f, NpcActivity.WALKING),
            Triple(-24f, -68f, NpcActivity.SHOPPING),
            Triple(8f, 102f, NpcActivity.WALKING)
        )

        for (i in anchorSpots.indices) {
            val (ax, az, act) = anchorSpots[i]
            npcs += NpcEntity(
                id = i,
                name = names[i % names.size],
                x = ax,
                z = az,
                yaw = rng.nextFloat() * 6.28f,
                heightScale = 0.88f + rng.nextFloat() * 0.24f,
                shirtColorRgb = shirts[i % shirts.size],
                pantsColorRgb = pants[i % pants.size],
                skinColorRgb = skins[i % skins.size],
                hatColorRgb = if (i % 3 == 0 || act == NpcActivity.FISHING) shirts[(i + 3) % shirts.size] else null,
                activity = act,
                homeX = ax,
                homeZ = az,
                targetX = ax + (rng.nextFloat() - 0.5f) * 10f,
                targetZ = az + (rng.nextFloat() - 0.5f) * 10f,
                animPhase = rng.nextFloat() * 6.28f,
                stateTimer = 2f + rng.nextFloat() * 6f
            )
        }
    }

    private fun spawnTraffic() {
        val carCols = intArrayOf(0xFFD94A4A.toInt(), 0xFF3976A8.toInt(), 0xFFECEFF1.toInt(), 0xFFF5A623.toInt(), 0xFF288B68.toInt(), 0xFF455A64.toInt())
        WorldLayout.trafficLoops.forEachIndexed { li, loop ->
            for (k in 0..2) {
                val wi = (k * 2) % loop.size
                val (sx, sz) = loop[wi]
                traffic += TrafficCar(
                    loopIndex = li,
                    waypointIndex = (wi + 1) % loop.size,
                    x = sx,
                    z = sz,
                    yaw = 0f,
                    speed = 6.5f + rng.nextFloat() * 4.5f,
                    colorRgb = carCols[(li * 3 + k) % carCols.size],
                    isMotorcycle = (k == 1)
                )
            }
        }
    }

    private fun spawnFish() {
        val groups = listOf(
            Triple(WaterBiome.RIVER, 68f to 22f, 12f),
            Triple(WaterBiome.RIVER, 70f to -28f, 12f),
            Triple(WaterBiome.LAKE, WorldLayout.LAKE_X to WorldLayout.LAKE_Z, 18f),
            Triple(WaterBiome.BEACH, 8f to 116f, 18f),
            Triple(WaterBiome.OCEAN, 52f to 122f, 22f),
            Triple(WaterBiome.OCEAN, -26f to 126f, 18f)
        )
        val fishColors = mapOf(
            WaterBiome.RIVER to intArrayOf(0xFFD98757.toInt(), 0xFF8FA6A0.toInt(), 0xFF4B5C58.toInt()),
            WaterBiome.LAKE to intArrayOf(0xFFE5A243.toInt(), 0xFFFF7A3F.toInt(), 0xFFA2AEB5.toInt()),
            WaterBiome.BEACH to intArrayOf(0xFFDF4D48.toInt(), 0xFF81B2C9.toInt(), 0xFFB8C7D1.toInt()),
            WaterBiome.OCEAN to intArrayOf(0xFF2B679E.toInt(), 0xFF9EB4BF.toInt(), 0xFF516E7C.toInt())
        )
        for ((biome, center, rad) in groups) {
            val cols = fishColors[biome] ?: continue
            val surf = WorldLayout.waterSurfaceY(biome)
            repeat(6) { idx ->
                val a = rng.nextFloat() * 6.28f
                val d = 2f + rng.nextFloat() * (rad * 0.7f)
                fishList += SwimmingFish(
                    biome = biome,
                    x = center.first + cos(a) * d,
                    y = surf - 0.35f - rng.nextFloat() * 0.55f,
                    z = center.second + sin(a) * d,
                    yaw = a + 1.5f,
                    centerX = center.first,
                    centerZ = center.second,
                    radius = rad,
                    colorRgb = cols[idx % cols.size],
                    scale = 0.7f + rng.nextFloat() * 0.8f,
                    speed = 1.2f + rng.nextFloat() * 1.4f,
                    phase = rng.nextFloat() * 6.28f
                )
            }
        }
    }

    fun step(
        dt: Float,
        timeHour: Float,
        bobberActive: Boolean,
        bobberX: Float,
        bobberZ: Float,
        maxNpcs: Int
    ) {
        val phase = timePhaseForHour(timeHour)

        // Update NPCs with daily routine bias
        for (i in 0 until minOf(npcs.size, maxNpcs)) {
            val n = npcs[i]
            n.animPhase += dt * when (n.activity) {
                NpcActivity.JOGGING -> 9.5f
                NpcActivity.WALKING -> 5.4f
                NpcActivity.FISHING -> 1.8f
                else -> 2.2f
            }

            if (n.activity == NpcActivity.FISHING || n.activity == NpcActivity.SITTING_CAFE) {
                continue
            }

            n.stateTimer -= dt
            val dx = n.targetX - n.x
            val dz = n.targetZ - n.z
            val dist = hypot(dx, dz)

            if (n.activity == NpcActivity.WALKING || n.activity == NpcActivity.JOGGING || n.activity == NpcActivity.SHOPPING) {
                if (dist > 0.6f) {
                    val spd = if (n.activity == NpcActivity.JOGGING) 3.4f else 1.55f
                    val desiredYaw = atan2(dx, dz)
                    n.yaw = desiredYaw
                    val nx = n.x + (dx / dist) * spd * dt
                    val nz = n.z + (dz / dist) * spd * dt
                    if (WorldLayout.getWaterBiome(nx, nz) == WaterBiome.NONE || WorldLayout.isOnPier(nx, nz) || WorldLayout.isOnBridge(nx, nz)) {
                        n.x = nx
                        n.z = nz
                    } else {
                        n.stateTimer = 0f
                    }
                } else {
                    n.stateTimer = minOf(n.stateTimer, 0f)
                }
            }

            if (n.stateTimer <= 0f) {
                // Time-of-day routine destination selection
                val roamCenter = when (phase) {
                    TimePhase.MORNING -> if (i % 3 == 0) (94f to -8f) else (n.homeX to n.homeZ)
                    TimePhase.NOON -> if (i % 3 == 0) (-56f to -86f) else (n.homeX to n.homeZ)
                    TimePhase.EVENING -> if (i % 3 == 0) (14f to 22f) else (n.homeX to n.homeZ)
                    TimePhase.NIGHT -> if (i % 2 == 0) (-4f to 66f) else (14f to 22f)
                }
                val r = if (i % 3 == 0) 9f else 7f
                n.targetX = (roamCenter.first + (rng.nextFloat() * 2f - 1f) * r).coerceIn(-120f, 125f)
                n.targetZ = (roamCenter.second + (rng.nextFloat() * 2f - 1f) * r).coerceIn(-115f, 105f)
                n.stateTimer = 3.5f + rng.nextFloat() * 5.5f
                if (n.activity == NpcActivity.PHONE || n.activity == NpcActivity.TALKING) {
                    n.yaw = atan2(n.targetX - n.x, n.targetZ - n.z)
                }
            }
        }

        // Update ambient traffic vehicles along branching loops
        for (c in traffic) {
            val loop = WorldLayout.trafficLoops[c.loopIndex]
            val (tx, tz) = loop[c.waypointIndex]
            val dx = tx - c.x
            val dz = tz - c.z
            val d = hypot(dx, dz)
            if (d < 2.5f) {
                c.waypointIndex = (c.waypointIndex + 1) % loop.size
            } else {
                c.yaw = atan2(dx, dz)
                c.x += (dx / d) * c.speed * dt
                c.z += (dz / d) * c.speed * dt
            }
        }

        // Update 3D swimming fish AI (attracted toward bobber when active!)
        for (f in fishList) {
            f.phase += dt * (4.0f + f.speed * 1.4f)
            val distBobber = if (bobberActive) hypot(bobberX - f.x, bobberZ - f.z) else 999f
            if (bobberActive && distBobber < 12f && distBobber > 0.8f) {
                // Curiously swim toward bobber
                val dx = bobberX - f.x
                val dz = bobberZ - f.z
                f.yaw = atan2(dx, dz)
                f.x += (dx / distBobber) * (f.speed * 0.9f) * dt
                f.z += (dz / distBobber) * (f.speed * 0.9f) * dt
            } else {
                val dx = f.x - f.centerX
                val dz = f.z - f.centerZ
                if (hypot(dx, dz) > f.radius) {
                    f.yaw = atan2(-dx, -dz)
                } else {
                    f.yaw += sin(f.phase * 0.25f) * 0.8f * dt
                }
                f.x += sin(f.yaw) * f.speed * dt
                f.z += cos(f.yaw) * f.speed * dt
            }
        }
    }
}
