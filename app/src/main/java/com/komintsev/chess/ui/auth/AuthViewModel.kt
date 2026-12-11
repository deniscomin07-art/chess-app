package com.komintsev.chess.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.komintsev.chess.domain.model.Session
import com.komintsev.chess.domain.repository.RegisterResult
import com.komintsev.chess.domain.repository.SessionRepository
import com.komintsev.chess.domain.repository.UserRepository
import com.komintsev.chess.domain.usecase.AuthFieldError
import com.komintsev.chess.domain.usecase.ValidateRegistrationUseCase
import com.komintsev.chess.ui.common.appContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthMode { LOGIN, REGISTER }

data class AuthUiState(
    val mode: AuthMode = AuthMode.LOGIN,
    val isLoading: Boolean = false,
    val loginError: AuthFieldError? = null,
    val passwordError: AuthFieldError? = null,
    val confirmError: AuthFieldError? = null
)

/** Вход / регистрация / гостевой режим. */
class AuthViewModel(
    private val userRepository: UserRepository,
    private val sessionRepository: SessionRepository,
    private val validateRegistration: ValidateRegistrationUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    /** Одноразовое событие «перейти в меню» (Channel, чтобы не повторялось при повороте экрана). */
    private val _navigateToMenu = Channel<Unit>(Channel.BUFFERED)
    val navigateToMenu = _navigateToMenu.receiveAsFlow()

    /** Уже вошли раньше — экран входа можно пропустить. */
    val isAlreadyLoggedIn: Boolean get() = sessionRepository.currentSession() != null

    fun toggleMode() {
        _state.update {
            AuthUiState(mode = if (it.mode == AuthMode.LOGIN) AuthMode.REGISTER else AuthMode.LOGIN)
        }
    }

    fun submit(login: String, password: String, confirm: String) {
        if (_state.value.isLoading) return
        if (_state.value.mode == AuthMode.LOGIN) doLogin(login, password) else doRegister(login, password, confirm)
    }

    private fun doLogin(login: String, password: String) {
        val loginError = if (login.isBlank()) AuthFieldError.EMPTY else null
        val passwordError = if (password.isEmpty()) AuthFieldError.EMPTY else null
        if (loginError != null || passwordError != null) {
            _state.update { it.copy(loginError = loginError, passwordError = passwordError, confirmError = null) }
            return
        }
        _state.update { it.copy(isLoading = true, loginError = null, passwordError = null) }
        viewModelScope.launch {
            val user = userRepository.login(login, password)
            if (user == null) {
                _state.update { it.copy(isLoading = false, passwordError = AuthFieldError.WRONG_CREDENTIALS) }
            } else {
                sessionRepository.saveSession(Session(user.id, user.login, isGuest = false))
                _state.update { it.copy(isLoading = false) }
                _navigateToMenu.send(Unit)
            }
        }
    }

    private fun doRegister(login: String, password: String, confirm: String) {
        val validation = validateRegistration(login, password, confirm)
        _state.update {
            it.copy(
                loginError = validation.loginError,
                passwordError = validation.passwordError,
                confirmError = validation.confirmError
            )
        }
        if (!validation.isValid) return
        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val result = userRepository.register(login, password)) {
                is RegisterResult.Success -> {
                    sessionRepository.saveSession(Session(result.user.id, result.user.login, isGuest = false))
                    _state.update { it.copy(isLoading = false) }
                    _navigateToMenu.send(Unit)
                }
                RegisterResult.LoginTaken ->
                    _state.update { it.copy(isLoading = false, loginError = AuthFieldError.LOGIN_TAKEN) }
            }
        }
    }

    fun continueAsGuest(guestName: String) {
        sessionRepository.saveSession(Session(Session.GUEST_USER_ID, guestName, isGuest = true))
        viewModelScope.launch { _navigateToMenu.send(Unit) }
    }

    companion object {
        /** Фабрика: зависимости берутся из AppContainer (ручной DI). */
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                AuthViewModel(c.userRepository, c.sessionRepository, c.validateRegistrationUseCase())
            }
        }
    }
}
