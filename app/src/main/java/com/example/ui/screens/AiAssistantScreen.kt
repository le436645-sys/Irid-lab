package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AiResponseLength
import com.example.core.AppLang
import com.example.core.ModuleCapabilityStatus
import com.example.core.ProvenanceType
import com.example.core.tr
import com.example.data.AiChatMode
import com.example.data.TruncationReason
import com.example.domain.LatexChemistryFormatter
import com.example.ui.components.AiConnectionStatusPill
import com.example.ui.components.ChemistryMarkdownContent
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.GeminiDiagnosticsPanel
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.StatusBadge
import com.example.ui.components.readBoundedText
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabAmberContainer
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabBorder
import com.example.ui.theme.LabCard
import com.example.ui.theme.LabCardElevated
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabCyanContainer
import com.example.ui.theme.LabRose
import com.example.ui.theme.LabRoseContainer
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.WorkstationViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    vm: WorkstationViewModel,
    lang: AppLang
) {
    val context = LocalContext.current
    val messages by vm.chatMessages.collectAsStateWithLifecycle()
    val isStreaming by vm.chatStreaming.collectAsStateWithLifecycle()
    val chatError by vm.chatError.collectAsStateWithLifecycle()
    val mode by vm.chatMode.collectAsStateWithLifecycle()
    val responseLength by vm.responseLength.collectAsStateWithLifecycle()
    val threadsState by vm.aiThreadsState.collectAsStateWithLifecycle()
    val connectionStatus by vm.aiConnectionStatus.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf("") }
    var attachedImage by remember { mutableStateOf<Bitmap?>(null) }
    var attachedFileText by remember { mutableStateOf<String?>(null) }
    var attachedFileName by remember { mutableStateOf<String?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val lastMsgLength = messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(messages.size, lastMsgLength, chatError) {
        val total = messages.size + if (!chatError.isNullOrBlank()) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { d, info, _ ->
                        // MUST use ALLOCATOR_SOFTWARE so Firebase AI Logic can compress the bitmap without crashing
                        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val maxDim = 1024
                        val w = info.size.width
                        val h = info.size.height
                        if (w > maxDim || h > maxDim) {
                            val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                            d.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                val safeBmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && decoded.config == Bitmap.Config.HARDWARE) {
                    decoded.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    decoded
                }
                attachedImage = scaleDownIfNeeded(safeBmp, 1024)
            } catch (e: Exception) {
                vm.showFeedback(
                    tr(lang, "Không thể đọc ảnh: ${e.localizedMessage ?: "lỗi định dạng"}", "Unable to read image: ${e.localizedMessage ?: "format error"}"),
                    isError = true
                )
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val content = readBoundedText(context, uri, 12_000)
                if (!content.isNullOrBlank()) {
                    attachedFileText = content
                    attachedFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "data.txt"
                } else {
                    vm.showFeedback(tr(lang, "Tệp đính kèm đang trống.", "Attached file is empty."), isError = true)
                }
            } catch (e: Exception) {
                vm.showFeedback(
                    tr(lang, "Không thể đọc tệp: ${e.localizedMessage ?: "lỗi truy cập"}", "Unable to read file: ${e.localizedMessage ?: "access error"}"),
                    isError = true
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        // Status & history bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatusBadge(ModuleCapabilityStatus.IMPLEMENTED, lang)
            Row {
                IconButton(onClick = { vm.startNewChat() }, modifier = Modifier.testTag("ai_new_chat_button")) {
                    Icon(Icons.Rounded.Add, contentDescription = tr(lang, "Hội thoại mới", "New chat"), tint = LabCyan)
                }
                IconButton(onClick = { showHistory = true }, modifier = Modifier.testTag("ai_history_button")) {
                    Icon(Icons.Rounded.History, contentDescription = tr(lang, "Lịch sử hội thoại", "History"), tint = LabCyan)
                }
            }
        }

        // Live real connection status strip (starts honestly at UNVERIFIED)
        AiConnectionStatusPill(
            status = connectionStatus,
            lang = lang,
            onOpenDiagnostics = { showDiagnostics = true }
        )

        Spacer(Modifier.height(6.dp))

        // Response length selector (persisted in DataStore; default: Concise)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LabCard)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AiResponseLength.entries.forEach { len ->
                val selected = responseLength == len
                Surface(
                    onClick = { vm.setResponseLength(len) },
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) LabCyanContainer else LabCard,
                    border = if (selected) BorderStroke(1.dp, LabCyan.copy(alpha = 0.55f)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_length_${len.code}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                        Text(
                            text = len.label(lang),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) LabCyan else LabTextSecondary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Specialty mode chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiChatMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { vm.setChatMode(m) },
                    label = { Text(if (lang == AppLang.VI) m.labelVi else m.labelEn, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LabCyanContainer,
                        selectedLabelColor = LabCyan
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AutoAwesome,
                        title = tr(lang, "Trợ lý AI Hóa học (Gemini)", "AI Chemistry Assistant (Gemini)"),
                        description = tr(
                            lang,
                            "Mặc định trả lời ngắn gọn, đi thẳng vào vấn đề, tự động hiển thị Markdown, LaTeX và công thức hóa học chuẩn (H₂SO₄, SO₄²⁻, IO₃⁻). Chuyển sang Tiêu chuẩn hoặc Chuyên sâu ở thanh phía trên khi cần.",
                            "Answers concisely by default and renders Markdown, LaTeX, and chemical formulas cleanly (H₂SO₄, SO₄²⁻, IO₃⁻). Switch to Standard or Detailed above anytime."
                        )
                    )
                }
                item {
                    val samples = if (lang == AppLang.VI) {
                        listOf(
                            "KI có công thức hóa học là gì?",
                            "Tính số mol của 9,8 g H₂SO₄.",
                            "Giải thích sự khác nhau giữa iodide và iodate.",
                            "Phân tích một phổ IR."
                        )
                    } else {
                        listOf(
                            "What is the chemical formula of potassium iodide?",
                            "Calculate moles in 9.8 g of H₂SO₄.",
                            "Explain the difference between iodide and iodate.",
                            "Analyze an IR spectrum."
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = tr(lang, "Gợi ý thử nhanh:", "Quick prompts:"),
                            style = MaterialTheme.typography.labelSmall,
                            color = LabTextMuted,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        samples.forEachIndexed { idx, promptText ->
                            Surface(
                                onClick = {
                                    if (!isStreaming) {
                                        vm.sendChatMessage(lang, promptText)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = LabCard,
                                border = BorderStroke(1.dp, LabBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_quick_prompt_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = LabCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = promptText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LabTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            itemsIndexed(messages) { idx, bubble ->
                val isUser = bubble.role == "user"
                val isActiveLast = !isUser && isStreaming && idx == messages.lastIndex
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (isUser) 16.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 16.dp
                        ),
                        color = if (isUser) LabCyanContainer else LabCard,
                        border = BorderStroke(1.dp, if (isUser) LabCyan.copy(alpha = 0.4f) else LabBorder),
                        modifier = Modifier.fillMaxWidth(if (isUser) 0.85f else 0.96f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (!isUser) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        ProvenanceBadge(ProvenanceType.AI_ASSISTED, lang)
                                    }
                                    if (bubble.text.isNotBlank() && !isActiveLast) {
                                        IconButton(
                                            onClick = {
                                                copyPlainChemistry(context, bubble.text)
                                                vm.showFeedback(tr(lang, "Đã sao chép nội dung.", "Copied to clipboard."))
                                            },
                                            modifier = Modifier.testTag("ai_copy_message_$idx")
                                        ) {
                                            Icon(
                                                Icons.Rounded.ContentCopy,
                                                contentDescription = tr(lang, "Sao chép", "Copy"),
                                                tint = LabTextSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }

                            if (bubble.text.isEmpty() && isActiveLast) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = LabCyan, strokeWidth = 2.dp)
                                    Text(
                                        text = tr(lang, "Đang tạo câu trả lời...", "Generating response..."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LabTextSecondary
                                    )
                                }
                            } else {
                                ChemistryMarkdownContent(
                                    markdown = bubble.text,
                                    baseStyle = MaterialTheme.typography.bodyMedium,
                                    textColor = LabTextPrimary
                                )
                                if (isActiveLast) {
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(12.dp), color = LabCyan, strokeWidth = 1.5.dp)
                                        Text(
                                            tr(lang, "Đang nhận...", "Streaming..."),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LabCyan
                                        )
                                    }
                                }
                            }

                            // Explicit truncation / interruption notice
                            if (bubble.truncationReason != TruncationReason.NONE && !isUser) {
                                Spacer(Modifier.height(8.dp))
                                val isMaxTokens = bubble.truncationReason == TruncationReason.MAX_TOKENS
                                val isBlocked = bubble.truncationReason == TruncationReason.BLOCKED
                                val bg = if (isMaxTokens || isBlocked) LabAmberContainer else LabRoseContainer
                                val fg = if (isMaxTokens || isBlocked) LabAmber else LabRose
                                val notice = when (bubble.truncationReason) {
                                    TruncationReason.MAX_TOKENS -> tr(
                                        lang,
                                        "Câu trả lời đã chạm giới hạn độ dài.",
                                        "Response reached token limit."
                                    )
                                    TruncationReason.BLOCKED -> tr(
                                        lang,
                                        "Phản hồi bị dừng do bộ lọc an toàn.",
                                        "Response stopped due to safety policy."
                                    )
                                    TruncationReason.INTERRUPTED -> tr(
                                        lang,
                                        "Câu trả lời bị gián đoạn giữa chừng (chưa hoàn tất).",
                                        "Response was interrupted before finishing."
                                    )
                                    TruncationReason.NONE -> ""
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                                        Text(notice, style = MaterialTheme.typography.labelSmall, color = fg)
                                    }
                                    if (isMaxTokens && idx == messages.lastIndex && !isStreaming) {
                                        TextButton(
                                            onClick = { vm.continueTruncatedResponse(lang) },
                                            modifier = Modifier.testTag("ai_continue_button")
                                        ) {
                                            Text(tr(lang, "Tiếp tục", "Continue"), color = LabCyan, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (!chatError.isNullOrBlank()) {
                item {
                    ErrorStateCard(
                        message = chatError.orEmpty(),
                        lang = lang,
                        onRetry = { vm.retryLastChatMessage(lang) }
                    )
                }
            }
        }

        // Attachment chips
        if (attachedImage != null || attachedFileName != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (attachedImage != null) {
                    AttachmentChip(tr(lang, "Ảnh đính kèm", "Image attached")) { attachedImage = null }
                }
                if (attachedFileName != null) {
                    AttachmentChip(attachedFileName.orEmpty()) {
                        attachedFileName = null
                        attachedFileText = null
                    }
                }
            }
        }

        // Input composer
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LabCardElevated,
            border = BorderStroke(1.dp, LabBorder),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.testTag("ai_attach_image_button")
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = tr(lang, "Chọn ảnh", "Pick image"), tint = LabCyan)
                }
                IconButton(
                    onClick = {
                        filePicker.launch(arrayOf("text/plain", "text/csv", "text/*"))
                    },
                    modifier = Modifier.testTag("ai_attach_file_button")
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = tr(lang, "Đính kèm CSV/TXT", "Attach CSV/TXT"), tint = LabCyan)
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = {
                        Text(tr(lang, "Hỏi ngắn gọn về hóa học...", "Ask a chemistry question..."), color = LabTextMuted)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LabBgDeep.copy(alpha = 0f),
                        unfocusedBorderColor = LabBgDeep.copy(alpha = 0f),
                        focusedTextColor = LabTextPrimary,
                        unfocusedTextColor = LabTextPrimary
                    ),
                    maxLines = 4,
                    modifier = Modifier.weight(1f).testTag("ai_prompt_input")
                )
                if (isStreaming) {
                    IconButton(
                        onClick = { vm.stopChatStreaming() },
                        modifier = Modifier.testTag("ai_stop_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = tr(lang, "Dừng", "Stop"), tint = LabRose)
                    }
                } else {
                    IconButton(
                        enabled = input.isNotBlank() || attachedImage != null || !attachedFileText.isNullOrBlank(),
                        onClick = {
                            vm.sendChatMessage(lang, input, attachedImage, attachedFileText, attachedFileName)
                            input = ""
                            attachedImage = null
                            attachedFileText = null
                            attachedFileName = null
                        },
                        modifier = Modifier.testTag("ai_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = tr(lang, "Gửi", "Send"), tint = LabCyan)
                    }
                }
            }
        }
    }

    if (showHistory) {
        ModalBottomSheet(
            onDismissRequest = { showHistory = false },
            containerColor = LabCard
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(tr(lang, "Lịch sử hội thoại (Firestore)", "Chat History (Firestore)"), style = MaterialTheme.typography.titleLarge, color = LabTextPrimary)
                Spacer(Modifier.height(10.dp))
                when (val s = threadsState) {
                    is DataUiState.Success -> {
                        if (s.data.isEmpty()) {
                            Text(tr(lang, "Chưa có hội thoại nào được lưu.", "No saved threads yet."), color = LabTextSecondary)
                        } else {
                            LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(s.data, key = { _, t -> t.id }) { _, thread ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = LabBgDeep,
                                        border = BorderStroke(1.dp, LabBorder),
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            vm.loadThread(thread)
                                            showHistory = false
                                        }
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(thread.title, style = MaterialTheme.typography.titleSmall, color = LabTextPrimary, maxLines = 1)
                                            Text(thread.mode, style = MaterialTheme.typography.labelSmall, color = LabTextMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    is DataUiState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error)
                    DataUiState.Loading -> CircularProgressIndicator(color = LabCyan)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showDiagnostics) {
        ModalBottomSheet(
            onDismissRequest = { showDiagnostics = false },
            containerColor = LabCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                GeminiDiagnosticsPanel(vm = vm, lang = lang)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
    val w = bmp.width
    val h = bmp.height
    if (w <= maxDim && h <= maxDim) return bmp
    val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
    val nw = (w * scale).toInt().coerceAtLeast(1)
    val nh = (h * scale).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bmp, nw, nh, true)
}

private fun copyPlainChemistry(context: Context, markdown: String) {
    val clean = LatexChemistryFormatter.toPlainChemistryUnicode(markdown)
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Irid lab AI", clean))
}

@Composable
private fun AttachmentChip(label: String, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(LabCyanContainer)
            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = LabCyan, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = onRemove) {
            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = LabCyan, modifier = Modifier.size(16.dp))
        }
    }
}
