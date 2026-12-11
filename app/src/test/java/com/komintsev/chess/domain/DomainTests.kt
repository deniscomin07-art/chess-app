package com.komintsev.chess.domain

import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.domain.model.ResultFilter
import com.komintsev.chess.domain.model.SavedGame
import com.komintsev.chess.domain.model.SortOrder
import com.komintsev.chess.domain.security.PasswordHasher
import com.komintsev.chess.domain.usecase.AuthFieldError
import com.komintsev.chess.domain.usecase.CalculateStatsUseCase
import com.komintsev.chess.domain.usecase.FilterGamesUseCase
import com.komintsev.chess.domain.usecase.ValidateRegistrationUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {
    private val hasher = PasswordHasher()

    @Test
    fun hash_isSha256Hex() {
        // SHA-256("" + "abc") — эталон из стандарта
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hasher.hash("abc", ""))
    }

    @Test
    fun verify_correctAndWrongPassword() {
        val salt = hasher.generateSalt()
        val hash = hasher.hash("secret1", salt)
        assertTrue(hasher.verify("secret1", salt, hash))
        assertFalse(hasher.verify("secret2", salt, hash))
    }

    @Test
    fun samePassword_differentSalt_differentHash() {
        val s1 = hasher.generateSalt()
        val s2 = hasher.generateSalt()
        assertNotEquals(s1, s2)
        assertEquals(32, s1.length) // 16 байт = 32 hex-символа
        assertNotEquals(hasher.hash("qwerty", s1), hasher.hash("qwerty", s2))
    }
}

class ValidateRegistrationUseCaseTest {
    private val validate = ValidateRegistrationUseCase()

    @Test
    fun validData_isValid() {
        assertTrue(validate("denis_15", "123456", "123456").isValid)
    }

    @Test
    fun loginRules() {
        assertEquals(AuthFieldError.EMPTY, validate("  ", "123456", "123456").loginError)
        assertEquals(AuthFieldError.LOGIN_TOO_SHORT, validate("ab", "123456", "123456").loginError)
        assertEquals(AuthFieldError.LOGIN_TOO_LONG, validate("a".repeat(21), "123456", "123456").loginError)
        assertEquals(AuthFieldError.LOGIN_INVALID_CHARS, validate("денис", "123456", "123456").loginError)
        assertEquals(AuthFieldError.LOGIN_INVALID_CHARS, validate("den is", "123456", "123456").loginError)
    }

    @Test
    fun passwordRules() {
        assertEquals(AuthFieldError.PASSWORD_TOO_SHORT, validate("denis", "12345", "12345").passwordError)
        val mismatch = validate("denis", "123456", "654321")
        assertNull(mismatch.passwordError)
        assertEquals(AuthFieldError.PASSWORD_MISMATCH, mismatch.confirmError)
        assertEquals(AuthFieldError.EMPTY, validate("denis", "123456", "").confirmError)
    }
}

/** Фабрика тестовых партий. */
fun game(
    id: Long, white: String, black: String, result: GameResult, playedAt: Long, moves: Int
) = SavedGame(
    id = id, ownerUserId = 1, whitePlayer = white, blackPlayer = black, result = result,
    endReason = if (result == GameResult.DRAW) EndReason.AGREEMENT else EndReason.CHECKMATE,
    playedAt = playedAt, moves = List(moves) { "e2e4" }
)

class FilterGamesUseCaseTest {
    private val filter = FilterGamesUseCase()
    private val games = listOf(
        game(1, "Денис", "Соперник", GameResult.WHITE_WIN, playedAt = 100, moves = 30),
        game(2, "Иван", "Денис", GameResult.BLACK_WIN, playedAt = 300, moves = 10),
        game(3, "Пётр", "Иван", GameResult.DRAW, playedAt = 200, moves = 50)
    )

    @Test
    fun search_byPlayerName_ignoreCase() {
        val result = filter(games, "денис", ResultFilter.ALL, SortOrder.DATE_DESC)
        assertEquals(listOf(2L, 1L), result.map { it.id })
    }

    @Test
    fun filter_byResult() {
        assertEquals(listOf(1L), filter(games, "", ResultFilter.WHITE, SortOrder.DATE_DESC).map { it.id })
        assertEquals(listOf(2L), filter(games, "", ResultFilter.BLACK, SortOrder.DATE_DESC).map { it.id })
        assertEquals(listOf(3L), filter(games, "", ResultFilter.DRAW, SortOrder.DATE_DESC).map { it.id })
    }

    @Test
    fun sort_byDateAndMoves() {
        assertEquals(listOf(2L, 3L, 1L), filter(games, "", ResultFilter.ALL, SortOrder.DATE_DESC).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), filter(games, "", ResultFilter.ALL, SortOrder.DATE_ASC).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), filter(games, "", ResultFilter.ALL, SortOrder.MOVES_DESC).map { it.id })
        assertEquals(listOf(2L, 1L, 3L), filter(games, "", ResultFilter.ALL, SortOrder.MOVES_ASC).map { it.id })
    }

    @Test
    fun combined_searchFilterSort() {
        val result = filter(games, "иван", ResultFilter.ALL, SortOrder.MOVES_ASC)
        assertEquals(listOf(2L, 3L), result.map { it.id })
    }
}

class CalculateStatsUseCaseTest {
    @Test
    fun stats_countWinsInBothColors() {
        val games = listOf(
            game(1, "Денис", "Иван", GameResult.WHITE_WIN, 1, 10),   // победа белыми
            game(2, "Иван", "Денис", GameResult.BLACK_WIN, 2, 10),   // победа чёрными
            game(3, "Денис", "Иван", GameResult.BLACK_WIN, 3, 10),   // поражение
            game(4, "Денис", "Иван", GameResult.DRAW, 4, 10)
        )
        val stats = CalculateStatsUseCase()(games, "денис")
        assertEquals(4, stats.gamesPlayed)
        assertEquals(2, stats.wins)
        assertEquals(1, stats.losses)
        assertEquals(1, stats.draws)
    }
}
