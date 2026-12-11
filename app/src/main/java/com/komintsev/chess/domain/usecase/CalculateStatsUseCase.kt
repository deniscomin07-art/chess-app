package com.komintsev.chess.domain.usecase

import com.komintsev.chess.domain.model.PlayerStats
import com.komintsev.chess.domain.model.SavedGame

/** Статистика игрока по его имени: победа — если он победитель партии (неважно, белыми или чёрными). */
class CalculateStatsUseCase {

    operator fun invoke(games: List<SavedGame>, playerName: String): PlayerStats {
        var wins = 0
        var losses = 0
        var draws = 0
        for (game in games) {
            val winner = game.winnerName
            when {
                winner == null -> draws++
                winner.equals(playerName, ignoreCase = true) -> wins++
                else -> losses++
            }
        }
        return PlayerStats(gamesPlayed = games.size, wins = wins, losses = losses, draws = draws)
    }
}
