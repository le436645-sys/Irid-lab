package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AiModelPreference
import com.example.core.AiResponseLength
import com.example.core.AppLang
import com.example.core.LabSoundEffects
import com.example.core.LanguagePreferences
import com.example.data.ALL_CONFIGURED_MODELS
import com.example.data.AiChatMode
import com.example.data.AiConnectionState
import com.example.data.AiConnectionStatus
import com.example.data.AiErrorCategory
import com.example.data.AiRepository
import com.example.data.AiThread
import com.example.data.BACKUP_MODEL_ID
import com.example.data.CalculationRecord
import com.example.data.ChemicalItem
import com.example.data.DiagnosticStepId
import com.example.data.DiagnosticStepResult
import com.example.data.DiagnosticStepStatus
import com.example.data.EquipmentStatus
import com.example.data.LabEquipment
import com.example.data.LabRepository
import com.example.data.LibraryReference
import com.example.data.ModelProbeResult
import com.example.data.NotebookEntry
import com.example.data.PRIMARY_MODEL_ID
import com.example.data.PubChemRepository
import com.example.data.PubChemSearchType
import com.example.data.ResearchProject
import com.example.data.ResearchStage
import com.example.data.SynthesisReport
import com.example.data.TruncationReason
import com.example.data.VerifiedCompound
import com.example.data.classifyAiError
import com.example.data.createSampleChemistryBitmap
import com.example.data.formatTechnicalErrorDetail
import com.example.data.friendlyAiError
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface AsyncState<out T> {
    data object Idle : AsyncState<Nothing>
    data object Loading : AsyncState<Nothing>
    data class Success<T>(val data: T) : AsyncState<T>
    data class Error(val message: String) : AsyncState<Nothing>
}

data class ChatBubble(
    val role: String, // "user" or "model"
    val text: String,
    val modelTag: String = "",
    val truncationReason: TruncationReason = TruncationReason.NONE
)

private data class PendingChatRequest(
    val userMessage: String,
    val attachedImage: Bitmap?,
    val attachedFileText: String?,
    val attachedFileName: String?,
    val historyBeforeRequest: List<Pair<String, String>>
)

