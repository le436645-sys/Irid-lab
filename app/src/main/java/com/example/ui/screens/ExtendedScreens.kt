package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AiModelPreference
import com.example.core.AppLang
import com.example.core.ModuleCapabilityStatus
import com.example.core.ProvenanceType
import com.example.core.rememberLabFeedback
import com.example.core.signOutUser
import com.example.core.tr
import com.example.data.ALL_CONFIGURED_MODELS
import com.example.data.AiErrorCategory
import com.example.data.BACKUP_MODEL_ID
import com.example.data.DiagnosticStepStatus
import com.example.data.ModelProbeResult
import com.example.data.PRIMARY_MODEL_ID
import com.example.domain.FormulaAnalysis
import com.example.domain.FormulaParser
import com.example.domain.FunctionalGroupMatch
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.GeminiDiagnosticsPanel
import com.example.ui.components.GlassCard
import com.example.ui.components.LoadingBanner
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabBorder
import com.example.ui.theme.LabCard
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabCyanContainer
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabRose
import com.example.ui.theme.LabSlate
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.MonoTextStyle
import com.example.ui.viewmodel.AsyncState
import com.example.ui.viewmodel.WorkstationViewModel

@Composable
fun SynthesisResearchScreen(vm: WorkstationViewModel, lang: AppLang) {
    val selectedCompound by vm.selectedCompound.collectAsStateWithLifecycle()
    val state by vm.synthesisState.collectAsStateWithLifecycle()
    var compoundName by remember(selectedCompound) {
        mutableStateOf(selectedCompound?.iupacName ?: "")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Nghiên cứu Tổng hợp (A–H)", "Synthesis Research (A–H)"),
                subtitle = tr(lang, "Kết hợp dữ liệu thật PubChem (phần A) + báo cáo cấu trúc JSON từ Gemini (B–H) kèm cảnh báo an toàn", "Combines verified PubChem data with structured Gemini research report"),
                status = ModuleCapabilityStatus.HYBRID_AI,
                lang = lang
            )
            GlassCard {
                selectedCompound?.let {
                    ProvenanceBadge(ProvenanceType.VERIFIED_DATABASE, lang)
                    Spacer(Modifier.height(4.dp))
                    Text("PubChem CID ${it.cid} • ${it.molecularFormula} (${it.molecularWeight} g/mol)", style = MonoTextStyle, color = LabEmerald)
                    Spacer(Modifier.height(6.dp))
                }
                OutlinedTextField(
                    value = compoundName,
                    onValueChange = { compoundName = it },
                    label = { Text(tr(lang, "Tên chất cần lập báo cáo 8 phần", "Compound to research")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (compoundName.isNotBlank()) {
                            vm.runSynthesisResearch(lang, compoundName, selectedCompound)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("synthesis_run_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr(lang, "Tạo báo cáo nghiên cứu A–H", "Generate A–H Report"), fontWeight = FontWeight.Bold)
                }
            }
        }

        when (val s = state) {
            AsyncState.Idle -> item {
                EmptyStateCard(
                    icon = Icons.Rounded.Science,
                    title = tr(lang, "Sẵn sàng lập báo cáo chuyên sâu", "Ready for Research Report"),
                    description = tr(lang, "Khuyến nghị tra cứu chất ở tab CSDL PubChem trước để gắn kèm dữ liệu xác thực vào phần A.", "Search a compound in Chemical Database first to anchor Section A with verified PubChem data.")
                )
            }
            AsyncState.Loading -> item { LoadingBanner(tr(lang, "Gemini đang tổng hợp báo cáo JSON 8 phần...", "Synthesizing 8-section report...")) }
            is AsyncState.Error -> item { ErrorStateCard(s.message, lang, onRetry = { vm.runSynthesisResearch(lang, compoundName, selectedCompound) }) }
            is AsyncState.Success -> {
                val r = s.data
                val sections = listOf(
                    "A. Nhận diện (Identification)" to r.identification,
                    "B. Tính chất vật lý" to r.physicalProperties,
                    "C. Tính chất hóa học & phản ứng" to r.chemicalProperties,
                    "D. Tài liệu khoa học (cần kiểm chứng DOI)" to r.literatureNotes,
                    "E. Thiết kế thí nghiệm an toàn" to r.experimentalDesign,
                    "F. Đặc trưng phổ (IR/UV/NMR/MS)" to r.characterization,
                    "G. Đánh giá độ tin cậy & sai số" to r.validation,
                    "H. An toàn GHS, PPE & xử lý chất thải" to r.safetyGhs
                )
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        ProvenanceBadge(ProvenanceType.AI_ASSISTED, lang)
                    }
                }
                sections.forEach { (hdr, body) ->
                    item {
                        GlassCard(borderColor = if (hdr.startsWith("H.")) LabAmber.copy(alpha = 0.6f) else com.example.ui.theme.LabBorder) {
                            Text(hdr, style = MaterialTheme.typography.titleSmall, color = if (hdr.startsWith("H.")) LabAmber else LabCyan)
                            Spacer(Modifier.height(4.dp))
                            Text(body.ifBlank { "Chưa có dữ liệu." }, style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MolecularLabScreen(vm: WorkstationViewModel, lang: AppLang) {
    var formula by remember { mutableStateOf("CuSO4·5H2O") }
    var smiles by remember { mutableStateOf("CC(=O)Oc1ccccc1C(=O)O") }
    var analysis by remember { mutableStateOf<FormulaAnalysis?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var groups by remember { mutableStateOf<List<FunctionalGroupMatch>>(emptyList()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Phòng Phân tử", "Molecular Laboratory"),
                subtitle = tr(lang, "Phân tích công thức IUPAC & nhận diện mẫu SMILES chạy thật • RDKit/Ketcher/3D chờ backend Python riêng", "Live IUPAC formula parser & basic SMILES scan; RDKit/Ketcher pending backend"),
                status = ModuleCapabilityStatus.PENDING_BACKEND,
                lang = lang
            )
        }
        item {
            GlassCard(borderColor = LabEmerald.copy(alpha = 0.5f)) {
                ProvenanceBadge(ProvenanceType.DETERMINISTIC_CALC, lang)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(formula, { formula = it }, label = { Text(tr(lang, "Công thức phân tử (vd: Ca(OH)2, CuSO4·5H2O)", "Formula (e.g., Ca(OH)2, CuSO4·5H2O)")) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("mol_formula_input"))
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        FormulaParser.parse(formula)
                            .onSuccess { analysis = it; errorMsg = null }
                            .onFailure { analysis = null; errorMsg = it.localizedMessage }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(tr(lang, "Tính khối lượng mol & % khối lượng", "Analyze Molecular Formula"), fontWeight = FontWeight.Bold)
                }
                errorMsg?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = LabRose)
                }
                analysis?.let { a ->
                    Spacer(Modifier.height(10.dp))
                    Text("M = %.3f g/mol (${a.totalAtoms} nguyên tử)".format(a.molecularWeight), style = MonoTextStyle, color = LabEmerald, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    a.compositions.forEach { el ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${el.symbol} × ${el.count} (A=${el.atomicWeight})", style = MonoTextStyle, color = LabTextPrimary)
                            Text("%.2f%%".format(el.massPercent), style = MonoTextStyle, color = LabCyan)
                        }
                    }
                }
            }
        }
        item {
            GlassCard {
                Text(tr(lang, "Quét nhóm chức cơ bản từ chuỗi SMILES", "Basic SMILES Functional Group Scan"), style = MaterialTheme.typography.titleSmall, color = LabTextPrimary)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(smiles, { smiles = it }, label = { Text("SMILES") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { groups = FormulaParser.detectBasicSmilesGroups(smiles) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(tr(lang, "Nhận diện nhanh nhóm chức", "Scan Patterns"))
                }
                groups.forEach { g ->
                    Spacer(Modifier.height(6.dp))
                    Text("• ${if (lang == AppLang.VI) g.groupNameVi else g.groupNameEn} [${g.patternHint}]", style = MaterialTheme.typography.bodySmall, color = LabCyan)
                    Text("  ${g.note}", style = MaterialTheme.typography.labelSmall, color = LabTextMuted)
                }
            }
        }
        item {
            GlassCard(borderColor = LabSlate.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Hub, contentDescription = null, tint = LabSlate)
                    Text(tr(lang, "Giới hạn kỹ thuật — Chờ Backend Python", "Pending Python Scientific Backend"), style = MaterialTheme.typography.titleSmall, color = LabSlate)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    tr(
                        lang,
                        "• RDKit (tính descriptor đầy đủ, conformer 3D, xuất SDF/MOL): Chưa chạy được trực tiếp trên Android.\n• Ketcher 2D Molecular Editor: Cần nhúng dịch vụ web độc lập.\n• ASE / ChemGraph / Tính toán lượng tử (DFT): Chưa kết nối server tính toán; ứng dụng tuyệt đối không tuyên bố có kết quả lượng tử giả.",
                        "• RDKit 3D conformers & full descriptors require a separate Python backend.\n• Ketcher 2D editor requires an independent web host.\n• ASE / ChemGraph / Quantum DFT calculations are not connected."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = LabTextSecondary
                )
            }
        }
    }
}

@Composable
fun AiSettingsScreen(vm: WorkstationViewModel, lang: AppLang) {
    val modelPref by vm.modelPreference.collectAsStateWithLifecycle()
    val testState by vm.aiTestState.collectAsStateWithLifecycle()
    val modelProbes by vm.modelProbesState.collectAsStateWithLifecycle()
    val probesRunning by vm.probesRunning.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Quản lý Model AI & Provider", "AI Model & Provider Settings"),
                subtitle = tr(lang, "Định tuyến nhanh 2 model qua Firebase AI Logic (bảo mật App Check)", "Fast 2-model routing via Firebase AI Logic (App Check)"),
                status = ModuleCapabilityStatus.IMPLEMENTED,
                lang = lang
            )
        }
        item {
            GlassCard(borderColor = LabEmerald.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Google Gemini (Fast Router)", style = MaterialTheme.typography.titleMedium, color = LabEmerald)
                    StatusBadge(ModuleCapabilityStatus.IMPLEMENTED, lang)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "• Chính (nhanh): $PRIMARY_MODEL_ID (Thinking.MINIMAL / LOW)\n• Dự phòng: $BACKUP_MODEL_ID (Thinking.LOW)",
                    style = MonoTextStyle,
                    color = LabTextPrimary
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    tr(lang, "Chọn chế độ model (lưu tự động):", "Select model routing mode (persisted):"),
                    style = MaterialTheme.typography.labelMedium,
                    color = LabCyan,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiModelPreference.entries.forEach { option ->
                        val selected = option == modelPref
                        Surface(
                            onClick = { vm.setModelPreference(option) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) LabCyanContainer else LabCard,
                            border = BorderStroke(1.dp, if (selected) LabCyan else LabBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("model_pref_${option.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { vm.setModelPreference(option) },
                                    colors = RadioButtonDefaults.colors(selectedColor = LabCyan, unselectedColor = LabTextMuted)
                                )
                                Column(modifier = Modifier.weight(1f).padding(top = 6.dp, end = 6.dp)) {
                                    Text(
                                        text = option.label(lang),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (selected) LabCyan else LabTextPrimary,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    Text(
                                        text = option.description(lang),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LabTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { vm.testAiConnection(lang) },
                    enabled = !probesRunning,
                    colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_gemini_connection_button")
                ) {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr(lang, "Kiểm tra model đang chọn", "Test Selected Model Live"), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                when (val t = testState) {
                    AsyncState.Idle -> {}
                    AsyncState.Loading -> LoadingBanner(tr(lang, "Đang gửi yêu cầu kiểm tra trực tiếp...", "Pinging selected model..."))
                    is AsyncState.Success -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = LabEmerald, modifier = Modifier.size(18.dp))
                        Text("OK: ${t.data}", style = MonoTextStyle, color = LabEmerald)
                    }
                    is AsyncState.Error -> ErrorStateCard(t.message, lang)
                }
            }
        }
        item {
            GlassCard(borderColor = LabAmber.copy(alpha = 0.45f)) {
                Text(
                    tr(lang, "Kiểm tra khả dụng thực tế từng model", "Live Availability Probe (2 Models)"),
                    style = MaterialTheme.typography.titleSmall,
                    color = LabTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    tr(
                        lang,
                        "Gọi trực tiếp từng model ID độc lập (không fallback) để biết chính xác model nào chạy được và lỗi kỹ thuật thực tế nếu bị chặn.",
                        "Calls each model ID directly with zero fallback to see exact availability and raw errors."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = LabTextMuted
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { vm.probeAllModels(lang) },
                    enabled = !probesRunning,
                    colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("probe_all_models_button")
                ) {
                    if (probesRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = LabBgDeep, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(tr(lang, "Đang kiểm tra 2 model…", "Probing 2 models…"), fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr(lang, "Kiểm tra cả 2 model", "Probe All 2 Models"), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ALL_CONFIGURED_MODELS.forEach { modelId ->
                        val probe = modelProbes[modelId] ?: ModelProbeResult(modelId = modelId)
                        val roleLabel = when (modelId) {
                            PRIMARY_MODEL_ID -> tr(lang, "CHÍNH (NHANH)", "PRIMARY (FAST)")
                            else -> tr(lang, "DỰ PHÒNG", "BACKUP")
                        }
                        val statusColor = when (probe.status) {
                            DiagnosticStepStatus.IDLE -> LabSlate
                            DiagnosticStepStatus.RUNNING -> LabCyan
                            DiagnosticStepStatus.PASSED -> LabEmerald
                            DiagnosticStepStatus.FAILED -> LabRose
                        }
                        val statusLabel = when (probe.status) {
                            DiagnosticStepStatus.IDLE -> tr(lang, "CHƯA CHẠY", "IDLE")
                            DiagnosticStepStatus.RUNNING -> tr(lang, "ĐANG GỌI…", "RUNNING…")
                            DiagnosticStepStatus.PASSED -> tr(lang, "KHẢ DỤNG", "OK")
                            DiagnosticStepStatus.FAILED -> tr(lang, "LỖI", "FAILED")
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = LabCard,
                            border = BorderStroke(1.dp, if (probe.status == DiagnosticStepStatus.IDLE) LabBorder else statusColor.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(modelId, style = MonoTextStyle, color = LabTextPrimary, fontWeight = FontWeight.Bold)
                                        Text(roleLabel, style = MaterialTheme.typography.labelSmall, color = LabTextMuted)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = statusColor.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (probe.status != DiagnosticStepStatus.IDLE) {
                                    val meta = buildList {
                                        probe.serverModelVersion?.takeIf { it.isNotBlank() }?.let { add("srv: $it") }
                                        probe.latencyMs?.let { add("${it} ms") }
                                        probe.finishReason?.let { add(it) }
                                        if (probe.errorCategory != AiErrorCategory.NONE) add(probe.errorCategory.label(lang))
                                    }
                                    if (meta.isNotEmpty()) {
                                        Text(meta.joinToString(" · "), style = MonoTextStyle, color = LabCyan)
                                    }
                                    if (probe.summary.isNotBlank()) {
                                        Text(
                                            probe.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (probe.status == DiagnosticStepStatus.FAILED) LabRose else LabTextSecondary
                                        )
                                    }
                                    if (!probe.rawErrorDetail.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = LabBgDeep,
                                            border = BorderStroke(1.dp, LabRose.copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                probe.rawErrorDetail,
                                                style = MonoTextStyle,
                                                color = LabRose,
                                                modifier = Modifier.padding(6.dp)
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { vm.probeSingleModel(lang, modelId) },
                                    enabled = !probesRunning,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("probe_model_$modelId")
                                ) {
                                    Text(tr(lang, "Thử riêng $modelId", "Probe $modelId"), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            GlassCard(borderColor = LabCyan.copy(alpha = 0.35f)) {
                GeminiDiagnosticsPanel(vm = vm, lang = lang)
            }
        }
        item {
            val external = listOf(
                "OpenAI" to tr(lang, "Chờ backend proxy bảo vệ API key (không lưu ở APK).", "Requires server proxy to protect API key."),
                "Anthropic Claude" to tr(lang, "Chờ backend proxy bảo vệ API key.", "Requires server proxy."),
                "OpenRouter" to tr(lang, "Chờ backend proxy bảo vệ API key.", "Requires server proxy."),
                "Local Model (Ollama/vLLM)" to tr(lang, "Chờ địa chỉ server nội bộ HTTPS.", "Requires self-hosted HTTPS endpoint.")
            )
            GlassCard {
                Text(tr(lang, "Các Provider mở rộng (Kiến trúc Router)", "Extended Providers (Model Router)"), style = MaterialTheme.typography.titleSmall, color = LabTextPrimary)
                Spacer(Modifier.height(8.dp))
                external.forEach { (name, reason) ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.bodyMedium, color = LabSlate)
                            Text(reason, style = MaterialTheme.typography.bodySmall, color = LabTextMuted)
                        }
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = LabSlate, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun AppSettingsScreen(
    vm: WorkstationViewModel,
    userEmail: String,
    userDisplayName: String,
    lang: AppLang,
    isOnline: Boolean,
    onToggleLang: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val soundEnabled by vm.soundEffectsEnabled.collectAsStateWithLifecycle()
    val labFeedback = rememberLabFeedback()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Cài đặt Ứng dụng", "Application Settings"),
                subtitle = tr(lang, "Ngôn ngữ, âm thanh phản hồi, tài khoản Google & độ tin cậy khoa học", "Language, tap sound effects, Google session & scientific reliability"),
                status = ModuleCapabilityStatus.IMPLEMENTED,
                lang = lang
            )
        }
        item {
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = LabCyan)
                        Text(tr(lang, "Ngôn ngữ giao diện & AI", "Interface & AI Language"), style = MaterialTheme.typography.titleSmall, color = LabTextPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            labFeedback.tap()
                            onToggleLang()
                        },
                        modifier = Modifier.testTag("settings_lang_toggle")
                    ) {
                        Text(if (lang == AppLang.VI) "Tiếng Việt" else "English")
                    }
                }
            }
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = LabCyan)
                        Column {
                            Text(
                                tr(lang, "Âm thanh phản hồi khi bấm", "Tap & Chat Sound Effects"),
                                style = MaterialTheme.typography.titleSmall,
                                color = LabTextPrimary
                            )
                            Text(
                                tr(lang, "Âm dịu nhẹ khi chạm nút, gửi và nhận AI", "Gentle feedback tones on taps, send, and AI replies"),
                                style = MaterialTheme.typography.bodySmall,
                                color = LabTextMuted
                            )
                        }
                    }
                    Switch(
                        checked = soundEnabled,
                        onCheckedChange = { checked ->
                            vm.setSoundEffectsEnabled(checked)
                            if (checked) labFeedback.tap()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = LabBgDeep,
                            checkedTrackColor = LabCyan,
                            uncheckedThumbColor = LabSlate,
                            uncheckedTrackColor = LabCard
                        ),
                        modifier = Modifier.testTag("settings_sound_toggle")
                    )
                }
            }
        }
        item {
            GlassCard {
                Text(tr(lang, "Tài khoản đang đăng nhập", "Signed-in Account"), style = MaterialTheme.typography.titleSmall, color = LabCyan)
                Spacer(Modifier.height(6.dp))
                Text(userDisplayName, style = MaterialTheme.typography.bodyLarge, color = LabTextPrimary)
                Text(userEmail, style = MonoTextStyle, color = LabTextSecondary)
                Text("UID: ${vm.userId}", style = MaterialTheme.typography.labelSmall, color = LabTextMuted)
                Text("${tr(lang, "Trạng thái mạng", "Network")}: ${if (isOnline) "Online" else "Offline"}", style = MaterialTheme.typography.labelSmall, color = if (isOnline) LabEmerald else LabAmber)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        signOutUser(credentialManager, scope) { onSignedOut() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LabRose.copy(alpha = 0.2f), contentColor = LabRose),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr(lang, "Đăng xuất Google", "Sign Out"))
                }
            }
        }
        item {
            GlassCard {
                Text(tr(lang, "Hiến chương Độ tin cậy Khoa học", "Scientific Reliability Charter"), style = MaterialTheme.typography.titleSmall, color = LabCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    tr(
                        lang,
                        "• Mọi kết quả phân biệt rõ 6 nguồn: CSDL xác thực, Tài liệu công bố, Tính toán xác định, Mô phỏng lý thuyết, Gợi ý AI, Quan sát thực nghiệm.\n• Không tự tạo số liệu, CAS, DOI hay phổ giả.\n• Tuân thủ an toàn hóa chất và không hướng dẫn chế tạo chất nguy hiểm.",
                        "• Explicit 6-level provenance tags across all modules.\n• Zero fabricated CAS, DOI, spectra, or lab data.\n• Strict safety-first guidance aligned with GHS."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = LabTextSecondary
                )
            }
        }
    }
}
