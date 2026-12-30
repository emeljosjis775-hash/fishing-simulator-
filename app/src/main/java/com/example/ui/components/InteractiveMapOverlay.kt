package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phishing
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LocationCategory
import com.example.data.model.WorldLocation
import com.example.data.world.WorldLayout
import com.example.ui.GameUiState
import com.example.ui.theme.DeepLagoon
import com.example.ui.theme.EmeraldCatch
import com.example.ui.theme.GlassDark
import com.example.ui.theme.GlassDarkBorder
import com.example.ui.theme.OceanSlate
import com.example.ui.theme.SeafoamMint
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.TextPrimaryLight
import com.example.ui.theme.TextSecondaryLight
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun InteractiveMapOverlay(
    state: GameUiState,
    onSelectWaypoint: (WorldLocation) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var zoom by remember { mutableFloatStateOf(1.15f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<LocationCategory?>(null) }
    var picked by remember { mutableStateOf(state.waypoint ?: WorldLayout.locations.firstOrNull()) }

    val filteredLocations = remember(search, selectedCategory) {
        WorldLayout.locations.filter { loc ->
            (selectedCategory == null || loc.category == selectedCategory) &&
            (search.isBlank() || loc.name.contains(search, ignoreCase = true) || loc.subtitle.contains(search, ignoreCase = true))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF006171E))
            .safeDrawingPadding()
            .padding(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // LEFT: Interactive zoomable/pannable real-world map Canvas!
            Box(
                modifier = Modifier
                    .weight(1.65f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF144B6E))
                    .border(1.dp, GlassDarkBorder, RoundedCornerShape(20.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, panChange, zoomChange, _ ->
                            zoom = (zoom * zoomChange).coerceIn(0.75f, 3.2f)
                            pan += panChange
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f + pan.x
                    val cy = size.height * 0.5f + pan.y
                    val scale = (minOf(size.width, size.height) / (WorldLayout.WORLD_HALF * 2f)) * zoom
                    fun wx(x: Float) = cx + x * scale
                    fun wz(z: Float) = cy + z * scale

                    // Landmass base
                    drawRect(
                        color = Color(0xFF477844),
                        topLeft = Offset(wx(-WorldLayout.WORLD_HALF), wz(-WorldLayout.WORLD_HALF)),
                        size = Size(WorldLayout.WORLD_HALF * 2f * scale, (95f + WorldLayout.WORLD_HALF) * scale)
                    )
                    // Rice paddy zone
                    drawRect(
                        color = Color(0xFF7CB342),
                        topLeft = Offset(wx(100f), wz(12f)),
                        size = Size(46f * scale, 42f * scale)
                    )
                    // Beach sandy strip + curving ocean
                    val oceanPath = Path().apply {
                        moveTo(wx(-WorldLayout.WORLD_HALF), wz(WorldLayout.shorelineZ(-WorldLayout.WORLD_HALF)))
                        var sx = -WorldLayout.WORLD_HALF
                        while (sx <= WorldLayout.WORLD_HALF) {
                            lineTo(wx(sx), wz(WorldLayout.shorelineZ(sx)))
                            sx += 10f
                        }
                        lineTo(wx(WorldLayout.WORLD_HALF), wz(WorldLayout.WORLD_HALF))
                        lineTo(wx(-WorldLayout.WORLD_HALF), wz(WorldLayout.WORLD_HALF))
                        close()
                    }
                    drawPath(oceanPath, Color(0xFF147299))

                    // Small Island
                    drawCircle(
                        color = Color(0xFFE5CFA0),
                        radius = WorldLayout.ISLAND_R * scale,
                        center = Offset(wx(WorldLayout.ISLAND_X), wz(WorldLayout.ISLAND_Z))
                    )
                    drawCircle(
                        color = Color(0xFF4C8E46),
                        radius = (WorldLayout.ISLAND_R - 4f) * scale,
                        center = Offset(wx(WorldLayout.ISLAND_X), wz(WorldLayout.ISLAND_Z))
                    )

                    // Winding River spline
                    val riverPath = Path().apply {
                        moveTo(wx(WorldLayout.riverCenterX(-66f)), wz(-66f))
                        var rz = -62f
                        while (rz <= 104f) {
                            lineTo(wx(WorldLayout.riverCenterX(rz)), wz(rz))
                            rz += 4f
                        }
                    }
                    drawPath(riverPath, Color(0xFF28A4B0), style = Stroke(width = 16f * scale, cap = StrokeCap.Round))

                    // Mountain Lake
                    drawOval(
                        color = Color(0xFF1D89A3),
                        topLeft = Offset(wx(WorldLayout.LAKE_X - WorldLayout.LAKE_RX), wz(WorldLayout.LAKE_Z - WorldLayout.LAKE_RZ)),
                        size = Size(WorldLayout.LAKE_RX * 2f * scale, WorldLayout.LAKE_RZ * 2f * scale)
                    )

                    // Branching Roads
                    for (r in WorldLayout.roads) {
                        drawLine(
                            color = if (r.isMain) Color(0xFFCFD8DC) else Color(0xFF90A4AE),
                            start = Offset(wx(r.x1), wz(r.z1)),
                            end = Offset(wx(r.x2), wz(r.z2)),
                            strokeWidth = maxOf(2f, r.width * 0.72f * scale),
                            cap = StrokeCap.Round
                        )
                    }
                    // Central Roundabout (Bundaran)
                    drawCircle(
                        color = Color(0xFFCFD8DC),
                        radius = WorldLayout.ROUNDABOUT_OUTER_R * scale,
                        center = Offset(wx(WorldLayout.ROUNDABOUT_X), wz(WorldLayout.ROUNDABOUT_Z))
                    )
                    drawCircle(
                        color = Color(0xFF4E8C4A),
                        radius = WorldLayout.ROUNDABOUT_INNER_R * scale,
                        center = Offset(wx(WorldLayout.ROUNDABOUT_X), wz(WorldLayout.ROUNDABOUT_Z))
                    )

                    // Buildings footprints
                    for (b in WorldLayout.buildings) {
                        drawRect(
                            color = Color(0xDD263238),
                            topLeft = Offset(wx(b.x - b.w * 0.5f), wz(b.z - b.d * 0.5f)),
                            size = Size(b.w * scale, b.d * scale)
                        )
                    }
                    // Player House & Garage footprint
                    drawRect(
                        color = Color(0xFFF5A623),
                        topLeft = Offset(wx(WorldLayout.HOME_X - 7f), wz(WorldLayout.HOME_Z - 6f)),
                        size = Size(24f * scale, 12f * scale)
                    )

                    // Location Pins
                    for (loc in filteredLocations) {
                        val pinCol = when (loc.category) {
                            LocationCategory.FISHING -> Color(0xFF4FD1C5)
                            LocationCategory.HOME -> Color(0xFFF5A623)
                            LocationCategory.SHOP -> Color(0xFF28C76F)
                            LocationCategory.SERVICE -> Color(0xFFEF5A5A)
                            else -> Color(0xFFE0F2F1)
                        }
                        val sel = picked?.id == loc.id
                        drawCircle(pinCol, radius = (if (sel) 9.5f else 5.5f) * zoom.coerceAtLeast(1f), center = Offset(wx(loc.x), wz(loc.z)))
                        if (sel) {
                            drawCircle(Color.White, radius = 12f * zoom.coerceAtLeast(1f), center = Offset(wx(loc.x), wz(loc.z)), style = Stroke(width = 2.5f))
                        }
                    }

                    // Active Waypoint Beacon ring
                    state.waypoint?.let { wp ->
                        drawCircle(SunlitAmber, radius = 14f, center = Offset(wx(wp.x), wz(wp.z)), style = Stroke(width = 3f))
                    }

                    // Owned Vehicles markers
                    for (v in state.vehiclesSnapshot.filter { it.owned }) {
                        drawCircle(Color(0xFFFFF59D), radius = 4.5f, center = Offset(wx(v.x), wz(v.z)))
                    }

                    // Player Position & Heading Arrow
                    val px = wx(state.playerX)
                    val pz = wz(state.playerZ)
                    val dx = sin(state.playerYaw) * 14f
                    val dz = cos(state.playerYaw) * 14f
                    drawCircle(Color.White, radius = 7.5f, center = Offset(px, pz))
                    drawCircle(Color(0xFFE53935), radius = 4.8f, center = Offset(px, pz))
                    drawLine(Color.White, Offset(px, pz), Offset(px + dx, pz + dz), strokeWidth = 3f, cap = StrokeCap.Round)
                }

                // Map legend + zoom buttons
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GlassDark)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(Color(0xFFE53935), "Pemain")
                    LegendDot(SunlitAmber, "Rumah")
                    LegendDot(SeafoamMint, "Spot Mancing")
                    LegendDot(Color(0xFFFFF59D), "Kendaraan")
                }

                Column(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(onClick = { zoom = (zoom * 1.25f).coerceAtMost(3.2f) }, shape = CircleShape, color = GlassDark, modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, "Zoom In", tint = TextPrimaryLight) }
                    }
                    Surface(onClick = { zoom = (zoom / 1.25f).coerceAtLeast(0.75f) }, shape = CircleShape, color = GlassDark, modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Remove, "Zoom Out", tint = TextPrimaryLight) }
                    }
                }
            }

            // RIGHT: Location Search, Category Filter & Waypoint Selection Panel
            Column(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(OceanSlate)
                    .border(1.dp, GlassDarkBorder, RoundedCornerShape(20.dp))
                    .padding(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Peta Dunia Terbuka", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 19.sp), color = TextPrimaryLight)
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_map_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup Peta", tint = TextPrimaryLight)
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cari mall, toko, sungai, pantai...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("map_search_input")
                )

                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("Semua") })
                    FilterChip(selected = selectedCategory == LocationCategory.FISHING, onClick = { selectedCategory = LocationCategory.FISHING }, label = { Text("Mancing") })
                    FilterChip(selected = selectedCategory == LocationCategory.SHOP, onClick = { selectedCategory = LocationCategory.SHOP }, label = { Text("Toko") })
                }

                Spacer(Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filteredLocations, key = { it.id }) { loc ->
                        val active = picked?.id == loc.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) Color(0xFF1A4F61) else DeepLagoon)
                                .border(1.dp, if (active) SeafoamMint else Color.Transparent, RoundedCornerShape(12.dp))
                                .clickable { picked = loc }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (loc.category == LocationCategory.FISHING) Icons.Rounded.Phishing else Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = if (loc.category == LocationCategory.FISHING) SeafoamMint else SunlitAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(loc.name, style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp), color = TextPrimaryLight)
                                Text(loc.recommendedHint.ifBlank { loc.subtitle }, style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight, maxLines = 1)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                picked?.let { sel ->
                    Button(
                        onClick = {
                            onSelectWaypoint(sel)
                            onClose()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SunlitAmber, contentColor = DeepLagoon),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("set_waypoint_button")
                    ) {
                        Text("PASANG WAYPOINT: ${sel.name}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimaryLight)
    }
}
