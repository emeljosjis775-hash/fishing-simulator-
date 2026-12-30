package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phishing
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FishingStage
import com.example.data.model.WaterBiome
import com.example.data.model.WeatherType
import com.example.data.model.timePhaseForHour
import com.example.ui.GameUiState
import com.example.ui.formatRupiah
import com.example.ui.formatTime
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.DeepLagoon
import com.example.ui.theme.EmeraldCatch
import com.example.ui.theme.GlassDark
import com.example.ui.theme.GlassDarkBorder
import com.example.ui.theme.SeafoamMint
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.TextPrimaryLight
import com.example.ui.theme.TextSecondaryLight
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun HudOverlay(
    state: GameUiState,
    onMoveJoystick: (Float, Float) -> Unit,
    onCameraDrag: (Float, Float) -> Unit,
    onRunChange: (Boolean) -> Unit,
    onJump: () -> Unit,
    onInteract: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleCamera: () -> Unit,
    onCapturePhoto: () -> Unit,
    onToggleVehicle: () -> Unit,
    onSteerChange: (Float) -> Unit,
    onThrottleChange: (Float) -> Unit,
    onHorn: () -> Unit,
    onToggleHeadlights: () -> Unit,
    onCastDown: () -> Unit,
    onCastUp: () -> Unit,
    onReelHold: (Boolean) -> Unit,
    onCancelFishing: () -> Unit,
    onClearWaypoint: () -> Unit
) {
    val isDriving = state.drivingVehicle != null
    val isFishing = state.fishingState.stage != FishingStage.IDLE

    Box(modifier = Modifier.fillMaxSize()) {
        // --- Full-area right-half camera look drag surface (behind HUD buttons!) ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onCameraDrag(dragAmount.x, dragAmount.y)
                    }
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // ================= TOP BAR =================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Left: Area + Time + Weather + Energy + Cash Pill
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(GlassDark)
                            .border(1.dp, GlassDarkBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        val wIcon = when (state.weather) {
                            WeatherType.SUNNY -> Icons.Rounded.WbSunny
                            WeatherType.CLOUDY, WeatherType.FOG, WeatherType.WINDY -> Icons.Rounded.WbCloudy
                            else -> Icons.Rounded.WaterDrop
                        }
                        Icon(wIcon, contentDescription = state.weather.label, tint = SunlitAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${formatTime(state.timeOfDayHour)} • ${timePhaseForHour(state.timeOfDayHour).label}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimaryLight
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = state.weather.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = SeafoamMint
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Rp ${formatRupiah(state.cash)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = SunlitAmber
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xAA071B22))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = state.areaLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimaryLight
                        )
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0x55FFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(state.energy / 100f)
                                    .background(if (state.energy > 35) EmeraldCatch else CoralAlert)
                            )
                        }
                        Text("${state.energy}%", style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
                    }
                }

                // Center: Waypoint compass badge if active
                if (state.waypoint != null) {
                    val angle = Math.toDegrees(
                        atan2(
                            (state.waypoint.x - state.playerX).toDouble(),
                            (state.waypoint.z - state.playerZ).toDouble()
                        )
                    ).toInt()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xD90E3947))
                            .border(1.dp, SeafoamMint.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Explore, contentDescription = null, tint = SunlitAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "${state.waypoint.name} • ${state.waypointDistanceM}m",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimaryLight
                        )
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = onClearWaypoint) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus Waypoint", tint = TextSecondaryLight, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Right: Quick Menu buttons (Map, Inventory, Camera, Photo, Settings)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudCircleButton(Icons.Rounded.Map, "Peta Dunia", "map_button", onOpenMap, accent = SeafoamMint)
                    HudCircleButton(Icons.Rounded.Backpack, "Perlengkapan & Tas", "inventory_button", onOpenInventory, accent = SunlitAmber)
                    HudCircleButton(Icons.Rounded.Videocam, if (state.firstPerson) "Kamera 1st" else "Kamera 3rd", "camera_button", onToggleCamera)
                    HudCircleButton(Icons.Rounded.CameraAlt, "Ambil Foto", "photo_button", onCapturePhoto)
                    HudCircleButton(Icons.Rounded.Settings, "Pengaturan", "settings_button", onOpenSettings)
                }
            }

            // ================= CENTER TOAST / FISHING GAUGE =================
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(
                    visible = state.toastMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Text(
                        text = state.toastMessage ?: "",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = TextPrimaryLight,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xDD0A232C))
                            .border(1.dp, SunlitAmber.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                if (isFishing) {
                    FishingStatusPanel(
                        stage = state.fishingState.stage,
                        statusText = state.fishingState.statusText,
                        castPower = state.fishingState.castPower,
                        tension = state.fishingState.lineTension,
                        progress = state.fishingState.fishProgress,
                        biomeLabel = state.fishingState.activeBiome.label
                    )
                }
            }

            // ================= BOTTOM CONTROLS =================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // LEFT CONTROLS: Joystick OR Vehicle Steering
                if (isDriving) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                        HoldPadButton(Icons.Rounded.ArrowBack, "Kiri", "steer_left", onPress = { onSteerChange(1f) }, onRelease = { onSteerChange(0f) })
                        HoldPadButton(Icons.Rounded.ArrowForward, "Kanan", "steer_right", onPress = { onSteerChange(-1f) }, onRelease = { onSteerChange(0f) })
                        // Speedometer & Fuel mini card
                        val v = state.drivingVehicle!!
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(GlassDark)
                                .border(1.dp, GlassDarkBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("${state.speedKmh} km/j", style = MaterialTheme.typography.titleMedium.copy(color = SunlitAmber))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocalGasStation, contentDescription = null, tint = SeafoamMint, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "${(v.fuel / v.type.fuelCapacity * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (v.fuel < 5f) CoralAlert else TextPrimaryLight
                                )
                            }
                        }
                    }
                } else {
                    VirtualJoystick(onMove = onMoveJoystick)
                }

                // RIGHT CONTROLS: Context Interact / Vehicle Pedals / Fishing Actions
                when {
                    isFishing -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                            HudActionChip("BATAL", Icons.Rounded.Close, CoralAlert, "cancel_fishing_button", onCancelFishing)
                            if (state.fishingState.stage == FishingStage.CHARGING) {
                                HoldActionCircle(
                                    label = "LEMPAR",
                                    color = SunlitAmber,
                                    tag = "cast_release_button",
                                    onDown = {},
                                    onUp = onCastUp
                                )
                            } else {
                                HoldActionCircle(
                                    label = if (state.fishingState.stage == FishingStage.BITE) "TARIK!" else "REEL",
                                    color = if (state.fishingState.stage == FishingStage.BITE) EmeraldCatch else SeafoamMint,
                                    tag = "reel_hold_button",
                                    onDown = { onReelHold(true) },
                                    onUp = { onReelHold(false) }
                                )
                            }
                        }
                    }
                    isDriving -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                            HudCircleButton(Icons.Rounded.Lightbulb, "Lampu", "lights_button", onToggleHeadlights, accent = SunlitAmber)
                            HudCircleButton(Icons.Rounded.NotificationsActive, "Klakson", "horn_button", onHorn, accent = SeafoamMint)
                            HudActionChip("TURUN", Icons.Rounded.DirectionsCar, CoralAlert, "exit_vehicle_button", onToggleVehicle)
                            HoldPadButton(Icons.Rounded.ArrowBack, "REM", "brake_button", accent = CoralAlert, onPress = { onThrottleChange(-1f) }, onRelease = { onThrottleChange(0f) })
                            HoldPadButton(Icons.Rounded.ArrowForward, "GAS", "gas_button", accent = EmeraldCatch, onPress = { onThrottleChange(1f) }, onRelease = { onThrottleChange(0f) })
                        }
                    }
                    else -> {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Context-sensitive Interact Prompt (Doors, Gear Rack, Shop, Mall, Vehicle, NPC)
                            state.interactPrompt?.let { prompt ->
                                Surface(
                                    onClick = onInteract,
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color(0xE0113E4D),
                                    modifier = Modifier
                                        .border(1.5.dp, SunlitAmber, RoundedCornerShape(16.dp))
                                        .testTag("interact_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = SunlitAmber, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(prompt.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = TextPrimaryLight)
                                            Text(prompt.subtitle, style = MaterialTheme.typography.labelSmall, color = SeafoamMint)
                                        }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                // Run toggle (Hold or tap)
                                HoldPadIconCircle(Icons.AutoMirrored.Rounded.DirectionsRun, "Lari", "run_button", { onRunChange(true) }, { onRunChange(false) })
                                HudActionChip("LOMPAT", Icons.Rounded.ArrowForward, SeafoamMint, "jump_button", onJump, rotateUp = true)
                                // Fishing Cast button highlighted whenever near water!
                                val nearWater = state.nearbyWaterBiome != WaterBiome.NONE
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(if (nearWater) SunlitAmber else Color(0x9911303B))
                                        .border(2.dp, if (nearWater) Color.White else GlassDarkBorder, CircleShape)
                                        .pointerInput(Unit) {
                                            detectTapGestures(
                                                onPress = {
                                                    onCastDown()
                                                    tryAwaitRelease()
                                                    onCastUp()
                                                }
                                            )
                                        }
                                        .testTag("fish_cast_button")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            Icons.Rounded.Phishing,
                                            contentDescription = "Memancing",
                                            tint = if (nearWater) DeepLagoon else TextSecondaryLight,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Text(
                                            text = if (nearWater) "MANCING" else "JORAN",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = if (nearWater) DeepLagoon else TextSecondaryLight
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualJoystick(onMove: (Float, Float) -> Unit) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val maxR = 46f
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(124.dp)
            .clip(CircleShape)
            .background(Color(0x660A222B))
            .border(1.5.dp, GlassDarkBorder, CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    }
                ) { change, dragAmount ->
                    change.consume()
                    val next = knob + dragAmount
                    val len = hypot(next.x, next.y)
                    knob = if (len > maxR) next * (maxR / len) else next
                    onMove(knob.x / maxR, -knob.y / maxR)
                }
            }
            .testTag("virtual_joystick")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(color = Color(0x224FD1C5), radius = size.minDimension * 0.36f)
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .size(48.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(SeafoamMint, Color(0xFF137A82))))
                .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
        )
    }
}

