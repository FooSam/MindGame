package com.example.data.repository

import android.content.SharedPreferences
import com.example.data.model.AppLanguage
import com.example.data.model.Country
import com.example.ui.theme.AppThemeStyle
import java.util.UUID

/**
 * 玩家偏好設定與本地持久化存取層（自 GameViewModel 抽離，集中管理 SharedPreferences 鍵值）
 */
class PlayerSettingsStore(private val prefs: SharedPreferences) {

    fun loadLanguage(): AppLanguage =
        prefs.getString(KEY_LANGUAGE, null)?.let { code ->
            AppLanguage.values().firstOrNull { it.code == code }
        } ?: AppLanguage.TRADITIONAL_CHINESE

    fun saveLanguage(lang: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, lang.code).apply()
    }

    fun loadTheme(): AppThemeStyle =
        prefs.getString(KEY_THEME, null)?.let { key ->
            AppThemeStyle.values().firstOrNull { it.key == key }
        } ?: AppThemeStyle.SNOW_WHITE

    fun saveTheme(style: AppThemeStyle) {
        prefs.edit().putString(KEY_THEME, style.key).apply()
    }

    fun loadPlayerName(): String =
        prefs.getString(KEY_PLAYER_NAME, "玩家 1") ?: "玩家 1"

    fun savePlayerName(name: String) {
        prefs.edit().putString(KEY_PLAYER_NAME, name).apply()
    }

    fun loadOrCreatePlayerId(): String =
        prefs.getString(KEY_PLAYER_UUID, null) ?: run {
            val newId = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_PLAYER_UUID, newId).apply()
            newId
        }

    fun loadCountry(): Country =
        prefs.getString(KEY_COUNTRY_CODE, null)?.let { Country.fromCode(it) }
            ?: Country.detectDefaultCountry()

    fun saveCountry(country: Country) {
        prefs.edit().putString(KEY_COUNTRY_CODE, country.code).apply()
    }

    fun loadFullScreen(): Boolean = prefs.getBoolean(KEY_FULLSCREEN, true)

    fun saveFullScreen(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FULLSCREEN, enabled).apply()
    }

    fun loadSfxEnabled(): Boolean = prefs.getBoolean(KEY_SFX, true)

    fun saveSfxEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SFX, enabled).apply()
    }

    fun loadBgmEnabled(): Boolean = prefs.getBoolean(KEY_BGM, false)

    fun saveBgmEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BGM, enabled).apply()
    }

    fun loadEmojiRiddleSolvedIds(): Set<Int> {
        val raw = prefs.getString(KEY_EMOJI_RIDDLE_SOLVED, null) ?: return emptySet()
        if (raw.isBlank()) return emptySet()
        return raw.split(',').mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun saveEmojiRiddleSolvedIds(ids: Set<Int>) {
        prefs.edit().putString(KEY_EMOJI_RIDDLE_SOLVED, ids.joinToString(",")).apply()
    }

    companion object {
        private const val KEY_LANGUAGE = "pref_language"
        private const val KEY_THEME = "pref_theme"
        private const val KEY_PLAYER_NAME = "pref_player_name"
        private const val KEY_PLAYER_UUID = "pref_player_uuid"
        private const val KEY_COUNTRY_CODE = "pref_country_code"
        private const val KEY_FULLSCREEN = "pref_fullscreen"
        private const val KEY_SFX = "pref_sfx"
        private const val KEY_BGM = "pref_bgm"
        private const val KEY_EMOJI_RIDDLE_SOLVED = "pref_emoji_riddle_solved_ids"
    }
}
