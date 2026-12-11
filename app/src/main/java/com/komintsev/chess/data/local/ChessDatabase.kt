package com.komintsev.chess.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** База данных Room: три таблицы — users, games, puzzles. */
@Database(
    entities = [UserEntity::class, GameEntity::class, PuzzleEntity::class],
    version = 1,
    exportSchema = true
)
abstract class ChessDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun gameDao(): GameDao
    abstract fun puzzleDao(): PuzzleDao

    companion object {
        private const val DB_NAME = "chess.db"

        fun create(context: Context): ChessDatabase =
            Room.databaseBuilder(context, ChessDatabase::class.java, DB_NAME).build()
    }
}
