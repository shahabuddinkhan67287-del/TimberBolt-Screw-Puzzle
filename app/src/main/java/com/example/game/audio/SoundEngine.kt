package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.game.model.GameSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Optimized procedural ASMR wooden & metallic sound engine.
 * - Pre-synthesizes and caches PCM waveforms once (zero per-tap trig synthesis or ShortArray churn).
 * - Uses a bounded single-threaded playback queue with a small pool of reusable AudioTrack voices
 *   to eliminate AudioFlinger binder churn, audio crackle, and coroutine storms during rapid taps.
 * - Scales ambient chord pads from pre-cached buffers with clean release() teardown.
 */
class SoundEngine(context: Context) {

    private enum class SfxKey {
        WOOD_TAP, SCREW_UNSCREW, SCREW_TRAY, SCREW_HOLE, SCREW_SEAT, WOOD_SLIDE, PLANK_FALL,
        BLOCKED, BOUNCE, RECYCLE, BUTTON, HINT, REWARD, VICTORY, FAILURE
    }

    private data class PlaybackCmd(val pcm: ShortArray, val gain: Float)

    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var settings = GameSettings()
    private var musicJob: Job? = null
    private var musicTrack: AudioTrack? = null

    private val sfxCache = ConcurrentHashMap<SfxKey, ShortArray>()
    private val releaseCache = ConcurrentHashMap<Int, ShortArray>()
    private val chordCache = ArrayList<ShortArray>(4)
    private val sfxChannel = Channel<PlaybackCmd>(capacity = 8)
    private val voicePool = Array<AudioTrack?>(3) { null }
    private val nextVoice = AtomicInteger(0)
    @Volatile private var released = false
    private var lastTapMs = 0L
    private var lastBounceMs = 0L
    private var lastSlideMs = 0L
    private var lastHapticMs = 0L

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    init {
        // Warm cache & dedicated SFX playback worker off the main thread
        scope.launch {
            prewarmCache()
            for (cmd in sfxChannel) {
                if (released) break
                playStaticPooled(cmd.pcm, cmd.gain)
            }
        }
    }

    private fun prewarmCache() {
        sfxCache[SfxKey.WOOD_TAP] = synthesizeWoodKnock(260f, 0.07f, 0.55f)
        sfxCache[SfxKey.SCREW_UNSCREW] = synthesizeRatchet(0.18f, 0.52f)
        sfxCache[SfxKey.SCREW_TRAY] = synthesizeBrassClink(1280f, 0.11f, 0.34f)
        sfxCache[SfxKey.SCREW_HOLE] = synthesizeWoodKnock(390f, 0.08f, 0.44f)
        sfxCache[SfxKey.SCREW_SEAT] = mix(
            synthesizeWoodKnock(440f, 0.095f, 0.46f),
            concatWithOffset(ShortArray(0), synthesizeBrassClink(1120f, 0.065f, 0.22f), 0.014f)
        )
        sfxCache[SfxKey.WOOD_SLIDE] = synthesizeWoodSlide(0.16f, 0.24f)
        sfxCache[SfxKey.PLANK_FALL] = mix(
            synthesizeWoodKnock(122f, 0.13f, 0.34f),
            synthesizeWoodSlide(0.11f, 0.15f)
        )
        sfxCache[SfxKey.BLOCKED] = run {
            val k1 = synthesizeWoodKnock(160f, 0.06f, 0.44f)
            val gap = ShortArray((sampleRate * 0.045f).toInt())
            val k2 = synthesizeWoodKnock(135f, 0.07f, 0.40f)
            k1 + gap + k2
        }
        sfxCache[SfxKey.BOUNCE] = synthesizeWoodKnock(178f, 0.085f, 0.28f)
        sfxCache[SfxKey.RECYCLE] = concatWithOffset(
            synthesizeMarimba(659.25f, 0.14f, 0.30f),
            synthesizeMarimba(880f, 0.18f, 0.30f),
            0.055f
        )
        sfxCache[SfxKey.BUTTON] = synthesizeWoodKnock(520f, 0.045f, 0.30f)
        sfxCache[SfxKey.HINT] = concatWithOffset(
            synthesizeMarimba(587.33f, 0.16f, 0.36f),
            synthesizeMarimba(880f, 0.22f, 0.36f),
            0.08f
        )
        sfxCache[SfxKey.REWARD] = concatWithOffset(
            concatWithOffset(
                synthesizeMarimba(523.25f, 0.14f, 0.40f),
                synthesizeMarimba(659.25f, 0.14f, 0.40f),
                0.07f
            ),
            synthesizeMarimba(783.99f, 0.26f, 0.44f),
            0.14f
        )
        sfxCache[SfxKey.VICTORY] = run {
            val notes = listOf(523.25f, 659.25f, 783.99f, 1046.5f)
            var out = ShortArray(0)
            notes.forEachIndexed { idx, f ->
                val tone = synthesizeMarimba(f, if (idx == notes.lastIndex) 0.46f else 0.20f, 0.44f)
                out = concatWithOffset(out, tone, idx * 0.085f)
            }
            out
        }
        sfxCache[SfxKey.FAILURE] = concatWithOffset(
            synthesizeWoodKnock(290f, 0.16f, 0.46f),
            synthesizeWoodKnock(215f, 0.24f, 0.46f),
            0.14f
        )
        // Pre-cache plank release combo variations (1..6)
        for (combo in 1..6) {
            val pitchShift = 1f + (combo - 1) * 0.08f
            val thud = synthesizeWoodKnock(148f * pitchShift, 0.16f, 0.60f)
            val chime = synthesizeMarimba(440f * pitchShift, 0.22f, 0.34f)
            releaseCache[combo] = mix(thud, chime)
        }
        // Pre-cache ambient pad chords once
        val chords = listOf(
            floatArrayOf(220f, 277.18f, 329.63f),
            floatArrayOf(196f, 246.94f, 293.66f),
            floatArrayOf(174.61f, 220f, 261.63f),
            floatArrayOf(164.81f, 196f, 246.94f)
        )
        chords.forEach { chord ->
            chordCache += synthesizePad(chord, durationSec = 3.0f, volume = 0.14f)
        }
    }

