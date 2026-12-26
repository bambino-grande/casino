package ru.pogosian.kazik.client.business.services

import kotlinx.coroutines.flow.StateFlow
import ru.pogosian.kazik.client.business.settings.Settings

interface SettingsService {
    val settings: StateFlow<Settings>

    fun save(settings: Settings)
}
