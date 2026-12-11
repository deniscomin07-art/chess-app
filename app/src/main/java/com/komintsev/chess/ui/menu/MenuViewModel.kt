package com.komintsev.chess.ui.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.komintsev.chess.domain.repository.SessionRepository
import com.komintsev.chess.domain.repository.SettingsRepository
import com.komintsev.chess.ui.common.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MenuUiState(val userName: String = "", val isGuest: Boolean = false, val loggedOut: Boolean = false)

/** Главное меню: приветствие и выход из аккаунта. */
class MenuViewModel(
    private val sessionRepository: SessionRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _state = MutableStateFlow(MenuUiState())
    val state: StateFlow<MenuUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        val session = sessionRepository.currentSession()
        _state.value = if (session == null) MenuUiState(loggedOut = true)
        else MenuUiState(userName = session.name, isGuest = session.isGuest)
    }

    fun logout() {
        sessionRepository.clearSession()
        settingsRepository.clearPlayerNames()
        _state.value = MenuUiState(loggedOut = true)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                MenuViewModel(c.sessionRepository, c.settingsRepository)
            }
        }
    }
}
