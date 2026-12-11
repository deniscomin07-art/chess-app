package com.komintsev.chess.di

import android.content.Context
import com.komintsev.chess.data.local.ChessDatabase
import com.komintsev.chess.data.prefs.PrefsSessionRepository
import com.komintsev.chess.data.prefs.PrefsSettingsRepository
import com.komintsev.chess.data.remote.LichessApi
import com.komintsev.chess.data.repository.GameRepositoryImpl
import com.komintsev.chess.data.repository.PuzzleRepositoryImpl
import com.komintsev.chess.data.repository.UserRepositoryImpl
import com.komintsev.chess.domain.repository.GameRepository
import com.komintsev.chess.domain.repository.PuzzleRepository
import com.komintsev.chess.domain.repository.ReminderScheduler
import com.komintsev.chess.domain.repository.SessionRepository
import com.komintsev.chess.domain.repository.SettingsRepository
import com.komintsev.chess.domain.repository.UserRepository
import com.komintsev.chess.domain.security.PasswordHasher
import com.komintsev.chess.domain.usecase.BuildPuzzlePositionUseCase
import com.komintsev.chess.domain.usecase.CalculateStatsUseCase
import com.komintsev.chess.domain.usecase.FilterGamesUseCase
import com.komintsev.chess.domain.usecase.SaveGameUseCase
import com.komintsev.chess.domain.usecase.ValidateGameFormUseCase
import com.komintsev.chess.domain.usecase.ValidateRegistrationUseCase
import com.komintsev.chess.notifications.WorkManagerReminderScheduler
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * РУЧНОЕ ВНЕДРЕНИЕ ЗАВИСИМОСТЕЙ (manual DI) — замена Hilt/Koin.
 *
 * Идея простая: все «тяжёлые» объекты (база данных, Retrofit, репозитории) создаются
 * ОДИН раз здесь, в одном месте. Контейнер создаётся в ChessApp (класс Application),
 * поэтому живёт столько же, сколько приложение.
 *
 * Экраны не создают зависимости сами: фабрика ViewModel берёт готовые объекты из контейнера
 * (см. companion object Factory в каждой ViewModel). Благодаря интерфейсам
 * (GameRepository, SessionRepository …) в тестах вместо настоящих классов подставляются фейки.
 *
 * `by lazy` — объект создаётся при первом обращении, а не при старте приложения.
 *
 * Класс `open`, а свойства репозиториев `open val`: в тестах скриншотов (Robolectric) создаётся
 * наследник, который подменяет Room/сеть фейковыми репозиториями с тестовыми данными.
 */
open class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    // ---------- Источники данных ----------

    private val database: ChessDatabase by lazy { ChessDatabase.create(appContext) }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            .build()
    }

    private val json = Json { ignoreUnknownKeys = true }

    private val lichessApi: LichessApi by lazy {
        Retrofit.Builder()
            .baseUrl(LichessApi.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(LichessApi::class.java)
    }

    // ---------- Репозитории (наружу отдаём интерфейсы) ----------

    open val sessionRepository: SessionRepository by lazy { PrefsSessionRepository(appContext) }

    open val settingsRepository: SettingsRepository by lazy { PrefsSettingsRepository(appContext, sessionRepository) }

    open val userRepository: UserRepository by lazy { UserRepositoryImpl(database.userDao(), PasswordHasher()) }

    open val gameRepository: GameRepository by lazy { GameRepositoryImpl(database.gameDao()) }

    open val puzzleRepository: PuzzleRepository by lazy { PuzzleRepositoryImpl(lichessApi, database.puzzleDao()) }

    open val reminderScheduler: ReminderScheduler by lazy { WorkManagerReminderScheduler(appContext) }

    // ---------- Use case'ы (лёгкие объекты — создаём новые по запросу) ----------

    fun validateRegistrationUseCase() = ValidateRegistrationUseCase()
    fun validateGameFormUseCase() = ValidateGameFormUseCase()
    fun saveGameUseCase() = SaveGameUseCase(gameRepository, sessionRepository)
    fun filterGamesUseCase() = FilterGamesUseCase()
    fun calculateStatsUseCase() = CalculateStatsUseCase()
    fun buildPuzzlePositionUseCase() = BuildPuzzlePositionUseCase()
}
