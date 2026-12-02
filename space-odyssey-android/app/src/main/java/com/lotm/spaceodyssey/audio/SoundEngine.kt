package com.lotm.spaceodyssey.audio

import com.lotm.spaceodyssey.game.EngineLog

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

    /** (#81) Counted and logged instead of swallowed, so a dead audio device is diagnosable. */
    @Volatile
    var audioFailures: Long = 0L
        private set

    // ---- Section 16: Audio, Music & Sound Mixing (751-800) ----
    val mixer = AudioMixer()
    val synth = AudioSynth(sampleRate)
    /** Maximum simultaneous voices; lower tiers steal the oldest (#792). */
    @Volatile
    var maxVoices: Int = 10
    /** (#793) Physical audio realism: the vacuum outside is silent. */
    @Volatile
    var vacuumRealism: Boolean = false
    private val voiceStartMs = ArrayList<Long>(16)
    private var lastRcsMs = 0L
    private var lastCreakMs = 0L
    private var lastProximityMs = 0L
    private var lastBeepUrgency = -1f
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

    /** Open voices, ordered oldest first for deterministic voice stealing. */
    private val playbackLock = Any()
    private val liveTracks = mutableListOf<AudioTrack>()
    private var loopingMusicTrack: AudioTrack? = null
    private var loopingMusicMood: MusicMood? = null
    @Volatile private var playbackPaused = false

    /** Pause active voices on app/lifecycle or focus interruptions (#817-#818). */
    fun pausePlayback() {
        playbackPaused = true
        val snapshot = synchronized(playbackLock) { liveTracks.toList() }
        snapshot.forEach { track ->
            try { track.pause() } catch (e: Exception) {
                EngineLog.warn("SoundEngine", "pause failed", e)
            }
        }
    }

    /** Resume only when the platform has granted focus again. */
    fun resumePlayback() {
        playbackPaused = false
        val snapshot = synchronized(playbackLock) { liveTracks.toList() }
        if (muted) return
        snapshot.forEach { track ->
            try { track.play() } catch (e: Exception) {
                EngineLog.warn("SoundEngine", "resume failed", e)
            }
        }
    }

    /** Focus ducking lowers non-UI buses; focus loss pauses every live voice. */
    fun onAudioFocusChanged(state: AudioFocusState) {
        when (state) {
            AudioFocusState.GAIN -> {
                mixer.focusDuckFactor = 1f
                resumePlayback()
            }
            AudioFocusState.DUCK -> mixer.focusDuckFactor = 0.25f
            AudioFocusState.LOSS_TRANSIENT, AudioFocusState.LOSS -> {
                mixer.focusDuckFactor = 1f
                pausePlayback()
            }
        }
    }

    /** Stop and release every track, balancing active voice accounting exactly once. */
    fun release() {
        playbackPaused = true
        val tracks = synchronized(playbackLock) {
            liveTracks.toList().also {
                liveTracks.clear()
                loopingMusicTrack = null
                loopingMusicMood = null
                activeTracks.set(0)
            }
        }
        tracks.forEach(::stopAndRelease)
    }

    private fun stopAndRelease(track: AudioTrack) {
        try { track.stop() } catch (e: Exception) {
            EngineLog.warn("SoundEngine", "stop during release failed", e)
        }
        try { track.release() } catch (e: Exception) {
            EngineLog.warn("SoundEngine", "release during shutdown failed", e)
        }
    }

    private fun retireTrack(track: AudioTrack) {
        val wasActive = synchronized(playbackLock) {
            val removed = liveTracks.remove(track)
            if (removed) {
                activeTracks.updateAndGet { (it - 1).coerceAtLeast(0) }
                if (loopingMusicTrack === track) {
                    loopingMusicTrack = null
                    loopingMusicMood = null
                }
            }
            removed
        }
        if (wasActive) stopAndRelease(track)
    }

    fun playLaser() = playBus(laserBuf, AudioBus.SFX)
    fun playMissile() = playBus(missileBuf, AudioBus.SFX)
    fun playHit() = playBus(hitBuf, AudioBus.SFX)
    fun playExplosion() = playBus(explosionBuf, AudioBus.SFX)
    fun playPickup() = playBus(pickupBuf, AudioBus.UI)
    fun playWarp() = playBus(warpBuf, AudioBus.SFX)
    fun playSupercruise() = playBus(supercruiseBuf, AudioBus.SFX)
    fun playTargetLock() = playBus(lockBuf, AudioBus.UI)
    fun playScanComplete() = playBus(scanDoneBuf, AudioBus.UI)
    fun playClick() = playBus(clickBuf, AudioBus.UI)
    fun playSupercharge() = playBus(superchargeBuf, AudioBus.SFX)
    fun playChaffOrFlare() = playBus(chaffBuf, AudioBus.SFX)
    fun playCloakToggle() = playBus(cloakBuf, AudioBus.SFX)
    fun playAfmuRepair() = playBus(afmuBuf, AudioBus.SFX)
    fun playCanopyCrack() = playBus(canopyCrackBuf, AudioBus.SFX)
    fun playRailgun() = playBus(railgunBuf, AudioBus.SFX)
    fun playPlasma() = playBus(plasmaBuf, AudioBus.SFX)
    fun playEmp() = playBus(empBuf, AudioBus.SFX)
    fun playGravityBomb() = playBus(gravBombBuf, AudioBus.SFX)

    // =========================================================================
    // Section 16: Audio, Music & Sound Mixing (751-800)
    // =========================================================================

    /** (#754) Pulsar click train + carrier hum, pan-aware. */
    fun playPulsarClicks(rateHz: Float, pan: Float = 0f) =
        playBus(synth.pulsarClicks(rateHz), AudioBus.RADIO, pan)

    /** (#755) Sub-bass gravitational rumble. */
    fun playGravityRumble(pan: Float = 0f) =
        playBus(synth.gravityRumble(), AudioBus.AMBIENCE, pan)

    /** (#758, #759) Hull-specific engine drone responding to throttle. */
    fun playEngineDrone(baseHz: Float, timbre: Float, throttle: Float) =
        playBus(synth.engineDrone(baseHz = baseHz, timbre = timbre, throttle = throttle), AudioBus.SFX)

    /** (#760) Doppler fly-by. */
    fun playDopplerPass(approachHz: Float, pan: Float = 0f) =
        playBus(synth.dopplerPass(approachHz), AudioBus.SFX, pan)

    /** (#761) Hull creak, throttled so it never spams. */
    fun playHullCreak() {
        val now = System.currentTimeMillis()
        if (now - lastCreakMs < 900L) return
        lastCreakMs = now
        playBus(synth.hullCreak(), AudioBus.SFX)
    }

    /** (#762) Shield crackle. */
    fun playShieldCrackle() = playBus(synth.shieldCrackle(), AudioBus.SFX)

    /** (#763) Canopy implosion + vacuum muffle latch. */
    fun playCanopyImplosion() {
        mixer.vacuumMuffled = true
        playBus(synth.canopyImplosion(), AudioBus.SFX)
    }

    /** Re-pressurise the cockpit and restore normal audio (#763). */
    fun restoreCabinPressure() {
        mixer.vacuumMuffled = false
    }

    /** (#764) Weapon-specific voices: railgun / plasma / autocannon. */
    fun playWeaponVoice(kind: String) {
        when (kind) {
            "railgun" -> playBus(synth.uiClick("error", 0.42f), AudioBus.SFX)
            "plasma" -> playBus(plasmaBuf, AudioBus.SFX)
            "autocannon" -> playBus(laserBuf, AudioBus.SFX)
            "beam" -> playBus(synth.miningLaserHum(true, 0.4f, 0.3f), AudioBus.SFX)
            else -> playBus(laserBuf, AudioBus.SFX)
        }
    }

    /** (#766) Rock / crystal fracture crunch. */
    fun playRockFracture(precious: Boolean) =
        playBus(synth.uiClick(if (precious) "buy" else "error", 0.30f), AudioBus.SFX)

    /** (#767) Deep explosion sub-boom. */
    fun playExplosionSubBoom() = playBus(synth.explosionSubBoom(), AudioBus.SFX)

    /** (#768) Mischief-scaled alert: soft click, missile tone, emergency siren. */
    fun playAlertLevel(level: Int) {
        when {
            level <= 0 -> playBus(synth.uiClick("tab", 0.18f), AudioBus.UI)
            level == 1 -> playBus(synth.uiClick("confirm", 0.26f), AudioBus.SHIP_AI)
            level == 2 -> playBus(synth.uiClick("error", 0.34f), AudioBus.SHIP_AI)
            else -> playBus(alertBuf, AudioBus.SHIP_AI)
        }
    }

    /** (#769) Morse distress beacon. */
    fun playMorseDistress(pattern: String = ".-..---", pan: Float = 0f) =
        playBus(synth.morseBurst(pattern), AudioBus.RADIO, pan)

    /** Typed UI cue; safe fallback strings are retained only for older callers. */
    fun playUiVoice(kind: UiVoiceKind) = playBus(synth.uiClick(kind.key), AudioBus.UI)

    @Deprecated("Use UiVoiceKind to keep UI cues within the supported catalogue")
    fun playUiVoice(kind: String) = playUiVoice(UiVoiceKind.from(kind))

    /** (#771) Fuel-scoop plasma whoosh. */
    fun playFuelScoopWhoosh() = playBus(synth.fuelScoopWhoosh(), AudioBus.AMBIENCE)

    /** (#773) Atmospheric entry sonic boom. */
    fun playSonicBoom() = playBus(synth.sonicBoom(), AudioBus.SFX)

    /** (#774) Heat-sink eject clank & hiss. */
    fun playHeatSinkEject() = playBus(synth.heatSinkEject(), AudioBus.SFX)

    /** (#775) RCS nozzle puff, rate-limited. */
    fun playRcsPuff() {
        val now = System.currentTimeMillis()
        if (now - lastRcsMs < 120L) return
        lastRcsMs = now
        playBus(synth.rcsPuff(), AudioBus.SFX)
    }

    /** (#777) Alien ruins whisper. */
    fun playRuinsWhisper() = playBus(synth.ruinsWhisper(), AudioBus.AMBIENCE)

    /** (#781) Level-up fanfare. */
    fun playLevelUpFanfare() = playBus(synth.levelUpFanfare(), AudioBus.UI)

    /** (#782) Power down / up sequence for silent running. */
    fun playPowerSequence(up: Boolean) = playBus(synth.powerSequence(up), AudioBus.SHIP_AI)

    /** (#783) Mining laser hum; precious ore raises the timbre. */
    fun playMiningHum(precious: Boolean) = playBus(synth.miningLaserHum(precious), AudioBus.SFX)

    /** (#784) Ion-storm wind. */
    fun playIonStormWind() = playBus(synth.ionStormWind(), AudioBus.AMBIENCE)

    /** (#785) Shields-online sweep. */
    fun playShieldsOnline() = playBus(synth.shieldsOnline(), AudioBus.SHIP_AI)

    /** (#786) Impact shudder. */
    fun playImpactShudder(pan: Float = 0f) = playBus(synth.impactShudder(), AudioBus.SFX, pan)

    /** (#787) Wingman drone callout. */
    fun playWingmanCallout() = playBus(synth.shipAiChirp(1, 0.26f), AudioBus.SHIP_AI)

    /** (#788) Spectrum ping distinguished per planet class. */
    fun playSpectrumPing(classId: Int) = playBus(synth.spectrumPing(classId), AudioBus.UI)

    /** (#789) Cooling wings / thermal protection. */
    fun playThermalWingDeploy() = playBus(synth.thermalWingDeploy(), AudioBus.SFX)

    /** (#790) Docking clamp + missile reload clunk. */
    fun playDockingClamp() = playBus(synth.dockingClamp(), AudioBus.SFX)

    /** (#794) Planetary thunder. */
    fun playThunder() = playBus(synth.thunder(), AudioBus.AMBIENCE)

    /** (#795) Proximity beep whose pitch tracks the closing distance. */
    fun playProximityBeep(urgencyPct: Float) {
        val now = System.currentTimeMillis()
        val gap = (900L - (urgencyPct * 7f).toLong()).coerceIn(140L, 900L)
        if (now - lastProximityMs < gap) return
        lastProximityMs = now
        lastBeepUrgency = urgencyPct
        playBus(synth.proximityBeep(urgencyPct), AudioBus.SHIP_AI)
    }

    /** (#796) Galaxy-map hover tone per body type. */
    fun playMapHoverTone(kind: String) = playBus(synth.mapHoverTone(kind), AudioBus.UI)

    /** (#797) Station welcome chime matching its economy. */
    fun playStationWelcome(flavour: String) = playBus(synth.stationWelcome(flavour), AudioBus.RADIO)

    /** (#799) Airlock seal. */
    fun playAirlockSeal() = playBus(synth.airlockSeal(), AudioBus.SFX)

    /** (#756, #757) Ship-AI chirp and station control announcement. */
    fun playShipAiChirp(alertLevel: Int = 0) = playBus(synth.shipAiChirp(alertLevel), AudioBus.SHIP_AI)
    fun playControlAnnouncement(kind: String) = playBus(synth.controlAnnouncement(kind), AudioBus.SHIP_AI)

    /** (#780) Ship purchase ring + boot. */
    fun playShipPurchase() = playBus(synth.shipPurchase(), AudioBus.UI)

    /** (#751, #752, #753) Adaptive looped music bed for the given mood. */
    fun playMusicBed(mood: MusicMood) {
        synchronized(playbackLock) {
            val active = loopingMusicTrack
            if (loopingMusicMood == mood && active?.playState == AudioTrack.PLAYSTATE_PLAYING) return
        }
        playBuffer(mixer.mix(synth.musicBed(mood), AudioBus.MUSIC), AudioBus.MUSIC, loop = true, mood = mood)
    }

    fun playStarRadioTone(freqHz: Float, isBlackHole: Boolean) {
        val now = System.currentTimeMillis()
        if (now - lastStarRadioMs < 1850L) return
        lastStarRadioMs = now
        if (isBlackHole) {
            playBus(bhHumBuf, AudioBus.RADIO)
            playBus(synth.gravityRumble(1.6f, 0.30f), AudioBus.AMBIENCE)
        } else {
            val clamped = freqHz.coerceIn(90f, 950f)
            if (clamped > 480f) playBus(synth.pulsarClicks(clamped / 60f), AudioBus.RADIO)
            else playBus(genChime(0.18f, clamped, clamped * 1.15f, 0.14f), AudioBus.RADIO)
        }
    }

    fun playAlert() {
        val now = System.currentTimeMillis()
        if (now - lastAlertMs > 1200L) {
            lastAlertMs = now
            playBus(alertBuf, AudioBus.SHIP_AI)
        }
    }

    fun playMiningPulse() {
        val now = System.currentTimeMillis()
        if (now - lastMiningMs > 180L) {
            lastMiningMs = now
            playBus(clickBuf, AudioBus.SFX)
        }
    }

    /**
     * Section 16 core playback: applies bus gain, panning metadata and voice
     * stealing, then hands the buffer to the AudioTrack pool.
     */
    fun playBus(pcm: ShortArray, bus: AudioBus, pan: Float = 0f) {
        if (pcm.isEmpty()) return
        if (vacuumRealism && (bus == AudioBus.SFX || bus == AudioBus.AMBIENCE)) {
            // Only cockpit-internal sound survives in vacuum-realism mode (#793)
            return
        }
        mixer.panFor(pan, 0f, 0f)
        synchronized(mixer.channelPlays) {
            mixer.channelPlays[bus.name] = (mixer.channelPlays[bus.name] ?: 0) + 1
        }
        mixer.voicesPlayed.incrementAndGet()
        playBuffer(mixer.mix(pcm, bus), bus)
    }

    private fun playBuffer(pcm: ShortArray, bus: AudioBus, loop: Boolean = false, mood: MusicMood? = null) {
        if (muted || playbackPaused || pcm.isEmpty()) return
        var created: AudioTrack? = null
        synchronized(playbackLock) {
            if (muted || playbackPaused) return
            try {
                if (bus == AudioBus.MUSIC && loopingMusicTrack != null) {
                    val previousMusic = loopingMusicTrack!!
                    if (liveTracks.remove(previousMusic)) {
                        activeTracks.updateAndGet { (it - 1).coerceAtLeast(0) }
                        stopAndRelease(previousMusic)
                    }
                    loopingMusicTrack = null
                    loopingMusicMood = null
                }
                val limit = maxVoices.coerceAtLeast(1)
                if (liveTracks.size >= limit) {
                    // Steal the oldest active voice instead of silently dropping
                    // the newest alert. The list is ordered by creation time.
                    val oldest = liveTracks.removeAt(0)
                    if (loopingMusicTrack === oldest) {
                        loopingMusicTrack = null
                        loopingMusicMood = null
                    }
                    activeTracks.updateAndGet { (it - 1).coerceAtLeast(0) }
                    mixer.voicesStolen.incrementAndGet()
                    stopAndRelease(oldest)
                }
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
                created = track
                liveTracks.add(track)
                activeTracks.incrementAndGet()
                val written = track.write(pcm, 0, pcm.size)
                if (written != pcm.size) throw IllegalStateException("AudioTrack.write wrote $written of ${pcm.size} frames")
                if (loop) {
                    val loopResult = track.setLoopPoints(0, written, -1)
                    if (loopResult < 0) throw IllegalStateException("AudioTrack loop setup failed: $loopResult")
                    loopingMusicTrack = track
                    loopingMusicMood = mood
                } else {
                    track.setNotificationMarkerPosition(pcm.size)
                    track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                        override fun onMarkerReached(t: AudioTrack?) {
                            if (t != null) retireTrack(t)
                        }
                        override fun onPeriodicNotification(t: AudioTrack?) = Unit
                    })
                }
                track.play()
            } catch (e: Exception) {
                created?.let(::retireTrack)
                audioFailures += 1
                EngineLog.warn("SoundEngine", "playback failed ($audioFailures total)", e)
            }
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
