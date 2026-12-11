package com.komintsev.chess.ui.game

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.domain.repository.SettingsRepository
import com.komintsev.chess.domain.usecase.SaveGameUseCase
import com.komintsev.chess.R
import com.komintsev.chess.engine.BotLevel
import com.komintsev.chess.engine.ChessBot
import com.komintsev.chess.engine.GameStatus
import com.komintsev.chess.engine.Move
import com.komintsev.chess.engine.PieceType
import com.komintsev.chess.engine.Position
import com.komintsev.chess.engine.Side
import com.komintsev.chess.engine.Square
import com.komintsev.chess.ui.common.appContainer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Итог партии: кто победил и почему. */
data class GameOutcome(val result: GameResult, val reason: EndReason)

/** Режим игры: два человека на одном устройстве или человек (белые) против бота (чёрные). */
enum class GameMode { TWO_PLAYERS, VS_BOT }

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
    val saveFailed: Boolean = false,
    val mode: GameMode = GameMode.TWO_PLAYERS,
    val botLevel: BotLevel = BotLevel.MEDIUM,
    /** Бот сейчас выбирает ход: ввод заблокирован, на экране «Бот думает…». */
    val botThinking: Boolean = false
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
    private val saveGame: SaveGameUseCase,
    /** Имя соперника-бота (берётся из strings.xml в фабрике, в тестах — любое). */
    private val botName: String = "Bot",
    private val bot: ChessBot = ChessBot(),
    /** Бот считает ход вне главного потока. В тестах подставляется тестовый диспетчер. */
    private val botDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _state = MutableStateFlow(freshState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    /** Задача, в которой бот выбирает ход (отменяется при новой партии и смене режима). */
    private var botJob: Job? = null

    /** Человек в режиме «против бота» всегда играет белыми, бот — чёрными. */
    private val botSide = Side.BLACK

    private fun freshState(
        mode: GameMode = GameMode.TWO_PLAYERS,
        level: BotLevel = BotLevel.MEDIUM
    ): GameUiState {
        val settings = settingsRepository.getSettings()
        return GameUiState(
            whiteName = settings.whiteName,
            blackName = if (mode == GameMode.VS_BOT) botName else settings.blackName,
            mode = mode,
            botLevel = level
        )
    }

    /** Выбор режима. Менять можно только до первого хода. */
    fun setMode(mode: GameMode) {
        val current = _state.value
        if (current.mode == mode || current.moves.isNotEmpty() || current.botThinking) return
        _state.value = freshState(mode, current.botLevel)
    }

    /** Выбор уровня бота (действует на следующий ход бота). */
    fun setBotLevel(level: BotLevel) {
        _state.update { it.copy(botLevel = level) }
    }

    /** Нажатие на клетку: выбрать свою фигуру или сделать ход выбранной фигурой. */
    fun onSquareClicked(square: Square) {
        val current = _state.value
        // Пока думает бот (или сейчас ход бота) — нажатия игнорируются
        if (current.isGameOver || current.botThinking || isBotTurn(current)) return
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
        if (outcome != null) save(outcome) else if (isBotTurn(_state.value)) requestBotMove()
    }

    private fun isBotTurn(state: GameUiState) =
        state.mode == GameMode.VS_BOT && !state.isGameOver && state.position.sideToMove == botSide

    /**
     * Ход бота: поиск идёт в фоне (botDispatcher), результат применяется в главном потоке.
     * Если за время расчёта партию сбросили или позиция изменилась — результат отбрасывается.
     */
    private fun requestBotMove() {
        botJob?.cancel()
        val snapshot = _state.value
        _state.value = snapshot.copy(botThinking = true)
        botJob = viewModelScope.launch {
            val move = withContext(botDispatcher) { bot.chooseMove(snapshot.position, snapshot.botLevel) }
            val now = _state.value
            if (move == null || now.position !== snapshot.position || now.isGameOver) {
                _state.update { it.copy(botThinking = false) }
                return@launch
            }
            applyMove(now.copy(botThinking = false), move)
        }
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
        if (current.isGameOver || current.botThinking) return
        val result = if (current.position.sideToMove == Side.WHITE) GameResult.BLACK_WIN else GameResult.WHITE_WIN
        finishManually(GameOutcome(result, EndReason.RESIGNATION))
    }

    /** Ничья по соглашению игроков. */
    fun agreeDraw() {
        if (_state.value.isGameOver || _state.value.botThinking) return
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
        botJob?.cancel()
        val current = _state.value
        _state.value = freshState(current.mode, current.botLevel) // режим и уровень сохраняются
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                val app = this[APPLICATION_KEY] as Application
                GameViewModel(c.settingsRepository, c.saveGameUseCase(), app.getString(R.string.bot_name))
            }
        }
    }
}
