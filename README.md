# Шахматы — индивидуальный проект (Android)

Индивидуальный проект по дисциплине «МДК.01.03. Разработка мобильных приложений».
Автор: **Коминцев Денис Владимирович**, группа **402-ИС-23**.
Руководитель проекта: **Кусков Федор Витальевич**.

## 1. Описание

«Шахматы» — приложение для игры вдвоём на одном устройстве с учётными записями, историей
партий, ежедневной задачей с Lichess, настройками и напоминаниями.

Шахматный движок написан с нуля на чистом Kotlin (без Android) и проверен unit-тестами, в том
числе эталонными perft-значениями. Он генерирует легальные ходы, определяет шах, мат и пат,
поддерживает рокировку, взятие на проходе и превращение пешки (в игре — в ферзя), а также ничью
по недостатку материала и по правилу 50 ходов. Нотации: SAN и UCI, разбор PGN.

## 2. Экраны и функции

| № | Экран (Activity) | Что умеет |
|---|------------------|-----------|
| 1 | **AuthActivity** — вход и регистрация (стартовый экран) | Пользователи хранятся в Room, пароль — SHA-256 с солью. Проверки: логин 3–20 символов (латиница, цифры, «_»), пароль не короче 6 символов, повтор пароля совпадает, логин не занят. Ошибки выводятся под полями TextInputLayout. Есть гостевой режим. Сессия запоминается в SharedPreferences, при следующем запуске вход не нужен. |
| 2 | **MenuActivity** — главное меню | Приветствие по имени. Пункты: «Новая игра», «История партий», «Задача дня», «Настройки и профиль». Кнопка «i» открывает экран автора. Выход из аккаунта. |
| 3 | **MainActivity** — игра | Доска для двух игроков, имена берутся из настроек. Подсветка выбранной фигуры, ходов, взятий, шаха и последнего хода. Кнопки «Сдаться» и «Ничья». Законченная партия (мат, пат, ничья, сдача) **автоматически сохраняется в Room**, на экране появляется «Партия сохранена в историю». Есть панель подсказки и кнопка «i». |
| 4 | **HistoryActivity** — история | RecyclerView со своими партиями пользователя. Поиск по имени игрока, чипы фильтра «Все / Белые / Чёрные / Ничья», сортировка по дате или числу ходов с переключателем направления (↑/↓). Если список пуст, показывается заглушка (isVisible). |
| 5 | **GameDetailsActivity** — детали партии | Шапка: игроки, результат, дата, причина окончания. Маленькая доска для пошагового **реплея** (кнопки ⏮ ◀ ▶ ⏭) и список ходов в SAN; нажатие на ход переходит к нему. Название и заметка редактируются (**Update**), партия удаляется после диалога подтверждения (**Delete**). |
| 6 | **PuzzleActivity** — задача дня | Retrofit загружает `GET https://lichess.org/api/puzzle/daily`. Позиция восстанавливается из PGN (initialPly + 1 полуходов), ходы проверяются по решению (UCI), соперник отвечает автоматически. Обратная связь «Верно / Неверно / Решена!», подсказка и «Сначала». Задача кэшируется в Room и открывается без сети. Состояния загрузки и ошибки переключаются через isVisible, есть кнопка «Повторить». |
| 7 | **SettingsActivity** — настройки и профиль | Имена игроков; тёмная тема (AppCompatDelegate + values-night); ежедневное напоминание с выбором времени (MaterialTimePicker) через WorkManager (канал уведомлений, разрешение POST_NOTIFICATIONS на Android 13+). Профиль показывает статистику: сыграно, побед, поражений, ничьих. |
| 8 | **AuthorActivity** — об авторе | Аватар, текст о проекте, стилизованная кнопка «Назад» (`finish()`). |

Полный CRUD для партий: **C** — сохранение после игры, **R** — история и детали, **U** — название и
заметка, **D** — удаление.

## 3. Как запустить

1. Установите Android Studio (Ladybug 2024.2 или новее).
2. `File → Open` → выберите папку проекта (где лежит `settings.gradle.kts`).
3. **Gradle JDK.** Проект собирается на любом JDK 17–25. Если скачать JDK не получается
   (например, не открывается CDN JetBrains), используйте встроенный в Android Studio
   **JetBrains Runtime 25**:
   `File → Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK` →
   **«jbr-25» / «JetBrains Runtime 25» (Embedded JDK)**. Подходят также JDK 17 и JDK 21.
   - Gradle Wrapper **9.2.1** умеет запускаться на Java 25 (Gradle 8.x — нет).
   - Toolchain (`jvmToolchain(17)`) намеренно **не используется**: иначе Gradle стал бы скачивать JDK 17.
     Байткод под Java 17 задаётся через `compileOptions` и `kotlin.compilerOptions.jvmTarget`.
