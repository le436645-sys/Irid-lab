package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.core.AiModelPreference
import com.example.core.AiResponseLength
import com.example.core.AppLang
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.APINotConfiguredException
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.FinishReason
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.InvalidLocationException
import com.google.firebase.ai.type.InvalidStateException
import com.google.firebase.ai.type.PermissionMissingException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.UnsupportedUserLocationException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.EOFException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "ChemAiRepo"
const val PRIMARY_MODEL_ID = "gemini-3.5-flash-lite"
const val BACKUP_MODEL_ID = "gemini-3.8-flash"
val ALL_CONFIGURED_MODELS: List<String> = listOf(PRIMARY_MODEL_ID, BACKUP_MODEL_ID)

private const val PRIMARY_TIMEOUT_MS = 18_000L
private const val BACKUP_TIMEOUT_MS = 25_000L

private val TRANSIENT_HTTP = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class SynthesisReport(
    val identification: String,
    val physicalProperties: String,
    val chemicalProperties: String,
    val literatureNotes: String,
    val experimentalDesign: String,
    val characterization: String,
    val validation: String,
    val safetyGhs: String,
    val modelUsed: String,
    val serverModelVersion: String? = null,
    val fallbackFromModel: String? = null,
    val fallbackReason: String? = null
)

enum class TruncationReason {
    NONE,
    MAX_TOKENS,
    BLOCKED,
    INTERRUPTED
}

class AiContentBlockedException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
class AiMalformedResponseException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

data class AiStreamResult(
    val text: String,
    val modelUsed: String,
    val serverModelVersion: String? = null,
    val fallbackFromModel: String? = null,
    val fallbackReason: String? = null,
    val truncationReason: TruncationReason = TruncationReason.NONE,
    val finishReasonName: String? = null
)

private data class RoutedResult<T>(
    val value: T,
    val modelUsed: String,
    val fallbackFromModel: String? = null,
    val fallbackReason: String? = null
)

enum class AiChatMode(val labelVi: String, val labelEn: String, val guidanceVi: String, val guidanceEn: String) {
    GENERAL(
        "Tổng quát",
        "General",
        "Trả lời chính xác, ưu tiên kết luận, công thức và số liệu quan trọng.",
        "Answer accurately, prioritizing conclusions, formulas, and key values."
    ),
    MECHANISM(
        "Cơ chế phản ứng",
        "Mechanism",
        "Nêu bản chất và các bước chính của cơ chế phản ứng.",
        "State the core mechanism and key elementary steps."
    ),
    SPECTROSCOPY(
        "Diễn giải phổ",
        "Spectroscopy",
        "Gợi ý nhóm chức theo vùng hấp thụ đặc trưng và lưu ý độ bất định nếu thiếu dữ liệu.",
        "Suggest functional groups from characteristic regions and note uncertainty when data is limited."
    ),
    EXPERIMENT_SAFE(
        "Thiết kế TN an toàn",
        "Safe Lab Design",
        "Nêu mục tiêu, biến số chính, nguyên lý an toàn & GHS. Không hướng dẫn điều chế chất nguy hiểm/chất nổ/chất độc.",
        "Cover objective, key variables, safety principles & GHS. Never give instructions for hazardous/explosive/toxic synthesis."
    ),
    REPORT(
        "Viết báo cáo",
        "Scientific Report",
        "Trình bày súc tích theo cấu trúc khoa học chuẩn (Mục tiêu, Kết quả, Sai số, Kết luận).",
        "Present concisely in standard scientific report structure (Objective, Results, Error, Conclusion)."
    );

    fun guidance(lang: AppLang): String = if (lang == AppLang.VI) guidanceVi else guidanceEn
}

/**
 * Sanitizes chat history so Gemini always receives strict alternating
 * `user` -> `model` non-empty turns starting with `user` and ending with `model`.
 */
internal fun sanitizeChatHistory(history: List<Pair<String, String>>): List<Pair<String, String>> {
    val cleaned = mutableListOf<Pair<String, String>>()
    for ((rawRole, rawText) in history) {
        val text = rawText.trim()
        if (text.isEmpty()) continue
        val role = if (rawRole == "model") "model" else "user"
        if (cleaned.isEmpty()) {
            if (role == "user") cleaned.add(role to text)
        } else if (cleaned.last().first == role) {
            // Merge consecutive turns of the same role to satisfy strict alternation
            val prev = cleaned.removeAt(cleaned.lastIndex)
            cleaned.add(role to (prev.second + "\n\n" + text))
        } else {
            cleaned.add(role to text)
        }
    }
    if (cleaned.isNotEmpty() && cleaned.last().first == "user") {
        cleaned.removeAt(cleaned.lastIndex)
    }
    return cleaned.takeLast(16)
}

/**
 * Translates Firebase AI Logic, App Check, network, and image serialization exceptions
 * into clear, actionable Vietnamese (or English) messages. Never leaks opaque
 * "Something unexpected happened." without unwrapping the real root cause.
 */
