package com.komintsev.chess.data.repository

import com.komintsev.chess.data.local.GameDao
import com.komintsev.chess.data.local.GameEntity
import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.domain.model.SavedGame
import com.komintsev.chess.domain.repository.GameRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GameRepositoryImpl(private val gameDao: GameDao) : GameRepository {

    override fun observeGames(ownerUserId: Long): Flow<List<SavedGame>> =
        gameDao.observeByOwner(ownerUserId).map { list -> list.map { it.toDomain() } }

    override fun observeGame(id: Long): Flow<SavedGame?> =
        gameDao.observeById(id).map { it?.toDomain() }

    override suspend fun saveGame(game: SavedGame): Long = gameDao.insert(game.toEntity())

    override suspend fun updateGame(game: SavedGame) = gameDao.update(game.toEntity())

    override suspend fun deleteGame(id: Long) = gameDao.deleteById(id)
}

/* Преобразования Entity <-> доменная модель */

private fun GameEntity.toDomain() = SavedGame(
    id = id,
    ownerUserId = ownerUserId,
    whitePlayer = whitePlayer,
    blackPlayer = blackPlayer,
    result = GameResult.valueOf(result),
    endReason = EndReason.valueOf(endReason),
    playedAt = playedAt,
    moves = if (moves.isBlank()) emptyList() else moves.split(" "),
    title = title,
    note = note
)

private fun SavedGame.toEntity() = GameEntity(
    id = id,
    ownerUserId = ownerUserId,
    whitePlayer = whitePlayer,
    blackPlayer = blackPlayer,
    result = result.name,
    endReason = endReason.name,
    playedAt = playedAt,
    moves = moves.joinToString(" "),
    moveCount = moves.size,
    title = title,
    note = note
)
