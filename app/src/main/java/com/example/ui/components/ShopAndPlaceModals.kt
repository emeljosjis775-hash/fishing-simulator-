package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Phishing
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ActiveModal
import com.example.data.model.CaughtFish
import com.example.data.model.FoodMenu
import com.example.data.model.GameCatalog
import com.example.data.model.GearCategory
import com.example.data.model.GraphicsQuality
import com.example.data.model.Outfit
import com.example.data.model.VehicleType
import com.example.data.model.WeatherType
import com.example.ui.GameUiState
import com.example.ui.formatRupiah
import com.example.ui.theme.DeepLagoon
import com.example.ui.theme.EmeraldCatch
import com.example.ui.theme.GlassDarkBorder
import com.example.ui.theme.OceanSlate
import com.example.ui.theme.SeafoamMint
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.TextPrimaryLight
import com.example.ui.theme.TextSecondaryLight

@Composable
private fun ModalFrame(title: String, cash: Int, onClose: () -> Unit, content: @Composable () -> Unit) {
    BackHandler { onClose() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD905141A))
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(OceanSlate)
                .border(1.dp, GlassDarkBorder, RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, color = TextPrimaryLight)
                    Text(
                        text = "Rp ${formatRupiah(cash)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = SunlitAmber,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(DeepLagoon)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("modal_close_button")) {
                    Icon(Icons.Rounded.Close, "Tutup", tint = TextPrimaryLight)
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
fun TackleShopModal(
    state: GameUiState,
    onBuyGear: (String) -> Unit,
    onSellAllFish: () -> Unit,
    onClose: () -> Unit
) {
    ModalFrame("Toko Pancing Bahari", state.cash, onClose) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (state.fishBag.isNotEmpty()) {
                Button(
                    onClick = onSellAllFish,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldCatch, contentColor = DeepLagoon),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("JUAL ${state.fishBag.size} IKAN TANGKAPAN (+Rp ${formatRupiah(state.fishBag.sumOf { it.sellValue })})", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(GameCatalog.gearItems.filter { it.price > 0 }, key = { it.id }) { g ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DeepLagoon)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${g.name} • ${g.quality}", style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = TextPrimaryLight)
                            Text("${g.category.label} • Kekuatan ${g.powerSpec}x • ${g.description}", style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
                        }
                        Button(
                            onClick = { onBuyGear(g.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = SunlitAmber, contentColor = DeepLagoon),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(if (g.category == GearCategory.BAIT) "Beli x10 • ${formatRupiah(g.price)}" else "Beli • ${formatRupiah(g.price)}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MallModal(
    state: GameUiState,
    onBuyOutfit: (Outfit) -> Unit,
    onBuyFood: (String) -> Unit,
    onBuyGear: (String) -> Unit,
    onClose: () -> Unit
) {
    var mallTab by remember { mutableIntStateOf(0) }
    ModalFrame("Grand Plaza Mall", state.cash, onClose) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mallTab == 0, onClick = { mallTab = 0 }, label = { Text("Butik Pakaian") })
                FilterChip(selected = mallTab == 1, onClick = { mallTab = 1 }, label = { Text("Restoran & Kafe") })
                FilterChip(selected = mallTab == 2, onClick = { mallTab = 2 }, label = { Text("Supermarket & Outdoor") })
            }
            Spacer(Modifier.height(8.dp))
            when (mallTab) {
                0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GameCatalog.outfits, key = { it.id }) { o ->
                        val owned = state.ownedOutfits.contains(o.id)
                        val worn = state.equippedOutfitId == o.id
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DeepLagoon).padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(o.shirtColorRgb)))
                                Spacer(Modifier.width(10.dp))
                                Text(o.name, style = MaterialTheme.typography.titleMedium, color = TextPrimaryLight)
                            }
                            Button(
                                onClick = { onBuyOutfit(o) },
                                enabled = !worn,
                                colors = ButtonDefaults.buttonColors(containerColor = if (owned) SeafoamMint else SunlitAmber, contentColor = DeepLagoon),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (worn) "Dipakai" else if (owned) "Pakai" else "Beli Rp ${formatRupiah(o.price)}")
                            }
                        }
                    }
                }
                1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FoodMenu, key = { it.id }) { f ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DeepLagoon).padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${f.name} (${f.place})", style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = TextPrimaryLight)
                                Text("+${f.energyGain}% Energi • ${f.description}", style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
                            }
                            Button(
                                onClick = { onBuyFood(f.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldCatch, contentColor = DeepLagoon),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Rp ${formatRupiah(f.price)}")
                            }
                        }
                    }
                }
                2 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GameCatalog.gearItems.filter { it.category in setOf(GearCategory.BAG, GearCategory.CHAIR, GearCategory.BAIT) && it.price > 0 }, key = { it.id }) { g ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DeepLagoon).padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(g.name, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = TextPrimaryLight)
                                Text(g.description, style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
                            }
                            Button(
                                onClick = { onBuyGear(g.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = SunlitAmber, contentColor = DeepLagoon),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Rp ${formatRupiah(g.price)}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkshopModal(
    state: GameUiState,
    onBuyVehicle: (VehicleType) -> Unit,
    onRepairAll: () -> Unit,
    onClose: () -> Unit
) {
    ModalFrame("Bengkel & Showroom Kendaraan", state.cash, onClose) {
        Column(modifier = Modifier.fillMaxSize()) {
            Button(
                onClick = onRepairAll,
                colors = ButtonDefaults.buttonColors(containerColor = SeafoamMint, contentColor = DeepLagoon),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.Build, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Servis Penuh & Pulihkan Kondisi Alat (Rp 30.000)", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(VehicleType.entries, key = { it.id }) { v ->
                    val owned = state.ownedVehicles.contains(v.id)
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DeepLagoon).padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(Color(v.primaryColorRgb)))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(v.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = TextPrimaryLight)
                                Text("Top ${(v.topSpeed * 3.6f).toInt()} km/j • Tangki ${v.fuelCapacity.toInt()}L", style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
                            }
                        }
                        Button(
                            onClick = { onBuyVehicle(v) },
                            enabled = !owned,
                            colors = ButtonDefaults.buttonColors(containerColor = if (owned) EmeraldCatch else SunlitAmber, contentColor = DeepLagoon),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(if (owned) "DIMILIKI" else "Beli Rp ${formatRupiah(v.price)}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsModal(
    state: GameUiState,
    onQualityChange: (GraphicsQuality) -> Unit,
    onToggleSound: () -> Unit,
    onAdvanceTime: (Float) -> Unit,
    onWeatherChange: (WeatherType) -> Unit,
    onClose: () -> Unit
) {
    ModalFrame("Pengaturan Dunia & Grafis", state.cash, onClose) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Kualitas Grafis Android (LOD & NPC)", style = MaterialTheme.typography.titleMedium, color = SeafoamMint)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GraphicsQuality.entries.forEach { q ->
                        FilterChip(selected = state.quality == q, onClick = { onQualityChange(q) }, label = { Text(q.label) })
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onToggleSound, modifier = Modifier.height(48.dp)) {
                        Icon(if (state.soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.soundEnabled) "Suara Mesin & Efek: ON" else "Suara: MUTE")
                    }
                }
            }
            item {
                Text("Siklus Waktu (Pagi / Siang / Sore / Malam)", style = MaterialTheme.typography.titleMedium, color = SeafoamMint)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onAdvanceTime(3f) }, modifier = Modifier.height(48.dp)) { Text("+3 Jam") }
                    OutlinedButton(onClick = { onAdvanceTime(6f) }, modifier = Modifier.height(48.dp)) { Text("+6 Jam") }
                    OutlinedButton(onClick = { onAdvanceTime(12f) }, modifier = Modifier.height(48.dp)) { Text("+12 Jam") }
                }
            }
            item {
                Text("Simulasi Cuaca Dinamis", style = MaterialTheme.typography.titleMedium, color = SeafoamMint)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    WeatherType.entries.take(4).forEach { w ->
                        FilterChip(selected = state.weather == w, onClick = { onWeatherChange(w) }, label = { Text(w.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    WeatherType.entries.drop(4).forEach { w ->
                        FilterChip(selected = state.weather == w, onClick = { onWeatherChange(w) }, label = { Text(w.label) })
                    }
                }
            }
        }
    }
}

