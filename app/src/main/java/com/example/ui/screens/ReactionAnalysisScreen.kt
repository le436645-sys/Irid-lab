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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLang
import com.example.core.ModuleCapabilityStatus
import com.example.core.ProvenanceType
import com.example.core.tr
import com.example.data.CalculationRecord
import com.example.domain.CalculationOutput
import com.example.domain.EquationBalancer
import com.example.domain.ReactionCalculators
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.MonoTextStyle
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.WorkstationViewModel

@Composable
fun ReactionAnalysisScreen(
    vm: WorkstationViewModel,
    lang: AppLang
) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        tr(lang, "Cân bằng", "Balancer"),
        tr(lang, "Stoichiometry", "Stoichiometry"),
        tr(lang, "Acid-Base / Đệm", "pH / Buffer"),
        tr(lang, "Nhiệt động", "Thermo")
    )
    val historyState by vm.calculationsState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Phân tích Phản ứng", "Reaction Analysis"),
                subtitle = tr(
                    lang,
                    "100% thuật toán Kotlin xác định (có kiểm thử JUnit) • Không phụ thuộc AI để tính số học",
                    "100% deterministic Kotlin algorithms (JUnit tested) with explicit formulas & assumptions"
                ),
                status = ModuleCapabilityStatus.IMPLEMENTED,
                lang = lang
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        label = { Text(label) },
                        modifier = Modifier.testTag("reaction_tab_$idx")
                    )
                }
            }
        }

        item {
            when (tab) {
                0 -> BalancerPane(lang) { res ->
                    vm.saveCalculation(
                        CalculationRecord(
                            category = "BALANCER",
                            title = "Cân bằng phương trình",
                            inputSummary = res.first,
                            resultSummary = res.second,
                            formulaUsed = "Gauss-Jordan (phân số chính xác)",
                            assumptions = "Bảo toàn nguyên tố",
                            provenanceType = ProvenanceType.DETERMINISTIC_CALC.name
                        )
                    )
                }
                1 -> StoichiometryPane(lang) { out, inp ->
                    vm.saveCalculation(
                        CalculationRecord(
                            category = "STOICHIOMETRY",
                            title = out.title,
                            inputSummary = inp,
                            resultSummary = out.primaryResult,
                            formulaUsed = out.formulaUsed,
                            assumptions = out.assumptions,
                            provenanceType = ProvenanceType.DETERMINISTIC_CALC.name
                        )
                    )
                }
                2 -> PhBufferPane(lang) { out, inp ->
                    vm.saveCalculation(
                        CalculationRecord(
                            category = "ACID_BASE",
                            title = out.title,
                            inputSummary = inp,
                            resultSummary = out.primaryResult,
                            formulaUsed = out.formulaUsed,
                            assumptions = out.assumptions,
                            provenanceType = ProvenanceType.DETERMINISTIC_CALC.name
                        )
                    )
                }
                3 -> ThermoPane(lang) { out, inp ->
                    vm.saveCalculation(
                        CalculationRecord(
                            category = "THERMODYNAMICS",
                            title = out.title,
                            inputSummary = inp,
                            resultSummary = out.primaryResult,
                            formulaUsed = out.formulaUsed,
                            assumptions = out.assumptions,
                            provenanceType = ProvenanceType.DETERMINISTIC_CALC.name
                        )
                    )
                }
            }
        }

        val saved = (historyState as? DataUiState.Success)?.data.orEmpty()
        if (saved.isNotEmpty()) {
            item {
                Text(
                    tr(lang, "Lịch sử tính toán (Firestore)", "Saved Calculation History"),
                    style = MaterialTheme.typography.titleSmall,
                    color = LabCyan
                )
            }
            items(saved.take(8), key = { it.id }) { rec ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(rec.title, style = MaterialTheme.typography.titleSmall, color = LabTextPrimary)
                        ProvenanceBadge(ProvenanceType.DETERMINISTIC_CALC, lang)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(rec.resultSummary, style = MonoTextStyle, color = LabEmerald)
                    Text(rec.inputSummary, style = MaterialTheme.typography.bodySmall, color = LabTextMuted)
                }
            }
        }
    }
}

