package com.komintsev.chess.ui

import androidx.lifecycle.ViewModel
import com.komintsev.chess.engine.GameStatus
import com.komintsev.chess.engine.Move
import com.komintsev.chess.engine.Position
import com.komintsev.chess.engine.Square
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Всё, что нужно экрану для отрисовки: позиция, выбор игрока, подсветка и статус партии. */
data class GameUiState(
    val position: Position = Position.initial(),
    /** Выбранная клетка с фигурой (или null). */
    val selected: Square? = null,
    /** Клетки, на которые выбранная фигура может сходить. */
    val legalTargets: Set<Square> = emptySet(),
    /** Последний сделанный ход (для подсветки). */
    val lastMove: Move? = null
) {
    val status: GameStatus get() = position.status
}

/**
 * MVVM: ViewModel хранит состояние партии и обрабатывает нажатия на клетки.
 * Шахматная логика целиком в пакете engine, здесь только управление выбором/ходом.
 */
class GameViewModel : ViewModel() {

    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    /** Нажатие на клетку: выбрать свою фигуру или сделать ход выбранной фигурой. */
    fun onSquareClicked(square: Square) {
        val current = _state.value
        if (current.status.isGameOver) return
        val position = current.position

        // 1. Если фигура уже выбрана и нажали на допустимую клетку — делаем ход
        val selected = current.selected
        if (selected != null) {
            val move = position.legalMovesFrom(selected).firstOrNull { it.to == square }
            if (move != null) {
                _state.value = GameUiState(position = position.makeMove(move), lastMove = move)
                return
            }
        }
        // 2. Нажатие на свою фигуру — выбираем её (повторное нажатие снимает выбор)
        val piece = position.pieceAt(square)
        _state.value = if (piece != null && piece.side == position.sideToMove && square != selected) {
            current.copy(
                selected = square,
                legalTargets = position.legalMovesFrom(square).map { it.to }.toSet()
            )
        } else {
            current.copy(selected = null, legalTargets = emptySet())
        }
    }

    /** Начать новую партию. */
    fun newGame() {
        _state.value = GameUiState()
    }
}