@Composable
fun SimpleInfoActionModal(
    title: String,
    subtitle: String,
    actionLabel: String,
    cash: Int,
    onAction: () -> Unit,
    onClose: () -> Unit
) {
    ModalFrame(title, cash, onClose) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextPrimaryLight)
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    onAction()
                    onClose()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SunlitAmber, contentColor = DeepLagoon),
                modifier = Modifier.height(50.dp)
            ) {
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun FishCaughtPopup(fish: CaughtFish, onKeep: () -> Unit, onSell: () -> Unit) {
    BackHandler { onKeep() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xCC041016)).padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(380.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(OceanSlate)
                .border(2.dp, fish.rarity.color, RoundedCornerShape(24.dp))
                .padding(22.dp)
        ) {
            Icon(Icons.Rounded.Phishing, null, tint = fish.rarity.color, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(8.dp))
            Text("TANGKAPAN BERHASIL!", style = MaterialTheme.typography.labelSmall, color = EmeraldCatch)
            Text(fish.name, style = MaterialTheme.typography.headlineSmall, color = fish.rarity.color)
            Spacer(Modifier.height(6.dp))
            Text("${fish.rarity.label} • ${fish.weightKg} kg • ${fish.lengthCm} cm", style = MaterialTheme.typography.titleMedium, color = TextPrimaryLight)
            Text("${fish.biomeLabel} • ${fish.caughtTimeLabel}", style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onKeep, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Simpan di Tas")
                }
                Button(
                    onClick = onSell,
                    colors = ButtonDefaults.buttonColors(containerColor = SunlitAmber, contentColor = DeepLagoon),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Jual Rp ${formatRupiah(fish.sellValue)}")
                }
            }
        }
    }
}

