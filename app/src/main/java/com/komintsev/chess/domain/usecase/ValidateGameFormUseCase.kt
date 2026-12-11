package com.komintsev.chess.domain.usecase

import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.engine.Position
import com.komintsev.chess.engine.parsePgnMoves
import com.komintsev.chess.engine.parseSan

/** Ошибки полей формы добавления/редактирования партии (тексты — в strings.xml). */
enum class GameFormError { EMPTY, TOO_LONG, REASON_MISMATCH }

/** Ошибка в записи ходов: номер хода по порядку (с 1) и сама запись. */
data class MovesError(val index: Int, val san: String)

data class GameFormResult(
    val whiteError: GameFormError? = null,
    val blackError: GameFormError? = null,
    val reasonError: GameFormError? = null,
    val movesError: MovesError? = null,
    /** Ходы, переведённые в UCI (если запись корректна). */
    val movesUci: List<String> = emptyList()
) {
    val isValid: Boolean
        get() = whiteError == null && blackError == null && reasonError == null && movesError == null
}

/**
 * Проверка формы партии:
 *  - имена игроков не пустые и не длиннее [MAX_NAME] символов;
 *  - причина окончания соответствует результату (мат/сдача — только победа, пат/соглашение — только ничья);
 *  - ходы (необязательно) записаны в SAN и легальны — проверяет шахматный движок.
 */
class ValidateGameFormUseCase {

    operator fun invoke(
        white: String,
        black: String,
        result: GameResult,
        reason: EndReason,
        movesText: String
    ): GameFormResult {
        fun nameError(name: String) = when {
            name.isBlank() -> GameFormError.EMPTY
            name.trim().length > MAX_NAME -> GameFormError.TOO_LONG
            else -> null
        }

        val drawReason = reason == EndReason.STALEMATE || reason == EndReason.AGREEMENT ||
            reason == EndReason.INSUFFICIENT_MATERIAL || reason == EndReason.FIFTY_MOVES
        val reasonError = if ((result == GameResult.DRAW) != drawReason) GameFormError.REASON_MISMATCH else null

        // Проигрываем ходы на доске: первый нелегальный ход — ошибка
        var position = Position.initial()
        val uci = mutableListOf<String>()
        var movesError: MovesError? = null
        for ((i, san) in parsePgnMoves(movesText).withIndex()) {
            val move = position.parseSan(san)
            if (move == null) {
                movesError = MovesError(i + 1, san)
                break
            }
            uci += move.toUci()
            position = position.makeMove(move)
        }

        return GameFormResult(
            whiteError = nameError(white),
            blackError = nameError(black),
            reasonError = reasonError,
            movesError = movesError,
            movesUci = if (movesError == null) uci else emptyList()
        )
    }

    companion object {
        const val MAX_NAME = 30
    }
}