class WorkstationViewModel(
    val userId: String,
    private val labRepo: LabRepository,
    private val pubChemRepo: PubChemRepository,
    private val aiRepo: AiRepository,
    private val prefs: LanguagePreferences? = null
) : ViewModel() {

    private val _responseLength = MutableStateFlow(AiResponseLength.CONCISE)
    val responseLength: StateFlow<AiResponseLength> = _responseLength.asStateFlow()

    private val _modelPreference = MutableStateFlow(AiModelPreference.AUTO_FAST)
    val modelPreference: StateFlow<AiModelPreference> = _modelPreference.asStateFlow()

    private val _soundEffectsEnabled = MutableStateFlow(true)
    val soundEffectsEnabled: StateFlow<Boolean> = _soundEffectsEnabled.asStateFlow()

    init {
        prefs?.let { lp ->
            viewModelScope.launch {
                lp.aiResponseLengthFlow.collect { saved ->
                    _responseLength.value = saved
                }
            }
            viewModelScope.launch {
                lp.aiModelPreferenceFlow.collect { saved ->
                    _modelPreference.value = saved
                }
            }
            viewModelScope.launch {
                lp.soundEffectsEnabledFlow.collect { enabled ->
                    _soundEffectsEnabled.value = enabled
                    LabSoundEffects.isEnabled = enabled
                }
            }
        }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        _soundEffectsEnabled.value = enabled
        LabSoundEffects.isEnabled = enabled
        prefs?.let { lp ->
            viewModelScope.launch { lp.setSoundEffectsEnabled(enabled) }
        }
    }

    private fun <T> Flow<List<T>>.toUiState(): StateFlow<DataUiState<List<T>>> =
        this.map<List<T>, DataUiState<List<T>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                emit(DataUiState.Error(friendlyFirestoreMessage(root, isVietnamese = true)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val chemicalsState = labRepo.observeChemicals().toUiState()
    val equipmentState = labRepo.observeEquipment().toUiState()
    val notebooksState = labRepo.observeNotebooks().toUiState()
    val projectsState = labRepo.observeProjects().toUiState()
    val libraryState = labRepo.observeLibrary().toUiState()
    val aiThreadsState = labRepo.observeAiThreads().toUiState()
    val calculationsState = labRepo.observeCalculations().toUiState()

    // Global toast / feedback banner
    private val _feedbackMessage = MutableStateFlow<Pair<String, Boolean>?>(null) // text, isError
    val feedbackMessage: StateFlow<Pair<String, Boolean>?> = _feedbackMessage.asStateFlow()

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(msg: String, isError: Boolean = false) {
        _feedbackMessage.value = msg to isError
    }

    // PubChem Lookup
    private val _chemSearchState = MutableStateFlow<AsyncState<List<VerifiedCompound>>>(AsyncState.Idle)
    val chemSearchState: StateFlow<AsyncState<List<VerifiedCompound>>> = _chemSearchState.asStateFlow()

    private val _selectedCompound = MutableStateFlow<VerifiedCompound?>(null)
    val selectedCompound: StateFlow<VerifiedCompound?> = _selectedCompound.asStateFlow()

    fun searchPubChem(query: String, type: PubChemSearchType) {
        viewModelScope.launch {
            _chemSearchState.value = AsyncState.Loading
            val res = pubChemRepo.search(query, type)
            res.onSuccess { list ->
                _chemSearchState.value = AsyncState.Success(list)
                _selectedCompound.value = list.firstOrNull()
            }.onFailure { err ->
                _chemSearchState.value = AsyncState.Error(err.localizedMessage ?: "Tra cứu PubChem thất bại.")
            }
        }
    }

    fun selectCompound(compound: VerifiedCompound) {
        _selectedCompound.value = compound
    }

    // Synthesis Research (A-H)
    private val _synthesisState = MutableStateFlow<AsyncState<SynthesisReport>>(AsyncState.Idle)
    val synthesisState: StateFlow<AsyncState<SynthesisReport>> = _synthesisState.asStateFlow()

    fun runSynthesisResearch(lang: AppLang, compoundName: String, verified: VerifiedCompound?) {
        viewModelScope.launch {
            _synthesisState.value = AsyncState.Loading
            val ctx = buildString {
                appendLine("Chất cần nghiên cứu: $compoundName")
                if (verified != null) {
                    appendLine("[Dữ liệu xác minh] Nguồn: PubChem (${verified.sourceUrl}, truy xuất ${verified.retrievedAt})")
                    appendLine("CID: ${verified.cid}")
                    appendLine("Công thức: ${verified.molecularFormula}")
                    appendLine("Khối lượng phân tử: ${verified.molecularWeight} g/mol")
                    appendLine("IUPAC: ${verified.iupacName}")
                    appendLine("SMILES: ${verified.smiles}")
                    appendLine("InChIKey: ${verified.inchiKey}")
                    verified.xLogP?.let { appendLine("XLogP: $it") }
                    verified.tpsa?.let { appendLine("TPSA: $it Å²") }
                } else {
                    appendLine("Chưa tra cứu được dữ liệu PubChem kèm theo — hãy đánh dấu [Chưa xác minh] đối với mọi thông số vật lý/CAS.")
                }
            }
            val reqStart = System.currentTimeMillis()
            val attemptedModel = activePrimaryModelId()
            try {
                val report = aiRepo.generateSynthesisReport(
                    lang = lang,
                    compoundContext = ctx,
                    modelPreference = _modelPreference.value,
                    onFallbackNotice = { from, to, reason ->
                        showFallbackStatus(from, to, reason, lang)
                    }
                )
                _synthesisState.value = AsyncState.Success(report)
                recordConnectionSuccess(
                    modelUsed = report.modelUsed,
                    latencyMs = System.currentTimeMillis() - reqStart,
                    serverModelVersion = report.serverModelVersion,
                    fallbackFromModel = report.fallbackFromModel,
                    fallbackReason = report.fallbackReason
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = friendlyAiError(e, lang)
                _synthesisState.value = AsyncState.Error(msg)
                recordConnectionError(attemptedModel, classifyAiError(e), msg, formatTechnicalErrorDetail(e))
            }
        }
    }

    // AI Assistant Chat
    private val _chatMessages = MutableStateFlow<List<ChatBubble>>(emptyList())
    val chatMessages: StateFlow<List<ChatBubble>> = _chatMessages.asStateFlow()

    private val _chatStreaming = MutableStateFlow(false)
    val chatStreaming: StateFlow<Boolean> = _chatStreaming.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _chatMode = MutableStateFlow(AiChatMode.GENERAL)
    val chatMode: StateFlow<AiChatMode> = _chatMode.asStateFlow()

    private val _activeThreadId = MutableStateFlow<String?>(null)

    private var activeChatJob: Job? = null
    private var lastPendingRequest: PendingChatRequest? = null

    private fun activePrimaryModelId(): String = when (_modelPreference.value) {
        AiModelPreference.AUTO_FAST, AiModelPreference.LITE_ONLY -> PRIMARY_MODEL_ID
        AiModelPreference.SMART_38_FLASH -> BACKUP_MODEL_ID
    }

    fun setModelPreference(pref: AiModelPreference) {
        _modelPreference.value = pref
        prefs?.let { lp ->
            viewModelScope.launch { lp.setAiModelPreference(pref) }
        }
    }

    fun setChatMode(mode: AiChatMode) {
        _chatMode.value = mode
    }

    fun setResponseLength(length: AiResponseLength) {
        _responseLength.value = length
        prefs?.let { lp ->
            viewModelScope.launch { lp.setAiResponseLength(length) }
        }
    }

    fun startNewChat() {
        activeChatJob?.cancel()
        activeChatJob = null
        lastPendingRequest = null
        _chatStreaming.value = false
        _activeThreadId.value = null
        _chatMessages.value = emptyList()
        _chatError.value = null
    }

    fun stopChatStreaming() {
        val job = activeChatJob
        activeChatJob = null
        job?.cancel()
        _chatStreaming.value = false
        val current = _chatMessages.value.toMutableList()
        if (current.isNotEmpty() && current.last().role == "model") {
            val last = current.last()
            if (last.text.isBlank()) {
                current.removeAt(current.lastIndex)
            } else {
                current[current.lastIndex] = last.copy(truncationReason = TruncationReason.INTERRUPTED)
            }
        }
        _chatMessages.value = current.filterNot { it.role == "model" && it.text.isBlank() }
    }

    fun loadThread(thread: AiThread) {
        activeChatJob?.cancel()
        activeChatJob = null
        lastPendingRequest = null
        _chatStreaming.value = false
        _activeThreadId.value = thread.id
        _chatMode.value = AiChatMode.entries.firstOrNull { it.name == thread.mode } ?: AiChatMode.GENERAL
        _chatMessages.value = thread.messages.mapNotNull { encoded ->
            val idx = encoded.indexOf("::")
            if (idx > 0) {
                val role = encoded.substring(0, idx)
                val body = encoded.substring(idx + 2)
                if (role == "model" && body.isBlank()) null
                else ChatBubble(role = role, text = body, modelTag = if (role == "model") thread.lastModel else "")
            } else {
                if (encoded.isBlank()) null else ChatBubble(role = "user", text = encoded)
            }
        }
        _chatError.value = null
    }

    fun sendChatMessage(
        lang: AppLang,
        userText: String,
        attachedImage: Bitmap? = null,
        attachedFileText: String? = null,
        attachedFileName: String? = null
    ) {
        if (_chatStreaming.value) return
        val clean = userText.trim()
        if (clean.isEmpty() && attachedImage == null && attachedFileText.isNullOrBlank()) return
        val displayPrompt = buildString {
            append(
                clean.ifBlank {
                    if (lang == AppLang.VI) "Phân tích dữ liệu đính kèm giúp tôi."
                    else "Analyze the attached data."
                }
            )
            if (attachedImage != null) append(if (lang == AppLang.VI) "\n[Đã đính kèm ảnh]" else "\n[Image attached]")
            if (!attachedFileName.isNullOrBlank()) append(if (lang == AppLang.VI) "\n[Tệp: $attachedFileName]" else "\n[File: $attachedFileName]")
        }
        val prevHistory = _chatMessages.value
            .filter { it.text.isNotBlank() }
            .map { it.role to it.text }
        val promptForModel = clean.ifBlank {
            if (lang == AppLang.VI) "Phân tích ngắn gọn nội dung/ảnh được đính kèm."
            else "Concisely analyze the attached content/image."
        }
        lastPendingRequest = PendingChatRequest(
            userMessage = promptForModel,
            attachedImage = attachedImage,
            attachedFileText = attachedFileText,
            attachedFileName = attachedFileName,
            historyBeforeRequest = prevHistory
        )
        val cleanedHistory = _chatMessages.value.filterNot { it.role == "model" && it.text.isBlank() }
        _chatMessages.value = cleanedHistory + ChatBubble("user", displayPrompt) + ChatBubble("model", "", "...")
        executeChatRequest(lang, lastPendingRequest!!)
    }

    fun retryLastChatMessage(lang: AppLang) {
        if (_chatStreaming.value) return
        val req = lastPendingRequest ?: return
        val current = _chatMessages.value.filterNot { it.role == "model" && it.text.isBlank() }.toMutableList()
        if (current.isNotEmpty() && current.last().role == "model") {
            current[current.lastIndex] = ChatBubble("model", "", "...")
        } else {
            current.add(ChatBubble("model", "", "..."))
        }
        _chatMessages.value = current
        executeChatRequest(lang, req)
    }

    fun continueTruncatedResponse(lang: AppLang) {
        if (_chatStreaming.value) return
        val prompt = if (lang == AppLang.VI) {
            "Tiếp tục chính xác từ chỗ bị cắt trước đó, không lặp lại phần đã viết."
        } else {
            "Continue exactly from where you were cut off without repeating earlier text."
        }
        sendChatMessage(lang = lang, userText = prompt)
    }

    private fun executeChatRequest(lang: AppLang, req: PendingChatRequest) {
        _chatError.value = null
        _chatStreaming.value = true
        activeChatJob?.cancel()
        lateinit var requestJob: Job
        requestJob = viewModelScope.launch {
            val reqStart = System.currentTimeMillis()
            val attemptedModel = activePrimaryModelId()
            try {
                val result = aiRepo.streamChat(
                    lang = lang,
                    mode = _chatMode.value,
                    responseLength = _responseLength.value,
                    history = req.historyBeforeRequest,
                    userMessage = req.userMessage,
                    attachedImage = req.attachedImage,
                    attachedFileText = req.attachedFileText,
                    modelPreference = _modelPreference.value,
                    onFallbackNotice = { from, to, reason ->
                        if (isActive && activeChatJob === requestJob) {
                            showFallbackStatus(from, to, reason, lang)
                        }
                    }
                ) { accumulated, modelName ->
                    if (!isActive || activeChatJob !== requestJob || accumulated.isBlank()) return@streamChat
                    val current = _chatMessages.value.toMutableList()
                    if (current.isNotEmpty() && current.last().role == "model") {
                        current[current.lastIndex] = ChatBubble("model", accumulated, modelName)
                        _chatMessages.value = current
                    }
                }
                if (!isActive || activeChatJob !== requestJob) return@launch
                val latency = System.currentTimeMillis() - reqStart
                recordConnectionSuccess(
                    modelUsed = result.modelUsed,
                    latencyMs = latency,
                    serverModelVersion = result.serverModelVersion,
                    fallbackFromModel = result.fallbackFromModel,
                    fallbackReason = result.fallbackReason
                )
                val updated = _chatMessages.value.toMutableList()
                if (updated.isNotEmpty() && updated.last().role == "model") {
                    updated[updated.lastIndex] = ChatBubble(
                        role = "model",
                        text = result.text,
                        modelTag = result.modelUsed,
                        truncationReason = result.truncationReason
                    )
                    _chatMessages.value = updated.filterNot { it.role == "model" && it.text.isBlank() }
                }
                lastPendingRequest = null
                // Persist thread to Firestore without failing a successful AI reply
                val serialized = _chatMessages.value
                    .filter { it.text.isNotBlank() }
                    .map { "${it.role}::${it.text}" }
                val title = _chatMessages.value.firstOrNull { it.role == "user" }?.text?.take(60) ?: "Hội thoại"
                labRepo.saveAiThread(_activeThreadId.value, title, _chatMode.value.name, result.modelUsed, serialized)
                    .onSuccess { id -> _activeThreadId.value = id }
            } catch (e: CancellationException) {
                if (activeChatJob === requestJob) {
                    _chatMessages.value = _chatMessages.value.filterNot { it.role == "model" && it.text.isBlank() }
                }
                throw e
            } catch (e: Exception) {
                if (activeChatJob === requestJob) {
                    val errMsg = friendlyAiError(e, lang)
                    recordConnectionError(attemptedModel, classifyAiError(e), errMsg, formatTechnicalErrorDetail(e))
                    _chatError.value = errMsg
                    val current = _chatMessages.value.toMutableList()
                    if (current.isNotEmpty() && current.last().role == "model") {
                        val last = current.last()
                        if (last.text.isBlank()) {
                            current.removeAt(current.lastIndex)
                        } else {
                            // Never leave truncated output silently marked as complete
                            current[current.lastIndex] = last.copy(truncationReason = TruncationReason.INTERRUPTED)
                        }
                    }
                    _chatMessages.value = current.filterNot { it.role == "model" && it.text.isBlank() }
                }
            } finally {
                if (activeChatJob === requestJob) {
                    _chatStreaming.value = false
                    activeChatJob = null
                    _chatMessages.value = _chatMessages.value.filterNot { it.role == "model" && it.text.isBlank() }
                }
            }
        }
        activeChatJob = requestJob
    }

    // Helper one-shot AI calls for Spectroscopy / Observation / Equipment / Library
    private val _quickAiState = MutableStateFlow<AsyncState<String>>(AsyncState.Idle)
    val quickAiState: StateFlow<AsyncState<String>> = _quickAiState.asStateFlow()

    fun runQuickAiAnalysis(lang: AppLang, prompt: String, image: Bitmap? = null) {
        viewModelScope.launch {
            _quickAiState.value = AsyncState.Loading
            val reqStart = System.currentTimeMillis()
            val attemptedModel = activePrimaryModelId()
            try {
                val res = aiRepo.generateSingle(
                    lang = lang,
                    prompt = prompt,
                    image = image,
                    modelPreference = _modelPreference.value,
                    onFallbackNotice = { from, to, reason ->
                        showFallbackStatus(from, to, reason, lang)
                    }
                ) { acc, _ ->
                    _quickAiState.value = AsyncState.Success(acc)
                }
                _quickAiState.value = AsyncState.Success(res.text)
                recordConnectionSuccess(
                    modelUsed = res.modelUsed,
                    latencyMs = System.currentTimeMillis() - reqStart,
                    serverModelVersion = res.serverModelVersion,
                    fallbackFromModel = res.fallbackFromModel,
                    fallbackReason = res.fallbackReason
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = friendlyAiError(e, lang)
                _quickAiState.value = AsyncState.Error(msg)
                recordConnectionError(attemptedModel, classifyAiError(e), msg, formatTechnicalErrorDetail(e))
            }
        }
    }

    fun clearQuickAi() {
        _quickAiState.value = AsyncState.Idle
    }

    // Real AI connection status & Gemini diagnostics (starts strictly UNVERIFIED)
    private val _aiConnectionStatus = MutableStateFlow(AiConnectionStatus())
    val aiConnectionStatus: StateFlow<AiConnectionStatus> = _aiConnectionStatus.asStateFlow()

    private val _aiTestState = MutableStateFlow<AsyncState<String>>(AsyncState.Idle)
    val aiTestState: StateFlow<AsyncState<String>> = _aiTestState.asStateFlow()

    private val _diagnosticsState = MutableStateFlow<Map<DiagnosticStepId, DiagnosticStepResult>>(
        DiagnosticStepId.entries.associateWith { DiagnosticStepResult(id = it) }
    )
    val diagnosticsState: StateFlow<Map<DiagnosticStepId, DiagnosticStepResult>> = _diagnosticsState.asStateFlow()

    private val _diagnosticsRunning = MutableStateFlow(false)
    val diagnosticsRunning: StateFlow<Boolean> = _diagnosticsRunning.asStateFlow()

    private val _observedErrorCounts = MutableStateFlow<Map<AiErrorCategory, Int>>(emptyMap())
    val observedErrorCounts: StateFlow<Map<AiErrorCategory, Int>> = _observedErrorCounts.asStateFlow()

    private val _timeoutProbeResult = MutableStateFlow<Pair<AiErrorCategory, String>?>(null)
    val timeoutProbeResult: StateFlow<Pair<AiErrorCategory, String>?> = _timeoutProbeResult.asStateFlow()

    private val _modelProbesState = MutableStateFlow<Map<String, ModelProbeResult>>(
        ALL_CONFIGURED_MODELS.associateWith { ModelProbeResult(modelId = it) }
    )
    val modelProbesState: StateFlow<Map<String, ModelProbeResult>> = _modelProbesState.asStateFlow()

    private val _probesRunning = MutableStateFlow(false)
    val probesRunning: StateFlow<Boolean> = _probesRunning.asStateFlow()

    private fun showFallbackStatus(fromModel: String, toModel: String, reason: String, lang: AppLang) {
        _aiConnectionStatus.value = AiConnectionStatus(
            state = AiConnectionState.CONNECTED_FALLBACK,
            modelUsed = toModel,
            fallbackFromModel = fromModel,
            fallbackReason = reason,
            checkedAtEpochMs = System.currentTimeMillis(),
            message = if (lang == AppLang.VI) {
                "Đã chuyển từ $fromModel sang $toModel ($reason)."
            } else {
                "Switched from $fromModel to $toModel ($reason)."
            }
        )
    }

    private fun recordConnectionSuccess(
        modelUsed: String,
        latencyMs: Long?,
        serverModelVersion: String? = null,
        fallbackFromModel: String? = null,
        fallbackReason: String? = null
    ) {
        val state = if (fallbackFromModel != null) {
            AiConnectionState.CONNECTED_FALLBACK
        } else {
            AiConnectionState.CONNECTED_PRIMARY
        }
        _aiConnectionStatus.value = AiConnectionStatus(
            state = state,
            modelUsed = modelUsed,
            serverModelVersion = serverModelVersion,
            fallbackFromModel = fallbackFromModel,
            fallbackReason = fallbackReason,
            latencyMs = latencyMs,
            checkedAtEpochMs = System.currentTimeMillis(),
            errorCategory = AiErrorCategory.NONE,
            message = "",
            rawErrorDetail = null
        )
    }

    private fun recordConnectionError(
        modelUsed: String,
        category: AiErrorCategory,
        message: String,
        rawErrorDetail: String? = null
    ) {
        if (category != AiErrorCategory.NONE) {
            val counts = _observedErrorCounts.value.toMutableMap()
            counts[category] = (counts[category] ?: 0) + 1
            _observedErrorCounts.value = counts
        }
        _aiConnectionStatus.value = AiConnectionStatus(
            state = AiConnectionState.ERROR,
            modelUsed = modelUsed,
            latencyMs = null,
            checkedAtEpochMs = System.currentTimeMillis(),
            errorCategory = category,
            message = message,
            rawErrorDetail = rawErrorDetail
        )
    }

    private fun updateStep(result: DiagnosticStepResult) {
        val next = _diagnosticsState.value.toMutableMap()
        next[result.id] = result
        _diagnosticsState.value = next
    }

    fun probeSingleModel(lang: AppLang, modelId: String) {
        if (_probesRunning.value) return
        viewModelScope.launch {
            _probesRunning.value = true
            try {
                runSingleModelProbe(lang, modelId)
            } finally {
                _probesRunning.value = false
            }
        }
    }

    fun probeAllModels(lang: AppLang) {
        if (_probesRunning.value) return
        viewModelScope.launch {
            _probesRunning.value = true
            try {
                for (modelId in ALL_CONFIGURED_MODELS) {
                    runSingleModelProbe(lang, modelId)
                }
            } finally {
                _probesRunning.value = false
            }
        }
    }

    private suspend fun runSingleModelProbe(lang: AppLang, modelId: String) {
        val runningMap = _modelProbesState.value.toMutableMap()
        runningMap[modelId] = ModelProbeResult(modelId = modelId, status = DiagnosticStepStatus.RUNNING)
        _modelProbesState.value = runningMap

        val res = aiRepo.probeSingleModel(lang, modelId)
        val nextMap = _modelProbesState.value.toMutableMap()
        nextMap[modelId] = res
        _modelProbesState.value = nextMap

        if (res.status == DiagnosticStepStatus.PASSED) {
            if (modelId == activePrimaryModelId()) {
                recordConnectionSuccess(res.modelId, res.latencyMs, res.serverModelVersion)
            }
        } else if (res.errorCategory != AiErrorCategory.NONE) {
            val counts = _observedErrorCounts.value.toMutableMap()
            counts[res.errorCategory] = (counts[res.errorCategory] ?: 0) + 1
            _observedErrorCounts.value = counts
        }
    }

    fun testAiConnection(lang: AppLang) {
        viewModelScope.launch {
            _aiTestState.value = AsyncState.Loading
            val targetModel = activePrimaryModelId()
            _aiConnectionStatus.value = _aiConnectionStatus.value.copy(
                state = AiConnectionState.CHECKING,
                modelUsed = targetModel
            )
            val result = aiRepo.probeSingleModel(lang, targetModel)
            val nextMap = _modelProbesState.value.toMutableMap()
            nextMap[targetModel] = result
            _modelProbesState.value = nextMap
            if (result.status == DiagnosticStepStatus.PASSED) {
                recordConnectionSuccess(result.modelId, result.latencyMs, result.serverModelVersion)
                _aiTestState.value = AsyncState.Success("${result.modelId} (${result.latencyMs ?: 0} ms)")
            } else {
                recordConnectionError(result.modelId, result.errorCategory, result.summary, result.rawErrorDetail)
                _aiTestState.value = AsyncState.Error(result.summary)
            }
        }
    }

    fun runDiagnosticStep(lang: AppLang, stepId: DiagnosticStepId, customImage: Bitmap? = null) {
        if (_diagnosticsRunning.value) return
        viewModelScope.launch {
            _diagnosticsRunning.value = true
            try {
                executeDiagnosticStep(lang, stepId, customImage)
            } finally {
                _diagnosticsRunning.value = false
            }
        }
    }

    fun runAllDiagnostics(lang: AppLang, customImage: Bitmap? = null) {
        if (_diagnosticsRunning.value) return
        viewModelScope.launch {
            _diagnosticsRunning.value = true
            try {
                for (stepId in DiagnosticStepId.entries) {
                    executeDiagnosticStep(lang, stepId, customImage)
                }
            } finally {
                _diagnosticsRunning.value = false
            }
        }
    }

    private suspend fun executeDiagnosticStep(lang: AppLang, stepId: DiagnosticStepId, customImage: Bitmap?) {
        updateStep(
            DiagnosticStepResult(
                id = stepId,
                status = DiagnosticStepStatus.RUNNING,
                modelUsed = if (stepId == DiagnosticStepId.APP_CHECK_HEALTH) "Firebase App Check" else PRIMARY_MODEL_ID
            )
        )
        if (stepId != DiagnosticStepId.APP_CHECK_HEALTH) {
            _aiConnectionStatus.value = _aiConnectionStatus.value.copy(state = AiConnectionState.CHECKING)
        }
        val result = when (stepId) {
            DiagnosticStepId.SHORT_REQUEST -> aiRepo.testShortRequestPrimary(lang)
            DiagnosticStepId.STREAM_MULTITURN -> aiRepo.testStreamingAndMultiTurnPrimary(lang)
            DiagnosticStepId.CHEMICAL_IMAGE -> aiRepo.testChemicalImagePrimary(lang, customImage ?: createSampleChemistryBitmap())
            DiagnosticStepId.APP_CHECK_HEALTH -> aiRepo.inspectAppCheckStatus(lang)
        }
        updateStep(result)
        if (stepId != DiagnosticStepId.APP_CHECK_HEALTH) {
            if (result.status == DiagnosticStepStatus.PASSED) {
                recordConnectionSuccess(result.modelUsed, result.latencyMs, result.serverModelVersion)
                if (stepId == DiagnosticStepId.SHORT_REQUEST) {
                    _aiTestState.value = AsyncState.Success("${result.modelUsed} (${result.latencyMs ?: 0} ms)")
                }
            } else {
                recordConnectionError(result.modelUsed, result.errorCategory, result.summary, result.rawErrorDetail)
                if (stepId == DiagnosticStepId.SHORT_REQUEST) {
                    _aiTestState.value = AsyncState.Error(result.summary)
                }
            }
        } else if (result.status == DiagnosticStepStatus.FAILED && result.errorCategory != AiErrorCategory.NONE) {
            val counts = _observedErrorCounts.value.toMutableMap()
            counts[result.errorCategory] = (counts[result.errorCategory] ?: 0) + 1
            _observedErrorCounts.value = counts
        }
    }

    fun runTimeoutProbe(lang: AppLang) {
        if (_diagnosticsRunning.value) return
        viewModelScope.launch {
            _diagnosticsRunning.value = true
            try {
                val (cat, msg) = aiRepo.testTimeoutProbePrimary(lang)
                _timeoutProbeResult.value = cat to msg
                if (cat != AiErrorCategory.NONE) {
                    val counts = _observedErrorCounts.value.toMutableMap()
                    counts[cat] = (counts[cat] ?: 0) + 1
                    _observedErrorCounts.value = counts
                }
            } finally {
                _diagnosticsRunning.value = false
            }
        }
    }

    // Firestore Mutations
    fun addChemical(item: ChemicalItem, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            labRepo.addChemical(item)
                .onSuccess {
                    showFeedback("Đã lưu hóa chất vào Cloud Firestore.")
                    onDone()
                }
                .onFailure { showFeedback(friendlyFirestoreMessage(it, true), isError = true) }
        }
    }

    fun addEquipment(item: LabEquipment, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            labRepo.addEquipment(item)
                .onSuccess {
                    showFeedback("Đã lưu thiết bị vào Cloud Firestore.")
                    onDone()
                }
                .onFailure { showFeedback(friendlyFirestoreMessage(it, true), isError = true) }
        }
    }

    fun updateEquipmentStatus(id: String, status: EquipmentStatus) {
        viewModelScope.launch {
            labRepo.updateEquipmentStatus(id, status)
                .onFailure { showFeedback(friendlyFirestoreMessage(it, true), isError = true) }
        }
    }

    fun addNotebook(entry: NotebookEntry, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            labRepo.addNotebook(entry)
                .onSuccess {
                    showFeedback("Đã lưu ghi chép ELN lên Firestore.")
                    onDone()
                }
                .onFailure { showFeedback(friendlyFirestoreMessage(it, true), isError = true) }
        }
    }

    fun addProject(project: ResearchProject, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            labRepo.addProject(project)
                .onSuccess {
                    showFeedback("Đã tạo dự án nghiên cứu.")
                    onDone()
                }
                .onFailure { showFeedback(friendlyFirestoreMessage(it, true), isError = true) }
        }
    }

    fun advanceProject(id: String, stage: ResearchStage) {
        viewModelScope.launch {
            labRepo.advanceProjectStage(id, stage)
                .onFailure { showFeedback(friendlyFirestoreMessage(it, true), isError = true) }
        }
    }

    fun addLibraryDoc(doc: LibraryReference, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            labRepo.addLibraryDoc(doc)
                .onSuccess {
                    showFeedback("Đã lưu tài liệu vào Thư viện.")
                    onDone()
                }
                .onFailure { showFeedback(friendlyFirestoreMessage(it, true), isError = true) }
        }
    }

    fun saveCalculation(record: CalculationRecord) {
        viewModelScope.launch {
            labRepo.saveCalculation(record)
                .onSuccess { showFeedback("Đã lưu phép tính vào lịch sử Firestore.") }
                .onFailure { showFeedback(friendlyFirestoreMessage(it, true), isError = true) }
        }
    }

    fun deleteDoc(collection: String, id: String) {
        viewModelScope.launch {
            labRepo.deleteDocument(collection, id)
                .onSuccess { showFeedback("Đã xóa bản ghi.") }
                .onFailure { showFeedback(friendlyFirestoreMessage(it, true), isError = true) }
        }
    }
}