    fun updateSettings(newSettings: GameSettings) {
        val prevMusic = settings.musicVolume
        val prevMuted = settings.muted
        settings = newSettings
        if (settings.muted || settings.musicVolume <= 0.01f) {
            stopMusic()
        } else {
            try {
                musicTrack?.setVolume(settings.musicVolume.coerceIn(0f, 1f))
            } catch (_: Exception) {
            }
            if (prevMuted || prevMusic <= 0.01f || musicJob == null) {
                startMusicIfNeeded()
            }
        }
    }

    fun startMusicIfNeeded() {
        if (released || settings.muted || settings.musicVolume <= 0.01f || musicJob?.isActive == true) return
        musicJob = scope.launch {
            var chordIdx = 0
            while (isActive && !released) {
                if (!settings.muted && settings.musicVolume > 0.01f && chordCache.isNotEmpty()) {
                    val pcm = chordCache[chordIdx % chordCache.size]
                    playMusicChord(pcm, settings.musicVolume.coerceIn(0f, 1f))
                    chordIdx++
                }
                delay(2950)
            }
        }
    }

    fun stopMusic() {
        musicJob?.cancel()
        musicJob = null
        try {
            musicTrack?.pause()
            musicTrack?.flush()
        } catch (_: Exception) {
        }
    }

    fun release() {
        released = true
        stopMusic()
        sfxChannel.close()
        for (i in voicePool.indices) {
            try {
                voicePool[i]?.stop()
                voicePool[i]?.release()
            } catch (_: Exception) {
            }
            voicePool[i] = null
        }
        try {
            musicTrack?.stop()
            musicTrack?.release()
        } catch (_: Exception) {
        }
        musicTrack = null
        scope.cancel()
    }

    // ---- Public Sound Effects ----

    fun playWoodTap() {
        triggerHaptic(12, 70)
        val now = System.currentTimeMillis()
        if (now - lastTapMs < 45L) return
        lastTapMs = now
        val asmrBoost = if (settings.asmrMode) 1.0f else 0.78f
        enqueue(SfxKey.WOOD_TAP, settings.soundVolume * asmrBoost)
    }

    fun playScrewUnscrew() {
        triggerHaptic(22, 120)
        val gain = settings.soundVolume * (if (settings.asmrMode) 1.0f else 0.7f)
        enqueue(SfxKey.SCREW_UNSCREW, gain)
    }

    fun playScrewToTray() {
        enqueue(SfxKey.SCREW_TRAY, settings.soundVolume)
    }

    fun playScrewToHole() {
        val now = System.currentTimeMillis()
        if (now - lastSlideMs >= 90L) {
            lastSlideMs = now
            val gain = settings.soundVolume * (if (settings.asmrMode) 0.92f else 0.65f)
            enqueue(SfxKey.WOOD_SLIDE, gain)
        }
    }

