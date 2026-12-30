package com.example.engine

import android.graphics.Color
import com.example.data.model.WaterBiome
import com.example.data.world.WorldLayout
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

data class StaticWorldMeshes(
    val terrain: GlMesh,
    val structures: GlMesh,
    val emissiveLights: GlMesh,
    val waterOceanRiver: GlMesh,
    val waterLake: GlMesh,
    val waterfall: GlMesh,
    val skyDome: GlMesh,
    val frontDoor: GlMesh,
    val garageDoor: GlMesh,
    val unitBox: GlMesh,
    val unitCylinder: GlMesh
) {
    fun uploadAll() {
        terrain.uploadToGpu()
        structures.uploadToGpu()
        emissiveLights.uploadToGpu()
        waterOceanRiver.uploadToGpu()
        waterLake.uploadToGpu()
        waterfall.uploadToGpu()
        skyDome.uploadToGpu()
        frontDoor.uploadToGpu()
        garageDoor.uploadToGpu()
        unitBox.uploadToGpu()
        unitCylinder.uploadToGpu()
    }

    fun releaseAll() {
        terrain.release()
        structures.release()
        emissiveLights.release()
        waterOceanRiver.release()
        waterLake.release()
        waterfall.release()
        skyDome.release()
        frontDoor.release()
        garageDoor.release()
        unitBox.release()
        unitCylinder.release()
    }
}

object WorldGeometryGenerator {

    fun generate(): StaticWorldMeshes {
        val terrain = buildTerrain()
        val structures = MeshBuilder(120000)
        val lights = MeshBuilder(18000)

        buildRoadsAndRoundabout(structures)
        buildBridgesAndPiers(structures)
        buildPlayerHouseAndGarage(structures, lights)
        buildCityAndVillageBuildings(structures, lights)
        buildRicePaddiesAndPark(structures, lights)
        buildCampingAndBeachDetails(structures, lights)
        buildTreesAndRocks(structures)
        buildStreetLights(structures, lights)

        val waterOceanRiver = buildOceanAndRiverWater()
        val waterLake = buildLakeWater()
        val waterfall = buildWaterfallMesh()
        val skyDome = buildSkyDome()
        val frontDoor = buildDoorMesh(1.4f, 2.25f, 0.14f, 0xFF7B4E2D.toInt())
        val garageDoor = buildDoorMesh(5.8f, 3.0f, 0.16f, 0xFFD2D8DC.toInt())

        val unitBox = MeshBuilder(400).apply { box(0f, 0f, 0f, 1f, 1f, 1f, 0xFFFFFFFF.toInt()) }.toGlBuffer()
        val unitCyl = MeshBuilder(600).apply { cylinder(0f, -0.5f, 0f, 0.5f, 0.5f, 1f, 10, 0xFFFFFFFF.toInt()) }.toGlBuffer()

        return StaticWorldMeshes(
            terrain = terrain,
            structures = structures.toGlBuffer(),
            emissiveLights = lights.toGlBuffer(),
            waterOceanRiver = waterOceanRiver,
            waterLake = waterLake,
            waterfall = waterfall,
            skyDome = skyDome,
            frontDoor = frontDoor,
            garageDoor = garageDoor,
            unitBox = unitBox,
            unitCylinder = unitCyl
        )
    }

    private fun buildTerrain(): GlMesh {
        val m = MeshBuilder(260000)
        val half = WorldLayout.WORLD_HALF
        val step = 3.4f // High-tessellation terrain for smooth rolling hills & crisp riverbanks
        val steps = ((half * 2f) / step).toInt()

        fun colorAt(x: Float, z: Float, h: Float): Int {
            val shore = WorldLayout.shorelineZ(x)
            val islandD = hypot(x - WorldLayout.ISLAND_X, z - WorldLayout.ISLAND_Z)
            val biome = WorldLayout.getWaterBiome(x, z)
            return when {
                biome == WaterBiome.OCEAN -> 0xFF284852.toInt()
                biome == WaterBiome.BEACH -> 0xFFBFA87F.toInt()
                biome == WaterBiome.RIVER || biome == WaterBiome.LAKE -> 0xFF5A6E5C.toInt()
                z > shore - 12f || (islandD < WorldLayout.ISLAND_R && islandD > WorldLayout.ISLAND_R - 5f) -> 0xFFE8D3A4.toInt() // Warm beach sand
                h > 8.5f -> 0xFF727873.toInt() // Mountain rock
                h > 4.2f -> 0xFF477243.toInt() // Pine hills
                x in 98f..148f && z in 10f..56f -> 0xFF6FA846.toInt() // Lush rice fields
                x in -56f..-26f && z in -39f..-19f -> 0xFF71A657.toInt() // Home lawn
                else -> {
                    val patch = sin(x * 0.08f) * cos(z * 0.09f)
                    if (patch > 0.25f) 0xFF619348.toInt() else 0xFF548642.toInt()
                }
            }
        }

        // Smooth central-difference vertex normals for organic non-faceted terrain shading
        fun smoothNormal(x: Float, z: Float): Triple<Float, Float, Float> {
            val eps = 1.6f
            val hL = WorldLayout.rawGroundHeight(x - eps, z)
            val hR = WorldLayout.rawGroundHeight(x + eps, z)
            val hD = WorldLayout.rawGroundHeight(x, z - eps)
            val hU = WorldLayout.rawGroundHeight(x, z + eps)
            val nx = hL - hR
            val ny = 2f * eps
            val nz = hD - hU
            val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            return Triple(nx / len, ny / len, nz / len)
        }

        for (iz in 0 until steps) {
            val z0 = -half + iz * step
            val z1 = z0 + step
            for (ix in 0 until steps) {
                val x0 = -half + ix * step
                val x1 = x0 + step
                val h00 = WorldLayout.rawGroundHeight(x0, z0)
                val h10 = WorldLayout.rawGroundHeight(x1, z0)
                val h11 = WorldLayout.rawGroundHeight(x1, z1)
                val h01 = WorldLayout.rawGroundHeight(x0, z1)
                val (nx00, ny00, nz00) = smoothNormal(x0, z0)
                val (nx10, ny10, nz10) = smoothNormal(x1, z0)
                val (nx11, ny11, nz11) = smoothNormal(x1, z1)
                val (nx01, ny01, nz01) = smoothNormal(x0, z1)
                val c = colorAt((x0 + x1) * 0.5f, (z0 + z1) * 0.5f, (h00 + h11) * 0.5f)
                val r = Color.red(c) / 255f
                val g = Color.green(c) / 255f
                val b = Color.blue(c) / 255f
                m.v(x0, h00, z0, nx00, ny00, nz00, r, g, b, 1f)
                m.v(x0, h01, z1, nx01, ny01, nz01, r, g, b, 1f)
                m.v(x1, h11, z1, nx11, ny11, nz11, r, g, b, 1f)
                m.v(x0, h00, z0, nx00, ny00, nz00, r, g, b, 1f)
                m.v(x1, h11, z1, nx11, ny11, nz11, r, g, b, 1f)
                m.v(x1, h10, z0, nx10, ny10, nz10, r, g, b, 1f)
            }
        }
        return m.toGlBuffer()
    }

