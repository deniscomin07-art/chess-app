# Шахматы — индивидуальный проект (Android)

Индивидуальный проект по дисциплине «МДК.01.03. Разработка мобильных приложений».
Автор: Коминцев Денис Владимирович, группа 402-ИС-23.
Руководитель проекта: Кусков Федор Витальевич.

## Описание

Приложение «Шахматы» для двух игроков на одном устройстве. Реализованы все правила:
легальные ходы, шах, мат, пат, рокировка, взятие на проходе, превращение пешки в ферзя,
а также ничья при недостатке материала и по правилу 50 ходов
(троекратное повторение позиции не реализовано).

Экраны:
* **MainActivity** — доска, статус партии («Ход белых», «Шах!», «Мат! Победили белые»), подсказка, кнопка «Новая игра» после окончания партии, кнопка «i» (об авторе).
* **AuthorActivity** — информация об авторе: аватар, текст о проекте, кнопка «Назад».

## Как запустить

1. Установите Android Studio (Ladybug или новее) и JDK 17 (встроенный JBR подходит).
2. `File → Open` → выберите папку проекта (где лежит `settings.gradle.kts`), дождитесь Gradle Sync.
3. Выберите эмулятор или подключите телефон (Android 7.0+, API 24+) и нажмите **Run ▶**.

Из командной строки (нужны JDK 17 и Android SDK 35, переменная `ANDROID_HOME`):

```
./gradlew assembleDebug testDebugUnitTest
```

APK появится в `app/build/outputs/apk/debug/app-debug.apk`.

## Технологии

Kotlin 2.2, View system + XML (без Compose), ViewBinding, ConstraintLayout/LinearLayout, Material 3,
MVVM (ViewModel + StateFlow), Coroutines, Gradle Kotlin DSL + version catalog (`gradle/libs.versions.toml`),
AGP 8.13, compileSdk/targetSdk 35, minSdk 24, JUnit 4.

## Структура проекта

```
app/src/main/
├── AndroidManifest.xml
├── java/com/komintsev/chess/
│   ├── engine/            # шахматный движок (чистый Kotlin, без Android)
│   │   ├── Model.kt       # Side, PieceType, Piece, Square, Move, CastlingRights, GameStatus
│   │   └── Position.kt    # позиция, генерация легальных ходов, шах/мат/пат, FEN
│   └── ui/
│       ├── GameViewModel.kt   # состояние партии (StateFlow), обработка нажатий
│       ├── MainActivity.kt    # главный экран
│       └── AuthorActivity.kt  # экран автора
└── res/
    ├── layout/   activity_main, activity_author, item_board_row, item_square
    ├── drawable/ shape_*.xml (ShapeDrawable), bg_*.xml (selector), ic_*.xml (вектор), avatar.xml
    └── values/   strings.xml, styles.xml, colors.xml, themes.xml   (+ values-v35/themes.xml)
app/src/test/     # unit-тесты движка и ViewModel
```

## Где реализованы требования

| № | Требование | Где смотреть |
|---|-----------|--------------|
| 1 | ViewBinding + backing property | `app/build.gradle.kts` (`buildFeatures { viewBinding = true }`); `ui/MainActivity.kt` и `ui/AuthorActivity.kt` — `_binding` / `binding get() = _binding!!`, обнуление в `onDestroy` |
| 2 | ConstraintLayout и LinearLayout | `layout/activity_main.xml`, `layout/activity_author.xml` (корень — ConstraintLayout); доска — вертикальный LinearLayout (`layoutBoard`) из 8 горизонтальных LinearLayout (`layout/item_board_row.xml`) |
| 3 | Динамический UI через `setOnClickListener` | `MainActivity.kt`: нажатие клетки (`buildBoard`), кнопки (`setupClickListeners`); смена текста статуса и цвета (`renderStatus`), подсветка клеток (`render`), `isVisible` для панели окончания игры и панели подсказки (`applyHintState`) |
| 4 | Собственные ShapeDrawable | `res/drawable/shape_*.xml` (клетки, рамка доски, подсветки, панели, кнопки, аватар) и selector'ы `bg_button_*.xml`, `bg_icon_button.xml` |
| 5 | Векторные иконки | `res/drawable/ic_info.xml`, `ic_arrow_back.xml`, `ic_restart.xml`, `ic_lightbulb.xml`, `ic_chess_king.xml`, `ic_launcher.xml`, `avatar.xml`. Фигуры на доске — символы Unicode (♚♛♜♝♞♟) |
| 6 | Стили и строки | `res/values/styles.xml` (все повторяющиеся атрибуты), `res/values/strings.xml` (весь текст, включая символы фигур) |
| 7 | Кастомная тема | `res/values/themes.xml` (`colorPrimary`, `android:statusBarColor`, `android:navigationBarColor`, родитель Material3); `values-v35/themes.xml` отключает принудительный edge-to-edge Android 15, чтобы цвет StatusBar применялся |
| 8 | Кнопка «i» + явный Intent | `layout/activity_main.xml` (`buttonAuthor`, правый верхний угол); `MainActivity.kt`: `Intent(this, AuthorActivity::class.java)` |
| 9 | Регистрация Activity | `AndroidManifest.xml` — `AuthorActivity` внутри `<application>` |
| 10 | Экран автора | `layout/activity_author.xml`, `ui/AuthorActivity.kt`: ImageView `@drawable/avatar`, TextView со строкой `author_info` + `supervisor_name`, стилизованная кнопка «Назад» (`finish()`) |

## Как заменить аватар и ФИО руководителя

* **Аватар.** Положите свою фотографию в `app/src/main/res/drawable/` под именем `avatar.jpg`
  (или `avatar.png`) и **удалите** файл-заглушку `avatar.xml` (иначе будет конфликт имён ресурсов).
  Разметка менять не нужно: `android:src="@drawable/avatar"`.
* **Руководитель.** Сейчас в `app/src/main/res/values/strings.xml` указано
  `<string name="supervisor_name">Кусков Федор Витальевич</string>`; чтобы изменить — отредактируйте это значение.
  Остальной текст — в строке `author_info`.

## Тесты

`app/src/test/...` — `PositionTest` (20 ходов в начальной позиции, детский и «дурацкий» маты, пат, рокировка,
взятие на проходе, превращение, связки, эталонные perft-значения) и `GameViewModelTest`.
Запуск: `./gradlew testDebugUnitTest`.
