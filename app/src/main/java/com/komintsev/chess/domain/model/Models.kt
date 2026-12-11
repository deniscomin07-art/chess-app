package com.komintsev.chess.domain.model

/** Зарегистрированный пользователь (без пароля — пароль хранится только в виде хэша в БД). */
data class User(val id: Long, val login: String)

/** Текущая сессия: кто вошёл в приложение. Гость имеет id = [GUEST_USER_ID]. */
data class Session(val userId: Long, val name: String, val isGuest: Boolean) {
    companion object {
        const val GUEST_USER_ID = -1L
    }
}

/** Итог партии. */
enum class GameResult { WHITE_WIN, BLACK_WIN, DRAW }

/** Причина окончания партии. */
enum class EndReason { CHECKMATE, STALEMATE, INSUFFICIENT_MATERIAL, FIFTY_MOVES, RESIGNATION, AGREEMENT }

/** Сохранённая партия (доменная модель, не зависит от Room). */
data class SavedGame(
    val id: Long = 0,
    val ownerUserId: Long,
    val whitePlayer: String,
    val blackPlayer: String,
    val result: GameResult,
    val endReason: EndReason,
    val playedAt: Long,
    /** Ходы в нотации UCI («e2e4»). */
    val moves: List<String>,
    val title: String = "",
    val note: String = ""
) {
    val moveCount: Int get() = moves.size

    /** Имя победителя или null при ничьей. */
    val winnerName: String?
        get() = when (result) {
            GameResult.WHITE_WIN -> whitePlayer
            GameResult.BLACK_WIN -> blackPlayer
            GameResult.DRAW -> null
        }
}

/** Фильтр по результату на экране истории. */
enum class ResultFilter { ALL, WHITE, BLACK, DRAW }

/** Порядок сортировки на экране истории. */
enum class SortOrder { DATE_DESC, DATE_ASC, MOVES_DESC, MOVES_ASC }

/** Настройки приложения. */
data class AppSettings(
    val whiteName: String,
    val blackName: String,
    val darkTheme: Boolean,
    val reminderEnabled: Boolean,
    val reminderHour: Int,
    val reminderMinute: Int
)

/** Статистика игрока для профиля. */
data class PlayerStats(val gamesPlayed: Int, val wins: Int, val losses: Int, val draws: Int)

/** Задача дня (доменная модель). */
data class DailyPuzzle(
    val id: String,
    val rating: Int,
    val plays: Int,
    /** Партия до момента задачи (SAN-ходы через пробел). */
    val pgn: String,
    /** Номер полухода (с 0), на котором начинается задача. */
    val initialPly: Int,
    /** Решение — ходы в UCI: ход игрока, ответ соперника, ход игрока… */
    val solution: List<String>,
    val themes: List<String>,
    /** FEN позиции задачи (запасной вариант, если PGN не разобрался). */
    val fen: String?,
    val solved: Boolean = false
)

/** Результат загрузки задачи: [fromCache] = true, если сеть недоступна и показана сохранённая задача. */
data class PuzzleLoadResult(val puzzle: DailyPuzzle, val fromCache: Boolean)