    private fun buildRoadsAndRoundabout(m: MeshBuilder) {
        val roadCol = 0xFF394048.toInt()
        val sidewalkCol = 0xFFB8BEC4.toInt()
        val lineCol = 0xFFEBC84B.toInt()

        // Central roundabout (Bundaran)
        val cx = WorldLayout.ROUNDABOUT_X
        val cz = WorldLayout.ROUNDABOUT_Z
        val rOut = WorldLayout.ROUNDABOUT_OUTER_R
        val rIn = WorldLayout.ROUNDABOUT_INNER_R
        val segs = 28
        for (i in 0 until segs) {
            val a0 = (2.0 * Math.PI * i / segs).toFloat()
            val a1 = (2.0 * Math.PI * (i + 1) / segs).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val y = 0.08f
            // Outer asphalt ring
            m.quad(
                cx + c0 * rIn, y, cz + s0 * rIn,
                cx + c1 * rIn, y, cz + s1 * rIn,
                cx + c1 * rOut, y, cz + s1 * rOut,
                cx + c0 * rOut, y, cz + s0 * rOut,
                roadCol
            )
            // Inner roundabout sidewalk curb
            m.quad(
                cx + c0 * (rIn - 1.2f), 0.16f, cz + s0 * (rIn - 1.2f),
                cx + c1 * (rIn - 1.2f), 0.16f, cz + s1 * (rIn - 1.2f),
                cx + c1 * rIn, 0.16f, cz + s1 * rIn,
                cx + c0 * rIn, 0.16f, cz + s0 * rIn,
                sidewalkCol
            )
        }
        // Center fountain statue inside Bundaran
        m.cylinder(cx, 0.05f, cz, rIn - 1.0f, rIn - 1.0f, 0.25f, 20, 0xFF5FA052.toInt())
        m.cylinder(cx, 0.25f, cz, 2.8f, 3.0f, 0.65f, 16, 0xFFC5CCD0.toInt())
        m.cylinder(cx, 0.78f, cz, 2.3f, 2.3f, 0.12f, 16, 0xFF33A3B8.toInt())
        m.cylinder(cx, 0.8f, cz, 0.55f, 0.35f, 2.3f, 12, 0xFFD9DFE3.toInt())
        m.sphere(cx, 3.3f, cz, 0.65f, 0.55f, 0.65f, 6, 10, 0xFFF5A623.toInt())

        // Branching roads
        for (s in WorldLayout.roads) {
            val dx = s.x2 - s.x1
            val dz = s.z2 - s.z1
            val len = hypot(dx, dz).coerceAtLeast(0.1f)
            val px = -dz / len
            val pz = dx / len
            val hw = s.width * 0.5f
            val subSteps = max(2, (len / 6f).toInt())
            for (i in 0 until subSteps) {
                val t0 = i.toFloat() / subSteps
                val t1 = (i + 1).toFloat() / subSteps
                val ax = s.x1 + dx * t0; val az = s.z1 + dz * t0
                val bx = s.x1 + dx * t1; val bz = s.z1 + dz * t1
                // Skip road deck right on bridge span (bridge renders separately above river)
                if (WorldLayout.isOnBridge((ax + bx) * 0.5f, (az + bz) * 0.5f)) continue
                val ya = WorldLayout.rawGroundHeight(ax, az) + 0.08f
                val yb = WorldLayout.rawGroundHeight(bx, bz) + 0.08f
                // Road asphalt quad
                m.quad(
                    ax + px * hw, ya, az + pz * hw,
                    bx + px * hw, yb, bz + pz * hw,
                    bx - px * hw, yb, bz - pz * hw,
                    ax - px * hw, ya, az - pz * hw,
                    roadCol
                )
                // Sidewalks on main roads
                if (s.isMain) {
                    val sw = 1.15f
                    m.quad(
                        ax + px * (hw + sw), ya + 0.05f, az + pz * (hw + sw),
                        bx + px * (hw + sw), yb + 0.05f, bz + pz * (hw + sw),
                        bx + px * hw, yb + 0.05f, bz + pz * hw,
                        ax + px * hw, ya + 0.05f, az + pz * hw,
                        sidewalkCol
                    )
                    m.quad(
                        ax - px * hw, ya + 0.05f, az - pz * hw,
                        bx - px * hw, yb + 0.05f, bz - pz * hw,
                        bx - px * (hw + sw), yb + 0.05f, bz - pz * (hw + sw),
                        ax - px * (hw + sw), ya + 0.05f, az - pz * (hw + sw),
                        sidewalkCol
                    )
                }
                // Dashed centerline
                if (i % 2 == 0) {
                    m.quad(
                        ax + px * 0.14f, ya + 0.03f, az + pz * 0.14f,
                        bx + px * 0.14f, yb + 0.03f, bz + pz * 0.14f,
                        bx - px * 0.14f, yb + 0.03f, bz - pz * 0.14f,
                        ax - px * 0.14f, ya + 0.03f, az - pz * 0.14f,
                        lineCol
                    )
                }
            }
        }
        // Driveway connecting Player House & Garage to residential road
        m.box(-38f, 0.06f, -20.5f, 12f, 0.12f, 10f, 0xFF9EA6AD.toInt())
    }

