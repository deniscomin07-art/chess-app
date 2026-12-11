package com.komintsev.chess.fakes

import com.komintsev.chess.domain.model.AppSettings
import com.komintsev.chess.domain.model.DailyPuzzle
import com.komintsev.chess.domain.model.PuzzleLoadResult
import com.komintsev.chess.domain.model.SavedGame
import com.komintsev.chess.domain.model.Session
import com.komintsev.chess.domain.model.User
import com.komintsev.chess.domain.repository.GameRepository
import com.komintsev.chess.domain.repository.PuzzleRepository
import com.komintsev.chess.domain.repository.RegisterResult
import com.komintsev.chess.domain.repository.ReminderScheduler
import com.komintsev.chess.domain.repository.SessionRepository
import com.komintsev.chess.domain.repository.SettingsRepository
import com.komintsev.chess.domain.repository.UserRepository
import com.komintsev.chess.domain.security.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** Подменяет Dispatchers.Main тестовым диспетчером (viewModelScope работает на Main). */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

/* Фейковые реализации репозиториев — данные в памяти вместо Room/сети/SharedPreferences. */

class FakeUserRepository : UserRepository {
    private val hasher = PasswordHasher()
    private data class Stored(val user: User, val salt: String, val hash: String)
    private val users = mutableListOf<Stored>()

    override suspend fun register(login: String, password: String): RegisterResult {
        if (users.any { it.user.login.equals(login.trim(), ignoreCase = true) }) return RegisterResult.LoginTaken
        val salt = hasher.generateSalt()
        val user = User(users.size + 1L, login.trim())
        users += Stored(user, salt, hasher.hash(password, salt))
        return RegisterResult.Success(user)
    }

    override suspend fun login(login: String, password: String): User? =
        users.firstOrNull { it.user.login.equals(login.trim(), ignoreCase = true) }
            ?.takeIf { hasher.verify(password, it.salt, it.hash) }?.user
}

class FakeGameRepository(initial: List<SavedGame> = emptyList()) : GameRepository {
    val games = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1
    var failOnSave = false

    override fun observeGames(ownerUserId: Long): Flow<List<SavedGame>> =
        games.map { list -> list.filter { it.ownerUserId == ownerUserId } }

    override fun observeGame(id: Long): Flow<SavedGame?> = games.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun saveGame(game: SavedGame): Long {
        if (failOnSave) throw IllegalStateException("DB error")
        val id = nextId++
        games.update { it + game.copy(id = id) }
        return id
    }

    override suspend fun updateGame(game: SavedGame) {
        games.update { list -> list.map { if (it.id == game.id) game else it } }
    }

    override suspend fun deleteGame(id: Long) {
        games.update { list -> list.filterNot { it.id == id } }
    }
}

class FakePuzzleRepository(var result: PuzzleLoadResult? = null) : PuzzleRepository {
    var loadCount = 0
    val solvedIds = mutableListOf<String>()

    override suspend fun getDailyPuzzle(): PuzzleLoadResult {
        loadCount++
        return result ?: throw java.io.IOException("Нет сети")
    }

    override suspend fun markSolved(id: String) {
        solvedIds += id
    }

    companion object {
        fun puzzle(model: DailyPuzzle, fromCache: Boolean = false) = PuzzleLoadResult(model, fromCache)
    }
}

class FakeSessionRepository(var session: Session? = null) : SessionRepository {
    override fun currentSession(): Session? = session
    override fun saveSession(session: Session) {
        this.session = session
    }
    override fun clearSession() {
        session = null
    }
}

class FakeSettingsRepository(
    var current: AppSettings = AppSettings("Денис", "Соперник", false, false, 19, 0)
) : SettingsRepository {
    override fun getSettings(): AppSettings = current
    override fun savePlayerNames(whiteName: String, blackName: String) {
        current = current.copy(whiteName = whiteName.trim(), blackName = blackName.trim())
    }
    override fun setDarkTheme(enabled: Boolean) {
        current = current.copy(darkTheme = enabled)
    }
    override fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        current = current.copy(reminderEnabled = enabled, reminderHour = hour, reminderMinute = minute)
    }
    override fun clearPlayerNames() {
        current = current.copy(whiteName = "Игрок 1", blackName = "Соперник")
    }
}

class FakeReminderScheduler : ReminderScheduler {
    var scheduledAt: Pair<Int, Int>? = null
    var cancelled = false
    override fun schedule(hour: Int, minute: Int) {
        scheduledAt = hour to minute
        cancelled = false
    }
    override fun cancel() {
        scheduledAt = null
        cancelled = true
    }
}
