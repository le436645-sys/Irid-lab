package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppCheckDiagnostics
import com.example.core.AppLang
import com.example.core.tr
import com.example.data.AiConnectionState
import com.example.data.AiConnectionStatus
import com.example.data.AiErrorCategory
import com.example.data.DiagnosticStepId
import com.example.data.DiagnosticStepResult
import com.example.data.DiagnosticStepStatus
import com.example.data.PRIMARY_MODEL_ID
import com.example.data.createSampleChemistryBitmap
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabAmberContainer
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabBorder
import com.example.ui.theme.LabCard
import com.example.ui.theme.LabCardElevated
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabCyanContainer
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabEmeraldContainer
import com.example.ui.theme.LabRose
import com.example.ui.theme.LabRoseContainer
import com.example.ui.theme.LabSlate
import com.example.ui.theme.LabSlateContainer
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.MonoTextStyle
import com.example.ui.viewmodel.WorkstationViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatEpochTime(epochMs: Long?): String {
    if (epochMs == null) return ""
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(epochMs))
}

/**
 * Compact, honest live connection status strip for the AI Assistant screen.
 * Starts at UNVERIFIED and only reports CONNECTED after an actual live API response.
 */
@Composable
fun AiConnectionStatusPill(
    status: AiConnectionStatus,
    lang: AppLang,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor: Color
    val bgColor: Color
    val borderColor: Color
    val textColor: Color
    val label: String

    when (status.state) {
        AiConnectionState.UNVERIFIED -> {
            dotColor = LabSlate
            bgColor = LabSlateContainer
            borderColor = LabBorder
            textColor = LabTextSecondary
            label = tr(
                lang,
                "Chưa kiểm tra trực tiếp · Chạm để kiểm thử Gemini 4 Hydrogen",
                "Unverified · Tap to test Gemini 4 Hydrogen live"
            )
        }
        AiConnectionState.CHECKING -> {
            dotColor = LabCyan
            bgColor = LabCyanContainer
            borderColor = LabCyan.copy(alpha = 0.5f)
            textColor = LabCyan
            val target = status.modelUsed.ifBlank { PRIMARY_MODEL_ID }
            label = tr(lang, "Đang gửi yêu cầu kiểm tra tới $target…", "Pinging $target…")
        }
        AiConnectionState.CONNECTED_PRIMARY -> {
            dotColor = LabEmerald
            bgColor = LabEmeraldContainer
            borderColor = LabEmerald.copy(alpha = 0.55f)
            textColor = LabEmerald
            val ms = status.latencyMs?.let { " · ${it} ms" } ?: ""
            val t = formatEpochTime(status.checkedAtEpochMs).takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: ""
            label = tr(
                lang,
                "Đã kết nối · ${status.displayModelLabel}$ms$t",
                "Connected · ${status.displayModelLabel}$ms$t"
            )
        }
        AiConnectionState.CONNECTED_FALLBACK -> {
            dotColor = LabAmber
            bgColor = LabAmberContainer
            borderColor = LabAmber.copy(alpha = 0.55f)
            textColor = LabAmber
            val ms = status.latencyMs?.let { " · ${it} ms" } ?: ""
            val reasonPart = status.fallbackReason?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            label = tr(
                lang,
                "Dự phòng · ${status.displayModelLabel}$ms$reasonPart",
                "Fallback · ${status.displayModelLabel}$ms$reasonPart"
            )
        }
        AiConnectionState.ERROR -> {
            dotColor = LabRose
            bgColor = LabRoseContainer
            borderColor = LabRose.copy(alpha = 0.55f)
            textColor = LabRose
            label = tr(
                lang,
                "Lỗi: ${status.errorCategory.label(lang)} · Chạm để chẩn đoán",
                "Error: ${status.errorCategory.label(lang)} · Tap to diagnose"
            )
        }
    }

    Surface(
        onClick = onOpenDiagnostics,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("ai_connection_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (status.state == AiConnectionState.CHECKING) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = dotColor,
                    strokeWidth = 2.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.NetworkCheck,
                contentDescription = tr(lang, "Mở kiểm thử Gemini 4 Hydrogen", "Open Gemini 4 Hydrogen diagnostics"),
                tint = textColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Full real-time diagnostic panel for Gemini 4 Hydrogen (no mock results, no fallback).
 * Reusable inside both the AI Assistant modal bottom sheet and Settings screen.
 */
@Composable
fun GeminiDiagnosticsPanel(
    vm: WorkstationViewModel,
    lang: AppLang,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val connectionStatus by vm.aiConnectionStatus.collectAsStateWithLifecycle()
    val stepResults by vm.diagnosticsState.collectAsStateWithLifecycle()
    val isRunning by vm.diagnosticsRunning.collectAsStateWithLifecycle()
    val errorCounts by vm.observedErrorCounts.collectAsStateWithLifecycle()
    val timeoutProbe by vm.timeoutProbeResult.collectAsStateWithLifecycle()

    val sampleBitmap = remember { createSampleChemistryBitmap() }
    var customImage by remember { mutableStateOf<Bitmap?>(null) }
    val activeTestImage = customImage ?: sampleBitmap

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { d, info, _ ->
                        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val maxDim = 1024
                        val w = info.size.width
                        val h = info.size.height
                        if (w > maxDim || h > maxDim) {
                            val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                            d.setTargetSize(
                                (w * scale).toInt().coerceAtLeast(1),
                                (h * scale).toInt().coerceAtLeast(1)
                            )
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                customImage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && decoded.config == Bitmap.Config.HARDWARE) {
                    decoded.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    decoded
                }
            } catch (e: Exception) {
                vm.showFeedback(
                    tr(lang, "Không thể đọc ảnh kiểm thử: ${e.localizedMessage ?: "lỗi định dạng"}", "Unable to read test image."),
                    isError = true
                )
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + live status summary
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr(lang, "Kiểm thử thật: $PRIMARY_MODEL_ID", "Live Diagnostics: $PRIMARY_MODEL_ID"),
                    style = MaterialTheme.typography.titleMedium,
                    color = LabTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = tr(
                        lang,
                        "Gọi trực tiếp Firebase AI Logic (không fallback sang Flash-Lite, không dữ liệu giả).",
                        "Calls Firebase AI Logic directly (no fallback to Flash-Lite, no mock data)."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = LabTextMuted
                )
            }
        }

        // Current live connection card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = LabCardElevated,
            border = BorderStroke(
                1.dp,
                when (connectionStatus.state) {
                    AiConnectionState.CONNECTED_PRIMARY -> LabEmerald.copy(alpha = 0.55f)
                    AiConnectionState.CONNECTED_FALLBACK -> LabAmber.copy(alpha = 0.55f)
                    AiConnectionState.ERROR -> LabRose.copy(alpha = 0.55f)
                    AiConnectionState.CHECKING -> LabCyan.copy(alpha = 0.55f)
                    AiConnectionState.UNVERIFIED -> LabBorder
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val (icon, tint, titleText) = when (connectionStatus.state) {
                    AiConnectionState.CONNECTED_PRIMARY -> Triple(
                        Icons.Rounded.CheckCircle,
                        LabEmerald,
                        tr(lang, "Đã xác nhận kết nối thật với ${connectionStatus.displayModelLabel}", "Verified live connection to ${connectionStatus.displayModelLabel}")
                    )
                    AiConnectionState.CONNECTED_FALLBACK -> Triple(
                        Icons.Rounded.WarningAmber,
                        LabAmber,
                        tr(lang, "Đang dùng model dự phòng: ${connectionStatus.displayModelLabel}", "Using fallback model: ${connectionStatus.displayModelLabel}")
                    )
                    AiConnectionState.ERROR -> Triple(
                        Icons.Rounded.CloudOff,
                        LabRose,
                        tr(lang, "Chưa kết nối được (${connectionStatus.errorCategory.label(lang)})", "Connection failed (${connectionStatus.errorCategory.label(lang)})")
                    )
                    AiConnectionState.CHECKING -> Triple(
                        Icons.Rounded.Refresh,
                        LabCyan,
                        tr(lang, "Đang kiểm tra kết nối trực tiếp…", "Checking live connection…")
                    )
                    AiConnectionState.UNVERIFIED -> Triple(
                        Icons.Rounded.Schedule,
                        LabSlate,
                        tr(lang, "Chưa kiểm tra — nhấn chạy kiểm thử bên dưới", "Not yet verified — run checks below")
                    )
                }
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(titleText, style = MaterialTheme.typography.bodySmall, color = tint, fontWeight = FontWeight.SemiBold)
                    val metaParts = buildList {
                        connectionStatus.latencyMs?.let { add("${it} ms") }
                        connectionStatus.checkedAtEpochMs?.let { add(formatEpochTime(it)) }
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(metaParts.joinToString(" · "), style = MonoTextStyle, color = LabTextMuted)
                    }
                    if (connectionStatus.state == AiConnectionState.CONNECTED_FALLBACK && !connectionStatus.fallbackFromModel.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tr(
                                lang,
                                "Đã chuyển từ ${connectionStatus.fallbackFromModel} → ${connectionStatus.modelUsed}${connectionStatus.fallbackReason?.let { " ($it)" } ?: ""}",
                                "Switched from ${connectionStatus.fallbackFromModel} → ${connectionStatus.modelUsed}${connectionStatus.fallbackReason?.let { " ($it)" } ?: ""}"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = LabAmber
                        )
                    }
                    if (connectionStatus.state == AiConnectionState.ERROR && connectionStatus.message.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(connectionStatus.message, style = MaterialTheme.typography.bodySmall, color = LabTextSecondary)
                    }
                    val rawDetail = connectionStatus.rawErrorDetail
                    if (connectionStatus.state == AiConnectionState.ERROR && !rawDetail.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LabBgDeep,
                            border = BorderStroke(1.dp, LabRose.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = rawDetail,
                                style = MonoTextStyle,
                                color = LabRose,
                                modifier = Modifier.padding(6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Secret-free App Check runtime info card
        val acInfo = AppCheckDiagnostics.info
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = LabCard,
            border = BorderStroke(1.dp, if (acInfo.installed) LabBorder else LabAmber.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = tr(lang, "Trạng thái App Check (đã ẩn secret)", "App Check Runtime (secrets hidden)"),
                    style = MaterialTheme.typography.labelSmall,
                    color = LabCyan,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "provider=${acInfo.providerMode} · installed=${acInfo.installed} · extra=${acInfo.debugTokenExtraPresent} · persisted=${acInfo.persistedDebugSecretPresent} · recaptcha=${acInfo.recaptchaKeyPresent}",
                    style = MonoTextStyle,
                    color = LabTextSecondary
                )
                acInfo.initError?.let { err ->
                    Text(
                        text = err,
                        style = MonoTextStyle,
                        color = LabRose
                    )
                }
            }
        }

        // Primary action: run all 4 checks
        Button(
            onClick = { vm.runAllDiagnostics(lang, customImage) },
            enabled = !isRunning,
            colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("run_all_hydrogen_diagnostics_button")
        ) {
            if (isRunning) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = LabBgDeep, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(tr(lang, "Đang chạy kiểm thử thật…", "Running live checks…"), fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr(lang, "Chạy cả 4 kiểm thử Gemini 4 Hydrogen", "Run all 4 Gemini 4 Hydrogen tests"), fontWeight = FontWeight.Bold)
            }
        }

        // Sample/custom image preview for test 3
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = LabCard,
            border = BorderStroke(1.dp, LabBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    bitmap = activeTestImage.asImageBitmap(),
                    contentDescription = tr(lang, "Ảnh mẫu hóa học cho kiểm thử 3", "Sample chemistry image for test 3"),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 88.dp, height = 50.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (customImage != null) {
                            tr(lang, "Ảnh bạn chọn (${activeTestImage.width}×${activeTestImage.height}px)", "Custom image (${activeTestImage.width}×${activeTestImage.height}px)")
                        } else {
                            tr(lang, "Ảnh mẫu KMnO₄ / H₂SO₄ (${activeTestImage.width}×${activeTestImage.height}px)", "Built-in KMnO₄ / H₂SO₄ card (${activeTestImage.width}×${activeTestImage.height}px)")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LabTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tr(lang, "Định dạng ARGB_8888 (an toàn cho Firebase AI)", "ARGB_8888 software bitmap"),
                        style = MaterialTheme.typography.labelSmall,
                        color = LabTextMuted
                    )
                }
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("pick_diagnostic_image_button")
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr(lang, "Đổi ảnh", "Change"), style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // 4 individual diagnostic step cards
        DiagnosticStepId.entries.forEach { stepId ->
            val result = stepResults[stepId] ?: DiagnosticStepResult(id = stepId)
            DiagnosticStepCard(
                stepId = stepId,
                result = result,
                lang = lang,
                isBusy = isRunning,
                onRun = { vm.runDiagnosticStep(lang, stepId, customImage) }
            )
        }

        // Session error telemetry (real observed counts) + real timeout-handling probe
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = LabCard,
            border = BorderStroke(1.dp, LabBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = LabCyan, modifier = Modifier.size(18.dp))
                    Text(
                        tr(lang, "Theo dõi lỗi thực tế trong phiên", "Live Session Error Telemetry"),
                        style = MaterialTheme.typography.titleSmall,
                        color = LabTextPrimary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ErrorCountBadge(
                        label = "App Check",
                        count = errorCounts[AiErrorCategory.APP_CHECK] ?: 0,
                        modifier = Modifier.weight(1f)
                    )
                    ErrorCountBadge(
                        label = "Timeout",
                        count = errorCounts[AiErrorCategory.TIMEOUT] ?: 0,
                        modifier = Modifier.weight(1f)
                    )
                    ErrorCountBadge(
                        label = "Quota 429",
                        count = errorCounts[AiErrorCategory.QUOTA] ?: 0,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedButton(
                    onClick = { vm.runTimeoutProbe(lang) },
                    enabled = !isRunning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("run_timeout_probe_button")
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tr(lang, "Thử bắt lỗi Timeout thật (giới hạn 1 ms)", "Test real Timeout handling (1 ms limit)"),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                timeoutProbe?.let { (cat, msg) ->
                    val probeColor = if (cat == AiErrorCategory.TIMEOUT) LabAmber else LabSlate
                    Text(
                        text = "[${cat.label(lang)}] $msg",
                        style = MaterialTheme.typography.bodySmall,
                        color = probeColor
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorCountBadge(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    val active = count > 0
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (active) LabRoseContainer else LabSlateContainer,
        border = BorderStroke(1.dp, if (active) LabRose.copy(alpha = 0.5f) else LabBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = if (active) LabRose else LabTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) LabRose else LabTextMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DiagnosticStepCard(
    stepId: DiagnosticStepId,
    result: DiagnosticStepResult,
    lang: AppLang,
    isBusy: Boolean,
    onRun: () -> Unit
) {
    val statusColor = when (result.status) {
        DiagnosticStepStatus.IDLE -> LabSlate
        DiagnosticStepStatus.RUNNING -> LabCyan
        DiagnosticStepStatus.PASSED -> LabEmerald
        DiagnosticStepStatus.FAILED -> LabRose
    }
    val statusLabel = when (result.status) {
        DiagnosticStepStatus.IDLE -> tr(lang, "CHƯA CHẠY", "NOT RUN")
        DiagnosticStepStatus.RUNNING -> tr(lang, "ĐANG CHẠY…", "RUNNING…")
        DiagnosticStepStatus.PASSED -> tr(lang, "ĐẠT", "PASSED")
        DiagnosticStepStatus.FAILED -> tr(lang, "LỖI", "FAILED")
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = LabCard,
        border = BorderStroke(1.dp, if (result.status == DiagnosticStepStatus.IDLE) LabBorder else statusColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stepId.title(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stepId.description(lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = LabTextMuted
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (result.status != DiagnosticStepStatus.IDLE) {
                val metrics = buildList {
                    if (result.modelUsed.isNotBlank()) {
                        val ver = result.serverModelVersion?.takeIf { it.isNotBlank() && it != result.modelUsed }
                        add(if (ver != null) "${result.modelUsed} ($ver)" else result.modelUsed)
                    }
                    result.latencyMs?.let { add("${it} ms") }
                    result.ttftMs?.let { add("TTFT ${it} ms") }
                    if (result.chunkCount > 0) add("${result.chunkCount} chunks")
                    result.finishReason?.let { add(it) }
                    if (result.errorCategory != AiErrorCategory.NONE) add(result.errorCategory.label(lang))
                }
                if (metrics.isNotEmpty()) {
                    Text(
                        text = metrics.joinToString(" · "),
                        style = MonoTextStyle,
                        color = LabCyan
                    )
                }
                if (result.summary.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (result.status == DiagnosticStepStatus.FAILED) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = LabRose, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                        }
                        Text(
                            text = result.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (result.status == DiagnosticStepStatus.FAILED) LabRose else LabTextSecondary
                        )
                    }
                }
                if (!result.rawErrorDetail.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LabBgDeep,
                        border = BorderStroke(1.dp, LabRose.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = result.rawErrorDetail,
                            style = MonoTextStyle,
                            color = LabRose,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                if (result.responsePreview.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LabBgDeep,
                        border = BorderStroke(1.dp, LabBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = result.responsePreview,
                            style = MonoTextStyle,
                            color = LabTextPrimary,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onRun,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("run_diagnostic_${stepId.name.lowercase()}")
            ) {
                if (result.status == DiagnosticStepStatus.RUNNING) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), color = LabCyan, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(tr(lang, "Đang kiểm tra…", "Testing…"), style = MaterialTheme.typography.labelMedium)
                } else {
                    Text(
                        tr(lang, "Chạy riêng kiểm thử này", "Run this test"),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
