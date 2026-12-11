package com.komintsev.chess.engine

/**
 * Шахматная позиция — чистый Kotlin, без зависимостей от Android.
 * Объект неизменяемый: [makeMove] возвращает НОВУЮ позицию.
 *
 * Реализовано: генерация легальных ходов, шах, мат, пат, рокировка,
 * взятие на проходе, превращение пешки (в игре — в ферзя), ничья (недостаток материала, правило 50 ходов).
 */
class Position private constructor(
    private val cells: Array<Piece?>,
    val sideToMove: Side,
    val castlingRights: CastlingRights,
    /** Клетка, «перепрыгнутая» пешкой при двойном ходе (для взятия на проходе). */
    val enPassantTarget: Square?,
    val halfmoveClock: Int,
    val fullmoveNumber: Int
) {

    fun pieceAt(square: Square): Piece? = cells[square.index]

    /** Все легальные ходы стороны, которая ходит. */
    val legalMoves: List<Move> by lazy {
        val side = sideToMove
        pseudoLegalMoves().filter { !applyMove(it).isInCheck(side) }
    }

    fun legalMovesFrom(square: Square): List<Move> = legalMoves.filter { it.from == square }

    /** Стоит ли король стороны [side] под шахом. */
    fun isInCheck(side: Side = sideToMove): Boolean {
        val king = findKing(side) ?: return false
        return isSquareAttacked(king, side.opposite)
    }

    /** Итоговое состояние партии для стороны, которая ходит. */
    val status: GameStatus by lazy {
        val inCheck = isInCheck()
        when {
            legalMoves.isEmpty() -> if (inCheck) GameStatus.CHECKMATE else GameStatus.STALEMATE
            isInsufficientMaterial() -> GameStatus.DRAW_INSUFFICIENT_MATERIAL
            halfmoveClock >= 100 -> GameStatus.DRAW_FIFTY_MOVES
            inCheck -> GameStatus.CHECK
            else -> GameStatus.ONGOING
        }
    }

    /**
     * Сделать ход (он должен быть легальным) и получить новую позицию.
     * Тексты исключений движка — технические сообщения для разработчика (на экран не выводятся),
     * поэтому они не вынесены в strings.xml: движок — чистый Kotlin без доступа к ресурсам Android.
     */
    fun makeMove(move: Move): Position {
        require(move in legalMoves) { "Illegal move: $move" }
        return applyMove(move)
    }

    fun findKing(side: Side): Square? {
        for (i in 0 until 64) {
            val p = cells[i]
            if (p != null && p.type == PieceType.KING && p.side == side) return Square.fromIndex(i)
        }
        return null
    }

    /** Атакует ли сторона [by] клетку [target] (без учёта связок — для проверки шаха этого достаточно). */
    fun isSquareAttacked(target: Square, by: Side): Boolean {
        // Пешки: пешка стороны by стоит на ранг «позади» цели относительно своего движения
        val pawnRank = target.rank - by.pawnDirection
        for (df in intArrayOf(-1, 1)) {
            val sq = Square.at(target.file + df, pawnRank) ?: continue
            val p = cells[sq.index]
            if (p != null && p.side == by && p.type == PieceType.PAWN) return true
        }
        // Кони
        for ((df, dr) in KNIGHT_OFFSETS) {
            val sq = Square.at(target.file + df, target.rank + dr) ?: continue
            val p = cells[sq.index]
            if (p != null && p.side == by && p.type == PieceType.KNIGHT) return true
        }
        // Король
        for ((df, dr) in KING_OFFSETS) {
            val sq = Square.at(target.file + df, target.rank + dr) ?: continue
            val p = cells[sq.index]
            if (p != null && p.side == by && p.type == PieceType.KING) return true
        }
        // Скользящие фигуры: ладья/ферзь по прямым, слон/ферзь по диагоналям
        if (rayAttacked(target, by, ROOK_DIRS, PieceType.ROOK)) return true
        if (rayAttacked(target, by, BISHOP_DIRS, PieceType.BISHOP)) return true
        return false
    }

    private fun rayAttacked(
        target: Square, by: Side, dirs: List<Pair<Int, Int>>, slider: PieceType
    ): Boolean {
        for ((df, dr) in dirs) {
            var f = target.file + df
            var r = target.rank + dr
            while (true) {
                val sq = Square.at(f, r) ?: break
                val p = cells[sq.index]
                if (p != null) {
                    if (p.side == by && (p.type == slider || p.type == PieceType.QUEEN)) return true
                    break // луч упёрся в фигуру
                }
                f += df
                r += dr
            }
        }
        return false
    }

    // ---------------------------------------------------------------- генерация ходов

    /** Псевдолегальные ходы: по правилам фигур, но без проверки, что свой король остаётся под шахом. */
    private fun pseudoLegalMoves(): List<Move> {
        val moves = ArrayList<Move>(64)
        for (i in 0 until 64) {
            val piece = cells[i] ?: continue
            if (piece.side != sideToMove) continue
            val from = Square.fromIndex(i)
            when (piece.type) {
                PieceType.PAWN -> pawnMoves(from, piece, moves)
                PieceType.KNIGHT -> stepMoves(from, piece, KNIGHT_OFFSETS, moves)
                PieceType.KING -> {
                    stepMoves(from, piece, KING_OFFSETS, moves)
                    castlingMoves(from, piece, moves)
                }
                PieceType.BISHOP -> slideMoves(from, piece, BISHOP_DIRS, moves)
                PieceType.ROOK -> slideMoves(from, piece, ROOK_DIRS, moves)
                PieceType.QUEEN -> {
                    slideMoves(from, piece, ROOK_DIRS, moves)
                    slideMoves(from, piece, BISHOP_DIRS, moves)
                }
            }
        }
        return moves
    }

    private fun stepMoves(from: Square, piece: Piece, offsets: List<Pair<Int, Int>>, out: MutableList<Move>) {
        for ((df, dr) in offsets) {
            val to = Square.at(from.file + df, from.rank + dr) ?: continue
            val target = cells[to.index]
            if (target == null || target.side != piece.side) out.add(Move(from, to))
        }
    }

    private fun slideMoves(from: Square, piece: Piece, dirs: List<Pair<Int, Int>>, out: MutableList<Move>) {
        for ((df, dr) in dirs) {
            var f = from.file + df
            var r = from.rank + dr
            while (true) {
                val to = Square.at(f, r) ?: break
                val target = cells[to.index]
                if (target == null) {
                    out.add(Move(from, to))
                } else {
                    if (target.side != piece.side) out.add(Move(from, to)) // взятие
                    break
                }
                f += df
                r += dr
            }
        }
    }

    private fun pawnMoves(from: Square, piece: Piece, out: MutableList<Move>) {
        val dir = piece.side.pawnDirection
        val startRank = if (piece.side == Side.WHITE) 1 else 6
        val lastRank = piece.side.opposite.homeRank

        fun add(to: Square, enPassant: Boolean = false) {
            if (to.rank == lastRank) {
                // Превращение: генерируем все 4 варианта (нужно для разбора партий/задач Lichess).
                // В игре интерфейс всегда выбирает ферзя (см. GameViewModel).
                for (type in PROMOTION_TYPES) out.add(Move(from, to, promotion = type))
            } else {
                out.add(Move(from, to, isEnPassant = enPassant))
            }
        }

        // Ход вперёд на одну и на две клетки
        val one = Square.at(from.file, from.rank + dir)
        if (one != null && cells[one.index] == null) {
            add(one)
            if (from.rank == startRank) {
                val two = Square.at(from.file, from.rank + 2 * dir)
                if (two != null && cells[two.index] == null) add(two)
            }
        }
        // Взятия по диагонали и взятие на проходе
        for (df in intArrayOf(-1, 1)) {
            val to = Square.at(from.file + df, from.rank + dir) ?: continue
            val target = cells[to.index]
            if (target != null && target.side != piece.side) add(to)
            else if (target == null && to == enPassantTarget) add(to, enPassant = true)
        }
    }

    private fun castlingMoves(from: Square, king: Piece, out: MutableList<Move>) {
        val side = king.side
        val rank = side.homeRank
        if (from.file != 4 || from.rank != rank) return
        val enemy = side.opposite
        // Рокировка невозможна, если король под шахом
        if (isSquareAttacked(from, enemy)) return

        fun isOwnRook(file: Int): Boolean {
            val p = cells[rank * 8 + file]
            return p != null && p.type == PieceType.ROOK && p.side == side
        }
        fun empty(file: Int) = cells[rank * 8 + file] == null
        fun safe(file: Int) = !isSquareAttacked(Square.at(file, rank)!!, enemy)

        // Короткая: f и g свободны, король не проходит через атакованные клетки
        if (castlingRights.kingSide(side) && isOwnRook(7) && empty(5) && empty(6) && safe(5) && safe(6)) {
            out.add(Move(from, Square.at(6, rank)!!, isCastling = true))
        }
        // Длинная: b, c, d свободны; король проходит d и c (клетка b может быть под боем)
        if (castlingRights.queenSide(side) && isOwnRook(0) && empty(1) && empty(2) && empty(3) &&
            safe(3) && safe(2)
        ) {
            out.add(Move(from, Square.at(2, rank)!!, isCastling = true))
        }
    }

    // ---------------------------------------------------------------- выполнение хода

    /** Выполняет ход без проверки легальности (внутреннее использование). */
    private fun applyMove(move: Move): Position {
        val newCells = cells.copyOf()
        val piece = cells[move.from.index]!!
        val captured = cells[move.to.index]
        var rights = castlingRights

        newCells[move.from.index] = null
        newCells[move.to.index] = if (move.promotion != null) Piece(move.promotion, piece.side) else piece

        // Взятие на проходе: убираем пешку соперника, стоящую рядом, а не на клетке назначения
        if (move.isEnPassant) {
            newCells[Square.at(move.to.file, move.from.rank)!!.index] = null
        }
        // Рокировка: переставляем ладью
        if (move.isCastling) {
            val rank = move.from.rank
            val (rookFrom, rookTo) = if (move.to.file == 6) 7 to 5 else 0 to 3
            newCells[rank * 8 + rookTo] = newCells[rank * 8 + rookFrom]
            newCells[rank * 8 + rookFrom] = null
        }

        // Обновляем права на рокировку
        if (piece.type == PieceType.KING) rights = rights.withoutSide(piece.side)
        rights = rights.withoutCorner(move.from).withoutCorner(move.to)

        // Двойной ход пешки открывает возможность взятия на проходе
        val newEnPassant =
            if (piece.type == PieceType.PAWN && kotlin.math.abs(move.to.rank - move.from.rank) == 2)
                Square.at(move.from.file, (move.from.rank + move.to.rank) / 2)
            else null

        // Счётчик полуходов для правила 50 ходов сбрасывается при взятии и ходе пешкой
        val resetClock = captured != null || move.isEnPassant || piece.type == PieceType.PAWN
        return Position(
            cells = newCells,
            sideToMove = sideToMove.opposite,
            castlingRights = rights,
            enPassantTarget = newEnPassant,
            halfmoveClock = if (resetClock) 0 else halfmoveClock + 1,
            fullmoveNumber = if (sideToMove == Side.BLACK) fullmoveNumber + 1 else fullmoveNumber
        )
    }

    private fun isInsufficientMaterial(): Boolean {
        var knights = 0
        var bishops = 0
        for (p in cells) {
            if (p == null || p.type == PieceType.KING) continue
            when (p.type) {
                PieceType.KNIGHT -> knights++
                PieceType.BISHOP -> bishops++
                else -> return false // есть пешка, ладья или ферзь — мат возможен
            }
        }
        // Король против короля, либо король + один конь/слон против короля
        return knights + bishops <= 1
    }

    // ---------------------------------------------------------------- FEN

    /** Запись позиции в формате FEN (удобно для тестов и отладки). */
    fun toFen(): String {
        val sb = StringBuilder()
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0..7) {
                val p = cells[rank * 8 + file]
                if (p == null) {
                    empty++
                } else {
                    if (empty > 0) { sb.append(empty); empty = 0 }
                    sb.append(pieceToChar(p))
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        sb.append(' ').append(if (sideToMove == Side.WHITE) 'w' else 'b').append(' ')
        val c = castlingRights
        val castling = buildString {
            if (c.whiteKingSide) append('K')
            if (c.whiteQueenSide) append('Q')
            if (c.blackKingSide) append('k')
            if (c.blackQueenSide) append('q')
        }
        sb.append(castling.ifEmpty { "-" }).append(' ')
        sb.append(enPassantTarget?.toString() ?: "-").append(' ')
        sb.append(halfmoveClock).append(' ').append(fullmoveNumber)
        return sb.toString()
    }

    companion object {
        const val INITIAL_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        private val KNIGHT_OFFSETS = listOf(
            1 to 2, 2 to 1, 2 to -1, 1 to -2, -1 to -2, -2 to -1, -2 to 1, -1 to 2
        )
        private val KING_OFFSETS = listOf(
            1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1
        )
        private val ROOK_DIRS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        private val BISHOP_DIRS = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
        private val PROMOTION_TYPES = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)

        /** Начальная расстановка. */
        fun initial(): Position = fromFen(INITIAL_FEN)

        /** Создать позицию из FEN. */
        fun fromFen(fen: String): Position {
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.size >= 4) { "Invalid FEN: $fen" }
            val cells = arrayOfNulls<Piece>(64)
            val rows = parts[0].split('/')
            require(rows.size == 8) { "Invalid FEN: $fen" }
            for ((i, row) in rows.withIndex()) {
                val rank = 7 - i
                var file = 0
                for (ch in row) {
                    if (ch.isDigit()) {
                        file += ch - '0'
                    } else {
                        cells[rank * 8 + file] = charToPiece(ch)
                        file++
                    }
                }
                require(file == 8) { "Invalid FEN: $fen" }
            }
            val side = if (parts[1] == "w") Side.WHITE else Side.BLACK
            val castling = parts[2]
            val rights = CastlingRights(
                whiteKingSide = 'K' in castling,
                whiteQueenSide = 'Q' in castling,
                blackKingSide = 'k' in castling,
                blackQueenSide = 'q' in castling
            )
            val ep = if (parts[3] == "-") null else Square.parse(parts[3])
            val half = parts.getOrNull(4)?.toIntOrNull() ?: 0
            val full = parts.getOrNull(5)?.toIntOrNull() ?: 1
            return Position(cells, side, rights, ep, half, full)
        }

        private fun pieceToChar(p: Piece): Char {
            val ch = when (p.type) {
                PieceType.KING -> 'k'
                PieceType.QUEEN -> 'q'
                PieceType.ROOK -> 'r'
                PieceType.BISHOP -> 'b'
                PieceType.KNIGHT -> 'n'
                PieceType.PAWN -> 'p'
            }
            return if (p.side == Side.WHITE) ch.uppercaseChar() else ch
        }

        private fun charToPiece(ch: Char): Piece {
            val side = if (ch.isUpperCase()) Side.WHITE else Side.BLACK
            val type = when (ch.lowercaseChar()) {
                'k' -> PieceType.KING
                'q' -> PieceType.QUEEN
                'r' -> PieceType.ROOK
                'b' -> PieceType.BISHOP
                'n' -> PieceType.KNIGHT
                'p' -> PieceType.PAWN
                else -> throw IllegalArgumentException("Unknown piece in FEN: $ch")
            }
            return Piece(type, side)
        }
    }
}