    private fun buildBridgesAndPiers(m: MeshBuilder) {
        val deckY = WorldLayout.getBridgeDeckY()
        // River Bridge (x: 56..86, z: 4..19)
        m.box(71f, deckY - 0.18f, 11.5f, 30f, 0.45f, 10.5f, 0xFF5A5E63.toInt())
        // Side wood rails & posts
        m.box(71f, deckY + 0.85f, 6.5f, 30f, 0.22f, 0.28f, 0xFF8C5B32.toInt())
        m.box(71f, deckY + 0.85f, 16.5f, 30f, 0.22f, 0.28f, 0xFF8C5B32.toInt())
        for (px in 57..85 step 4) {
            m.box(px.toFloat(), deckY + 0.45f, 6.5f, 0.35f, 1.1f, 0.35f, 0xFF6B4223.toInt())
            m.box(px.toFloat(), deckY + 0.45f, 16.5f, 0.35f, 1.1f, 0.35f, 0xFF6B4223.toInt())
            if (px in 61..81) {
                m.cylinder(px.toFloat(), -2.0f, 6.8f, 0.38f, 0.38f, deckY + 2.0f, 8, 0xFF524438.toInt())
                m.cylinder(px.toFloat(), -2.0f, 16.2f, 0.38f, 0.38f, deckY + 2.0f, 8, 0xFF524438.toInt())
            }
        }
        // Approach ramps for bridge
        m.quad(50f, 0.1f, 6.5f, 56f, deckY, 6.5f, 56f, deckY, 16.5f, 50f, 0.1f, 16.5f, 0xFF474E54.toInt())
        m.quad(86f, deckY, 6.5f, 92f, 0.1f, 6.5f, 92f, 0.1f, 16.5f, 86f, deckY, 16.5f, 0xFF474E54.toInt())

        // Wooden Beach Pier (x: 4..12, z: 88..118)
        buildWoodPier(m, 8f, 103f, 8f, 30f, WorldLayout.WATER_LEVEL_OCEAN + 0.95f)
        // Harbor Pier (x: 48..58, z: 86..112)
        buildWoodPier(m, 53f, 99f, 10f, 26f, WorldLayout.WATER_LEVEL_OCEAN + 0.95f)
        // Mountain Lake Dock (x: 96..112, z: -87..-80)
        buildWoodPier(m, 104f, -83.5f, 16f, 7f, WorldLayout.WATER_LEVEL_LAKE + 0.55f)
        // Small Island Jetty
        buildWoodPier(m, -28f, 129f, 6.5f, 14f, WorldLayout.WATER_LEVEL_OCEAN + 0.95f)

        // Small moored fishing boat beside Harbor Pier & Beach Pier
        buildBoat(m, 62f, WorldLayout.WATER_LEVEL_OCEAN + 0.25f, 108f, 0xFFF2ECE1.toInt(), 0xFF1F7A8C.toInt())
        buildBoat(m, -3f, WorldLayout.WATER_LEVEL_OCEAN + 0.25f, 114f, 0xFFF0E6D2.toInt(), 0xFFD9583B.toInt())
    }

    private fun buildWoodPier(m: MeshBuilder, cx: Float, cz: Float, w: Float, d: Float, y: Float) {
        m.box(cx, y - 0.12f, cz, w, 0.24f, d, 0xFF8C6239.toInt())
        val nx = (w / 4f).toInt().coerceAtLeast(1)
        val nz = (d / 4f).toInt().coerceAtLeast(1)
        for (ix in 0..nx) {
            val px = cx - w * 0.5f + 0.4f + ix * (w - 0.8f) / nx
            for (iz in 0..nz) {
                val pz = cz - d * 0.5f + 0.4f + iz * (d - 0.8f) / nz
                m.cylinder(px, y - 3.6f, pz, 0.24f, 0.24f, 4.4f, 7, 0xFF5C3E24.toInt())
            }
        }
        // Decorative bollards
        m.cylinder(cx - w * 0.42f, y, cz + d * 0.46f, 0.22f, 0.22f, 0.8f, 8, 0xFF423226.toInt())
        m.cylinder(cx + w * 0.42f, y, cz + d * 0.46f, 0.22f, 0.22f, 0.8f, 8, 0xFF423226.toInt())
    }

    private fun buildBoat(m: MeshBuilder, cx: Float, y: Float, cz: Float, hullCol: Int, trimCol: Int) {
        m.box(cx, y + 0.35f, cz, 2.8f, 0.75f, 7.2f, hullCol)
        m.box(cx, y + 0.82f, cz - 0.4f, 2.1f, 0.35f, 3.0f, trimCol)
        m.box(cx, y + 1.45f, cz - 1.1f, 1.5f, 1.2f, 1.6f, 0xFFEBF2F5.toInt())
    }

