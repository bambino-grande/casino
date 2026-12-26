package ru.pogosian.kazik.client.business.services

import kotlinx.coroutines.flow.StateFlow
import ru.pogosian.kazik.client.business.settings.Settings
import ru.pogosian.kazik.client.infrastructure.repository.SettingsRepository

class SettingsServiceImpl(private val repository: SettingsRepository) : SettingsService {
    override val settings: StateFlow<Settings> get() = repository.settings

    override fun save(settings: Settings) = repository.save(settings)
}
