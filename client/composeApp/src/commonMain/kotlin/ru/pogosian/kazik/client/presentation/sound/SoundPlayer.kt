package ru.pogosian.kazik.client.presentation.sound

enum class Sound(val file: String) {
    LEVER("files/lever.wav"),
    SPIN("files/spin.wav"),
    STOP("files/stop.wav"),
    WIN("files/win.wav"),
}

interface SoundPlayer {
    fun play(sound: Sound, loop: Boolean = false)

    fun stop(sound: Sound)
}
