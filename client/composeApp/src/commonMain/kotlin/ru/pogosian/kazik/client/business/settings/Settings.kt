package ru.pogosian.kazik.client.business.settings

import kotlinx.serialization.Serializable

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class Language { RU, EN }

@Serializable
data class Settings(val theme: ThemeMode, val language: Language, val sound: Boolean, val avatar: String, val revealPrizes: Boolean)

val DEFAULT_SETTINGS = Settings(
    theme = ThemeMode.SYSTEM,
    language = Language.RU,
    sound = true,
    avatar = "CAPY",
    revealPrizes = false,
)
