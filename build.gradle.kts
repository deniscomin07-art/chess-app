// Корневой build-файл: только объявление плагинов (версии берутся из libs.versions.toml)
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
}
