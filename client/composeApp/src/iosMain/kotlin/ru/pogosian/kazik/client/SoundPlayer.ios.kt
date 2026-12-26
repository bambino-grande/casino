package ru.pogosian.kazik.client

import kotlinx.cinterop.ExperimentalForeignApi
import org.jetbrains.compose.resources.ExperimentalResourceApi
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.setActive
import platform.Foundation.NSURL
import ru.pogosian.kazik.client.presentation.sound.Sound
import ru.pogosian.kazik.client.presentation.sound.SoundPlayer
import ru.pogosian.kazik.client.resources.Res

@OptIn(ExperimentalForeignApi::class, ExperimentalResourceApi::class)
class IosSoundPlayer : SoundPlayer {
    private val players = Sound.entries.associateWith { sound ->
        NSURL.URLWithString(Res.getUri(sound.file))?.let { AVAudioPlayer(contentsOfURL = it, error = null) }
    }

    init {
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, error = null)
        AVAudioSession.sharedInstance().setActive(true, error = null)
        players.values.forEach { it?.prepareToPlay() }
    }

    override fun play(sound: Sound, loop: Boolean) {
        val player = players[sound] ?: return
        player.stop()
        player.currentTime = 0.0
        player.numberOfLoops = if (loop) -1 else 0
        player.play()
    }

    override fun stop(sound: Sound) {
        players[sound]?.stop()
    }
}
