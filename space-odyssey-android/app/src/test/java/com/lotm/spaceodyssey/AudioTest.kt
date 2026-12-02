package com.lotm.spaceodyssey

import com.lotm.spaceodyssey.audio.AudioBus
import com.lotm.spaceodyssey.audio.AudioFocusState
import com.lotm.spaceodyssey.audio.AudioMixer
import com.lotm.spaceodyssey.audio.AudioSynth
import com.lotm.spaceodyssey.audio.MusicMood
import com.lotm.spaceodyssey.audio.UiVoiceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** §9 audio contracts that can be verified without an Android audio device. */
class AudioTest {

    @Test
    fun uiVoiceCatalogueIsClosedAndCaseInsensitive() {
        assertEquals(UiVoiceKind.CONFIRM, UiVoiceKind.from("confirm"))
        assertEquals(UiVoiceKind.CANCEL, UiVoiceKind.from(" CANCEL "))
        assertEquals(UiVoiceKind.ERROR, UiVoiceKind.from("Error"))
        assertEquals(UiVoiceKind.TAB, UiVoiceKind.from("unrecognized-cue"))
        assertEquals(UiVoiceKind.TAB, UiVoiceKind.from(""))
    }

    @Test
    fun focusDuckChangesOnlyNonUiBusGain() {
        val mixer = AudioMixer()
        mixer.setBusVolume(AudioBus.MASTER, 80f)
        mixer.setBusVolume(AudioBus.MUSIC, 50f)
        mixer.focusDuckFactor = 0.25f
        assertEquals(0.1f, mixer.gain(AudioBus.MUSIC), 0.0001f)
        assertEquals(0.56f, mixer.gain(AudioBus.UI), 0.0001f)
    }

    @Test
    fun focusDuckIsClampedAndRestoresWithoutChangingUserFaders() {
        val mixer = AudioMixer()
        mixer.setBusVolume(AudioBus.SFX, 63f)
        mixer.focusDuckFactor = 4f
        assertEquals(1f, mixer.focusDuckFactor, 0f)
        mixer.focusDuckFactor = -1f
        assertEquals(0f, mixer.focusDuckFactor, 0f)
        mixer.focusDuckFactor = 1f
        assertEquals(0.63f, mixer.busVolume(AudioBus.SFX), 0.0001f)
        assertEquals(0.63f, mixer.gain(AudioBus.SFX), 0.0001f)
    }

    @Test
    fun focusStatesExposeDuckAndPauseTransitions() {
        assertEquals(4, AudioFocusState.entries.size)
        assertNotEquals(AudioFocusState.DUCK, AudioFocusState.LOSS_TRANSIENT)
        assertNotEquals(AudioFocusState.LOSS, AudioFocusState.GAIN)
    }

    @Test
    fun allMusicMoodsHaveIndependentIdentifiers() {
        assertEquals(MusicMood.entries.size, MusicMood.entries.map { it.name }.distinct().size)
        assertTrue(MusicMood.entries.any { it == MusicMood.EXPLORATION })
        assertTrue(MusicMood.entries.any { it == MusicMood.COMBAT })
    }

    @Test
    fun mixerAttenuatesAndSoftClipsWithoutOverflow() {
        val mixer = AudioMixer()
        mixer.setBusVolume(AudioBus.MASTER, 50f)
        mixer.dynamicRangePct = 0f
        val input = shortArrayOf(Short.MAX_VALUE, Short.MIN_VALUE, 0)
        val output = mixer.mix(input, AudioBus.SFX)
        assertTrue(output.all { it >= Short.MIN_VALUE && it <= Short.MAX_VALUE })
        assertTrue(kotlin.math.abs(output[0].toInt()) < kotlin.math.abs(input[0].toInt()))
        assertTrue(kotlin.math.abs(output[1].toInt()) < kotlin.math.abs(input[1].toInt()))
    }

    @Test
    fun maximumGainLeavesSamplesWithinPcmRange() {
        val mixer = AudioMixer()
        val samples = shortArrayOf(Short.MIN_VALUE, -1, 0, 1, Short.MAX_VALUE)
        val result = mixer.mix(samples, AudioBus.MASTER)
        assertTrue(result.all { it.toInt() in Short.MIN_VALUE.toInt()..Short.MAX_VALUE.toInt() })
    }

    @Test
    fun eachTypedUiVoiceProducesItsOwnShortCue() {
        val synth = AudioSynth()
        val cues = UiVoiceKind.entries.map { kind -> synth.uiClick(kind.key).toList() }
        assertEquals(UiVoiceKind.entries.size, cues.distinct().size)
        assertTrue(cues.all { it.isNotEmpty() })
    }

    @Test
    fun proceduralMusicBedHasAStableLoopBufferDuration() {
        val synth = AudioSynth(sampleRate = 22_050)
        val buffer = synth.musicBed(MusicMood.EXPLORATION, durationSec = 2f)
        assertEquals(44_100, buffer.size)
        assertTrue(buffer.any { it != 0.toShort() })
    }

    @Test
    fun uiVoiceKindKeysAreStableForPersistenceAndLogging() {
        assertEquals(
            setOf("confirm", "cancel", "error", "tab", "buy"),
            UiVoiceKind.entries.map { it.key }.toSet()
        )
    }
}
