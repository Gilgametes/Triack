package com.triack.app.core.designsystem.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import com.triack.app.core.di.ApplicationScope
import com.triack.app.core.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

val LocalTriackSound = staticCompositionLocalOf<TriackSoundController> {
    NoOpTriackSoundController
}

@Stable
interface TriackSoundController {
    fun play(effect: TriackSoundEffect)

    fun preview(effect: TriackSoundEffect, profile: SoundProfile, volume: Float)
}

object NoOpTriackSoundController : TriackSoundController {
    override fun play(effect: TriackSoundEffect) = Unit

    override fun preview(effect: TriackSoundEffect, profile: SoundProfile, volume: Float) = Unit
}

@Singleton
class TriackSoundEngine @Inject constructor(
    @ApplicationContext private val appContext: Context,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : TriackSoundController {

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var volume: Float = 0.65f

    @Volatile
    var currentProfile: SoundProfile = SoundProfile.CRYSTAL

    private val soundPool: SoundPool? = runCatching {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()
    }.getOrNull()

    private val loadedIds = ConcurrentHashMap<Pair<SoundProfile, TriackSoundEffect>, Int>()
    private val lastPlayedMs = ConcurrentHashMap<TriackSoundEffect, Long>()

    init {
        if (soundPool != null) {
            preloadProfileAsync(SoundProfile.CRYSTAL)
        }
    }

    fun updateConfiguration(
        enabled: Boolean,
        profile: SoundProfile,
        volume: Float,
    ) {
        this.enabled = enabled
        this.currentProfile = profile
        this.volume = volume.coerceIn(0f, 1f)
        if (enabled && profile != SoundProfile.SILENT) {
            preloadProfileAsync(profile)
        }
    }

    override fun play(effect: TriackSoundEffect) {
        val profile = currentProfile
        if (!enabled || profile == SoundProfile.SILENT || volume <= 0.01f) return
        val now = android.os.SystemClock.uptimeMillis()
        val prev = lastPlayedMs[effect] ?: 0L
        if (now - prev < MIN_COOLDOWN_MS) return
        lastPlayedMs[effect] = now
        triggerPlayback(effect = effect, profile = profile, userVolume = volume)
    }

    override fun preview(
        effect: TriackSoundEffect,
        profile: SoundProfile,
        volume: Float,
    ) {
        if (profile == SoundProfile.SILENT) return
        triggerPlayback(effect = effect, profile = profile, userVolume = volume.coerceIn(0.15f, 1f))
    }

    private fun triggerPlayback(
        effect: TriackSoundEffect,
        profile: SoundProfile,
        userVolume: Float,
    ) {
        val pool = soundPool ?: return
        val key = profile to effect
        val cachedId = loadedIds[key]
        val finalGain = (userVolume * effect.baseGainMultiplier * MAX_OUTPUT_HEADROOM).coerceIn(0.01f, 0.42f)
        if (cachedId != null && cachedId > 0) {
            runCatching {
                pool.play(cachedId, finalGain, finalGain, 1, 0, 1.0f)
            }
            return
        }
        applicationScope.launch(ioDispatcher) {
            val id = loadSingleCue(pool, profile, effect)
            if (id > 0) {
                runCatching {
                    pool.play(id, finalGain, finalGain, 1, 0, 1.0f)
                }
            }
        }
    }

    private fun preloadProfileAsync(profile: SoundProfile) {
        val pool = soundPool ?: return
        if (profile == SoundProfile.SILENT) return
        applicationScope.launch(ioDispatcher) {
            TriackSoundEffect.entries.forEach { effect ->
                if (!loadedIds.containsKey(profile to effect)) {
                    loadSingleCue(pool, profile, effect)
                }
            }
        }
    }

    private fun loadSingleCue(
        pool: SoundPool,
        profile: SoundProfile,
        effect: TriackSoundEffect,
    ): Int = runCatching {
        val dir = File(appContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
        val file = File(dir, "sfx_${profile.name.lowercase()}_${effect.name.lowercase()}.wav")
        if (!file.exists() || file.length() == 0L) {
            file.writeBytes(TriackSoundSynthesizer.generateWavBytes(effect = effect, profile = profile))
        }
        val id = pool.load(file.absolutePath, 1)
        if (id > 0) {
            loadedIds[profile to effect] = id
        }
        id
    }.getOrDefault(0)

    private companion object {
        const val CACHE_DIR_NAME = "triack_sfx_v1"
        const val MIN_COOLDOWN_MS = 28L
        const val MAX_OUTPUT_HEADROOM = 0.45f
    }
}
