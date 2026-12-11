package com.komintsev.chess.domain.usecase

import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.domain.model.SavedGame
import com.komintsev.chess.domain.model.Session
import com.komintsev.chess.domain.repository.GameRepository
import com.komintsev.chess.domain.repository.SessionRepository

/** Сохраняет завершённую партию в историю текущего пользователя (или гостя). Возвращает id записи. */
class SaveGameUseCase(
    private val gameRepository: GameRepository,
    private val sessionRepository: SessionRepository,
    private val clock: () -> Long = System::currentTimeMillis
) {
    suspend operator fun invoke(
        whitePlayer: String,
        blackPlayer: String,
        result: GameResult,
        reason: EndReason,
        movesUci: List<String>
    ): Long {
        val ownerId = sessionRepository.currentSession()?.userId ?: Session.GUEST_USER_ID
        val game = SavedGame(
            ownerUserId = ownerId,
            whitePlayer = whitePlayer,
            blackPlayer = blackPlayer,
            result = result,
            endReason = reason,
            playedAt = clock(),
            moves = movesUci
        )
        return gameRepository.saveGame(game)
    }
}
