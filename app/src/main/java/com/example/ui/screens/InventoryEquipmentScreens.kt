package com.example.ui.screens

import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLang
import com.example.core.ModuleCapabilityStatus
import com.example.core.ProvenanceType
import com.example.core.tr
import com.example.data.ChemicalItem
import com.example.data.EquipmentStatus
import com.example.data.LabEquipment
import com.example.domain.IncompatGroup
import com.example.domain.IncompatibilityChecker
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LoadingBanner
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabRose
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.MonoTextStyle
import com.example.ui.viewmodel.AsyncState
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.WorkstationViewModel

@Composable
fun InventoryScreen(vm: WorkstationViewModel, lang: AppLang) {
    val state by vm.chemicalsState.collectAsStateWithLifecycle()
    var showForm by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var name by remember { mutableStateOf("") }
    var formula by remember { mutableStateOf("") }
    var cas by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("100") }
    var unit by remember { mutableStateOf("g") }
    var location by remember { mutableStateOf("") }
    var expiry by remember { mutableStateOf("") }
    var ghs by remember { mutableStateOf("Không nguy hại") }
    var incompat by remember { mutableStateOf(IncompatGroup.NEUTRAL) }

    val items = (state as? DataUiState.Success)?.data.orEmpty()
    val filtered = items.filter {
        searchQuery.isBlank() || it.name.contains(searchQuery, true) ||
            it.formula.contains(searchQuery, true) || it.casNumber.contains(searchQuery, true)
    }
    val warnings = IncompatibilityChecker.scan(items)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Kho Hóa chất", "Chemical Inventory"),
                subtitle = tr(lang, "Lưu trữ Firestore cô lập theo UID • Tự động cảnh báo tương kỵ nhóm GHS", "Firestore-synced inventory with automatic GHS incompatibility alerts"),
                status = ModuleCapabilityStatus.IMPLEMENTED,
                lang = lang
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(tr(lang, "Tìm tên, công thức, CAS...", "Search name, formula, CAS...")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { showForm = !showForm },
                    colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                    modifier = Modifier.height(54.dp).testTag("inventory_toggle_form")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add")
                }
            }
        }

        if (showForm) {
            item {
                GlassCard(borderColor = LabCyan.copy(alpha = 0.5f)) {
                    Text(tr(lang, "Thêm hóa chất mới", "Add Chemical"), style = MaterialTheme.typography.titleSmall, color = LabCyan)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(name, { name = it }, label = { Text(tr(lang, "Tên hóa chất *", "Chemical name *")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(formula, { formula = it }, label = { Text(tr(lang, "Công thức *", "Formula *")) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(cas, { cas = it }, label = { Text("CAS") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(qty, { qty = it }, label = { Text(tr(lang, "Số lượng", "Qty")) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(unit, { unit = it }, label = { Text(tr(lang, "Đơn vị", "Unit")) }, singleLine = true, modifier = Modifier.weight(0.7f))
                        OutlinedTextField(location, { location = it }, label = { Text(tr(lang, "Tủ/Kệ", "Location")) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(expiry, { expiry = it }, label = { Text(tr(lang, "Hạn dùng", "Expiry")) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(ghs, { ghs = it }, label = { Text("GHS") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(tr(lang, "Nhóm tương kỵ lưu trữ:", "Incompatibility Group:"), style = MaterialTheme.typography.labelSmall, color = LabTextSecondary)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IncompatGroup.entries.forEach { g ->
                            FilterChip(
                                selected = incompat == g,
                                onClick = { incompat = g },
                                label = { Text(if (lang == AppLang.VI) g.labelVi else g.labelEn) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            vm.addChemical(
                                ChemicalItem(
                                    name = name,
                                    formula = formula,
                                    casNumber = cas,
                                    quantity = qty.toDoubleOrNull() ?: 0.0,
                                    unit = unit.ifBlank { "g" },
                                    location = location,
                                    expirationDate = expiry,
                                    ghsCategory = ghs.ifBlank { "Chưa phân loại" },
                                    incompatibilityGroup = incompat.name
                                )
                            ) {
                                name = ""; formula = ""; cas = ""; showForm = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inventory_save_button")
                    ) {
                        Text(tr(lang, "Lưu vào Kho Firestore", "Save to Firestore"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (warnings.isNotEmpty()) {
            item {
                GlassCard(borderColor = LabRose.copy(alpha = 0.6f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = LabRose)
                        Text(tr(lang, "Cảnh báo tương kỵ (${warnings.size})", "Incompatibility Warnings (${warnings.size})"), style = MaterialTheme.typography.titleSmall, color = LabRose)
                    }
                    warnings.forEach { w ->
                        Spacer(Modifier.height(4.dp))
                        Text("• ${w.chemicalA} ↔ ${w.chemicalB}: ${if (lang == AppLang.VI) w.reasonVi else w.reasonEn}", style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
                    }
                }
            }
        }

        when (state) {
            DataUiState.Loading -> item { LoadingBanner(tr(lang, "Đang đồng bộ kho hóa chất...", "Loading inventory...")) }
            is DataUiState.Error -> item { ErrorStateCard((state as DataUiState.Error).message, lang) }
            is DataUiState.Success -> {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Inventory2,
                            title = tr(lang, "Kho hóa chất đang trống", "Inventory is empty"),
                            description = tr(lang, "Nhấn nút + để thêm hóa chất thật hoặc lưu trực tiếp từ trang tra cứu PubChem.", "Tap + to add a chemical or save from PubChem lookup.")
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { chem ->
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(chem.name, style = MaterialTheme.typography.titleSmall, color = LabTextPrimary)
                                    Text("${chem.formula} • ${chem.quantity} ${chem.unit}", style = MonoTextStyle, color = LabCyan)
                                    if (chem.casNumber.isNotBlank()) Text("CAS: ${chem.casNumber}", style = MaterialTheme.typography.labelSmall, color = LabTextMuted)
                                    Text("GHS: ${chem.ghsCategory} • ${chem.location.ifBlank { "—" }} • HSD: ${chem.expirationDate.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall, color = LabTextSecondary)
                                }
                                IconButton(onClick = { vm.deleteDoc("chemicals", chem.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = LabRose)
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
fun EquipmentScreen(vm: WorkstationViewModel, lang: AppLang) {
    val context = LocalContext.current
    val state by vm.equipmentState.collectAsStateWithLifecycle()
    val aiState by vm.quickAiState.collectAsStateWithLifecycle()
    var showForm by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Thiết bị đo") }
    var principle by remember { mutableStateOf("") }
    var purpose by remember { mutableStateOf("") }
    var maintenance by remember { mutableStateOf("") }
    var nextCal by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                vm.runQuickAiAnalysis(
                    lang,
                    "Nhận diện thiết bị/dụng cụ phòng thí nghiệm trong ảnh (nêu rõ khả năng nhầm lẫn), giải thích nguyên lý hoạt động, mục đích sử dụng và lưu ý bảo quản/hiệu chuẩn an toàn. Gắn nhãn [Dự đoán/Gợi ý AI].",
                    bmp
                )
            } catch (e: Exception) {
                vm.showFeedback("Lỗi đọc ảnh: ${e.localizedMessage}", isError = true)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Thiết bị Phòng Lab", "Laboratory Equipment"),
                subtitle = tr(lang, "Hồ sơ thiết bị, lịch hiệu chuẩn Firestore & nhận diện ảnh qua Gemini", "Equipment records, calibration schedule & AI visual ID"),
                status = ModuleCapabilityStatus.IMPLEMENTED,
                lang = lang
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr(lang, "Nhận diện ảnh (AI)", "Identify (AI)"))
                }
                Button(
                    onClick = { showForm = !showForm },
                    colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(tr(lang, "Thêm", "Add"))
                }
            }
        }

        when (val ai = aiState) {
            AsyncState.Loading -> item { LoadingBanner(tr(lang, "AI đang phân tích thiết bị...", "Identifying equipment...")) }
            is AsyncState.Error -> item { ErrorStateCard(ai.message, lang) }
            is AsyncState.Success -> item {
                GlassCard(borderColor = LabCyan.copy(alpha = 0.5f)) {
                    ProvenanceBadge(ProvenanceType.AI_ASSISTED, lang)
                    Spacer(Modifier.height(6.dp))
                    Text(ai.data, style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
                }
            }
            AsyncState.Idle -> {}
        }

        if (showForm) {
            item {
                GlassCard {
                    OutlinedTextField(name, { name = it }, label = { Text(tr(lang, "Tên thiết bị *", "Name *")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(category, { category = it }, label = { Text(tr(lang, "Phân loại", "Category")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(principle, { principle = it }, label = { Text(tr(lang, "Nguyên lý hoạt động", "Principle")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(purpose, { purpose = it }, label = { Text(tr(lang, "Mục đích sử dụng", "Purpose")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(nextCal, { nextCal = it }, label = { Text(tr(lang, "Hạn hiệu chuẩn", "Next Calibration")) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(maintenance, { maintenance = it }, label = { Text(tr(lang, "Bảo trì", "Maintenance")) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            vm.addEquipment(LabEquipment(name = name, category = category, principle = principle, purpose = purpose, maintenanceNote = maintenance, nextCalibrationDate = nextCal)) {
                                name = ""; showForm = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(tr(lang, "Lưu thiết bị", "Save Equipment"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        when (state) {
            DataUiState.Loading -> item { LoadingBanner(tr(lang, "Đang tải thiết bị...", "Loading equipment...")) }
            is DataUiState.Error -> item { ErrorStateCard((state as DataUiState.Error).message, lang) }
            is DataUiState.Success -> {
                val list = (state as DataUiState.Success).data
                if (list.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Rounded.PrecisionManufacturing, tr(lang, "Chưa có thiết bị nào", "No equipment added"), tr(lang, "Thêm máy đo pH, cân phân tích, máy quang phổ... để theo dõi bảo trì.", "Add balances, pH meters, or spectrometers to track calibration."))
                    }
                } else {
                    items(list, key = { it.id }) { eq ->
                        val st = EquipmentStatus.fromRaw(eq.status)
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(eq.name, style = MaterialTheme.typography.titleSmall, color = LabTextPrimary)
                                    Text("${eq.category} • ${if (lang == AppLang.VI) st.labelVi else st.labelEn}", style = MaterialTheme.typography.labelSmall, color = if (st == EquipmentStatus.ACTIVE) LabEmerald else LabAmber)
                                    if (eq.nextCalibrationDate.isNotBlank()) Text("${tr(lang, "Hiệu chuẩn kế tiếp", "Next Cal")}: ${eq.nextCalibrationDate}", style = MaterialTheme.typography.bodySmall, color = LabTextSecondary)
                                    if (eq.principle.isNotBlank()) Text(eq.principle, style = MaterialTheme.typography.bodySmall, color = LabTextMuted)
                                }
                                IconButton(onClick = { vm.deleteDoc("equipment", eq.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = LabRose)
                                }
                            }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                EquipmentStatus.entries.forEach { s ->
                                    FilterChip(
                                        selected = st == s,
                                        onClick = { vm.updateEquipmentStatus(eq.id, s) },
                                        label = { Text(if (lang == AppLang.VI) s.labelVi else s.labelEn) }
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