@Composable
private fun FishingStatusPanel(
    stage: FishingStage,
    statusText: String,
    castPower: Float,
    tension: Float,
    progress: Float,
    biomeLabel: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(300.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(GlassDark)
            .border(1.5.dp, if (stage == FishingStage.BITE) EmeraldCatch else SunlitAmber, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = "$biomeLabel • ${statusText}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (stage == FishingStage.BITE) EmeraldCatch else TextPrimaryLight
        )
        Spacer(Modifier.height(6.dp))
        when (stage) {
            FishingStage.CHARGING -> {
                Text("Kekuatan Lemparan", style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
                LinearProgressIndicator(
                    progress = { castPower },
                    color = SunlitAmber,
                    trackColor = Color(0x44FFFFFF),
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                )
            }
            FishingStage.REELING -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Tarik Ikan", style = MaterialTheme.typography.labelSmall, color = EmeraldCatch)
                    Text("Ketegangan Senar", style = MaterialTheme.typography.labelSmall, color = if (tension > 0.75f) CoralAlert else SunlitAmber)
                }
                Spacer(Modifier.height(3.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    color = EmeraldCatch,
                    trackColor = Color(0x44FFFFFF),
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { tension },
                    color = if (tension > 0.75f) CoralAlert else SunlitAmber,
                    trackColor = Color(0x44FFFFFF),
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                )
            }
            else -> Unit
        }
    }
}

