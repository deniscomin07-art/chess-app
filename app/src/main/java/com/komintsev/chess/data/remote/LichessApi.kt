package com.komintsev.chess.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.GET

/** Публичный API Lichess (ключ не нужен). Документация: https://lichess.org/api#tag/Puzzles */
interface LichessApi {
    @GET("api/puzzle/daily")
    suspend fun getDailyPuzzle(): DailyPuzzleDto

    companion object {
        const val BASE_URL = "https://lichess.org/"
    }
}

/* DTO — точное отражение JSON-ответа. Лишние поля игнорируются (ignoreUnknownKeys). */

@Serializable
data class DailyPuzzleDto(val game: PuzzleGameDto, val puzzle: PuzzleDto)

@Serializable
data class PuzzleGameDto(
    val id: String,
    val pgn: String,
    val players: List<PuzzlePlayerDto> = emptyList()
)

@Serializable
data class PuzzlePlayerDto(val name: String = "", val color: String = "", val rating: Int? = null)

@Serializable
data class PuzzleDto(
    val id: String,
    val rating: Int,
    val plays: Int = 0,
    val solution: List<String>,
    val themes: List<String> = emptyList(),
    val initialPly: Int,
    val fen: String? = null
)
