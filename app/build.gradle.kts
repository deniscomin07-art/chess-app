import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization) // kotlinx.serialization для JSON из Lichess API
    alias(libs.plugins.ksp)                  // KSP — генерация кода Room
}

android {
    namespace = "com.komintsev.chess"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.komintsev.chess"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // Байткод под Java 17. Toolchain НЕ используем намеренно: Gradle можно запускать
    // на любом JDK 17–25 (например, JetBrains Runtime 25 из Android Studio), без скачивания JDK 17.
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // [Требование 1] Включаем ViewBinding — генерируются классы ActivityMainBinding, ActivityAuthorBinding и т.д.
    buildFeatures {
        viewBinding = true
    }

    testOptions {
        unitTests {
            // Robolectric (тесты-скриншоты) должен видеть ресурсы приложения
            isIncludeAndroidResources = true
        }
    }

    lint {
        // Предупреждения о более новых версиях библиотек не считаем ошибками
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    // Схема базы Room сохраняется в app/schemas (полезно для миграций и для отчёта)
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)

    // Room (локальная БД) + KSP
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Сеть: Retrofit + OkHttp + kotlinx.serialization
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    // WorkManager — ежедневное напоминание
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // Только для тестов-скриншотов (в APK не попадают): Robolectric рисует экраны на JVM, Roborazzi сохраняет PNG
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}

// Тесты-скриншоты (пакет com.komintsev.chess.screenshots) медленные, поэтому по умолчанию не запускаются.
// Обычный запуск:      ./gradlew testDebugUnitTest
// Снять скриншоты:     ./gradlew testDebugUnitTest -Pscreenshots   (PNG -> docs/screenshots/)
tasks.withType<Test>().configureEach {
    if (project.hasProperty("screenshots")) {
        filter { includeTestsMatching("com.komintsev.chess.screenshots.*") }
        systemProperty("roborazzi.test.record", "true")
        // Каталог для PNG (относительно модуля app)
        systemProperty("chess.screenshots.dir", rootProject.file("docs/screenshots").absolutePath)
        // Скриншоты всегда пересоздаются заново
        outputs.upToDateWhen { false }
    } else {
        exclude("**/screenshots/**")
    }
    maxHeapSize = "2g"
}
