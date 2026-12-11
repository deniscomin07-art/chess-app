package com.komintsev.chess.ui

import androidx.lifecycle.SavedStateHandle
import com.komintsev.chess.TestData
import com.komintsev.chess.data.remote.DailyPuzzleDto
import com.komintsev.chess.data.repository.toDomain
import com.komintsev.chess.data.repository.toEntity
import com.komintsev.chess.domain.game
import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.domain.model.PuzzleLoadResult
import com.komintsev.chess.domain.model.ResultFilter
import com.komintsev.chess.domain.model.Session
import com.komintsev.chess.domain.model.SortOrder
import com.komintsev.chess.domain.usecase.AuthFieldError
import com.komintsev.chess.domain.usecase.BuildPuzzlePositionUseCase
import com.komintsev.chess.domain.usecase.CalculateStatsUseCase
import com.komintsev.chess.domain.usecase.FilterGamesUseCase
import com.komintsev.chess.domain.usecase.SaveGameUseCase
import com.komintsev.chess.domain.usecase.ValidateRegistrationUseCase
import com.komintsev.chess.engine.BotLevel
import com.komintsev.chess.engine.ChessBot
import com.komintsev.chess.engine.GameStatus
import com.komintsev.chess.ui.game.GameMode
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.random.Random
import com.komintsev.chess.engine.Side
import com.komintsev.chess.engine.Square
import com.komintsev.chess.fakes.FakeGameRepository
import com.komintsev.chess.fakes.FakePuzzleRepository
import com.komintsev.chess.fakes.FakeReminderScheduler
import com.komintsev.chess.fakes.FakeSessionRepository
import com.komintsev.chess.fakes.FakeSettingsRepository
import com.komintsev.chess.fakes.FakeUserRepository
import com.komintsev.chess.fakes.MainDispatcherRule
import com.komintsev.chess.ui.auth.AuthMode
import com.komintsev.chess.ui.auth.AuthViewModel
import com.komintsev.chess.ui.details.DetailsEvent
import com.komintsev.chess.ui.details.GameDetailsActivity
import com.komintsev.chess.ui.details.GameDetailsViewModel
import com.komintsev.chess.ui.edit.GameEditActivity
import com.komintsev.chess.ui.edit.GameEditEvent
import com.komintsev.chess.ui.edit.GameEditViewModel
import com.komintsev.chess.domain.usecase.GameFormError
import com.komintsev.chess.domain.usecase.ValidateGameFormUseCase
import com.komintsev.chess.ui.game.GameViewModel
import com.komintsev.chess.ui.history.HistoryViewModel
import com.komintsev.chess.ui.menu.MenuViewModel
import com.komintsev.chess.ui.puzzle.PuzzleFeedback
import com.komintsev.chess.ui.puzzle.PuzzleViewModel
import com.komintsev.chess.ui.settings.SettingsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private val USER = Session(userId = 1, name = "denis", isGuest = false)
private val testJson = Json { ignoreUnknownKeys = true }

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val users = FakeUserRepository()
    private val session = FakeSessionRepository()
    private fun vm() = AuthViewModel(users, session, ValidateRegistrationUseCase())

    @Test
    fun register_invalidForm_showsErrors() {
        val vm = vm()
        vm.toggleMode()
        assertEquals(AuthMode.REGISTER, vm.state.value.mode)
        vm.submit("ab", "123", "321")
        val s = vm.state.value
        assertEquals(AuthFieldError.LOGIN_TOO_SHORT, s.loginError)
        assertEquals(AuthFieldError.PASSWORD_TOO_SHORT, s.passwordError)
        assertEquals(AuthFieldError.PASSWORD_MISMATCH, s.confirmError)
        assertNull(session.session)
    }

    @Test
    fun register_success_savesSession_andNavigates() = runTest(mainRule.dispatcher) {
        val vm = vm()
        vm.toggleMode()
        vm.submit("denis", "123456", "123456")
        vm.navigateToMenu.first()
        assertEquals("denis", session.session?.name)
        assertFalse(session.session!!.isGuest)
    }

    @Test
    fun register_duplicateLogin_showsTakenError() = runTest(mainRule.dispatcher) {
        users.register("Denis", "123456")
        val vm = vm()
        vm.toggleMode()
        vm.submit("denis", "123456", "123456")
        assertEquals(AuthFieldError.LOGIN_TAKEN, vm.state.value.loginError)
    }

    @Test
    fun login_wrongPassword_showsError_thenCorrectLogsIn() = runTest(mainRule.dispatcher) {
        users.register("denis", "123456")
        val vm = vm()
        vm.submit("denis", "000000", "")
        assertEquals(AuthFieldError.WRONG_CREDENTIALS, vm.state.value.passwordError)
        vm.submit("denis", "123456", "")
        vm.navigateToMenu.first()
        assertEquals(1L, session.session?.userId)
    }

    @Test
    fun guest_createsGuestSession() = runTest(mainRule.dispatcher) {
        val vm = vm()
        vm.continueAsGuest("Гость")
        vm.navigateToMenu.first()
        assertEquals(Session.GUEST_USER_ID, session.session?.userId)
        assertTrue(session.session!!.isGuest)
    }
}

