package com.komintsev.chess.data.prefs

import android.content.Context
import androidx.core.content.edit
import com.komintsev.chess.domain.model.Session
import com.komintsev.chess.domain.repository.SessionRepository

/** Запоминаем вошедшего пользователя в SharedPreferences, чтобы не вводить пароль при каждом запуске. */
class PrefsSessionRepository(context: Context) : SessionRepository {

    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    override fun currentSession(): Session? {
        if (!prefs.contains(KEY_USER_ID)) return null
        return Session(
            userId = prefs.getLong(KEY_USER_ID, Session.GUEST_USER_ID),
            name = prefs.getString(KEY_NAME, "").orEmpty(),
            isGuest = prefs.getBoolean(KEY_GUEST, false)
        )
    }

    override fun saveSession(session: Session) {
        prefs.edit {
            putLong(KEY_USER_ID, session.userId)
            putString(KEY_NAME, session.name)
            putBoolean(KEY_GUEST, session.isGuest)
        }
    }

    override fun clearSession() {
        prefs.edit { clear() }
    }

    private companion object {
        const val KEY_USER_ID = "user_id"
        const val KEY_NAME = "name"
        const val KEY_GUEST = "guest"
    }
}
