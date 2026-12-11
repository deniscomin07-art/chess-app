package com.komintsev.chess.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Тесты шахматного движка (чистый Kotlin, без Android). */
class PositionTest {

    /** Разбор хода вида «e2e4» и его выполнение; ход ищется среди легальных. */
    private fun Position.play(vararg moves: String): Position {
        var pos = this
        for (m in moves) {
            val from = Square.parse(m.substring(0, 2))
            val to = Square.parse(m.substring(2, 4))
            val move = pos.legalMoves.firstOrNull { it.from == from && it.to == to }
                ?: error("Нелегальный ход $m в позиции ${pos.toFen()}")
            pos = pos.makeMove(move)
        }
        return pos
    }

    private fun perft(pos: Position, depth: Int): Long {
        if (depth == 0) return 1
        var nodes = 0L
        for (m in pos.legalMoves) nodes += perft(pos.makeMove(m), depth - 1)
        return nodes
    }

    @Test
    fun initialPosition_has20LegalMoves() {
        assertEquals(20, Position.initial().legalMoves.size)
    }

    @Test
    fun initialPosition_isOngoing() {
        assertEquals(GameStatus.ONGOING, Position.initial().status)
    }

    @Test
    fun foolsMate_isCheckmate() {
        val pos = Position.initial().play("f2f3", "e7e5", "g2g4", "d8h4")
        assertEquals(GameStatus.CHECKMATE, pos.status)
        assertEquals(Side.WHITE, pos.sideToMove) // мат поставлен белым
        assertTrue(pos.legalMoves.isEmpty())
    }

    @Test
    fun scholarsMate_isCheckmate() {
        val pos = Position.initial().play("e2e4", "e7e5", "d1h5", "b8c6", "f1c4", "g8f6", "h5f7")
        assertEquals(GameStatus.CHECKMATE, pos.status)
    }

    @Test
    fun check_isDetected() {
        val pos = Position.initial().play("e2e4", "f7f6", "d1h5")
        assertEquals(GameStatus.CHECK, pos.status)
        assertTrue(pos.isInCheck(Side.BLACK))
    }

    @Test
    fun stalemate_isDetected() {
        val pos = Position.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertEquals(GameStatus.STALEMATE, pos.status)
    }

    @Test
    fun kingOnly_isInsufficientMaterial() {
        val pos = Position.fromFen("8/8/4k3/8/8/3K4/8/8 w - - 0 1")
        assertEquals(GameStatus.DRAW_INSUFFICIENT_MATERIAL, pos.status)
    }

    @Test
    fun fiftyMoveRule_isDraw() {
        val pos = Position.fromFen("8/8/4k3/8/8/3K4/R7/8 w - - 100 80")
        assertEquals(GameStatus.DRAW_FIFTY_MOVES, pos.status)
    }

    @Test
    fun castling_bothSidesAvailable() {
        val pos = Position.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        val castles = pos.legalMoves.filter { it.isCastling }
        assertEquals(setOf("g1", "c1"), castles.map { it.to.toString() }.toSet())

        val after = pos.play("e1g1")
        assertEquals(Piece(PieceType.KING, Side.WHITE), after.pieceAt(Square.parse("g1")))
        assertEquals(Piece(PieceType.ROOK, Side.WHITE), after.pieceAt(Square.parse("f1")))
        assertNull(after.pieceAt(Square.parse("h1")))
        assertFalse(after.castlingRights.whiteKingSide)
    }

    @Test
    fun castling_notThroughAttackedSquare() {
        // Чёрная ладья на f3 бьёт f1 — короткая рокировка запрещена, длинная разрешена
        val pos = Position.fromFen("4k3/8/8/8/8/5r2/8/R3K2R w KQ - 0 1")
        val castles = pos.legalMoves.filter { it.isCastling }.map { it.to.toString() }
        assertEquals(listOf("c1"), castles)
    }

