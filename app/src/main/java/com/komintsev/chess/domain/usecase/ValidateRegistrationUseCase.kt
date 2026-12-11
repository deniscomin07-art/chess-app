package com.komintsev.chess.domain.usecase

/** Ошибки полей формы входа/регистрации. Тексты ошибок — в strings.xml (сопоставление в AuthActivity). */
enum class AuthFieldError {
    EMPTY,
    LOGIN_TOO_SHORT,
    LOGIN_TOO_LONG,
    LOGIN_INVALID_CHARS,
    LOGIN_TAKEN,
    PASSWORD_TOO_SHORT,
    PASSWORD_MISMATCH,
    WRONG_CREDENTIALS
}

data class RegistrationValidation(
    val loginError: AuthFieldError? = null,
    val passwordError: AuthFieldError? = null,
    val confirmError: AuthFieldError? = null
) {
    val isValid: Boolean get() = loginError == null && passwordError == null && confirmError == null
}

/**
 * Проверка формы регистрации:
 *  - логин 3–20 символов, только латиница, цифры и «_»;
 *  - пароль не короче 6 символов;
 *  - подтверждение совпадает с паролем.
 * Проверка «логин занят» делается в репозитории (нужна БД).
 */
class ValidateRegistrationUseCase {

    operator fun invoke(login: String, password: String, confirm: String): RegistrationValidation {
        val trimmed = login.trim()
        val loginError = when {
            trimmed.isEmpty() -> AuthFieldError.EMPTY
            trimmed.length < MIN_LOGIN -> AuthFieldError.LOGIN_TOO_SHORT
            trimmed.length > MAX_LOGIN -> AuthFieldError.LOGIN_TOO_LONG
            !LOGIN_REGEX.matches(trimmed) -> AuthFieldError.LOGIN_INVALID_CHARS
            else -> null
        }
        val passwordError = when {
            password.isEmpty() -> AuthFieldError.EMPTY
            password.length < MIN_PASSWORD -> AuthFieldError.PASSWORD_TOO_SHORT
            else -> null
        }
        val confirmError = when {
            confirm.isEmpty() -> AuthFieldError.EMPTY
            confirm != password -> AuthFieldError.PASSWORD_MISMATCH
            else -> null
        }
        return RegistrationValidation(loginError, passwordError, confirmError)
    }

    companion object {
        const val MIN_LOGIN = 3
        const val MAX_LOGIN = 20
        const val MIN_PASSWORD = 6
        private val LOGIN_REGEX = Regex("^[A-Za-z0-9_]+$")
    }
}
