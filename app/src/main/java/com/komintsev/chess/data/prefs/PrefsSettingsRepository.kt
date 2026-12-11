package com.komintsev.chess.data.prefs

import android.content.Context
import androidx.core.content.edit
import com.komintsev.chess.R
import com.komintsev.chess.domain.model.AppSettings
import com.komintsev.chess.domain.repository.SessionRepository
import com.komintsev.chess.domain.repository.SettingsRepository

/**
 * Настройки в SharedPreferences. Если имена игроков не заданы:
 * белые — имя вошедшего пользователя, чёрные — «Соперник» (из strings.xml).
 */
class PrefsSettingsRepository(
    private val context: Context,
    private val sessionRepository: SessionRepository
) : SettingsRepository {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    override fun getSettings(): AppSettings {
        val defaultWhite = sessionRepository.currentSession()?.name?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.default_white_name)
        return AppSettings(
            whiteName = prefs.getString(KEY_WHITE, null)?.takeIf { it.isNotBlank() } ?: defaultWhite,
            blackName = prefs.getString(KEY_BLACK, null)?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.default_black_name),
            darkTheme = prefs.getBoolean(KEY_DARK, false),
            reminderEnabled = prefs.getBoolean(KEY_REMINDER, false),
            reminderHour = prefs.getInt(KEY_HOUR, DEFAULT_HOUR),
            reminderMinute = prefs.getInt(KEY_MINUTE, 0)
        )
    }

    override fun savePlayerNames(whiteName: String, blackName: String) {
        prefs.edit {
            putString(KEY_WHITE, whiteName.trim())
            putString(KEY_BLACK, blackName.trim())
        }
    }

    override fun setDarkTheme(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DARK, enabled) }
    }

    override fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        prefs.edit {
            putBoolean(KEY_REMINDER, enabled)
            putInt(KEY_HOUR, hour)
            putInt(KEY_MINUTE, minute)
        }
    }

    /** Сброс имён при выходе, чтобы следующий пользователь не увидел чужие имена. */
    override fun clearPlayerNames() {
        prefs.edit {
            remove(KEY_WHITE)
            remove(KEY_BLACK)
        }
    }

    private companion object {
        const val KEY_WHITE = "white_name"
        const val KEY_BLACK = "black_name"
        const val KEY_DARK = "dark_theme"
        const val KEY_REMINDER = "reminder_enabled"
        const val KEY_HOUR = "reminder_hour"
        const val KEY_MINUTE = "reminder_minute"
        const val DEFAULT_HOUR = 19
    }
}
