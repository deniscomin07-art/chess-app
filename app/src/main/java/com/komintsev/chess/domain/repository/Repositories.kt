package com.komintsev.chess.domain.repository

import com.komintsev.chess.domain.model.AppSettings
import com.komintsev.chess.domain.model.PuzzleLoadResult
import com.komintsev.chess.domain.model.SavedGame
import com.komintsev.chess.domain.model.Session
import com.komintsev.chess.domain.model.User
import kotlinx.coroutines.flow.Flow

/*
 * Интерфейсы репозиториев (слой domain). Реализации — в пакете data.repository.
 * ViewModel'и зависят только от интерфейсов, поэтому в unit-тестах их легко заменить фейками.
 */

sealed interface RegisterResult {
    data class Success(val user: User) : RegisterResult
    data object LoginTaken : RegisterResult
}

interface UserRepository {
    suspend fun register(login: String, password: String): RegisterResult
    /** Возвращает пользователя, если логин и пароль верны, иначе null. */
    suspend fun login(login: String, password: String): User?
}

interface GameRepository {
    fun observeGames(ownerUserId: Long): Flow<List<SavedGame>>
    fun observeGame(id: Long): Flow<SavedGame?>
    suspend fun saveGame(game: SavedGame): Long
    suspend fun updateGame(game: SavedGame)
    suspend fun deleteGame(id: Long)
}

interface PuzzleRepository {
    /** Загружает задачу из сети и кэширует её; без сети возвращает последнюю сохранённую. */
    suspend fun getDailyPuzzle(): PuzzleLoadResult
    suspend fun markSolved(id: String)
}

interface SessionRepository {
    fun currentSession(): Session?
    fun saveSession(session: Session)
    fun clearSession()
}

interface SettingsRepository {
    fun getSettings(): AppSettings
    fun savePlayerNames(whiteName: String, blackName: String)
    fun setDarkTheme(enabled: Boolean)
    fun setReminder(enabled: Boolean, hour: Int, minute: Int)
    /** Сброс имён игроков (при выходе из аккаунта). */
    fun clearPlayerNames()
}

/** Планировщик ежедневного напоминания (реализация на WorkManager — notifications.WorkManagerReminderScheduler). */
interface ReminderScheduler {
    fun schedule(hour: Int, minute: Int)
    fun cancel()
}
