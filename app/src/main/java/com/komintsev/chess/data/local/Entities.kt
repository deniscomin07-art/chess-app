package com.komintsev.chess.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Таблица users: зарегистрированные пользователи. Пароль хранится как SHA-256(соль + пароль). */
@Entity(tableName = "users", indices = [Index(value = ["login"], unique = true)])
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val login: String,
    @ColumnInfo(name = "password_hash") val passwordHash: String,
    val salt: String,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/** Таблица games: сохранённые партии. owner_user_id = -1 — партии гостя. */
@Entity(tableName = "games", indices = [Index(value = ["owner_user_id"])])
data class GameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "owner_user_id") val ownerUserId: Long,
    @ColumnInfo(name = "white_player") val whitePlayer: String,
    @ColumnInfo(name = "black_player") val blackPlayer: String,
    /** WHITE_WIN / BLACK_WIN / DRAW */
    val result: String,
    /** CHECKMATE / STALEMATE / RESIGNATION / … */
    @ColumnInfo(name = "end_reason") val endReason: String,
    @ColumnInfo(name = "played_at") val playedAt: Long,
    /** Ходы в UCI через пробел: «e2e4 e7e5 …» */
    val moves: String,
    @ColumnInfo(name = "move_count") val moveCount: Int,
    val title: String = "",
    val note: String = ""
)

/** Таблица puzzles: кэш последней задачи дня (для работы без интернета). */
@Entity(tableName = "puzzles")
data class PuzzleEntity(
    @PrimaryKey val id: String,
    val rating: Int,
    val plays: Int,
    val pgn: String,
    @ColumnInfo(name = "initial_ply") val initialPly: Int,
    /** Решение в UCI через пробел */
    val solution: String,
    /** Темы через запятую */
    val themes: String,
    val fen: String?,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
    val solved: Boolean = false
)
