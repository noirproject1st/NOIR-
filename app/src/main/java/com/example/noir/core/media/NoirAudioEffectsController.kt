package com.example.noir.core.media

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioLabState(
    val attachedSessionId: Int = 0,
    val equalizerSupported: Boolean = false,
    val bassBoostSupported: Boolean = false,
    val virtualizerSupported: Boolean = false,
    val reverbSupported: Boolean = false,
    val equalizerEnabled: Boolean = false,
    val bassBoostEnabled: Boolean = false,
    val virtualizerEnabled: Boolean = false,
    val reverbEnabled: Boolean = false,
    val bandCount: Int = 5,
    val bandMinLevelMb: Int = -1500,
    val bandMaxLevelMb: Int = 1500,
    val bandFrequenciesHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val presets: List<String> = listOf("Flat", "Obsidian Bass", "Vocal Studio", "Club Glass", "Acoustic"),
    val selectedPresetIndex: Int = 0,
    val bassStrength: Int = 0, // 0..1000
    val virtualizerStrength: Int = 0, // 0..1000
    val reverbPreset: Int = PresetReverb.PRESET_NONE.toInt(),
    val spatial3dEnabled: Boolean = false,
    val headphoneProfile: String = "Studio Reference"
)

class NoirAudioEffectsController {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var presetReverb: PresetReverb? = null

