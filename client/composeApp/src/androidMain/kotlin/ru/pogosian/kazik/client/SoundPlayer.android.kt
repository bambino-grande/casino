package ru.pogosian.kazik.client

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import org.jetbrains.compose.resources.ExperimentalResourceApi
import ru.pogosian.kazik.client.presentation.sound.Sound
import ru.pogosian.kazik.client.presentation.sound.SoundPlayer
import ru.pogosian.kazik.client.resources.Res

class AndroidSoundPlayer(context: Context) : SoundPlayer {
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
        .build()
    private val loaded = Sound.entries.associateWith { sound -> load(context, sound) }
    private val streams = HashMap<Sound, Int>()

    @OptIn(ExperimentalResourceApi::class)
    private fun load(context: Context, sound: Sound): Int =
        context.assets.openFd(Res.getUri(sound.file).substringAfter("android_asset/")).use { pool.load(it, 1) }

    override fun play(sound: Sound, loop: Boolean) {
        stop(sound)
        streams[sound] = pool.play(loaded.getValue(sound), 1f, 1f, 1, if (loop) -1 else 0, 1f)
    }

    override fun stop(sound: Sound) {
        streams.remove(sound)?.let(pool::stop)
    }
}