    private fun buildPlayerHouseAndGarage(m: MeshBuilder, lights: MeshBuilder) {
        val hx = WorldLayout.HOME_X // -46
        val hz = WorldLayout.HOME_Z // -30
        val wallCol = 0xFFF2EAD9.toInt()
        val wallInner = 0xFFE7DEC9.toInt()
        val floorWood = 0xFFA4754B.toInt()
        val floorTile = 0xFFD9E1E3.toInt()
        val roofCol = 0xFF285769.toInt()
        val wallH = 3.4f

        // --- Floor zones ---
        // Bedroom (NW): x=-53..-46, z=-36..-30
        m.box(-49.5f, 0.08f, -33f, 7f, 0.16f, 6f, floorWood)
        // Bathroom (SW): x=-53..-46, z=-30..-24
        m.box(-49.5f, 0.08f, -27f, 7f, 0.16f, 6f, floorTile)
        // Living Room (SE): x=-46..-39, z=-30..-24
        m.box(-42.5f, 0.08f, -27f, 7f, 0.16f, 6f, 0xFFBA8C5E.toInt())
        // Kitchen (NE): x=-46..-39, z=-36..-30
        m.box(-42.5f, 0.08f, -33f, 7f, 0.16f, 6f, 0xFFDFE3DC.toInt())

        // --- Exterior walls with doorway & window cutouts (open top view slightly recessed for smooth 3rd person inside!) ---
        // North wall (z = -36)
        m.box(hx, wallH * 0.5f, -36f, 14f, wallH, 0.35f, wallCol)
        // West wall (x = -53)
        m.box(-53f, wallH * 0.5f, hz, 0.35f, wallH, 12f, wallCol)
        // South wall (z = -24) with open front doorway gap (-47.0..-44.2)
        m.box(-50.0f, wallH * 0.5f, -24f, 6.0f, wallH, 0.35f, wallCol)
        m.box(-41.6f, wallH * 0.5f, -24f, 5.2f, wallH, 0.35f, wallCol)
        // Door header above front door
        m.box(-45.6f, 2.85f, -24f, 2.8f, 1.1f, 0.36f, wallCol)
        // East wall separating House from Garage (with pass-through doorway gap)
        m.box(-39f, wallH * 0.5f, -33.2f, 0.32f, wallH, 5.6f, wallInner)
        m.box(-39f, wallH * 0.5f, -26.2f, 0.32f, wallH, 4.4f, wallInner)

        // Glowing warm windows
        lights.box(-49.5f, 1.8f, -23.78f, 2.2f, 1.3f, 0.08f, 0xFFFFE599.toInt())
        lights.box(-41.5f, 1.8f, -23.78f, 2.2f, 1.3f, 0.08f, 0xFFFFE599.toInt())
        lights.box(-53.22f, 1.8f, -33f, 0.08f, 1.3f, 2.1f, 0xFFFFE599.toInt())

        // Sloped roof over house (slight eaves, high enough to enter comfortably)
        m.pitchedRoof(hx, wallH + 0.05f, hz, 14.4f, 12.4f, 2.3f, roofCol)

        // --- Interior Furniture (realistic cozy detail!) ---
        // Bedroom: Bed + Pillow + Wardrobe (Lemari) + Nightstand (Drawer with cash!)
        m.box(-50.8f, 0.42f, -34.2f, 2.2f, 0.55f, 2.8f, 0xFF7B5032.toInt()) // bed frame
        m.box(-50.8f, 0.72f, -34.2f, 2.0f, 0.25f, 2.6f, 0xFFF2F0EA.toInt()) // mattress
        m.box(-50.8f, 0.85f, -33.6f, 2.0f, 0.16f, 1.4f, 0xFF288996.toInt()) // blanket
        m.box(-50.8f, 0.90f, -35.0f, 1.3f, 0.22f, 0.55f, 0xFFFFFFFF.toInt()) // pillow
        m.box(-48.3f, 1.15f, -35.2f, 1.9f, 2.1f, 0.85f, 0xFF6B4223.toInt()) // wardrobe (lemari)
        m.box(-49.2f, 0.48f, -34.8f, 0.75f, 0.72f, 0.65f, 0xFF8C5B32.toInt()) // nightstand drawer
        lights.box(-49.2f, 0.98f, -34.8f, 0.25f, 0.3f, 0.25f, 0xFFFFD87A.toInt()) // lamp

        // Living Room: Rug, Sofa, Coffee Table, TV Cabinet
        m.box(-42.5f, 0.18f, -27.2f, 3.8f, 0.04f, 2.8f, 0xFF3E7880.toInt()) // rug
        m.box(-42.5f, 0.48f, -25.6f, 2.9f, 0.7f, 0.95f, 0xFFD9C3A3.toInt()) // sofa seat
        m.box(-42.5f, 0.86f, -25.2f, 2.9f, 0.55f, 0.3f, 0xFFC4AB89.toInt()) // sofa back
        m.box(-42.5f, 0.38f, -27.1f, 1.6f, 0.42f, 0.85f, 0xFF6E4B2E.toInt()) // coffee table
        m.box(-42.5f, 0.45f, -29.2f, 2.2f, 0.65f, 0.6f, 0xFF47372C.toInt()) // TV cabinet
        m.box(-42.5f, 1.18f, -29.2f, 1.7f, 0.95f, 0.1f, 0xFF1A2228.toInt()) // TV screen

        // Kitchen: Counter, Stove, Fridge, Dining Table + Chairs
        m.box(-42.2f, 0.52f, -35.1f, 4.6f, 0.88f, 0.9f, 0xFFECEAE2.toInt())
        m.box(-40.2f, 1.05f, -35.0f, 0.9f, 1.95f, 0.88f, 0xFFCED8DB.toInt()) // fridge
        m.box(-43.8f, 0.98f, -35.0f, 0.95f, 0.08f, 0.65f, 0xFF282E33.toInt()) // stove
        m.box(-42.8f, 0.46f, -32.2f, 2.0f, 0.72f, 1.1f, 0xFF8C5A32.toInt()) // dining table

        // Bathroom: Sink & Shower Stall
        m.box(-51.6f, 1.15f, -25.4f, 1.5f, 2.1f, 1.5f, 0xFF7EC8D9.toInt(), alpha = 0.55f) // shower glass
        m.box(-48.6f, 0.52f, -24.9f, 1.0f, 0.82f, 0.65f, 0xFFF2F5F7.toInt()) // sink

        // --- Garage (Garasi): x=-39..-29, z=-34.5..-25.5 ---
        val gx = WorldLayout.GARAGE_X
        val gz = WorldLayout.GARAGE_Z
        m.box(gx, 0.08f, gz, 10f, 0.16f, 9f, 0xFF82888E.toInt()) // concrete floor
        m.box(gx, wallH * 0.5f, -34.5f, 10f, wallH, 0.3f, 0xFFD9D4C8.toInt()) // north wall
        m.box(-29f, wallH * 0.5f, gz, 0.3f, wallH, 9f, 0xFFD9D4C8.toInt()) // east wall
        // South garage wall sides flanking the big openable garage door (-36.9..-31.1)
        m.box(-38.0f, wallH * 0.5f, -25.5f, 2.0f, wallH, 0.3f, 0xFFD9D4C8.toInt())
        m.box(-30.0f, wallH * 0.5f, -25.5f, 2.0f, wallH, 0.3f, 0xFFD9D4C8.toInt())
        m.box(gx, 3.2f, -25.5f, 6.2f, 0.5f, 0.32f, 0xFFD9D4C8.toInt())
        m.box(gx, wallH + 0.15f, gz, 10.6f, 0.32f, 9.6f, roofCol)

        // Tackle Storage Rack (Rak Perlengkapan Pancing!) glowing sign in Garage
        m.box(-37.8f, 1.1f, -33.2f, 2.2f, 2.0f, 0.7f, 0xFF5D4037.toInt())
        m.box(-37.8f, 1.5f, -32.8f, 1.6f, 0.1f, 0.25f, 0xFFF5A623.toInt()) // tackle boxes on rack
        m.cylinder(-36.9f, 0.1f, -32.8f, 0.04f, 0.02f, 2.3f, 6, 0xFF28C76F.toInt()) // fishing rod on rack
        m.cylinder(-37.2f, 0.1f, -32.8f, 0.04f, 0.02f, 2.1f, 6, 0xFFE6A23C.toInt())
        lights.box(-37.8f, 2.35f, -32.85f, 1.2f, 0.35f, 0.08f, 0xFF4FD1C5.toInt()) // glowing marker

        // Yard Fence (Front & Back Yard)
        val fenceCol = 0xFFE6DFD0.toInt()
        m.box(-54f, 0.55f, -30f, 0.22f, 1.0f, 18f, fenceCol)
        m.box(-46f, 0.55f, -39f, 18f, 1.0f, 0.22f, fenceCol)
        m.box(-50.5f, 0.55f, -19.5f, 7f, 1.0f, 0.22f, fenceCol)
        // Mailbox at front yard
        m.cylinder(-43.6f, 0f, -20f, 0.09f, 0.09f, 1.1f, 6, 0xFF545E66.toInt())
        m.box(-43.6f, 1.15f, -20f, 0.45f, 0.32f, 0.65f, 0xFFD9534F.toInt())
    }

