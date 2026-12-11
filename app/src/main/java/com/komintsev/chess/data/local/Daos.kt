package com.komintsev.chess.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    /** ABORT: при совпадении логина (уникальный индекс) будет исключение. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity): Long

    @Query("SELECT * FROM users WHERE login = :login COLLATE NOCASE LIMIT 1")
    suspend fun findByLogin(login: String): UserEntity?
}

/** CRUD для партий: Create (insert), Read (observe*), Update (update), Delete (deleteById). */
@Dao
interface GameDao {
    @Insert
    suspend fun insert(game: GameEntity): Long

    @Update
    suspend fun update(game: GameEntity)

    @Delete
    suspend fun delete(game: GameEntity)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM games WHERE owner_user_id = :ownerId ORDER BY played_at DESC")
    fun observeByOwner(ownerId: Long): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE id = :id")
    fun observeById(id: Long): Flow<GameEntity?>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getById(id: Long): GameEntity?
}

@Dao
interface PuzzleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(puzzle: PuzzleEntity)

    @Query("SELECT * FROM puzzles WHERE id = :id")
    suspend fun getById(id: String): PuzzleEntity?

    @Query("SELECT * FROM puzzles ORDER BY fetched_at DESC LIMIT 1")
    suspend fun latest(): PuzzleEntity?

    /** Храним только последнюю задачу. */
    @Query("DELETE FROM puzzles WHERE id != :keepId")
    suspend fun deleteAllExcept(keepId: String)

    @Query("UPDATE puzzles SET solved = 1 WHERE id = :id")
    suspend fun markSolved(id: String)
}
