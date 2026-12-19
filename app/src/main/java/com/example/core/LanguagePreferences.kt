package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.labDataStore by preferencesDataStore(name = "chemlab_settings")

/**
 * User-selectable response verbosity for the AI Chemistry Assistant.
 * Default is [CONCISE] so answers go straight to the point.
 */
enum class AiResponseLength(
    val code: String,
    val labelVi: String,
    val labelEn: String,
    val maxOutputTokens: Int
) {
    CONCISE("concise", "Ngắn gọn", "Concise", 2048),
    STANDARD("standard", "Tiêu chuẩn", "Standard", 4096),
    DEEP("deep", "Chuyên sâu", "Detailed", 8192);

    fun label(lang: AppLang): String = if (lang == AppLang.VI) labelVi else labelEn

    companion object {
        fun fromCode(code: String?): AiResponseLength =
            entries.firstOrNull { it.code == code } ?: CONCISE
    }
}

/**
 * Persisted 3-tier AI model routing mode for Irid lab.
 * [AUTO_HYDROGEN] prioritizes gemini-4-hydrogen and only visibly falls back to
 * gemini-3.8-flash on eligible transient errors (never silently to Flash-Lite).
 */
enum class AiModelPreference(
    val code: String,
    val labelVi: String,
    val labelEn: String,
    val descVi: String,
    val descEn: String
) {
    AUTO_HYDROGEN(
        code = "auto_hydrogen",
        labelVi = "Tự động (ưu tiên Hydrogen)",
        labelEn = "Auto (Hydrogen first)",
        descVi = "Ưu tiên gemini-4-hydrogen; chỉ dự phòng sang gemini-3.8-flash khi lỗi tạm thời (timeout/429/503/504) và báo rõ. Không tự hạ về Flash-Lite.",
        descEn = "Prioritizes gemini-4-hydrogen; visibly falls back only to gemini-3.8-flash on transient errors (timeout/429/503/504). Never silently uses Flash-Lite."
    ),
    HYDROGEN_ONLY(
        code = "hydrogen_only",
        labelVi = "Chỉ gemini-4-hydrogen",
        labelEn = "gemini-4-hydrogen only",
        descVi = "Cố định model chính gemini-4-hydrogen. Không chuyển model dự phòng nếu lỗi.",
        descEn = "Locks requests to gemini-4-hydrogen with no fallback on error."
    ),
    BACKUP_38_FLASH(
        code = "backup_38_flash",
        labelVi = "Chỉ gemini-3.8-flash",
        labelEn = "gemini-3.8-flash only",
        descVi = "Cố định model dự phòng cân bằng tốc độ/chất lượng gemini-3.8-flash. Không fallback.",
        descEn = "Locks requests to balanced backup model gemini-3.8-flash with no fallback."
    ),
    LITE_35_FLASH(
        code = "lite_35_flash",
        labelVi = "Tiết kiệm gemini-3.5-flash-lite",
        labelEn = "Economy gemini-3.5-flash-lite",
        descVi = "Chủ động dùng model nhẹ, nhanh nhất gemini-3.5-flash-lite. Không fallback.",
        descEn = "Manually selects lightweight economy model gemini-3.5-flash-lite with no fallback."
    );

    fun label(lang: AppLang): String = if (lang == AppLang.VI) labelVi else labelEn
    fun description(lang: AppLang): String = if (lang == AppLang.VI) descVi else descEn

    companion object {
        fun fromCode(code: String?): AiModelPreference =
            entries.firstOrNull { it.code == code } ?: AUTO_HYDROGEN
    }
}

class LanguagePreferences(private val context: Context) {
    private val langKey = stringPreferencesKey("app_language")
    private val aiLengthKey = stringPreferencesKey("ai_response_length")
    private val aiModelPrefKey = stringPreferencesKey("ai_model_preference")

    val languageFlow: Flow<AppLang> = context.labDataStore.data.map { prefs ->
        when (prefs[langKey]) {
            AppLang.EN.code -> AppLang.EN
            else -> AppLang.VI
        }
    }

    val aiResponseLengthFlow: Flow<AiResponseLength> = context.labDataStore.data.map { prefs ->
        AiResponseLength.fromCode(prefs[aiLengthKey])
    }

    val aiModelPreferenceFlow: Flow<AiModelPreference> = context.labDataStore.data.map { prefs ->
        AiModelPreference.fromCode(prefs[aiModelPrefKey])
    }

    suspend fun setLanguage(lang: AppLang) {
        context.labDataStore.edit { prefs ->
            prefs[langKey] = lang.code
        }
    }

    suspend fun setAiResponseLength(length: AiResponseLength) {
        context.labDataStore.edit { prefs ->
            prefs[aiLengthKey] = length.code
        }
    }

    suspend fun setAiModelPreference(pref: AiModelPreference) {
        context.labDataStore.edit { prefs ->
            prefs[aiModelPrefKey] = pref.code
        }
    }
}
