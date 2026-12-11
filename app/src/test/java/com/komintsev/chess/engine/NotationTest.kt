package com.komintsev.chess.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Тесты нотации SAN/UCI и разбора PGN. */
class NotationTest {

    private fun Position.playSan(vararg san: String): Position =
        san.fold(this) { pos, s -> pos.makeMove(pos.parseSan(s) ?: error("Не найден ход $s")) }

    @Test
    fun toSan_basicMoves() {
        val pos = Position.initial()
        assertEquals("e4", pos.toSan(pos.parseUci("e2e4")!!))
        assertEquals("Nf3", pos.toSan(pos.parseUci("g1f3")!!))
    }

    @Test
    fun toSan_checkAndMate() {
        val pos = Position.initial().playSan("f3", "e5", "g4")
        assertEquals("Qh4#", pos.toSan(pos.parseUci("d8h4")!!))
        val check = Position.initial().playSan("e4", "f6")
        assertEquals("Qh5+", check.toSan(check.parseUci("d1h5")!!))
    }

    @Test
    fun toSan_disambiguationAndCastling() {
        val rooks = Position.fromFen("4k3/8/8/8/8/8/4K3/R6R w - - 0 1")
        assertEquals("Rad1", rooks.toSan(rooks.parseUci("a1d1")!!))
        val pos = Position.fromFen("4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1")
        assertEquals("Rd1", pos.toSan(pos.parseUci("a1d1")!!)) // ладья h1 не может пройти через короля
        assertEquals("O-O", pos.toSan(pos.parseUci("e1g1")!!))
        assertEquals("O-O-O", pos.toSan(pos.parseUci("e1c1")!!))
    }

    @Test
    fun parseUci_promotionAndCastlingVariants() {
        val promo = Position.fromFen("8/P6k/8/8/8/8/8/K7 w - - 0 1")
        assertEquals(PieceType.KNIGHT, promo.parseUci("a7a8n")!!.promotion)
        assertEquals("a8=N", promo.toSan(promo.parseUci("a7a8n")!!))
        val castle = Position.fromFen("4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1")
        assertNotNull(castle.parseUci("e1h1")?.takeIf { it.isCastling }) // «король берёт ладью»
        assertNull(Position.initial().parseUci("e2e5"))
    }

    @Test
    fun parsePgn_skipsNumbersAndResult() {
        val moves = parsePgnMoves("1. e4 e5 2. Nf3 {комментарий} Nc6 3... a6 1-0")
        assertEquals(listOf("e4", "e5", "Nf3", "Nc6", "a6"), moves)
    }

    @Test
    fun parseSan_fullGameRoundTrip() {
        // SAN -> ход -> SAN даёт ту же запись
        var pos = Position.initial()
        for (san in listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Bxc6", "dxc6", "O-O", "f6")) {
            val move = pos.parseSan(san)!!
            assertEquals(san, pos.toSan(move))
            pos = pos.makeMove(move)
        }
    }

    @Test
    fun promotion_generatesFourMoves() {
        val pos = Position.fromFen("8/P6k/8/8/8/8/8/K7 w - - 0 1")
        val promotions = pos.legalMovesFrom(Square.parse("a7")).mapNotNull { it.promotion }.toSet()
        assertEquals(setOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT), promotions)
    }
}
