package ru.pogosian.kazik.client.presentation.sound

import ru.pogosian.kazik.client.business.services.SettingsService

class SwitchableSoundPlayer(private val player: SoundPlayer, private val settings: SettingsService) : SoundPlayer {
    override fun play(sound: Sound, loop: Boolean) {
        if (settings.settings.value.sound) player.play(sound, loop)
    }

    override fun stop(sound: Sound) = player.stop(sound)
}