    private fun buildCityAndVillageBuildings(m: MeshBuilder, lights: MeshBuilder) {
        for (b in WorldLayout.buildings) {
            val baseY = WorldLayout.rawGroundHeight(b.x, b.z)
            when (b.id) {
                "mall" -> {
                    // Enterable Grand Plaza Mall with grand skylight & storefronts
                    m.box(b.x, baseY + 0.15f, b.z, b.w, 0.3f, b.d, 0xFFEAECEF.toInt(), yaw = b.yaw)
                    // Back, Left, Right walls leaving front open for exploration
                    m.box(b.x, baseY + b.h * 0.5f, b.z - b.d * 0.46f, b.w, b.h, 0.9f, b.colorRgb)
                    m.box(b.x - b.w * 0.48f, baseY + b.h * 0.5f, b.z, 0.9f, b.h, b.d, b.colorRgb)
                    m.box(b.x + b.w * 0.48f, baseY + b.h * 0.5f, b.z, 0.9f, b.h, b.d, b.colorRgb)
                    m.box(b.x, baseY + b.h, b.z, b.w + 1.2f, 0.9f, b.d + 1.2f, b.roofColorRgb)
                    // Neon Mall Signage
                    lights.box(b.x, baseY + b.h - 0.8f, b.z + b.d * 0.52f, 14f, 1.6f, 0.3f, b.signColorRgb)
                    // Interior Mall shops/stalls (Pakaian, Elektronik, Kafe, Restoran)
                    m.box(b.x - 10f, baseY + 1.8f, b.z - 5f, 6f, 3.2f, 4f, 0xFFF2D6DC.toInt()) // Butik Pakaian
                    m.box(b.x + 10f, baseY + 1.8f, b.z - 5f, 6f, 3.2f, 4f, 0xFFCDE0EE.toInt()) // Elektronik
                    m.box(b.x, baseY + 1.4f, b.z - 4f, 7f, 2.5f, 3.2f, 0xFFD9C09A.toInt()) // Kafe/Restoran bar
                    // Escalator ramp decoration
                    m.quad(b.x - 4f, baseY + 0.3f, b.z + 2f, b.x - 2f, baseY + 0.3f, b.z + 2f, b.x - 2f, baseY + 4.8f, b.z - 6f, b.x - 4f, baseY + 4.8f, b.z - 6f, 0xFF7B8E9B.toInt())
                    lights.box(b.x, baseY + b.h - 0.9f, b.z, 18f, 0.25f, 4f, 0xFFFFF3C4.toInt())
                }
                "tackle_shop" -> {
                    // Enterable Toko Pancing Bahari
                    m.box(b.x, baseY + 0.14f, b.z, b.w, 0.28f, b.d, 0xFFCFB592.toInt())
                    m.box(b.x, baseY + b.h * 0.5f, b.z - b.d * 0.45f, b.w, b.h, 0.6f, b.colorRgb)
                    m.box(b.x - b.w * 0.47f, baseY + b.h * 0.5f, b.z, 0.6f, b.h, b.d, b.colorRgb)
                    m.box(b.x + b.w * 0.47f, baseY + b.h * 0.5f, b.z, 0.6f, b.h, b.d, b.colorRgb)
                    m.pitchedRoof(b.x, baseY + b.h, b.z, b.w, b.d, 2.1f, b.roofColorRgb)
                    lights.box(b.x, baseY + b.h - 0.4f, b.z + b.d * 0.52f, 8.2f, 1.0f, 0.22f, b.signColorRgb)
                    // Display counter & rod rack inside
                    m.box(b.x, baseY + 0.7f, b.z - 1.2f, 5.5f, 1.1f, 1.2f, 0xFF6B4426.toInt())
                    for (rx in -4..4 step 2) {
                        m.cylinder(b.x + rx * 0.7f, baseY + 0.25f, b.z - 3.9f, 0.05f, 0.03f, 3.0f, 6, 0xFF28C76F.toInt())
                    }
                }
                "gas_station" -> {
                    // Pom Bensin canopy + 2 pump islands
                    m.box(b.x, baseY + 0.1f, b.z, b.w, 0.2f, b.d, 0xFF70777D.toInt())
                    m.box(b.x, baseY + 4.4f, b.z, b.w + 1f, 0.9f, b.d - 1f, b.roofColorRgb)
                    lights.box(b.x, baseY + 3.92f, b.z, b.w - 1f, 0.12f, b.d - 2f, 0xFFFFFFFF.toInt())
                    m.cylinder(b.x - 5.5f, baseY, b.z - 3.5f, 0.35f, 0.35f, 4.2f, 8, 0xFFEDEDED.toInt())
                    m.cylinder(b.x + 5.5f, baseY, b.z - 3.5f, 0.35f, 0.35f, 4.2f, 8, 0xFFEDEDED.toInt())
                    m.cylinder(b.x - 5.5f, baseY, b.z + 3.5f, 0.35f, 0.35f, 4.2f, 8, 0xFFEDEDED.toInt())
                    m.cylinder(b.x + 5.5f, baseY, b.z + 3.5f, 0.35f, 0.35f, 4.2f, 8, 0xFFEDEDED.toInt())
                    m.box(b.x - 2.6f, baseY + 1.0f, b.z, 1.1f, 1.8f, 0.8f, 0xFFD94A4A.toInt())
                    m.box(b.x + 2.6f, baseY + 1.0f, b.z, 1.1f, 1.8f, 0.8f, 0xFFD94A4A.toInt())
                }
                "market" -> {
                    // Open-air Traditional Market with colorful stalls & awnings
                    m.box(b.x, baseY + 0.12f, b.z, b.w, 0.24f, b.d, 0xFFB8B0A0.toInt())
                    m.pitchedRoof(b.x, baseY + 4.4f, b.z, b.w + 1f, b.d + 1f, 2.2f, b.roofColorRgb)
                    val stallCols = intArrayOf(0xFFE57373.toInt(), 0xFF4FD1C5.toInt(), 0xFFF5A623.toInt(), 0xFF66BB6A.toInt())
                    for (i in 0..3) {
                        val sx = b.x - 7.5f + i * 5f
                        m.cylinder(sx - 1.5f, baseY, b.z - 5.5f, 0.2f, 0.2f, 4.4f, 6, 0xFF6B4223.toInt())
                        m.cylinder(sx + 1.5f, baseY, b.z + 5.5f, 0.2f, 0.2f, 4.4f, 6, 0xFF6B4223.toInt())
                        m.box(sx, baseY + 0.7f, b.z - 1.8f, 3.2f, 1.1f, 1.6f, 0xFF9C724A.toInt())
                        m.box(sx, baseY + 2.2f, b.z - 1.8f, 3.5f, 0.2f, 2.1f, stallCols[i])
                    }
                }
                else -> {
                    m.box(b.x, baseY + b.h * 0.5f, b.z, b.w, b.h, b.d, b.colorRgb, yaw = b.yaw)
                    m.pitchedRoof(b.x, baseY + b.h, b.z, b.w, b.d, 2.1f, b.roofColorRgb, yaw = b.yaw)
                    // Glowing windows facing south
                    val winCount = (b.w / 4f).toInt().coerceIn(1, 3)
                    for (i in 0 until winCount) {
                        val wx = b.x + (i - (winCount - 1) * 0.5f) * 3.1f
                        lights.box(wx, baseY + b.h * 0.52f, b.z + b.d * 0.51f, 1.5f, 1.3f, 0.1f, 0xFFFFE082.toInt())
                    }
                    // Door frame
                    m.box(b.x, baseY + 1.1f, b.z + b.d * 0.52f, 1.5f, 2.2f, 0.15f, 0xFF5D4037.toInt())
                    // Shop neon sign strip
                    if (b.id in setOf("cafe", "restaurant", "workshop", "sport_shop", "electronic", "clothing", "resort", "warung")) {
                        lights.box(b.x, baseY + b.h - 0.5f, b.z + b.d * 0.53f, minOf(b.w * 0.7f, 7f), 0.65f, 0.18f, b.signColorRgb)
                    }
                }
            }
        }
    }