    fun playScrewSeat() {
        triggerHaptic(18, 102)
        val gain = settings.soundVolume * (if (settings.asmrMode) 1.0f else 0.78f)
        enqueue(SfxKey.SCREW_SEAT, gain)
    }

    fun playWoodSlide() {
        val now = System.currentTimeMillis()
        if (now - lastSlideMs < 130L) return
        lastSlideMs = now
        val gain = settings.soundVolume * (if (settings.asmrMode) 0.85f else 0.55f)
        enqueue(SfxKey.WOOD_SLIDE, gain)
    }

    fun playBlockedKnock() {
        triggerHaptic(32, 150)
        enqueue(SfxKey.BLOCKED, settings.soundVolume)
    }

    fun playPlankRelease(combo: Int = 1) {
        triggerHaptic(28, 165)
        if (!canPlaySfx()) return
        val key = combo.coerceIn(1, 6)
        val pcm = releaseCache[key] ?: return
        sfxChannel.trySend(PlaybackCmd(pcm, settings.soundVolume.coerceIn(0f, 1f)))
    }

    fun playPlankBounce() {
        val now = System.currentTimeMillis()
        if (now - lastBounceMs < 110L) return
        lastBounceMs = now
        triggerHaptic(14, 72)
        enqueue(SfxKey.PLANK_FALL, settings.soundVolume)
    }

    fun playRecycleSparkle() {
        enqueue(SfxKey.RECYCLE, settings.soundVolume)
    }

    fun playButtonClick() {
        triggerHaptic(8, 55)
        enqueue(SfxKey.BUTTON, settings.soundVolume)
    }

    fun playHint() {
        triggerHaptic(16, 90)
        enqueue(SfxKey.HINT, settings.soundVolume)
    }

    fun playReward() {
        triggerHaptic(28, 150)
        enqueue(SfxKey.REWARD, settings.soundVolume)
    }

    fun playVictory() {
        triggerHaptic(60, 210)
        enqueue(SfxKey.VICTORY, settings.soundVolume)
    }

    fun playFailure() {
        triggerHaptic(55, 190)
        enqueue(SfxKey.FAILURE, settings.soundVolume)
    }

    private fun enqueue(key: SfxKey, gain: Float) {
        if (released || !canPlaySfx()) return
        val pcm = sfxCache[key] ?: return
        sfxChannel.trySend(PlaybackCmd(pcm, gain.coerceIn(0f, 1f)))
    }

    private fun canPlaySfx(): Boolean = !settings.muted && settings.soundVolume > 0.01f

    private fun triggerHaptic(durationMs: Long, amplitude: Int) {
        if (!settings.vibrationEnabled || vibrator == null) return
        val now = System.currentTimeMillis()
        if (now - lastHapticMs < 32L) return
        lastHapticMs = now
        try {
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun buildTrack(bufferBytes: Int, usage: Int): AudioTrack {
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun playStaticPooled(pcm: ShortArray, gain: Float) {
        if (pcm.isEmpty() || released) return
        val idx = (nextVoice.getAndIncrement() and 0x7FFF) % voicePool.size
        try {
            val minBytes = AudioTrack.getMinBufferSize(
                sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(8192)
            var track = voicePool[idx]
            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                track = buildTrack(minBytes, AudioAttributes.USAGE_GAME)
                voicePool[idx] = track
            }
            track.setVolume(gain)
            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                track.play()
            }
            track.write(pcm, 0, pcm.size, AudioTrack.WRITE_NON_BLOCKING)
        } catch (_: Exception) {
            // Silently ignore on headless devices without audio sink
        }
    }

    private fun playMusicChord(pcm: ShortArray, gain: Float) {
        if (pcm.isEmpty() || released) return
        try {
            val bufBytes = (sampleRate * 4).coerceAtLeast(16384)
            var track = musicTrack
            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                track = buildTrack(bufBytes, AudioAttributes.USAGE_GAME)
                musicTrack = track
            }
            track.setVolume(gain)
            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                track.play()
            }
            track.write(pcm, 0, pcm.size, AudioTrack.WRITE_NON_BLOCKING)
        } catch (_: Exception) {
        }
    }

    // ---- PCM Synthesizers (called once during prewarmCache) ----

