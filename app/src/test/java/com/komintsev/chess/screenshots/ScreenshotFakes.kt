package com.komintsev.chess.screenshots

import com.komintsev.chess.TestData
import com.komintsev.chess.data.remote.DailyPuzzleDto
import com.komintsev.chess.data.repository.toDomain
import com.komintsev.chess.data.repository.toEntity
import com.komintsev.chess.domain.model.AppSettings
import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.domain.model.PuzzleLoadResult
import com.komintsev.chess.domain.model.SavedGame
import com.komintsev.chess.domain.model.Session
import com.komintsev.chess.fakes.FakeGameRepository
import com.komintsev.chess.fakes.FakePuzzleRepository
import com.komintsev.chess.fakes.FakeReminderScheduler
import com.komintsev.chess.fakes.FakeSessionRepository
import com.komintsev.chess.fakes.FakeSettingsRepository
import com.komintsev.chess.fakes.FakeUserRepository
import kotlinx.serialization.json.Json
import java.util.Calendar
import java.util.TimeZone

/** Тестовые данные для скриншотов: пользователь, история партий, закэшированная задача дня. */
object ScreenshotFakes {
    val USER = Session(userId = 1, name = "denis", isGuest = false)

    var session = FakeSessionRepository()
    var settings = FakeSettingsRepository()
    var users = FakeUserRepository()
    var games = FakeGameRepository()
    var puzzles = FakePuzzleRepository()
    var scheduler = FakeReminderScheduler()

    /** Итальянская партия (10 полуходов) — для экрана деталей. */
    val ITALIAN = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "f8c5", "c2c3", "g8f6", "d2d4", "e5d4")
    private val FOOLS_MATE = listOf("f2f3", "e7e5", "g2g4", "d8h4")
    private val SCHOLARS_MATE = listOf("e2e4", "e7e5", "f1c4", "b8c6", "d1h5", "g8f6", "h5f7")

    private fun date(day: Int, hour: Int, minute: Int): Long = Calendar.getInstance(TimeZone.getTimeZone("Europe/Moscow")).run {
        clear()
        set(2026, Calendar.DECEMBER, day, hour, minute)
        timeInMillis
    }

    fun seededGames(): List<SavedGame> = listOf(
        SavedGame(1, 1, "Денис", "Иван", GameResult.WHITE_WIN, EndReason.CHECKMATE, date(10, 18, 30), SCHOLARS_MATE, "Детский мат"),
        SavedGame(2, 1, "Денис", "Мария", GameResult.DRAW, EndReason.AGREEMENT, date(9, 20, 5), ITALIAN, "Итальянская партия", "Хорошее начало, в эндшпиле согласились на ничью."),
        SavedGame(3, 1, "Пётр", "Денис", GameResult.BLACK_WIN, EndReason.CHECKMATE, date(8, 17, 45), FOOLS_MATE, "Дурацкий мат"),
        SavedGame(4, 1, "Денис", "Соперник", GameResult.BLACK_WIN, EndReason.RESIGNATION, date(7, 12, 0), ITALIAN.take(6)),
        SavedGame(5, 1, "Анна", "Денис", GameResult.DRAW, EndReason.STALEMATE, date(5, 19, 20), ITALIAN.take(8)),
        SavedGame(6, 1, "Денис", "Олег", GameResult.WHITE_WIN, EndReason.RESIGNATION, date(3, 16, 10), ITALIAN)
    )

    val puzzle = screenshotJson
        .decodeFromString<DailyPuzzleDto>(TestData.DAILY_PUZZLE_JSON).toEntity().toDomain()

    /** Сбросить данные перед каждым тестом. */
    fun reset(loggedIn: Boolean = true) {
        session = FakeSessionRepository(if (loggedIn) USER else null)
        settings = FakeSettingsRepository(AppSettings("Денис", "Иван", false, true, 19, 0))
        users = FakeUserRepository()
        games = FakeGameRepository(seededGames())
        // Задача «из кэша»: сеть не нужна
        puzzles = FakePuzzleRepository(PuzzleLoadResult(puzzle, fromCache = true))
        scheduler = FakeReminderScheduler()
    }
}

private val screenshotJson = Json { ignoreUnknownKeys = true }