4. Дождитесь Gradle Sync, выберите эмулятор или телефон (Android 7.0+, API 24+) и нажмите **Run ▶**.
5. Для задачи дня нужен интернет. Без сети показывается последняя сохранённая задача.

Из командной строки (нужны JDK 17–25 и Android SDK 35, переменная `ANDROID_HOME` или файл `local.properties`):

```
./gradlew assembleDebug testDebugUnitTest lint
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.
Инструментальный тест Room запускается на эмуляторе: `./gradlew connectedDebugAndroidTest`.

**Проверенные версии:** Gradle 9.2.1, Android Gradle Plugin 8.13.2, Kotlin 2.3.21, KSP 2.3.15,
compileSdk/targetSdk 35, minSdk 24. Сборка и тесты проходили на JetBrains Runtime 25, Temurin 25,
Temurin 21 и Temurin 17.

## 4. Технологии

* Kotlin, Coroutines, Flow/StateFlow
* View system + XML (без Compose), **ViewBinding**, ConstraintLayout, LinearLayout, RecyclerView (ListAdapter + DiffUtil)
* Material Components 3: TextInputLayout, Chip/ChipGroup, MaterialSwitch, MaterialTimePicker, MaterialAlertDialog
* MVVM + Clean Architecture (слои data / domain / ui), **ручной DI** (AppContainer, без Hilt/Koin)
* **Room** (KSP) — users, games, puzzles
* **Retrofit + OkHttp + kotlinx.serialization** — Lichess API
* **WorkManager** — ежедневное напоминание; уведомления (NotificationChannel, POST_NOTIFICATIONS)
* SharedPreferences — сессия и настройки
* AppCompatDelegate + `values-night` — тёмная тема
* JUnit 4, kotlinx-coroutines-test, фейковые репозитории; AndroidJUnit4 для Room

## 5. Архитектура

```mermaid
flowchart TD
    subgraph UI["ui (Activity + ViewModel)"]
        A[Activity<br/>ViewBinding] -->|события: клики| VM[ViewModel<br/>StateFlow]
        VM -->|состояние| A
    end
    subgraph DOMAIN["domain (чистый Kotlin)"]
        UC[Use cases<br/>Validate / SaveGame / FilterGames<br/>BuildPuzzlePosition / PuzzleSession / CalculateStats]
        RI[Интерфейсы репозиториев]
        ENG[engine: Position, Move, SAN/UCI]
    end
    subgraph DATA["data"]
        REPO[Реализации репозиториев]
        ROOM[(Room: users, games, puzzles)]
        API[Retrofit: LichessApi]
        PREFS[(SharedPreferences)]
        WM[WorkManager + уведомления]
    end
    APP[ChessApp] --> DI[AppContainer<br/>ручной DI]
    DI -.создаёт.-> REPO
    DI -.фабрики.-> VM
    VM --> UC
    VM --> RI
    UC --> ENG
    UC --> RI
    REPO -.реализует.-> RI
    REPO --> ROOM
    REPO --> API
    REPO --> PREFS
    REPO --> WM
```

**Как работает ручной DI** (`di/AppContainer.kt`):
1. Android создаёт `ChessApp` (указан в манифесте как `android:name=".ChessApp"`) раньше любого экрана.
2. В `ChessApp.onCreate()` создаётся один экземпляр `AppContainer` с базой Room, Retrofit,
   SharedPreferences и репозиториями (`by lazy`, то есть при первом обращении).
3. У каждой ViewModel есть `companion object { val Factory = viewModelFactory { initializer { … } } }`.
   Фабрика берёт из контейнера нужные репозитории и use case'ы и передаёт их в конструктор.
4. В Activity: `private val viewModel: HistoryViewModel by viewModels { HistoryViewModel.Factory }`.
5. ViewModel зависят от **интерфейсов** (`GameRepository` и т.д.), поэтому в тестах вместо Room и сети
   подставляются фейки (`app/src/test/.../fakes/Fakes.kt`).

## 6. Структура проекта

```
app/
├── schemas/                       # экспорт схемы Room (JSON)
└── src/
    ├── main/
    │   ├── AndroidManifest.xml
    │   ├── java/com/komintsev/chess/
    │   │   ├── ChessApp.kt                    # Application: создаёт AppContainer, тема, канал уведомлений
    │   │   ├── di/AppContainer.kt             # ручной DI
    │   │   ├── engine/                        # шахматный движок (чистый Kotlin)
    │   │   │   ├── Model.kt  Position.kt  Notation.kt
    │   │   ├── domain/
    │   │   │   ├── model/Models.kt            # User, Session, SavedGame, DailyPuzzle, AppSettings…
    │   │   │   ├── repository/Repositories.kt # интерфейсы репозиториев
    │   │   │   ├── security/PasswordHasher.kt # SHA-256 + соль
    │   │   │   └── usecase/                   # ValidateRegistration, SaveGame, FilterGames,
    │   │   │                                  # CalculateStats, BuildPuzzlePosition, PuzzleSession
    │   │   ├── data/
    │   │   │   ├── local/                     # Room: Entities, Daos, ChessDatabase
    │   │   │   ├── remote/LichessApi.kt       # Retrofit + DTO
    │   │   │   ├── prefs/                     # сессия и настройки (SharedPreferences)
    │   │   │   └── repository/                # реализации репозиториев
    │   │   ├── notifications/                 # ReminderWorker, планировщик WorkManager, уведомление
    │   │   └── ui/
    │   │       ├── common/                    # ChessBoardBinder (доска), расширения
    │   │       ├── auth/  menu/  game/  history/  details/  puzzle/  settings/  author/
    │   └── res/
    │       ├── layout/        # activity_*.xml, item_*.xml
    │       ├── drawable/      # shape_*.xml (ShapeDrawable), bg_*.xml (selector), ic_*.xml (вектор), avatar.xml
    │       ├── values/        # strings.xml, styles.xml, colors.xml, themes.xml
    │       ├── values-night/  # colors.xml, themes.xml — тёмная тема
    │       └── values-v35/    # themes.xml — отключение edge-to-edge на Android 15
    ├── test/                  # unit-тесты (73 шт.)
    └── androidTest/           # инструментальный тест Room
