package com.komintsev.chess.data.repository

import com.komintsev.chess.data.local.UserDao
import com.komintsev.chess.data.local.UserEntity
import com.komintsev.chess.domain.model.User
import com.komintsev.chess.domain.repository.RegisterResult
import com.komintsev.chess.domain.repository.UserRepository
import com.komintsev.chess.domain.security.PasswordHasher

class UserRepositoryImpl(
    private val userDao: UserDao,
    private val hasher: PasswordHasher
) : UserRepository {

    override suspend fun register(login: String, password: String): RegisterResult {
        val clean = login.trim()
        if (userDao.findByLogin(clean) != null) return RegisterResult.LoginTaken
        val salt = hasher.generateSalt()
        val entity = UserEntity(
            login = clean,
            passwordHash = hasher.hash(password, salt),
            salt = salt,
            createdAt = System.currentTimeMillis()
        )
        val id = userDao.insert(entity)
        return RegisterResult.Success(User(id, clean))
    }

    override suspend fun login(login: String, password: String): User? {
        val entity = userDao.findByLogin(login.trim()) ?: return null
        return if (hasher.verify(password, entity.salt, entity.passwordHash)) User(entity.id, entity.login) else null
    }
}
