package com.komintsev.chess

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.komintsev.chess.di.AppContainer
import com.komintsev.chess.notifications.ReminderNotifications

/**
 * Собственный класс Application (указан в AndroidManifest: android:name=".ChessApp").
 * Создаётся системой раньше всех экранов — здесь создаём DI-контейнер и применяем тему.
 */
open class ChessApp : Application() {

    /** Единственный контейнер зависимостей на всё приложение. */
    lateinit var container: AppContainer
        private set

    /** Создание контейнера вынесено в метод, чтобы тестовое приложение могло подставить свой. */
    protected open fun createContainer(): AppContainer = AppContainer(this)

    override fun onCreate() {
        super.onCreate()
        container = createContainer()

        // Тёмная тема из настроек (AppCompatDelegate переключает ресурсы values / values-night)
        val dark = container.settingsRepository.getSettings().darkTheme
        AppCompatDelegate.setDefaultNightMode(
            if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        ReminderNotifications.createChannel(this)
    }
}