    private fun synthesizeWoodKnock(baseFreq: Float, duration: Float, vol: Float): ShortArray {
        val len = (sampleRate * duration).toInt().coerceAtLeast(1)
        val out = ShortArray(len)
        val v = vol.coerceIn(0f, 0.85f)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 36f)
            val freqDrop = baseFreq * (1f + 0.6f * exp(-t * 50f))
            val body = sin(2.0 * PI * freqDrop * t) * 0.72 +
                sin(2.0 * PI * (freqDrop * 2.42f) * t) * 0.22 +
                (Random.nextFloat() * 2f - 1f) * 0.16 * exp(-t * 95f)
            out[i] = (body * env * v * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeRatchet(duration: Float, vol: Float): ShortArray {
        val len = (sampleRate * duration).toInt().coerceAtLeast(1)
        val out = ShortArray(len)
        val v = vol.coerceIn(0f, 0.8f)
        val tickPositions = floatArrayOf(0.01f, 0.055f, 0.105f)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            var sample = 0.0
            for (idx in tickPositions.indices) {
                val dt = t - tickPositions[idx]
                if (dt >= 0f && dt < 0.03f) {
                    val env = exp(-dt * 190f)
                    val f = 920f + idx * 180f
                    sample += (sin(2.0 * PI * f * dt) * 0.7 + (Random.nextFloat() * 2f - 1f) * 0.3) * env
                }
            }
            val riseEnv = if (t > 0.08f) exp(-(t - 0.08f) * 18f) * ((t - 0.08f) / 0.03f).coerceAtMost(1f) else 0f
            val riseFreq = 460f + t * 2400f
            sample += sin(2.0 * PI * riseFreq * t) * riseEnv * 0.42
            out[i] = (sample * v * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeBrassClink(freq: Float, duration: Float, vol: Float): ShortArray {
        val len = (sampleRate * duration).toInt().coerceAtLeast(1)
        val out = ShortArray(len)
        val v = vol.coerceIn(0f, 0.8f)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 32f)
            val s = sin(2.0 * PI * freq * t) * 0.65 + sin(2.0 * PI * freq * 2.71 * t) * 0.35
            out[i] = (s * env * v * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeWoodSlide(duration: Float, vol: Float): ShortArray {
        val len = (sampleRate * duration).toInt().coerceAtLeast(1)
        val out = ShortArray(len)
        val v = vol.coerceIn(0f, 0.6f)
        var prev = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val norm = (i.toFloat() / len).coerceIn(0f, 1f)
            val env = sin(norm * PI).toFloat() * exp(-t * 3.5f)
            val noise = Random.nextFloat() * 2f - 1f
            // Simple warm low-pass filter so friction sounds like satin timber instead of harsh hiss
            prev += (noise - prev) * 0.14f
            val body = prev * 0.78f + sin(2.0 * PI * (190f + 55f * norm) * t).toFloat() * 0.22f
            out[i] = (body * env * v * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeMarimba(freq: Float, duration: Float, vol: Float): ShortArray {
        val len = (sampleRate * duration).toInt().coerceAtLeast(1)
        val out = ShortArray(len)
        val v = vol.coerceIn(0f, 0.8f)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val attack = (t / 0.006f).coerceAtMost(1f)
            val env = attack * exp(-t * 11.5f)
            val s = sin(2.0 * PI * freq * t) * 0.8 + sin(2.0 * PI * freq * 3.98 * t) * 0.16
            out[i] = (s * env * v * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizePad(freqs: FloatArray, durationSec: Float, volume: Float): ShortArray {
        val len = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(len)
        val v = volume.coerceIn(0f, 0.25f)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val fadeIn = (t / 0.7f).coerceAtMost(1f)
            val fadeOut = ((durationSec - t) / 0.9f).coerceIn(0f, 1f)
            val env = fadeIn * fadeOut
            var sum = 0.0
            for (f in freqs) {
                sum += sin(2.0 * PI * f * t) / freqs.size
            }
            out[i] = (sum * env * v * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun mix(a: ShortArray, b: ShortArray): ShortArray {
        val len = maxOf(a.size, b.size)
        val out = ShortArray(len)
        for (i in 0 until len) {
            val av = if (i < a.size) a[i].toInt() else 0
            val bv = if (i < b.size) b[i].toInt() else 0
            out[i] = (av + bv).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun concatWithOffset(base: ShortArray, overlay: ShortArray, offsetSec: Float): ShortArray {
        val offset = (sampleRate * offsetSec).toInt().coerceAtLeast(0)
        val len = maxOf(base.size, offset + overlay.size)
        val out = ShortArray(len)
        base.copyInto(out)
        for (i in overlay.indices) {
            val idx = offset + i
            out[idx] = (out[idx].toInt() + overlay[i].toInt())
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