@Composable
private fun BalancerPane(
    lang: AppLang,
    onSave: (Pair<String, String>) -> Unit
) {
    var eqInput by remember { mutableStateOf("KMnO4 + HCl -> KCl + MnCl2 + H2O + Cl2") }
    var resultText by remember { mutableStateOf<String?>(null) }
    var steps by remember { mutableStateOf<List<String>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard {
            OutlinedTextField(
                value = eqInput,
                onValueChange = { eqInput = it },
                label = { Text(tr(lang, "Phương trình (dạng A + B -> C + D)", "Equation (A + B -> C + D)")) },
                modifier = Modifier.fillMaxWidth().testTag("balancer_input")
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val res = EquationBalancer.balance(eqInput)
                    res.onSuccess {
                        resultText = it.balancedEquation
                        steps = it.steps
                        errorMsg = null
                    }.onFailure {
                        resultText = null
                        steps = emptyList()
                        errorMsg = it.localizedMessage
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("balancer_run_button")
            ) {
                Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr(lang, "Cân bằng bằng Gauss-Jordan", "Balance Equation"), fontWeight = FontWeight.Bold)
            }
        }

        errorMsg?.let { ErrorStateCard(it, lang) }
        resultText?.let { balanced ->
            GlassCard(borderColor = LabEmerald.copy(alpha = 0.55f)) {
                ProvenanceBadge(ProvenanceType.DETERMINISTIC_CALC, lang)
                Spacer(Modifier.height(8.dp))
                Text(balanced, style = MonoTextStyle, color = LabEmerald, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                steps.forEach { st ->
                    Text(st, style = MaterialTheme.typography.bodySmall, color = LabTextSecondary)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onSave(eqInput to balanced) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr(lang, "Lưu kết quả vào Firestore", "Save to Firestore"))
                }
            }
        }
    }
}

