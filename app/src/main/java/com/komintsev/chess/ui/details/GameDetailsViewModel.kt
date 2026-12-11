package com.komintsev.chess.ui.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.komintsev.chess.domain.model.SavedGame
import com.komintsev.chess.domain.repository.GameRepository
import com.komintsev.chess.engine.Move
import com.komintsev.chess.engine.Position
import com.komintsev.chess.engine.parseUci
import com.komintsev.chess.engine.toSan
import com.komintsev.chess.ui.common.appContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Реплей партии: позиция после каждого полухода и записи ходов в SAN. */
data class Replay(val positions: List<Position>, val moves: List<Move>, val san: List<String>) {
    companion object {
        /** Проигрываем сохранённые UCI-ходы с начальной позиции. */
        fun from(uciMoves: List<String>): Replay {
            val positions = mutableListOf(Position.initial())
            val moves = mutableListOf<Move>()
            val san = mutableListOf<String>()
            for (uci in uciMoves) {
                val pos = positions.last()
                val move = pos.parseUci(uci) ?: break // повреждённая запись — показываем то, что удалось
                san += pos.toSan(move)
                moves += move
                positions += pos.makeMove(move)
            }
            return Replay(positions, moves, san)
        }
    }
}

data class GameDetailsUiState(
    val isLoading: Boolean = true,
    val game: SavedGame? = null,
    val replay: Replay? = null,
    /** Текущий полуход в реплее: 0 — начальная позиция, N — после N-го хода. */
    val ply: Int = 0
) {
    val maxPly: Int get() = replay?.moves?.size ?: 0
    val position: Position get() = replay?.positions?.getOrNull(ply) ?: Position.initial()
    val lastMove: Move? get() = if (ply > 0) replay?.moves?.getOrNull(ply - 1) else null
}

/** События экрана деталей. */
enum class DetailsEvent { SAVED, DELETED, NOT_FOUND }

/** Детали партии: чтение, пошаговый реплей, редактирование заметки (Update), удаление (Delete). */
class GameDetailsViewModel(
    savedStateHandle: SavedStateHandle,
    private val gameRepository: GameRepository
) : ViewModel() {

    /** id партии приходит из Intent extras (SavedStateHandle получает их автоматически). */
    private val gameId: Long = savedStateHandle[GameDetailsActivity.EXTRA_GAME_ID] ?: -1L

    private val _state = MutableStateFlow(GameDetailsUiState())
    val state: StateFlow<GameDetailsUiState> = _state.asStateFlow()

    private val _events = Channel<DetailsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** Флаги, чтобы после удаления не показывать «партия не найдена». */
    private var deleted = false
    private var notFoundSent = false

    init {
        // Подписка на партию: после редактирования на экране GameEditActivity данные обновятся сами
        viewModelScope.launch {
            gameRepository.observeGame(gameId).collect { game ->
                if (game == null) {
                    _state.update { it.copy(isLoading = false) }
                    if (!deleted && !notFoundSent) {
                        notFoundSent = true
                        _events.send(DetailsEvent.NOT_FOUND)
                    }
                    return@collect
                }
                _state.update { old ->
                    // Если ходы не изменились — сохраняем текущий полуход реплея
                    val oldReplay = old.replay
                    if (oldReplay != null && old.game?.moves == game.moves) {
                        old.copy(isLoading = false, game = game)
                    } else {
                        val replay = Replay.from(game.moves)
                        // Сразу показываем финальную позицию
                        GameDetailsUiState(isLoading = false, game = game, replay = replay, ply = replay.moves.size)
                    }
                }
            }
        }
    }

    fun next() = goTo(_state.value.ply + 1)
    fun previous() = goTo(_state.value.ply - 1)
    fun first() = goTo(0)
    fun last() = goTo(_state.value.maxPly)

    fun goTo(ply: Int) {
        _state.update { it.copy(ply = ply.coerceIn(0, it.maxPly)) }
    }

    /** Update: сохранить название и заметку. */
    fun saveNote(title: String, note: String) {
        val game = _state.value.game ?: return
        val updated = game.copy(title = title.trim(), note = note.trim())
        viewModelScope.launch {
            gameRepository.updateGame(updated)
            _state.update { it.copy(game = updated) }
            _events.send(DetailsEvent.SAVED)
        }
    }

    /** Delete: удалить партию (после подтверждения в диалоге). */
    fun delete() {
        deleted = true
        viewModelScope.launch {
            gameRepository.deleteGame(gameId)
            _events.send(DetailsEvent.DELETED)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                GameDetailsViewModel(createSavedStateHandle(), appContainer().gameRepository)
            }
        }
    }
}
