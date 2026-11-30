package com.lotm.spaceodyssey.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural sci-fi sound synthesizer using Android AudioTrack.
 * Generates zero-asset SFX buffers cleanly in memory.
 */
class SoundEngine {

    @Volatile
    var muted: Boolean = false

    private val activeTracks = AtomicInteger(0)
    private val sampleRate = 22050
    private val laserBuf = genSweep(0.11f, 980f, 240f, 0.28f, sawtooth = true)
    private val missileBuf = genNoiseWhoosh(0.28f, 0.30f)
    private val hitBuf = genSweep(0.09f, 420f, 110f, 0.32f, sawtooth = false)
    private val explosionBuf = genExplosion(0.45f, 0.45f)
    private val pickupBuf = genChime(0.18f, 660f, 1120f, 0.28f)
    private val warpBuf = genSweep(0.55f, 120f, 880f, 0.34f, sawtooth = false)
    private val supercruiseBuf = genSweep(0.45f, 160f, 640f, 0.28f, sawtooth = false)
    private val lockBuf = genChime(0.14f, 920f, 1280f, 0.22f)
    private val scanDoneBuf = genChime(0.32f, 523f, 784f, 0.30f)
    private val alertBuf = genSweep(0.16f, 640f, 440f, 0.28f, sawtooth = true)
    private val clickBuf = genSweep(0.04f, 760f, 520f, 0.20f, sawtooth = false)
    private val bhHumBuf = genSweep(0.45f, 58f, 42f, 0.28f, sawtooth = false)
    private val superchargeBuf = genChime(0.38f, 620f, 1480f, 0.34f)
    private val pulsarRadioBuf = genChime(0.14f, 520f, 640f, 0.16f)
    private val chaffBuf = genNoiseWhoosh(0.14f, 0.25f)
    private val cloakBuf = genSweep(0.32f, 580f, 140f, 0.24f, sawtooth = false)
    private val afmuBuf = genChime(0.24f, 440f, 880f, 0.26f)
    private val canopyCrackBuf = genExplosion(0.18f, 0.38f)
    private val railgunBuf = genSweep(0.22f, 1600f, 180f, 0.38f, sawtooth = true)
    private val plasmaBuf = genSweep(0.26f, 240f, 680f, 0.36f, sawtooth = false)
    private val empBuf = genSweep(0.35f, 900f, 95f, 0.34f, sawtooth = false)
    private val gravBombBuf = genSweep(0.45f, 110f, 45f, 0.36f, sawtooth = false)

    private var lastMiningMs = 0L
    private var lastAlertMs = 0L
    private var lastStarRadioMs = 0L

    fun playLaser() = playBuffer(laserBuf)
    fun playMissile() = playBuffer(missileBuf)
    fun playHit() = playBuffer(hitBuf)
    fun playExplosion() = playBuffer(explosionBuf)
    fun playPickup() = playBuffer(pickupBuf)
    fun playWarp() = playBuffer(warpBuf)
    fun playSupercruise() = playBuffer(supercruiseBuf)
    fun playTargetLock() = playBuffer(lockBuf)
    fun playScanComplete() = playBuffer(scanDoneBuf)
    fun playClick() = playBuffer(clickBuf)
    fun playSupercharge() = playBuffer(superchargeBuf)
    fun playChaffOrFlare() = playBuffer(chaffBuf)
    fun playCloakToggle() = playBuffer(cloakBuf)
    fun playAfmuRepair() = playBuffer(afmuBuf)
    fun playCanopyCrack() = playBuffer(canopyCrackBuf)
    fun playRailgun() = playBuffer(railgunBuf)
    fun playPlasma() = playBuffer(plasmaBuf)
    fun playEmp() = playBuffer(empBuf)
    fun playGravityBomb() = playBuffer(gravBombBuf)

    fun playStarRadioTone(freqHz: Float, isBlackHole: Boolean) {
        val now = System.currentTimeMillis()
        if (now - lastStarRadioMs < 1850L) return
        lastStarRadioMs = now
        if (isBlackHole) {
            playBuffer(bhHumBuf)
        } else {
            val clamped = freqHz.coerceIn(90f, 950f)
            if (clamped > 480f) playBuffer(pulsarRadioBuf)
            else playBuffer(genChime(0.18f, clamped, clamped * 1.15f, 0.14f))
        }
    }

    fun playAlert() {
        val now = System.currentTimeMillis()
        if (now - lastAlertMs > 1200L) {
            lastAlertMs = now
            playBuffer(alertBuf)
        }
    }

    fun playMiningPulse() {
        val now = System.currentTimeMillis()
        if (now - lastMiningMs > 180L) {
            lastMiningMs = now
            playBuffer(clickBuf)
        }
    }

    private fun playBuffer(pcm: ShortArray) {
        if (muted || pcm.isEmpty()) return
        if (activeTracks.get() >= 8) return
        try {
            val bytes = pcm.size * 2
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bytes)
                .build()

            activeTracks.incrementAndGet()
            track.write(pcm, 0, pcm.size)
            track.setNotificationMarkerPosition(pcm.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack?) {
                    activeTracks.decrementAndGet()
                    try {
                        t?.stop()
                        t?.release()
                    } catch (_: Throwable) {
                    }
                }
                override fun onPeriodicNotification(t: AudioTrack?) {}
            })
            track.play()
        } catch (_: Throwable) {
            // Audio hardware unavailable in headless/restricted environment
        }
    }

    private fun genSweep(
        durationSec: Float,
        fStart: Float,
        fEnd: Float,
        amp: Float,
        sawtooth: Boolean
    ): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = fStart + (fEnd - fStart) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 4.5f)
            val wave = if (sawtooth) {
                val frac = (phase / (2.0 * PI)) % 1.0
                (frac * 2.0 - 1.0).toFloat()
            } else {
                sin(phase).toFloat()
            }
            out[i] = (wave * env * amp * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun genChime(durationSec: Float, f1: Float, f2: Float, amp: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val progress = i.toFloat() / count
            val f = if (progress < 0.45f) f1 else f2
            val env = exp(-progress * 3.0f)
            val wave = sin(2.0 * PI * f * t).toFloat()
            out[i] = (wave * env * amp * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun genExplosion(durationSec: Float, amp: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val progress = i.toFloat() / count
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.84f + noise * 0.16f
            val rumble = sin(2.0 * PI * (68.0 - 40.0 * progress) * (i.toFloat() / sampleRate)).toFloat()
            val env = exp(-progress * 4.2f)
            val sample = (lp * 0.7f + rumble * 0.35f) * env * amp
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun genNoiseWhoosh(durationSec: Float, amp: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val progress = i.toFloat() / count
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.68f + noise * 0.32f
            val env = sin(progress * PI).toFloat()
            out[i] = (lp * env * amp * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }
}