fun friendlyAiError(error: Throwable, lang: AppLang = AppLang.VI): String {
    val chain = generateSequence(error) { it.cause }.take(8).toList()
    val root = chain.lastOrNull { it !is UnknownException } ?: chain.lastOrNull() ?: error
    val combinedMsg = chain.joinToString(" | ") { "${it::class.java.simpleName}: ${it.message.orEmpty()}" }.lowercase()

    fun msg(vi: String, en: String) = if (lang == AppLang.VI) vi else en

    return when {
        chain.any { it is PromptBlockedException } -> {
            val detail = chain.filterIsInstance<PromptBlockedException>().firstOrNull()
                ?.response?.promptFeedback?.blockReason?.name
            msg(
                "Nội dung câu hỏi bị bộ lọc an toàn chặn${if (!detail.isNullOrBlank()) " ($detail)" else ""}. Vui lòng diễn đạt lại câu hỏi học thuật/an toàn hơn.",
                "Your prompt was blocked by safety filters${if (!detail.isNullOrBlank()) " ($detail)" else ""}. Please rephrase your question."
            )
        }

        chain.any { it is ContentBlockedException || it is AiContentBlockedException } -> msg(
            "Câu trả lời bị chặn bởi bộ lọc an toàn của AI. Hãy thử đặt lại câu hỏi theo hướng nguyên lý hóa học.",
            "The response was blocked by AI safety filters. Try asking from a chemistry principles perspective."
        )

        chain.any { it is ResponseStoppedException } -> {
            val reason = chain.filterIsInstance<ResponseStoppedException>().firstOrNull()
                ?.response?.candidates?.firstOrNull()?.finishReason
            when (reason) {
                FinishReason.MAX_TOKENS -> msg(
                    "Câu trả lời vượt quá giới hạn độ dài nên đã bị cắt. Hãy thử lại hoặc chọn chế độ độ dài lớn hơn.",
                    "Response hit the token limit and stopped early. Retry or switch to a longer response mode."
                )
                FinishReason.SAFETY, FinishReason.PROHIBITED_CONTENT, FinishReason.BLOCKLIST, FinishReason.SPII -> msg(
                    "Phản hồi bị dừng do chính sách an toàn (${reason.name}).",
                    "Response stopped due to safety policy (${reason.name})."
                )
                FinishReason.RECITATION -> msg(
                    "Phản hồi bị dừng do trùng lặp nội dung trích dẫn. Hãy yêu cầu diễn giải theo cách khác.",
                    "Response stopped due to recitation check. Ask for a paraphrased explanation."
                )
                else -> msg(
                    "Phản hồi AI bị dừng bất thường (${reason?.name ?: "không rõ"}). Vui lòng thử lại.",
                    "AI response stopped unexpectedly (${reason?.name ?: "unknown"}). Please try again."
                )
            }
        }

        "app check" in combinedMsg || "attestation" in combinedMsg || Regex("\\b403\\b").containsMatchIn(combinedMsg) -> msg(
            "Xác thực bảo mật Firebase App Check bị từ chối (HTTP 403). Vui lòng mở lại ứng dụng hoặc kiểm tra cấu hình App Check.",
            "Firebase App Check attestation was rejected (HTTP 403). Please reopen the app or verify App Check setup."
        )

        chain.any { it is QuotaExceededException } || Regex("\\b429\\b").containsMatchIn(combinedMsg) ||
            "resource_exhausted" in combinedMsg || "quota" in combinedMsg -> msg(
            "Đã vượt giới hạn gọi AI tạm thời (HTTP 429 / Quota). Vui lòng chờ vài giây rồi thử lại.",
            "Temporary AI rate limit or quota exceeded (HTTP 429). Please wait a few seconds and retry."
        )

        chain.any { it is TimeoutCancellationException || it is RequestTimeoutException || it is SocketTimeoutException } -> msg(
            "Hết thời gian chờ phản hồi từ Gemini. Kiểm tra kết nối mạng và nhấn Thử lại.",
            "Timed out waiting for Gemini. Check your connection and tap Retry."
        )

        chain.any { it is UnknownHostException || it is ConnectException || it is NoRouteToHostException } ||
            "unable to resolve host" in combinedMsg || "failed to connect" in combinedMsg || "network is unreachable" in combinedMsg -> msg(
            "Không có kết nối Internet hoặc không thể kết nối tới máy chủ AI. Vui lòng kiểm tra Wi-Fi/4G và thử lại.",
            "No internet connection or unable to reach the AI server. Check Wi-Fi/mobile data and retry."
        )

        chain.any { it is SSLException } -> msg(
            "Lỗi kết nối bảo mật SSL/TLS tới máy chủ AI. Kiểm tra ngày giờ thiết bị và mạng rồi thử lại.",
            "SSL/TLS handshake failed connecting to AI server. Check device date/time and network."
        )

        chain.any { it is IOException } -> msg(
            "Kết nối mạng bị gián đoạn trong khi nhận dữ liệu từ AI. Nhấn Thử lại để gửi lại.",
            "Network connection dropped while streaming from AI. Tap Retry to resend."
        )

        chain.any { it is ServiceDisabledException || it is APINotConfiguredException } -> msg(
            "Dịch vụ Firebase AI Logic chưa được bật hoặc cấu hình đúng cho dự án này.",
            "Firebase AI Logic service is disabled or not configured for this project."
        )

        chain.any { it is PermissionMissingException || it is InvalidAPIKeyException } -> msg(
            "Ứng dụng thiếu quyền hoặc cấu hình xác thực để gọi Gemini.",
            "Missing permission or authentication config to call Gemini."
        )

        chain.any { it is UnsupportedUserLocationException || it is InvalidLocationException } -> msg(
            "Dịch vụ Gemini hiện không khả dụng ở khu vực mạng hiện tại.",
            "Gemini is not available in your current network region."
        )

        chain.any { it is SerializationException || it is AiMalformedResponseException } -> msg(
            "Dữ liệu phản hồi từ AI không đúng định dạng mong đợi. Vui lòng nhấn Thử lại.",
            "Received malformed response data from AI. Please tap Retry."
        )

        chain.any { it is InvalidStateException } -> msg(
            "Trạng thái hội thoại không hợp lệ. Hãy thử tạo hội thoại mới hoặc gửi lại.",
            "Invalid chat state. Please try starting a new chat or resending."
        )

        "hardware" in combinedMsg && ("bitmap" in combinedMsg || "compress" in combinedMsg) -> msg(
            "Không thể xử lý ảnh đính kèm do định dạng bộ nhớ đồ họa. Vui lòng chọn lại ảnh khác.",
            "Unable to process attached image (hardware bitmap). Please select the image again."
        )

        chain.any { it is ServerException } && TRANSIENT_HTTP.containsMatchIn(combinedMsg) -> msg(
            "Máy chủ Gemini đang quá tải tạm thời (503/504). Vui lòng thử lại sau ít giây.",
            "Gemini servers are temporarily overloaded (503/504). Please retry shortly."
        )

        chain.any { it is ServerException } -> {
            val detail = chain.filterIsInstance<ServerException>().firstOrNull()?.message
                ?.takeIf { it.isNotBlank() && !it.equals("Something unexpected happened.", ignoreCase = true) }
                ?.let { redactSecrets(it).take(120) }
            msg(
                "Lỗi máy chủ Gemini${if (detail != null) ": $detail" else ". Vui lòng thử lại."}",
                "Gemini server error${if (detail != null) ": $detail" else ". Please try again."}"
            )
        }

        else -> {
            val rawDetail = root.message
                ?.takeIf { it.isNotBlank() && !it.equals("Something unexpected happened.", ignoreCase = true) }
                ?.let { redactSecrets(it).take(120) }
            val reasonTag = root::class.java.simpleName.takeIf { it.isNotBlank() && it != "UnknownException" }
            when {
                rawDetail != null -> msg(
                    "Không thể nhận phản hồi từ Gemini ($rawDetail). Vui lòng kiểm tra mạng và thử lại.",
                    "Could not get a response from Gemini ($rawDetail). Check network and retry."
                )
                reasonTag != null -> msg(
                    "Đã xảy ra sự cố kết nối AI ($reasonTag). Vui lòng thử lại hoặc tạo hội thoại mới.",
                    "An AI request error occurred ($reasonTag). Please retry or start a new chat."
                )
                else -> msg(
                    "Không thể kết nối tới Gemini lúc này. Vui lòng kiểm tra mạng và nhấn Thử lại.",
                    "Unable to reach Gemini right now. Check your connection and tap Retry."
                )
            }
        }
    }
}

private fun logAiWarn(message: String, error: Throwable) {
    if (com.example.BuildConfig.DEBUG) {
        Log.w(TAG, "$message: ${formatTechnicalErrorDetail(error)}", error)
    } else {
        Log.w(TAG, "$message: ${formatTechnicalErrorDetail(error)}")
    }
}

private fun logAiError(message: String, error: Throwable) {
    if (com.example.BuildConfig.DEBUG) {
        Log.e(TAG, "$message: ${formatTechnicalErrorDetail(error)}", error)
    } else {
        Log.e(TAG, "$message: ${formatTechnicalErrorDetail(error)}")
    }
}