    private fun buildRicePaddiesAndPark(m: MeshBuilder, lights: MeshBuilder) {
        // Terraced Rice Paddies (Sawah) East of River
        val paddyColors = intArrayOf(0xFF7CB342.toInt(), 0xFF8BC34A.toInt(), 0xFF689F38.toInt(), 0xFF9CCC65.toInt())
        var idx = 0
        for (px in 104..136 step 11) {
            for (pz in 16..46 step 10) {
                val y = WorldLayout.rawGroundHeight(px.toFloat(), pz.toFloat())
                m.box(px.toFloat(), y + 0.08f, pz.toFloat(), 9.6f, 0.16f, 8.6f, paddyColors[idx % paddyColors.size])
                // Thin mud dyke borders
                m.box(px.toFloat(), y + 0.18f, pz + 4.3f, 10.2f, 0.25f, 0.6f, 0xFF795548.toInt())
                idx++
            }
        }
        // City Park (Taman Kota) around x=16, z=-28
        m.cylinder(16f, 0.05f, -28f, 9f, 9f, 0.12f, 20, 0xFF64A653.toInt())
        m.cylinder(16f, 0.12f, -28f, 2.6f, 2.8f, 0.6f, 14, 0xFFC8CED1.toInt())
        m.cylinder(16f, 0.62f, -28f, 2.1f, 2.1f, 0.1f, 14, 0xFF42B6CE.toInt())
        // Park benches
        m.box(16f, 0.45f, -21f, 2.2f, 0.45f, 0.65f, 0xFF795548.toInt())
        m.box(16f, 0.45f, -35f, 2.2f, 0.45f, 0.65f, 0xFF795548.toInt())
        lights.sphere(16f, 2.8f, -28f, 0.35f, 0.35f, 0.35f, 5, 8, 0xFFFFE599.toInt())
    }

