package com.example.offlinecardvault.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.example.offlinecardvault.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

interface SoundEffectsPlayer {
    fun playCardSwipe()
    fun playStackLift()
    fun playStackSettle()
    fun playCardTap()
    fun playVaultUnlock()
    fun setEnabled(enabled: Boolean)
}

object NoOpSoundEffectsPlayer : SoundEffectsPlayer {
    override fun playCardSwipe() {}
    override fun playStackLift() {}
    override fun playStackSettle() {}
    override fun playCardTap() {}
    override fun playVaultUnlock() {}
    override fun setEnabled(enabled: Boolean) {}
}

/**
 * Ultra-low-latency offline tactile sound engine backed by Android [SoundPool].
 *
 * Preloads tiny synthesized PCM WAV effects off the main thread and automatically
 * stays silent when the user disables sound effects or when the device is in
 * vibrate/silent ringer mode.
 */
class AndroidVaultSoundEffects(
    context: Context,
    initialEnabled: Boolean
) : SoundEffectsPlayer {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var enabled: Boolean = initialEnabled

    @Volatile
    private var soundPool: SoundPool? = null

    @Volatile
    private var swipeId: Int = 0

    @Volatile
    private var liftId: Int = 0

    @Volatile
    private var settleId: Int = 0

    @Volatile
    private var tapId: Int = 0

    @Volatile
    private var unlockId: Int = 0

    @Volatile
    private var lastScrollTickTimeMs: Long = 0L

    init {
        scope.launch {
            try {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val pool = SoundPool.Builder()
                    .setMaxStreams(4)
                    .setAudioAttributes(attrs)
                    .build()
                swipeId = pool.load(appContext, R.raw.sfx_card_swipe, 1)
                liftId = pool.load(appContext, R.raw.sfx_stack_lift, 1)
                settleId = pool.load(appContext, R.raw.sfx_stack_settle, 1)
                tapId = pool.load(appContext, R.raw.sfx_card_tap, 1)
                unlockId = pool.load(appContext, R.raw.sfx_vault_unlock, 1)
                soundPool = pool
            } catch (_: Throwable) {
                // Keep silent fallback in test or unsupported audio environments.
            }
        }
    }

    override fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    override fun playCardSwipe() {
        playInternal(swipeId, volume = 0.65f, rate = 1.0f)
    }

    override fun playStackLift() {
        playInternal(liftId, volume = 0.60f, rate = 1.0f)
    }

    override fun playStackSettle() {
        playInternal(settleId, volume = 0.65f, rate = 1.0f)
    }

    override fun playCardTap() {
        val now = System.currentTimeMillis()
        if (now - lastScrollTickTimeMs < 45L) return
        lastScrollTickTimeMs = now
        playInternal(tapId, volume = 0.50f, rate = 1.0f)
    }

    override fun playVaultUnlock() {
        playInternal(unlockId, volume = 0.55f, rate = 1.0f)
    }

    private fun playInternal(soundId: Int, volume: Float, rate: Float) {
        if (!enabled || soundId == 0) return
        val pool = soundPool ?: return
        val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        if (ringer != AudioManager.RINGER_MODE_NORMAL) return
        try {
            pool.play(soundId, volume, volume, 1, 0, rate)
        } catch (_: Throwable) {
        }
    }
}
