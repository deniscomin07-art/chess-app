package com.komintsev.chess.ui.game

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ActivityMainBinding
import com.komintsev.chess.engine.BotLevel
import com.komintsev.chess.engine.GameStatus
import com.komintsev.chess.engine.Side
import com.komintsev.chess.ui.author.AuthorActivity
import com.komintsev.chess.ui.common.BoardHighlights
import com.komintsev.chess.ui.common.ChessBoardBinder
import com.komintsev.chess.ui.common.collectOnStarted
import com.komintsev.chess.ui.common.reasonText
import com.komintsev.chess.ui.common.resultText
import com.komintsev.chess.ui.history.HistoryActivity

/** Экран игры: партия двух игроков на одном устройстве или игра против бота. */
class MainActivity : AppCompatActivity() {

    // [Требование 1] ViewBinding через backing property: _binding обнуляется в onDestroy
    private var _binding: ActivityMainBinding? = null
    private val binding get() = _binding!!

    private val viewModel: GameViewModel by viewModels { GameViewModel.Factory }

    private lateinit var board: ChessBoardBinder

    private var isHintShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        isHintShown = savedInstanceState?.getBoolean(KEY_HINT_SHOWN) ?: false

        // Доска: 8 LinearLayout-строк внутри вертикального LinearLayout; клик по клетке -> ViewModel
        board = ChessBoardBinder(binding.layoutBoard) { square -> viewModel.onSquareClicked(square) }

        setupClickListeners()
        applyHintState()

        // Подписка на состояние из ViewModel (StateFlow) — перерисовываем экран при каждом изменении
        collectOnStarted(viewModel.state) { render(it) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_HINT_SHOWN, isHintShown)
    }

    private fun setupClickListeners() {
        binding.buttonBack.setOnClickListener { finish() }
        // [Требование 8] Кнопка «i» открывает экран автора через явный Intent
        binding.buttonAuthor.setOnClickListener {
            startActivity(Intent(this, AuthorActivity::class.java))
        }
        binding.buttonRestart.setOnClickListener { viewModel.newGame() }
        binding.buttonNewGame.setOnClickListener { viewModel.newGame() }
        binding.buttonResign.setOnClickListener { viewModel.resign() }
        binding.buttonDraw.setOnClickListener { viewModel.agreeDraw() }
        // Режим игры и уровень бота. Повторный вызов с тем же значением (при перерисовке) ничего не меняет
        binding.chipGroupMode.setOnCheckedStateChangeListener { _, ids ->
            viewModel.setMode(if (ids.contains(R.id.chipModeBot)) GameMode.VS_BOT else GameMode.TWO_PLAYERS)
        }
        binding.chipGroupLevel.setOnCheckedStateChangeListener { _, ids ->
            viewModel.setBotLevel(if (ids.contains(R.id.chipLevelEasy)) BotLevel.EASY else BotLevel.MEDIUM)
        }
        binding.buttonOpenHistory.setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }

        // [Требование 3] Переключение панели подсказки: меняется видимость (isVisible) и текст кнопки
        binding.buttonHint.setOnClickListener {
            isHintShown = !isHintShown
            applyHintState()
        }
    }

    private fun applyHintState() {
        binding.panelHint.isVisible = isHintShown
        binding.buttonHint.setText(if (isHintShown) R.string.button_hide_hint else R.string.button_show_hint)
    }

    /** Отрисовка всего экрана по состоянию. */
    private fun render(state: GameUiState) {
        val position = state.position
        val checkSquare = if (state.status == GameStatus.CHECK || state.status == GameStatus.CHECKMATE) {
            position.findKing(position.sideToMove)
        } else null
        board.render(
            position,
            BoardHighlights(
                selected = state.selected,
                targets = state.legalTargets,
                lastMove = state.lastMove,
                checkSquare = checkSquare
            )
        )

        binding.textWhitePlayer.text = getString(R.string.player_white_format, state.whiteName)
        binding.textBlackPlayer.text = getString(R.string.player_black_format, state.blackName)
        binding.textMoveCounter.text = getString(R.string.move_counter_format, state.moves.size)

        renderStatus(state)
        renderMode(state)

        // [Требование 3] isVisible: кнопки «Сдаться/Ничья» — пока идёт партия, панель итога — после
        binding.layoutGameActions.isVisible = !state.isGameOver
        binding.panelGameOver.isVisible = state.isGameOver
        state.outcome?.let { outcome ->
            binding.textGameOver.text = getString(
                R.string.game_over_format, resultText(outcome.result), reasonText(outcome.reason)
            )
        }
        binding.textSaved.isVisible = state.savedGameId != null || state.saveFailed
        binding.textSaved.setText(if (state.saveFailed) R.string.game_save_failed else R.string.game_saved)
        binding.buttonOpenHistory.isVisible = state.savedGameId != null
    }

    /** Панель выбора режима: уровень виден только против бота; пока бот думает — кнопки и выбор блокируются. */
    private fun renderMode(state: GameUiState) {
        val bot = state.mode == GameMode.VS_BOT
        binding.chipGroupMode.check(if (bot) R.id.chipModeBot else R.id.chipModeTwo)
        binding.chipGroupLevel.check(if (state.botLevel == BotLevel.EASY) R.id.chipLevelEasy else R.id.chipLevelMedium)
        binding.layoutBotLevel.isVisible = bot
        // Режим меняется только до первого хода
        val canChangeMode = state.moves.isEmpty() && !state.botThinking
        binding.chipModeTwo.isEnabled = canChangeMode
        binding.chipModeBot.isEnabled = canChangeMode
        // Пока думает бот, ввод заблокирован и в кнопках
        binding.buttonResign.isEnabled = !state.botThinking
        binding.buttonDraw.isEnabled = !state.botThinking
    }

    /** Строка статуса: меняем текст, цвет текста и фон панели в зависимости от ситуации. */
    private fun renderStatus(state: GameUiState) {
        val white = state.position.sideToMove == Side.WHITE
        val outcome = state.outcome
        val textRes = when {
            outcome != null && state.status == GameStatus.CHECKMATE ->
                if (white) R.string.checkmate_black_wins else R.string.checkmate_white_wins
            outcome != null && state.status == GameStatus.STALEMATE -> R.string.stalemate
            outcome != null && state.status == GameStatus.DRAW_INSUFFICIENT_MATERIAL -> R.string.draw_insufficient
            outcome != null && state.status == GameStatus.DRAW_FIFTY_MOVES -> R.string.draw_fifty
            outcome != null -> R.string.game_over_title
            state.botThinking -> R.string.bot_thinking
            state.status == GameStatus.CHECK -> if (white) R.string.check_white else R.string.check_black
            else -> if (white) R.string.turn_white else R.string.turn_black
        }
        val (colorRes, backgroundRes) = when {
            outcome != null -> R.color.chess_status_gameover to R.drawable.shape_status_gameover
            state.status == GameStatus.CHECK -> R.color.chess_status_check to R.drawable.shape_status_check
            else -> R.color.chess_status_normal to R.drawable.shape_status_normal
        }
        binding.textStatus.setText(textRes)
        binding.textStatus.setTextColor(ContextCompat.getColor(this, colorRes))
        binding.panelStatus.setBackgroundResource(backgroundRes)
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null // [Требование 1] освобождаем binding, чтобы не держать ссылки на View
    }

    private companion object {
        const val KEY_HINT_SHOWN = "hint_shown"
    }
}