```

## 7. База данных Room (`chess.db`, версия 1)

**users**
| Поле | Тип | Описание |
|------|-----|----------|
| id | INTEGER PK autoincrement | |
| login | TEXT, уникальный индекс | логин (поиск без учёта регистра) |
| password_hash | TEXT | SHA-256(соль + пароль), hex |
| salt | TEXT | 16 случайных байт, hex |
| created_at | INTEGER | дата регистрации (мс) |

**games**
| Поле | Тип | Описание |
|------|-----|----------|
| id | INTEGER PK autoincrement | |
| owner_user_id | INTEGER, индекс | владелец (−1 — гость) |
| white_player / black_player | TEXT | имена игроков |
| result | TEXT | WHITE_WIN / BLACK_WIN / DRAW |
| end_reason | TEXT | CHECKMATE / STALEMATE / INSUFFICIENT_MATERIAL / FIFTY_MOVES / RESIGNATION / AGREEMENT |
| played_at | INTEGER | дата и время (мс) |
| moves | TEXT | ходы в UCI через пробел («e2e4 e7e5 …») |
| move_count | INTEGER | число полуходов |
| title / note | TEXT | название и заметка (редактируются) |

**puzzles** (кэш последней задачи)
| Поле | Тип | Описание |
|------|-----|----------|
| id | TEXT PK | id задачи Lichess |
| rating, plays | INTEGER | рейтинг, сколько раз решали |
| pgn | TEXT | партия до задачи (SAN) |
| initial_ply | INTEGER | номер полухода начала задачи |
| solution | TEXT | решение в UCI через пробел |
| themes | TEXT | темы через запятую |
| fen | TEXT? | позиция (запасной вариант) |
| fetched_at | INTEGER | когда загружена |
| solved | INTEGER (bool) | решена ли |

## 8. Используемое API

**Lichess — Daily puzzle**: `GET https://lichess.org/api/puzzle/daily` (публичный, без ключа).
Используемые поля ответа: `game.pgn`, `puzzle.id`, `puzzle.rating`, `puzzle.plays`, `puzzle.initialPly`,
`puzzle.solution` (UCI), `puzzle.themes`, `puzzle.fen`.
Позиция задачи получается так: из PGN проигрываются первые `initialPly + 1` полуходов. Первый ход
решения делает пользователь, следующий — «соперник» (автоматически), и так далее. Как и на Lichess,
последним ходом засчитывается любой мат.

## 9. Где реализованы обязательные требования

