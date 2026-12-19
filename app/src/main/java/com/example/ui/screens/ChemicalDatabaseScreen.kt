package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.AppLang
import com.example.core.ModuleCapabilityStatus
import com.example.core.ProvenanceType
import com.example.core.tr
import com.example.data.ChemicalItem
import com.example.data.PubChemSearchType
import com.example.data.VerifiedCompound
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LoadingBanner
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabBorder
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.MonoTextStyle
import com.example.ui.viewmodel.AsyncState
import com.example.ui.viewmodel.WorkstationViewModel

@Composable
fun ChemicalDatabaseScreen(
    vm: WorkstationViewModel,
    lang: AppLang,
    onOpenSynthesis: () -> Unit
) {
    val searchState by vm.chemSearchState.collectAsStateWithLifecycle()
    val selected by vm.selectedCompound.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("aspirin") }
    var searchType by remember { mutableStateOf(PubChemSearchType.NAME) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "CSDL Hóa chất (PubChem)", "Chemical Database (PubChem)"),
                subtitle = tr(
                    lang,
                    "Tra cứu trực tiếp PubChem PUG REST API • Hiển thị CID, nguồn và dấu thời gian truy xuất",
                    "Live PubChem PUG REST lookup with CID, source URL, and retrieval timestamp"
                ),
                status = ModuleCapabilityStatus.IMPLEMENTED,
                lang = lang
            )
        }

        item {
            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PubChemSearchType.entries.forEach { t ->
                        FilterChip(
                            selected = searchType == t,
                            onClick = { searchType = t },
                            label = { Text(if (lang == AppLang.VI) t.labelVi else t.labelEn) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(tr(lang, "Ví dụ: aspirin, caffeine, C6H6, 2244", "e.g., aspirin, caffeine, C6H6, 2244")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pubchem_query_input")
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { vm.searchPubChem(query, searchType) },
                    colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pubchem_search_button")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr(lang, "Tra cứu PubChem thật", "Search Live PubChem"), fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            GlassCard {
                Text(
                    text = tr(lang, "Tích hợp nguồn bổ sung:", "Additional Databases:"),
                    style = MaterialTheme.typography.titleSmall,
                    color = LabTextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "• PubChem PUG REST: Đang hoạt động thật.\n• NIST Chemistry WebBook / Crossref / PubMed: Chờ tích hợp API riêng (không bịa dữ liệu khi chưa kết nối).",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabTextSecondary
                )
            }
        }

        when (val s = searchState) {
            AsyncState.Idle -> item {
                EmptyStateCard(
                    icon = Icons.Rounded.Search,
                    title = tr(lang, "Nhập tên chất để tra cứu", "Enter a compound to search"),
                    description = tr(
                        lang,
                        "Mọi thông số hiển thị đều truy xuất thật từ NCBI PubChem, không dùng dữ liệu giả lập.",
                        "All displayed molecular properties come directly from NCBI PubChem."
                    )
                )
            }
            AsyncState.Loading -> item {
                LoadingBanner(tr(lang, "Đang truy vấn PubChem PUG REST...", "Querying PubChem PUG REST..."))
            }
            is AsyncState.Error -> item {
                ErrorStateCard(message = s.message, lang = lang, onRetry = { vm.searchPubChem(query, searchType) })
            }
            is AsyncState.Success -> {
                selected?.let { c ->
                    item {
                        CompoundDetailCard(
                            c = c,
                            lang = lang,
                            onSaveInventory = {
                                vm.addChemical(
                                    ChemicalItem(
                                        name = c.iupacName.take(120),
                                        formula = c.molecularFormula,
                                        molecularWeight = c.molecularWeight,
                                        quantity = 100.0,
                                        unit = "g",
                                        ghsCategory = "Cần kiểm tra SDS",
                                        incompatibilityGroup = "NEUTRAL",
                                        sdsNote = "Nguồn: ${c.sourceUrl} (CID ${c.cid})"
                                    )
                                )
                            },
                            onOpenSynthesis = onOpenSynthesis
                        )
                    }
                }
                if (s.data.size > 1) {
                    item {
                        Text(tr(lang, "Các kết quả liên quan (${s.data.size}):", "Related matches (${s.data.size}):"), style = MaterialTheme.typography.titleSmall, color = LabCyan)
                    }
                    items(s.data, key = { it.cid }) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected?.cid == item.cid) LabCyan.copy(alpha = 0.14f) else LabBgDeep,
                            border = BorderStroke(1.dp, if (selected?.cid == item.cid) LabCyan else LabBorder),
                            modifier = Modifier.fillMaxWidth().clickable { vm.selectCompound(item) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.iupacName, style = MaterialTheme.typography.bodyMedium, color = LabTextPrimary, maxLines = 1)
                                    Text("CID ${item.cid} • ${item.molecularFormula}", style = MonoTextStyle, color = LabTextSecondary)
                                }
                                Text("%.2f".format(item.molecularWeight), style = MonoTextStyle, color = LabCyan)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompoundDetailCard(
    c: VerifiedCompound,
    lang: AppLang,
    onSaveInventory: () -> Unit,
    onOpenSynthesis: () -> Unit
) {
    GlassCard(borderColor = LabEmerald.copy(alpha = 0.5f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProvenanceBadge(ProvenanceType.VERIFIED_DATABASE, lang)
            Text(
                text = if (c.fromCache) tr(lang, "Bản đệm ngoại tuyến", "Cached Offline") else tr(lang, "Trực tuyến", "Online"),
                style = MaterialTheme.typography.labelSmall,
                color = if (c.fromCache) LabAmber else LabEmerald
            )
        }
        Spacer(Modifier.height(10.dp))
        AsyncImage(
            model = c.imageUrl2D,
            contentDescription = "2D structure of ${c.molecularFormula}",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .padding(8.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(c.iupacName, style = MaterialTheme.typography.titleMedium, color = LabTextPrimary)
        Spacer(Modifier.height(6.dp))
        PropLine("PubChem CID", c.cid.toString())
        PropLine(tr(lang, "Công thức", "Formula"), c.molecularFormula)
        PropLine(tr(lang, "Khối lượng phân tử", "Molecular Weight"), "%.3f g/mol".format(c.molecularWeight))
        c.xLogP?.let { PropLine("XLogP", it.toString()) }
        c.tpsa?.let { PropLine("TPSA", "$it Å²") }
        c.hBondDonors?.let { PropLine("H-Bond Donors", it.toString()) }
        c.hBondAcceptors?.let { PropLine("H-Bond Acceptors", it.toString()) }
        PropLine("SMILES", c.smiles.ifBlank { "—" })
        PropLine("InChIKey", c.inchiKey.ifBlank { "—" })
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${tr(lang, "Nguồn", "Source")}: ${c.sourceUrl}\n${tr(lang, "Truy xuất", "Retrieved")}: ${c.retrievedAt}",
            style = MaterialTheme.typography.labelSmall,
            color = LabTextMuted
        )
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onSaveInventory,
                modifier = Modifier.weight(1f).height(48.dp).testTag("save_pubchem_to_inventory")
            ) {
                Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(tr(lang, "Lưu kho", "Save"), maxLines = 1)
            }
            Button(
                onClick = onOpenSynthesis,
                colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                modifier = Modifier.weight(1f).height(48.dp).testTag("open_synthesis_from_pubchem")
            ) {
                Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(tr(lang, "Báo cáo A–H", "Report A–H"), maxLines = 1)
            }
        }
    }
}

@Composable
private fun PropLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = LabTextSecondary)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MonoTextStyle, color = LabTextPrimary, modifier = Modifier.weight(1f))
    }
}
