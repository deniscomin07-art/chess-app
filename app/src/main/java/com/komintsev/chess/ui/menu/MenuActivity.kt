package com.komintsev.chess.ui.menu

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ActivityMenuBinding
import com.komintsev.chess.ui.auth.AuthActivity
import com.komintsev.chess.ui.author.AuthorActivity
import com.komintsev.chess.ui.common.collectOnStarted
import com.komintsev.chess.ui.game.MainActivity
import com.komintsev.chess.ui.history.HistoryActivity
import com.komintsev.chess.ui.puzzle.PuzzleActivity
import com.komintsev.chess.ui.settings.SettingsActivity

/** Главное меню приложения. */
class MenuActivity : AppCompatActivity() {

    // [Требование 1] ViewBinding через backing property
    private var _binding: ActivityMenuBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MenuViewModel by viewModels { MenuViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityMenuBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Явные Intent'ы на все экраны
        binding.buttonNewGame.setOnClickListener { startActivity(Intent(this, MainActivity::class.java)) }
        binding.buttonHistory.setOnClickListener { startActivity(Intent(this, HistoryActivity::class.java)) }
        binding.buttonPuzzle.setOnClickListener { startActivity(Intent(this, PuzzleActivity::class.java)) }
        binding.buttonSettings.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        // [Требование 8] Кнопка «i» — явный Intent на экран автора
        binding.buttonAuthor.setOnClickListener { startActivity(Intent(this, AuthorActivity::class.java)) }
        binding.buttonLogout.setOnClickListener { viewModel.logout() }

        collectOnStarted(viewModel.state) { render(it) }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun render(state: MenuUiState) {
        if (state.loggedOut) {
            // Выход: очищаем стек экранов и открываем вход
            startActivity(
                Intent(this, AuthActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
            finish()
            return
        }
        binding.textGreeting.text = getString(R.string.menu_greeting, state.userName)
        binding.textGuestNote.isVisible = state.isGuest
        binding.buttonLogout.setText(if (state.isGuest) R.string.button_exit_guest else R.string.button_logout)
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
