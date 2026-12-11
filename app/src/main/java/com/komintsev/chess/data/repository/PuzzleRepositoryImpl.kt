package com.komintsev.chess.data.repository

import com.komintsev.chess.data.local.PuzzleDao
import com.komintsev.chess.data.local.PuzzleEntity
import com.komintsev.chess.data.remote.DailyPuzzleDto
import com.komintsev.chess.data.remote.LichessApi
import com.komintsev.chess.domain.model.DailyPuzzle
import com.komintsev.chess.domain.model.PuzzleLoadResult
import com.komintsev.chess.domain.repository.PuzzleRepository
import kotlinx.coroutines.CancellationException

/**
 * Задача дня: сначала пробуем сеть (Retrofit), результат кладём в Room.
 * Если сети нет — отдаём последнюю сохранённую задачу (fromCache = true).
 * Если и кэша нет — пробрасываем ошибку (экран покажет «Повторить»).
 */
class PuzzleRepositoryImpl(
    private val api: LichessApi,
    private val puzzleDao: PuzzleDao
) : PuzzleRepository {

    override suspend fun getDailyPuzzle(): PuzzleLoadResult {
        return try {
            val dto = api.getDailyPuzzle()
            val solvedBefore = puzzleDao.getById(dto.puzzle.id)?.solved ?: false
            val entity = dto.toEntity(solvedBefore)
            puzzleDao.upsert(entity)
            puzzleDao.deleteAllExcept(entity.id)
            PuzzleLoadResult(entity.toDomain(), fromCache = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cached = puzzleDao.latest() ?: throw e
            PuzzleLoadResult(cached.toDomain(), fromCache = true)
        }
    }

    override suspend fun markSolved(id: String) = puzzleDao.markSolved(id)
}

fun DailyPuzzleDto.toEntity(solved: Boolean = false) = PuzzleEntity(
    id = puzzle.id,
    rating = puzzle.rating,
    plays = puzzle.plays,
    pgn = game.pgn,
    initialPly = puzzle.initialPly,
    solution = puzzle.solution.joinToString(" "),
    themes = puzzle.themes.joinToString(","),
    fen = puzzle.fen,
    fetchedAt = System.currentTimeMillis(),
    solved = solved
)

fun PuzzleEntity.toDomain() = DailyPuzzle(
    id = id,
    rating = rating,
    plays = plays,
    pgn = pgn,
    initialPly = initialPly,
    solution = solution.split(" ").filter { it.isNotBlank() },
    themes = themes.split(",").filter { it.isNotBlank() },
    fen = fen,
    solved = solved
)