    private fun buildCampingAndBeachDetails(m: MeshBuilder, lights: MeshBuilder) {
        // Camping Ground tents & glowing campfire near Lake (106, -108)
        val cy = WorldLayout.rawGroundHeight(106f, -108f)
        m.pitchedRoof(103f, cy, -107f, 2.4f, 3.0f, 1.9f, 0xFFE67E22.toInt())
        m.pitchedRoof(109f, cy, -109f, 2.6f, 3.2f, 2.0f, 0xFF2ECC71.toInt())
        m.cylinder(106f, cy, -105f, 0.85f, 0.85f, 0.2f, 8, 0xFF616161.toInt())
        lights.cone(106f, cy + 0.18f, -105f, 0.45f, 0.9f, 6, 0xFFFF8F00.toInt())

        // Beach Resort umbrellas near shore (-54..28, z=88..94)
        val umbCols = intArrayOf(0xFFEF5A5A.toInt(), 0xFF4FD1C5.toInt(), 0xFFF5A623.toInt())
        for (i in 0 until 6) {
            val ux = -42f + i * 11f
            val uz = WorldLayout.shorelineZ(ux) - 5.5f
            val uy = WorldLayout.rawGroundHeight(ux, uz)
            m.cylinder(ux, uy, uz, 0.08f, 0.08f, 2.6f, 6, 0xFF8D6E63.toInt())
            m.cone(ux, uy + 2.1f, uz, 1.9f, 0.7f, 8, umbCols[i % umbCols.size])
        }
        // Small Lighthouse on Island!
        val iy = WorldLayout.rawGroundHeight(WorldLayout.ISLAND_X, WorldLayout.ISLAND_Z)
        m.cylinder(WorldLayout.ISLAND_X, iy, WorldLayout.ISLAND_Z, 2.2f, 1.4f, 11f, 10, 0xFFF2F2F2.toInt())
        m.cylinder(WorldLayout.ISLAND_X, iy + 5.0f, WorldLayout.ISLAND_Z, 1.85f, 1.65f, 2.6f, 10, 0xFFD94A4A.toInt())
        lights.sphere(WorldLayout.ISLAND_X, iy + 12f, WorldLayout.ISLAND_Z, 1.0f, 1.0f, 1.0f, 6, 8, 0xFFFFEE88.toInt())
    }

    private fun buildTreesAndRocks(m: MeshBuilder) {
        val rng = Random(2026)
        var placed = 0
        var attempts = 0
        while (placed < 165 && attempts < 1400) {
            attempts++
            val tx = (rng.nextFloat() * 2f - 1f) * (WorldLayout.WORLD_HALF - 12f)
            val tz = (rng.nextFloat() * 2f - 1f) * (WorldLayout.WORLD_HALF - 12f)
            if (!WorldLayout.isClearForTree(tx, tz)) continue
            val ty = WorldLayout.rawGroundHeight(tx, tz)
            val shoreZ = WorldLayout.shorelineZ(tx)
            when {
                tz > shoreZ - 14f -> {
                    // Coconut Palm near beach & island
                    val h = 5.5f + rng.nextFloat() * 2.5f
                    m.cylinder(tx, ty, tz, 0.28f, 0.18f, h, 6, 0xFF7D5A3D.toInt())
                    m.cone(tx, ty + h - 0.8f, tz, 2.6f, 1.2f, 7, 0xFF3E8E41.toInt())
                    m.cone(tx, ty + h - 0.2f, tz, 2.1f, 1.0f, 7, 0xFF4EA84E.toInt())
                }
                ty > 3.2f || tz < -75f -> {
                    // Tall Mountain Pine
                    val h = 6.5f + rng.nextFloat() * 3.5f
                    m.cylinder(tx, ty, tz, 0.34f, 0.2f, 2.4f, 6, 0xFF5D4037.toInt())
                    m.cone(tx, ty + 2.0f, tz, 2.6f, h * 0.55f, 7, 0xFF285935.toInt())
                    m.cone(tx, ty + 3.6f, tz, 2.0f, h * 0.50f, 7, 0xFF357042.toInt())
                }
                else -> {
                    // Lush tropical broadleaf tree
                    val h = 3.2f + rng.nextFloat() * 1.8f
                    m.cylinder(tx, ty, tz, 0.30f, 0.22f, h, 6, 0xFF6B4E35.toInt())
                    val green = if (rng.nextBoolean()) 0xFF3C8D40.toInt() else 0xFF4E9E44.toInt()
                    m.sphere(tx, ty + h + 1.2f, tz, 2.2f, 1.9f, 2.2f, 5, 7, green)
                }
            }
            placed++
        }
        // Scenic boulders around Lake & Waterfall
        for (i in 0 until 24) {
            val a = i * (2f * Math.PI.toFloat() / 24f)
            val rx = WorldLayout.LAKE_X + cos(a) * (WorldLayout.LAKE_RX + 2f + rng.nextFloat() * 5f)
            val rz = WorldLayout.LAKE_Z + sin(a) * (WorldLayout.LAKE_RZ + 2f + rng.nextFloat() * 4f)
            val ry = WorldLayout.rawGroundHeight(rx, rz)
            val s = 1.1f + rng.nextFloat() * 1.8f
            m.sphere(rx, ry + s * 0.35f, rz, s * 1.2f, s * 0.8f, s, 4, 6, 0xFF7B8082.toInt())
        }
    }

