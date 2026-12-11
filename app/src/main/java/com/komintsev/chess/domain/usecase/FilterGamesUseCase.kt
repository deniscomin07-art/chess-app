package com.komintsev.chess.domain.usecase

import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.domain.model.ResultFilter
import com.komintsev.chess.domain.model.SavedGame
import com.komintsev.chess.domain.model.SortOrder

/** Поиск по имени игрока, фильтр по результату и сортировка списка партий (чистая функция — легко тестировать). */
class FilterGamesUseCase {

    operator fun invoke(
        games: List<SavedGame>,
        query: String,
        filter: ResultFilter,
        sort: SortOrder
    ): List<SavedGame> {
        val q = query.trim()
        return games
            .filter { q.isEmpty() || it.whitePlayer.contains(q, ignoreCase = true) || it.blackPlayer.contains(q, ignoreCase = true) }
            .filter {
                when (filter) {
                    ResultFilter.ALL -> true
                    ResultFilter.WHITE -> it.result == GameResult.WHITE_WIN
                    ResultFilter.BLACK -> it.result == GameResult.BLACK_WIN
                    ResultFilter.DRAW -> it.result == GameResult.DRAW
                }
            }
            .let { list ->
                when (sort) {
                    SortOrder.DATE_DESC -> list.sortedByDescending { it.playedAt }
                    SortOrder.DATE_ASC -> list.sortedBy { it.playedAt }
                    SortOrder.MOVES_DESC -> list.sortedWith(compareByDescending<SavedGame> { it.moveCount }.thenByDescending { it.playedAt })
                    SortOrder.MOVES_ASC -> list.sortedWith(compareBy<SavedGame> { it.moveCount }.thenByDescending { it.playedAt })
                }
            }
    }
}
