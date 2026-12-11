package com.komintsev.chess.screenshots

import android.content.Context
import com.komintsev.chess.ChessApp
import com.komintsev.chess.di.AppContainer
import com.komintsev.chess.domain.repository.GameRepository
import com.komintsev.chess.domain.repository.PuzzleRepository
import com.komintsev.chess.domain.repository.ReminderScheduler
import com.komintsev.chess.domain.repository.SessionRepository
import com.komintsev.chess.domain.repository.SettingsRepository
import com.komintsev.chess.domain.repository.UserRepository

/**
 * Приложение для тестов-скриншотов (Robolectric): вместо Room, сети и WorkManager —
 * фейковые репозитории с тестовыми данными из [ScreenshotFakes].
 */
class ScreenshotApp : ChessApp() {
    override fun createContainer(): AppContainer = ScreenshotContainer(this)
}

/** Контейнер берёт репозитории из [ScreenshotFakes] при каждом обращении (тест может их заменить). */
class ScreenshotContainer(context: Context) : AppContainer(context) {
    override val sessionRepository: SessionRepository get() = ScreenshotFakes.session
    override val settingsRepository: SettingsRepository get() = ScreenshotFakes.settings
    override val userRepository: UserRepository get() = ScreenshotFakes.users
    override val gameRepository: GameRepository get() = ScreenshotFakes.games
    override val puzzleRepository: PuzzleRepository get() = ScreenshotFakes.puzzles
    override val reminderScheduler: ReminderScheduler get() = ScreenshotFakes.scheduler
}
