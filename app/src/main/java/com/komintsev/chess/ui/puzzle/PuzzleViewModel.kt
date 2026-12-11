package com.komintsev.chess.ui.puzzle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.komintsev.chess.domain.model.DailyPuzzle
import com.komintsev.chess.domain.repository.PuzzleRepository
import com.komintsev.chess.domain.usecase.BuildPuzzlePositionUseCase
import com.komintsev.chess.domain.usecase.PuzzleMoveResult
import com.komintsev.chess.domain.usecase.PuzzleSession
import com.komintsev.chess.engine.Move
import com.komintsev.chess.engine.PieceType
import com.komintsev.chess.engine.Position
import com.komintsev.chess.engine.Side
import com.komintsev.chess.engine.Square
import com.komintsev.chess.ui.common.appContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PuzzleFeedback { NONE, CORRECT, WRONG, SOLVED }

data class PuzzleUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val puzzle: DailyPuzzle? = null,
    val fromCache: Boolean = false,
    val position: Position = Position.initial(),
    val playerSide: Side = Side.WHITE,
    val selected: Square? = null,
    val legalTargets: Set<Square> = emptySet(),
    val lastMove: Move? = null,
    val hintSquare: Square? = null,
    val feedback: PuzzleFeedback = PuzzleFeedback.NONE,
    /** Ждём ответный ход соперника (ввод заблокирован). */
    val waitingForReply: Boolean = false
) {
    val hasContent: Boolean get() = puzzle != null && !isLoading && !isError
}

/** Задача дня Lichess: загрузка (сеть или кэш Room), проверка ходов по решению. */
class PuzzleViewModel(
    private val puzzleRepository: PuzzleRepository,
    private val buildPosition: BuildPuzzlePositionUseCase,
    private val replyDelayMs: Long = REPLY_DELAY_MS
) : ViewModel() {

    private val _state = MutableStateFlow(PuzzleUiState())
    val state: StateFlow<PuzzleUiState> = _state.asStateFlow()

    private var session: PuzzleSession? = null
    private var startLastMove: Move? = null

    init {
        load()
    }

    /** Загрузка задачи; вызывается и кнопкой «Повторить». */
    fun load() {
        _state.value = PuzzleUiState(isLoading = true)
        viewModelScope.launch {
            try {
                val result = puzzleRepository.getDailyPuzzle()
                val start = buildPosition(result.puzzle)
                session = PuzzleSession(start.position, result.puzzle.solution)
                startLastMove = start.lastMove
                _state.value = PuzzleUiState(
                    isLoading = false,
                    puzzle = result.puzzle,
                    fromCache = result.fromCache,
                    position = start.position,
                    playerSide = start.position.sideToMove,
                    lastMove = start.lastMove
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = PuzzleUiState(isLoading = false, isError = true)
            }
        }
    }

    fun onSquareClicked(square: Square) {
        val current = _state.value
        val session = session ?: return
        if (!current.hasContent || current.waitingForReply || session.isSolved) return
        val position = current.position

        val selected = current.selected
        if (selected != null) {
            val move = position.legalMovesFrom(selected)
                .filter { it.to == square }
                .firstOrNull { it.promotion == null || it.promotion == PieceType.QUEEN }
            if (move != null) {
                handleMove(session, move)
                return
            }
        }
        val piece = position.pieceAt(square)
        _state.value = if (piece != null && piece.side == position.sideToMove && square != selected) {
            current.copy(selected = square, legalTargets = position.legalMovesFrom(square).map { it.to }.toSet())
        } else {
            current.copy(selected = null, legalTargets = emptySet())
        }
    }

    private fun handleMove(session: PuzzleSession, move: Move) {
        val base = _state.value.copy(selected = null, legalTargets = emptySet(), hintSquare = null)
        when (val result = session.tryMove(move)) {
            PuzzleMoveResult.Wrong -> _state.value = base.copy(feedback = PuzzleFeedback.WRONG)

            is PuzzleMoveResult.Correct -> {
                _state.value = base.copy(
                    position = result.afterPlayerMove, lastMove = move,
                    feedback = PuzzleFeedback.CORRECT, waitingForReply = true
                )
                // Небольшая пауза, чтобы было видно ход игрока, затем ответ соперника
                viewModelScope.launch {
                    delay(replyDelayMs)
                    _state.update { it.copy(position = result.afterReply, lastMove = result.reply, waitingForReply = false) }
                }
            }

            is PuzzleMoveResult.Solved -> {
                _state.value = base.copy(position = result.afterPlayerMove, lastMove = move, feedback = PuzzleFeedback.SOLVED)
                val id = base.puzzle?.id ?: return
                viewModelScope.launch {
                    runCatching { puzzleRepository.markSolved(id) }
                }
            }
        }
    }

    /** Подсказка: подсветить фигуру, которой нужно ходить. */
    fun showHint() {
        val from = session?.expectedMove()?.from ?: return
        _state.update { it.copy(hintSquare = from, selected = null, legalTargets = emptySet()) }
    }

    /** Начать задачу заново. */
    fun restart() {
        val session = session ?: return
        session.reset()
        _state.update {
            it.copy(
                position = session.startPosition, lastMove = startLastMove, selected = null,
                legalTargets = emptySet(), hintSquare = null, feedback = PuzzleFeedback.NONE, waitingForReply = false
            )
        }
    }

    companion object {
        private const val REPLY_DELAY_MS = 600L

        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                PuzzleViewModel(c.puzzleRepository, c.buildPuzzlePositionUseCase())
            }
        }
    }
}