    private fun buildStreetLights(m: MeshBuilder, lights: MeshBuilder) {
        val spots = listOf(
            -16f to -4f, 16f to -4f, 0f to -20f, 0f to 12f,
            -26f to -4f, -34f to -18f, -24f to -52f, -44f to -68f,
            0f to -44f, 28f to -62f, 52f to 12f, 14f to 22f,
            -14f to 48f, -12f to 80f, 40f to 78f, 8f to 96f, 52f to 96f
        )
        for ((lx, lz) in spots) {
            val ly = WorldLayout.rawGroundHeight(lx, lz)
            m.cylinder(lx, ly, lz, 0.14f, 0.09f, 5.2f, 6, 0xFF3E464D.toInt())
            m.box(lx, ly + 5.25f, lz + 0.55f, 0.35f, 0.18f, 1.3f, 0xFF3E464D.toInt())
            lights.sphere(lx, ly + 5.05f, lz + 1.0f, 0.28f, 0.2f, 0.28f, 4, 6, 0xFFFFE599.toInt())
        }
    }

    private fun buildOceanAndRiverWater(): GlMesh {
        val m = MeshBuilder(140000)
        // High-tessellation Ocean grid for silky-smooth Gerstner waves
        val step = 5.0f
        var z = 78f
        while (z < 228f) {
            var x = -220f
            while (x < 220f) {
                val x1 = x + step; val z1 = z + step
                val midZ = (z + z1) * 0.5f
                val shore = WorldLayout.shorelineZ(x + step * 0.5f)
                val col = if (midZ > shore + 24f) 0xFF0E527D.toInt() else 0xFF1D89A3.toInt()
                val alpha = if (midZ > shore + 24f) 0.90f else 0.78f
                m.quad(
                    x, WorldLayout.WATER_LEVEL_OCEAN, z,
                    x, WorldLayout.WATER_LEVEL_OCEAN, z1,
                    x1, WorldLayout.WATER_LEVEL_OCEAN, z1,
                    x1, WorldLayout.WATER_LEVEL_OCEAN, z,
                    col, alpha
                )
                x += step
            }
            z += step
        }
        // Finely tessellated winding River ribbon
        val rzStep = 2.0f
        var rz = -66f
        while (rz < 102f) {
            val rz1 = rz + rzStep
            val cx0 = WorldLayout.riverCenterX(rz)
            val cx1 = WorldLayout.riverCenterX(rz1)
            val hw0 = WorldLayout.riverHalfWidth(rz) + 1.4f
            val hw1 = WorldLayout.riverHalfWidth(rz1) + 1.4f
            val segsAcross = 4
            for (k in 0 until segsAcross) {
                val f0 = -1f + 2f * k / segsAcross
                val f1 = -1f + 2f * (k + 1) / segsAcross
                m.quad(
                    cx0 + hw0 * f0, WorldLayout.WATER_LEVEL_RIVER, rz,
                    cx1 + hw1 * f0, WorldLayout.WATER_LEVEL_RIVER, rz1,
                    cx1 + hw1 * f1, WorldLayout.WATER_LEVEL_RIVER, rz1,
                    cx0 + hw0 * f1, WorldLayout.WATER_LEVEL_RIVER, rz,
                    0xFF238282.toInt(), 0.80f
                )
            }
            rz += rzStep
        }
        return m.toGlBuffer()
    }

    private fun buildLakeWater(): GlMesh {
        val m = MeshBuilder(16000)
        val cx = WorldLayout.LAKE_X
        val cz = WorldLayout.LAKE_Z
        val rx = WorldLayout.LAKE_RX + 1.6f
        val rz = WorldLayout.LAKE_RZ + 1.6f
        val segs = 40
        val rings = 6
        for (ri in 0 until rings) {
            val f0 = ri.toFloat() / rings
            val f1 = (ri + 1).toFloat() / rings
            for (i in 0 until segs) {
                val a0 = (2.0 * Math.PI * i / segs).toFloat()
                val a1 = (2.0 * Math.PI * (i + 1) / segs).toFloat()
                val x00 = cx + cos(a0) * rx * f0; val z00 = cz + sin(a0) * rz * f0
                val x01 = cx + cos(a1) * rx * f0; val z01 = cz + sin(a1) * rz * f0
                val x11 = cx + cos(a1) * rx * f1; val z11 = cz + sin(a1) * rz * f1
                val x10 = cx + cos(a0) * rx * f1; val z10 = cz + sin(a0) * rz * f1
                m.quad(
                    x00, WorldLayout.WATER_LEVEL_LAKE, z00,
                    x01, WorldLayout.WATER_LEVEL_LAKE, z01,
                    x11, WorldLayout.WATER_LEVEL_LAKE, z11,
                    x10, WorldLayout.WATER_LEVEL_LAKE, z10,
                    0xFF1A738C.toInt(), 0.82f
                )
            }
        }
        return m.toGlBuffer()
    }

    private fun buildWaterfallMesh(): GlMesh {
        val m = MeshBuilder(600)
        // Cascade dropping down the cliff into the NE side of Mountain Lake!
        m.quad(
            132f, 15.5f, -104f,
            142f, 15.5f, -102f,
            140f, WorldLayout.WATER_LEVEL_LAKE - 0.1f, -94f,
            130f, WorldLayout.WATER_LEVEL_LAKE - 0.1f, -96f,
            0xFFD8F5FC.toInt(), 0.86f
        )
        return m.toGlBuffer()
    }

    private fun buildSkyDome(): GlMesh {
        val m = MeshBuilder(8000)
        m.sphere(0f, 0f, 0f, 420f, 420f, 420f, 12, 18, 0xFF88C8FF.toInt())
        return m.toGlBuffer()
    }

    private fun buildDoorMesh(w: Float, h: Float, d: Float, colorRgb: Int): GlMesh {
        return MeshBuilder(300).apply {
            box(0f, h * 0.5f, 0f, w, h, d, colorRgb)
        }.toGlBuffer()
    }
}
