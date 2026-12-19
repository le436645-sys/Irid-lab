package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.AppLang
import com.example.core.attemptAutoSignIn
import com.example.core.onGoogleSignInClicked
import com.example.core.rememberLabFeedback
import com.example.core.tr
import com.example.ui.components.AmbientGalaxyBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.StaggeredEntranceBox
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabBorder
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabCyanContainer
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabRose
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary

@Composable
fun AuthScreen(
    lang: AppLang,
    onToggleLang: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val feedback = rememberLabFeedback()

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var entered by remember { mutableStateOf(false) }

    // Silent auto-sign-in attempt on launch + staggered entrance trigger
    LaunchedEffect(Unit) {
        entered = true
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LabBgDeep)
    ) {
        AmbientGalaxyBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StaggeredEntranceBox(index = 0, visible = entered) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Science, contentDescription = null, tint = LabCyan, modifier = Modifier.size(26.dp))
                        Text(
                            text = "Irid lab",
                            style = MaterialTheme.typography.titleMedium,
                            color = LabCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        onClick = {
                            feedback.tap()
                            onToggleLang()
                        },
                        shape = RoundedCornerShape(50),
                        color = LabCyanContainer,
                        border = BorderStroke(1.dp, LabCyan.copy(alpha = 0.4f)),
                        modifier = Modifier.testTag("auth_lang_toggle")
                    ) {
                        Text(
                            text = if (lang == AppLang.VI) "VI / EN" else "EN / VI",
                            style = MaterialTheme.typography.labelLarge,
                            color = LabCyan,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            StaggeredEntranceBox(index = 1, visible = entered) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_auth_banner),
                        contentDescription = tr(lang, "Phòng thí nghiệm hóa học số", "Digital chemistry laboratory"),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, LabBgDeep.copy(alpha = 0.9f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = tr(lang, "TRẠM NGHIÊN CỨU HÓA HỌC AI", "AI CHEMISTRY WORKSTATION"),
                            style = MaterialTheme.typography.labelSmall,
                            color = LabCyan
                        )
                        Text(
                            text = "Irid lab",
                            style = MaterialTheme.typography.displaySmall,
                            color = LabTextPrimary
                        )
                    }
                }
            }

            StaggeredEntranceBox(index = 2, visible = entered) {
                Text(
                    text = tr(
                        lang,
                        "17 module phân tầng kết hợp tra cứu PubChem thật, tính toán xác định có kiểm thử, phân tích phổ/dữ liệu, mô phỏng chuẩn độ và trợ lý Gemini bảo mật.",
                        "17 tiered modules combining verified PubChem lookup, tested deterministic calculators, spectra/data analysis, titration simulation, and secure Gemini AI."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabTextSecondary
                )
            }

            StaggeredEntranceBox(index = 3, visible = entered) {
                GlassCard {
                    FeatureBullet(Icons.Rounded.CloudDone, LabEmerald, tr(lang, "Cô lập dữ liệu riêng cho từng tài khoản Google (Cloud Firestore)", "Strict per-account data isolation in Cloud Firestore"))
                    Spacer(Modifier.height(10.dp))
                    FeatureBullet(Icons.Rounded.AutoAwesome, LabCyan, tr(lang, "Gemini AI qua Firebase AI Logic — không cần khóa API phía client", "Gemini AI via Firebase AI Logic — zero client-side API keys"))
                    Spacer(Modifier.height(10.dp))
                    FeatureBullet(Icons.Rounded.Biotech, LabCyan, tr(lang, "Minh bạch nguồn gốc: Xác minh / Tính toán / Mô phỏng / AI", "Explicit provenance: Verified / Deterministic / Simulated / AI"))
                    Spacer(Modifier.height(10.dp))
                    FeatureBullet(Icons.Rounded.Security, LabEmerald, tr(lang, "Chỉ cung cấp thiết kế thí nghiệm an toàn, kèm cảnh báo GHS", "Safety-first lab guidance with GHS incompatibility checks"))
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LabRose.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, LabRose.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = LabRose,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            StaggeredEntranceBox(index = 4, visible = entered) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val signInInteraction = remember { MutableInteractionSource() }
                    val signInPressed by signInInteraction.collectIsPressedAsState()
                    val signInScale by animateFloatAsState(
                        targetValue = if (signInPressed) 0.97f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "sign_in_scale"
                    )

                    Button(
                        onClick = {
                            feedback.tap()
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        interactionSource = signInInteraction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LabCyan,
                            contentColor = LabBgDeep
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .scale(signInScale)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = LabBgDeep,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = tr(lang, "Đăng nhập bằng Google", "Sign in with Google"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = tr(
                            lang,
                            "Dữ liệu kho hóa chất, sổ tay ELN, dự án và hội thoại AI của bạn được bảo vệ theo UID riêng biệt bằng quy tắc Firestore.",
                            "Your inventory, ELN records, projects, and AI threads are strictly isolated per UID by Firestore security rules."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = LabTextSecondary.copy(alpha = 0.8f),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureBullet(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
    }
}
