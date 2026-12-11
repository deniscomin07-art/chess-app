package com.komintsev.chess.screenshots

import android.app.Activity
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatDelegate
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.komintsev.chess.R
import com.komintsev.chess.ui.auth.AuthActivity
import com.komintsev.chess.ui.author.AuthorActivity
import com.komintsev.chess.ui.details.GameDetailsActivity
import com.komintsev.chess.ui.edit.GameEditActivity
import com.komintsev.chess.ui.game.MainActivity
import com.komintsev.chess.ui.history.HistoryActivity
import com.komintsev.chess.ui.menu.MenuActivity
import com.komintsev.chess.ui.puzzle.PuzzleActivity
import com.komintsev.chess.ui.settings.SettingsActivity
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.Locale
import java.util.TimeZone

/**
 * Скриншоты всех экранов для отчёта и презентации.
 * Robolectric рисует экраны на JVM (без эмулятора), Roborazzi сохраняет PNG.
 *
 * Запуск: ./gradlew testDebugUnitTest -Pscreenshots  → PNG в каталоге docs/screenshots
 * Размер экрана — Pixel 7 (411×914 dp, 420 dpi ≈ 1080×2400 px).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = ScreenshotApp::class, sdk = [35], qualifiers = PIXEL_7)
class ScreenshotTest {

    private val dir: String = System.getProperty("chess.screenshots.dir") ?: "build/screenshots"

    @Before
    fun setUp() {
        Locale.setDefault(Locale.forLanguageTag("ru-RU"))
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Moscow"))
        ScreenshotFakes.reset()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
    }

    @After
    fun tearDown() {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
    }

    // ---------- Вспомогательные функции ----------

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun capture(activity: Activity, name: String) {
        idle()
        ShadowLooper.idleMainLooper()
        activity.window.decorView.captureRoboImage(File(dir, "$name.png").path)
    }

    /** Запустить экран, выполнить действия и сохранить скриншот. */
    private fun <A : Activity> shot(
        cls: Class<A>,
        name: String,
        intent: Intent? = null,
        actions: (A) -> Unit = {}
    ) {
        val scenario: ActivityScenario<A> =
            if (intent != null) ActivityScenario.launch(intent) else ActivityScenario.launch(cls)
        scenario.onActivity { activity ->
            idle()
            actions(activity)
            capture(activity, name)
        }
        scenario.close()
    }

    private fun intentFor(cls: Class<*>) = Intent(ApplicationProvider.getApplicationContext(), cls)

    private fun Activity.click(id: Int) {
        findViewById<View>(id).performClick()
        idle()
    }

    /** Нажать на клетку доски («e2»). Доска не перевёрнута: верхний ряд — 8-я горизонталь. */
    private fun Activity.tap(square: String) {
        val board = findViewById<LinearLayout>(R.id.layoutBoard)
        val col = square[0] - 'a'
        val row = 7 - (square[1] - '1')
        (board.getChildAt(row) as LinearLayout).getChildAt(col).performClick()
        idle()
    }

    private fun Activity.play(vararg moves: String) = moves.forEach { tap(it.take(2)); tap(it.drop(2)) }

    private fun dark() = AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)

    // ---------- Светлая тема ----------

    @Test
    fun auth() {
        ScreenshotFakes.reset(loggedIn = false)
        shot(AuthActivity::class.java, "01_auth_login")
        shot(AuthActivity::class.java, "02_auth_validation_error") { it.click(R.id.buttonSubmit) }
    }

    @Test
    fun menu() = shot(MenuActivity::class.java, "03_menu")

    @Test
    fun game() {
        shot(MainActivity::class.java, "04_game_start")
        shot(MainActivity::class.java, "05_game_selected_piece") {
            it.play("e2e4", "e7e5", "g1f3", "b8c6")
            it.tap("f1") // выбран слон: подсвечены доступные ходы
        }
        shot(MainActivity::class.java, "06_game_over") {
            it.play("f2f3", "e7e5", "g2g4", "d8h4") // «дурацкий мат»
        }
    }

    /** Игра против бота: выбран режим и уровень, человек сходил e2–e4, бот ответил (ход считается в фоне). */
    @Test
    fun gameVsBot() {
        shot(MainActivity::class.java, "20_game_vs_bot") {
            it.click(R.id.chipModeBot)
            it.click(R.id.chipLevelMedium)
            it.play("e2e4")
            // Бот думает на Dispatchers.Default — ждём, пока его ход появится на доске
            val counter = it.findViewById<android.widget.TextView>(R.id.textMoveCounter)
            var tries = 0
            while (!counter.text.endsWith("2") && tries++ < 100) {
                Thread.sleep(50)
                idle()
            }
            check(counter.text.endsWith("2")) { "бот не ответил: ${counter.text}" }
            // Прокручиваем вниз, чтобы на скриншоте была панель выбора режима
            it.findViewById<View>(R.id.panelMode).requestRectangleOnScreen(
                android.graphics.Rect(0, 0, 10, it.findViewById<View>(R.id.panelMode).height)
            )
            idle()
        }
    }

    @Test
    fun history() = shot(HistoryActivity::class.java, "07_history")

    @Test
    fun details() = shot(
        GameDetailsActivity::class.java, "08_game_details",
        intentFor(GameDetailsActivity::class.java).putExtra(GameDetailsActivity.EXTRA_GAME_ID, 2L)
    )

    @Test
    fun edit() {
        shot(GameEditActivity::class.java, "09_game_add")
        shot(
            GameEditActivity::class.java, "10_game_edit_validation",
            intentFor(GameEditActivity::class.java).putExtra(GameEditActivity.EXTRA_GAME_ID, 2L)
        ) {
            it.findViewById<android.widget.EditText>(R.id.editWhite).setText("")
            it.findViewById<com.google.android.material.chip.ChipGroup>(R.id.chipGroupReason).check(R.id.chipReasonCheckmate)
            it.click(R.id.buttonSave)
        }
    }

    @Test
    fun puzzle() = shot(PuzzleActivity::class.java, "11_puzzle")

    @Test
    fun settings() = shot(SettingsActivity::class.java, "12_settings")

    @Test
    fun author() = shot(AuthorActivity::class.java, "13_author")

    // ---------- Тёмная тема ----------

    @Test
    fun darkTheme() {
        dark()
        shot(MenuActivity::class.java, "14_dark_menu")
        shot(MainActivity::class.java, "15_dark_game") {
            it.play("e2e4", "e7e5", "g1f3", "b8c6")
            it.tap("f1")
        }
        shot(HistoryActivity::class.java, "16_dark_history")
    }

    // ---------- Альбомная ориентация ----------

    @Test
    @Config(qualifiers = "+land")
    fun landscape() {
        shot(MainActivity::class.java, "17_land_game") {
            it.play("e2e4", "e7e5", "g1f3", "b8c6")
            it.tap("f1")
        }
        shot(PuzzleActivity::class.java, "18_land_puzzle")
        shot(HistoryActivity::class.java, "19_land_history")
    }
}

/** Pixel 7: 411×914 dp, 420 dpi (≈ 1080×2400 px). */
const val PIXEL_7 = "w411dp-h914dp-normal-long-notround-any-420dpi-keyshidden-nonav"
