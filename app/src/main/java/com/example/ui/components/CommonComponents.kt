package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppLang
import com.example.core.ModuleCapabilityStatus
import com.example.core.ProvenanceType
import com.example.core.label
import com.example.core.tr
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabAmberContainer
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabBgSurface
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBlueContainer
import com.example.ui.theme.LabBorder
import com.example.ui.theme.LabBorderBright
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
import com.example.ui.theme.LabViolet
import com.example.ui.theme.LabVioletContainer

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = LabBorder,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val bgTop = if (elevated) LabCardElevated else LabCard
    val bgBottom = if (elevated) LabCard else LabBgSurface
    val resolvedBorder = if (borderColor == LabBorder) {
        Brush.verticalGradient(
            listOf(LabBorderBright.copy(alpha = 0.62f), LabBorder.copy(alpha = 0.78f))
        )
    } else {
        Brush.verticalGradient(listOf(borderColor, borderColor.copy(alpha = 0.68f)))
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, resolvedBorder),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(bgTop.copy(alpha = 0.94f), bgBottom.copy(alpha = 0.88f))
                    )
                )
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusBadge(
    status: ModuleCapabilityStatus,
    lang: AppLang,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon) = when (status) {
        ModuleCapabilityStatus.IMPLEMENTED -> Triple(LabEmeraldContainer, LabEmerald, Icons.Rounded.CheckCircle)
        ModuleCapabilityStatus.HYBRID_AI -> Triple(LabCyanContainer, LabCyan, Icons.Rounded.Science)
        ModuleCapabilityStatus.SIMULATION -> Triple(LabAmberContainer, LabAmber, Icons.Rounded.WarningAmber)
        ModuleCapabilityStatus.PENDING_BACKEND -> Triple(LabSlateContainer, LabSlate, Icons.Rounded.Schedule)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
        Text(
            text = status.label(lang),
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun ProvenanceBadge(
    type: ProvenanceType,
    lang: AppLang,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (type) {
        ProvenanceType.VERIFIED_DATABASE -> LabEmeraldContainer to LabEmerald
        ProvenanceType.PUBLISHED_LITERATURE -> LabBlueContainer to LabBlue
        ProvenanceType.DETERMINISTIC_CALC -> LabCyanContainer to LabCyan
        ProvenanceType.SIMULATION -> LabAmberContainer to LabAmber
        ProvenanceType.AI_ASSISTED -> LabVioletContainer to LabViolet
        ProvenanceType.USER_OBSERVATION -> LabSlateContainer to LabTextPrimary
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = type.label(lang),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    status: ModuleCapabilityStatus? = null,
    lang: AppLang = AppLang.VI
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = LabTextPrimary,
                modifier = Modifier.weight(1f)
            )
            if (status != null) {
                Spacer(Modifier.width(8.dp))
                StatusBadge(status, lang)
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(LabCyan, LabEmerald, LabViolet)
                    )
                )
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LabTextSecondary
            )
        }
    }
}

@Composable
fun OfflineBanner(isOnline: Boolean, lang: AppLang) {
    AnimatedVisibility(visible = !isOnline) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LabAmberContainer)
                .border(1.dp, LabAmber.copy(alpha = 0.45f))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = LabAmber, modifier = Modifier.size(18.dp))
            Text(
                text = tr(
                    lang,
                    "Đang ngoại tuyến: AI & PubChem tạm gián đoạn; các bộ tính toán & mô phỏng xác định vẫn hoạt động đầy đủ.",
                    "Offline: AI & PubChem unavailable; deterministic calculators and simulations still work."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = LabAmber
            )
        }
    }
}

@Composable
fun ErrorStateCard(
    message: String,
    lang: AppLang,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, borderColor = LabRose.copy(alpha = 0.55f)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Rounded.ErrorOutline,
                contentDescription = tr(lang, "Lỗi", "Error"),
                tint = LabRose,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr(lang, "Không thể hoàn tất thao tác", "Operation Failed"),
                    style = MaterialTheme.typography.titleSmall,
                    color = LabRose
                )
                Spacer(Modifier.height(4.dp))
                Text(text = message, style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
                if (onRetry != null) {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = LabRoseContainer, contentColor = LabRose),
                        modifier = Modifier.testTag("retry_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr(lang, "Thử lại", "Retry"))
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(LabCyanContainer, LabBlueContainer))),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = LabCyan, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = LabTextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = LabTextMuted,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
fun LoadingBanner(text: String) {
    val infinite = rememberInfiniteTransition(label = "loading_banner_pulse")
    val borderAlpha = infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "loading_border_alpha"
    )
    GlassCard(borderColor = LabCyan.copy(alpha = borderAlpha.value)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = LabCyan, strokeWidth = 2.dp)
            Text(text = text, style = MaterialTheme.typography.bodyMedium, color = LabCyan)
        }
    }
}

@Composable
fun ShareIconButton(
    context: Context,
    title: String,
    body: String,
    contentDescription: String
) {
    IconButton(
        onClick = { shareText(context, title, body) },
        modifier = Modifier.testTag("share_report_button")
    ) {
        Icon(Icons.Rounded.Share, contentDescription = contentDescription, tint = LabCyan, modifier = Modifier.size(20.dp))
    }
}

fun shareText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}

fun readBoundedText(context: Context, uri: Uri, maxChars: Int): String? {
    val stream = context.contentResolver.openInputStream(uri) ?: return null
    return stream.bufferedReader().use { reader ->
        val sb = StringBuilder(minOf(maxChars, 4096))
        val buffer = CharArray(4096)
        while (sb.length < maxChars) {
            val remaining = maxChars - sb.length
            val read = reader.read(buffer, 0, minOf(buffer.size, remaining))
            if (read <= 0) break
            sb.appendRange(buffer, 0, read)
        }
        sb.toString()
    }
}