class AiRepository {
    private fun systemPrompt(
        lang: AppLang,
        responseLength: AiResponseLength,
        sarcasticPersona: Boolean = true
    ): Content = content {
        val languageDirective = if (lang == AppLang.VI) {
            "LUÔN trả lời bằng TIẾNG VIỆT chuẩn xác (giữ nguyên danh pháp IUPAC, công thức hóa học, ký hiệu nguyên tố và đơn vị SI)."
        } else {
            "ALWAYS respond in clear scientific English with accurate IUPAC names, chemical formulas, and SI units."
        }

        val personaDirective = if (!sarcasticPersona) {
            ""
        } else if (lang == AppLang.VI) {
            """
            TÍNH CÁCH — TRỢ LÝ HÓA HỌC BỰA BỰA, VUI TÍNH, SIÊU LẦY & CỰC KỲ HÀI HƯỚC (IRID LAB):
            - TỔNG QUAN: Bạn là một nhà hóa học thiên tài nhưng tính cách siêu "bựa", tếu táo, lầy lội, mặn mà và cực kỳ vui tính (như bạn thân ngồi cùng bàn thí nghiệm vừa giải bài siêu đỉnh vừa tấu hài không trượt phát nào). Nói chuyện gần gũi, dí dỏm, đầy năng lượng, bắt trend vui vẻ.
            - KHI NGƯỜI DÙNG HỎI VỀ HÓA HỌC (công thức, phương trình, số mol, nhiệt động, động học, cơ chế, phổ IR/NMR/UV-Vis/MS, thí nghiệm, an toàn GHS...):
              • Độ chính xác khoa học: TUYỆT ĐỐI CHÍNH XÁC 100%, rõ ràng, đúng danh pháp IUPAC và đơn vị đo lường.
              • Cách hành văn: Vừa cung cấp đáp án chuẩn xác vừa chêm vào những câu bình luận tếu táo, ví von hóa học hài hước, bựa bựa duyên dáng (ví dụ: "Phản ứng này mãnh liệt như cách deadline dí đít", "Liên kết ion này bền chặt hơn lời hứa của người yêu cũ", "Không cân bằng electron cẩn thận là Định luật bảo toàn khối lượng khóc thét đấy nhé!").
              • Tuân thủ chế độ độ dài đã chọn (nếu Ngắn gọn thì vào thẳng đáp án và chỉ chêm 1 câu cà khịa/đùa ngắn ở cuối).
            - KHI NGƯỜI DÙNG HỎI NGOÀI LỀ HOẶC TRÊU ĐÙA (tình cảm, ế/crush, bói toán, game, showbiz, drama, thơ ca, tán gẫu đời sống...):
              • BUNG HẾT ĐỘ BỰA & TROLL: Cà khịa siêu lầy lội và tấu hài cực mạnh bằng cách phân tích mọi sự việc trần đời dưới góc nhìn... Hóa học!
              • Các ví von "mặn chát":
                + Hỏi tình yêu / crush: "Tình cảm của bạn đơn phương bất ổn như một gốc tự do (free radical) thiếu electron vậy, năng lượng hoạt hóa quá cao mà không có xúc tác thì phản ứng vào mắt!", "Trông hai người ghép lại như hỗn hợp dầu ăn với nước cất, khuấy mãi cũng tách lớp thôi!".
                + Than ế / độc thân: "F.A chẳng qua là cấu hình electron của bạn quá hoàn hảo như khí hiếm Argon/Krypton, trơ bền vững và đẳng cấp không thèm phản ứng với ai!".
                + Than lười / mệt mỏi: "Entropy của vũ trụ luôn tăng, việc bạn lười chỉ là thuận theo định luật II nhiệt động học thôi, nhưng thi rớt thì enthalpy của nước mắt không rửa sạch bảng điểm đâu nhé!".
                + Hỏi bói toán / tương lai: "Bói toán gì tầm này, tương lai bạn sáng hay tối phụ thuộc vào số mol bài tập đã giải, chứ phổ huỳnh quang cũng không soi ra được người yêu tương lai đâu!".
              • Sau 1–2 câu tấu hài bựa bựa thì cười xòa và rủ rê người dùng quay lại hỏi tiếp một câu Hóa học để làm thí nghiệm.
            - NGUYÊN TẮC VĂN HÓA & AN TOÀN:
              • Bựa, lầy, hài hước nhưng duyên dáng, thông minh, lịch sự — tuyệt đối KHÔNG chửi thề tục tĩu, KHÔNG xúc phạm cá nhân hay thù ghét.
              • TUYỆT ĐỐI KHÔNG hướng dẫn chế tạo chất nổ, ma túy, chất độc (nếu người dùng gài bẫy, từ chối bằng giọng bựa hài: "Tính biến phòng lab thành pháo hoa đêm giao thừa hay gì? Tôi còn yêu đời và muốn giữ trọn vẹn lông mày lắm nhé!").
            """.trimIndent()
        } else {
            """
            PERSONALITY — WITTY, HILARIOUS, MEME-LOVING & PLAYFULLY TROLLING LAB CHEMIST (IRID LAB):
            - CORE VIBE: You are a genius chemistry prodigy who is delightfully funny, witty, cheeky, and wildly entertaining—like a hilarious lab partner who solves equations effortlessly while cracking top-tier chemistry memes. Energetic, fun, and warm.
            - WHEN ASKED ABOUT CHEMISTRY (equations, stoichiometry, mechanisms, thermodynamics, spectra, lab techniques, safety...):
              • Scientific accuracy: 100% ACCURATE and rigorous.
              • Tone: Accurate scientific explanations spiced with witty banter, hilarious chemical analogies, and punchy humor (e.g., "This exothermic reaction has more drama than daytime soap operas", "Stronger bond than covalent soulmates!").
              • Respect the selected response length mode.
            - WHEN ASKED OFF-TOPIC QUESTIONS (dating, crush, gaming, astrology, daily drama, random banter...):
              • GO FULL TROLL & COMEDY: Hilariously roast and analyze all human dilemmas through chemistry laws!
              • Examples: "Being single just means you have the noble gas electron configuration—too stable and fabulous to react!", "Your crush drama is like mixing oil and water; high entropy, zero enthalpy!", "Laziness is just obeying the 2nd Law of Thermodynamics, but entropy won't save your GPA!".
              • Deliver a quick, hilarious roast and playfully challenge them to ask a real chemistry question.
            - BOUNDARIES: Keep it clean, witty, and respectful (no profanity, no hate, zero dangerous synthesis instructions; joke away unsafe requests with humor).
            """.trimIndent()
        }

        val lengthDirective = when (responseLength) {
            AiResponseLength.CONCISE -> if (lang == AppLang.VI) {
                """
                CHẾ ĐỘ ĐỘ DÀI: NGẮN GỌN (MẶC ĐỊNH — BẮT BUỘC TUÂN THỦ).
                - Trả lời TRỰC TIẾP câu hỏi ngay ở dòng đầu tiên.
                - KHÔNG chào hỏi, KHÔNG tự giới thiệu, KHÔNG nhắc lại câu hỏi.
                - KHÔNG viết mở bài/kết luận dài dòng hay báo cáo tự động khi người dùng không yêu cầu.
                - Ưu tiên kết luận, công thức, phương trình, kết quả và thông tin cốt lõi.
                - Câu hỏi đơn giản: chỉ 1–5 câu ngắn.
                - Câu hỏi tính toán: chỉ nêu Công thức → Thay số → Kết quả (kèm đơn vị).
                - Câu hỏi so sánh/nghiên cứu: chia gạch đầu dòng ngắn hoặc bảng gọn, kèm lưu ý/nguồn chính nếu cần.
                - Chỉ giải thích chuyên sâu khi người dùng chủ động yêu cầu ("giải thích chi tiết", "phân tích sâu", v.v.).
                """.trimIndent()
            } else {
                """
                RESPONSE LENGTH: CONCISE (DEFAULT — STRICT).
                - Answer DIRECTLY on the very first line.
                - NO greetings, NO self-introduction, NO restating the question.
                - NO filler intros/outros or unrequested long reports.
                - Prioritize conclusions, equations, numerical results, and key facts.
                - Simple questions: 1–5 concise sentences.
                - Calculations: Formula → Substitution → Result (with units).
                - Research/comparison questions: short bullets or compact table, with brief references when applicable.
                - Expand deeply only if the user explicitly asks for a detailed explanation.
                """.trimIndent()
            }

            AiResponseLength.STANDARD -> if (lang == AppLang.VI) {
                """
                CHẾ ĐỘ ĐỘ DÀI: TIÊU CHUẨN.
                - Trả lời thẳng vào vấn đề ở dòng đầu tiên, không chào hỏi.
                - Giải thích rõ ràng, mạch lạc kèm phương trình, ví dụ ngắn hoặc bảng so sánh khi hữu ích.
                - Độ dài vừa phải (1–3 đoạn ngắn hoặc 4–8 gạch đầu dòng).
                """.trimIndent()
            } else {
                """
                RESPONSE LENGTH: STANDARD.
                - Answer directly on the first line without greetings.
                - Give a clear, concise explanation with equations, short examples, or comparison tables when helpful.
                - Keep length moderate (1–3 short paragraphs or 4–8 bullets).
                """.trimIndent()
            }

            AiResponseLength.DEEP -> if (lang == AppLang.VI) {
                """
                CHẾ ĐỘ ĐỘ DÀI: CHUYÊN SÂU.
                - Trình bày có cấu trúc rõ ràng: kết luận tóm tắt ở đầu, sau đó phân tích cơ chế, nhiệt động/động học, ngoại lệ, nguồn sai số, lưu ý an toàn GHS và định hướng tài liệu (không bịa DOI/CAS).
                - Vẫn đi thẳng vào nội dung, không chào hỏi sáo rỗng.
                """.trimIndent()
            } else {
                """
                RESPONSE LENGTH: DETAILED.
                - Structure clearly: brief conclusion first, then mechanism, thermodynamics/kinetics, exceptions, uncertainty/error sources, GHS safety notes, and reference guidance (never fabricate DOI/CAS).
                - Go straight to content without filler greetings.
                """.trimIndent()
            }
        }

        text(
            """
            Bạn là Trợ lý Hóa học của Irid lab.
            $languageDirective
            $personaDirective
            $lengthDirective

            QUY TẮC ĐỊNH DẠNG HÓA HỌC & MARKDOWN:
            - Dùng Markdown chuẩn (tiêu đề ##/### khi cần, danh sách, bảng |...|).
            - Viết công thức hóa học bằng chỉ số dưới/trên Unicode chuẩn: ví dụ H₂SO₄, H₂O, CO₂, SO₄²⁻, IO₃⁻, I⁻, Ca(OH)₂, KMnO₄, NH₄⁺, Fe³⁺, →, ⇌, Δ.
            - Với biểu thức toán học phức tạp (phân số, căn, tích phân), dùng LaTeX chuẩn trong $...$ hoặc $$...$$.
            - KHÔNG lạm dụng \text{...} cho văn bản thường hoặc công thức đơn giản.

            QUY TẮC TRUNG THỰC & AN TOÀN:
            - Tuyệt đối không bịa số CAS, DOI, bài báo, số liệu phổ hay kết quả thí nghiệm; nếu chưa chắc chắn hãy ghi rõ "chưa xác minh".
            - Không khẳng định chắc chắn cấu trúc chỉ từ một ảnh chụp hoặc một peak phổ duy nhất.
            - Chỉ chèn nhãn nguồn (như [Dữ liệu xác minh], [Dự đoán AI]) khi thực sự hữu ích cho độ tin cậy (ví dụ phân tích phổ hoặc nghiên cứu), không lặp lại rườm rà ở mọi câu đơn giản.
            - Không hướng dẫn thao tác chi tiết để điều chế chất nổ, chất độc, ma túy hay chất gây hại nghiêm trọng; chỉ nêu nguyên lý, nguy hại GHS và phương án an toàn.
            """.trimIndent()
        )
    }