    @Test
    fun castling_notOutOfCheck() {
        val pos = Position.fromFen("4k3/8/8/8/8/4r3/8/R3K2R w KQ - 0 1")
        assertTrue(pos.isInCheck())
        assertTrue(pos.legalMoves.none { it.isCastling })
    }

    @Test
    fun castling_rightsLostAfterRookMove() {
        val pos = Position.fromFen("4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1").play("h1h2", "e8e7", "h2h1", "e7e8")
        assertTrue(pos.legalMoves.none { it.to.toString() == "g1" && it.isCastling })
    }

    @Test
    fun enPassant_captureRemovesPawn() {
        val pos = Position.initial().play("e2e4", "a7a6", "e4e5", "d7d5")
        assertEquals(Square.parse("d6"), pos.enPassantTarget)
        val ep = pos.legalMoves.first { it.isEnPassant }
        assertEquals("e5d6", ep.toString())

        val after = pos.makeMove(ep)
        assertEquals(Piece(PieceType.PAWN, Side.WHITE), after.pieceAt(Square.parse("d6")))
        assertNull(after.pieceAt(Square.parse("d5"))) // побитая пешка исчезла
        assertNull(after.pieceAt(Square.parse("e5")))
    }

    @Test
    fun enPassant_availableOnlyImmediately() {
        val pos = Position.initial().play("e2e4", "a7a6", "e4e5", "d7d5", "h2h3", "h7h6")
        assertTrue(pos.legalMoves.none { it.isEnPassant })
    }

    @Test
    fun promotion_toQueen() {
        val pos = Position.fromFen("8/P6k/8/8/8/8/8/K7 w - - 0 1")
        val move = pos.legalMoves.first { it.from == Square.parse("a7") }
        assertEquals(PieceType.QUEEN, move.promotion)
        val after = pos.makeMove(move)
        assertEquals(Piece(PieceType.QUEEN, Side.WHITE), after.pieceAt(Square.parse("a8")))
    }

    @Test
    fun pinnedPiece_canMoveOnlyAlongPin() {
        val pos = Position.fromFen("4r2k/8/8/8/8/8/4R3/4K3 w - - 0 1")
        val moves = pos.legalMovesFrom(Square.parse("e2"))
        assertTrue(moves.isNotEmpty())
        assertTrue(moves.all { it.to.file == 4 })
    }

    @Test
    fun king_cannotMoveIntoCheck() {
        val pos = Position.fromFen("4k3/8/8/8/8/8/r7/4K3 w - - 0 1")
        // Ладья на 2-й горизонтали закрывает d2, e2, f2
        val targets = pos.legalMovesFrom(Square.parse("e1")).map { it.to.toString() }.toSet()
        assertEquals(setOf("d1", "f1"), targets)
    }

    @Test
    fun makeMove_rejectsIllegalMove() {
        val pos = Position.initial()
        val illegal = Move(Square.parse("e2"), Square.parse("e5"))
        assertNotNull(illegal)
        try {
            pos.makeMove(illegal)
            error("Ожидалось исключение")
        } catch (e: IllegalArgumentException) {
            // ожидаемо
        }
    }

    @Test
    fun fen_roundTrip() {
        assertEquals(Position.INITIAL_FEN, Position.initial().toFen())
        val fen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
        assertEquals(fen, Position.fromFen(fen).toFen())
    }

    // Эталонные значения perft (число достижимых позиций) — проверяют корректность всей генерации ходов
    @Test
    fun perft_initialPosition() {
        val pos = Position.initial()
        assertEquals(20L, perft(pos, 1))
        assertEquals(400L, perft(pos, 2))
        assertEquals(8902L, perft(pos, 3))
    }

    @Test
    fun perft_kiwipete() {
        val pos = Position.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1")
        assertEquals(48L, perft(pos, 1))
        assertEquals(2039L, perft(pos, 2))
    }

    @Test
    fun perft_enPassantEndgame() {
        val pos = Position.fromFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1")
        assertEquals(14L, perft(pos, 1))
        assertEquals(191L, perft(pos, 2))
        assertEquals(2812L, perft(pos, 3))
    }
}
