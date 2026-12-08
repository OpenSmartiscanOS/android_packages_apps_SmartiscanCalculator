package org.smartiscan.calculator

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import org.smartiscan.sdk.theme.ThemeManager

/** The key sound (A11 HammerSound): themed, volume 0.3. Silent when the theme has no sound. */
class HammerSound(ctx: Context) {
    private var pool: SoundPool? = null
    private var soundId = 0
    private var loaded = false

    init {
        val afd = try {
            ThemeManager.from(ctx).openSound(KEY_DOWN)
        } catch (e: Exception) {
            null
        }
        if (afd != null) {
            val p = SoundPool.Builder()
                .setMaxStreams(16)
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                .build()
            p.setOnLoadCompleteListener { sp, id, status ->
                if (status == 0) {
                    loaded = true
                    // a silent play makes the first real key press come without delay (A11)
                    sp.play(id, 0f, 0f, 0, 0, 10f)
                }
            }
            soundId = p.load(afd, 1)
            try {
                afd.close()
            } catch (e: Exception) {
            }
            pool = p
        }
    }

    fun playDown() {
        if (loaded) pool?.play(soundId, VOLUME, VOLUME, 0, 0, 1f)
    }

    fun release() {
        pool?.release()
        pool = null
    }

    companion object {
        const val KEY_DOWN = "app.calculator.sound.keypad_down"
        private const val VOLUME = 0.3f
    }
}