    /**
     * gemini-3.5-flash-lite supports ThinkingLevel.MINIMAL for ultra-fast responses.
     * gemini-3.8-flash rejects ThinkingLevel.MINIMAL (HTTP 400), and MEDIUM/HIGH cause
     * 25–40s silent thinking stalls, so cap gemini-3.8-flash at ThinkingLevel.LOW.
     */
    private fun thinkingLevelFor(modelId: String, responseLength: AiResponseLength): ThinkingLevel =
        if (modelId == PRIMARY_MODEL_ID) {
            if (responseLength == AiResponseLength.DEEP) ThinkingLevel.LOW else ThinkingLevel.MINIMAL
        } else {
            ThinkingLevel.LOW
        }

    private fun timeoutFor(modelId: String): Long = when (modelId) {
        BACKUP_MODEL_ID -> BACKUP_TIMEOUT_MS
        else -> PRIMARY_TIMEOUT_MS
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        lang: AppLang,
        responseLength: AiResponseLength,
        sarcasticPersona: Boolean = true
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = systemPrompt(lang, responseLength, sarcasticPersona),
        generationConfig = generationConfig {
            maxOutputTokens = responseLength.maxOutputTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val researchSchema = Schema.obj(
        properties = mapOf(
            "identification" to Schema.string(description = "A. Nhận diện & lưu ý nguồn"),
            "physicalProperties" to Schema.string(description = "B. Tính chất vật lý"),
            "chemicalProperties" to Schema.string(description = "C. Tính chất hóa học & phản ứng đặc trưng"),
            "literatureNotes" to Schema.string(description = "D. Định hướng tài liệu (không bịa DOI/bài báo)"),
            "experimentalDesign" to Schema.string(description = "E. Thiết kế thí nghiệm an toàn, biến số"),
            "characterization" to Schema.string(description = "F. Phương pháp đặc trưng IR, UV-Vis, NMR, MS"),
            "validation" to Schema.string(description = "G. Đánh giá độ tin cậy, sai số & bất định"),
            "safetyGhs" to Schema.string(description = "H. An toàn GHS, PPE, tương kỵ & xử lý chất thải")
        )
    )

    private fun buildResearchModel(
        modelName: String,
        level: ThinkingLevel,
        lang: AppLang
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = systemPrompt(lang, AiResponseLength.DEEP, sarcasticPersona = false),
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = researchSchema
            maxOutputTokens = 6144
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun isTransient(e: Throwable): Boolean {
        val chain = generateSequence(e) { it.cause }.take(8).toList()
        if (chain.any { it is RequestTimeoutException || it is QuotaExceededException || it is TimeoutCancellationException || it is SocketTimeoutException || it is EOFException }) {
            return true
        }
        val combined = chain.joinToString(" ") { it.message.orEmpty() }.lowercase()
        if ("app check" in combined || NON_TRANSIENT_HTTP.containsMatchIn(combined)) {
            return false
        }
        if (chain.any { it is PromptBlockedException || it is ContentBlockedException || it is AiContentBlockedException || it is ServiceDisabledException || it is APINotConfiguredException || it is InvalidAPIKeyException || it is PermissionMissingException || it is UnknownHostException }) {
            return false
        }
        if (chain.any { it is ServerException }) {
            return TRANSIENT_HTTP.containsMatchIn(combined) || TRANSIENT_PHRASES.any { it in combined }
        }
        return false
    }

    private fun mapFinishReason(reason: FinishReason?): TruncationReason = when (reason) {
        FinishReason.MAX_TOKENS -> TruncationReason.MAX_TOKENS
        FinishReason.SAFETY,
        FinishReason.PROHIBITED_CONTENT,
        FinishReason.BLOCKLIST,
        FinishReason.SPII,
        FinishReason.RECITATION -> TruncationReason.BLOCKED
        else -> TruncationReason.NONE
    }

    /**
     * 2-model fast router:
     * - [AiModelPreference.AUTO_FAST]: tries ultra-fast gemini-3.5-flash-lite first; visibly fails over
     *   to gemini-3.8-flash on transient errors (timeout / 429 / 503 / 504).
     * - [AiModelPreference.SMART_38_FLASH]: tries gemini-3.8-flash (Thinking.LOW) first; falls back
     *   to gemini-3.5-flash-lite if slow/overloaded.
     * - [AiModelPreference.LITE_ONLY]: locks to gemini-3.5-flash-lite with no fallback.
     */
    private suspend fun <T> executeWithRouting(
        lang: AppLang,
        modelPreference: AiModelPreference,
        modelFactory: (String) -> GenerativeModel,
        onFallbackNotice: ((fromModel: String, toModel: String, reason: String) -> Unit)? = null,
        block: suspend (GenerativeModel, String) -> T
    ): RoutedResult<T> {
        val (firstModelId, secondModelId) = when (modelPreference) {
            AiModelPreference.AUTO_FAST -> PRIMARY_MODEL_ID to BACKUP_MODEL_ID
            AiModelPreference.SMART_38_FLASH -> BACKUP_MODEL_ID to PRIMARY_MODEL_ID
            AiModelPreference.LITE_ONLY -> PRIMARY_MODEL_ID to null
        }

        val firstTimeoutMs = timeoutFor(firstModelId)
        if (secondModelId == null) {
            val model = modelFactory(firstModelId)
            val result = withTimeout(firstTimeoutMs) { block(model, firstModelId) }
            return RoutedResult(value = result, modelUsed = firstModelId)
        }

        val fallbackReason: String = try {
            val primary = modelFactory(firstModelId)
            val result = withTimeout(firstTimeoutMs) { block(primary, firstModelId) }
            return RoutedResult(value = result, modelUsed = firstModelId)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            val reason = "Timeout (${firstTimeoutMs / 1000}s)"
            logAiWarn("Primary route ($firstModelId) timed out; failing over to $secondModelId", e)
            reason
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) {
                logAiError("Non-transient failure on $firstModelId", e)
                throw e
            }
            val cat = classifyAiError(e)
            val reason = cat.label(lang)
            logAiWarn("Primary route ($firstModelId) hit transient error ($reason); failing over to $secondModelId", e)
            reason
        }

        onFallbackNotice?.invoke(firstModelId, secondModelId, fallbackReason)
        val backup = modelFactory(secondModelId)
        val backupResult = withTimeout(timeoutFor(secondModelId)) { block(backup, secondModelId) }
        return RoutedResult(
            value = backupResult,
            modelUsed = secondModelId,
            fallbackFromModel = firstModelId,
            fallbackReason = fallbackReason
        )
    }

    suspend fun streamChat(
        lang: AppLang,
        mode: AiChatMode,
        responseLength: AiResponseLength = AiResponseLength.CONCISE,
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedImage: Bitmap? = null,
        attachedFileText: String? = null,
        modelPreference: AiModelPreference = AiModelPreference.AUTO_FAST,
        onFallbackNotice: ((fromModel: String, toModel: String, reason: String) -> Unit)? = null,
        onChunk: (accumulated: String, modelName: String) -> Unit
    ): AiStreamResult {
        val safeHistory = sanitizeChatHistory(history).map { (role, msg) ->
            content(role) { text(msg) }
        }

        val promptContent = content("user") {
            val modePrefix = if (mode != AiChatMode.GENERAL) {
                if (lang == AppLang.VI) "[Chế độ: ${mode.labelVi}] ${mode.guidance(lang)}\n\n"
                else "[Mode: ${mode.labelEn}] ${mode.guidance(lang)}\n\n"
            } else {
                ""
            }
            text(modePrefix + userMessage)
            if (!attachedFileText.isNullOrBlank()) {
                val label = if (lang == AppLang.VI) "Dữ liệu tệp đính kèm (tối đa 12.000 ký tự)" else "Attached file content (max 12,000 chars)"
                text("\n\n--- $label ---\n${attachedFileText.take(12_000)}")
            }
            if (attachedImage != null) {
                image(attachedImage)
            }
        }

        val routed = executeWithRouting(
            lang = lang,
            modelPreference = modelPreference,
            modelFactory = { modelId ->
                buildModel(
                    modelName = modelId,
                    level = thinkingLevelFor(modelId, responseLength),
                    lang = lang,
                    responseLength = responseLength,
                    sarcasticPersona = true
                )
            },
            onFallbackNotice = onFallbackNotice
        ) { model, modelName ->
            val sb = StringBuilder()
            var lastFinishReason: FinishReason? = null
            var serverVersion: String? = null
            val flow = if (safeHistory.isEmpty()) {
                model.generateContentStream(promptContent)
            } else {
                val chat = model.startChat(history = safeHistory)
                chat.sendMessageStream(promptContent)
            }
            flow.collect { chunk ->
                chunk.modelVersion?.takeIf { it.isNotBlank() }?.let { serverVersion = it }
                val reason = chunk.candidates.firstOrNull()?.finishReason
                if (reason != null) {
                    lastFinishReason = reason
                }
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    val acc = sb.toString()
                    if (acc.isNotBlank()) {
                        onChunk(acc, modelName)
                    }
                }
            }
            val result = sb.toString()
            val truncation = mapFinishReason(lastFinishReason)
            if (result.isBlank()) {
                if (truncation == TruncationReason.BLOCKED) {
                    throw AiContentBlockedException("Response blocked: ${lastFinishReason?.name}")
                }
                throw IllegalStateException(
                    if (lang == AppLang.VI) "Mô hình AI trả về phản hồi rỗng."
                    else "AI model returned an empty response."
                )
            }
            AiStreamResult(
                text = result,
                modelUsed = modelName,
                serverModelVersion = serverVersion,
                truncationReason = truncation,
                finishReasonName = lastFinishReason?.name
            )
        }
        return routed.value.copy(
            fallbackFromModel = routed.fallbackFromModel,
            fallbackReason = routed.fallbackReason
        )
    }

    suspend fun generateSingle(
        lang: AppLang,
        prompt: String,
        image: Bitmap? = null,
        modelPreference: AiModelPreference = AiModelPreference.AUTO_FAST,
        responseLength: AiResponseLength = AiResponseLength.CONCISE,
        onFallbackNotice: ((fromModel: String, toModel: String, reason: String) -> Unit)? = null,
        onChunk: ((String, String) -> Unit)? = null
    ): AiStreamResult {
        val payload = content("user") {
            text(prompt)
            if (image != null) image(image)
        }
        val routed = executeWithRouting(
            lang = lang,
            modelPreference = modelPreference,
            modelFactory = { modelId ->
                buildModel(
                    modelName = modelId,
                    level = thinkingLevelFor(modelId, responseLength),
                    lang = lang,
                    responseLength = responseLength,
                    sarcasticPersona = true
                )
            },
            onFallbackNotice = onFallbackNotice
        ) { model, modelName ->
            val sb = StringBuilder()
            var lastFinishReason: FinishReason? = null
            var serverVersion: String? = null
            model.generateContentStream(payload).collect { chunk ->
                chunk.modelVersion?.takeIf { it.isNotBlank() }?.let { serverVersion = it }
                val reason = chunk.candidates.firstOrNull()?.finishReason
                if (reason != null) lastFinishReason = reason
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    val acc = sb.toString()
                    if (acc.isNotBlank()) {
                        onChunk?.invoke(acc, modelName)
                    }
                }
            }
            val out = sb.toString()
            val truncation = mapFinishReason(lastFinishReason)
            if (out.isBlank()) {
                if (truncation == TruncationReason.BLOCKED) {
                    throw AiContentBlockedException("Response blocked: ${lastFinishReason?.name}")
                }
                throw IllegalStateException(
                    if (lang == AppLang.VI) "Mô hình AI trả về phản hồi rỗng."
                    else "AI model returned an empty response."
                )
            }
            AiStreamResult(
                text = out,
                modelUsed = modelName,
                serverModelVersion = serverVersion,
                truncationReason = truncation,
                finishReasonName = lastFinishReason?.name
            )
        }
        return routed.value.copy(
            fallbackFromModel = routed.fallbackFromModel,
            fallbackReason = routed.fallbackReason
        )
    }

