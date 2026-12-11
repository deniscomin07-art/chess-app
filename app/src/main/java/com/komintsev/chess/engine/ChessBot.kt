package com.komintsev.chess.engine

import kotlin.math.abs
import kotlin.random.Random

/** Уровни сложности бота. */
enum class BotLevel {
    /** Случайный ход, но взятия выбираются охотнее. */
    EASY,

    /** Перебор на 2 полухода (ход бота + ответ соперника) с отсечением альфа-бета. */
    MEDIUM
}

/**
 * Простой шахматный бот — чистый Kotlin, без Android, работает поверх [Position].
 *
 *  - [BotLevel.EASY]: случайный легальный ход, с вероятностью [CAPTURE_CHANCE] — случайное взятие.
 *  - [BotLevel.MEDIUM]: minimax (в форме negamax) с альфа-бета отсечением, глубина [MEDIUM_DEPTH].
 *    Оценка позиции = материал + небольшой бонус за фигуры в центре. Мат оценивается как огромный
 *    выигрыш (чем быстрее мат, тем лучше), пат и ничьи — как 0.
 *
 * Чтобы интерфейс не «подвисал», поиск ограничен по времени ([timeLimitMs]): если время вышло,
 * возвращается лучший ход из последней полностью просчитанной глубины. Считать нужно НЕ в UI-потоке
 * (в GameViewModel это Dispatchers.Default).
 *
 * @param random источник случайности (в тестах подставляется с фиксированным seed)
 * @param nowMs  часы (в тестах можно подменить)
 */
class ChessBot(
    private val random: Random = Random.Default,
    private val nowMs: () -> Long = System::currentTimeMillis
) {

    /** Выбрать ход для стороны, которая ходит в [position]. null — если легальных ходов нет. */
    fun chooseMove(position: Position, level: BotLevel, timeLimitMs: Long = DEFAULT_TIME_LIMIT_MS): Move? {
        val moves = position.legalMoves
        if (moves.isEmpty()) return null
        return when (level) {
            BotLevel.EASY -> chooseEasy(position, moves)
            BotLevel.MEDIUM -> chooseMedium(position, moves, nowMs() + timeLimitMs)
        }
    }

    // ---------- Лёгкий уровень ----------

    private fun chooseEasy(position: Position, moves: List<Move>): Move {
        val captures = moves.filter { isCapture(position, it) }
        return if (captures.isNotEmpty() && random.nextDouble() < CAPTURE_CHANCE) {
            captures.random(random)
        } else {
            moves.random(random)
        }
    }

    private fun isCapture(position: Position, move: Move) = move.isEnPassant || position.pieceAt(move.to) != null

    // ---------- Средний уровень ----------

    /** Сигнал «время вышло» — прерывает поиск; ловится в [chooseMedium]. */
    private class TimeUp : RuntimeException(null, null, false, false)

    private fun chooseMedium(position: Position, rootMoves: List<Move>, deadline: Long): Move {
        val ordered = orderMoves(position, rootMoves)
        // Запасной вариант на случай, если не успеем посчитать даже глубину 1: лучший по порядку ходов
        var best: Move = ordered.first()
        // Итеративное углубление: сначала глубина 1, затем 2. Результат берём с последней законченной глубины.
        for (depth in 1..MEDIUM_DEPTH) {
            try {
                best = searchRoot(position, ordered, depth, deadline)
            } catch (_: TimeUp) {
                break
            }
        }
        return best
    }

    /** Перебор ходов корня; среди равных по оценке ходов выбирается случайный (чтобы бот не был «роботом»). */
    private fun searchRoot(position: Position, moves: List<Move>, depth: Int, deadline: Long): Move {
        var alpha = -INF
        val bestMoves = ArrayList<Move>()
        for (move in moves) {
            checkTime(deadline)
            // Окно (−INF, −alpha + 1): ветки, не лучше текущей, отсекаются, а равные alpha оцениваются точно
            val score = -negamax(position.makeMove(move), depth - 1, -INF, -alpha + 1, 1, deadline)
            if (score > alpha) {
                alpha = score
                bestMoves.clear()
                bestMoves += move
            } else if (score == alpha) {
                bestMoves += move // равный по оценке ход — запоминаем, потом выберем случайный
            }
        }
        return bestMoves.random(random)
    }

    /**
     * Negamax: оценка позиции с точки зрения стороны, которая ходит.
     * @param ply расстояние от корня (нужно, чтобы быстрый мат оценивался выше медленного)
     */
    private fun negamax(position: Position, depth: Int, alphaIn: Int, beta: Int, ply: Int, deadline: Long): Int {
        checkTime(deadline)
        val moves = position.legalMoves
        if (moves.isEmpty()) {
            // Мат: сторона, которая ходит, проиграла; пат — ничья
            return if (position.isInCheck()) -(MATE - ply) else 0
        }
        if (position.status.isGameOver) return 0 // ничья по недостатку материала / правилу 50 ходов
        if (depth == 0) return evaluate(position)

        var alpha = alphaIn
        var best = -INF
        for (move in orderMoves(position, moves)) {
            val score = -negamax(position.makeMove(move), depth - 1, -beta, -alpha, ply + 1, deadline)
            if (score > best) best = score
            if (best > alpha) alpha = best
            if (alpha >= beta) break // отсечение: соперник не допустит этой ветки
        }
        return best
    }

    private fun checkTime(deadline: Long) {
        if (nowMs() > deadline) throw TimeUp()
    }

    /** Сначала взятия (самая ценная жертва, самая дешёвая фигура), затем остальные — отсечений больше. */
    private fun orderMoves(position: Position, moves: List<Move>): List<Move> =
        moves.sortedByDescending { move ->
            val victim = if (move.isEnPassant) PieceType.PAWN else position.pieceAt(move.to)?.type
            val attacker = position.pieceAt(move.from)?.type
            if (victim != null && attacker != null) 10 * value(victim) - value(attacker) else 0
        }

    // ---------- Оценка позиции ----------

    /** Оценка с точки зрения стороны, которая ходит (больше — лучше для неё). */
    private fun evaluate(position: Position): Int {
        var score = 0
        for (index in 0 until 64) {
            val square = Square.fromIndex(index)
            val piece = position.pieceAt(square) ?: continue
            var v = value(piece.type)
            // Небольшой бонус за центр (не для короля и не для ферзя/ладьи, чтобы не «выбегали» рано)
            if (piece.type == PieceType.PAWN || piece.type == PieceType.KNIGHT || piece.type == PieceType.BISHOP) {
                v += centerBonus(square)
            }
            score += if (piece.side == position.sideToMove) v else -v
        }
        return score
    }

    /** 12 очков за четыре центральные клетки, дальше к краю — 8, 4, 0. */
    private fun centerBonus(square: Square): Int {
        val distance = maxOf(abs(square.file * 2 - 7), abs(square.rank * 2 - 7)) // 1, 3, 5 или 7
        return (7 - distance) * 2
    }

    private fun value(type: PieceType): Int = when (type) {
        PieceType.PAWN -> 100
        PieceType.KNIGHT -> 320
        PieceType.BISHOP -> 330
        PieceType.ROOK -> 500
        PieceType.QUEEN -> 900
        PieceType.KING -> 0 // короля нельзя взять, его цена в оценке не нужна
    }

    companion object {
        const val MEDIUM_DEPTH = 2
        const val DEFAULT_TIME_LIMIT_MS = 1500L
        const val CAPTURE_CHANCE = 0.7
        private const val MATE = 100_000
        private const val INF = 1_000_000
    }
}
