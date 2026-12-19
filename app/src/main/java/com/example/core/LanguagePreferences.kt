package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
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
 * Persisted 2-model AI routing mode for Irid lab.
 * [AUTO_FAST] prioritizes ultra-fast gemini-3.5-flash-lite and visibly falls back to
 * gemini-3.8-flash on eligible transient errors (timeout/429/503/504).
 */
enum class AiModelPreference(
    val code: String,
    val labelVi: String,
    val labelEn: String,
    val descVi: String,
    val descEn: String
) {
    AUTO_FAST(
        code = "auto_fast",
        labelVi = "Tự động — Nhanh (khuyên dùng)",
        labelEn = "Auto — Fast (Recommended)",
        descVi = "Ưu tiên gemini-3.5-flash-lite (phản hồi nhanh 1–2 giây); tự chuyển sang gemini-3.8-flash khi quá tải hoặc timeout.",
        descEn = "Prioritizes fast gemini-3.5-flash-lite (1–2s response); visibly falls back to gemini-3.8-flash on overload or timeout."
    ),
    SMART_38_FLASH(
        code = "smart_38_flash",
        labelVi = "Ưu tiên gemini-3.8-flash",
        labelEn = "gemini-3.8-flash first",
        descVi = "Ưu tiên gemini-3.8-flash (Thinking.LOW); tự dự phòng về gemini-3.5-flash-lite nếu chậm hoặc lỗi 429/503.",
        descEn = "Prioritizes gemini-3.8-flash (Thinking.LOW); falls back to gemini-3.5-flash-lite if slow or overloaded."
    ),
    LITE_ONLY(
        code = "lite_only",
        labelVi = "Chỉ gemini-3.5-flash-lite",
        labelEn = "gemini-3.5-flash-lite only",
        descVi = "Cố định model nhẹ, tốc độ cao gemini-3.5-flash-lite. Không chuyển model dự phòng.",
        descEn = "Locks requests to fast gemini-3.5-flash-lite with no fallback."
    );

    fun label(lang: AppLang): String = if (lang == AppLang.VI) labelVi else labelEn
    fun description(lang: AppLang): String = if (lang == AppLang.VI) descVi else descEn

    companion object {
        fun fromCode(code: String?): AiModelPreference = when (code) {
            AUTO_FAST.code, "auto_hydrogen", "hydrogen_only" -> AUTO_FAST
            SMART_38_FLASH.code, "backup_38_flash" -> SMART_38_FLASH
            LITE_ONLY.code, "lite_35_flash" -> LITE_ONLY
            else -> AUTO_FAST
        }
    }
}

class LanguagePreferences(private val context: Context) {
    private val langKey = stringPreferencesKey("app_language")
    private val aiLengthKey = stringPreferencesKey("ai_response_length")
    private val aiModelPrefKey = stringPreferencesKey("ai_model_preference")
    private val soundEnabledKey = booleanPreferencesKey("sound_effects_enabled")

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

    val soundEffectsEnabledFlow: Flow<Boolean> = context.labDataStore.data.map { prefs ->
        prefs[soundEnabledKey] ?: true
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

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        context.labDataStore.edit { prefs ->
            prefs[soundEnabledKey] = enabled
        }
    }
}
