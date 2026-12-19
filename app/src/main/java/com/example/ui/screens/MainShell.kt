package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Dataset
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.ModelTraining
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Topic
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLang
import com.example.core.ModuleGroup
import com.example.core.WorkstationModule
import com.example.core.rememberLabFeedback
import com.example.core.title
import com.example.core.tr
import com.example.ui.components.AmbientGalaxyBackdrop
import com.example.ui.components.OfflineBanner
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabBgSurface
import com.example.ui.theme.LabBorder
import com.example.ui.theme.LabCard
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabCyanContainer
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabRose
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.LabViolet
import com.example.ui.viewmodel.WorkstationViewModel

fun moduleIcon(m: WorkstationModule): ImageVector = when (m) {
    WorkstationModule.DASHBOARD -> Icons.Rounded.Dashboard
    WorkstationModule.AI_ASSISTANT -> Icons.Rounded.AutoAwesome
    WorkstationModule.EXPERIMENTAL_LAB -> Icons.Rounded.Biotech
    WorkstationModule.SYNTHESIS_RESEARCH -> Icons.Rounded.Science
    WorkstationModule.CHEMICAL_DB -> Icons.Rounded.Search
    WorkstationModule.MOLECULAR_LAB -> Icons.Rounded.Hub
    WorkstationModule.REACTION_ANALYSIS -> Icons.Rounded.Calculate
    WorkstationModule.SPECTROSCOPY -> Icons.Rounded.GraphicEq
    WorkstationModule.EXPERIMENTAL_DATA -> Icons.Rounded.ShowChart
    WorkstationModule.INVENTORY -> Icons.Rounded.Inventory2
    WorkstationModule.EQUIPMENT -> Icons.Rounded.PrecisionManufacturing
    WorkstationModule.NOTEBOOK -> Icons.Rounded.MenuBook
    WorkstationModule.LIBRARY -> Icons.Rounded.Dataset
    WorkstationModule.VIRTUAL_EXPERIMENTS -> Icons.Rounded.Workspaces
    WorkstationModule.PROJECTS -> Icons.Rounded.Topic
    WorkstationModule.AI_SETTINGS -> Icons.Rounded.ModelTraining
    WorkstationModule.APP_SETTINGS -> Icons.Rounded.Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShell(
    vm: WorkstationViewModel,
    userEmail: String,
    userDisplayName: String,
    lang: AppLang,
    isOnline: Boolean,
    onToggleLang: () -> Unit,
    onSignedOut: () -> Unit
) {
    var activeModule by remember { mutableStateOf(WorkstationModule.DASHBOARD) }
    var showHubSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val feedback by vm.feedbackMessage.collectAsStateWithLifecycle()

    LaunchedEffect(feedback) {
        feedback?.let { (msg, _) ->
            snackbarHostState.showSnackbar(msg)
            vm.clearFeedback()
        }
    }

    BackHandler(enabled = activeModule != WorkstationModule.DASHBOARD) {
        activeModule = WorkstationModule.DASHBOARD
    }

    val primaryTabs = listOf(
        WorkstationModule.DASHBOARD,
        WorkstationModule.AI_ASSISTANT,
        WorkstationModule.CHEMICAL_DB,
        WorkstationModule.REACTION_ANALYSIS
    )

    val feedbackHost = rememberLabFeedback()
    val navigate: (WorkstationModule) -> Unit = { m ->
        if (activeModule != m || showHubSheet) {
            feedbackHost.tap()
        }
        activeModule = m
        showHubSheet = false
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(LabBgDeep)) {
        val isWide = maxWidth >= 700.dp
        val statusPulse = rememberInfiniteTransition(label = "top_status_pulse")
        val statusDotAlpha by statusPulse.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "status_dot_alpha"
        )

        AmbientGalaxyBackdrop()

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = LabCard,
                        contentColor = LabTextPrimary,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = LabBgSurface.copy(alpha = 0.92f),
                            titleContentColor = LabTextPrimary
                        ),
                        title = {
                            Column {
                                Text(
                                    text = activeModule.title(lang),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .alpha(statusDotAlpha)
                                            .clip(CircleShape)
                                            .background(if (isOnline) LabEmerald else LabRose)
                                    )
                                    Text(
                                        text = "Irid lab • ${activeModule.number}/17",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOnline) LabEmerald else LabRose
                                    )
                                }
                            }
                        },
                        actions = {
                            Surface(
                                onClick = {
                                    feedbackHost.tap()
                                    onToggleLang()
                                },
                                shape = RoundedCornerShape(50),
                                color = LabCyanContainer,
                                border = BorderStroke(1.dp, LabCyan.copy(alpha = 0.4f)),
                                modifier = Modifier.padding(end = 6.dp).testTag("lang_toggle_button")
                            ) {
                                Text(
                                    text = if (lang == AppLang.VI) "VI" else "EN",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LabCyan,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    feedbackHost.tap()
                                    showHubSheet = true
                                },
                                modifier = Modifier.testTag("open_module_hub_button")
                            ) {
                                Icon(
                                    Icons.Rounded.GridView,
                                    contentDescription = tr(lang, "Mở 17 module", "Open 17 modules"),
                                    tint = LabCyan
                                )
                            }
                        }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        LabCyan.copy(alpha = 0.42f),
                                        LabViolet.copy(alpha = 0.35f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
            },
            bottomBar = {
                if (!isWide) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            LabCyan.copy(alpha = 0.30f),
                                            LabEmerald.copy(alpha = 0.25f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        NavigationBar(
                            containerColor = LabBgSurface.copy(alpha = 0.94f),
                            windowInsets = WindowInsets.navigationBars
                        ) {
                        primaryTabs.forEach { tab ->
                            val selected = activeModule == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigate(tab) },
                                icon = { Icon(moduleIcon(tab), contentDescription = tab.title(lang)) },
                                label = {
                                    Text(
                                        text = when (tab) {
                                            WorkstationModule.DASHBOARD -> tr(lang, "Tổng quan", "Home")
                                            WorkstationModule.AI_ASSISTANT -> tr(lang, "Trợ lý AI", "AI")
                                            WorkstationModule.CHEMICAL_DB -> tr(lang, "Tra cứu", "DB")
                                            WorkstationModule.REACTION_ANALYSIS -> tr(lang, "Phản ứng", "Lab")
                                            else -> tab.title(lang)
                                        },
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = LabBgDeep,
                                    selectedTextColor = LabCyan,
                                    indicatorColor = LabCyan,
                                    unselectedIconColor = LabTextSecondary,
                                    unselectedTextColor = LabTextMuted
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                        NavigationBarItem(
                            selected = activeModule !in primaryTabs,
                            onClick = {
                                feedbackHost.tap()
                                showHubSheet = true
                            },
                            icon = { Icon(Icons.Rounded.GridView, contentDescription = "17 Modules") },
                            label = { Text(tr(lang, "17 mục", "More"), maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = LabBgDeep,
                                selectedTextColor = LabCyan,
                                indicatorColor = LabCyan,
                                unselectedIconColor = LabTextSecondary,
                                unselectedTextColor = LabTextMuted
                            ),
                            modifier = Modifier.testTag("nav_more_hub")
                        )
                    }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWide) {
                    NavigationRail(
                        containerColor = LabBgSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(8.dp))
                        primaryTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = activeModule == tab,
                                onClick = { navigate(tab) },
                                icon = { Icon(moduleIcon(tab), contentDescription = tab.title(lang)) },
                                label = { Text(tab.title(lang), maxLines = 1) }
                            )
                        }
                        NavigationRailItem(
                            selected = activeModule !in primaryTabs,
                            onClick = {
                                feedbackHost.tap()
                                showHubSheet = true
                            },
                            icon = { Icon(Icons.Rounded.GridView, contentDescription = "17 Modules") },
                            label = { Text("17", maxLines = 1) }
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    OfflineBanner(isOnline = isOnline, lang = lang)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 840.dp)
                    ) {
                        AnimatedContent(
                            targetState = activeModule,
                            transitionSpec = {
                                (fadeIn(tween(240)) + slideInVertically(
                                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                                    initialOffsetY = { 18 }
                                )) togetherWith fadeOut(tween(140))
                            },
                            label = "module_switch"
                        ) { mod ->
                            when (mod) {
                                WorkstationModule.DASHBOARD -> DashboardScreen(vm, lang, isOnline, navigate)
                                WorkstationModule.AI_ASSISTANT -> AiAssistantScreen(vm, lang)
                                WorkstationModule.CHEMICAL_DB -> ChemicalDatabaseScreen(vm, lang, onOpenSynthesis = { navigate(WorkstationModule.SYNTHESIS_RESEARCH) })
                                WorkstationModule.REACTION_ANALYSIS -> ReactionAnalysisScreen(vm, lang)
                                WorkstationModule.SPECTROSCOPY -> SpectroscopyScreen(vm, lang)
                                WorkstationModule.EXPERIMENTAL_DATA -> ExperimentalDataScreen(vm, lang)
                                WorkstationModule.VIRTUAL_EXPERIMENTS -> VirtualExperimentsScreen(vm, lang)
                                WorkstationModule.INVENTORY -> InventoryScreen(vm, lang)
                                WorkstationModule.EQUIPMENT -> EquipmentScreen(vm, lang)
                                WorkstationModule.NOTEBOOK -> NotebookScreen(vm, lang)
                                WorkstationModule.PROJECTS -> ProjectsScreen(vm, lang)
                                WorkstationModule.LIBRARY -> LibraryScreen(vm, lang)
                                WorkstationModule.EXPERIMENTAL_LAB -> ExperimentalLabScreen(vm, lang, navigate)
                                WorkstationModule.SYNTHESIS_RESEARCH -> SynthesisResearchScreen(vm, lang)
                                WorkstationModule.MOLECULAR_LAB -> MolecularLabScreen(vm, lang)
                                WorkstationModule.AI_SETTINGS -> AiSettingsScreen(vm, lang)
                                WorkstationModule.APP_SETTINGS -> AppSettingsScreen(vm, userEmail, userDisplayName, lang, isOnline, onToggleLang, onSignedOut)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHubSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHubSheet = false },
            sheetState = sheetState,
            containerColor = LabBgSurface,
            contentColor = LabTextPrimary
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(
                    text = tr(lang, "Trung tâm 17 Module phân tầng", "17 Tiered Workstation Modules"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = LabTextPrimary
                )
                Text(
                    text = tr(lang, "Nhãn trạng thái phản ánh chính xác mức độ triển khai thực tế", "Status badges accurately reflect live implementation state"),
                    style = MaterialTheme.typography.bodySmall,
                    color = LabTextSecondary
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(460.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModuleGroup.entries.forEach { group ->
                        item(key = "hdr_${group.name}") {
                            Text(
                                text = group.title(lang).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = LabCyan,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                            )
                        }
                        val mods = WorkstationModule.entries.filter { it.group == group }.sortedBy { it.number }
                        items(mods, key = { it.name }) { m ->
                            val isSelected = activeModule == m
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) LabCyanContainer else LabCard,
                                border = BorderStroke(1.dp, if (isSelected) LabCyan else LabBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { navigate(m) }
                                    .testTag(m.testTag)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isSelected) LabCyan else LabBgDeep),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            moduleIcon(m),
                                            contentDescription = null,
                                            tint = if (isSelected) LabBgDeep else LabCyan,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${m.number}. ${m.title(lang)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = LabTextPrimary
                                        )
                                    }
                                    StatusBadge(m.status, lang)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}
