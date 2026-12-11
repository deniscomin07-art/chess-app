package com.komintsev.chess.ui.common

import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ItemBoardRowBinding
import com.komintsev.chess.databinding.ItemSquareBinding
import com.komintsev.chess.engine.Move
import com.komintsev.chess.engine.PieceType
import com.komintsev.chess.engine.Position
import com.komintsev.chess.engine.Side
import com.komintsev.chess.engine.Square

/** Что подсветить на доске. */
data class BoardHighlights(
    val selected: Square? = null,
    val targets: Set<Square> = emptySet(),
    val lastMove: Move? = null,
    val checkSquare: Square? = null,
    val hintSquare: Square? = null
)

/**
 * Доска, переиспользуемая на экранах «Игра», «Детали партии» и «Задача дня».
 * [Требование 2] Строится как вертикальный LinearLayout ([container]) из 8 горизонтальных
 * LinearLayout (item_board_row.xml), в каждом по 8 клеток (item_square.xml).
 *
 * @param onSquareClick если null — доска только для просмотра (без нажатий).
 */
class ChessBoardBinder(
    private val container: LinearLayout,
    private val onSquareClick: ((Square) -> Unit)? = null
) {
    private val context = container.context

    /** Клетки по позициям на экране: slot = row * 8 + col (row 0 — верхний ряд). */
    private val slots = arrayOfNulls<TextView>(64)

    /** Перевёрнутая доска (чёрные внизу) — нужна, когда в задаче играем за чёрных. */
    var flipped: Boolean = false

    private val glyphs: Map<PieceType, String> = mapOf(
        PieceType.KING to context.getString(R.string.piece_king),
        PieceType.QUEEN to context.getString(R.string.piece_queen),
        PieceType.ROOK to context.getString(R.string.piece_rook),
        PieceType.BISHOP to context.getString(R.string.piece_bishop),
        PieceType.KNIGHT to context.getString(R.string.piece_knight),
        PieceType.PAWN to context.getString(R.string.piece_pawn)
    )

    init {
        build()
    }

    private fun build() {
        val inflater = LayoutInflater.from(context)
        container.removeAllViews()
        for (row in 0..7) {
            val rowBinding = ItemBoardRowBinding.inflate(inflater, container, false)
            for (col in 0..7) {
                val view = ItemSquareBinding.inflate(inflater, rowBinding.root, false).root
                // Цвет клетки не зависит от переворота доски: a1 всегда тёмная
                view.setBackgroundResource(
                    if ((row + col) % 2 == 1) R.drawable.shape_square_dark else R.drawable.shape_square_light
                )
                onSquareClick?.let { click ->
                    // [Требование 3] Нажатие на клетку -> ViewModel -> перерисовка доски и статуса
                    view.setOnClickListener { click(squareAt(row, col)) }
                } ?: run { view.isClickable = false }
                slots[row * 8 + col] = view
                rowBinding.root.addView(view)
            }
            container.addView(rowBinding.root)
        }
    }

    private fun squareAt(row: Int, col: Int): Square =
        if (!flipped) Square.at(col, 7 - row)!! else Square.at(7 - col, row)!!

    /** Отрисовать позицию: символы фигур, их цвет и подсветку клеток. */
    fun render(position: Position, highlights: BoardHighlights = BoardHighlights()) {
        val whiteColor = ContextCompat.getColor(context, R.color.chess_piece_white)
        val blackColor = ContextCompat.getColor(context, R.color.chess_piece_black)
        val selectedPiece = highlights.selected?.let { position.pieceAt(it) }

        for (row in 0..7) for (col in 0..7) {
            val view = slots[row * 8 + col] ?: continue
            val square = squareAt(row, col)
            val piece = position.pieceAt(square)

            view.text = piece?.let { glyphs[it.type] } ?: ""
            if (piece != null) view.setTextColor(if (piece.side == Side.WHITE) whiteColor else blackColor)

            val isCaptureTarget = piece != null ||
                (square == position.enPassantTarget && selectedPiece?.type == PieceType.PAWN)
            // Подсветка (foreground поверх фона клетки), по приоритету
            val overlay = when {
                square == highlights.selected -> R.drawable.shape_overlay_selected
                square == highlights.hintSquare -> R.drawable.shape_overlay_hint
                square == highlights.checkSquare -> R.drawable.shape_overlay_check
                square in highlights.targets ->
                    if (isCaptureTarget) R.drawable.shape_overlay_capture else R.drawable.shape_overlay_legal
                highlights.lastMove?.let { square == it.from || square == it.to } == true ->
                    R.drawable.shape_overlay_last_move
                else -> 0
            }
            view.foreground = if (overlay != 0) ContextCompat.getDrawable(context, overlay) else null
        }
    }
}
