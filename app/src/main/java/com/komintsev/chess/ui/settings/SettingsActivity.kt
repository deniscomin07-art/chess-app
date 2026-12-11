package com.komintsev.chess.ui.settings

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.isVisible
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ActivitySettingsBinding
import com.komintsev.chess.notifications.ReminderNotifications
import com.komintsev.chess.ui.common.collectOnStarted

/** Настройки и профиль. */
class SettingsActivity : AppCompatActivity() {

    // [Требование 1] ViewBinding через backing property
    private var _binding: ActivitySettingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SettingsViewModel by viewModels { SettingsViewModel.Factory }

    /** Флаг: экран сам выставляет переключатели — не реагируем на это как на действие пользователя. */
    private var isRendering = false
    private var namesFilled = false

    /** Запрос разрешения POST_NOTIFICATIONS (Android 13+). */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                viewModel.setReminderEnabled(true)
            } else {
                Toast.makeText(this, R.string.settings_permission_denied, Toast.LENGTH_LONG).show()
                viewModel.setReminderEnabled(false)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        namesFilled = savedInstanceState != null

        binding.buttonBack.setOnClickListener { finish() }
        binding.buttonSaveNames.setOnClickListener {
            viewModel.savePlayerNames(
                binding.editWhiteName.text?.toString().orEmpty(),
                binding.editBlackName.text?.toString().orEmpty()
            )
        }
        binding.switchDarkTheme.setOnCheckedChangeListener { _, isChecked ->
            if (isRendering) return@setOnCheckedChangeListener
            viewModel.setDarkTheme(isChecked)
            // Переключаем тему всего приложения: экраны пересоздаются с ресурсами values-night
            AppCompatDelegate.setDefaultNightMode(
                if (isChecked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }
        binding.switchReminder.setOnCheckedChangeListener { _, isChecked ->
            if (isRendering) return@setOnCheckedChangeListener
            if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !ReminderNotifications.hasPermission(this)
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.setReminderEnabled(isChecked)
            }
        }
        binding.buttonReminderTime.setOnClickListener { showTimePicker() }
        (supportFragmentManager.findFragmentByTag(TIME_PICKER_TAG) as? MaterialTimePicker)?.let(::attachPickerListener)

        collectOnStarted(viewModel.state) { render(it) }
        collectOnStarted(viewModel.events) { event ->
            val message = when (event) {
                SettingsEvent.NAMES_SAVED -> R.string.settings_names_saved
                SettingsEvent.NAMES_EMPTY -> R.string.settings_names_empty
            }
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showTimePicker() {
        val s = viewModel.state.value.settings
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(s.reminderHour)
            .setMinute(s.reminderMinute)
            .setTitleText(R.string.settings_pick_time)
            .build()
        attachPickerListener(picker)
        picker.show(supportFragmentManager, TIME_PICKER_TAG)
    }

    /** Слушатель не сохраняется при повороте экрана, поэтому подключаем его заново (см. onCreate). */
    private fun attachPickerListener(picker: MaterialTimePicker) {
        picker.addOnPositiveButtonClickListener { viewModel.setReminderTime(picker.hour, picker.minute) }
    }

    private fun render(state: SettingsUiState) {
        val s = state.settings
        isRendering = true
        binding.switchDarkTheme.isChecked = s.darkTheme
        binding.switchReminder.isChecked = s.reminderEnabled
        isRendering = false

        if (!namesFilled) {
            binding.editWhiteName.setText(s.whiteName)
            binding.editBlackName.setText(s.blackName)
            namesFilled = true
        }
        // Кнопка выбора времени видна только при включённом напоминании
        binding.buttonReminderTime.isVisible = s.reminderEnabled
        binding.buttonReminderTime.text = getString(R.string.settings_time_format, s.reminderHour, s.reminderMinute)

        binding.textProfileName.text = getString(
            if (state.isGuest) R.string.profile_guest_format else R.string.profile_user_format, state.userName
        )
        binding.textStatsTitle.text = getString(R.string.stats_title_format, s.whiteName)
        binding.textStats.text = getString(
            R.string.stats_format, state.stats.gamesPlayed, state.stats.wins, state.stats.losses, state.stats.draws
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }

    private companion object {
        const val TIME_PICKER_TAG = "reminder_time"
    }
}
