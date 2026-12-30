package com.example.engine

import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.model.FishingStage
import com.example.data.model.FishingState
import com.example.data.model.GraphicsQuality
import com.example.data.model.VehicleRuntime
import com.example.data.model.WeatherType
import com.example.data.world.WorldLayout
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

data class RenderSnapshot(
    val playerX: Float,
    val playerY: Float,
    val playerZ: Float,
    val playerYaw: Float,
    val playerWalkAnim: Float,
    val playerMoving: Boolean,
    val shirtColorRgb: Int,
    val pantsColorRgb: Int,
    val hatColorRgb: Int?,
    val camYaw: Float,
    val camPitch: Float,
    val firstPerson: Boolean,
    val drivingVehicleId: String?,
    val vehicles: List<VehicleRuntime>,
    val timeOfDayHour: Float,
    val weather: WeatherType,
    val quality: GraphicsQuality,
    val frontDoorAngle: Float,
    val garageDoorLift: Float,
    val fishingState: FishingState,
    val waypointX: Float?,
    val waypointZ: Float?,
    val lightningFlash: Float
)

class GameRenderer(
    private val snapshotProvider: () -> RenderSnapshot,
    private val worldSim: DynamicWorldSim,
    private val onFrameTick: (Float) -> Unit
) : GLSurfaceView.Renderer {

    private var worldProg = 0
    private var waterProg = 0
    private var skyProg = 0
    private var unlitProg = 0
    private var meshes: StaticWorldMeshes? = null
    private var pbrTex: PbrTextureSet? = null

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val invModel = FloatArray(16)
    private val normalMat3 = FloatArray(9)
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val identityNormal3 = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    private var elapsed = 0f
    private var lastFrameNs = System.nanoTime()

    private val rainBuffer: FloatBuffer = ByteBuffer.allocateDirect(400 * 2 * 7 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val lineBuffer: FloatBuffer = ByteBuffer.allocateDirect(80 * 2 * 7 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val rainSeeds = FloatArray(400 * 3).also {
        val r = Random(99)
        for (i in 0 until 400) {
            it[i * 3] = (r.nextFloat() * 2f - 1f) * 38f
            it[i * 3 + 1] = r.nextFloat() * 24f
            it[i * 3 + 2] = (r.nextFloat() * 2f - 1f) * 38f
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        worldProg = GlShaders.compileProgram(GlShaders.WORLD_VERTEX, GlShaders.WORLD_FRAGMENT)
        waterProg = GlShaders.compileProgram(GlShaders.WATER_VERTEX, GlShaders.WATER_FRAGMENT)
        skyProg = GlShaders.compileProgram(GlShaders.SKY_VERTEX, GlShaders.SKY_FRAGMENT)
        unlitProg = GlShaders.compileProgram(GlShaders.UNLIT_VERTEX, GlShaders.UNLIT_FRAGMENT)

        pbrTex = ProceduralTextures.generateAll()
        meshes = WorldGeometryGenerator.generate().also { it.uploadAll() }
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / max(1, height).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 56f, aspect, 0.2f, 540f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        elapsed += dt

        onFrameTick(dt)
        val s = snapshotProvider()
        val m = meshes ?: return
        val tex = pbrTex ?: return

        // --- Dynamic Day/Night & Weather Lighting (HDR Linear-Friendly Radiance) ---
        val hour = s.timeOfDayHour
        val sunAngle = ((hour - 6f) / 12f) * PI.toFloat()
        val sunY = sin(sunAngle)
        val sunX = cos(sunAngle) * 0.85f
        val sunZ = 0.38f
        val dayFactor = ((sunY + 0.14f) / 0.86f).coerceIn(0f, 1f)
        val nightFactor = 1f - dayFactor
        val sunsetFactor = (1f - kotlin.math.abs(sunY) * 2.4f).coerceIn(0f, 1f) * (1f - s.weather.cloudiness * 0.52f)
        val cloud = s.weather.cloudiness
        val flash = s.lightningFlash

        val zenithR = lerp(lerp(0.06f, 0.18f, dayFactor), 0.38f, cloud * 0.58f) + flash * 0.5f
        val zenithG = lerp(lerp(0.09f, 0.52f, dayFactor), 0.44f, cloud * 0.58f) + flash * 0.5f
        val zenithB = lerp(lerp(0.22f, 0.88f, dayFactor), 0.52f, cloud * 0.58f) + flash * 0.55f

        val horizR = lerp(lerp(0.09f, 0.68f, dayFactor) + sunsetFactor * 0.34f, 0.50f, cloud * 0.62f) + flash * 0.45f
        val horizG = lerp(lerp(0.14f, 0.85f, dayFactor) + sunsetFactor * 0.14f, 0.54f, cloud * 0.62f) + flash * 0.45f
        val horizB = lerp(lerp(0.26f, 0.96f, dayFactor) - sunsetFactor * 0.22f, 0.58f, cloud * 0.62f) + flash * 0.5f

        // Rich HDR sun radiance (>1.0) so ACES tone mapping sparkles naturally!
        val sunR = lerp(0.32f, 1.38f, dayFactor) + sunsetFactor * 0.45f + flash * 0.7f
        val sunG = lerp(0.42f, 1.28f, dayFactor) - sunsetFactor * 0.18f + flash * 0.7f
        val sunB = lerp(0.68f, 1.12f, dayFactor) - sunsetFactor * 0.38f + flash * 0.85f

        val skyAmbR = lerp(0.20f, 0.56f, dayFactor)
        val skyAmbG = lerp(0.24f, 0.64f, dayFactor)
        val skyAmbB = lerp(0.38f, 0.78f, dayFactor)

        val gndAmbR = lerp(0.14f, 0.40f, dayFactor)
        val gndAmbG = lerp(0.14f, 0.37f, dayFactor)
        val gndAmbB = lerp(0.18f, 0.30f, dayFactor)

        val lightDirX = if (sunY >= -0.05f) sunX else -sunX
        val lightDirY = max(0.20f, if (sunY >= -0.05f) sunY else -sunY * 0.55f)
        val lightDirZ = sunZ

        val fogDens = s.weather.fogDensity * (230f / s.quality.drawDistance)

        // --- Camera Placement (CLOSER 3rd-person framing of the player!) ---
        val camYaw = s.camYaw
        val camPitch = s.camPitch.coerceIn(-0.45f, 0.62f)
        val activeVeh = s.drivingVehicleId?.let { id -> s.vehicles.find { it.type.id == id } }
        val camX: Float; val camY: Float; val camZ: Float
        val lookX: Float; val lookY: Float; val lookZ: Float

        if (activeVeh != null) {
            if (s.firstPerson) {
                val eyeH = if (activeVeh.type.isMotorcycle) 1.55f else 1.32f
                camX = activeVeh.x + sin(activeVeh.yaw) * 0.25f
                camY = activeVeh.y + eyeH + activeVeh.suspensionOffset
                camZ = activeVeh.z + cos(activeVeh.yaw) * 0.25f
                lookX = camX + sin(activeVeh.yaw) * 12f
                lookY = camY - sin(camPitch) * 3f
                lookZ = camZ + cos(activeVeh.yaw) * 12f
            } else {
                val dist = if (activeVeh.type.isMotorcycle) 4.8f else 6.6f
                val hOff = if (activeVeh.type.isMotorcycle) 2.15f else 2.8f
                camX = activeVeh.x - sin(camYaw) * dist
                camZ = activeVeh.z - cos(camYaw) * dist
                camY = max(WorldLayout.walkableHeight(camX, camZ) + 0.9f, activeVeh.y + hOff + sin(camPitch) * 2.0f)
                lookX = activeVeh.x
                lookY = activeVeh.y + 1.1f
                lookZ = activeVeh.z
            }
        } else if (s.firstPerson) {
            camX = s.playerX
            camY = s.playerY + 1.64f
            camZ = s.playerZ
            lookX = camX + sin(camYaw) * cos(camPitch) * 10f
            lookY = camY - sin(camPitch) * 10f
            lookZ = camZ + cos(camYaw) * cos(camPitch) * 10f
        } else {
            // Closer, cinematic 3rd-person character camera!
            val isFishing = s.fishingState.stage != FishingStage.IDLE
            val dist = if (isFishing) 3.85f else 3.05f
            val hOff = if (isFishing) 2.05f else 1.68f
            camX = s.playerX - sin(camYaw) * dist
            camZ = s.playerZ - cos(camYaw) * dist
            val groundAtCam = WorldLayout.walkableHeight(camX, camZ)
            camY = max(groundAtCam + 0.72f, s.playerY + hOff + sin(camPitch) * 1.45f)
            lookX = s.playerX + if (isFishing) sin(s.playerYaw) * 2.1f else sin(camYaw) * 0.45f
            lookY = s.playerY + 1.38f
            lookZ = s.playerZ + if (isFishing) cos(s.playerYaw) * 2.1f else cos(camYaw) * 0.45f
        }

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glClearColor(horizR.coerceIn(0f, 1f), horizG.coerceIn(0f, 1f), horizB.coerceIn(0f, 1f), 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Volumetric Atmospheric Sky Dome (HDR + Rayleigh + Mie + Clouds)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProg)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX, camY, camZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(skyProg, "uMVP"), 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(skyProg, "uZenithColor"), zenithR.coerceIn(0f, 1f), zenithG.coerceIn(0f, 1f), zenithB.coerceIn(0f, 1f))
        GLES20.glUniform3f(GLES20.glGetUniformLocation(skyProg, "uHorizonColor"), horizR.coerceIn(0f, 1f), horizG.coerceIn(0f, 1f), horizB.coerceIn(0f, 1f))
        GLES20.glUniform3f(GLES20.glGetUniformLocation(skyProg, "uSunDir"), lightDirX, lightDirY, lightDirZ)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(skyProg, "uSunColor"), sunR, sunG, sunB)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(skyProg, "uCloudiness"), cloud)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(skyProg, "uTime"), elapsed)
        m.skyDome.draw(GLES20.glGetAttribLocation(skyProg, "aPos"), -1, -1)
        GLES20.glDepthMask(true)

        // 2. PBR + Multi-Bounce GI + Volumetric Fog Lit World Pass
        GLES20.glUseProgram(worldProg)
        val wMVP = GLES20.glGetUniformLocation(worldProg, "uMVP")
        val wModel = GLES20.glGetUniformLocation(worldProg, "uModel")
        val wNormalMat = GLES20.glGetUniformLocation(worldProg, "uNormalMat")
        val wPos = GLES20.glGetAttribLocation(worldProg, "aPos")
        val wNor = GLES20.glGetAttribLocation(worldProg, "aNormal")
        val wCol = GLES20.glGetAttribLocation(worldProg, "aColor")
        val wEmissive = GLES20.glGetUniformLocation(worldProg, "uEmissiveMix")
        val wPbrDetail = GLES20.glGetUniformLocation(worldProg, "uPbrDetail")
        val wRoughness = GLES20.glGetUniformLocation(worldProg, "uRoughness")
        val wSkinWrap = GLES20.glGetUniformLocation(worldProg, "uSkinWrap")
        val wSpec = GLES20.glGetUniformLocation(worldProg, "uSpecStrength")

        // Bind PBR high-resolution tileable detail & normal textures
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex.detailAlbedoTex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(worldProg, "uDetailTex"), 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex.surfaceNormalTex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(worldProg, "uNormalTex"), 1)

        GLES20.glUniform3f(GLES20.glGetUniformLocation(worldProg, "uCamPos"), camX, camY, camZ)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(worldProg, "uSunDir"), lightDirX, lightDirY, lightDirZ)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(worldProg, "uSunColor"), sunR, sunG, sunB)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(worldProg, "uSkyAmbient"), skyAmbR, skyAmbG, skyAmbB)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(worldProg, "uGroundAmbient"), gndAmbR, gndAmbG, gndAmbB)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(worldProg, "uFogColor"), horizR.coerceIn(0f, 1f), horizG.coerceIn(0f, 1f), horizB.coerceIn(0f, 1f))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(worldProg, "uFogDensity"), fogDens)
        GLES20.glUniform1f(wSpec, if (s.weather.rainIntensity > 0.2f) 0.58f else 0.24f)
        GLES20.glUniform1f(wRoughness, if (s.weather.rainIntensity > 0.2f) 0.34f else 0.68f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(worldProg, "uNightFactor"), nightFactor)
        GLES20.glUniform1f(wEmissive, 0f)
        GLES20.glUniform1f(wPbrDetail, 1.0f)
        GLES20.glUniform1f(wSkinWrap, 0.0f)

        // Static terrain (high-tessellation smooth normals + PBR detail & normal maps!)
        GLES20.glUniformMatrix4fv(wModel, 1, false, identityMatrix, 0)
        GLES20.glUniformMatrix3fv(wNormalMat, 1, false, identityNormal3, 0)
        GLES20.glUniformMatrix4fv(wMVP, 1, false, vpMatrix, 0)
        m.terrain.draw(wPos, wNor, wCol)

        GLES20.glUniform1f(wRoughness, if (s.weather.rainIntensity > 0.2f) 0.28f else 0.52f)
        m.structures.draw(wPos, wNor, wCol)

        // Emissive lights & windows glow warmly at dusk/night!
        GLES20.glUniform1f(wEmissive, (0.30f + nightFactor * 0.72f).coerceIn(0f, 1f))
        GLES20.glUniform1f(wPbrDetail, 0.0f)
        m.emissiveLights.draw(wPos, wNor, wCol)
        GLES20.glUniform1f(wEmissive, 0f)
        GLES20.glUniform1f(wPbrDetail, 0.6f)

        // Interactive Front Door
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -46.8f, 0.1f, -24f)
        Matrix.rotateM(modelMatrix, 0, s.frontDoorAngle, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, 0.7f, 0f, 0f)
        drawWithModel(m.frontDoor, wModel, wNormalMat, wMVP, wPos, wNor, wCol)

        // Interactive Garage Door
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -34f, 0.1f + s.garageDoorLift * 2.75f, -25.5f)
        drawWithModel(m.garageDoor, wModel, wNormalMat, wMVP, wPos, wNor, wCol)

        // Dynamic Vehicles (glossy PBR paint finish!)
        GLES20.glUniform1f(wRoughness, 0.24f)
        GLES20.glUniform1f(wSpec, 0.68f)
        GLES20.glUniform1f(wPbrDetail, 0.15f)
        for (v in s.vehicles) {
            if (hypot(v.x - camX, v.z - camZ) > s.quality.drawDistance) continue
            drawVehicle(v, m.unitBox, wModel, wNormalMat, wMVP, wPos, wNor, wCol, wEmissive, nightFactor)
        }

        // Ambient Traffic Vehicles
        for (c in worldSim.traffic) {
            if (hypot(c.x - camX, c.z - camZ) > s.quality.drawDistance * 0.85f) continue
            val ty = WorldLayout.walkableHeight(c.x, c.z)
            drawSimpleTraffic(c, ty, m.unitBox, wModel, wNormalMat, wMVP, wPos, wNor, wCol, wEmissive, nightFactor)
        }

        // Living Articulated NPCs (clean soft lighting, ZERO dark patches on eyes/face!)
        GLES20.glUniform1f(wPbrDetail, 0.18f)
        GLES20.glUniform1f(wRoughness, 0.72f)
        GLES20.glUniform1f(wSpec, 0.10f)
        val npcCount = min(worldSim.npcs.size, s.quality.maxNpcs)
        for (i in 0 until npcCount) {
            val n = worldSim.npcs[i]
            if (hypot(n.x - camX, n.z - camZ) > s.quality.drawDistance * 0.78f) continue
            val ny = WorldLayout.walkableHeight(n.x, n.z)
            drawHuman(
                x = n.x, y = ny, z = n.z, yaw = n.yaw,
                heightScale = n.heightScale,
                shirtRgb = n.shirtColorRgb,
                pantsRgb = n.pantsColorRgb,
                skinRgb = n.skinColorRgb,
                hatRgb = n.hatColorRgb,
                animPhase = n.animPhase,
                moving = n.activity == NpcActivity.WALKING || n.activity == NpcActivity.JOGGING || n.activity == NpcActivity.SHOPPING,
                isFishing = n.activity == NpcActivity.FISHING,
                rodBend = 0.08f,
                box = m.unitBox,
                wModel = wModel, wNormalMat = wNormalMat, wMVP = wMVP,
                wPos = wPos, wNor = wNor, wCol = wCol,
                wSkinWrap = wSkinWrap, wPbrDetail = wPbrDetail
            )
        }

        // Draw Player character when in 3rd-person and not inside a car
        if (!s.firstPerson && activeVeh == null) {
            val isFish = s.fishingState.stage != FishingStage.IDLE
            val bend = when (s.fishingState.stage) {
                FishingStage.REELING -> 0.45f + s.fishingState.lineTension * 0.55f
                FishingStage.BITE -> 0.38f + sin(elapsed * 22f) * 0.14f
                else -> 0.05f
            }
            drawHuman(
                x = s.playerX, y = s.playerY, z = s.playerZ, yaw = s.playerYaw,
                heightScale = 1.0f,
                shirtRgb = s.shirtColorRgb,
                pantsRgb = s.pantsColorRgb,
                skinRgb = 0xFFE3B895.toInt(),
                hatRgb = s.hatColorRgb,
                animPhase = s.playerWalkAnim,
                moving = s.playerMoving,
                isFishing = isFish,
                rodBend = bend,
                box = m.unitBox,
                wModel = wModel, wNormalMat = wNormalMat, wMVP = wMVP,
                wPos = wPos, wNor = wNor, wCol = wCol,
                wSkinWrap = wSkinWrap, wPbrDetail = wPbrDetail
            )
        }

        // Swimming 3D Fish AI
        GLES20.glUniform1f(wSkinWrap, 0.2f)
        GLES20.glUniform1f(wPbrDetail, 0.0f)
        for (f in worldSim.fishList) {
            if (hypot(f.x - camX, f.z - camZ) > 58f) continue
            val wiggle = sin(f.phase) * 0.18f
            drawColorBox(m.unitBox, f.x, f.y, f.z, 0.22f * f.scale, 0.28f * f.scale, 0.72f * f.scale, f.yaw + wiggle, f.colorRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(m.unitBox, f.x - sin(f.yaw) * 0.42f * f.scale, f.y, f.z - cos(f.yaw) * 0.42f * f.scale, 0.06f, 0.26f * f.scale, 0.28f * f.scale, f.yaw + wiggle * 2.1f, f.colorRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        }
        GLES20.glUniform1f(wSkinWrap, 0.0f)

        // 3. Advanced Gerstner Wave + Dual Normal Map + Caustics + HDR Water Pass
        GLES20.glUseProgram(waterProg)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex.waterNormalTex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(waterProg, "uWaterNormalTex"), 2)

        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(waterProg, "uMVP"), 1, false, vpMatrix, 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(waterProg, "uCamPos"), camX, camY, camZ)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(waterProg, "uSunDir"), lightDirX, lightDirY, lightDirZ)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(waterProg, "uSunColor"), sunR, sunG, sunB)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(waterProg, "uSkyColor"), zenithR * 0.55f + horizR * 0.45f, zenithG * 0.55f + horizG * 0.45f, zenithB * 0.55f + horizB * 0.45f)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(waterProg, "uFogColor"), horizR.coerceIn(0f, 1f), horizG.coerceIn(0f, 1f), horizB.coerceIn(0f, 1f))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(waterProg, "uFogDensity"), fogDens)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(waterProg, "uTime"), elapsed)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(waterProg, "uWind"), s.weather.windStrength)
        val waPos = GLES20.glGetAttribLocation(waterProg, "aPos")
        val waNor = GLES20.glGetAttribLocation(waterProg, "aNormal")
        val waCol = GLES20.glGetAttribLocation(waterProg, "aColor")
        m.waterOceanRiver.draw(waPos, waNor, waCol)
        m.waterLake.draw(waPos, waNor, waCol)
        m.waterfall.draw(waPos, waNor, waCol)

        // 4. Bobber & Unlit Overlays
        if (s.fishingState.stage in setOf(FishingStage.CASTING, FishingStage.WAITING, FishingStage.APPROACHING, FishingStage.BITE, FishingStage.REELING)) {
            val bobDip = if (s.fishingState.stage == FishingStage.BITE) -0.18f + sin(elapsed * 26f) * 0.12f else sin(elapsed * 3.5f) * 0.05f
            GLES20.glUseProgram(worldProg)
            GLES20.glUniform1f(wEmissive, 0.85f)
            GLES20.glUniform1f(wPbrDetail, 0.0f)
            drawColorBox(m.unitBox, s.fishingState.bobberX, s.fishingState.bobberY + bobDip, s.fishingState.bobberZ, 0.22f, 0.28f, 0.22f, 0f, 0xFFFF4D4D.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(m.unitBox, s.fishingState.bobberX, s.fishingState.bobberY + bobDip + 0.16f, s.fishingState.bobberZ, 0.16f, 0.10f, 0.16f, 0f, 0xFFFFFFFF.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            GLES20.glUniform1f(wEmissive, 0f)
        }

        drawUnlitOverlays(s, camX, camY, camZ)
    }

    private fun drawUnlitOverlays(s: RenderSnapshot, camX: Float, camY: Float, camZ: Float) {
        GLES20.glUseProgram(unlitProg)
        val uMVP = GLES20.glGetUniformLocation(unlitProg, "uMVP")
        val aPos = GLES20.glGetAttribLocation(unlitProg, "aPos")
        val aCol = GLES20.glGetAttribLocation(unlitProg, "aColor")
        GLES20.glUniformMatrix4fv(uMVP, 1, false, vpMatrix, 0)

        lineBuffer.clear()
        var segCount = 0

        if (s.fishingState.stage in setOf(FishingStage.CASTING, FishingStage.WAITING, FishingStage.APPROACHING, FishingStage.BITE, FishingStage.REELING)) {
            val rodTipX = s.playerX + sin(s.playerYaw) * 1.95f
            val rodTipY = s.playerY + 2.25f
            val rodTipZ = s.playerZ + cos(s.playerYaw) * 1.95f
            addLine(lineBuffer, rodTipX, rodTipY, rodTipZ, s.fishingState.bobberX, s.fishingState.bobberY, s.fishingState.bobberZ, 0.92f, 0.98f, 1f, 0.85f)
            segCount++
            val rPulse = 0.25f + (elapsed * 1.1f) % 1.4f
            val rAlpha = (1f - rPulse / 1.65f).coerceIn(0f, 0.65f)
            val rSteps = 12
            for (i in 0 until rSteps) {
                val a0 = (2f * PI.toFloat() * i / rSteps)
                val a1 = (2f * PI.toFloat() * (i + 1) / rSteps)
                addLine(
                    lineBuffer,
                    s.fishingState.bobberX + cos(a0) * rPulse, s.fishingState.bobberY + 0.06f, s.fishingState.bobberZ + sin(a0) * rPulse,
                    s.fishingState.bobberX + cos(a1) * rPulse, s.fishingState.bobberY + 0.06f, s.fishingState.bobberZ + sin(a1) * rPulse,
                    0.95f, 0.98f, 1f, rAlpha
                )
                segCount++
            }
        }

        if (s.waypointX != null && s.waypointZ != null) {
            val wy = WorldLayout.walkableHeight(s.waypointX, s.waypointZ)
            val pulse = 0.55f + 0.45f * sin(elapsed * 4.5f)
            addLine(lineBuffer, s.waypointX, wy, s.waypointZ, s.waypointX, wy + 55f, s.waypointZ, 0.31f, 0.82f, 0.77f, 0.78f * pulse)
            segCount++
            addLine(lineBuffer, s.waypointX - 0.8f, wy + 2f, s.waypointZ, s.waypointX + 0.8f, wy + 2f, s.waypointZ, 0.96f, 0.65f, 0.14f, 0.92f)
            addLine(lineBuffer, s.waypointX, wy + 2f, s.waypointZ - 0.8f, s.waypointX, wy + 2f, s.waypointZ + 0.8f, 0.96f, 0.65f, 0.14f, 0.92f)
            segCount += 2
        }

        if (segCount > 0) {
            lineBuffer.position(0)
            GLES20.glLineWidth(3.0f)
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 28, lineBuffer)
            lineBuffer.position(3)
            GLES20.glEnableVertexAttribArray(aCol)
            GLES20.glVertexAttribPointer(aCol, 4, GLES20.GL_FLOAT, false, 28, lineBuffer)
            GLES20.glDrawArrays(GLES20.GL_LINES, 0, segCount * 2)
        }

        if (s.weather.rainIntensity > 0.05f) {
            val drops = (s.quality.rainCount * s.weather.rainIntensity).toInt().coerceIn(0, 380)
            rainBuffer.clear()
            val windShift = s.weather.windStrength * 0.45f
            for (i in 0 until drops) {
                val ox = rainSeeds[i * 3]
                val oyBase = rainSeeds[i * 3 + 1]
                val oz = rainSeeds[i * 3 + 2]
                val rx = camX + ((ox + elapsed * windShift * 4f + 38f) % 76f) - 38f
                val ry = camY + 12f - ((oyBase + elapsed * 24f) % 24f)
                val rz = camZ + oz
                addLine(rainBuffer, rx, ry, rz, rx - windShift * 0.3f, ry - 1.15f, rz, 0.78f, 0.88f, 0.96f, 0.42f * s.weather.rainIntensity)
            }
            rainBuffer.position(0)
            GLES20.glLineWidth(1.5f)
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 28, rainBuffer)
            rainBuffer.position(3)
            GLES20.glEnableVertexAttribArray(aCol)
            GLES20.glVertexAttribPointer(aCol, 4, GLES20.GL_FLOAT, false, 28, rainBuffer)
            GLES20.glDrawArrays(GLES20.GL_LINES, 0, drops * 2)
        }
    }

    private fun addLine(buf: FloatBuffer, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, r: Float, g: Float, b: Float, a: Float) {
        buf.put(x1).put(y1).put(z1).put(r).put(g).put(b).put(a)
        buf.put(x2).put(y2).put(z2).put(r).put(g).put(b).put(a)
    }

    private fun updateNormalMatFromModel() {
        if (Matrix.invertM(invModel, 0, modelMatrix, 0)) {
            // Transpose of inverse upper-left 3x3 (column-major -> row-major transposed!)
            normalMat3[0] = invModel[0]; normalMat3[1] = invModel[4]; normalMat3[2] = invModel[8]
            normalMat3[3] = invModel[1]; normalMat3[4] = invModel[5]; normalMat3[5] = invModel[9]
            normalMat3[6] = invModel[2]; normalMat3[7] = invModel[6]; normalMat3[8] = invModel[10]
        } else {
            System.arraycopy(identityNormal3, 0, normalMat3, 0, 9)
        }
    }

    private fun drawVehicle(
        v: VehicleRuntime, box: GlMesh,
        wModel: Int, wNormalMat: Int, wMVP: Int, wPos: Int, wNor: Int, wCol: Int,
        wEmissive: Int, nightFactor: Float
    ) {
        val t = v.type
        val cy = v.y + v.suspensionOffset
        val co = cos(v.yaw); val si = sin(v.yaw)
        fun wx(lx: Float, lz: Float) = v.x + lx * co + lz * si
        fun wz(lx: Float, lz: Float) = v.z - lx * si + lz * co

        if (t.isMotorcycle) {
            drawColorBox(box, v.x, cy + 0.62f, v.z, t.width * 0.65f, 0.42f, t.length * 0.72f, v.yaw, t.primaryColorRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, wx(0f, -0.15f), cy + 0.84f, wz(0f, -0.15f), 0.40f, 0.14f, 0.72f, v.yaw, 0xFF262A2E.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, wx(0f, 0.56f), cy + 1.05f, wz(0f, 0.56f), 0.72f, 0.08f, 0.10f, v.yaw + v.steerAngle * 0.4f, 0xFF31373D.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, wx(0f, 0.68f), cy + 0.34f, wz(0f, 0.68f), 0.18f, 0.62f, 0.62f, v.yaw + v.steerAngle * 0.35f, 0xFF222528.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, wx(0f, -0.68f), cy + 0.34f, wz(0f, -0.68f), 0.20f, 0.62f, 0.62f, v.yaw, 0xFF222528.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            if (v.headlightsOn || nightFactor > 0.45f) {
                GLES20.glUniform1f(wEmissive, 0.95f)
                drawColorBox(box, wx(0f, 0.82f), cy + 0.86f, wz(0f, 0.82f), 0.22f, 0.16f, 0.12f, v.yaw, 0xFFFFF5C0.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
                GLES20.glUniform1f(wEmissive, 0f)
            }
        } else {
            drawColorBox(box, v.x, cy + 0.62f, v.z, t.width, 0.64f, t.length, v.yaw, t.primaryColorRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            val cabLen = if (t.id == "pickup") t.length * 0.42f else t.length * 0.56f
            val cabOffZ = if (t.id == "pickup") 0.38f else -0.15f
            drawColorBox(box, wx(0f, cabOffZ), cy + 1.24f, wz(0f, cabOffZ), t.width * 0.88f, 0.62f, cabLen, v.yaw, 0xFF33434F.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, wx(0f, cabOffZ), cy + 1.56f, wz(0f, cabOffZ), t.width * 0.90f, 0.10f, cabLen * 0.96f, v.yaw, t.primaryColorRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            if (v.doorOpen > 0.05f) {
                drawColorBox(box, wx(-t.width * 0.58f - v.doorOpen * 0.3f, 0.1f), cy + 0.82f, wz(-t.width * 0.58f, 0.1f), 0.12f, 0.58f, 1.0f, v.yaw + v.doorOpen * 1.1f, t.primaryColorRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            }
            val wxOff = t.width * 0.48f
            val wzF = t.length * 0.31f
            val wzB = -t.length * 0.31f
            drawColorBox(box, wx(-wxOff, wzF), cy + 0.36f, wz(-wxOff, wzF), 0.32f, 0.68f, 0.68f, v.yaw + v.steerAngle * 0.35f, 0xFF202326.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, wx(wxOff, wzF), cy + 0.36f, wz(wxOff, wzF), 0.32f, 0.68f, 0.68f, v.yaw + v.steerAngle * 0.35f, 0xFF202326.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, wx(-wxOff, wzB), cy + 0.36f, wz(-wxOff, wzB), 0.32f, 0.68f, 0.68f, v.yaw, 0xFF202326.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, wx(wxOff, wzB), cy + 0.36f, wz(wxOff, wzB), 0.32f, 0.68f, 0.68f, v.yaw, 0xFF202326.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            if (v.headlightsOn || nightFactor > 0.42f) {
                GLES20.glUniform1f(wEmissive, 0.96f)
                drawColorBox(box, wx(-t.width * 0.32f, t.length * 0.51f), cy + 0.72f, wz(-t.width * 0.32f, t.length * 0.51f), 0.34f, 0.16f, 0.1f, v.yaw, 0xFFFFF8C4.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
                drawColorBox(box, wx(t.width * 0.32f, t.length * 0.51f), cy + 0.72f, wz(t.width * 0.32f, t.length * 0.51f), 0.34f, 0.16f, 0.1f, v.yaw, 0xFFFFF8C4.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
                drawColorBox(box, wx(-t.width * 0.32f, -t.length * 0.51f), cy + 0.72f, wz(-t.width * 0.32f, -t.length * 0.51f), 0.30f, 0.14f, 0.08f, v.yaw, 0xFFFF4D4D.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
                drawColorBox(box, wx(t.width * 0.32f, -t.length * 0.51f), cy + 0.72f, wz(t.width * 0.32f, -t.length * 0.51f), 0.30f, 0.14f, 0.08f, v.yaw, 0xFFFF4D4D.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
                GLES20.glUniform1f(wEmissive, 0f)
            }
        }
    }

    private fun drawSimpleTraffic(
        c: TrafficCar, y: Float, box: GlMesh,
        wModel: Int, wNormalMat: Int, wMVP: Int, wPos: Int, wNor: Int, wCol: Int,
        wEmissive: Int, nightFactor: Float
    ) {
        if (c.isMotorcycle) {
            drawColorBox(box, c.x, y + 0.65f, c.z, 0.6f, 0.55f, 1.75f, c.yaw, c.colorRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, c.x, y + 1.25f, c.z, 0.38f, 0.72f, 0.32f, c.yaw, 0xFF3E4E5E.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        } else {
            drawColorBox(box, c.x, y + 0.62f, c.z, 1.85f, 0.64f, 4.1f, c.yaw, c.colorRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, c.x, y + 1.22f, c.z, 1.62f, 0.56f, 2.2f, c.yaw, 0xFF31404C.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        }
        if (nightFactor > 0.45f) {
            GLES20.glUniform1f(wEmissive, 0.9f)
            val fx = c.x + sin(c.yaw) * 2.0f
            val fz = c.z + cos(c.yaw) * 2.0f
            drawColorBox(box, fx, y + 0.7f, fz, 0.9f, 0.16f, 0.12f, c.yaw, 0xFFFFF5B8.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            GLES20.glUniform1f(wEmissive, 0f)
        }
    }

    private fun drawHuman(
        x: Float, y: Float, z: Float, yaw: Float,
        heightScale: Float,
        shirtRgb: Int, pantsRgb: Int, skinRgb: Int, hatRgb: Int?,
        animPhase: Float, moving: Boolean, isFishing: Boolean, rodBend: Float,
        box: GlMesh,
        wModel: Int, wNormalMat: Int, wMVP: Int,
        wPos: Int, wNor: Int, wCol: Int,
        wSkinWrap: Int, wPbrDetail: Int
    ) {
        val swing = if (moving) sin(animPhase) * 0.22f else 0f
        val bob = if (moving) kotlin.math.abs(sin(animPhase)) * 0.045f else 0f
        val co = cos(yaw); val si = sin(yaw)
        fun hx(lx: Float, lz: Float) = x + lx * co + lz * si
        fun hz(lx: Float, lz: Float) = z - lx * si + lz * co
        val s = heightScale

        // Legs & shoes
        GLES20.glUniform1f(wSkinWrap, 0.0f)
        GLES20.glUniform1f(wPbrDetail, 0.22f)
        drawColorBox(box, hx(-0.12f, swing), y + 0.40f * s, hz(-0.12f, swing), 0.17f * s, 0.76f * s, 0.18f * s, yaw, pantsRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        drawColorBox(box, hx(0.12f, -swing), y + 0.40f * s, hz(0.12f, -swing), 0.17f * s, 0.76f * s, 0.18f * s, yaw, pantsRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        drawColorBox(box, hx(-0.12f, swing + 0.04f), y + 0.07f * s, hz(-0.12f, swing + 0.04f), 0.18f * s, 0.13f * s, 0.26f * s, yaw, 0xFF3E352F.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        drawColorBox(box, hx(0.12f, -swing + 0.04f), y + 0.07f * s, hz(0.12f, -swing + 0.04f), 0.18f * s, 0.13f * s, 0.26f * s, yaw, 0xFF3E352F.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)

        // Torso & Collar
        drawColorBox(box, x, y + (1.06f + bob) * s, z, 0.44f * s, 0.60f * s, 0.24f * s, yaw, shirtRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)

        // Clean Skin Pass: ZERO procedural dark noise on skin/face/eyes, soft warm subsurface wrap!
        GLES20.glUniform1f(wPbrDetail, 0.0f)
        GLES20.glUniform1f(wSkinWrap, 1.0f)

        // Arms
        drawColorBox(box, hx(-0.29f, -swing * 0.9f), y + (1.04f + bob) * s, hz(-0.29f, -swing * 0.9f), 0.14f * s, 0.54f * s, 0.15f * s, yaw, skinRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        drawColorBox(box, hx(0.29f, if (isFishing) 0.18f else swing * 0.9f), y + (1.04f + bob) * s, hz(0.29f, if (isFishing) 0.18f else swing * 0.9f), 0.14f * s, 0.54f * s, 0.15f * s, yaw, skinRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)

        // Neck + Clean Head (bright, clean skin — NO dark blotches anywhere near the eyes!)
        drawColorBox(box, x, y + (1.40f + bob) * s, z, 0.14f * s, 0.12f * s, 0.14f * s, yaw, skinRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        drawColorBox(box, x, y + (1.59f + bob) * s, z, 0.33f * s, 0.33f * s, 0.32f * s, yaw, skinRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)

        // Clean subtle soft hair / hat positioned cleanly ABOVE forehead (no overlapping eye shadow!)
        if (hatRgb != null) {
            drawColorBox(box, x, y + (1.81f + bob) * s, z, 0.36f * s, 0.12f * s, 0.36f * s, yaw, hatRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, hx(0f, 0.18f), y + (1.76f + bob) * s, hz(0f, 0.18f), 0.34f * s, 0.035f * s, 0.14f * s, yaw, hatRgb, wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        } else {
            // Soft warm-brown hair crown positioned cleanly on top/back (completely clear of face & eyes)
            drawColorBox(box, x, y + (1.78f + bob) * s, z, 0.35f * s, 0.09f * s, 0.34f * s, yaw, 0xFF4F3828.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
            drawColorBox(box, hx(0f, -0.14f), y + (1.64f + bob) * s, hz(0f, -0.14f), 0.34f * s, 0.24f * s, 0.08f * s, yaw, 0xFF4F3828.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        }

        // Clean minimal bright-sclera eyes (NO black squares / dark smudges!)
        val eyeY = y + (1.61f + bob) * s
        val eyeZ = 0.172f * s
        drawColorBox(box, hx(-0.075f * s, eyeZ), eyeY, hz(-0.075f * s, eyeZ), 0.048f * s, 0.038f * s, 0.02f * s, yaw, 0xFFFAFAFA.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        drawColorBox(box, hx(0.075f * s, eyeZ), eyeY, hz(0.075f * s, eyeZ), 0.048f * s, 0.038f * s, 0.02f * s, yaw, 0xFFFAFAFA.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        // Soft natural warm-slate irises slightly in front of sclera (zero z-fighting!)
        drawColorBox(box, hx(-0.075f * s, eyeZ + 0.012f * s), eyeY, hz(-0.075f * s, eyeZ + 0.012f * s), 0.022f * s, 0.024f * s, 0.012f * s, yaw, 0xFF4E5B68.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        drawColorBox(box, hx(0.075f * s, eyeZ + 0.012f * s), eyeY, hz(0.075f * s, eyeZ + 0.012f * s), 0.022f * s, 0.024f * s, 0.012f * s, yaw, 0xFF4E5B68.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)

        GLES20.glUniform1f(wSkinWrap, 0.0f)

        // Fishing rod
        if (isFishing) {
            val rx = hx(0.28f, 1.05f)
            val rz = hz(0.28f, 1.05f)
            drawColorBox(box, rx, y + (1.42f - rodBend * 0.45f) * s, rz, 0.05f, 0.05f, 2.25f, yaw, 0xFFE5A243.toInt(), wModel, wNormalMat, wMVP, wPos, wNor, wCol)
        }
    }

    private fun drawColorBox(
        box: GlMesh, x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float, yaw: Float, colorRgb: Int,
        wModel: Int, wNormalMat: Int, wMVP: Int, wPos: Int, wNor: Int, wCol: Int
    ) {
        val r = Color.red(colorRgb) / 255f
        val g = Color.green(colorRgb) / 255f
        val b = Color.blue(colorRgb) / 255f
        GLES20.glDisableVertexAttribArray(wCol)
        GLES20.glVertexAttrib4f(wCol, r, g, b, 1f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(yaw.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        updateNormalMatFromModel()
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(wModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix3fv(wNormalMat, 1, false, normalMat3, 0)
        GLES20.glUniformMatrix4fv(wMVP, 1, false, mvpMatrix, 0)
        box.draw(wPos, wNor, -1)
    }

    private fun drawWithModel(
        mesh: GlMesh, wModel: Int, wNormalMat: Int, wMVP: Int,
        wPos: Int, wNor: Int, wCol: Int
    ) {
        updateNormalMatFromModel()
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(wModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix3fv(wNormalMat, 1, false, normalMat3, 0)
        GLES20.glUniformMatrix4fv(wMVP, 1, false, mvpMatrix, 0)
        mesh.draw(wPos, wNor, wCol)
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t.coerceIn(0f, 1f)
}
