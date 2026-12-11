package com.komintsev.chess.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ActivityMainBinding
import com.komintsev.chess.databinding.ItemBoardRowBinding
import com.komintsev.chess.databinding.ItemSquareBinding
import com.komintsev.chess.engine.GameStatus
import com.komintsev.chess.engine.Piece
import com.komintsev.chess.engine.PieceType
import com.komintsev.chess.engine.Side
import com.komintsev.chess.engine.Square
import kotlinx.coroutines.launch

/** Главный экран: шахматная партия двух игроков на одном устройстве. */
class MainActivity : AppCompatActivity() {

    // [Требование 1] ViewBinding через backing property: _binding обнуляется в onDestroy
    private var _binding: ActivityMainBinding? = null
    private val binding get() = _binding!!

    private val viewModel: GameViewModel by viewModels()

    /** Представления 64 клеток; индекс = Square.index (0 = a1). */
    private val squareViews = arrayOfNulls<TextView>(64)

    private var isHintShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        isHintShown = savedInstanceState?.getBoolean(KEY_HINT_SHOWN) ?: false

        buildBoard()
        setupClickListeners()
        applyHintState()

        // Подписка на состояние из ViewModel (StateFlow) — перерисовываем экран при каждом изменении
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { render(it) }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_HINT_SHOWN, isHintShown)
    }

    /** Строим доску: 8 горизонтальных LinearLayout (item_board_row) в вертикальном LinearLayout, в каждой по 8 клеток. */
    private fun buildBoard() {
        val inflater = LayoutInflater.from(this)
        // Ранги сверху вниз: 8 … 1 (белые внизу)
        for (rank in 7 downTo 0) {
            val rowBinding = ItemBoardRowBinding.inflate(inflater, binding.layoutBoard, false)
            for (file in 0..7) {
                val square = Square.at(file, rank)!!
                val squareBinding = ItemSquareBinding.inflate(inflater, rowBinding.root, false)
                val view = squareBinding.root
                // Тёмная клетка, если сумма координат чётная (a1 — тёмная)
                view.setBackgroundResource(
                    if ((file + rank) % 2 == 0) R.drawable.shape_square_dark else R.drawable.shape_square_light
                )
                // [Требование 3] Нажатие на клетку -> ViewModel -> перерисовка (текст, цвет, подсветка)
                view.setOnClickListener { viewModel.onSquareClicked(square) }
                squareViews[square.index] = view
                rowBinding.root.addView(view)
            }
            binding.layoutBoard.addView(rowBinding.root)
        }
    }

    private fun setupClickListeners() {
        // [Требование 8] Кнопка «i» открывает экран автора через явный Intent
        binding.buttonAuthor.setOnClickListener {
            startActivity(Intent(this, AuthorActivity::class.java))
        }
        binding.buttonRestart.setOnClickListener { viewModel.newGame() }
        binding.buttonNewGame.setOnClickListener { viewModel.newGame() }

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
        val status = state.status
        val checkedKing = if (status == GameStatus.CHECK || status == GameStatus.CHECKMATE) {
            position.findKing(position.sideToMove)
        } else null

        for (index in 0 until 64) {
            val square = Square.fromIndex(index)
            val view = squareViews[index] ?: continue
            val piece = position.pieceAt(square)

            // Текст клетки — символ фигуры; цвет текста зависит от стороны
            view.text = piece?.let { getString(pieceGlyph(it.type)) } ?: ""
            if (piece != null) {
                view.setTextColor(
                    ContextCompat.getColor(
                        this,
                        if (piece.side == Side.WHITE) R.color.chess_piece_white else R.color.chess_piece_black
                    )
                )
            }

            // Подсветка (foreground поверх фона клетки): выбранная > король под шахом > ход > последний ход
            val overlay = when {
                square == state.selected -> R.drawable.shape_overlay_selected
                square == checkedKing -> R.drawable.shape_overlay_check
                square in state.legalTargets ->
                    if (piece != null || isEnPassantTarget(state, square)) R.drawable.shape_overlay_capture
                    else R.drawable.shape_overlay_legal
                state.lastMove?.let { square == it.from || square == it.to } == true -> R.drawable.shape_overlay_last_move
                else -> 0
            }
            view.foreground = if (overlay != 0) ContextCompat.getDrawable(this, overlay) else null
        }

        renderStatus(state)
    }

    private fun isEnPassantTarget(state: GameUiState, square: Square): Boolean =
        state.selected?.let { from ->
            state.position.legalMovesFrom(from).any { it.to == square && it.isEnPassant }
        } ?: false

    /** Строка статуса: меняем текст, цвет текста и фон панели в зависимости от ситуации. */
    private fun renderStatus(state: GameUiState) {
        val white = state.position.sideToMove == Side.WHITE
        val status = state.status

        val textRes = when (status) {
            GameStatus.ONGOING -> if (white) R.string.turn_white else R.string.turn_black
            GameStatus.CHECK -> if (white) R.string.check_white else R.string.check_black
            // В мате ходящая сторона проиграла, побеждает противоположная
            GameStatus.CHECKMATE -> if (white) R.string.checkmate_black_wins else R.string.checkmate_white_wins
            GameStatus.STALEMATE -> R.string.stalemate
            GameStatus.DRAW_INSUFFICIENT_MATERIAL -> R.string.draw_insufficient
            GameStatus.DRAW_FIFTY_MOVES -> R.string.draw_fifty
        }
        val colorRes = when (status) {
            GameStatus.ONGOING -> R.color.chess_status_normal
            GameStatus.CHECK -> R.color.chess_status_check
            else -> R.color.chess_status_gameover
        }
        val backgroundRes = when (status) {
            GameStatus.ONGOING -> R.drawable.shape_status_normal
            GameStatus.CHECK -> R.drawable.shape_status_check
            else -> R.drawable.shape_status_gameover
        }
        binding.textStatus.setText(textRes)
        binding.textStatus.setTextColor(ContextCompat.getColor(this, colorRes))
        binding.panelStatus.setBackgroundResource(backgroundRes)

        // [Требование 3] Панель окончания игры (кнопка «Новая игра») видна только когда партия завершена
        binding.panelGameOver.isVisible = status.isGameOver
    }

    private fun pieceGlyph(type: PieceType): Int = when (type) {
        PieceType.KING -> R.string.piece_king
        PieceType.QUEEN -> R.string.piece_queen
        PieceType.ROOK -> R.string.piece_rook
        PieceType.BISHOP -> R.string.piece_bishop
        PieceType.KNIGHT -> R.string.piece_knight
        PieceType.PAWN -> R.string.piece_pawn
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null // [Требование 1] освобождаем binding, чтобы не держать ссылки на View
    }

    private companion object {
        const val KEY_HINT_SHOWN = "hint_shown"
    }
}
