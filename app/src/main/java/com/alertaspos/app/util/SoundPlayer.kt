package com.alertaspos.app.util

import android.media.AudioManager
import android.media.ToneGenerator

object SoundPlayer {
    fun sonarCampanaPrueba() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 260)
        }
    }
}
