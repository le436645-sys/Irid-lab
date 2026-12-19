package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLang
import com.example.core.ModuleCapabilityStatus
import com.example.core.ProvenanceType
import com.example.core.tr
import com.example.domain.IndicatorType
import com.example.domain.TitrationPoint
import com.example.domain.TitrationSimulator
import com.example.domain.TitrationSystem
import com.example.ui.components.FlaskIndicatorCanvas
import com.example.ui.components.GlassCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.TitrationCanvasChart
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabRose
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.MonoDataLargeStyle
import com.example.ui.theme.MonoTextStyle
import com.example.ui.viewmodel.WorkstationViewModel

@Composable
fun VirtualExperimentsScreen(
    vm: WorkstationViewModel,
    lang: AppLang
) {
    var system by remember { mutableStateOf(TitrationSystem.WEAK_ACID_STRONG_BASE) }
    var indicator by remember { mutableStateOf(IndicatorType.PHENOLPHTHALEIN) }
    var analyteConcStr by remember { mutableStateOf("0.1") }
    var analyteVolStr by remember { mutableStateOf("25.0") }
    var titrantConcStr by remember { mutableStateOf("0.1") }
    var pKaStr by remember { mutableStateOf("4.76") }

    val ca = (analyteConcStr.toDoubleOrNull() ?: 0.1).coerceIn(0.001, 2.0)
    val va = (analyteVolStr.toDoubleOrNull() ?: 25.0).coerceIn(1.0, 200.0)
    val cb = (titrantConcStr.toDoubleOrNull() ?: 0.1).coerceIn(0.001, 2.0)
    val pk = (pKaStr.toDoubleOrNull() ?: 4.76).coerceIn(1.0, 12.0)

    val curve = remember(system, ca, va, cb, pk) {
        TitrationSimulator.simulateCurve(system, ca, va, cb, pk)
    }
    val maxVol = curve.points.maxOf { it.volumeMl }.coerceAtLeast(5.0)
    var currentVol by remember(maxVol) { mutableDoubleStateOf((curve.equivalenceVolumeMl * 0.5).coerceIn(0.0, maxVol)) }
    val currentPh = TitrationSimulator.computePhAtVolume(system, ca, va, cb, currentVol, pk)
    val flaskColor = Color(TitrationSimulator.indicatorColorHex(indicator, currentPh))

    var expVolInput by remember { mutableStateOf("") }
    var expPhInput by remember { mutableStateOf("") }
    var expPoints by remember { mutableStateOf<List<TitrationPoint>>(emptyList()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Thí nghiệm Ảo — Chuẩn độ Acid-Base", "Virtual Titration Lab"),
                subtitle = tr(
                    lang,
                    "MÔ PHỎNG LÝ THUYẾT: giải cân bằng điện tích ở 25°C. Phân biệt rạch ròi với điểm đo thực nghiệm (chấm đỏ).",
                    "THEORETICAL SIMULATION: exact charge-balance solver at 25°C vs user experimental points (red dots)."
                ),
                status = ModuleCapabilityStatus.SIMULATION,
                lang = lang
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TitrationSystem.entries.forEach { sys ->
                    FilterChip(
                        selected = system == sys,
                        onClick = { system = sys },
                        label = { Text(if (lang == AppLang.VI) sys.labelVi.substringBefore(" (") else sys.labelEn) }
                    )
                }
            }
        }

        item {
            GlassCard(borderColor = LabAmber.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProvenanceBadge(ProvenanceType.SIMULATION, lang)
                    Text(tr(lang, "V_tđ = %.2f mL".format(curve.equivalenceVolumeMl), "V_eq = %.2f mL".format(curve.equivalenceVolumeMl)), style = MaterialTheme.typography.labelSmall, color = LabAmber)
                }
                Spacer(Modifier.height(10.dp))
                TitrationCanvasChart(
                    curve = curve.points,
                    equivalenceVolMl = curve.equivalenceVolumeMl,
                    equivalencePh = curve.equivalencePh,
                    currentVolMl = currentVol,
                    currentPh = currentPh,
                    experimentalPoints = expPoints
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FlaskIndicatorCanvas(
                        liquidColor = flaskColor,
                        fillFraction = (0.35f + (currentVol / maxVol).toFloat() * 0.45f),
                        modifier = Modifier.size(72.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("pH = %.2f".format(currentPh), style = MonoDataLargeStyle, color = LabCyan)
                        Text(
                            "V(thêm) = %.2f mL • pH_tđ = %.2f".format(currentVol, curve.equivalencePh),
                            style = MonoTextStyle,
                            color = LabTextSecondary
                        )
                        curve.halfEquivalencePh?.let {
                            Text("pH (nửa tđ) ≈ %.2f".format(it), style = MaterialTheme.typography.labelSmall, color = LabAmber)
                        }
                        Text(indicator.rangeText, style = MaterialTheme.typography.labelSmall, color = LabTextMuted)
                    }
                }
                Slider(
                    value = currentVol.toFloat(),
                    onValueChange = { currentVol = it.toDouble() },
                    valueRange = 0f..maxVol.toFloat(),
                    modifier = Modifier.testTag("titration_volume_slider")
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IndicatorType.entries.forEach { ind ->
                        FilterChip(
                            selected = indicator == ind,
                            onClick = { indicator = ind },
                            label = { Text(ind.labelVi) }
                        )
                    }
                }
            }
        }

        item {
            GlassCard {
                Text(tr(lang, "Thông số mô hình lý thuyết", "Simulation Parameters"), style = MaterialTheme.typography.titleSmall, color = LabTextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(analyteConcStr, { analyteConcStr = it }, label = { Text("C_mẫu (M)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(analyteVolStr, { analyteVolStr = it }, label = { Text("V_mẫu (mL)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(titrantConcStr, { titrantConcStr = it }, label = { Text("C_chuẩn (M)") }, singleLine = true, modifier = Modifier.weight(1f))
                    if (system != TitrationSystem.STRONG_ACID_STRONG_BASE) {
                        OutlinedTextField(pKaStr, { pKaStr = it }, label = { Text(if (system == TitrationSystem.WEAK_ACID_STRONG_BASE) "pKa" else "pKb") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(curve.assumptions, style = MaterialTheme.typography.bodySmall, color = LabAmber)
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProvenanceBadge(ProvenanceType.USER_OBSERVATION, lang)
                    if (expPoints.isNotEmpty()) {
                        IconButton(onClick = { expPoints = emptyList() }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear points", tint = LabRose)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    tr(lang, "Đối chiếu điểm đo thực nghiệm (hiển thị chấm đỏ trên đồ thị):", "Overlay actual experimental points (red dots):"),
                    style = MaterialTheme.typography.bodySmall,
                    color = LabTextSecondary
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(expVolInput, { expVolInput = it }, label = { Text("V (mL)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(expPhInput, { expPhInput = it }, label = { Text("pH đo") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = {
                            val v = expVolInput.toDoubleOrNull()
                            val p = expPhInput.toDoubleOrNull()
                            if (v != null && p != null && p in 0.0..14.0 && v >= 0.0) {
                                expPoints = expPoints + TitrationPoint(v, p)
                                expVolInput = ""
                                expPhInput = ""
                            } else {
                                vm.showFeedback("V ≥ 0 và pH phải trong [0, 14].", isError = true)
                            }
                        },
                        modifier = Modifier.height(54.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add point", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
