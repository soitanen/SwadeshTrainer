package com.swadesh.trainer.ui

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Короткий звуковой сигнал ошибки: системный тон ToneGenerator,
 * без аудиофайлов и без разрешений. Инициализация и воспроизведение
 * обёрнуты в runCatching — на экзотических устройствах без аудио
 * приложение просто останется без звука, но не упадёт.
 */
class SoundFx {
    private val tone: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, 80)
    }.getOrNull()

    /** Короткий «негативный» сигнал при неправильном ответе. */
    fun error() {
        runCatching { tone?.startTone(ToneGenerator.TONE_PROP_NACK, 200) }
    }

    fun release() {
        runCatching { tone?.release() }
    }
}