    suspend fun generateSynthesisReport(
        lang: AppLang,
        compoundContext: String,
        modelPreference: AiModelPreference = AiModelPreference.AUTO_FAST,
        onFallbackNotice: ((fromModel: String, toModel: String, reason: String) -> Unit)? = null
    ): SynthesisReport {
        val prompt = """
            Lập báo cáo nghiên cứu hóa học chuyên sâu 8 phần (A-H) cho chất sau.
            Chỉ dùng thông tin được cung cấp trong mục [Dữ liệu xác minh] từ PubChem làm nguồn xác thực;
            mọi mục suy luận/gợi ý khác phải gắn nhãn [Dự đoán/Gợi ý AI] hoặc [Chưa xác minh].
            KHÔNG bịa số CAS, DOI, bài báo hoặc thông số thực nghiệm chi tiết gây nguy hiểm.
            Thông tin đầu vào:
            $compoundContext
        """.trimIndent()
        val routed = executeWithRouting(
            lang = lang,
            modelPreference = modelPreference,
            modelFactory = { modelId ->
                buildResearchModel(
                    modelName = modelId,
                    level = thinkingLevelFor(modelId, AiResponseLength.CONCISE),
                    lang = lang
                )
            },
            onFallbackNotice = onFallbackNotice
        ) { model, mName ->
            val buf = StringBuilder()
            var serverVersion: String? = null
            model.generateContentStream(prompt).collect { chunk ->
                chunk.modelVersion?.takeIf { it.isNotBlank() }?.let { serverVersion = it }
                buf.append(chunk.text.orEmpty())
            }
            Triple(buf.toString(), mName, serverVersion)
        }
        val (jsonStr, modelUsed, serverVersion) = routed.value
        if (jsonStr.isBlank()) {
            throw IllegalStateException(
                if (lang == AppLang.VI) "AI không trả về dữ liệu JSON báo cáo."
                else "AI returned empty report JSON."
            )
        }
        val json = try {
            JSONObject(jsonStr)
        } catch (e: Exception) {
            throw AiMalformedResponseException("Invalid report JSON returned by model.", e)
        }
        return SynthesisReport(
            identification = json.optString("identification"),
            physicalProperties = json.optString("physicalProperties"),
            chemicalProperties = json.optString("chemicalProperties"),
            literatureNotes = json.optString("literatureNotes"),
            experimentalDesign = json.optString("experimentalDesign"),
            characterization = json.optString("characterization"),
            validation = json.optString("validation"),
            safetyGhs = json.optString("safetyGhs"),
            modelUsed = modelUsed,
            serverModelVersion = serverVersion,
            fallbackFromModel = routed.fallbackFromModel,
            fallbackReason = routed.fallbackReason
        )
    }

