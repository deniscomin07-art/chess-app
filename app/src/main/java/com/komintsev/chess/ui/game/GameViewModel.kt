package com.komintsev.chess.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.domain.repository.SettingsRepository
import com.komintsev.chess.domain.usecase.SaveGameUseCase
import com.komintsev.chess.engine.GameStatus
import com.komintsev.chess.engine.Move
import com.komintsev.chess.engine.PieceType
import com.komintsev.chess.engine.Position
import com.komintsev.chess.engine.Side
import com.komintsev.chess.engine.Square
import com.komintsev.chess.ui.common.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Итог партии: кто победил и почему. */
data class GameOutcome(val result: GameResult, val reason: EndReason)

/** Всё, что нужно экрану игры. */
data class GameUiState(
    val position: Position = Position.initial(),
    val selected: Square? = null,
    val legalTargets: Set<Square> = emptySet(),
    val lastMove: Move? = null,
    /** Все сделанные ходы — сохраняются в историю. */
    val moves: List<Move> = emptyList(),
    val whiteName: String = "",
    val blackName: String = "",
    /** null — партия идёт; иначе — итог. */
    val outcome: GameOutcome? = null,
    /** id записи в Room после сохранения. */
    val savedGameId: Long? = null,
    val saveFailed: Boolean = false
) {
    val status: GameStatus get() = position.status
    val isGameOver: Boolean get() = outcome != null
}

/**
 * MVVM: ViewModel хранит партию и обрабатывает нажатия на клетки.
 * Шахматные правила — в пакете engine; по окончании партия сохраняется через SaveGameUseCase.
 */
class GameViewModel(
    private val settingsRepository: SettingsRepository,
    private val saveGame: SaveGameUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(freshState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private fun freshState(): GameUiState {
        val settings = settingsRepository.getSettings()
        return GameUiState(whiteName = settings.whiteName, blackName = settings.blackName)
    }

    /** Нажатие на клетку: выбрать свою фигуру или сделать ход выбранной фигурой. */
    fun onSquareClicked(square: Square) {
        val current = _state.value
        if (current.isGameOver) return
        val position = current.position

        // 1. Фигура выбрана и нажата допустимая клетка — делаем ход (превращение всегда в ферзя)
        val selected = current.selected
        if (selected != null) {
            val move = position.legalMovesFrom(selected)
                .filter { it.to == square }
                .firstOrNull { it.promotion == null || it.promotion == PieceType.QUEEN }
            if (move != null) {
                applyMove(current, move)
                return
            }
        }
        // 2. Нажатие на свою фигуру — выбираем её (повторное нажатие снимает выбор)
        val piece = position.pieceAt(square)
        _state.value = if (piece != null && piece.side == position.sideToMove && square != selected) {
            current.copy(selected = square, legalTargets = position.legalMovesFrom(square).map { it.to }.toSet())
        } else {
            current.copy(selected = null, legalTargets = emptySet())
        }
    }

    private fun applyMove(current: GameUiState, move: Move) {
        val newPosition = current.position.makeMove(move)
        val outcome = outcomeFor(newPosition)
        _state.value = current.copy(
            position = newPosition,
            selected = null,
            legalTargets = emptySet(),
            lastMove = move,
            moves = current.moves + move,
            outcome = outcome
        )
        if (outcome != null) save(outcome)
    }

    /** Итог по правилам (мат, пат, ничья) или null, если партия продолжается. */
    private fun outcomeFor(position: Position): GameOutcome? = when (position.status) {
        GameStatus.CHECKMATE -> GameOutcome(
            if (position.sideToMove == Side.WHITE) GameResult.BLACK_WIN else GameResult.WHITE_WIN,
            EndReason.CHECKMATE
        )
        GameStatus.STALEMATE -> GameOutcome(GameResult.DRAW, EndReason.STALEMATE)
        GameStatus.DRAW_INSUFFICIENT_MATERIAL -> GameOutcome(GameResult.DRAW, EndReason.INSUFFICIENT_MATERIAL)
        GameStatus.DRAW_FIFTY_MOVES -> GameOutcome(GameResult.DRAW, EndReason.FIFTY_MOVES)
        GameStatus.ONGOING, GameStatus.CHECK -> null
    }

    /** Сдаётся та сторона, чей сейчас ход. */
    fun resign() {
        val current = _state.value
        if (current.isGameOver) return
        val result = if (current.position.sideToMove == Side.WHITE) GameResult.BLACK_WIN else GameResult.WHITE_WIN
        finishManually(GameOutcome(result, EndReason.RESIGNATION))
    }

    /** Ничья по соглашению игроков. */
    fun agreeDraw() {
        if (_state.value.isGameOver) return
        finishManually(GameOutcome(GameResult.DRAW, EndReason.AGREEMENT))
    }

    private fun finishManually(outcome: GameOutcome) {
        _state.update { it.copy(outcome = outcome, selected = null, legalTargets = emptySet()) }
        save(outcome)
    }

    /** Сохранение партии в Room (корутина в viewModelScope). */
    private fun save(outcome: GameOutcome) {
        val snapshot = _state.value
        viewModelScope.launch {
            try {
                val id = saveGame(
                    whitePlayer = snapshot.whiteName,
                    blackPlayer = snapshot.blackName,
                    result = outcome.result,
                    reason = outcome.reason,
                    movesUci = snapshot.moves.map { it.toUci() }
                )
                _state.update { it.copy(savedGameId = id) }
            } catch (e: Exception) {
                _state.update { it.copy(saveFailed = true) }
            }
        }
    }

    /** Новая партия (имена игроков перечитываются из настроек). */
    fun newGame() {
        _state.value = freshState()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                GameViewModel(c.settingsRepository, c.saveGameUseCase())
            }
        }
    }
}
