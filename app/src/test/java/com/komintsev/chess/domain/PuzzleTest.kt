package com.komintsev.chess.domain

import com.komintsev.chess.TestData
import com.komintsev.chess.data.remote.DailyPuzzleDto
import com.komintsev.chess.data.repository.toDomain
import com.komintsev.chess.data.repository.toEntity
import com.komintsev.chess.domain.model.DailyPuzzle
import com.komintsev.chess.domain.usecase.BuildPuzzlePositionUseCase
import com.komintsev.chess.domain.usecase.PuzzleMoveResult
import com.komintsev.chess.domain.usecase.PuzzleSession
import com.komintsev.chess.engine.Position
import com.komintsev.chess.engine.Side
import com.komintsev.chess.engine.parseUci
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Разбор ответа Lichess, восстановление позиции и проверка решения. */
class PuzzleTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun loadPuzzle(): DailyPuzzle =
        json.decodeFromString<DailyPuzzleDto>(TestData.DAILY_PUZZLE_JSON).toEntity().toDomain()

    @Test
    fun json_parsesIntoDomainModel() {
        val puzzle = loadPuzzle()
        assertEquals("RraDC", puzzle.id)
        assertEquals(1967, puzzle.rating)
        assertEquals(54, puzzle.initialPly)
        assertEquals(listOf("f6d4", "c2c1", "f2d2"), puzzle.solution)
        assertEquals(4, puzzle.themes.size)
    }

    @Test
    fun position_reconstructedFromPgn_matchesFen() {
        val start = BuildPuzzlePositionUseCase()(loadPuzzle())
        assertEquals(TestData.PUZZLE_FEN_BOARD, start.position.toFen().substringBefore(' '))
        assertEquals(Side.BLACK, start.position.sideToMove)
        assertEquals("c1c2", start.lastMove?.toUci())
    }

    @Test
    fun brokenPgn_fallsBackToFen() {
        val broken = loadPuzzle().copy(pgn = "e4 Zz9")
        val start = BuildPuzzlePositionUseCase()(broken)
        assertEquals(TestData.PUZZLE_FEN_BOARD, start.position.toFen().substringBefore(' '))
    }

    @Test
    fun session_correctSolution_isSolved() {
        val puzzle = loadPuzzle()
        val session = PuzzleSession(BuildPuzzlePositionUseCase()(puzzle).position, puzzle.solution)

        val first = session.tryMove(session.position.parseUci("f6d4")!!)
        assertTrue(first is PuzzleMoveResult.Correct)
        assertEquals("c2c1", (first as PuzzleMoveResult.Correct).reply.toUci())

        val second = session.tryMove(session.position.parseUci("f2d2")!!)
        assertTrue(second is PuzzleMoveResult.Solved)
        assertTrue(session.isSolved)
    }

    @Test
    fun session_wrongMove_keepsPosition() {
        val puzzle = loadPuzzle()
        val session = PuzzleSession(BuildPuzzlePositionUseCase()(puzzle).position, puzzle.solution)
        val before = session.position
        val wrong = session.position.legalMoves.first { it.toUci() != "f6d4" }
        assertEquals(PuzzleMoveResult.Wrong, session.tryMove(wrong))
        assertEquals(before, session.position)
    }

    @Test
    fun session_lastMove_anyMateAccepted() {
        // Мат по 8-й горизонтали можно поставить любой из двух ладей: Ra8# (по решению) или Rb8#
        val start = Position.fromFen("6k1/5ppp/8/8/8/8/8/RR5K w - - 0 1")
        val session = PuzzleSession(start, listOf("a1a8"))
        // Ход без мата — неверно
        assertEquals(PuzzleMoveResult.Wrong, session.tryMove(start.parseUci("a1a7")!!))
        // Другой мат (не из решения) засчитывается, как на Lichess
        assertTrue(session.tryMove(start.parseUci("b1b8")!!) is PuzzleMoveResult.Solved)
    }

    @Test
    fun session_reset_returnsToStart() {
        val puzzle = loadPuzzle()
        val session = PuzzleSession(BuildPuzzlePositionUseCase()(puzzle).position, puzzle.solution)
        session.tryMove(session.position.parseUci("f6d4")!!)
        session.reset()
        assertEquals(session.startPosition, session.position)
        assertEquals("f6d4", session.expectedMove()?.toUci())
    }
}