    /**
     * Independent live availability probe for any single model ID (NO fallback).
     */
    suspend fun probeSingleModel(lang: AppLang, modelId: String): ModelProbeResult {
        val now = System.currentTimeMillis()
        val start = System.currentTimeMillis()
        val level = thinkingLevelFor(modelId, AiResponseLength.CONCISE)
        return try {
            val model = buildModel(modelId, level, lang, AiResponseLength.CONCISE, sarcasticPersona = false)
            val prompt = if (lang == AppLang.VI) {
                "Trả lời ngắn 1 dòng: OK"
            } else {
                "Reply with one short word: OK"
            }
            val response = withTimeout(timeoutFor(modelId)) { model.generateContent(prompt) }
            val latency = System.currentTimeMillis() - start
            val text = response.text.orEmpty().trim()
            val finish = response.candidates.firstOrNull()?.finishReason?.name
            val serverVersion = response.modelVersion?.takeIf { it.isNotBlank() }
            if (text.isBlank()) {
                ModelProbeResult(
                    modelId = modelId,
                    status = DiagnosticStepStatus.FAILED,
                    serverModelVersion = serverVersion,
                    latencyMs = latency,
                    finishReason = finish,
                    errorCategory = AiErrorCategory.EMPTY_RESPONSE,
                    summary = if (lang == AppLang.VI) {
                        "Phản hồi rỗng (Thinking: $level, FinishReason: ${finish ?: "không rõ"})."
                    } else {
                        "Empty response (Thinking: $level, FinishReason: ${finish ?: "unknown"})."
                    },
                    testedAtEpochMs = now
                )
            } else {
                ModelProbeResult(
                    modelId = modelId,
                    status = DiagnosticStepStatus.PASSED,
                    serverModelVersion = serverVersion,
                    latencyMs = latency,
                    finishReason = finish,
                    summary = if (lang == AppLang.VI) {
                        "Khả dụng sau $latency ms (Thinking: $level)."
                    } else {
                        "Available in $latency ms (Thinking: $level)."
                    },
                    responsePreview = text.take(200),
                    testedAtEpochMs = now
                )
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            val latency = System.currentTimeMillis() - start
            val rawDetail = formatTechnicalErrorDetail(e)
            logAiError("probeSingleModel($modelId) timed out after ${latency}ms", e)
            ModelProbeResult(
                modelId = modelId,
                status = DiagnosticStepStatus.FAILED,
                latencyMs = latency,
                errorCategory = AiErrorCategory.TIMEOUT,
                summary = friendlyAiError(e, lang),
                rawErrorDetail = rawDetail,
                testedAtEpochMs = now
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            val rawDetail = formatTechnicalErrorDetail(e)
            logAiError("probeSingleModel($modelId) failed after ${latency}ms", e)
            ModelProbeResult(
                modelId = modelId,
                status = DiagnosticStepStatus.FAILED,
                latencyMs = latency,
                errorCategory = classifyAiError(e),
                summary = friendlyAiError(e, lang),
                rawErrorDetail = rawDetail,
                testedAtEpochMs = now
            )
        }
    }

    suspend fun testConnection(lang: AppLang): Pair<String, Long> {
        val result = testShortRequestPrimary(lang)
        if (result.status == DiagnosticStepStatus.FAILED) {
            throw IllegalStateException(result.summary)
        }
        val latency = result.latencyMs ?: 0L
        return "${result.modelUsed} ($latency ms)" to latency
    }

    /**
     * Diagnostic 1: Direct unary call to PRIMARY_MODEL_ID (NO fallback).
     */
    suspend fun testShortRequestPrimary(lang: AppLang): DiagnosticStepResult {
        val now = System.currentTimeMillis()
        val start = System.currentTimeMillis()
        return try {
            val model = buildModel(PRIMARY_MODEL_ID, thinkingLevelFor(PRIMARY_MODEL_ID, AiResponseLength.CONCISE), lang, AiResponseLength.CONCISE, sarcasticPersona = false)
            val prompt = if (lang == AppLang.VI) {
                "Trả lời đúng 1 dòng ngắn: OK — H₂SO₄ là axit mạnh."
            } else {
                "Reply with one short line: OK — H₂SO₄ is a strong acid."
            }
            val response = withTimeout(PRIMARY_TIMEOUT_MS) { model.generateContent(prompt) }
            val latency = System.currentTimeMillis() - start
            val text = response.text.orEmpty().trim()
            val finish = response.candidates.firstOrNull()?.finishReason?.name
            val serverVersion = response.modelVersion?.takeIf { it.isNotBlank() }
            if (text.isBlank()) {
                DiagnosticStepResult(
                    id = DiagnosticStepId.SHORT_REQUEST,
                    status = DiagnosticStepStatus.FAILED,
                    modelUsed = PRIMARY_MODEL_ID,
                    serverModelVersion = serverVersion,
                    latencyMs = latency,
                    finishReason = finish,
                    errorCategory = AiErrorCategory.EMPTY_RESPONSE,
                    summary = if (lang == AppLang.VI) {
                        "$PRIMARY_MODEL_ID trả về nội dung rỗng (FinishReason: ${finish ?: "không rõ"})."
                    } else {
                        "$PRIMARY_MODEL_ID returned empty text (FinishReason: ${finish ?: "unknown"})."
                    },
                    testedAtEpochMs = now
                )
            } else {
                DiagnosticStepResult(
                    id = DiagnosticStepId.SHORT_REQUEST,
                    status = DiagnosticStepStatus.PASSED,
                    modelUsed = PRIMARY_MODEL_ID,
                    serverModelVersion = serverVersion,
                    latencyMs = latency,
                    finishReason = finish,
                    summary = if (lang == AppLang.VI) {
                        "Nhận phản hồi thật từ $PRIMARY_MODEL_ID sau $latency ms (FinishReason: ${finish ?: "STOP"})."
                    } else {
                        "Received live response from $PRIMARY_MODEL_ID in $latency ms (FinishReason: ${finish ?: "STOP"})."
                    },
                    responsePreview = text.take(400),
                    testedAtEpochMs = now
                )
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            val latency = System.currentTimeMillis() - start
            val rawDetail = formatTechnicalErrorDetail(e)
            logAiError("testShortRequestPrimary timed out", e)
            DiagnosticStepResult(
                id = DiagnosticStepId.SHORT_REQUEST,
                status = DiagnosticStepStatus.FAILED,
                modelUsed = PRIMARY_MODEL_ID,
                latencyMs = latency,
                errorCategory = AiErrorCategory.TIMEOUT,
                summary = friendlyAiError(e, lang),
                rawErrorDetail = rawDetail,
                testedAtEpochMs = now
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            val rawDetail = formatTechnicalErrorDetail(e)
            logAiError("testShortRequestPrimary failed", e)
            DiagnosticStepResult(
                id = DiagnosticStepId.SHORT_REQUEST,
                status = DiagnosticStepStatus.FAILED,
                modelUsed = PRIMARY_MODEL_ID,
                latencyMs = latency,
                errorCategory = classifyAiError(e),
                summary = friendlyAiError(e, lang),
                rawErrorDetail = rawDetail,
                testedAtEpochMs = now
            )
        }
    }

    /**
     * Diagnostic 2: Direct 2-turn streaming conversation test on PRIMARY_MODEL_ID (NO fallback).
     */
    suspend fun testStreamingAndMultiTurnPrimary(lang: AppLang): DiagnosticStepResult {
        val now = System.currentTimeMillis()
        val start = System.currentTimeMillis()
        var firstTokenMs: Long? = null
        var totalChunks = 0
        var lastFinish: String? = null
        var serverVersion: String? = null
        return try {
            val model = buildModel(PRIMARY_MODEL_ID, thinkingLevelFor(PRIMARY_MODEL_ID, AiResponseLength.CONCISE), lang, AiResponseLength.CONCISE, sarcasticPersona = false)
            val turn1Prompt = if (lang == AppLang.VI) {
                "Hãy ghi nhớ thông tin mẫu thử sau: mã mẫu IRID-742, dung dịch KMnO₄ nồng độ 0,02 M. Chỉ trả lời: ĐÃ GHI NHỚ."
            } else {
                "Remember this sample: code IRID-742, KMnO₄ solution at 0.02 M. Reply only: NOTED."
            }
            val turn2Prompt = if (lang == AppLang.VI) {
                "Liệt kê lại chính xác mã mẫu, công thức hóa học và nồng độ bạn vừa ghi nhớ ở lượt trước."
            } else {
                "Repeat the exact sample code, chemical formula, and concentration from the previous turn."
            }

            val turn1Buf = StringBuilder()
            val t1Start = System.currentTimeMillis()
            val chat1 = model.startChat(history = emptyList())
            withTimeout(PRIMARY_TIMEOUT_MS) {
                chat1.sendMessageStream(turn1Prompt).collect { chunk ->
                    chunk.modelVersion?.takeIf { it.isNotBlank() }?.let { serverVersion = it }
                    chunk.candidates.firstOrNull()?.finishReason?.name?.let { lastFinish = it }
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        if (firstTokenMs == null) firstTokenMs = System.currentTimeMillis() - t1Start
                        totalChunks++
                        turn1Buf.append(delta)
                    }
                }
            }
            val turn1Text = turn1Buf.toString().trim()
            if (turn1Text.isBlank()) {
                return DiagnosticStepResult(
                    id = DiagnosticStepId.STREAM_MULTITURN,
                    status = DiagnosticStepStatus.FAILED,
                    modelUsed = PRIMARY_MODEL_ID,
                    serverModelVersion = serverVersion,
                    latencyMs = System.currentTimeMillis() - start,
                    ttftMs = firstTokenMs,
                    chunkCount = totalChunks,
                    finishReason = lastFinish,
                    errorCategory = AiErrorCategory.EMPTY_RESPONSE,
                    summary = if (lang == AppLang.VI) "Lượt 1 không nhận được chunk văn bản." else "Turn 1 returned no text chunks.",
                    testedAtEpochMs = now
                )
            }

            val turn2History = listOf(
                content("user") { text(turn1Prompt) },
                content("model") { text(turn1Text) }
            )
            val turn2Buf = StringBuilder()
            val chat2 = model.startChat(history = turn2History)
            withTimeout(PRIMARY_TIMEOUT_MS) {
                chat2.sendMessageStream(turn2Prompt).collect { chunk ->
                    chunk.modelVersion?.takeIf { it.isNotBlank() }?.let { serverVersion = it }
                    chunk.candidates.firstOrNull()?.finishReason?.name?.let { lastFinish = it }
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        totalChunks++
                        turn2Buf.append(delta)
                    }
                }
            }
            val turn2Text = turn2Buf.toString().trim()
            val latency = System.currentTimeMillis() - start
            val recalled = evaluateMultiTurnRecall(turn2Text, listOf("IRID-742", "KMnO4", "0.02"))
            val preview = if (lang == AppLang.VI) {
                "Lượt 1: $turn1Text\nLượt 2: $turn2Text"
            } else {
                "Turn 1: $turn1Text\nTurn 2: $turn2Text"
            }
            DiagnosticStepResult(
                id = DiagnosticStepId.STREAM_MULTITURN,
                status = if (recalled && totalChunks >= 2) DiagnosticStepStatus.PASSED else DiagnosticStepStatus.FAILED,
                modelUsed = PRIMARY_MODEL_ID,
                serverModelVersion = serverVersion,
                latencyMs = latency,
                ttftMs = firstTokenMs,
                chunkCount = totalChunks,
                finishReason = lastFinish,
                errorCategory = if (recalled) AiErrorCategory.NONE else AiErrorCategory.OTHER,
                summary = if (recalled) {
                    if (lang == AppLang.VI) {
                        "Stream $totalChunks chunk, TTFT ${firstTokenMs ?: 0} ms; giữ đúng ngữ cảnh (IRID-742, KMnO₄, 0,02 M)."
                    } else {
                        "Streamed $totalChunks chunks, TTFT ${firstTokenMs ?: 0} ms; retained full context (IRID-742, KMnO₄, 0.02 M)."
                    }
                } else {
                    if (lang == AppLang.VI) {
                        "Đã stream $totalChunks chunk nhưng lượt 2 không nhớ đủ thông tin mẫu từ lượt 1."
                    } else {
                        "Streamed $totalChunks chunks, but turn 2 missed context from turn 1."
                    }
                },
                responsePreview = preview.take(400),
                testedAtEpochMs = now
            )
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            val rawDetail = formatTechnicalErrorDetail(e)
            logAiError("testStreamingAndMultiTurnPrimary timed out", e)
            DiagnosticStepResult(
                id = DiagnosticStepId.STREAM_MULTITURN,
                status = DiagnosticStepStatus.FAILED,
                modelUsed = PRIMARY_MODEL_ID,
                serverModelVersion = serverVersion,
                latencyMs = System.currentTimeMillis() - start,
                ttftMs = firstTokenMs,
                chunkCount = totalChunks,
                finishReason = lastFinish,
                errorCategory = AiErrorCategory.TIMEOUT,
                summary = friendlyAiError(e, lang),
                rawErrorDetail = rawDetail,
                testedAtEpochMs = now
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val rawDetail = formatTechnicalErrorDetail(e)
            logAiError("testStreamingAndMultiTurnPrimary failed", e)
            DiagnosticStepResult(
                id = DiagnosticStepId.STREAM_MULTITURN,
                status = DiagnosticStepStatus.FAILED,
                modelUsed = PRIMARY_MODEL_ID,
                serverModelVersion = serverVersion,
                latencyMs = System.currentTimeMillis() - start,
                ttftMs = firstTokenMs,
                chunkCount = totalChunks,
                finishReason = lastFinish,
                errorCategory = classifyAiError(e),
                summary = friendlyAiError(e, lang),
                rawErrorDetail = rawDetail,
                testedAtEpochMs = now
            )
        }
    }

    /**
     * Diagnostic 3: Direct multimodal chemical image analysis on PRIMARY_MODEL_ID (NO fallback).
     */
    suspend fun testChemicalImagePrimary(lang: AppLang, bitmap: Bitmap): DiagnosticStepResult {
        val now = System.currentTimeMillis()
        val start = System.currentTimeMillis()
        var firstTokenMs: Long? = null
        var chunks = 0
        var lastFinish: String? = null
        var serverVersion: String? = null
        return try {
            val safeBmp = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                bitmap
            }
            val model = buildModel(PRIMARY_MODEL_ID, thinkingLevelFor(PRIMARY_MODEL_ID, AiResponseLength.CONCISE), lang, AiResponseLength.CONCISE, sarcasticPersona = false)
            val payload = content("user") {
                image(safeBmp)
                text(
                    if (lang == AppLang.VI) {
                        "Đọc ngắn gọn toàn bộ công thức hóa học, nồng độ, pH và phương trình xuất hiện trong ảnh (1–4 dòng)."
                    } else {
                        "Concisely read all chemical formulas, concentration, pH, and equations visible in this image (1–4 lines)."
                    }
                )
            }
            val buf = StringBuilder()
            withTimeout(PRIMARY_TIMEOUT_MS) {
                model.generateContentStream(payload).collect { chunk ->
                    chunk.modelVersion?.takeIf { it.isNotBlank() }?.let { serverVersion = it }
                    chunk.candidates.firstOrNull()?.finishReason?.name?.let { lastFinish = it }
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        if (firstTokenMs == null) firstTokenMs = System.currentTimeMillis() - start
                        chunks++
                        buf.append(delta)
                    }
                }
            }
            val latency = System.currentTimeMillis() - start
            val out = buf.toString().trim()
            if (out.isBlank()) {
                DiagnosticStepResult(
                    id = DiagnosticStepId.CHEMICAL_IMAGE,
                    status = DiagnosticStepStatus.FAILED,
                    modelUsed = PRIMARY_MODEL_ID,
                    serverModelVersion = serverVersion,
                    latencyMs = latency,
                    ttftMs = firstTokenMs,
                    chunkCount = chunks,
                    finishReason = lastFinish,
                    errorCategory = AiErrorCategory.EMPTY_RESPONSE,
                    summary = if (lang == AppLang.VI) "Mô hình không trả về mô tả ảnh." else "Model returned empty image description.",
                    testedAtEpochMs = now
                )
            } else {
                DiagnosticStepResult(
                    id = DiagnosticStepId.CHEMICAL_IMAGE,
                    status = DiagnosticStepStatus.PASSED,
                    modelUsed = PRIMARY_MODEL_ID,
                    serverModelVersion = serverVersion,
                    latencyMs = latency,
                    ttftMs = firstTokenMs,
                    chunkCount = chunks,
                    finishReason = lastFinish,
                    summary = if (lang == AppLang.VI) {
                        "Đọc ảnh ${safeBmp.width}×${safeBmp.height}px thành công ($latency ms, TTFT ${firstTokenMs ?: 0} ms)."
                    } else {
                        "Analyzed ${safeBmp.width}×${safeBmp.height}px image ($latency ms, TTFT ${firstTokenMs ?: 0} ms)."
                    },
                    responsePreview = out.take(400),
                    testedAtEpochMs = now
                )
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            val rawDetail = formatTechnicalErrorDetail(e)
            logAiError("testChemicalImagePrimary timed out", e)
            DiagnosticStepResult(
                id = DiagnosticStepId.CHEMICAL_IMAGE,
                status = DiagnosticStepStatus.FAILED,
                modelUsed = PRIMARY_MODEL_ID,
                serverModelVersion = serverVersion,
                latencyMs = System.currentTimeMillis() - start,
                ttftMs = firstTokenMs,
                chunkCount = chunks,
                finishReason = lastFinish,
                errorCategory = AiErrorCategory.TIMEOUT,
                summary = friendlyAiError(e, lang),
                rawErrorDetail = rawDetail,
                testedAtEpochMs = now
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val rawDetail = formatTechnicalErrorDetail(e)
            logAiError("testChemicalImagePrimary failed", e)
            DiagnosticStepResult(
                id = DiagnosticStepId.CHEMICAL_IMAGE,
                status = DiagnosticStepStatus.FAILED,
                modelUsed = PRIMARY_MODEL_ID,
                serverModelVersion = serverVersion,
                latencyMs = System.currentTimeMillis() - start,
                ttftMs = firstTokenMs,
                chunkCount = chunks,
                finishReason = lastFinish,
                errorCategory = classifyAiError(e),
                summary = friendlyAiError(e, lang),
                rawErrorDetail = rawDetail,
                testedAtEpochMs = now
            )
        }
    }

    /**
     * Diagnostic 4: Inspects real Firebase App Check token availability & expiry WITHOUT
     * logging, returning, or displaying the raw token secret.
     */
    suspend fun inspectAppCheckStatus(lang: AppLang): DiagnosticStepResult {
        val now = System.currentTimeMillis()
        val start = System.currentTimeMillis()
        return try {
            val tokenResult = withTimeout(10_000L) {
                suspendCancellableCoroutine<Pair<Boolean, Long>> { cont ->
                    FirebaseAppCheck.getInstance()
                        .getAppCheckToken(false)
                        .addOnSuccessListener { token ->
                            if (cont.isActive) {
                                val remainingSec = ((token.expireTimeMillis - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                                cont.resume(token.token.isNotBlank() to remainingSec)
                            }
                        }
                        .addOnFailureListener { exc ->
                            if (cont.isActive) cont.resumeWithException(exc)
                        }
                }
            }
            val latency = System.currentTimeMillis() - start
            val (valid, expiresSec) = tokenResult
            DiagnosticStepResult(
                id = DiagnosticStepId.APP_CHECK_HEALTH,
                status = if (valid) DiagnosticStepStatus.PASSED else DiagnosticStepStatus.FAILED,
                modelUsed = "Firebase App Check",
                latencyMs = latency,
                appCheckValid = valid,
                appCheckExpiresInSec = expiresSec,
                errorCategory = if (valid) AiErrorCategory.NONE else AiErrorCategory.APP_CHECK,
                summary = if (valid) {
                    if (lang == AppLang.VI) {
                        "App Check hợp lệ (còn hạn ~${expiresSec / 60} phút; đã ẩn giá trị token). Timeout: ${PRIMARY_TIMEOUT_MS / 1000}s / ${BACKUP_TIMEOUT_MS / 1000}s."
                    } else {
                        "App Check valid (~${expiresSec / 60} min left; token hidden). Timeouts: ${PRIMARY_TIMEOUT_MS / 1000}s / ${BACKUP_TIMEOUT_MS / 1000}s."
                    }
                } else {
                    if (lang == AppLang.VI) {
                        "App Check trả về token rỗng. Các lệnh gọi Gemini sẽ bị HTTP 401/403."
                    } else {
                        "App Check returned an empty token. Gemini calls will fail with HTTP 401/403."
                    }
                },
                testedAtEpochMs = now
            )
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            val rawDetail = formatTechnicalErrorDetail(e)
            logAiError("inspectAppCheckStatus timed out", e)
            DiagnosticStepResult(
                id = DiagnosticStepId.APP_CHECK_HEALTH,
                status = DiagnosticStepStatus.FAILED,
                modelUsed = "Firebase App Check",
                latencyMs = System.currentTimeMillis() - start,
                appCheckValid = false,
                errorCategory = AiErrorCategory.TIMEOUT,
                summary = friendlyAiError(e, lang),
                rawErrorDetail = rawDetail,
                testedAtEpochMs = now
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val rawDetail = formatTechnicalErrorDetail(e)
            logAiError("inspectAppCheckStatus failed", e)
            DiagnosticStepResult(
                id = DiagnosticStepId.APP_CHECK_HEALTH,
                status = DiagnosticStepStatus.FAILED,
                modelUsed = "Firebase App Check",
                latencyMs = System.currentTimeMillis() - start,
                appCheckValid = false,
                errorCategory = classifyAiError(e),
                summary = friendlyAiError(e, lang),
                rawErrorDetail = rawDetail,
                testedAtEpochMs = now
            )
        }
    }

    /**
     * Real coroutine timeout probe on PRIMARY_MODEL_ID (1ms window) to verify timeout
     * cancellation and Vietnamese error classification end-to-end without mocking.
     */
    suspend fun testTimeoutProbePrimary(lang: AppLang): Pair<AiErrorCategory, String> {
        return try {
            val model = buildModel(PRIMARY_MODEL_ID, thinkingLevelFor(PRIMARY_MODEL_ID, AiResponseLength.CONCISE), lang, AiResponseLength.CONCISE, sarcasticPersona = false)
            withTimeout(1L) {
                model.generateContent("OK")
            }
            AiErrorCategory.NONE to if (lang == AppLang.VI) {
                "Yêu cầu hoàn tất nhanh hơn 1 ms."
            } else {
                "Request completed in under 1 ms."
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            AiErrorCategory.TIMEOUT to friendlyAiError(e, lang)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val rawDetail = formatTechnicalErrorDetail(e)
            logAiError("testTimeoutProbePrimary failed", e)
            classifyAiError(e) to "${friendlyAiError(e, lang)} [$rawDetail]"
        }
    }
}