@Composable
private fun StoichiometryPane(
    lang: AppLang,
    onSave: (CalculationOutput, String) -> Unit
) {
    var mA by remember { mutableStateOf("4.0") }
    var mmA by remember { mutableStateOf("2.016") }
    var cA by remember { mutableStateOf("2") }
    var mB by remember { mutableStateOf("32.0") }
    var mmB by remember { mutableStateOf("31.998") }
    var cB by remember { mutableStateOf("1") }
    var cP by remember { mutableStateOf("2") }
    var mmP by remember { mutableStateOf("18.015") }
    var actual by remember { mutableStateOf("32.4") }
    var output by remember { mutableStateOf<CalculationOutput?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard {
            Text(tr(lang, "Phản ứng tổng quát: νA·A + νB·B → νP·P", "General: νA·A + νB·B → νP·P"), style = MaterialTheme.typography.labelSmall, color = LabCyan)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(mA, { mA = it }, label = { Text("m(A) g") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(mmA, { mmA = it }, label = { Text("M(A)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(cA, { cA = it }, label = { Text("νA") }, singleLine = true, modifier = Modifier.weight(0.7f))
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(mB, { mB = it }, label = { Text("m(B) g") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(mmB, { mmB = it }, label = { Text("M(B)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(cB, { cB = it }, label = { Text("νB") }, singleLine = true, modifier = Modifier.weight(0.7f))
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(mmP, { mmP = it }, label = { Text("M(P)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(cP, { cP = it }, label = { Text("νP") }, singleLine = true, modifier = Modifier.weight(0.7f))
                OutlinedTextField(actual, { actual = it }, label = { Text("m(TT) g") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val res = ReactionCalculators.calculateStoichiometry(
                        mA.toDoubleOrNull() ?: -1.0,
                        mmA.toDoubleOrNull() ?: 0.0,
                        cA.toDoubleOrNull() ?: 0.0,
                        mB.toDoubleOrNull() ?: -1.0,
                        mmB.toDoubleOrNull() ?: 0.0,
                        cB.toDoubleOrNull() ?: 0.0,
                        cP.toDoubleOrNull() ?: 0.0,
                        mmP.toDoubleOrNull() ?: 0.0,
                        actual.toDoubleOrNull()
                    )
                    res.onSuccess { output = it; errorMsg = null }
                        .onFailure { output = null; errorMsg = it.localizedMessage }
                },
                colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(tr(lang, "Tính chất giới hạn & Hiệu suất", "Calculate Limiting Reagent & Yield"), fontWeight = FontWeight.Bold)
            }
        }
        errorMsg?.let { ErrorStateCard(it, lang) }
        output?.let { CalculationResultCard(it, lang) { onSave(it, "mA=$mA, mB=$mB, M_P=$mmP") } }
    }
}

@Composable
private fun PhBufferPane(
    lang: AppLang,
    onSave: (CalculationOutput, String) -> Unit
) {
    var modeBuffer by remember { mutableStateOf(false) }
    var isAcid by remember { mutableStateOf(true) }
    var isStrong by remember { mutableStateOf(false) }
    var conc by remember { mutableStateOf("0.1") }
    var pKa by remember { mutableStateOf("4.76") }
    var conjConc by remember { mutableStateOf("0.1") }
    var output by remember { mutableStateOf<CalculationOutput?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !modeBuffer, onClick = { modeBuffer = false }, label = { Text("pH Acid/Bazơ") })
                FilterChip(selected = modeBuffer, onClick = { modeBuffer = true }, label = { Text(tr(lang, "Hệ đệm", "Buffer")) })
            }
            if (!modeBuffer) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isAcid, onClick = { isAcid = true }, label = { Text("Acid") })
                    FilterChip(selected = !isAcid, onClick = { isAcid = false }, label = { Text(tr(lang, "Bazơ", "Base")) })
                    FilterChip(selected = isStrong, onClick = { isStrong = !isStrong }, label = { Text(if (isStrong) tr(lang, "Mạnh", "Strong") else tr(lang, "Yếu", "Weak")) })
                }
                OutlinedTextField(conc, { conc = it }, label = { Text("C (mol/L)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (!isStrong) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(pKa, { pKa = it }, label = { Text(if (isAcid) "pKa" else "pKb") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            } else {
                OutlinedTextField(pKa, { pKa = it }, label = { Text("pKa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(conc, { conc = it }, label = { Text("[HA] (M)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(conjConc, { conjConc = it }, label = { Text("[A⁻] (M)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val res = if (modeBuffer) {
                        ReactionCalculators.calculateBufferPh(
                            pKa.toDoubleOrNull() ?: 4.76,
                            conc.toDoubleOrNull() ?: 0.0,
                            conjConc.toDoubleOrNull() ?: 0.0
                        )
                    } else {
                        ReactionCalculators.calculateAcidBasePh(
                            conc.toDoubleOrNull() ?: 0.0,
                            isAcid,
                            isStrong,
                            if (isStrong) null else pKa.toDoubleOrNull()
                        )
                    }
                    res.onSuccess { output = it; errorMsg = null }
                        .onFailure { output = null; errorMsg = it.localizedMessage }
                },
                colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(tr(lang, "Tính pH chính xác", "Compute Exact pH"), fontWeight = FontWeight.Bold)
            }
        }
        errorMsg?.let { ErrorStateCard(it, lang) }
        output?.let { CalculationResultCard(it, lang) { onSave(it, "C=$conc, pKa=$pKa") } }
    }
}

@Composable
private fun ThermoPane(
    lang: AppLang,
    onSave: (CalculationOutput, String) -> Unit
) {
    var dH by remember { mutableStateOf("-92.4") }
    var dS by remember { mutableStateOf("-198.7") }
    var temp by remember { mutableStateOf("298.15") }
    var output by remember { mutableStateOf<CalculationOutput?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard {
            OutlinedTextField(dH, { dH = it }, label = { Text("ΔH° (kJ/mol)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(dS, { dS = it }, label = { Text("ΔS° (J/(mol·K))") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(temp, { temp = it }, label = { Text("T (K)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val res = ReactionCalculators.calculateGibbsThermo(
                        dH.toDoubleOrNull() ?: 0.0,
                        dS.toDoubleOrNull() ?: 0.0,
                        temp.toDoubleOrNull() ?: 0.0
                    )
                    res.onSuccess { output = it; errorMsg = null }
                        .onFailure { output = null; errorMsg = it.localizedMessage }
                },
                colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(tr(lang, "Tính ΔG & Ước tính K", "Compute ΔG & Estimate K"), fontWeight = FontWeight.Bold)
            }
        }
        errorMsg?.let { ErrorStateCard(it, lang) }
        output?.let { CalculationResultCard(it, lang) { onSave(it, "ΔH=$dH, ΔS=$dS, T=$temp K") } }
    }
}

@Composable
private fun CalculationResultCard(out: CalculationOutput, lang: AppLang, onSave: () -> Unit) {
    GlassCard(borderColor = LabEmerald.copy(alpha = 0.55f)) {
        ProvenanceBadge(ProvenanceType.DETERMINISTIC_CALC, lang)
        Spacer(Modifier.height(8.dp))
        Text(out.primaryResult, style = MonoTextStyle, color = LabEmerald, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("${tr(lang, "Công thức", "Formula")}: ${out.formulaUsed}", style = MaterialTheme.typography.labelSmall, color = LabCyan)
        Spacer(Modifier.height(6.dp))
        out.steps.forEach { st ->
            Text("• $st", style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
        }
        Spacer(Modifier.height(6.dp))
        Text("${tr(lang, "Giả định", "Assumptions")}: ${out.assumptions}", style = MaterialTheme.typography.bodySmall, color = LabTextMuted)
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onSave, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr(lang, "Lưu phép tính", "Save Calculation"))
        }
    }
}
