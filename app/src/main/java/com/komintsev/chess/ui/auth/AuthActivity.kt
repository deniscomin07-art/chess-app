package com.komintsev.chess.ui.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ActivityAuthBinding
import com.komintsev.chess.domain.usecase.AuthFieldError
import com.komintsev.chess.domain.usecase.ValidateRegistrationUseCase
import com.komintsev.chess.ui.common.collectOnStarted
import com.komintsev.chess.ui.menu.MenuActivity

/** Экран входа и регистрации (стартовый экран приложения). */
class AuthActivity : AppCompatActivity() {

    // [Требование 1] ViewBinding через backing property
    private var _binding: ActivityAuthBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AuthViewModel by viewModels { AuthViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Пользователь уже входил — сразу в меню
        if (viewModel.isAlreadyLoggedIn) {
            openMenu()
            return
        }
        _binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.buttonSubmit.setOnClickListener {
            viewModel.submit(
                binding.editLogin.text?.toString().orEmpty(),
                binding.editPassword.text?.toString().orEmpty(),
                binding.editConfirm.text?.toString().orEmpty()
            )
        }
        binding.buttonToggleMode.setOnClickListener { viewModel.toggleMode() }
        binding.buttonGuest.setOnClickListener { viewModel.continueAsGuest(getString(R.string.guest_name)) }

        collectOnStarted(viewModel.state) { render(it) }
        collectOnStarted(viewModel.navigateToMenu) { openMenu() }
    }

    private fun render(state: AuthUiState) {
        val isRegister = state.mode == AuthMode.REGISTER
        // [Требование 3] Смена текста и видимости (isVisible) в зависимости от режима
        binding.textAuthTitle.setText(if (isRegister) R.string.auth_title_register else R.string.auth_title_login)
        binding.buttonSubmit.setText(if (isRegister) R.string.button_register else R.string.button_login)
        binding.buttonToggleMode.setText(if (isRegister) R.string.auth_switch_to_login else R.string.auth_switch_to_register)
        binding.layoutConfirm.isVisible = isRegister
        binding.textLoginRules.isVisible = isRegister
        binding.progressAuth.isVisible = state.isLoading
        binding.buttonSubmit.isEnabled = !state.isLoading

        // Ошибки показываются прямо под полями (TextInputLayout.error)
        binding.layoutLogin.error = state.loginError?.let(::errorText)
        binding.layoutPassword.error = state.passwordError?.let(::errorText)
        binding.layoutConfirm.error = state.confirmError?.let(::errorText)
    }

    private fun errorText(error: AuthFieldError): String = when (error) {
        AuthFieldError.EMPTY -> getString(R.string.error_empty)
        AuthFieldError.LOGIN_TOO_SHORT -> getString(R.string.error_login_short, ValidateRegistrationUseCase.MIN_LOGIN)
        AuthFieldError.LOGIN_TOO_LONG -> getString(R.string.error_login_long, ValidateRegistrationUseCase.MAX_LOGIN)
        AuthFieldError.LOGIN_INVALID_CHARS -> getString(R.string.error_login_chars)
        AuthFieldError.LOGIN_TAKEN -> getString(R.string.error_login_taken)
        AuthFieldError.PASSWORD_TOO_SHORT -> getString(R.string.error_password_short, ValidateRegistrationUseCase.MIN_PASSWORD)
        AuthFieldError.PASSWORD_MISMATCH -> getString(R.string.error_password_mismatch)
        AuthFieldError.WRONG_CREDENTIALS -> getString(R.string.error_wrong_credentials)
    }

    private fun openMenu() {
        startActivity(Intent(this, MenuActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