@Composable
private fun HudCircleButton(
    icon: ImageVector,
    description: String,
    tag: String,
    onClick: () -> Unit,
    accent: Color = TextPrimaryLight
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = GlassDark,
        modifier = Modifier
            .size(48.dp)
            .border(1.dp, GlassDarkBorder, CircleShape)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = accent, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun HudActionChip(
    label: String,
    icon: ImageVector,
    color: Color,
    tag: String,
    onClick: () -> Unit,
    rotateUp: Boolean = false
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = GlassDark,
        modifier = Modifier
            .height(48.dp)
            .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = color)
        }
    }
}

@Composable
private fun HoldPadButton(
    icon: ImageVector,
    label: String,
    tag: String,
    accent: Color = SeafoamMint,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(62.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(GlassDark)
            .border(1.5.dp, accent, RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    onPress()
                    tryAwaitRelease()
                    onRelease()
                })
            }
            .testTag(tag)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimaryLight)
        }
    }
}

@Composable
private fun HoldPadIconCircle(
    icon: ImageVector,
    desc: String,
    tag: String,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(GlassDark)
            .border(1.dp, GlassDarkBorder, CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    onPress()
                    tryAwaitRelease()
                    onRelease()
                })
            }
            .testTag(tag)
    ) {
        Icon(icon, contentDescription = desc, tint = SeafoamMint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun HoldActionCircle(
    label: String,
    color: Color,
    tag: String,
    onDown: () -> Unit,
    onUp: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .background(color)
            .border(2.dp, Color.White, CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    onDown()
                    tryAwaitRelease()
                    onUp()
                })
            }
            .testTag(tag)
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DeepLagoon)
    }
}