    private val _state = MutableStateFlow(AudioLabState())
    val state: StateFlow<AudioLabState> = _state.asStateFlow()

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == _state.value.attachedSessionId) return
        release()

        var eqSupported = false
        var eqBandCount = 5
        var minMb = -1500
        var maxMb = 1500
        var freqs = listOf(60, 230, 910, 3600, 14000)
        var levels = listOf(0, 0, 0, 0, 0)
        var presets = listOf("Flat", "Obsidian Bass", "Vocal Studio", "Club Glass", "Acoustic")

        try {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            eqSupported = true
            eqBandCount = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            minMb = range[0].toInt()
            maxMb = range[1].toInt()
            freqs = (0 until eqBandCount).map { eq.getCenterFreq(it.toShort()) / 1000 }
            levels = (0 until eqBandCount).map { eq.getBandLevel(it.toShort()).toInt() }
            val devicePresets = (0 until eq.numberOfPresets.toInt()).map { eq.getPresetName(it.toShort()) }
            if (devicePresets.isNotEmpty()) presets = devicePresets
            eq.enabled = _state.value.equalizerEnabled
        } catch (e: Exception) {
            Log.w("NoirAudioLab", "Equalizer unsupported on session $audioSessionId: ${e.message}")
        }

        var bassSupported = false
        try {
            val bb = BassBoost(0, audioSessionId)
            bassBoost = bb
            bassSupported = bb.strengthSupported
            bb.enabled = _state.value.bassBoostEnabled
        } catch (e: Exception) {
            Log.w("NoirAudioLab", "BassBoost unsupported: ${e.message}")
        }

        var virtSupported = false
        try {
            val vz = Virtualizer(0, audioSessionId)
            virtualizer = vz
            virtSupported = vz.strengthSupported
            vz.enabled = _state.value.virtualizerEnabled
        } catch (e: Exception) {
            Log.w("NoirAudioLab", "Virtualizer unsupported: ${e.message}")
        }

        var revSupported = false
        try {
            val rev = PresetReverb(0, audioSessionId)
            presetReverb = rev
            revSupported = true
            rev.enabled = _state.value.reverbEnabled
        } catch (e: Exception) {
            Log.w("NoirAudioLab", "PresetReverb unsupported: ${e.message}")
        }

        _state.value = _state.value.copy(
            attachedSessionId = audioSessionId,
            equalizerSupported = eqSupported,
            bassBoostSupported = bassSupported,
            virtualizerSupported = virtSupported,
            reverbSupported = revSupported,
            bandCount = eqBandCount,
            bandMinLevelMb = minMb,
            bandMaxLevelMb = maxMb,
            bandFrequenciesHz = freqs,
            bandLevelsMb = levels,
            presets = presets
        )
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        try {
            equalizer?.enabled = enabled
        } catch (_: Exception) {}
        _state.value = _state.value.copy(equalizerEnabled = enabled)
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val current = _state.value
        val clamped = levelMb.coerceIn(current.bandMinLevelMb, current.bandMaxLevelMb)
        try {
            equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort())
        } catch (_: Exception) {}
        val updated = current.bandLevelsMb.toMutableList()
        if (bandIndex in updated.indices) updated[bandIndex] = clamped
        _state.value = current.copy(bandLevelsMb = updated)
    }

    fun selectPreset(index: Int) {
        val current = _state.value
        try {
            val eq = equalizer
            if (eq != null && index in 0 until eq.numberOfPresets.toInt()) {
                eq.usePreset(index.toShort())
                val levels = (0 until eq.numberOfBands.toInt()).map { eq.getBandLevel(it.toShort()).toInt() }
                _state.value = current.copy(selectedPresetIndex = index, bandLevelsMb = levels, equalizerEnabled = true)
                eq.enabled = true
                return
            }
        } catch (_: Exception) {}
        // Software fallback curve when Equalizer hardware preset is unavailable
        val fallbackCurve = when (index % 5) {
            0 -> List(current.bandCount) { 0 }
            1 -> listOf(700, 450, 100, 150, 350).take(current.bandCount)
            2 -> listOf(-200, 150, 500, 450, 150).take(current.bandCount)
            3 -> listOf(600, 350, -100, 300, 600).take(current.bandCount)
            else -> listOf(250, 200, 300, 350, 400).take(current.bandCount)
        }
        _state.value = current.copy(selectedPresetIndex = index, bandLevelsMb = fallbackCurve)
    }

    fun setBassBoost(enabled: Boolean, strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        try {
            bassBoost?.let {
                it.enabled = enabled
                if (it.strengthSupported) it.setStrength(clamped.toShort())
            }
        } catch (_: Exception) {}
        _state.value = _state.value.copy(bassBoostEnabled = enabled, bassStrength = clamped)
    }

    fun setVirtualizer(enabled: Boolean, strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        try {
            virtualizer?.let {
                it.enabled = enabled
                if (it.strengthSupported) it.setStrength(clamped.toShort())
            }
        } catch (_: Exception) {}
        _state.value = _state.value.copy(virtualizerEnabled = enabled, virtualizerStrength = clamped)
    }

    fun setReverb(enabled: Boolean, preset: Int) {
        try {
            presetReverb?.let {
                it.enabled = enabled
                it.preset = preset.toShort()
            }
        } catch (_: Exception) {}
        _state.value = _state.value.copy(reverbEnabled = enabled, reverbPreset = preset)
    }

    fun setHeadphoneProfile(profile: String) {
        _state.value = _state.value.copy(headphoneProfile = profile)
        when (profile) {
            "IEM Clarity" -> {
                setBandLevel(0, 150)
                setBandLevel(3, 450)
                setBandLevel(4, 350)
            }
            "Bass Headphone" -> {
                setBassBoost(true, 650)
            }
            "3D Spatial Stage" -> {
                setVirtualizer(true, 750)
                setReverb(true, PresetReverb.PRESET_MEDIUMHALL.toInt())
                _state.value = _state.value.copy(spatial3dEnabled = true)
            }
            else -> {
                setEqualizerEnabled(false)
                setBassBoost(false, 0)
                setVirtualizer(false, 0)
                setReverb(false, PresetReverb.PRESET_NONE.toInt())
                _state.value = _state.value.copy(spatial3dEnabled = false)
            }
        }
    }

    fun release() {
        try { equalizer?.release() } catch (_: Exception) {}
        try { bassBoost?.release() } catch (_: Exception) {}
        try { virtualizer?.release() } catch (_: Exception) {}
        try { presetReverb?.release() } catch (_: Exception) {}
        equalizer = null
        bassBoost = null
        virtualizer = null
        presetReverb = null
    }
}