@Composable
fun PhotoCardOverlay(info: ActiveModal.PhotoCard, onClose: () -> Unit) {
    BackHandler { onClose() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xD9041116)).padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(360.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(OceanSlate)
                .border(2.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                .padding(22.dp)
        ) {
            Icon(Icons.Rounded.CameraAlt, null, tint = SunlitAmber, modifier = Modifier.size(38.dp))
            Spacer(Modifier.height(8.dp))
            Text("Momen Fishing Life", style = MaterialTheme.typography.headlineSmall, color = TextPrimaryLight)
            Spacer(Modifier.height(6.dp))
            Text(info.locationName, style = MaterialTheme.typography.titleMedium, color = SeafoamMint)
            Text("${info.timeLabel} • ${info.weatherLabel}", style = MaterialTheme.typography.bodyMedium, color = TextSecondaryLight)
            Text("Koleksi ikan terkumpul: ${info.fishCount}/${GameCatalog.fishSpecies.size}", style = MaterialTheme.typography.labelMedium, color = SunlitAmber)
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = SeafoamMint, contentColor = DeepLagoon),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Kembali Jelajah", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun WardrobeModal(state: GameUiState, onBuyOrEquip: (Outfit) -> Unit, onClose: () -> Unit) {
    ModalFrame("Lemari Pakaian Rumah", state.cash, onClose) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GameCatalog.outfits, key = { it.id }) { o ->
                val owned = state.ownedOutfits.contains(o.id)
                val worn = state.equippedOutfitId == o.id
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DeepLagoon).padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(o.shirtColorRgb)))
                        Spacer(Modifier.width(10.dp))
                        Text(o.name, style = MaterialTheme.typography.titleMedium, color = TextPrimaryLight)
                    }
                    Button(
                        onClick = { onBuyOrEquip(o) },
                        enabled = !worn,
                        colors = ButtonDefaults.buttonColors(containerColor = if (owned) SeafoamMint else SunlitAmber, contentColor = DeepLagoon),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (worn) "Dipakai" else if (owned) "Ganti" else "Beli Rp ${formatRupiah(o.price)}")
                    }
                }
            }
        }
    }
}
