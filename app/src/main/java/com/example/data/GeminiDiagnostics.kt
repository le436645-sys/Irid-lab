package com.example.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.core.AppLang
import com.google.firebase.ai.type.APINotConfiguredException
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.PermissionMissingException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.UnknownException
import kotlinx.coroutines.TimeoutCancellationException
import java.io.EOFException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

private val REDACT_API_KEY = Regex("AIza[0-9A-Za-z_\\-]{20,}")
private val REDACT_BEARER = Regex("(?i)Bearer\\s+[A-Za-z0-9._\\-+/=]{12,}")
private val REDACT_JWT = Regex("eyJ[A-Za-z0-9_\\-]+\\.[A-Za-z0-9_\\-]+\\.[A-Za-z0-9_\\-]+")
private val REDACT_KEY_PARAM = Regex("(?i)(key|token|secret)=([^&\\s]{8,})")
private val REDACT_UUID = Regex("\\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\b")

/**
 * Strips API keys, Bearer/JWT tokens, UUID debug secrets, and query secrets from technical
 * error traces before displaying them in diagnostics UI or logs.
 */
fun redactSecrets(input: String): String = input
    .replace(REDACT_API_KEY, "[REDACTED_KEY]")
    .replace(REDACT_BEARER, "Bearer [REDACTED]")
    .replace(REDACT_JWT, "[REDACTED_JWT]")
    .replace(REDACT_KEY_PARAM) { "${it.groupValues[1]}=[REDACTED]" }
    .replace(REDACT_UUID, "[REDACTED_ID]")

/**
 * Formats an exception cause chain into a concise, secret-redacted diagnostic string.
 */
fun formatTechnicalErrorDetail(error: Throwable, maxLen: Int = 500): String {
    val chain = generateSequence(error) { it.cause }.take(8).toList()
    val raw = chain.joinToString(" -> ") { ex ->
        val name = ex::class.java.simpleName.ifBlank { "Throwable" }
        val msg = ex.message.orEmpty().replace('\n', ' ').trim()
        if (msg.isNotEmpty()) "$name: $msg" else name
    }
    return redactSecrets(raw).take(maxLen)
}

enum class AiErrorCategory(val labelVi: String, val labelEn: String) {
    NONE("Không lỗi", "None"),
    APP_CHECK("App Check (401/403)", "App Check (401/403)"),
    TIMEOUT("Timeout", "Timeout"),
    QUOTA("Quota (429)", "Quota (429)"),
    NETWORK("Mất mạng / SSL", "Network / SSL"),
    BLOCKED("Bị chặn an toàn", "Safety blocked"),
    EMPTY_RESPONSE("Phản hồi rỗng", "Empty response"),
    SERVER("Lỗi máy chủ (5xx)", "Server error (5xx)"),
    OTHER("Lỗi khác", "Other error");

    fun label(lang: AppLang): String = if (lang == AppLang.VI) labelVi else labelEn
}

enum class AiConnectionState {
    UNVERIFIED,
    CHECKING,
    CONNECTED_PRIMARY,
    CONNECTED_FALLBACK,
    ERROR
}

data class AiConnectionStatus(
    val state: AiConnectionState = AiConnectionState.UNVERIFIED,
    val modelUsed: String = "",
    val serverModelVersion: String? = null,
    val fallbackFromModel: String? = null,
    val fallbackReason: String? = null,
    val latencyMs: Long? = null,
    val checkedAtEpochMs: Long? = null,
    val errorCategory: AiErrorCategory = AiErrorCategory.NONE,
    val message: String = "",
    val rawErrorDetail: String? = null
) {
    val displayModelLabel: String
        get() {
            val base = modelUsed.trim()
            val ver = serverModelVersion?.trim()
            return if (!ver.isNullOrEmpty() && ver != base && base.isNotEmpty()) {
                "$base ($ver)"
            } else {
                base
            }
        }
}

