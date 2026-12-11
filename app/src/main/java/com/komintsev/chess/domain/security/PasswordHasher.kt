package com.komintsev.chess.domain.security

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Хэширование паролей: SHA-256(соль + пароль).
 * Соль — 16 случайных байт, своя для каждого пользователя: одинаковые пароли дают разные хэши.
 * В БД хранятся только соль и хэш, сам пароль нигде не сохраняется.
 */
class PasswordHasher(private val random: SecureRandom = SecureRandom()) {

    fun generateSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        random.nextBytes(bytes)
        return bytes.toHex()
    }

    fun hash(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt.toByteArray(Charsets.UTF_8))
        return digest.digest(password.toByteArray(Charsets.UTF_8)).toHex()
    }

    /** Сравнение за постоянное время (MessageDigest.isEqual), чтобы не подсказывать атакующему. */
    fun verify(password: String, salt: String, expectedHash: String): Boolean =
        MessageDigest.isEqual(hash(password, salt).toByteArray(), expectedHash.toByteArray())

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private companion object {
        const val SALT_BYTES = 16
    }
}
