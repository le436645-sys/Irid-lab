package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.AppLang
import com.example.core.ModuleCapabilityStatus
import com.example.core.WorkstationModule
import com.example.core.rememberLabFeedback
import com.example.core.tr
import com.example.domain.IncompatibilityChecker
import com.example.ui.components.GlassCard
import com.example.ui.components.StaggeredEntranceBox
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabAmberContainer
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabBorder
import com.example.ui.theme.LabCard
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabCyanContainer
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabRose
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.MonoDataLargeStyle
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.WorkstationViewModel

@Composable
fun DashboardScreen(
    vm: WorkstationViewModel,
    lang: AppLang,
    isOnline: Boolean,
    onNavigate: (WorkstationModule) -> Unit
) {
    val chemState by vm.chemicalsState.collectAsStateWithLifecycle()
    val nbState by vm.notebooksState.collectAsStateWithLifecycle()
    val projState by vm.projectsState.collectAsStateWithLifecycle()
    val calcState by vm.calculationsState.collectAsStateWithLifecycle()

    val chemList = (chemState as? DataUiState.Success)?.data.orEmpty()
    val nbList = (nbState as? DataUiState.Success)?.data.orEmpty()
    val projList = (projState as? DataUiState.Success)?.data.orEmpty()
    val calcList = (calcState as? DataUiState.Success)?.data.orEmpty()
    val incompatWarnings = IncompatibilityChecker.scan(chemList)
    val feedback = rememberLabFeedback()

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val ambientTransition = rememberInfiniteTransition(label = "dashboard_hero_ambient")
    val heroGlowAlpha by ambientTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.58f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_glow_alpha"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StaggeredEntranceBox(index = 0, visible = entered) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    LabCyan.copy(alpha = heroGlowAlpha),
                                    LabEmerald.copy(alpha = heroGlowAlpha * 0.65f),
                                    LabBorder
                                )
                            ),
                            shape = RoundedCornerShape(18.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_lab_hero),
                        contentDescription = tr(lang, "Biểu tượng trạm hóa học", "Chemistry workstation banner"),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(LabBgDeep.copy(alpha = 0.92f), LabBgDeep.copy(alpha = 0.35f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusBadge(ModuleCapabilityStatus.IMPLEMENTED, lang)
                        Text(
                            text = tr(lang, "Irid lab", "Irid lab"),
                            style = MaterialTheme.typography.headlineMedium,
                            color = LabTextPrimary
                        )
                        Text(
                            text = tr(lang, "17 module • Dữ liệu thật Firestore & PubChem", "17 modules • Live Firestore & PubChem"),
                            style = MaterialTheme.typography.bodySmall,
                            color = LabCyan
                        )
                    }
                }
            }
        }

        // Live Firestore metrics
        item {
            StaggeredEntranceBox(index = 1, visible = entered) {
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            label = tr(lang, "Hóa chất kho", "Chemicals"),
                            value = chemList.size.toString(),
                            accent = LabCyan,
                            onClick = {
                                feedback.tap()
                                onNavigate(WorkstationModule.INVENTORY)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = tr(lang, "Ghi chép ELN", "ELN Logs"),
                            value = nbList.size.toString(),
                            accent = LabEmerald,
                            onClick = {
                                feedback.tap()
                                onNavigate(WorkstationModule.NOTEBOOK)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            label = tr(lang, "Dự án NC", "Projects"),
                            value = projList.size.toString(),
                            accent = LabCyan,
                            onClick = {
                                feedback.tap()
                                onNavigate(WorkstationModule.PROJECTS)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = tr(lang, "Phép tính đã lưu", "Saved Calcs"),
                            value = calcList.size.toString(),
                            accent = LabAmber,
                            onClick = {
                                feedback.tap()
                                onNavigate(WorkstationModule.REACTION_ANALYSIS)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Safety alert from real inventory
        if (incompatWarnings.isNotEmpty()) {
            item {
                StaggeredEntranceBox(index = 2, visible = entered) {
                    GlassCard(borderColor = LabRose.copy(alpha = 0.6f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = LabRose)
                            Text(
                                text = tr(
                                    lang,
                                    "Phát hiện ${incompatWarnings.size} cảnh báo tương kỵ lưu trữ trong Kho!",
                                    "${incompatWarnings.size} storage incompatibility warnings found!"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = LabRose
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${incompatWarnings.first().chemicalA} ↔ ${incompatWarnings.first().chemicalB}: ${incompatWarnings.first().reasonVi}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabTextSecondary
                        )
                    }
                }
            }
        }

        // Core quick-access P0 tools
        item {
            StaggeredEntranceBox(index = 3, visible = entered) {
                Column {
                    Text(
                        text = tr(lang, "CÔNG CỤ CỐT LÕI (P0)", "CORE TOOLS (P0)"),
                        style = MaterialTheme.typography.labelSmall,
                        color = LabCyan
                    )
                    Spacer(Modifier.height(8.dp))
                    QuickActionGrid(lang, onNavigate)
                }
            }
        }

        // Service connection status summary
        item {
            StaggeredEntranceBox(index = 4, visible = entered) {
                GlassCard {
                    Text(
                        text = tr(lang, "Trạng thái dịch vụ thực tế", "Live Service Status"),
                        style = MaterialTheme.typography.titleMedium,
                        color = LabTextPrimary
                    )
                    Spacer(Modifier.height(10.dp))
                    ServiceRow("PubChem PUG REST", if (isOnline) tr(lang, "Sẵn sàng (HTTPS)", "Ready (HTTPS)") else tr(lang, "Ngoại tuyến", "Offline"), isOnline)
                    Spacer(Modifier.height(6.dp))
                    ServiceRow("Firebase AI Logic (Gemini)", if (isOnline) tr(lang, "Đã cấu hình App Check", "Configured w/ App Check") else tr(lang, "Ngoại tuyến", "Offline"), isOnline)
                    Spacer(Modifier.height(6.dp))
                    val fsOk = chemState !is DataUiState.Error
                    ServiceRow("Cloud Firestore (Named DB)", if (fsOk) tr(lang, "Đồng bộ theo UID", "Synced per UID") else tr(lang, "Có lỗi đồng bộ", "Sync Error"), fsOk)
                    Spacer(Modifier.height(6.dp))
                    ServiceRow("RDKit / Ketcher / OpenAI Proxy", tr(lang, "Chờ backend riêng", "Pending backend"), false)
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "metric_scale"
    )
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.scale(scale),
        shape = RoundedCornerShape(14.dp),
        color = LabCard,
        border = BorderStroke(1.dp, LabBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = LabTextSecondary, maxLines = 1)
            Spacer(Modifier.height(6.dp))
            Text(text = value, style = MonoDataLargeStyle, color = accent)
        }
    }
}

@Composable
private fun ServiceRow(name: String, detail: String, active: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = name, style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (active) LabEmerald else LabAmber)
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) LabEmerald else LabAmber
            )
        }
    }
}

@Composable
private fun QuickActionGrid(lang: AppLang, onNavigate: (WorkstationModule) -> Unit) {
    val feedback = rememberLabFeedback()
    data class QA(val title: String, val sub: String, val icon: ImageVector, val mod: WorkstationModule, val color: Color)
    val items = listOf(
        QA(tr(lang, "Trợ lý AI", "AI Assistant"), "Gemini", Icons.Rounded.AutoAwesome, WorkstationModule.AI_ASSISTANT, LabCyan),
        QA(tr(lang, "CSDL PubChem", "PubChem DB"), "REST API", Icons.Rounded.Search, WorkstationModule.CHEMICAL_DB, LabEmerald),
        QA(tr(lang, "Phản ứng & pH", "Reactions"), "Gauss / Stoich", Icons.Rounded.Calculate, WorkstationModule.REACTION_ANALYSIS, LabCyan),
        QA(tr(lang, "Phân tích Phổ", "Spectroscopy"), "IR / UV / NMR", Icons.Rounded.GraphicEq, WorkstationModule.SPECTROSCOPY, LabEmerald),
        QA(tr(lang, "Xử lý Dữ liệu", "Data Stats"), "OLS / IQR", Icons.Rounded.ShowChart, WorkstationModule.EXPERIMENTAL_DATA, LabCyan),
        QA(tr(lang, "Chuẩn độ Ảo", "Titration Sim"), tr(lang, "Mô phỏng", "Simulation"), Icons.Rounded.Workspaces, WorkstationModule.VIRTUAL_EXPERIMENTS, LabAmber)
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { qa ->
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val scale by animateFloatAsState(
                        targetValue = if (pressed) 0.96f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "qa_scale_${qa.mod.name}"
                    )
                    Surface(
                        onClick = {
                            feedback.tap()
                            onNavigate(qa.mod)
                        },
                        interactionSource = interaction,
                        shape = RoundedCornerShape(14.dp),
                        color = LabCard,
                        border = BorderStroke(1.dp, LabBorder),
                        modifier = Modifier
                            .weight(1f)
                            .scale(scale)
                            .testTag("qa_${qa.mod.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (qa.color == LabAmber) LabAmberContainer else LabCyanContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(qa.icon, contentDescription = null, tint = qa.color, modifier = Modifier.size(20.dp))
                            }
                            Column {
                                Text(qa.title, style = MaterialTheme.typography.titleSmall, color = LabTextPrimary, maxLines = 1)
                                Text(qa.sub, style = MaterialTheme.typography.labelSmall, color = LabTextMuted, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