class MenuViewModelTest {
    @Test
    fun greeting_andLogout() {
        val session = FakeSessionRepository(USER)
        val vm = MenuViewModel(session, FakeSettingsRepository())
        assertEquals("denis", vm.state.value.userName)
        vm.logout()
        assertTrue(vm.state.value.loggedOut)
        assertNull(session.session)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val games = FakeGameRepository()
    private val session = FakeSessionRepository(USER)
    private fun vm() = GameViewModel(FakeSettingsRepository(), SaveGameUseCase(games, session) { 42L })
    private fun GameViewModel.click(vararg names: String) = names.forEach { onSquareClicked(Square.parse(it)) }

    @Test
    fun selectingPawn_showsTwoTargets_andNamesFromSettings() {
        val vm = vm()
        vm.click("e2")
        assertEquals(setOf(Square.parse("e3"), Square.parse("e4")), vm.state.value.legalTargets)
        assertEquals("Денис", vm.state.value.whiteName)
    }

    @Test
    fun move_changesTurn_andRecordsMove() {
        val vm = vm()
        vm.click("e7") // чужая фигура — не выбирается
        assertNull(vm.state.value.selected)
        vm.click("e2", "e4")
        assertEquals(Side.BLACK, vm.state.value.position.sideToMove)
        assertEquals(listOf("e2e4"), vm.state.value.moves.map { it.toUci() })
    }

    @Test
    fun foolsMate_endsGame_andSavesToRepository() {
        val vm = vm()
        vm.click("f2", "f3", "e7", "e5", "g2", "g4", "d8", "h4")
        val s = vm.state.value
        assertEquals(GameStatus.CHECKMATE, s.status)
        assertEquals(GameResult.BLACK_WIN, s.outcome?.result)
        assertNotNull(s.savedGameId)

        val saved = games.games.value.single()
        assertEquals(1L, saved.ownerUserId)
        assertEquals(listOf("f2f3", "e7e5", "g2g4", "d8h4"), saved.moves)
        assertEquals(EndReason.CHECKMATE, saved.endReason)
        assertEquals(42L, saved.playedAt)

        vm.click("a2", "a3") // после мата нажатия игнорируются
        assertEquals(4, vm.state.value.moves.size)
    }

    @Test
    fun resign_whiteToMove_blackWins() {
        val vm = vm()
        vm.resign()
        assertEquals(GameResult.BLACK_WIN, vm.state.value.outcome?.result)
        assertEquals(EndReason.RESIGNATION, games.games.value.single().endReason)
    }

    @Test
    fun drawByAgreement_andNewGameResets() {
        val vm = vm()
        vm.click("e2", "e4")
        vm.agreeDraw()
        assertEquals(GameResult.DRAW, games.games.value.single().result)
        vm.newGame()
        assertFalse(vm.state.value.isGameOver)
        assertTrue(vm.state.value.moves.isEmpty())
    }

    @Test
    fun saveFailure_isReported() {
        games.failOnSave = true
        val vm = vm()
        vm.resign()
        assertTrue(vm.state.value.saveFailed)
        assertNull(vm.state.value.savedGameId)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameVsBotViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val games = FakeGameRepository()
    private val session = FakeSessionRepository(USER)
    private fun vm(botDispatcher: kotlinx.coroutines.CoroutineDispatcher = mainRule.dispatcher) = GameViewModel(
        FakeSettingsRepository(), SaveGameUseCase(games, session) { 42L },
        botName = "Bot", bot = ChessBot(Random(5)), botDispatcher = botDispatcher
    ).also { it.setMode(GameMode.VS_BOT) }
    private fun GameViewModel.click(vararg names: String) = names.forEach { onSquareClicked(Square.parse(it)) }

    @Test
    fun botMode_setsBotName_andBotRepliesWithLegalMove() {
        val vm = vm()
        assertEquals("Bot", vm.state.value.blackName)
        vm.click("e2", "e4")
        val s = vm.state.value
        assertEquals(2, s.moves.size) // ход человека + ответ бота
        assertEquals(Side.WHITE, s.position.sideToMove)
        assertFalse(s.botThinking)
    }

    @Test
    fun whileBotThinks_inputIsBlocked_thenMoveIsApplied() {
        val botDispatcher = StandardTestDispatcher()
        val vm = vm(botDispatcher)
        vm.click("e2", "e4")
        assertTrue(vm.state.value.botThinking)
        vm.click("d2", "d4") // ход бота — ввод игнорируется
        vm.resign()
        vm.agreeDraw()
        assertEquals(1, vm.state.value.moves.size)
        assertFalse(vm.state.value.isGameOver)

        botDispatcher.scheduler.advanceUntilIdle()
        assertFalse(vm.state.value.botThinking)
        assertEquals(2, vm.state.value.moves.size)
    }

    @Test
    fun newGame_whileBotThinks_discardsBotMove_andKeepsMode() {
        val botDispatcher = StandardTestDispatcher()
        val vm = vm(botDispatcher)
        vm.setBotLevel(BotLevel.EASY)
        vm.click("e2", "e4")
        vm.newGame()
        botDispatcher.scheduler.advanceUntilIdle()
        val s = vm.state.value
        assertTrue(s.moves.isEmpty())
        assertFalse(s.botThinking)
        assertEquals(GameMode.VS_BOT, s.mode)
        assertEquals(BotLevel.EASY, s.botLevel)
    }

    @Test
    fun modeCanBeChangedOnlyBeforeFirstMove() {
        val vm = vm()
        vm.click("e2", "e4")
        vm.setMode(GameMode.TWO_PLAYERS)
        assertEquals(GameMode.VS_BOT, vm.state.value.mode)
        vm.newGame()
        vm.setMode(GameMode.TWO_PLAYERS)
        assertEquals(GameMode.TWO_PLAYERS, vm.state.value.mode)
        assertEquals("Соперник", vm.state.value.blackName)
    }

    @Test
    fun gameVsBot_isSavedWithBotAsOpponent() {
        val vm = vm()
        vm.click("e2", "e4")
        vm.resign()
        val saved = games.games.value.single()
        assertEquals("Bot", saved.blackPlayer)
        assertEquals("Денис", saved.whitePlayer)
        assertEquals(GameResult.BLACK_WIN, saved.result)
        assertEquals(EndReason.RESIGNATION, saved.endReason)
        assertEquals(2, saved.moves.size)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repo = FakeGameRepository(
        listOf(
            game(1, "denis", "Иван", GameResult.WHITE_WIN, playedAt = 100, moves = 30),
            game(2, "Иван", "denis", GameResult.DRAW, playedAt = 200, moves = 10),
            game(3, "Пётр", "Олег", GameResult.BLACK_WIN, playedAt = 300, moves = 20).copy(ownerUserId = 99)
        )
    )

    @Test
    fun showsOnlyOwnGames_andAppliesFilters() = runTest(mainRule.dispatcher) {
        val vm = HistoryViewModel(repo, FakeSessionRepository(USER), FilterGamesUseCase())
        backgroundScope.launch { vm.state.collect {} } // подписчик для WhileSubscribed

        assertEquals(listOf(2L, 1L), vm.state.value.games.map { it.id }) // чужая партия не видна

        vm.setFilter(ResultFilter.DRAW)
        assertEquals(listOf(2L), vm.state.value.games.map { it.id })

        vm.setFilter(ResultFilter.ALL)
        vm.setSortByMoves(true)
        assertEquals(SortOrder.MOVES_DESC, vm.state.value.sort)
        vm.toggleSortDirection()
        assertEquals(listOf(2L, 1L), vm.state.value.games.map { it.id })

        vm.setQuery("нет такого")
        assertTrue(vm.state.value.isEmpty)
        assertEquals(2, vm.state.value.totalCount)
    }

    @Test
    fun newGameInDatabase_appearsAutomatically() = runTest(mainRule.dispatcher) {
        val vm = HistoryViewModel(repo, FakeSessionRepository(USER), FilterGamesUseCase())
        backgroundScope.launch { vm.state.collect {} }
        repo.saveGame(game(0, "denis", "Новый", GameResult.WHITE_WIN, playedAt = 999, moves = 5))
        assertEquals(3, vm.state.value.games.size)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameDetailsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repo = FakeGameRepository(
        listOf(game(7, "denis", "Иван", GameResult.WHITE_WIN, 100, 0).copy(moves = listOf("e2e4", "e7e5", "g1f3")))
    )
    private fun vm(id: Long = 7) =
        GameDetailsViewModel(SavedStateHandle(mapOf(GameDetailsActivity.EXTRA_GAME_ID to id)), repo)

    @Test
    fun replay_stepsBackAndForward_withSan() {
        val vm = vm()
        val s = vm.state.value
        assertEquals(listOf("e4", "e5", "Nf3"), s.replay?.san)
        assertEquals(3, s.ply) // сразу финальная позиция
        vm.previous()
        vm.previous()
        assertEquals(1, vm.state.value.ply)
        assertEquals("e2e4", vm.state.value.lastMove?.toUci())
        vm.first()
        vm.previous() // за начало не уходим
        assertEquals(0, vm.state.value.ply)
        vm.last()
        vm.next() // за конец не уходим
        assertEquals(3, vm.state.value.ply)
    }

    @Test
    fun saveNote_updatesRepository() = runTest(mainRule.dispatcher) {
        val vm = vm()
        vm.saveNote("  Итальянская партия ", "Хорошее начало")
        assertEquals(DetailsEvent.SAVED, vm.events.first())
        val saved = repo.games.value.single()
        assertEquals("Итальянская партия", saved.title)
        assertEquals("Хорошее начало", saved.note)
    }

    @Test
    fun delete_removesGame() = runTest(mainRule.dispatcher) {
        val vm = vm()
        vm.delete()
        assertEquals(DetailsEvent.DELETED, vm.events.first())
        assertTrue(repo.games.value.isEmpty())
    }

    @Test
    fun editedElsewhere_detailsRefreshAutomatically_keepingPly() {
        val vm = vm()
        vm.goTo(1)
        // Партию изменили на экране редактирования — Flow из репозитория присылает новую версию
        repo.games.value = repo.games.value.map { it.copy(whitePlayer = "Пётр", title = "Новая") }
        assertEquals("Пётр", vm.state.value.game?.whitePlayer)
        assertEquals("Новая", vm.state.value.game?.title)
        assertEquals(1, vm.state.value.ply) // реплей не сбросился
    }

    @Test
    fun unknownId_sendsNotFound() = runTest(mainRule.dispatcher) {
        val vm = vm(id = 12345)
        assertEquals(DetailsEvent.NOT_FOUND, vm.events.first())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class PuzzleViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val puzzle = testJson
        .decodeFromString<DailyPuzzleDto>(TestData.DAILY_PUZZLE_JSON).toEntity().toDomain()

    private fun PuzzleViewModel.click(vararg names: String) = names.forEach { onSquareClicked(Square.parse(it)) }

    @Test
    fun noNetwork_noCache_showsError_thenRetrySucceeds() = runTest(mainRule.dispatcher) {
        val repo = FakePuzzleRepository(result = null)
        val vm = PuzzleViewModel(repo, BuildPuzzlePositionUseCase())
        assertTrue(vm.state.value.isError)
        assertFalse(vm.state.value.isLoading)

        repo.result = PuzzleLoadResult(puzzle, fromCache = true)
        vm.load()
        assertTrue(vm.state.value.hasContent)
        assertTrue(vm.state.value.fromCache)
        assertEquals(Side.BLACK, vm.state.value.playerSide)
    }

    @Test
    fun solvingPuzzle_correctThenSolved_marksSolved() = runTest(mainRule.dispatcher) {
        val repo = FakePuzzleRepository(PuzzleLoadResult(puzzle, fromCache = false))
        val vm = PuzzleViewModel(repo, BuildPuzzlePositionUseCase())

        vm.click("f6", "d4")
        assertEquals(PuzzleFeedback.CORRECT, vm.state.value.feedback)
        assertTrue(vm.state.value.waitingForReply)
        advanceUntilIdle() // ответ соперника после задержки
        assertFalse(vm.state.value.waitingForReply)
        assertEquals("c2c1", vm.state.value.lastMove?.toUci())

        vm.click("f2", "d2")
        assertEquals(PuzzleFeedback.SOLVED, vm.state.value.feedback)
        assertEquals(listOf("RraDC"), repo.solvedIds)
    }

    @Test
    fun wrongMove_showsError_hintAndRestart() = runTest(mainRule.dispatcher) {
        val vm = PuzzleViewModel(FakePuzzleRepository(PuzzleLoadResult(puzzle, false)), BuildPuzzlePositionUseCase())
        vm.click("h8", "h7")
        assertEquals(PuzzleFeedback.WRONG, vm.state.value.feedback)
        vm.showHint()
        assertEquals(Square.parse("f6"), vm.state.value.hintSquare)
        vm.restart()
        assertEquals(PuzzleFeedback.NONE, vm.state.value.feedback)
        assertNull(vm.state.value.hintSquare)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val settings = FakeSettingsRepository()
    private val scheduler = FakeReminderScheduler()
    private val games = FakeGameRepository(
        listOf(
            game(1, "Денис", "Иван", GameResult.WHITE_WIN, 1, 10),
            game(2, "Иван", "Денис", GameResult.DRAW, 2, 10)
        )
    )
    private fun vm() = SettingsViewModel(settings, FakeSessionRepository(USER), games, CalculateStatsUseCase(), scheduler)

    @Test
    fun stats_areCalculatedForWhiteName() {
        val stats = vm().state.value.stats
        assertEquals(2, stats.gamesPlayed)
        assertEquals(1, stats.wins)
        assertEquals(1, stats.draws)
    }

    @Test
    fun reminder_enableDisableAndChangeTime() {
        val vm = vm()
        vm.setReminderEnabled(true)
        assertEquals(19 to 0, scheduler.scheduledAt)
        vm.setReminderTime(8, 30)
        assertEquals(8 to 30, scheduler.scheduledAt)
        assertTrue(vm.state.value.settings.reminderEnabled)
        vm.setReminderEnabled(false)
        assertTrue(scheduler.cancelled)
    }

    @Test
    fun darkTheme_andNames_areSaved() = runTest(mainRule.dispatcher) {
        val vm = vm()
        vm.setDarkTheme(true)
        assertTrue(settings.current.darkTheme)
        vm.savePlayerNames(" ", "Олег")
        assertEquals("Денис", settings.current.whiteName) // пустое имя не сохраняется
        vm.savePlayerNames("Маша", "Олег")
        assertEquals("Маша", vm.state.value.settings.whiteName)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameEditViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repo = FakeGameRepository(listOf(game(5, "denis", "Иван", GameResult.WHITE_WIN, 100, 2)))
    private val session = FakeSessionRepository(USER)

    private fun vm(id: Long? = null) = GameEditViewModel(
        SavedStateHandle(if (id != null) mapOf(GameEditActivity.EXTRA_GAME_ID to id) else emptyMap()),
        repo, session, FakeSettingsRepository(), ValidateGameFormUseCase(), clock = { 777L }
    )

    @Test
    fun addMode_prefillsNamesFromSettings_andSavesNewGame() = runTest(mainRule.dispatcher) {
        val vm = vm()
        assertFalse(vm.state.value.isEdit)
        assertEquals("Денис", vm.state.value.initial?.whitePlayer)
        vm.save("Денис", "Аня", GameResult.BLACK_WIN, EndReason.RESIGNATION, "Блиц", "", "1. e4 e5")
        assertEquals(GameEditEvent.ADDED, vm.events.first())
        val added = repo.games.value.last()
        assertEquals(USER.userId, added.ownerUserId)
        assertEquals(listOf("e2e4", "e7e5"), added.moves)
        assertEquals(777L, added.playedAt)
        assertEquals("Блиц", added.title)
    }

    @Test
    fun invalidForm_showsErrors_andDoesNotSave() {
        val vm = vm()
        vm.save("", "Аня", GameResult.DRAW, EndReason.CHECKMATE, "", "", "1. e5")
        val v = vm.state.value.validation
        assertEquals(GameFormError.EMPTY, v.whiteError)
        assertEquals(GameFormError.REASON_MISMATCH, v.reasonError)
        assertEquals(1, v.movesError?.index)
        assertEquals(1, repo.games.value.size)
    }

    @Test
    fun editMode_loadsGame_andUpdatesWithoutChangingMoves() = runTest(mainRule.dispatcher) {
        val vm = vm(5)
        assertTrue(vm.state.value.isEdit)
        assertEquals("Иван", vm.state.value.initial?.blackPlayer)
        vm.save(" Пётр ", "Иван", GameResult.DRAW, EndReason.AGREEMENT, "Турнир", "Заметка", "мусор")
        assertEquals(GameEditEvent.UPDATED, vm.events.first())
        val updated = repo.games.value.single()
        assertEquals("Пётр", updated.whitePlayer)
        assertEquals(GameResult.DRAW, updated.result)
        assertEquals(2, updated.moves.size) // ходы при редактировании не меняются
        assertEquals(100L, updated.playedAt)
    }
}