enum class DiagnosticStepId(val titleVi: String, val titleEn: String, val descVi: String, val descEn: String) {
    SHORT_REQUEST(
        "1. Yêu cầu API ngắn",
        "1. Short API Request",
        "Gọi trực tiếp gemini-3.5-flash-lite (không fallback), xác nhận phản hồi & FinishReason.",
        "Calls gemini-3.5-flash-lite directly (no fallback) and checks response & FinishReason."
    ),
    STREAM_MULTITURN(
        "2. Streaming & hội thoại nhiều lượt",
        "2. Streaming & Multi-turn",
        "Gửi 2 lượt nối tiếp bằng sendMessageStream, đo TTFT, số chunk và kiểm tra ghi nhớ ngữ cảnh.",
        "Runs 2 sequential sendMessageStream turns, measures TTFT, chunks, and context recall."
    ),
    CHEMICAL_IMAGE(
        "3. Xử lý ảnh hóa học",
        "3. Chemical Image Analysis",
        "Gửi ảnh ARGB_8888 (mẫu KMnO₄/H₂SO₄ hoặc ảnh bạn chọn) cho gemini-3.5-flash-lite đọc và phân tích.",
        "Sends an ARGB_8888 chemistry diagram (or picked photo) to gemini-3.5-flash-lite."
    ),
    APP_CHECK_HEALTH(
        "4. App Check, Timeout & Quota",
        "4. App Check, Timeout & Quota",
        "Lấy trạng thái token App Check (không lộ giá trị token), thời hạn và thống kê lỗi phiên.",
        "Checks App Check token status (value hidden), expiry, and real session error counts."
    );

    fun title(lang: AppLang): String = if (lang == AppLang.VI) titleVi else titleEn
    fun description(lang: AppLang): String = if (lang == AppLang.VI) descVi else descEn
}

enum class DiagnosticStepStatus {
    IDLE,
    RUNNING,
    PASSED,
    FAILED
}

data class DiagnosticStepResult(
    val id: DiagnosticStepId,
    val status: DiagnosticStepStatus = DiagnosticStepStatus.IDLE,
    val modelUsed: String = "",
    val serverModelVersion: String? = null,
    val latencyMs: Long? = null,
    val ttftMs: Long? = null,
    val chunkCount: Int = 0,
    val finishReason: String? = null,
    val appCheckValid: Boolean? = null,
    val appCheckExpiresInSec: Long? = null,
    val errorCategory: AiErrorCategory = AiErrorCategory.NONE,
    val summary: String = "",
    val rawErrorDetail: String? = null,
    val responsePreview: String = "",
    val testedAtEpochMs: Long? = null
)

data class ModelProbeResult(
    val modelId: String,
    val status: DiagnosticStepStatus = DiagnosticStepStatus.IDLE,
    val serverModelVersion: String? = null,
    val latencyMs: Long? = null,
    val finishReason: String? = null,
    val errorCategory: AiErrorCategory = AiErrorCategory.NONE,
    val summary: String = "",
    val rawErrorDetail: String? = null,
    val responsePreview: String = "",
    val testedAtEpochMs: Long? = null
)

/**
 * Classifies any Throwable (unwrapping [UnknownException] cause chains) into a precise
 * [AiErrorCategory] for honest UI connection status and live session telemetry.
 */
fun classifyAiError(error: Throwable): AiErrorCategory {
    val chain = generateSequence(error) { it.cause }.take(8).toList()
    val combined = chain.joinToString(" | ") { "${it::class.java.simpleName}: ${it.message.orEmpty()}" }.lowercase()

    return when {
        chain.any { it is PromptBlockedException || it is ContentBlockedException || it is AiContentBlockedException } ->
            AiErrorCategory.BLOCKED

        "app check" in combined ||
            "appcheck" in combined ||
            "attestation" in combined ||
            "401" in combined ||
            "unauthenticated" in combined ||
            ("403" in combined && ("permission" in combined || "forbidden" in combined || "app" in combined || "denied" in combined)) ||
            chain.any { it is InvalidAPIKeyException || it is PermissionMissingException || it is APINotConfiguredException || it is ServiceDisabledException } ->
            AiErrorCategory.APP_CHECK

        chain.any { it is QuotaExceededException } ||
            "429" in combined ||
            "quota" in combined ||
            "rate limit" in combined ||
            "resource exhausted" in combined ||
            "resource_exhausted" in combined ||
            "too many requests" in combined ->
            AiErrorCategory.QUOTA

        chain.any { it is TimeoutCancellationException || it is RequestTimeoutException || it is SocketTimeoutException } ||
            "deadline exceeded" in combined ||
            "timed out" in combined ->
            AiErrorCategory.TIMEOUT

        chain.any { it is UnknownHostException || it is ConnectException || it is NoRouteToHostException || it is SSLException || it is EOFException } ->
            AiErrorCategory.NETWORK

        "phản hồi rỗng" in combined || "empty response" in combined ->
            AiErrorCategory.EMPTY_RESPONSE

        chain.any { it is ServerException } || "503" in combined || "504" in combined || "500" in combined || "unavailable" in combined || "overloaded" in combined ->
            AiErrorCategory.SERVER

        else -> AiErrorCategory.OTHER
    }
}

