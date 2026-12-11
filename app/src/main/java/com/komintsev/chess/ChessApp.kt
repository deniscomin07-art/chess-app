package com.komintsev.chess

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.komintsev.chess.di.AppContainer
import com.komintsev.chess.notifications.ReminderNotifications

/**
 * Собственный класс Application (указан в AndroidManifest: android:name=".ChessApp").
 * Создаётся системой раньше всех экранов — здесь создаём DI-контейнер и применяем тему.
 */
class ChessApp : Application() {

    /** Единственный контейнер зависимостей на всё приложение. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Тёмная тема из настроек (AppCompatDelegate переключает ресурсы values / values-night)
        val dark = container.settingsRepository.getSettings().darkTheme
        AppCompatDelegate.setDefaultNightMode(
            if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        ReminderNotifications.createChannel(this)
    }
}
