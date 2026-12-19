package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLang
import com.example.core.ModuleCapabilityStatus
import com.example.core.ProvenanceType
import com.example.core.tr
import com.example.domain.DataStatsEngine
import com.example.domain.StatsAnalysisResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.RegressionCanvasChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.readBoundedText
import com.example.ui.components.shareText
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabRose
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.MonoTextStyle
import com.example.ui.viewmodel.WorkstationViewModel

@Composable
fun ExperimentalDataScreen(
    vm: WorkstationViewModel,
    lang: AppLang
) {
    val context = LocalContext.current
    var rawCsv by remember { mutableStateOf("") }
    var unknownY by remember { mutableStateOf("") }
    var solvedX by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var stats by remember { mutableStateOf<StatsAnalysisResult?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val txt = readBoundedText(context, uri, 40_000)
                if (!txt.isNullOrBlank()) {
                    rawCsv = txt
                    errorMsg = null
                }
            } catch (e: Exception) {
                errorMsg = "Không đọc được tệp: ${e.localizedMessage}"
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
                title = tr(lang, "Xử lý Dữ liệu Thực nghiệm", "Experimental Data Analysis"),
                subtitle = tr(
                    lang,
                    "Thống kê mô tả, độ không chắc chắn, lọc ngoại lai IQR, hồi quy tuyến tính OLS & xuất CSV • Giới hạn: chưa xuất/đọc XLSX nhị phân",
                    "Descriptive stats, uncertainty, IQR outliers, OLS regression & CSV export"
                ),
                status = ModuleCapabilityStatus.IMPLEMENTED,
                lang = lang
            )
        }

        item {
            GlassCard {
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("text/csv", "text/plain", "text/*")) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("data_pick_csv")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr(lang, "Chọn tệp CSV / TXT từ máy", "Import CSV / TXT File"))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = rawCsv,
                    onValueChange = { rawCsv = it },
                    label = { Text(tr(lang, "Nhập cặp số liệu (x, y) — ví dụ đường chuẩn", "Enter (x, y) pairs")) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth().testTag("data_csv_input")
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val parsed = DataStatsEngine.parseCsv(rawCsv)
                        parsed.onSuccess { pts ->
                            DataStatsEngine.analyze(pts)
                                .onSuccess {
                                    stats = it
                                    errorMsg = null
                                    solvedX = null
                                }
                                .onFailure { errorMsg = it.localizedMessage }
                        }.onFailure {
                            stats = null
                            errorMsg = it.localizedMessage
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("data_analyze_button")
                ) {
                    Icon(Icons.Rounded.ShowChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr(lang, "Phân tích & Hồi quy OLS", "Analyze & Run OLS"), fontWeight = FontWeight.Bold)
                }
            }
        }

        errorMsg?.let { item { ErrorStateCard(it, lang) } }

        val s = stats
        if (s == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ShowChart,
                    title = tr(lang, "Chưa có bộ dữ liệu", "No dataset loaded"),
                    description = tr(
                        lang,
                        "Nhập ít nhất 2 cặp giá trị thực nghiệm (x, y) hoặc tải tệp CSV/TXT để vẽ đường chuẩn và tính độ không đảm bảo đo.",
                        "Enter at least 2 (x, y) measurements or import CSV/TXT."
                    )
                )
            }
        } else {
            item {
                GlassCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ProvenanceBadge(ProvenanceType.DETERMINISTIC_CALC, lang)
                        Text("n = ${s.count}", style = MaterialTheme.typography.labelSmall, color = LabCyan)
                    }
                    Spacer(Modifier.height(10.dp))
                    RegressionCanvasChart(
                        points = s.points,
                        outliers = s.iqrOutliers.toSet(),
                        regression = s.regression
                    )
                    Spacer(Modifier.height(10.dp))
                    StatLine(tr(lang, "Trung bình (Mean y)", "Mean (y)"), "%.5f".format(s.meanY))
                    StatLine(tr(lang, "Trung vị (Median y)", "Median (y)"), "%.5f".format(s.medianY))
                    StatLine(tr(lang, "Độ lệch chuẩn mẫu (s)", "Sample Std Dev (s)"), "%.5f".format(s.stdDevY))
                    StatLine(tr(lang, "Phương sai (s²)", "Variance (s²)"), "%.5f".format(s.varianceY))
                    StatLine(tr(lang, "Độ không chắc chắn (s/√n)", "Std Uncertainty"), "± %.5f".format(s.stdUncertaintyY))
                    StatLine(tr(lang, "Ngoại lai (quy tắc IQR)", "IQR Outliers"), s.iqrOutliers.size.toString(), if (s.iqrOutliers.isNotEmpty()) LabRose else LabEmerald)
                }
            }

            s.regression?.let { reg ->
                item {
                    GlassCard(borderColor = LabEmerald.copy(alpha = 0.5f)) {
                        Text(tr(lang, "Hồi quy tuyến tính OLS (Đường chuẩn)", "OLS Linear Regression"), style = MaterialTheme.typography.titleMedium, color = LabEmerald)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "y = %.5f·x + (%.5f)".format(reg.slope, reg.intercept),
                            style = MonoTextStyle,
                            color = LabTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        StatLine("R²", "%.6f".format(reg.rSquared), if (reg.rSquared >= 0.99) LabEmerald else LabAmber)
                        StatLine("SE(slope)", "%.5f".format(reg.slopeStdError))
                        StatLine("SE(intercept)", "%.5f".format(reg.interceptStdError))
                        StatLine("s(residuals)", "%.5f".format(reg.residualStdDev))
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = unknownY,
                                onValueChange = { unknownY = it },
                                label = { Text(tr(lang, "Tính x từ y đo được", "Solve x from y")) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val yVal = unknownY.toDoubleOrNull()
                                    if (yVal != null) {
                                        DataStatsEngine.solveCalibrationX(yVal, reg)
                                            .onSuccess { solvedX = "x = %.5f".format(it) }
                                            .onFailure { solvedX = it.localizedMessage }
                                    }
                                },
                                modifier = Modifier.height(54.dp)
                            ) {
                                Text(tr(lang, "Giải", "Solve"))
                            }
                        }
                        solvedX?.let {
                            Spacer(Modifier.height(6.dp))
                            Text(it, style = MonoTextStyle, color = LabCyan, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { shareText(context, "Irid lab CSV Report", DataStatsEngine.exportCsv(s)) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(lang, "Chia sẻ báo cáo CSV", "Share CSV Report"))
                        }
                    }
                }
            }
            item {
                Text(
                    tr(lang, "Công thức: s = √[Σ(yᵢ−ȳ)²/(n−1)], u = s/√n, OLS: a = Sxy/Sxx, R² = 1−SSE/SST.", "Formulas: s = √[Σ(yᵢ−ȳ)²/(n−1)], u = s/√n, OLS: a = Sxy/Sxx."),
                    style = MaterialTheme.typography.labelSmall,
                    color = LabTextMuted
                )
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String, color: androidx.compose.ui.graphics.Color = LabTextPrimary) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = LabTextSecondary)
        Text(value, style = MonoTextStyle, color = color)
    }
}
