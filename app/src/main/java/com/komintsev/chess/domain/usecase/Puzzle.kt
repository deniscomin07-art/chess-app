package com.komintsev.chess.domain.usecase

import com.komintsev.chess.domain.model.DailyPuzzle
import com.komintsev.chess.engine.GameStatus
import com.komintsev.chess.engine.Move
import com.komintsev.chess.engine.Position
import com.komintsev.chess.engine.parsePgnMoves
import com.komintsev.chess.engine.parseSan
import com.komintsev.chess.engine.parseUci

/** Стартовая позиция задачи и последний ход соперника (для подсветки). */
data class PuzzleStart(val position: Position, val lastMove: Move?)

/**
 * Восстановление позиции задачи: проигрываем первые initialPly + 1 полуходов из PGN партии.
 * Если PGN не удалось разобрать — используем FEN из ответа API.
 */
class BuildPuzzlePositionUseCase {

    operator fun invoke(puzzle: DailyPuzzle): PuzzleStart {
        val sanMoves = parsePgnMoves(puzzle.pgn).take(puzzle.initialPly + 1)
        var position = Position.initial()
        var last: Move? = null
        for (san in sanMoves) {
            val move = position.parseSan(san)
            if (move == null) {
                val fen = puzzle.fen ?: throw IllegalStateException("Не удалось разобрать ход $san")
                return PuzzleStart(Position.fromFen(fen), null)
            }
            position = position.makeMove(move)
            last = move
        }
        return PuzzleStart(position, last)
    }
}

/** Результат попытки хода в задаче. */
sealed interface PuzzleMoveResult {
    /** Неверный ход — позиция не меняется. */
    data object Wrong : PuzzleMoveResult

    /** Верно, задача продолжается: соперник ответил [reply]. */
    data class Correct(val afterPlayerMove: Position, val reply: Move, val afterReply: Position) : PuzzleMoveResult

    /** Верно, и это был последний ход — задача решена. */
    data class Solved(val afterPlayerMove: Position) : PuzzleMoveResult
}

/**
 * Сессия решения задачи. Ходы игрока сверяются со списком решения (UCI).
 * Как и на Lichess, на последнем ходу принимается любой мат, даже если он не совпадает с решением.
 * Превращение пешки: интерфейс выбирает ферзя, но если по решению нужна другая фигура — берём её из решения.
 */
class PuzzleSession(val startPosition: Position, private val solution: List<String>) {

    var position: Position = startPosition
        private set
    private var step = 0

    /** Сторона, за которую играет пользователь. */
    val playerSide = startPosition.sideToMove

    val isSolved: Boolean get() = step >= solution.size

    /** Ожидаемый ход игрока (для подсказки). */
    fun expectedMove(): Move? = solution.getOrNull(step)?.let { position.parseUci(it) }

    fun tryMove(move: Move): PuzzleMoveResult {
        if (isSolved) return PuzzleMoveResult.Wrong
        val expected = expectedMove() ?: return PuzzleMoveResult.Wrong
        val sameMove = move.from == expected.from && move.to == expected.to
        val isLast = step == solution.lastIndex
        val acceptedMove = when {
            sameMove -> expected
            isLast && move in position.legalMoves && position.makeMove(move).status == GameStatus.CHECKMATE -> move
            else -> return PuzzleMoveResult.Wrong
        }
        position = position.makeMove(acceptedMove)
        step++
        val afterPlayer = position
        if (isSolved) return PuzzleMoveResult.Solved(afterPlayer)

        // Ответ соперника из решения
        val reply = position.parseUci(solution[step]) ?: return PuzzleMoveResult.Solved(afterPlayer)
        position = position.makeMove(reply)
        step++
        return if (isSolved) PuzzleMoveResult.Solved(position) else PuzzleMoveResult.Correct(afterPlayer, reply, position)
    }

    fun reset() {
        position = startPosition
        step = 0
    }
}