| № | Требование | Где смотреть |
|---|-----------|--------------|
| 1 | ViewBinding через backing property | `app/build.gradle.kts` (`viewBinding = true`). **Во всех 8 Activity**: `private var _binding: …Binding? = null`, `private val binding get() = _binding!!`, обнуление в `onDestroy()` — `ui/auth/AuthActivity.kt`, `ui/menu/MenuActivity.kt`, `ui/game/MainActivity.kt`, `ui/history/HistoryActivity.kt`, `ui/details/GameDetailsActivity.kt`, `ui/puzzle/PuzzleActivity.kt`, `ui/settings/SettingsActivity.kt`, `ui/author/AuthorActivity.kt`. В адаптерах — `ItemGameBinding`, `ItemMoveBinding` |
| 2 | ConstraintLayout и LinearLayout | Все `res/layout/activity_*.xml` построены на ConstraintLayout с вложенными LinearLayout. Доска — вертикальный LinearLayout из 8 горизонтальных (`item_board_row.xml`, `item_square.xml`, `ui/common/ChessBoardBinder.kt`) |
| 3 | Динамический UI через `setOnClickListener` | Смена текста: статус «Ход белых/Шах!/Мат!», текст кнопок «Войти/Зарегистрироваться», «Показать/Скрыть подсказку». Смена цвета: подсветка клеток, цвет статуса и фона панели, бейджи результатов, обратная связь в задаче. `isVisible`: поле «Повторите пароль», панель окончания партии, панель подсказки, пустое состояние истории, загрузка/ошибка/содержимое задачи, выбор времени напоминания. Файлы: `MainActivity.kt`, `AuthActivity.kt`, `HistoryActivity.kt`, `PuzzleActivity.kt`, `SettingsActivity.kt`, `GameDetailsActivity.kt` |
| 4 | Собственные ShapeDrawable | `res/drawable/shape_*.xml` (29 файлов: клетки, рамка доски, подсветки, панели статуса, карточки, бейджи, кнопки primary/secondary/danger/disabled, ходы, аватар) и selector'ы `bg_*.xml` |
| 5 | Векторные иконки | `res/drawable/ic_*.xml` (26 иконок: info, arrow_back, restart, play, history, puzzle, settings, logout, person, chevron, first/last, delete, save, search, sort-arrow, flag, schedule, error, notifications, dark_mode, lightbulb, king, launcher…), `avatar.xml` |
| 6 | Стили и строки | `res/values/styles.xml` — все повторяющиеся атрибуты (тексты, кнопки, панели, карточки, поля ввода, чипы, переключатели, доска). `res/values/strings.xml` — **все** тексты, включая ошибки, форматы и символы фигур; в layout и Kotlin нет захардкоженного текста |
| 7 | Кастомная тема | `res/values/themes.xml` (Material3 DayNight, свои цвета, `android:statusBarColor`, `android:navigationBarColor`), `res/values-night/themes.xml` и `values-night/colors.xml` (тёмная тема), `res/values-v35/themes.xml` (чтобы цвет StatusBar работал на Android 15) |
| 8 | Кнопка «i» и явный Intent | `activity_menu.xml` и `activity_main.xml` (`buttonAuthor`, правый верхний угол); `MenuActivity.kt` / `MainActivity.kt`: `startActivity(Intent(this, AuthorActivity::class.java))` |
| 9 | Регистрация Activity | `AndroidManifest.xml` — все 8 Activity, в том числе `.ui.author.AuthorActivity`, внутри `<application>` |
| 10 | Экран автора | `layout/activity_author.xml`, `ui/author/AuthorActivity.kt`: ImageView `@drawable/avatar`, TextView со строкой `author_info`, в которую подставляется `supervisor_name`, и стилизованная кнопка «Назад» (`finish()`) |

### Что ещё сделано для оценки «4»
* Многоэкранное приложение (8 экранов) с навигацией через явные Intent'ы.
* MVVM + слои data / domain / ui, use case'ы, интерфейсы репозиториев, ручной DI.
* Локальная БД Room (3 таблицы, Flow, полный CRUD), сеть (Retrofit, OkHttp, kotlinx.serialization), кэширование для офлайна.
* Авторизация с хэшированием паролей и валидацией, гостевой режим, запоминание сессии.
* RecyclerView с поиском, фильтрами и сортировкой; диалог подтверждения.
* WorkManager, уведомления, runtime-разрешение, тёмная тема.
* 73 unit-теста (движок, нотация, валидация, хэширование, фильтры и сортировка, статистика,
  проверка решения задачи, разбор JSON, все ViewModel с фейковыми репозиториями) и инструментальный тест Room.

## 10. Как заменить аватар

Положите фотографию в `app/src/main/res/drawable/` под именем `avatar.jpg` (или `avatar.png`)
и **удалите** файл-заглушку `avatar.xml`, иначе будет конфликт имён ресурсов. Разметку менять не нужно
(`android:src="@drawable/avatar"`), фото автоматически обрежется по кругу.

ФИО руководителя хранится в `res/values/strings.xml` в строке `supervisor_name`.

## 11. Тесты

```
./gradlew testDebugUnitTest
```
* `engine/PositionTest`, `engine/NotationTest` — правила, perft, SAN/UCI/PGN.
* `domain/DomainTests` — PasswordHasher, ValidateRegistrationUseCase, FilterGamesUseCase, CalculateStatsUseCase.
* `domain/PuzzleTest` — разбор реального ответа Lichess, восстановление позиции, проверка решения.
* `ui/ViewModelTests` — Auth, Menu, Game, History, GameDetails, Puzzle, Settings (фейки и `kotlinx-coroutines-test`).
* `data/ReminderDelayTest` — расчёт времени напоминания.
* `androidTest/.../ChessDatabaseTest` — Room на устройстве.
