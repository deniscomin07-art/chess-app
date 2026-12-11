package com.komintsev.chess.engine

/**
 * Шахматная нотация:
 *  - UCI («e2e4», «e7e8q») — так ходы хранятся в БД и приходят в решениях задач Lichess;
 *  - SAN («Nf3», «exd5», «O-O», «e8=Q+») — так ходы показываются пользователю и записаны в PGN.
 */

private fun PieceType.sanLetter(): String = when (this) {
    PieceType.KING -> "K"
    PieceType.QUEEN -> "Q"
    PieceType.ROOK -> "R"
    PieceType.BISHOP -> "B"
    PieceType.KNIGHT -> "N"
    PieceType.PAWN -> ""
}

/** SAN без знаков шаха/мата (используется и для вывода, и для сравнения при разборе). */
private fun Position.sanBase(move: Move): String {
    if (move.isCastling) return if (move.to.file == 6) "O-O" else "O-O-O"
    val piece = pieceAt(move.from) ?: return move.toUci()
    val isCapture = pieceAt(move.to) != null || move.isEnPassant
    val sb = StringBuilder()
    if (piece.type == PieceType.PAWN) {
        if (isCapture) sb.append('a' + move.from.file).append('x')
        sb.append(move.to)
        move.promotion?.let { sb.append('=').append(it.sanLetter()) }
    } else {
        sb.append(piece.type.sanLetter())
        // Уточнение, если на ту же клетку может пойти другая такая же фигура (например, Nbd2)
        val rivals = legalMoves.filter {
            it.to == move.to && it.from != move.from && pieceAt(it.from)?.type == piece.type
        }
        if (rivals.isNotEmpty()) {
            when {
                rivals.none { it.from.file == move.from.file } -> sb.append('a' + move.from.file)
                rivals.none { it.from.rank == move.from.rank } -> sb.append(move.from.rank + 1)
                else -> sb.append(move.from)
            }
        }
        if (isCapture) sb.append('x')
        sb.append(move.to)
    }
    return sb.toString()
}

/** Полная запись хода в SAN (с «+» или «#»). Ход должен быть легальным в этой позиции. */
fun Position.toSan(move: Move): String {
    val after = makeMove(move)
    val suffix = when {
        after.status == GameStatus.CHECKMATE -> "#"
        after.isInCheck() -> "+"
        else -> ""
    }
    return sanBase(move) + suffix
}

/** Найти легальный ход по записи SAN. Возвращает null, если ход не найден. */
fun Position.parseSan(san: String): Move? {
    var clean = san.trim().replace(Regex("[+#!?]"), "").replace("0", "O")
    // «e8Q» -> «e8=Q» (встречается в некоторых PGN)
    Regex("^([a-h](x[a-h])?[18])([QRBN])$").matchEntire(clean)?.let {
        clean = it.groupValues[1] + "=" + it.groupValues[3]
    }
    return legalMoves.firstOrNull { sanBase(it) == clean }
}

/** Найти легальный ход по записи UCI («e2e4», «e7e8q»; рокировка «e1g1» или «e1h1»). */
fun Position.parseUci(uci: String): Move? {
    if (uci.length < 4) return null
    val from = runCatching { Square.parse(uci.substring(0, 2)) }.getOrNull() ?: return null
    var to = runCatching { Square.parse(uci.substring(2, 4)) }.getOrNull() ?: return null
    val promotion = when (uci.getOrNull(4)?.lowercaseChar()) {
        'q' -> PieceType.QUEEN
        'r' -> PieceType.ROOK
        'b' -> PieceType.BISHOP
        'n' -> PieceType.KNIGHT
        else -> null
    }
    // Вариант записи рокировки «король берёт свою ладью»
    val piece = pieceAt(from)
    val target = pieceAt(to)
    if (piece?.type == PieceType.KING && target?.type == PieceType.ROOK && target.side == piece.side) {
        to = Square.at(if (to.file == 7) 6 else 2, from.rank)!!
    }
    return legalMoves.firstOrNull { it.from == from && it.to == to && it.promotion == promotion }
}

/** Разбор текста PGN в список SAN-ходов (номера ходов, комментарии и результат отбрасываются). */
fun parsePgnMoves(pgn: String): List<String> =
    pgn.replace(Regex("\\{[^}]*\\}"), " ")          // комментарии
        .replace(Regex("\\[[^]]*\\]"), " ")          // заголовки
        .split(Regex("\\s+"))
        .map { it.replace(Regex("^\\d+\\.+"), "") } // «12.» или «12...»
        .filter { it.isNotBlank() && it !in setOf("1-0", "0-1", "1/2-1/2", "*") }
