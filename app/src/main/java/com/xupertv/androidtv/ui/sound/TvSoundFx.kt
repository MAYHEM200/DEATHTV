package com.xupertv.androidtv.ui.sound

import android.media.AudioManager
import android.view.SoundEffectConstants
import android.view.View

object TvSoundFx {
    @Volatile
    var enabled: Boolean = true

    fun playFocus(view: View?) {
        if (!enabled || view == null) return
        try {
            view.playSoundEffect(SoundEffectConstants.NAVIGATION_RIGHT)
        } catch (_: Exception) {}
    }

    fun playClick(view: View?) {
        if (!enabled || view == null) return
        try {
            view.playSoundEffect(SoundEffectConstants.CLICK)
        } catch (_: Exception) {}
    }
}
