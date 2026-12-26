package ru.pogosian.kazik.client.infrastructure.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import ru.pogosian.kazik.client.business.language
import ru.pogosian.kazik.client.business.settings.DEFAULT_SETTINGS
import ru.pogosian.kazik.client.business.settings.Settings

private const val SETTINGS = "settings"

class SettingsRepository(private val store: KeyValueStore) {
    private val state = MutableStateFlow(
        store.get(SETTINGS)?.let { runCatching { Json.decodeFromString<Settings>(it) }.getOrNull() } ?: DEFAULT_SETTINGS,
    )
    val settings: StateFlow<Settings> = state

    init {
        language.value = state.value.language
    }

    fun save(settings: Settings) {
        store.set(SETTINGS, Json.encodeToString(settings))
        language.value = settings.language
        state.value = settings
    }
}
