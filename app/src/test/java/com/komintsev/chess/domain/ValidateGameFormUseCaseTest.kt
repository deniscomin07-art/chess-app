package com.komintsev.chess.domain

import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.domain.usecase.GameFormError
import com.komintsev.chess.domain.usecase.MovesError
import com.komintsev.chess.domain.usecase.ValidateGameFormUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidateGameFormUseCaseTest {
    private val validate = ValidateGameFormUseCase()

    @Test
    fun validForm_withPgnMoves_convertsToUci() {
        val r = validate("Денис", "Иван", GameResult.WHITE_WIN, EndReason.CHECKMATE, "1. e4 e5 2. Nf3 Nc6")
        assertTrue(r.isValid)
        assertEquals(listOf("e2e4", "e7e5", "g1f3", "b8c6"), r.movesUci)
    }

    @Test
    fun emptyMoves_areAllowed() {
        val r = validate("Денис", "Иван", GameResult.DRAW, EndReason.AGREEMENT, "  ")
        assertTrue(r.isValid)
        assertTrue(r.movesUci.isEmpty())
    }

    @Test
    fun emptyAndLongNames_areErrors() {
        val r = validate(" ", "x".repeat(ValidateGameFormUseCase.MAX_NAME + 1), GameResult.WHITE_WIN, EndReason.RESIGNATION, "")
        assertEquals(GameFormError.EMPTY, r.whiteError)
        assertEquals(GameFormError.TOO_LONG, r.blackError)
        assertFalse(r.isValid)
    }

    @Test
    fun reasonMustMatchResult() {
        assertEquals(
            GameFormError.REASON_MISMATCH,
            validate("A", "B", GameResult.DRAW, EndReason.CHECKMATE, "").reasonError
        )
        assertEquals(
            GameFormError.REASON_MISMATCH,
            validate("A", "B", GameResult.BLACK_WIN, EndReason.STALEMATE, "").reasonError
        )
        assertNull(validate("A", "B", GameResult.DRAW, EndReason.STALEMATE, "").reasonError)
    }

    @Test
    fun illegalMove_isReportedWithNumber() {
        // Третий полуход «Qh8» невозможен: ферзь не может пройти через свои фигуры
        val r = validate("A", "B", GameResult.WHITE_WIN, EndReason.CHECKMATE, "1. e4 e5 2. Qh8")
        assertEquals(MovesError(3, "Qh8"), r.movesError)
        assertTrue(r.movesUci.isEmpty())
        assertFalse(r.isValid)
    }
}
