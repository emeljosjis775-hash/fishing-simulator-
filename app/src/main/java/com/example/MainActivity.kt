package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ActiveModal
import com.example.engine.GameRenderer
import com.example.ui.GameViewModel
import com.example.ui.components.FishCaughtPopup
import com.example.ui.components.HudOverlay
import com.example.ui.components.InteractiveMapOverlay
import com.example.ui.components.InventoryModal
import com.example.ui.components.MallModal
import com.example.ui.components.PhotoCardOverlay
import com.example.ui.components.SettingsModal
import com.example.ui.components.SimpleInfoActionModal
import com.example.ui.components.TackleShopModal
import com.example.ui.components.TitleOverlay
import com.example.ui.components.WardrobeModal
import com.example.ui.components.WorkshopModal
import com.example.ui.theme.FishingLifeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Immersive sticky fullscreen landscape experience
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        setContent {
            FishingLifeTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val renderer = remember {
                    GameRenderer(
                        snapshotProvider = { viewModel.buildRenderSnapshot() },
                        worldSim = viewModel.worldSim,
                        onFrameTick = { dt -> viewModel.stepSimulation(dt) }
                    )
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Live Real-Time 3D OpenGL ES World View
                    var glViewRef: GLSurfaceView? = remember { null }
                    AndroidView(
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                preserveEGLContextOnPause = true
                                setRenderer(renderer)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                glViewRef = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    DisposableEffect(Unit) {
                        onDispose {
                            glViewRef?.onPause()
                            viewModel.saveNow()
                        }
                    }

                    // Title Screen Overlay (smooth entry over live world!)
                    if (state.showTitleScreen) {
                        TitleOverlay(
                            hasSavedGame = state.hasSavedGame,
                            onPlayClick = { viewModel.startOrResumeGame() }
                        )
                    } else {
                        // Landscape Gameplay HUD
                        HudOverlay(
                            state = state,
                            onMoveJoystick = { x, y ->
                                viewModel.moveX = x
                                viewModel.moveY = y
                            },
                            onCameraDrag = { dx, dy -> viewModel.rotateCamera(dx, dy) },
                            onRunChange = { viewModel.isRunning = it },
                            onJump = { viewModel.jump() },
                            onInteract = { viewModel.triggerInteract() },
                            onOpenMap = { viewModel.setModal(ActiveModal.Map) },
                            onOpenInventory = { viewModel.setModal(ActiveModal.Inventory) },
                            onOpenSettings = { viewModel.setModal(ActiveModal.Settings) },
                            onToggleCamera = { viewModel.toggleCameraMode() },
                            onCapturePhoto = { viewModel.capturePhoto() },
                            onToggleVehicle = { viewModel.toggleEnterExitVehicle() },
                            onSteerChange = { viewModel.steerInput = it },
                            onThrottleChange = { viewModel.throttleInput = it },
                            onHorn = { viewModel.honkHorn() },
                            onToggleHeadlights = { viewModel.toggleHeadlights() },
                            onCastDown = { viewModel.onCastButtonDown() },
                            onCastUp = { viewModel.onCastButtonUp() },
                            onReelHold = { viewModel.setReelingHold(it) },
                            onCancelFishing = { viewModel.cancelFishing() },
                            onClearWaypoint = { viewModel.setWaypoint(null) }
                        )

                        // Active Place / System Modals
                        when (val modal = state.activeModal) {
                            ActiveModal.None -> Unit
                            ActiveModal.Map -> InteractiveMapOverlay(
                                state = state,
                                onSelectWaypoint = { viewModel.setWaypoint(it) },
                                onClose = { viewModel.setModal(ActiveModal.None) }
                            )
                            ActiveModal.Inventory -> InventoryModal(
                                state = state,
                                missingRequired = viewModel.missingRequiredGear(),
                                onEquipGear = { viewModel.equipGear(it) },
                                onSellFish = { viewModel.sellFish(it) },
                                onSellAll = { viewModel.sellAllFish() },
                                onClose = { viewModel.setModal(ActiveModal.None) }
                            )
                            ActiveModal.TackleShop -> TackleShopModal(
                                state = state,
                                onBuyGear = { viewModel.buyGear(it) },
                                onSellAllFish = { viewModel.sellAllFish() },
                                onClose = { viewModel.setModal(ActiveModal.None) }
                            )
                            ActiveModal.Mall -> MallModal(
                                state = state,
                                onBuyOutfit = { viewModel.buyOrEquipOutfit(it) },
                                onBuyFood = { viewModel.buyFood(it) },
                                onBuyGear = { viewModel.buyGear(it) },
                                onClose = { viewModel.setModal(ActiveModal.None) }
                            )
                            ActiveModal.Wardrobe -> WardrobeModal(
                                state = state,
                                onBuyOrEquip = { viewModel.buyOrEquipOutfit(it) },
                                onClose = { viewModel.setModal(ActiveModal.None) }
                            )
                            ActiveModal.Workshop, ActiveModal.GarageVehicles -> WorkshopModal(
                                state = state,
                                onBuyVehicle = { viewModel.buyVehicle(it) },
                                onRepairAll = { viewModel.repairAllGear() },
                                onClose = { viewModel.setModal(ActiveModal.None) }
                            )
                            ActiveModal.GasStation -> SimpleInfoActionModal(
                                title = "Pom Bensin Utama",
                                subtitle = "Isi penuh bahan bakar semua kendaraan milikmu (Motor & Mobil) seharga Rp 45.000.",
                                actionLabel = "ISI PENUH SEKARANG (Rp 45.000)",
                                cash = state.cash,
                                onAction = { viewModel.refuelVehicles() },
                                onClose = { viewModel.setModal(ActiveModal.None) }
                            )
                            ActiveModal.Restaurant -> SimpleInfoActionModal(
                                title = "Restoran, Kafe & Warung",
                                subtitle = "Nikmati hidangan segar untuk memulihkan stamina berjalan dan fokus memancing!",
                                actionLabel = "PESAN NASI GORENG NELAYAN (Rp 32.000)",
                                cash = state.cash,
                                onAction = { viewModel.buyFood("nasi_goreng") },
                                onClose = { viewModel.setModal(ActiveModal.None) }
                            )
                            ActiveModal.Competition -> SimpleInfoActionModal(
                                title = "Kompetisi Memancing Pelabuhan",
                                subtitle = "Rekor ikan terberatmu: ${"%.2f".format(state.competitionBestKg)} kg • Total tangkapan: ${state.competitionCount} ekor.\nTarget juara: > 8.00 kg di Laut Lepas atau Danau Gunung!",
                                actionLabel = "Tutup Papan Skor",
                                cash = state.cash,
                                onAction = {},
                                onClose = { viewModel.setModal(ActiveModal.None) }
                            )
                            ActiveModal.Settings -> SettingsModal(
                                state = state,
                                onQualityChange = { viewModel.setGraphicsQuality(it) },
                                onToggleSound = { viewModel.toggleSound() },
                                onAdvanceTime = { viewModel.advanceTimeHours(it) },
                                onWeatherChange = { viewModel.cycleWeatherManual(it) },
                                onClose = { viewModel.setModal(ActiveModal.None) }
                            )
                            is ActiveModal.FishCaughtPopup -> FishCaughtPopup(
                                fish = modal.fish,
                                onKeep = { viewModel.setModal(ActiveModal.None) },
                                onSell = {
                                    viewModel.sellFish(modal.fish)
                                    viewModel.setModal(ActiveModal.None)
                                }
                            )
                            is ActiveModal.PhotoCard -> PhotoCardOverlay(
                                info = modal,
                                onClose = { viewModel.setModal(ActiveModal.None) }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onPause() {
        viewModel.saveNow()
        super.onPause()
    }
}
