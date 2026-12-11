package com.komintsev.chess.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.domain.model.SavedGame
import com.komintsev.chess.domain.model.Session
import com.komintsev.chess.domain.repository.GameRepository
import com.komintsev.chess.domain.repository.SessionRepository
import com.komintsev.chess.domain.repository.SettingsRepository
import com.komintsev.chess.domain.usecase.GameFormResult
import com.komintsev.chess.domain.usecase.ValidateGameFormUseCase
import com.komintsev.chess.ui.common.appContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GameEditUiState(
    val isEdit: Boolean,
    val isLoading: Boolean,
    /** Исходные данные для заполнения полей (партия при редактировании или значения по умолчанию). */
    val initial: SavedGame? = null,
    val validation: GameFormResult = GameFormResult()
)

enum class GameEditEvent { ADDED, UPDATED }

/**
 * Экран добавления (Create) и редактирования (Update) партии.
 * Режим определяется по наличию id в Intent: нет id — добавление, есть — редактирование.
 */
class GameEditViewModel(
    savedStateHandle: SavedStateHandle,
    private val gameRepository: GameRepository,
    private val sessionRepository: SessionRepository,
    settingsRepository: SettingsRepository,
    private val validate: ValidateGameFormUseCase,
    private val clock: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private val gameId: Long = savedStateHandle[GameEditActivity.EXTRA_GAME_ID] ?: NO_ID
    private val isEdit = gameId != NO_ID

    private val _state = MutableStateFlow(GameEditUiState(isEdit = isEdit, isLoading = isEdit))
    val state: StateFlow<GameEditUiState> = _state.asStateFlow()

    private val _events = Channel<GameEditEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        if (isEdit) {
            viewModelScope.launch {
                val game = gameRepository.observeGame(gameId).first()
                _state.update { it.copy(isLoading = false, initial = game) }
            }
        } else {
            // Новая партия: имена игроков по умолчанию — из настроек
            val settings = settingsRepository.getSettings()
            _state.update {
                it.copy(
                    initial = SavedGame(
                        ownerUserId = currentOwner(), whitePlayer = settings.whiteName,
                        blackPlayer = settings.blackName, result = GameResult.WHITE_WIN,
                        endReason = EndReason.CHECKMATE, playedAt = 0, moves = emptyList()
                    )
                )
            }
        }
    }

    private fun currentOwner() = sessionRepository.currentSession()?.userId ?: Session.GUEST_USER_ID

    fun save(
        white: String,
        black: String,
        result: GameResult,
        reason: EndReason,
        title: String,
        note: String,
        movesText: String
    ) {
        // При редактировании ходы не меняются, поэтому их не проверяем
        val validation = validate(white, black, result, reason, if (isEdit) "" else movesText)
        _state.update { it.copy(validation = validation) }
        if (!validation.isValid) return

        viewModelScope.launch {
            if (isEdit) {
                val original = _state.value.initial ?: return@launch
                gameRepository.updateGame(
                    original.copy(
                        whitePlayer = white.trim(), blackPlayer = black.trim(), result = result,
                        endReason = reason, title = title.trim(), note = note.trim()
                    )
                )
                _events.send(GameEditEvent.UPDATED)
            } else {
                gameRepository.saveGame(
                    SavedGame(
                        ownerUserId = currentOwner(), whitePlayer = white.trim(), blackPlayer = black.trim(),
                        result = result, endReason = reason, playedAt = clock(),
                        moves = validation.movesUci, title = title.trim(), note = note.trim()
                    )
                )
                _events.send(GameEditEvent.ADDED)
            }
        }
    }

    companion object {
        const val NO_ID = -1L

        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                GameEditViewModel(
                    createSavedStateHandle(), c.gameRepository, c.sessionRepository,
                    c.settingsRepository, c.validateGameFormUseCase()
                )
            }
        }
    }
}
