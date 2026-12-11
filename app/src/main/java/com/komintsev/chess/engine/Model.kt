package com.komintsev.chess.engine

/** Сторона (цвет игрока). Назван Side, чтобы не путать с android.graphics.Color. */
enum class Side {
    WHITE, BLACK;

    val opposite: Side get() = if (this == WHITE) BLACK else WHITE

    /** Направление движения пешек по рангам: белые вверх (+1), чёрные вниз (-1). */
    val pawnDirection: Int get() = if (this == WHITE) 1 else -1

    /** Номер домашнего ранга (0 — это первая горизонталь, «1» в шахматной записи). */
    val homeRank: Int get() = if (this == WHITE) 0 else 7
}

/** Тип фигуры. */
enum class PieceType { KING, QUEEN, ROOK, BISHOP, KNIGHT, PAWN }

/** Фигура = тип + сторона. */
data class Piece(val type: PieceType, val side: Side)

/**
 * Клетка доски. file: 0..7 (a..h), rank: 0..7 (1..8).
 * Конструктор приватный: клетки берём через [Square.at] (кэшируются, 64 штуки).
 */
class Square private constructor(val file: Int, val rank: Int) {
    /** Индекс 0..63 для массива клеток доски. */
    val index: Int get() = rank * 8 + file

    /** Шахматное название клетки, например «e2». */
    override fun toString(): String = "${'a' + file}${rank + 1}"

    companion object {
        private val all: List<Square> = List(64) { Square(it % 8, it / 8) }

        /** Клетка по координатам или null, если координаты вне доски. */
        fun at(file: Int, rank: Int): Square? =
            if (file in 0..7 && rank in 0..7) all[rank * 8 + file] else null

        fun fromIndex(index: Int): Square = all[index]

        /** Разбор записи вида «e2». */
        fun parse(name: String): Square {
            require(name.length == 2) { "Неверное имя клетки: $name" }
            return at(name[0] - 'a', name[1] - '1') ?: throw IllegalArgumentException("Неверное имя клетки: $name")
        }
    }
}

/**
 * Ход. [promotion] — в какую фигуру превращается пешка (в игре интерфейс выбирает ферзя).
 * [isEnPassant] — взятие на проходе, [isCastling] — рокировка (ход короля на две клетки).
 */
data class Move(
    val from: Square,
    val to: Square,
    val promotion: PieceType? = null,
    val isEnPassant: Boolean = false,
    val isCastling: Boolean = false
) {
    /** Запись в формате UCI: «e2e4», «e7e8q». Так ходы хранятся в базе данных. */
    fun toUci(): String = "$from$to" + when (promotion) {
        PieceType.QUEEN -> "q"
        PieceType.ROOK -> "r"
        PieceType.BISHOP -> "b"
        PieceType.KNIGHT -> "n"
        else -> ""
    }

    override fun toString(): String = toUci()
}

/** Права на рокировку обеих сторон. */
data class CastlingRights(
    val whiteKingSide: Boolean = true,
    val whiteQueenSide: Boolean = true,
    val blackKingSide: Boolean = true,
    val blackQueenSide: Boolean = true
) {
    fun kingSide(side: Side) = if (side == Side.WHITE) whiteKingSide else blackKingSide
    fun queenSide(side: Side) = if (side == Side.WHITE) whiteQueenSide else blackQueenSide

    fun withoutSide(side: Side) =
        if (side == Side.WHITE) copy(whiteKingSide = false, whiteQueenSide = false)
        else copy(blackKingSide = false, blackQueenSide = false)

    /** Если ладья ушла со своего угла (или её взяли там) — право на соответствующую рокировку теряется. */
    fun withoutCorner(square: Square): CastlingRights = when (square.file to square.rank) {
        0 to 0 -> copy(whiteQueenSide = false)
        7 to 0 -> copy(whiteKingSide = false)
        0 to 7 -> copy(blackQueenSide = false)
        7 to 7 -> copy(blackKingSide = false)
        else -> this
    }
}

/** Состояние партии. */
enum class GameStatus {
    ONGOING,
    CHECK,
    CHECKMATE,
    STALEMATE,
    DRAW_INSUFFICIENT_MATERIAL,
    DRAW_FIFTY_MOVES;

    val isGameOver: Boolean
        get() = this == CHECKMATE || this == STALEMATE ||
            this == DRAW_INSUFFICIENT_MATERIAL || this == DRAW_FIFTY_MOVES
}
