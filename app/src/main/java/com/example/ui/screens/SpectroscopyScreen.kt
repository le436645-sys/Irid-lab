package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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
import com.example.domain.SpectraAnalyzer
import com.example.domain.SpectrumAnalysisResult
import com.example.domain.SpectrumKind
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LoadingBanner
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.SpectrumCanvasChart
import com.example.ui.components.readBoundedText
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.MonoTextStyle
import com.example.ui.viewmodel.AsyncState
import com.example.ui.viewmodel.WorkstationViewModel

@Composable
fun SpectroscopyScreen(
    vm: WorkstationViewModel,
    lang: AppLang
) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(SpectrumKind.FTIR) }
    var rawText by remember { mutableStateOf("") }
    var invertX by remember { mutableStateOf(true) }
    var applyBaseline by remember { mutableStateOf(false) }
    var prominence by remember { mutableDoubleStateOf(0.20) }
    var parseError by remember { mutableStateOf<String?>(null) }
    var analysis by remember { mutableStateOf<SpectrumAnalysisResult?>(null) }
    var pickedImage by remember { mutableStateOf<Bitmap?>(null) }

    val aiState by vm.quickAiState.collectAsStateWithLifecycle()

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val txt = readBoundedText(context, uri, 40_000)
                if (!txt.isNullOrBlank()) {
                    rawText = txt
                    parseError = null
                }
            } catch (e: Exception) {
                parseError = "Không đọc được tệp: ${e.localizedMessage}"
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                pickedImage = bmp
                vm.runQuickAiAnalysis(
                    lang = lang,
                    prompt = "Hãy hỗ trợ đọc ảnh phổ ${kind.labelVi} này. Liệt kê các đỉnh rõ nhất (ước lượng), vùng nhóm chức có thể tương ứng và LUÔN nhấn mạnh độ không chắc chắn — KHÔNG khẳng định danh tính toàn bộ hợp chất từ ảnh phổ.",
                    image = bmp
                )
            } catch (e: Exception) {
                vm.showFeedback("Lỗi đọc ảnh phổ: ${e.localizedMessage}", isError = true)
            }
        }
    }

    fun runAnalysis(input: String = rawText) {
        val parsed = SpectraAnalyzer.parseXY(input)
        parsed.onSuccess { pts ->
            analysis = SpectraAnalyzer.analyze(pts, kind, applyBaseline, prominence)
            parseError = null
        }.onFailure {
            analysis = null
            parseError = it.localizedMessage
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Phân tích Phổ", "Spectroscopy Analysis"),
                subtitle = tr(
                    lang,
                    "Đọc CSV/TXT (x, y), hiệu chỉnh nền, phát hiện đỉnh tự động • Giới hạn: chưa đọc tệp nhị phân .raw/.fid/.jdx phức tạp",
                    "Parses CSV/TXT XY spectra, baseline correction, peak detection (no proprietary .raw/.fid binary files)"
                ),
                status = ModuleCapabilityStatus.HYBRID_AI,
                lang = lang
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpectrumKind.entries.forEach { k ->
                    FilterChip(
                        selected = kind == k,
                        onClick = {
                            kind = k
                            invertX = k.invertXDefault
                        },
                        label = { Text(if (lang == AppLang.VI) k.labelVi else k.labelEn) }
                    )
                }
            }
        }

        item {
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("text/csv", "text/plain", "text/*")) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("spectra_pick_csv")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV/TXT", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("spectra_pick_image")
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr(lang, "Ảnh phổ (AI)", "Image (AI)"), maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text(tr(lang, "Dán cặp số liệu x, y (mỗi dòng 1 điểm)", "Paste XY pairs (one per line)")) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("spectra_xy_input")
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr(lang, "Đảo trục X (IR/NMR)", "Invert X Axis"), style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
                    Switch(checked = invertX, onCheckedChange = { invertX = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr(lang, "Khử nền tuyến tính", "Linear Baseline Correction"), style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
                    Switch(checked = applyBaseline, onCheckedChange = { applyBaseline = it })
                }
                Text(
                    tr(lang, "Ngưỡng phát hiện đỉnh: ${(prominence * 100).toInt()}%", "Peak threshold: ${(prominence * 100).toInt()}%"),
                    style = MaterialTheme.typography.labelSmall,
                    color = LabCyan
                )
                Slider(
                    value = prominence.toFloat(),
                    onValueChange = { prominence = it.toDouble() },
                    valueRange = 0.05f..0.75f
                )
                Button(
                    onClick = { runAnalysis() },
                    colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("spectra_analyze_button")
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr(lang, "Vẽ phổ & Phát hiện đỉnh", "Plot & Detect Peaks"), fontWeight = FontWeight.Bold)
                }
            }
        }

        parseError?.let { item { ErrorStateCard(it, lang) } }

        val res = analysis
        if (res == null && aiState is AsyncState.Idle) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.GraphicEq,
                    title = tr(lang, "Chưa có dữ liệu phổ", "No spectrum loaded"),
                    description = tr(
                        lang,
                        "Tải tệp CSV/TXT từ máy đo hoặc dán cặp (x, y) để vẽ và phát hiện đỉnh tự động. Ứng dụng không tự sinh dữ liệu phổ giả.",
                        "Import a CSV/TXT spectrum or paste XY values to analyze. No synthetic spectrum is shown automatically."
                    )
                )
            }
        }

        if (res != null) {
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProvenanceBadge(ProvenanceType.DETERMINISTIC_CALC, lang)
                        Text("${res.points.size} pts • ${res.peaks.size} peaks", style = MaterialTheme.typography.labelSmall, color = LabCyan)
                    }
                    Spacer(Modifier.height(10.dp))
                    SpectrumCanvasChart(
                        points = res.points,
                        peaks = res.peaks,
                        xUnit = res.kind.xUnit,
                        invertX = invertX
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(res.disclaimer, style = MaterialTheme.typography.bodySmall, color = LabAmber)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            val peakSummary = res.peaks.joinToString("\n") {
                                "x=%.1f ${res.kind.xUnit}, y=%.3f (${it.suggestedAssignment})".format(it.x, it.y)
                            }
                            vm.runQuickAiAnalysis(
                                lang,
                                "Hãy hỗ trợ diễn giải các đỉnh phổ ${res.kind.labelVi} sau (gắn rõ nhãn [Dự đoán/Gợi ý AI], nêu độ không chắc chắn và các nhóm chức khả dĩ):\n$peakSummary"
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr(lang, "Nhờ AI diễn giải các đỉnh", "Ask AI to Interpret Peaks"))
                    }
                }
            }
            items(res.peaks) { pk ->
                GlassCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("%.1f %s".format(pk.x, res.kind.xUnit), style = MonoTextStyle, color = LabAmber, fontWeight = FontWeight.Bold)
                        Text("I = %.3f".format(pk.y), style = MonoTextStyle, color = LabCyan)
                    }
                    Text(pk.suggestedAssignment, style = MaterialTheme.typography.titleSmall, color = LabTextPrimary)
                    Text(pk.confidenceNote, style = MaterialTheme.typography.bodySmall, color = LabTextMuted)
                }
            }
        }

        when (val ai = aiState) {
            AsyncState.Loading -> item { LoadingBanner(tr(lang, "AI đang diễn giải phổ...", "AI analyzing spectrum...")) }
            is AsyncState.Error -> item { ErrorStateCard(ai.message, lang) }
            is AsyncState.Success -> item {
                GlassCard(borderColor = LabCyan.copy(alpha = 0.45f)) {
                    ProvenanceBadge(ProvenanceType.AI_ASSISTED, lang)
                    Spacer(Modifier.height(6.dp))
                    Text(ai.data, style = MaterialTheme.typography.bodySmall, color = LabTextSecondary)
                }
            }
            AsyncState.Idle -> {}
        }
    }
}
