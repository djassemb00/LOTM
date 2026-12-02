package com.lotm.spaceodyssey.audio

import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Section 16 (#751-#800): Audio, Music & Sound Mixing.
 *
 * Independent mixer buses (music / SFX / ship computer / ambience), stereo panning,
 * voice stealing, ducking, dynamic-range compression and physical-audio realism.
 * Everything is still synthesised in memory — no asset pipeline required.
 */
enum class AudioBus(val nameAr: String, val nameEn: String, val defaultVolume: Float) {
    MASTER("الرئيسي", "Master", 1f),
    MUSIC("الموسيقى", "Music", 0.75f),
    SFX("المؤثرات", "SFX", 0.85f),
    SHIP_AI("حاسوب السفينة", "Ship AI", 0.9f),
    AMBIENCE("البيئة", "Ambience", 0.6f),
    RADIO("الراديو", "Radio", 0.7f),
    UI("الواجهة", "UI", 0.7f)
}

/** (#791, #798) Output configuration for the mixer. */
enum class AudioOutputMode(val nameAr: String, val nameEn: String) {
    STEREO("ستيريو كامل", "Full Stereo"),
    HEADPHONES("سماعات أذن (ليل)", "Headphones / Night"),
    SPEAKER("مكبر صوت", "Speaker"),
    MONO("أحادي", "Mono")
}

/** Music moods that cross-fade adaptively (#751, #752, #753, #772). */
enum class MusicMood(val nameAr: String, val nameEn: String) {
    EXPLORATION("استكشاف هادئ", "Calm Exploration"),
    COMBAT("قتال متصاعد", "Escalating Combat"),
    TRADING("تجارة", "Trading"),
    BOSS("زعيم", "Boss Battle"),
    CORE("مركز المجرة", "Galactic Core"),
    BINARY("نظام ثنائي", "Binary System"),
    MYSTERY("غموض الآثار", "Ancient Mystery"),
    VICTORY("انتصار", "Victory"),
    DANGER("خطر", "Danger")
}

/** Explicit, safe UI voice catalogue; unknown legacy strings degrade to TAB. */
enum class UiVoiceKind(val key: String) {
    CONFIRM("confirm"),
    CANCEL("cancel"),
    ERROR("error"),
    TAB("tab"),
    BUY("buy");

    companion object {
        fun from(value: String): UiVoiceKind = entries.firstOrNull {
            it.key.equals(value.trim(), ignoreCase = true)
        } ?: TAB
    }
}

/** Audio focus state supplied by the Android lifecycle adapter. */
enum class AudioFocusState { GAIN, DUCK, LOSS_TRANSIENT, LOSS }

/** (#769) Radio signal classification. */
enum class RadioSignalKind(val nameAr: String, val nameEn: String) {
    DISTRESS("استغاثة", "Distress"),
    MORSE("شفرة مورس", "Morse"),
    PULSAR("نبض نجمي", "Pulsar Beacon"),
    SILENT("صمت", "Silence")
}

/**
 * Section 16 audio mixer. Owns the bus gains, voice accounting and the derived
 * SFX synthesisers used on top of [SoundEngine]'s PCM generators.
 */
class AudioMixer {

    // ---- #778 independent volume sliders ----
    private val busVolume = HashMap<AudioBus, Float>().apply {
        for (b in AudioBus.entries) put(b, b.defaultVolume)
    }
    var outputMode: AudioOutputMode = AudioOutputMode.STEREO
    /** (#798) Dynamic range compression strength 0..100 */
    var dynamicRangePct: Float = 60f
    var nightMode: Boolean = false
    /** Transient system focus ducking, kept separate from the user's faders. */
    @Volatile var focusDuckFactor: Float = 1f
        set(value) { field = value.coerceIn(0f, 1f) }
    /** (#793) Physical-realism mode silences the vacuum outside the cockpit */
    var vacuumRealism: Boolean = false
    /** (#763) Canopy breach: everything outside sounds muffled */
    var vacuumMuffled: Boolean = false
    /** (#764, #792) Live voice statistics for the mixer diagnostics. */
    val voicesPlayed = AtomicInteger(0)
    val voicesStolen = AtomicInteger(0)
    var lastPan: Float = 0f
    var lastDuckFactor: Float = 1f
    val channelPlays = HashMap<String, Int>().apply {
        for (k in AudioBus.entries) put(k.name, 0)
    }

    fun setBusVolume(bus: AudioBus, pct: Float): Float {
        val v = (pct / 100f).coerceIn(0f, 1f)
        busVolume[bus] = v
        return v
    }

    fun busVolume(bus: AudioBus): Float = busVolume[bus] ?: 1f

    fun gain(bus: AudioBus): Float {
        val master = busVolume[AudioBus.MASTER] ?: 1f
        val own = busVolume[bus] ?: 1f
        var g = master * own
        if (vacuumMuffled && (bus == AudioBus.SFX || bus == AudioBus.AMBIENCE || bus == AudioBus.RADIO)) {
            // #763: outside sounds collapse to a deep, dull thud
            g *= 0.28f
        }
        if (vacuumRealism && bus == AudioBus.AMBIENCE) g *= 0.05f
        if (nightMode) g *= 0.85f
        if (bus == AudioBus.MUSIC || bus == AudioBus.SFX || bus == AudioBus.AMBIENCE || bus == AudioBus.RADIO) {
            g *= focusDuckFactor
        }
        return g.coerceIn(0f, 1f)
    }

    /** Applies gain + soft-clip to a PCM buffer (#792, #798, #800). */
    fun mix(pcm: ShortArray, bus: AudioBus): ShortArray {
        val g = gain(bus)
        if (g >= 0.999f) return pcm
        val out = ShortArray(pcm.size)
        val drive = 1f + (100f - dynamicRangePct) / 100f * 0.6f
        for (i in pcm.indices) {
            var s = pcm[i] / 32768f
            s *= g
            if (drive > 1.001f) {
                s = kotlin.math.tanh(s * drive) / drive
            }
            out[i] = (s * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    /** (#776) Computes a stereo pan from a world-relative direction. */
    fun panFor(relX: Float, relY: Float, relZ: Float): Float {
        val len = kotlin.math.sqrt(relX * relX + relY * relY + relZ * relZ)
        lastPan = if (len < 0.0001f) 0f else (relX / len).coerceIn(-1f, 1f)
        return lastPan
    }

    /** (#792) Ducking factor while the ship AI or an announcement is speaking. */
    fun duckFactor(speaking: Boolean, factor: Float = 0.45f): Float {
        lastDuckFactor = if (speaking) factor else 1f
        return lastDuckFactor
    }

    fun reset() {
        voicesPlayed.set(0)
        voicesStolen.set(0)
        lastPan = 0f
        lastDuckFactor = 1f
    }
}

/**
 * Section 16: the extended procedural synthesis catalogue backing the mixer.
 * All generators return 16-bit mono PCM at [sampleRate].
 */
class AudioSynth(val sampleRate: Int = 22050) {

    private fun frames(sec: Float) = (sampleRate * sec).toInt().coerceAtLeast(1)

    private inline fun render(sec: Float, block: (Int, Float) -> Float): ShortArray {
        val n = frames(sec)
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            out[i] = (block(i, t).coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    /** (#754) NASA-style pulsar click train. */
    fun pulsarClicks(rateHz: Float, amp: Float = 0.30f): ShortArray {
        val period = (sampleRate / rateHz.coerceIn(1.2f, 30f)).coerceAtLeast(60f)
        return render(1.6f) { i, _ ->
            val phase = (i % period.toInt()).toFloat() / period
            val click = exp(-phase * 26f)
            val hum = sin(i.toFloat() / sampleRate * 2.0 * PI * 48.0).toFloat() * 0.12f
            (click * 0.85f + hum) * amp
        }
    }

    /** (#755) Sub-bass gravitational rumble around black holes. */
    fun gravityRumble(durationSec: Float = 2.4f, amp: Float = 0.42f): ShortArray {
        var lp = 0f
        return render(durationSec) { _, t ->
            val wobble = 1f + 0.15f * sin(t * 6.1f).toFloat()
            val fundamental = sin(t * 2.0 * PI * 31.0 * wobble).toFloat()
            val sub = sin(t * 2.0 * PI * 19.0).toFloat()
            lp = lp * 0.995f + (Random.nextFloat() - 0.5f) * 0.005f
            (fundamental * 0.55f + sub * 0.45f + lp * 3f) * amp * exp(-t * 0.25f)
        }
    }

    /** (#758, #759) Hull-specific engine drone with throttle/load response. */
    fun engineDrone(
        durationSec: Float = 1.2f,
        baseHz: Float,
        timbre: Float,
        throttle: Float,
        amp: Float = 0.30f
    ): ShortArray {
        var lp = 0f
        val f = baseHz * (1f + throttle * 0.55f)
        return render(durationSec) { _, t ->
            val saw = ((t * f) % 1.0f) * 2f - 1f
            val saw2 = ((t * f * 1.5f) % 1.0f) * 2f - 1f
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * (0.90f - timbre * 0.25f) + noise * (0.10f + timbre * 0.25f)
            val body = saw * 0.45f + saw2 * 0.18f * timbre + lp * 0.5f
            val env = (1f - exp(-t * 12f)) * exp(-t * 0.35f)
            body * env * amp
        }
    }

    /** (#760) Doppler-shifted fly-by: pitch bends up then down. */
    fun dopplerPass(approachHz: Float, amp: Float = 0.34f): ShortArray {
        var phase = 0.0
        val n = frames(0.85f)
        return render(0.85f) { i, _ ->
            val p = i.toFloat() / n
            val bend = 1f + 0.55f * (1f - abs(p - 0.45f) * 2.2f).coerceIn(-1f, 1f)
            phase += 2.0 * PI * approachHz * bend / sampleRate
            val env = exp(-abs(p - 0.45f) * 6f)
            (sin(phase).toFloat() * 0.7f + sin(phase * 2.01).toFloat() * 0.3f) * env * amp
        }
    }

    /** (#761) Hull creak / metal stress groan. */
    fun hullCreak(durationSec: Float = 0.7f, amp: Float = 0.30f): ShortArray {
        var lp = 0f
        val n = frames(durationSec)
        return render(durationSec) { i, t ->
            val p = i.toFloat() / n
            val freq = 120f + 90f * sin(p * 9.0f).toFloat()
            val tone = sin(t * 2.0 * PI * freq).toFloat()
            lp = lp * 0.93f + (Random.nextFloat() - 0.5f) * 0.07f
            val env = sin(p * PI).toFloat()
            (tone * 0.4f + lp * 2.2f) * env * amp
        }
    }

    /** (#762) Shield bubble crackle while recharging. */
    fun shieldCrackle(durationSec: Float = 0.6f, amp: Float = 0.28f): ShortArray {
        var lp = 0f
        val n = frames(durationSec)
        return render(durationSec) { i, _ ->
            val p = i.toFloat() / n
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.55f + noise * 0.45f
            val bubble = sin(p * PI * 12f).toFloat() * 0.4f
            val env = exp(-p * 2.6f)
            (lp * 0.8f + bubble) * env * amp
        }
    }

    /** (#763) Canopy implosion: glass shatter then rushing air. */
    fun canopyImplosion(amp: Float = 0.55f): ShortArray {
        var lp = 0f
        val n = frames(0.9f)
        return render(0.9f) { i, _ ->
            val p = i.toFloat() / n
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * (if (p < 0.2f) 0.25f else 0.85f) + noise * 0.5f
            val shatter = if (p < 0.22f) (Random.nextFloat() * 2f - 1f) * 0.9f else 0f
            val air = lp * (1f - p) * 1.4f
            (shatter * exp(-p * 14f) + air) * amp
        }
    }

    /** (#767) Deep explosion sub-boom felt through the cockpit. */
    fun explosionSubBoom(durationSec: Float = 0.9f, amp: Float = 0.5f): ShortArray {
        var lp = 0f
        return render(durationSec) { _, t ->
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.90f + noise * 0.10f
            val boom = sin(t * 2.0 * PI * (44.0 - t * 18.0)).toFloat()
            val env = exp(-t * 3.4f)
            (boom * 0.8f + lp * 0.7f) * env * amp
        }
    }

    /** (#769) Morse-coded distress beacon burst. */
    fun morseBurst(pattern: String = ".-..---", amp: Float = 0.26f): ShortArray {
        val unit = 0.055f
        val totalUnits = pattern.length * 2 + 2
        val total = unit * totalUnits
        val n = frames(total)
        val out = ShortArray(n)
        var cursor = 0
        for (ch in pattern) {
            val len = if (ch == '-') 3 else 1
            val count = (unit * len * sampleRate).toInt()
            for (i in 0 until count) {
                val idx = cursor + i
                if (idx >= n) break
                val t = i.toFloat() / sampleRate
                out[idx] = (sin(t * 2.0 * PI * 720.0).toFloat() * amp * 32767f).toInt().toShort()
            }
            cursor += count + (unit * sampleRate).toInt()
        }
        return out
    }

    /** (#770) UI confirmation / cancel / error / tab / buy voices. */
    fun uiClick(kind: String, amp: Float = 0.24f): ShortArray {
        val f1: Float
        val f2: Float
        val dur: Float
        when (kind) {
            "confirm" -> { f1 = 880f; f2 = 1320f; dur = 0.10f }
            "cancel" -> { f1 = 520f; f2 = 320f; dur = 0.11f }
            "error" -> { f1 = 300f; f2 = 180f; dur = 0.18f }
            "tab" -> { f1 = 660f; f2 = 880f; dur = 0.07f }
            "buy" -> { f1 = 990f; f2 = 1480f; dur = 0.16f }
            else -> { f1 = 740f; f2 = 560f; dur = 0.06f }
        }
        val n = frames(dur)
        return render(dur) { i, t ->
            val p = i.toFloat() / n
            val f = if (p < 0.5f) f1 else f2
            val env = exp(-p * 5.5f)
            (sin(t * 2.0 * PI * f).toFloat() * 0.8f + sin(t * 2.0 * PI * f * 2).toFloat() * 0.2f) * env * amp
        }
    }

    /** (#771) Fuel-scoop plasma whoosh, long and calming. */
    fun fuelScoopWhoosh(durationSec: Float = 1.8f, amp: Float = 0.34f): ShortArray {
        var lp = 0f
        val n = frames(durationSec)
        return render(durationSec) { i, t ->
            val p = i.toFloat() / n
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.96f + noise * 0.04f
            val plasma = sin(t * 2.0 * PI * (140.0 + p * 260.0)).toFloat() * 0.3f
            val env = sin(p * PI).toFloat()
            (lp * 2.4f + plasma) * env * amp
        }
    }

    /** (#773) Atmospheric entry rumble with a sonic boom crack. */
    fun sonicBoom(durationSec: Float = 0.8f, amp: Float = 0.48f): ShortArray {
        var lp = 0f
        val n = frames(durationSec)
        return render(durationSec) { i, _ ->
            val p = i.toFloat() / n
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.82f + noise * 0.18f
            val crack = if (p < 0.08f) noise * 1.6f else 0f
            (crack + lp * 1.1f) * exp(-p * 3.2f) * amp
        }
    }

    /** (#774) Heat-sink eject: metal clank followed by venting hiss. */
    fun heatSinkEject(amp: Float = 0.34f): ShortArray {
        var lp = 0f
        val n = frames(0.75f)
        return render(0.75f) { i, t ->
            val p = i.toFloat() / n
            val clank = sin(t * 2.0 * PI * 1680.0).toFloat() * exp(-p * 22f) * 0.6f
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.42f + noise * 0.58f
            val hiss = lp * exp(-(p - 0.12f).coerceAtLeast(0f) * 3.4f) * 0.9f
            (clank + hiss) * amp
        }
    }

    /** (#775) Short RCS air nozzle puff. */
    fun rcsPuff(amp: Float = 0.22f): ShortArray {
        val n = frames(0.13f)
        return render(0.13f) { i, _ ->
            val p = i.toFloat() / n
            val noise = Random.nextFloat() * 2f - 1f
            noise * exp(-p * 12f) * amp
        }
    }

    /** (#777) Unsettling alien whispers around ruins worlds. */
    fun ruinsWhisper(durationSec: Float = 2.2f, amp: Float = 0.24f): ShortArray {
        var lp = 0f
        val n = frames(durationSec)
        return render(durationSec) { i, t ->
            val p = i.toFloat() / n
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.995f + noise * 0.005f
            val formant = sin(t * 2.0 * PI * (210.0 + 40.0 * sin(t * 1.7).toFloat())).toFloat()
            val echo = sin(t * 2.0 * PI * 97.0).toFloat() * 0.3f
            (formant * 0.5f + echo + lp * 6f) * exp(-p * 1.2f) * amp
        }
    }

    /** (#781) Level-up fanfare: four ascending brass-ish notes. */
    fun levelUpFanfare(amp: Float = 0.34f): ShortArray {
        val notes = floatArrayOf(523f, 659f, 784f, 1047f)
        val n = frames(1.1f)
        return render(1.1f) { i, t ->
            val p = i.toFloat() / n
            val idx = (p * notes.size).toInt().coerceIn(0, notes.size - 1)
            val localP = p * notes.size - idx
            val f = notes[idx]
            val env = exp(-localP * 2.4f) * exp(-p * 0.8f)
            val wave = sin(t * 2.0 * PI * f).toFloat() * 0.6f + sin(t * 2.0 * PI * f * 2).toFloat() * 0.25f
            wave * env * amp
        }
    }

    /** (#782) Power down / power up sweeps for silent running. */
    fun powerSequence(up: Boolean, amp: Float = 0.26f): ShortArray {
        val n = frames(0.6f)
        return render(0.6f) { i, t ->
            val p = i.toFloat() / n
            val f = if (up) 90f + p * 740f else 830f - p * 740f
            val env = if (up) p else 1f - p
            val wave = sin(t * 2.0 * PI * f).toFloat() * 0.7f + ((t * f) % 1.0f) * 0.2f - 0.1f
            wave * env * amp
        }
    }

    /** (#783) Mining laser hum — richer when hitting a precious ore vein. */
    fun miningLaserHum(precious: Boolean, durationSec: Float = 0.35f, amp: Float = 0.20f): ShortArray {
        val base = if (precious) 210f else 150f
        val n = frames(durationSec)
        return render(durationSec) { i, t ->
            val p = i.toFloat() / n
            val tremolo = 0.75f + 0.25f * sin(t * 2.0 * PI * 17.0).toFloat()
            val wave = sin(t * 2.0 * PI * base).toFloat() * 0.6f +
                sin(t * 2.0 * PI * base * 2.02).toFloat() * 0.3f
            wave * tremolo * exp(-p * 1.6f) * amp
        }
    }

    /** (#784) Ion storm wind and cloud churn. */
    fun ionStormWind(durationSec: Float = 2.0f, amp: Float = 0.30f): ShortArray {
        var lp = 0f
        val n = frames(durationSec)
        return render(durationSec) { i, t ->
            val p = i.toFloat() / n
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.97f + noise * 0.03f
            val hp = noise - lp
            val gust = 0.6f + 0.4f * sin(t * 1.9f).toFloat()
            (lp * 3.2f + hp * 0.25f) * gust * exp(-p * 0.9f) * amp
        }
    }

    /** (#785) Shields-online stabiliser sweep. */
    fun shieldsOnline(amp: Float = 0.28f): ShortArray {
        val n = frames(0.7f)
        return render(0.7f) { i, t ->
            val p = i.toFloat() / n
            val f = 180f + p * 520f
            val env = exp(-p * 2.2f)
            (sin(t * 2.0 * PI * f).toFloat() * 0.7f + sin(t * 2.0 * PI * f * 3).toFloat() * 0.15f) * env * amp
        }
    }

    /** (#786) Impact shudder — the thump felt through the hull. */
    fun impactShudder(amp: Float = 0.36f): ShortArray {
        val n = frames(0.35f)
        return render(0.35f) { i, _ ->
            val p = i.toFloat() / n
            val thud = sin(p * 2.0 * PI * 6.5f).toFloat()
            val noise = (Random.nextFloat() * 2f - 1f) * exp(-p * 8f) * 0.4f
            (thud * 0.8f + noise) * exp(-p * 3.2f) * amp
        }
    }

    /** (#789) Thermal protection armed / cooling wings deployed. */
    fun thermalWingDeploy(amp: Float = 0.30f): ShortArray {
        var lp = 0f
        val n = frames(0.55f)
        return render(0.55f) { i, t ->
            val p = i.toFloat() / n
            val servo = sin(t * 2.0 * PI * (300.0 + p * 420.0)).toFloat() * 0.5f
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.7f + noise * 0.3f
            (servo + lp * 0.6f) * (1f - p) * amp
        }
    }

    /** (#790) Docking clamp and fuel-rod loading confirmations. */
    fun dockingClamp(amp: Float = 0.34f): ShortArray {
        var lp = 0f
        val n = frames(0.6f)
        return render(0.6f) { i, t ->
            val p = i.toFloat() / n
            val clankA = sin(t * 2.0 * PI * 210.0).toFloat() * exp(-p * 15f)
            val clankB = sin(t * 2.0 * PI * 155.0).toFloat() * exp(-(p - 0.18f).coerceAtLeast(0f) * 18f) * 0.7f
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.6f + noise * 0.4f
            (clankA + clankB + lp * 0.25f) * amp
        }
    }

    /** (#794) Planetary lightning thunder. */
    fun thunder(durationSec: Float = 1.6f, amp: Float = 0.44f): ShortArray {
        var lp = 0f
        val n = frames(durationSec)
        return render(durationSec) { i, _ ->
            val p = i.toFloat() / n
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.94f + noise * 0.06f
            val crack = if (p < 0.05f) noise * 1.4f else 0f
            (lp * 2.8f + crack) * exp(-p * 2.0f) * amp
        }
    }

    /** (#795) Proximity alert beep — pitch rises as the object nears. */
    fun proximityBeep(urgencyPct: Float, amp: Float = 0.24f): ShortArray {
        val f = 640f + urgencyPct * 6.2f
        val n = frames(0.09f)
        return render(0.09f) { i, _ ->
            val p = i.toFloat() / n
            val gate = sin(p * 2.0 * PI * 3f).toFloat()
            gate * sin(i.toFloat() / sampleRate * 2.0 * PI * f).toFloat() * amp
        }
    }

    /** (#796) Galaxy-map hover tones per body type. */
    fun mapHoverTone(kind: String, amp: Float = 0.20f): ShortArray {
        val f = when (kind) {
            "black_hole" -> 82f
            "danger" -> 196f
            "pulsar" -> 880f
            "nebula" -> 330f
            else -> 528f
        }
        val n = frames(0.22f)
        return render(0.22f) { i, t ->
            val p = i.toFloat() / n
            (sin(t * 2.0 * PI * f).toFloat() * 0.7f + sin(t * 2.0 * PI * f * 1.5).toFloat() * 0.2f) *
                exp(-p * 4.0f) * amp
        }
    }

    /** (#797) Station welcome chime flavoured by its economy. */
    fun stationWelcome(flavour: String, amp: Float = 0.30f): ShortArray {
        val notes = when (flavour) {
            "industrial" -> floatArrayOf(196f, 247f, 294f)
            "science" -> floatArrayOf(523f, 659f, 784f)
            "military" -> floatArrayOf(147f, 196f, 220f)
            "pirate" -> floatArrayOf(311f, 277f, 233f)
            else -> floatArrayOf(392f, 494f, 587f)
        }
        val n = frames(0.85f)
        return render(0.85f) { i, t ->
            val p = i.toFloat() / n
            val idx = (p * notes.size).toInt().coerceIn(0, notes.size - 1)
            val localP = p * notes.size - idx
            val env = exp(-localP * 3.0f) * exp(-p * 1.1f)
            sin(t * 2.0 * PI * notes[idx]).toFloat() * env * amp
        }
    }

    /** (#799) Airlock pressure equalisation and metal gate sealing. */
    fun airlockSeal(amp: Float = 0.32f): ShortArray {
        var lp = 0f
        val n = frames(1.2f)
        return render(1.2f) { i, _ ->
            val p = i.toFloat() / n
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.985f + noise * 0.015f
            val hiss = lp * 4f * (if (p < 0.7f) 1f else (1f - (p - 0.7f) / 0.3f).coerceAtLeast(0f))
            val gate = if (p > 0.75f) sin(p * 2.0 * PI * 90f).toFloat() * exp(-(p - 0.75f) * 18f) else 0f
            (hiss + gate) * amp
        }
    }

    /** (#788) Spectrum-scan sonar pings that differ per planet class. */
    fun spectrumPing(classId: Int, amp: Float = 0.22f): ShortArray {
        val base = 300f + (classId % 8) * 95f
        val n = frames(0.3f)
        return render(0.3f) { i, t ->
            val p = i.toFloat() / n
            val f = base * (1f + p * 0.35f)
            (sin(t * 2.0 * PI * f).toFloat() + sin(t * 2.0 * PI * f * 2.4).toFloat() * 0.25f) *
                exp(-p * 5.5f) * amp
        }
    }

    /** (#780) Ship purchase: credit ring then system boot chime. */
    fun shipPurchase(amp: Float = 0.34f): ShortArray {
        val notes = floatArrayOf(1046f, 1318f, 1568f, 2093f)
        val n = frames(1.0f)
        return render(1.0f) { i, t ->
            val p = i.toFloat() / n
            val idx = (p * notes.size).toInt().coerceIn(0, notes.size - 1)
            val localP = p * notes.size - idx
            sin(t * 2.0 * PI * notes[idx]).toFloat() * exp(-localP * 4f) * exp(-p * 0.7f) * amp
        }
    }

    /** (#751, #752, #753) Long loopable ambient music bed for one mood. */
    fun musicBed(mood: MusicMood, durationSec: Float = 6f): ShortArray {
        val chord = when (mood) {
            MusicMood.EXPLORATION -> floatArrayOf(110f, 164.8f, 220f, 277.2f)
            MusicMood.COMBAT -> floatArrayOf(98f, 146.8f, 155.6f, 233.1f)
            MusicMood.TRADING -> floatArrayOf(130.8f, 196f, 261.6f, 329.6f)
            MusicMood.BOSS -> floatArrayOf(73.4f, 110f, 146.8f, 174.6f)
            MusicMood.CORE -> floatArrayOf(65.4f, 98f, 130.8f, 196f)
            MusicMood.BINARY -> floatArrayOf(123.5f, 185f, 246.9f, 370f)
            MusicMood.MYSTERY -> floatArrayOf(103.8f, 138.6f, 207.7f, 311.1f)
            MusicMood.VICTORY -> floatArrayOf(261.6f, 329.6f, 392f, 523.3f)
            MusicMood.DANGER -> floatArrayOf(92.5f, 138.6f, 185f, 246.9f)
        }
        val bpm = when (mood) {
            MusicMood.COMBAT, MusicMood.BOSS -> 132
            MusicMood.TRADING, MusicMood.VICTORY -> 104
            else -> 76
        }
        val beatSec = 60f / bpm
        val percussive = mood == MusicMood.COMBAT || mood == MusicMood.BOSS
        return render(durationSec) { _, t ->
            var sample = 0f
            for (k in chord.indices) {
                val detune = 1f + (k - 1.5f) * 0.0016f
                sample += sin(t * 2.0 * PI * chord[k] * detune).toFloat() * (0.16f / (1 + k * 0.35f))
            }
            val beatPhase = (t / beatSec) % 1f
            val swell = exp(-beatPhase * 2.4f) * (if (percussive) 0.45f else 0.18f)
            val bass = sin(t * 2.0 * PI * chord[0] * 0.5).toFloat() * 0.22f
            val pulse = if (mood == MusicMood.CORE || mood == MusicMood.MYSTERY) {
                sin(t * 2.0 * PI * 2.1f).toFloat() * 0.06f
            } else 0f
            (sample + bass + pulse) * (0.7f + swell)
        }
    }

    /** (#757) Station-control voice line rendered as a speech-like formant. */
    fun controlAnnouncement(kind: String, amp: Float = 0.26f): ShortArray {
        val syllables = when (kind) {
            "approach" -> 4
            "dock" -> 3
            "depart" -> 3
            "warning" -> 5
            else -> 3
        }
        val dur = 0.22f * syllables
        val n = frames(dur)
        return render(dur) { i, t ->
            val p = i.toFloat() / n
            val syl = (p * syllables).toInt().coerceIn(0, syllables - 1)
            val localP = p * syllables - syl
            val formant = 320f + syl * 90f + sin(localP * PI).toFloat() * 120f
            val env = sin(localP * PI).toFloat()
            val voice = sin(t * 2.0 * PI * formant).toFloat() * 0.5f +
                sin(t * 2.0 * PI * formant * 2.3).toFloat() * 0.2f
            voice * env * amp
        }
    }

    /** (#756) Ship-AI confirmation chirp before a spoken line. */
    fun shipAiChirp(alertLevel: Int, amp: Float = 0.22f): ShortArray {
        val f = 720f + alertLevel * 160f
        val n = frames(0.18f)
        return render(0.18f) { i, t ->
            val p = i.toFloat() / n
            val env = sin(p * PI).toFloat()
            (sin(t * 2.0 * PI * f).toFloat() * 0.7f + sin(t * 2.0 * PI * f * 1.5).toFloat() * 0.2f) * env * amp
        }
    }

    /** (#767) Retro sub thump used for distant impacts. */
    fun subThump(hz: Float, durationSec: Float = 0.5f, amp: Float = 0.4f): ShortArray =
        render(durationSec) { _, t ->
            sin(t * 2.0 * PI * hz).toFloat() * exp(-t * 5.5f) * amp
        }

    /** (#800) Frame-clock budget helper: reports whether a buffer fits in one frame. */
    fun fitsInFrame(pcm: ShortArray, frameMs: Float): Boolean =
        (pcm.size.toFloat() / sampleRate * 1000f) <= frameMs.coerceAtLeast(1f)
}
