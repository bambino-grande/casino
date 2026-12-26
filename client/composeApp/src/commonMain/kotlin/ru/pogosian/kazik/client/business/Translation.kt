package ru.pogosian.kazik.client.business

import androidx.compose.runtime.mutableStateOf
import ru.pogosian.kazik.client.business.settings.Language

val language = mutableStateOf(Language.RU)

fun tr(ru: String, en: String): String = if (language.value == Language.RU) ru else en
