package com.example.data.security

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.StudioThemeVariant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "nethsara_studio_prefs")

data class StudioSettings(
    val defaultAiModel: String = DEFAULT_GEMINI_MODEL,
    val themeVariant: StudioThemeVariant = StudioThemeVariant.DARK_GREEN,
    val editorFontSizeSp: Int = 13,
    val tabSize: Int = 4,
    val wordWrap: Boolean = false,
    val showLineNumbers: Boolean = true,
    val autoIndent: Boolean = true,
    val autoBackupBeforeAiFix: Boolean = true,
    val activeProjectId: Long = -1L
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-3.8-flash"
    }
}

private val SUPPORTED_GEMINI_MODELS = setOf(
    "gemini-3.8-flash",
    "gemini-3.5-flash",
    "gemini-3.5-flash-lite",
    "gemini-3.1-flash-lite"
)

class StudioPreferences(private val context: Context) {

    private object Keys {
        val DEFAULT_MODEL = stringPreferencesKey("default_ai_model")
        val THEME_VARIANT = stringPreferencesKey("theme_variant")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size")
        val TAB_SIZE = intPreferencesKey("tab_size")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val SHOW_LINE_NUMBERS = booleanPreferencesKey("show_line_numbers")
        val AUTO_INDENT = booleanPreferencesKey("auto_indent")
        val AUTO_BACKUP_AI_FIX = booleanPreferencesKey("auto_backup_ai_fix")
        val ACTIVE_PROJECT_ID = longPreferencesKey("active_project_id")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_VARIANT] ?: StudioThemeVariant.DARK_GREEN.name
        val themeVariant = StudioThemeVariant.entries.firstOrNull { it.name == themeName }
            ?: StudioThemeVariant.DARK_GREEN
        StudioSettings(
            defaultAiModel = prefs[Keys.DEFAULT_MODEL]
                ?.takeIf { it in SUPPORTED_GEMINI_MODELS }
                ?: StudioSettings.DEFAULT_GEMINI_MODEL,
            themeVariant = themeVariant,
            editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 13,
            tabSize = prefs[Keys.TAB_SIZE] ?: 4,
            wordWrap = prefs[Keys.WORD_WRAP] ?: false,
            showLineNumbers = prefs[Keys.SHOW_LINE_NUMBERS] ?: true,
            autoIndent = prefs[Keys.AUTO_INDENT] ?: true,
            autoBackupBeforeAiFix = prefs[Keys.AUTO_BACKUP_AI_FIX] ?: true,
            activeProjectId = prefs[Keys.ACTIVE_PROJECT_ID] ?: -1L
        )
    }

    suspend fun setDefaultAiModel(model: String) {
        context.studioDataStore.edit { it[Keys.DEFAULT_MODEL] = model }
    }

    suspend fun setThemeVariant(variant: StudioThemeVariant) {
        context.studioDataStore.edit { it[Keys.THEME_VARIANT] = variant.name }
    }

    suspend fun setEditorFontSize(sizeSp: Int) {
        context.studioDataStore.edit { it[Keys.EDITOR_FONT_SIZE] = sizeSp.coerceIn(10, 22) }
    }

    suspend fun setTabSize(spaces: Int) {
        context.studioDataStore.edit { it[Keys.TAB_SIZE] = spaces.coerceIn(2, 8) }
    }

    suspend fun setWordWrap(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.WORD_WRAP] = enabled }
    }

    suspend fun setShowLineNumbers(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.SHOW_LINE_NUMBERS] = enabled }
    }

    suspend fun setAutoIndent(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_INDENT] = enabled }
    }

    suspend fun setAutoBackupBeforeAiFix(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_BACKUP_AI_FIX] = enabled }
    }

    suspend fun setActiveProjectId(projectId: Long) {
        context.studioDataStore.edit { it[Keys.ACTIVE_PROJECT_ID] = projectId }
    }
}
