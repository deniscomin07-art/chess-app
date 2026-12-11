package com.komintsev.chess.ui

import com.komintsev.chess.engine.GameStatus
import com.komintsev.chess.engine.Side
import com.komintsev.chess.engine.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Тесты GameViewModel: выбор фигуры, ход, мат, новая игра. */
class GameViewModelTest {

    private fun GameViewModel.click(vararg names: String) = names.forEach { onSquareClicked(Square.parse(it)) }

    @Test
    fun selectingPawn_showsTwoTargets() {
        val vm = GameViewModel()
        vm.click("e2")
        val state = vm.state.value
        assertEquals(Square.parse("e2"), state.selected)
        assertEquals(setOf(Square.parse("e3"), Square.parse("e4")), state.legalTargets)
    }

    @Test
    fun clickingOpponentPiece_doesNotSelect() {
        val vm = GameViewModel()
        vm.click("e7")
        assertNull(vm.state.value.selected)
    }

    @Test
    fun move_changesTurn() {
        val vm = GameViewModel()
        vm.click("e2", "e4")
        assertEquals(Side.BLACK, vm.state.value.position.sideToMove)
        assertNull(vm.state.value.selected)
    }

    @Test
    fun foolsMate_endsGame_andNewGameResets() {
        val vm = GameViewModel()
        vm.click("f2", "f3", "e7", "e5", "g2", "g4", "d8", "h4")
        assertEquals(GameStatus.CHECKMATE, vm.state.value.status)
        assertTrue(vm.state.value.status.isGameOver)

        // После мата нажатия игнорируются
        vm.click("a2", "a3")
        assertEquals(GameStatus.CHECKMATE, vm.state.value.status)

        vm.newGame()
        assertEquals(GameStatus.ONGOING, vm.state.value.status)
        assertEquals(Side.WHITE, vm.state.value.position.sideToMove)
    }
}
