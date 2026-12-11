package com.komintsev.chess.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.komintsev.chess.data.local.ChessDatabase
import com.komintsev.chess.data.local.GameEntity
import com.komintsev.chess.data.local.UserEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Инструментальный тест Room (запускается на эмуляторе/устройстве: Run 'ChessDatabaseTest'). */
@RunWith(AndroidJUnit4::class)
class ChessDatabaseTest {

    private lateinit var db: ChessDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ChessDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun user_findByLogin_ignoresCase() = runTest {
        db.userDao().insert(UserEntity(login = "Denis", passwordHash = "h", salt = "s", createdAt = 0))
        assertNotNull(db.userDao().findByLogin("denis"))
        assertNull(db.userDao().findByLogin("ivan"))
    }

    @Test
    fun game_crud() = runTest {
        val dao = db.gameDao()
        val id = dao.insert(
            GameEntity(
                ownerUserId = 1, whitePlayer = "A", blackPlayer = "B", result = "DRAW",
                endReason = "AGREEMENT", playedAt = 1, moves = "e2e4 e7e5", moveCount = 2
            )
        )
        val saved = dao.getById(id)!!
        dao.update(saved.copy(note = "заметка"))
        assertEquals("заметка", dao.observeById(id).first()?.note)
        assertEquals(1, dao.observeByOwner(1).first().size)
        dao.deleteById(id)
        assertTrue(dao.observeByOwner(1).first().isEmpty())
    }
}