/**
 * Normalizes Unicode chemical subscripts/decimal separators and verifies that Turn 2
 * genuinely recalled the unique tokens introduced in Turn 1.
 */
fun evaluateMultiTurnRecall(response: String, expectedTokens: List<String>): Boolean {
    if (response.isBlank() || expectedTokens.isEmpty()) return false
    val normalized = response
        .replace('₀', '0')
        .replace('₁', '1')
        .replace('₂', '2')
        .replace('₃', '3')
        .replace('₄', '4')
        .replace('₅', '5')
        .replace('₆', '6')
        .replace('₇', '7')
        .replace('₈', '8')
        .replace('₉', '9')
        .replace(',', '.')
        .replace(" ", "")
        .lowercase()

    return expectedTokens.all { rawToken ->
        val token = rawToken.replace(',', '.').replace(" ", "").lowercase()
        normalized.contains(token)
    }
}

/**
 * Creates a crisp software ARGB_8888 chemical diagram bitmap in memory so the user can
 * run a real multimodal Gemini check immediately without needing an image file.
 */
fun createSampleChemistryBitmap(): Bitmap {
    val width = 640
    val height = 360
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    // Light crisp lab background for maximum OCR & multimodal contrast
    canvas.drawColor(Color.parseColor("#F8FAFC"))

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    canvas.drawRoundRect(RectF(16f, 16f, width - 16f, height - 16f), 20f, 20f, borderPaint)

    // Simple Erlenmeyer flask with purple KMnO4 solution on the left
    val liquidPath = Path().apply {
        moveTo(95f, 210f)
        lineTo(155f, 210f)
        lineTo(192f, 286f)
        lineTo(58f, 286f)
        close()
    }
    val liquidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9333EA")
        style = Paint.Style.FILL
    }
    canvas.drawPath(liquidPath, liquidPaint)

    val flaskPath = Path().apply {
        moveTo(106f, 92f)
        lineTo(144f, 92f)
        lineTo(144f, 150f)
        lineTo(196f, 288f)
        lineTo(54f, 288f)
        lineTo(106f, 150f)
        close()
    }
    val flaskStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeJoin = Paint.Join.ROUND
    }
    canvas.drawPath(flaskPath, flaskStroke)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0284C7")
        textSize = 28f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 26f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334155")
        textSize = 21f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    canvas.drawText("IRID LAB — SAMPLE CARD", 232f, 84f, titlePaint)
    canvas.drawText("KMnO₄  0.02 M", 232f, 138f, bodyPaint)
    canvas.drawText("pH = 1.5 (H₂SO₄ media)", 232f, 178f, subPaint)

    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        strokeWidth = 2f
    }
    canvas.drawLine(232f, 206f, 600f, 206f, linePaint)

    canvas.drawText("Equation:", 232f, 242f, subPaint)
    canvas.drawText("H₂SO₄ + 2NaOH → Na₂SO₄ + 2H₂O", 232f, 282f, Paint(bodyPaint).apply { textSize = 22f })

    canvas.drawText("Temp: 25°C  |  V = 50.0 mL", 232f, 322f, Paint(subPaint).apply { textSize = 18f })

    return bmp
}
