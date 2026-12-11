package com.komintsev.chess.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.komintsev.chess.domain.model.AppSettings
import com.komintsev.chess.domain.model.PlayerStats
import com.komintsev.chess.domain.model.Session
import com.komintsev.chess.domain.repository.GameRepository
import com.komintsev.chess.domain.repository.ReminderScheduler
import com.komintsev.chess.domain.repository.SessionRepository
import com.komintsev.chess.domain.repository.SettingsRepository
import com.komintsev.chess.domain.usecase.CalculateStatsUseCase
import com.komintsev.chess.ui.common.appContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings,
    val userName: String,
    val isGuest: Boolean,
    val stats: PlayerStats = PlayerStats(0, 0, 0, 0)
)

enum class SettingsEvent { NAMES_SAVED, NAMES_EMPTY }

/** Настройки и профиль: имена игроков, тёмная тема, напоминание, статистика. */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    sessionRepository: SessionRepository,
    gameRepository: GameRepository,
    private val calculateStats: CalculateStatsUseCase,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    private val session = sessionRepository.currentSession()

    private val _state = MutableStateFlow(
        SettingsUiState(
            settings = settingsRepository.getSettings(),
            userName = session?.name.orEmpty(),
            isGuest = session?.isGuest ?: true
        )
    )
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        // Статистика пересчитывается автоматически при любом изменении таблицы games
        viewModelScope.launch {
            gameRepository.observeGames(session?.userId ?: Session.GUEST_USER_ID).collect { games ->
                _state.update { it.copy(stats = calculateStats(games, it.settings.whiteName)) }
            }
        }
    }

    fun savePlayerNames(white: String, black: String) {
        if (white.isBlank() || black.isBlank()) {
            viewModelScope.launch { _events.send(SettingsEvent.NAMES_EMPTY) }
            return
        }
        settingsRepository.savePlayerNames(white, black)
        reload()
        viewModelScope.launch { _events.send(SettingsEvent.NAMES_SAVED) }
    }

    fun setDarkTheme(enabled: Boolean) {
        settingsRepository.setDarkTheme(enabled)
        reload()
    }

    /** Включение/выключение напоминания (разрешение на уведомления запрашивает Activity заранее). */
    fun setReminderEnabled(enabled: Boolean) {
        val s = _state.value.settings
        settingsRepository.setReminder(enabled, s.reminderHour, s.reminderMinute)
        if (enabled) reminderScheduler.schedule(s.reminderHour, s.reminderMinute) else reminderScheduler.cancel()
        reload()
    }

    fun setReminderTime(hour: Int, minute: Int) {
        val s = _state.value.settings
        settingsRepository.setReminder(s.reminderEnabled, hour, minute)
        if (s.reminderEnabled) reminderScheduler.schedule(hour, minute)
        reload()
    }

    private fun reload() {
        _state.update { it.copy(settings = settingsRepository.getSettings()) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                SettingsViewModel(
                    c.settingsRepository, c.sessionRepository, c.gameRepository,
                    c.calculateStatsUseCase(), c.reminderScheduler
                )
            }
        }
    }
}
