package com.komintsev.chess.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChessBotTest {

    private fun bot(seed: Int = 1) = ChessBot(Random(seed))
    private fun pos(fen: String) = Position.fromFen(fen)

    @Test
    fun alwaysReturnsLegalMove_bothLevels_inFullGames() {
        // Бот играет сам с собой: на каждом ходу ход обязан быть легальным
        for (level in BotLevel.values()) {
            var position = Position.initial()
            val bot = bot(seed = 7)
            var plies = 0
            while (!position.status.isGameOver && plies < 60) {
                val move = bot.chooseMove(position, level, timeLimitMs = 2000)
                assertNotNull("нет хода в позиции ${position.toFen()}", move)
                assertTrue("нелегальный ход $move на уровне $level", move in position.legalMoves)
                position = position.makeMove(move!!)
                plies++
            }
        }
    }

    @Test
    fun medium_capturesHangingQueen() {
        // Белая ладья d1 может взять незащищённого ферзя d5
        val position = pos("4k3/8/8/3q4/8/8/8/3RK3 w - - 0 1")
        repeat(5) { seed ->
            assertEquals("d1d5", bot(seed).chooseMove(position, BotLevel.MEDIUM)?.toUci())
        }
    }

    @Test
    fun medium_playsForBlack_andCapturesHangingQueen() {
        val position = pos("3rk3/8/8/3Q4/8/8/8/4K3 b - - 0 1")
        assertEquals("d8d5", bot().chooseMove(position, BotLevel.MEDIUM)?.toUci())
    }

    @Test
    fun medium_findsMateInOne() {
        // Ладья a1 -> a8: мат на последней горизонтали
        val position = pos("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1")
        repeat(5) { seed ->
            val move = bot(seed).chooseMove(position, BotLevel.MEDIUM)
            assertEquals("a1a8", move?.toUci())
            assertEquals(GameStatus.CHECKMATE, position.makeMove(move!!).status)
        }
    }

    @Test
    fun noLegalMoves_returnsNull_forCheckmateAndStalemate() {
        val stalemate = pos("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        val checkmate = pos("7k/6Q1/6K1/8/8/8/8/8 b - - 0 1")
        for (level in BotLevel.values()) {
            assertNull(bot().chooseMove(stalemate, level))
            assertNull(bot().chooseMove(checkmate, level))
        }
    }

    @Test
    fun easy_prefersCaptures() {
        // Единственное взятие — ладьёй d1 ферзя d5; лёгкий бот берёт его в большинстве случаев
        val position = pos("4k3/8/8/3q4/8/8/8/3RK3 w - - 0 1")
        val captured = (0 until 200).count { seed -> bot(seed).chooseMove(position, BotLevel.EASY)?.toUci() == "d1d5" }
        assertTrue("взятий слишком мало: $captured из 200", captured > 120)
    }

    @Test
    fun timeLimit_stillReturnsLegalMove() {
        // Часы «убегают» вперёд на каждом обращении: время выходит сразу, но ход всё равно возвращается
        var t = 0L
        val bot = ChessBot(Random(3)) { t += 1000; t }
        val position = Position.initial()
        val move = bot.chooseMove(position, BotLevel.MEDIUM, timeLimitMs = 1)
        assertNotNull(move)
        assertTrue(move in position.legalMoves)
    }

    @Test
    fun medium_isFastEnoughOnStartingPosition() {
        val start = System.currentTimeMillis()
        bot().chooseMove(Position.initial(), BotLevel.MEDIUM)
        assertTrue("слишком долго", System.currentTimeMillis() - start < 3000)
    }
}
