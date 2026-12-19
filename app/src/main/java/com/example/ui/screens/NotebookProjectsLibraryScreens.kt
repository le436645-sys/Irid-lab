package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Dataset
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Topic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLang
import com.example.core.ModuleCapabilityStatus
import com.example.core.ProvenanceType
import com.example.core.WorkstationModule
import com.example.core.tr
import com.example.data.LibraryReference
import com.example.data.NotebookEntry
import com.example.data.ResearchProject
import com.example.data.ResearchStage
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LoadingBanner
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionHeader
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
import com.example.ui.viewmodel.AsyncState
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.WorkstationViewModel

@Composable
fun NotebookScreen(vm: WorkstationViewModel, lang: AppLang) {
    val context = LocalContext.current
    val state by vm.notebooksState.collectAsStateWithLifecycle()
    var showForm by remember { mutableStateOf(false) }

    var code by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var objective by remember { mutableStateOf("") }
    var materials by remember { mutableStateOf("") }
    var observations by remember { mutableStateOf("") }
    var results by remember { mutableStateOf("") }
    var errorNotes by remember { mutableStateOf("") }
    var conclusion by remember { mutableStateOf("") }
    var safety by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Sổ tay Phòng thí nghiệm (ELN)", "Electronic Lab Notebook"),
                subtitle = tr(lang, "Ghi chép cấu trúc chuẩn: mục tiêu, quan sát, kết quả, sai số, an toàn", "Structured experiment records synced per account"),
                status = ModuleCapabilityStatus.IMPLEMENTED,
                lang = lang
            )
            Button(
                onClick = { showForm = !showForm },
                colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(tr(lang, "Tạo bản ghi thí nghiệm mới", "New Experiment Entry"), fontWeight = FontWeight.Bold)
            }
        }

        if (showForm) {
            item {
                GlassCard(borderColor = LabCyan.copy(alpha = 0.5f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(code, { code = it }, label = { Text("Mã TN") }, singleLine = true, modifier = Modifier.weight(0.7f))
                        OutlinedTextField(title, { title = it }, label = { Text(tr(lang, "Tiêu đề *", "Title *")) }, singleLine = true, modifier = Modifier.weight(1.3f))
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(objective, { objective = it }, label = { Text(tr(lang, "Mục tiêu *", "Objective *")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(materials, { materials = it }, label = { Text(tr(lang, "Vật liệu & Nguồn tham khảo", "Materials & Refs")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(observations, { observations = it }, label = { Text(tr(lang, "Quan sát thực nghiệm", "Observations")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(results, { results = it }, label = { Text(tr(lang, "Kết quả", "Results")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(errorNotes, { errorNotes = it }, label = { Text(tr(lang, "Phân tích sai số", "Error Analysis")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(conclusion, { conclusion = it }, label = { Text(tr(lang, "Kết luận", "Conclusion")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(safety, { safety = it }, label = { Text(tr(lang, "Ghi chú an toàn GHS / PPE", "Safety & PPE")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            vm.addNotebook(
                                NotebookEntry(
                                    experimentCode = code,
                                    title = title,
                                    objective = objective,
                                    materials = materials,
                                    observations = observations,
                                    results = results,
                                    errorNotes = errorNotes,
                                    conclusion = conclusion,
                                    safetyNotes = safety
                                )
                            ) {
                                code = ""; title = ""; objective = ""; observations = ""; showForm = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(tr(lang, "Lưu sổ tay ELN", "Save ELN Entry"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        when (state) {
            DataUiState.Loading -> item { LoadingBanner(tr(lang, "Đang tải sổ tay ELN...", "Loading ELN...")) }
            is DataUiState.Error -> item { ErrorStateCard((state as DataUiState.Error).message, lang) }
            is DataUiState.Success -> {
                val list = (state as DataUiState.Success).data
                if (list.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.MenuBook, tr(lang, "Sổ tay ELN trống", "No ELN entries yet"), tr(lang, "Ghi nhận kết quả thí nghiệm thực tế và đính kèm đánh giá an toàn tại đây.", "Record real lab observations, errors, and conclusions here.")) }
                } else {
                    items(list, key = { it.id }) { entry ->
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                ProvenanceBadge(ProvenanceType.USER_OBSERVATION, lang)
                                Row {
                                    IconButton(onClick = {
                                        val report = buildString {
                                            appendLine("BÁO CÁO THÍ NGHIỆM: ${entry.experimentCode} - ${entry.title}")
                                            appendLine("Mục tiêu: ${entry.objective}")
                                            appendLine("Vật liệu: ${entry.materials}")
                                            appendLine("Quan sát: ${entry.observations}")
                                            appendLine("Kết quả: ${entry.results}")
                                            appendLine("Sai số: ${entry.errorNotes}")
                                            appendLine("Kết luận: ${entry.conclusion}")
                                            appendLine("An toàn: ${entry.safetyNotes}")
                                        }
                                        shareText(context, entry.title, report)
                                    }) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Share", tint = LabCyan, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { vm.deleteDoc("notebooks", entry.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = LabRose, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Text("${entry.experimentCode} • ${entry.title}", style = MaterialTheme.typography.titleSmall, color = LabTextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text("${tr(lang, "Mục tiêu", "Objective")}: ${entry.objective}", style = MaterialTheme.typography.bodySmall, color = LabTextSecondary)
                            if (entry.observations.isNotBlank()) Text("${tr(lang, "Quan sát", "Observations")}: ${entry.observations}", style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
                            if (entry.conclusion.isNotBlank()) Text("${tr(lang, "Kết luận", "Conclusion")}: ${entry.conclusion}", style = MaterialTheme.typography.bodySmall, color = LabEmerald)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProjectsScreen(vm: WorkstationViewModel, lang: AppLang) {
    val state by vm.projectsState.collectAsStateWithLifecycle()
    var showForm by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Dự án Nghiên cứu", "Research Projects"),
                subtitle = tr(lang, "Quy trình 8 bước: Câu hỏi → Tài liệu → Thiết kế → An toàn → Thực nghiệm → Dữ liệu → Đặc trưng → Báo cáo", "8-stage scientific workflow synced in Firestore"),
                status = ModuleCapabilityStatus.IMPLEMENTED,
                lang = lang
            )
            Button(
                onClick = { showForm = !showForm },
                colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(tr(lang, "Tạo dự án nghiên cứu", "Create Project"), fontWeight = FontWeight.Bold)
            }
        }

        if (showForm) {
            item {
                GlassCard {
                    OutlinedTextField(title, { title = it }, label = { Text(tr(lang, "Tên dự án *", "Title *")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(question, { question = it }, label = { Text(tr(lang, "Câu hỏi nghiên cứu *", "Research Question *")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(notes, { notes = it }, label = { Text(tr(lang, "Ghi chú", "Notes")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            vm.addProject(ResearchProject(title = title, researchQuestion = question, notes = notes)) {
                                title = ""; question = ""; notes = ""; showForm = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(tr(lang, "Lưu dự án", "Save Project"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        when (state) {
            DataUiState.Loading -> item { LoadingBanner(tr(lang, "Đang tải dự án...", "Loading projects...")) }
            is DataUiState.Error -> item { ErrorStateCard((state as DataUiState.Error).message, lang) }
            is DataUiState.Success -> {
                val list = (state as DataUiState.Success).data
                if (list.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.Topic, tr(lang, "Chưa có dự án nào", "No projects yet"), tr(lang, "Quản lý toàn bộ tiến trình từ ý tưởng đến báo cáo khoa học.", "Track your research question through all 8 stages.")) }
                } else {
                    items(list, key = { it.id }) { proj ->
                        val curStage = ResearchStage.fromRaw(proj.stage)
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.title, style = MaterialTheme.typography.titleMedium, color = LabTextPrimary)
                                    Text(proj.researchQuestion, style = MaterialTheme.typography.bodySmall, color = LabTextSecondary)
                                }
                                IconButton(onClick = { vm.deleteDoc("projects", proj.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = LabRose)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { proj.progressPercent / 100f },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = LabCyan
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("${if (lang == AppLang.VI) curStage.labelVi else curStage.labelEn} • ${proj.progressPercent}%", style = MonoTextStyle, color = LabCyan)
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ResearchStage.entries.forEach { st ->
                                    FilterChip(
                                        selected = curStage == st,
                                        onClick = { vm.advanceProject(proj.id, st) },
                                        label = { Text(if (lang == AppLang.VI) st.labelVi else st.labelEn) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(vm: WorkstationViewModel, lang: AppLang) {
    val state by vm.libraryState.collectAsStateWithLifecycle()
    val aiState by vm.quickAiState.collectAsStateWithLifecycle()
    var showForm by remember { mutableStateOf(false) }

    var title by remember { mutableStateOf("") }
    var authors by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("2025") }
    var doi by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf("Tổng quan") }
    var notes by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = tr(lang, "Thư viện Khoa học", "Scientific Library"),
                subtitle = tr(lang, "Lưu metadata/DOI/ghi chú trên Firestore • Giới hạn: chưa lưu tệp PDF lớn lên Firebase Storage", "Reference metadata & notes in Firestore (PDF cloud storage requires Storage setup)"),
                status = ModuleCapabilityStatus.IMPLEMENTED,
                lang = lang
            )
            Button(
                onClick = { showForm = !showForm },
                colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(tr(lang, "Thêm tài liệu tham khảo", "Add Reference"), fontWeight = FontWeight.Bold)
            }
        }

        if (showForm) {
            item {
                GlassCard {
                    OutlinedTextField(title, { title = it }, label = { Text(tr(lang, "Tiêu đề bài báo / sách *", "Title *")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(authors, { authors = it }, label = { Text(tr(lang, "Tác giả", "Authors")) }, singleLine = true, modifier = Modifier.weight(1.3f))
                        OutlinedTextField(year, { year = it }, label = { Text(tr(lang, "Năm", "Year")) }, singleLine = true, modifier = Modifier.weight(0.7f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(doi, { doi = it }, label = { Text("DOI / URL") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(folder, { folder = it }, label = { Text(tr(lang, "Thư mục", "Folder")) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(notes, { notes = it }, label = { Text(tr(lang, "Tóm tắt / Ghi chú cá nhân", "Personal Notes")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            vm.addLibraryDoc(LibraryReference(title = title, authors = authors, year = year.toIntOrNull() ?: 2025, doi = doi, folder = folder.ifBlank { "Chung" }, notes = notes)) {
                                title = ""; authors = ""; doi = ""; notes = ""; showForm = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(tr(lang, "Lưu tài liệu", "Save Reference"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        when (val ai = aiState) {
            AsyncState.Loading -> item { LoadingBanner(tr(lang, "AI đang tóm tắt ghi chú...", "Summarizing notes...")) }
            is AsyncState.Error -> item { ErrorStateCard(ai.message, lang) }
            is AsyncState.Success -> item {
                GlassCard(borderColor = LabCyan.copy(alpha = 0.5f)) {
                    ProvenanceBadge(ProvenanceType.AI_ASSISTED, lang)
                    Spacer(Modifier.height(6.dp))
                    Text(ai.data, style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
                }
            }
            AsyncState.Idle -> {}
        }

        when (state) {
            DataUiState.Loading -> item { LoadingBanner(tr(lang, "Đang tải thư viện...", "Loading library...")) }
            is DataUiState.Error -> item { ErrorStateCard((state as DataUiState.Error).message, lang) }
            is DataUiState.Success -> {
                val list = (state as DataUiState.Success).data
                if (list.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.Dataset, tr(lang, "Thư viện trống", "Library is empty"), tr(lang, "Lưu DOI và ghi chú cá nhân của các bài báo đã xác minh (không tự bịa trích dẫn).", "Save verified DOIs and notes here (no fabricated citations).")) }
                } else {
                    items(list, key = { it.id }) { doc ->
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(doc.title, style = MaterialTheme.typography.titleSmall, color = LabTextPrimary)
                                    Text("${doc.authors.ifBlank { "—" }} (${doc.year}) • [${doc.folder}]", style = MaterialTheme.typography.labelSmall, color = LabCyan)
                                    if (doc.doi.isNotBlank()) Text("DOI: ${doc.doi}", style = MonoTextStyle, color = LabTextMuted)
                                    if (doc.notes.isNotBlank()) Text(doc.notes, style = MaterialTheme.typography.bodySmall, color = LabTextSecondary)
                                }
                                IconButton(onClick = { vm.deleteDoc("library", doc.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = LabRose)
                                }
                            }
                            if (doc.notes.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(onClick = {
                                    vm.runQuickAiAnalysis(lang, "Tóm tắt ngắn gọn các ý chính từ ghi chú tài liệu sau (KHÔNG bịa thêm thông tin ngoài văn bản cung cấp):\nTiêu đề: ${doc.title}\nNội dung: ${doc.notes}")
                                }) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(tr(lang, "Tóm tắt ghi chú (AI)", "Summarize Notes"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExperimentalLabScreen(
    vm: WorkstationViewModel,
    lang: AppLang,
    onNavigate: (WorkstationModule) -> Unit
) {
    val context = LocalContext.current
    val aiState by vm.quickAiState.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var objective by remember { mutableStateOf("") }
    var indepVar by remember { mutableStateOf("") }
    var depVar by remember { mutableStateOf("") }
    var controlVar by remember { mutableStateOf("") }
    var observation by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                vm.runQuickAiAnalysis(
                    lang,
                    "Quan sát ảnh thí nghiệm hóa học (màu sắc, kết tủa, tách lớp, tinh thể, bọt khí). KHÔNG kết luận chắc chắn danh tính chất chỉ từ ảnh chụp; luôn gắn nhãn [Dự đoán/Gợi ý AI] và nêu các kiểm chứng cần thiết.",
                    bmp
                )
            } catch (e: Exception) {
                vm.showFeedback("Lỗi đọc ảnh: ${e.localizedMessage}", isError = true)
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
                title = tr(lang, "Trợ lý Thí nghiệm", "Experimental Lab Assistant"),
                subtitle = tr(lang, "Thiết kế biến số an toàn, phân tích ảnh quan sát & chuyển thẳng sang Sổ tay ELN", "Safe variable design, observation photo AI & direct ELN logging"),
                status = ModuleCapabilityStatus.HYBRID_AI,
                lang = lang
            )
        }
        item {
            GlassCard {
                Text(tr(lang, "1. Thiết kế thí nghiệm & biến số", "1. Experiment & Variable Design"), style = MaterialTheme.typography.titleSmall, color = LabCyan)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(title, { title = it }, label = { Text(tr(lang, "Tên thí nghiệm", "Experiment Title")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(objective, { objective = it }, label = { Text(tr(lang, "Mục tiêu nghiên cứu", "Objective")) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(indepVar, { indepVar = it }, label = { Text(tr(lang, "Biến độc lập", "Independent Variable")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(depVar, { depVar = it }, label = { Text(tr(lang, "Biến phụ thuộc", "Dependent Variable")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(controlVar, { controlVar = it }, label = { Text(tr(lang, "Biến kiểm soát / Đối chứng", "Control Variables")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(observation, { observation = it }, label = { Text(tr(lang, "Quan sát thực tế", "Observations")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr(lang, "Ảnh quan sát", "Photo AI"), maxLines = 1)
                    }
                    Button(
                        onClick = {
                            vm.runQuickAiAnalysis(
                                lang,
                                """
                                Đánh giá thiết kế thí nghiệm sau ở mức giáo dục/nghiên cứu AN TOÀN:
                                Tên: $title
                                Mục tiêu: $objective
                                Biến độc lập: $indepVar | Biến phụ thuộc: $depVar | Kiểm soát: $controlVar
                                Quan sát: $observation
                                Hãy phân tích: tính khả thi, nguồn sai số tiềm ẩn, kiểm soát chất lượng, và PPE/an toàn GHS cần lưu ý. KHÔNG đưa thao tác nguy hiểm.
                                """.trimIndent()
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LabCyan, contentColor = LabBgDeep),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Biotech, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr(lang, "Đánh giá (AI)", "Review (AI)"), maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        vm.addNotebook(
                            NotebookEntry(
                                title = title.ifBlank { "Thí nghiệm mới" },
                                objective = objective.ifBlank { "Chưa ghi mục tiêu" },
                                materials = "Biến độc lập: $indepVar | Phụ thuộc: $depVar | Kiểm soát: $controlVar",
                                observations = observation,
                                safetyNotes = "Kiểm tra SDS và PPE đầy đủ trước khi thực hiện."
                            )
                        ) { onNavigate(WorkstationModule.NOTEBOOK) }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(tr(lang, "Lưu thành bản ghi Sổ tay ELN", "Save to ELN Notebook"))
                }
            }
        }
        item {
            Text(
                tr(lang, "Cảnh báo: Không kết luận chắc chắn danh tính hóa chất chỉ từ ảnh chụp hiện tượng.", "Safety note: Never definitively identify an unknown substance from a photo alone."),
                style = MaterialTheme.typography.bodySmall,
                color = LabAmber
            )
        }
        when (val ai = aiState) {
            AsyncState.Loading -> item { LoadingBanner(tr(lang, "AI đang đánh giá thí nghiệm...", "AI reviewing experiment...")) }
            is AsyncState.Error -> item { ErrorStateCard(ai.message, lang) }
            is AsyncState.Success -> item {
                GlassCard(borderColor = LabCyan.copy(alpha = 0.5f)) {
                    ProvenanceBadge(ProvenanceType.AI_ASSISTED, lang)
                    Spacer(Modifier.height(6.dp))
                    Text(ai.data, style = MaterialTheme.typography.bodySmall, color = LabTextPrimary)
                }
            }
            AsyncState.Idle -> {}
        }
    }
}
