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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Phishing
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.CaughtFish
import com.example.data.model.GameCatalog
import com.example.data.model.GearCategory
import com.example.ui.GameUiState
import com.example.ui.formatRupiah
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.DeepLagoon
import com.example.ui.theme.EmeraldCatch
import com.example.ui.theme.GlassDarkBorder
import com.example.ui.theme.OceanSlate
import com.example.ui.theme.SeafoamMint
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.TextPrimaryLight
import com.example.ui.theme.TextSecondaryLight

@Composable
fun InventoryModal(
    state: GameUiState,
    missingRequired: List<String>,
    onEquipGear: (String) -> Unit,
    onSellFish: (CaughtFish) -> Unit,
    onSellAll: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    var tab by remember { mutableIntStateOf(0) } // 0=Perlengkapan, 1=Tas Ikan, 2=Koleksi

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD905141A))
            .safeDrawingPadding()
            .padding(20.dp),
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Tas & Perlengkapan", style = MaterialTheme.typography.headlineSmall, color = TextPrimaryLight)
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Alat Pancing") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Tas Ikan (${state.fishBag.size})") })
                    FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Koleksi (${state.fishCollection.size}/${GameCatalog.fishSpecies.size})") })
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_inventory_button")) {
                    Icon(Icons.Rounded.Close, "Tutup", tint = TextPrimaryLight)
                }
            }

            if (missingRequired.isNotEmpty() && tab == 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CoralAlert.copy(alpha = 0.22f))
                        .border(1.dp, CoralAlert, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Belum siap memancing! Kurang: ${missingRequired.joinToString(", ")}. Ambil di Rak Alat Pancing Garasi atau beli di Toko Pancing.",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimaryLight
                    )
                }
            } else if (tab == 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(EmeraldCatch.copy(alpha = 0.18f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldCatch, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Perlengkapan wajib lengkap — kamu siap memancing di sungai, danau, pantai & laut!", style = MaterialTheme.typography.labelMedium, color = EmeraldCatch)
                }
            }

            Spacer(Modifier.height(6.dp))
            when (tab) {
                0 -> {
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Equipped summary slots
                        LazyColumn(modifier = Modifier.weight(0.95f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(GearCategory.entries) { cat ->
                                val eqId = state.equippedGear[cat]
                                val spec = eqId?.let { GameCatalog.gearById(it) }
                                val entry = eqId?.let { id -> state.inventory.find { it.itemId == id } }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(DeepLagoon)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (cat.requiredForFishing) "${cat.label} *" else cat.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (spec != null) SeafoamMint else CoralAlert
                                        )
                                        Text(spec?.name ?: "Belum terpasang", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = TextPrimaryLight)
                                    }
                                    if (spec != null && entry != null) {
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(if (cat == GearCategory.BAIT) "x${entry.quantity}" else "${(entry.durability * 100 / spec.maxDurability)}%", style = MaterialTheme.typography.labelSmall, color = SunlitAmber)
                                            if (cat != GearCategory.BAIT) {
                                                LinearProgressIndicator(
                                                    progress = { (entry.durability.toFloat() / spec.maxDurability).coerceIn(0f, 1f) },
                                                    color = SeafoamMint,
                                                    trackColor = Color(0x33FFFFFF),
                                                    modifier = Modifier.width(48.dp).height(4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Owned inventory items list
                        LazyColumn(modifier = Modifier.weight(1.25f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (state.inventory.isEmpty()) {
                                item {
                                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            "Inventori masih kosong.\nKeluar dari kamar tidur menuju Garasi, lalu tekan \"Ambil Alat Pancing\" di Rak Perlengkapan.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondaryLight
                                        )
                                    }
                                }
                            }
                            items(state.inventory, key = { it.itemId }) { entry ->
                                val spec = GameCatalog.gearById(entry.itemId) ?: return@items
                                val equipped = state.equippedGear[spec.category] == spec.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (equipped) Color(0xFF174A5A) else DeepLagoon)
                                        .border(1.dp, if (equipped) SeafoamMint else Color.Transparent, RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${spec.name} (${spec.quality})", style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = TextPrimaryLight)
                                        Text("${spec.category.label} • x${entry.quantity} • ${spec.description}", style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight, maxLines = 1)
                                    }
                                    Button(
                                        onClick = { onEquipGear(spec.id) },
                                        enabled = !equipped,
                                        colors = ButtonDefaults.buttonColors(containerColor = SeafoamMint, contentColor = DeepLagoon),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(if (equipped) "Dipakai" else "Pakai", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (state.fishBag.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Belum ada ikan di tas. Pergilah ke sungai, danau, pantai, atau pelabuhan!", color = TextSecondaryLight)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.fishBag, key = { it.uid }) { fish ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(DeepLagoon)
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.Phishing, null, tint = fish.rarity.color, modifier = Modifier.size(26.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text("${fish.name} • ${fish.rarity.label}", style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = fish.rarity.color)
                                            Text("${fish.weightKg} kg • ${fish.lengthCm} cm • ${fish.biomeLabel}", style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight)
                                        }
                                    }
                                    Button(
                                        onClick = { onSellFish(fish) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SunlitAmber, contentColor = DeepLagoon),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Jual Rp ${formatRupiah(fish.sellValue)}")
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = onSellAll,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldCatch, contentColor = DeepLagoon),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("JUAL SEMUA (${state.fishBag.size} IKAN) — Rp ${formatRupiah(state.fishBag.sumOf { it.sellValue })}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                2 -> {
                    val caughtIds = state.fishCollection.map { it.speciesId }.toSet()
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GameCatalog.fishSpecies, key = { it.id }) { sp ->
                            val found = caughtIds.contains(sp.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (found) Color(0xFF154352) else DeepLagoon)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (found) "${sp.name} (${sp.rarity.label})" else "??? (${sp.rarity.label})",
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                        color = if (found) sp.rarity.color else TextSecondaryLight
                                    )
                                    Text(
                                        text = "Habitat: ${sp.biomes.joinToString { it.label }} • Waktu: ${sp.preferredTimes.joinToString { it.label }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondaryLight
                                    )
                                }
                                Text(if (found) "TERKOLEKSI" else "BELUM", style = MaterialTheme.typography.labelSmall, color = if (found) EmeraldCatch else TextSecondaryLight)
                            }
                        }
                    }
                }
            }
        }
    }
}
