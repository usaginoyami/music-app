package com.usaginoyami.music.player

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Visualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

data class EqState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val minLevel: Int = 0,
    val maxLevel: Int = 0,
    val bandFreqsHz: List<Int> = emptyList(),
    val levels: List<Int> = emptyList(),
    val presets: List<String> = emptyList(),
    val preset: Int = -1,
    val bassSupported: Boolean = false,
    /** 0..1000 */
    val bassStrength: Int = 0,
    val gainSupported: Boolean = false,
    /** Reforço de volume em milibéis (0..1000 = até +10 dB) */
    val gainMb: Int = 0
)

/**
 * Efeitos de áudio do sistema ligados à sessão do player: equalizador, Bass Boost e
 * reforço de volume (LoudnessEnhancer). Tudo salvo em SharedPreferences.
 */
class EqualizerController(context: Context) {

    val state = MutableStateFlow(EqState())

    private val prefs = context.getSharedPreferences("equalizer", Context.MODE_PRIVATE)
    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var loud: LoudnessEnhancer? = null
    private var sessionId = 0

    fun attach(audioSessionId: Int) {
        if (audioSessionId == 0) return
        if (audioSessionId == sessionId && state.value.available) return
        release()
        sessionId = audioSessionId
        var s = EqState()

        try {
            val e = Equalizer(0, audioSessionId)
            val range = e.bandLevelRange
            val min = range[0].toInt()
            val max = range[1].toInt()
            val bands = e.numberOfBands.toInt()
            val enabled = prefs.getBoolean("enabled", false)
            e.enabled = enabled

            val levels = (0 until bands).map { i ->
                val saved = prefs.getInt("band$i", Int.MIN_VALUE)
                val level = if (saved == Int.MIN_VALUE) {
                    e.getBandLevel(i.toShort()).toInt()
                } else {
                    saved.coerceIn(min, max)
                }
                e.setBandLevel(i.toShort(), level.toShort())
                level
            }
            eq = e
            s = s.copy(
                available = true,
                enabled = enabled,
                minLevel = min,
                maxLevel = max,
                bandFreqsHz = (0 until bands).map { e.getCenterFreq(it.toShort()) / 1000 },
                levels = levels,
                presets = (0 until e.numberOfPresets).map { e.getPresetName(it.toShort()) },
                preset = prefs.getInt("preset", -1)
            )
        } catch (t: Throwable) {
            eq = null
        }

        try {
            val b = BassBoost(0, audioSessionId)
            if (b.strengthSupported) {
                val strength = prefs.getInt("bass", 0).coerceIn(0, 1000)
                b.setStrength(strength.toShort())
                b.enabled = strength > 0
                bass = b
                s = s.copy(bassSupported = true, bassStrength = strength)
            } else {
                b.release()
            }
        } catch (t: Throwable) {
            bass = null
        }

        try {
            val l = LoudnessEnhancer(audioSessionId)
            val gain = prefs.getInt("gain", 0).coerceIn(0, 1000)
            l.setTargetGain(gain)
            l.enabled = gain > 0
            loud = l
            s = s.copy(gainSupported = true, gainMb = gain)
        } catch (t: Throwable) {
            loud = null
        }

        state.value = s
    }

    fun setEnabled(on: Boolean) {
        eq?.enabled = on
        prefs.edit().putBoolean("enabled", on).apply()
        state.value = state.value.copy(enabled = on)
    }

    fun setBand(index: Int, level: Int) {
        val e = eq ?: return
        val s = state.value
        val v = level.coerceIn(s.minLevel, s.maxLevel)
        try {
            e.setBandLevel(index.toShort(), v.toShort())
        } catch (_: Throwable) {
            return
        }
        prefs.edit().putInt("band$index", v).putInt("preset", -1).apply()
        state.value = s.copy(
            levels = s.levels.toMutableList().also { it[index] = v },
            preset = -1
        )
    }

    fun usePreset(index: Int) {
        val e = eq ?: return
        try {
            e.usePreset(index.toShort())
        } catch (_: Throwable) {
            return
        }
        val s = state.value
        val levels = (0 until s.levels.size).map { e.getBandLevel(it.toShort()).toInt() }
        val ed = prefs.edit().putInt("preset", index)
        levels.forEachIndexed { i, l -> ed.putInt("band$i", l) }
        ed.apply()
        state.value = s.copy(levels = levels, preset = index)
    }

    fun reset() {
        val s = state.value
        if (!s.available) return
        s.levels.indices.forEach { setBand(it, 0) }
    }

    fun setBass(strength: Int) {
        val b = bass ?: return
        val v = strength.coerceIn(0, 1000)
        try {
            b.setStrength(v.toShort())
            b.enabled = v > 0
        } catch (_: Throwable) {
            return
        }
        prefs.edit().putInt("bass", v).apply()
        state.value = state.value.copy(bassStrength = v)
    }

    fun setGain(milliBels: Int) {
        val l = loud ?: return
        val v = milliBels.coerceIn(0, 1000)
        try {
            l.setTargetGain(v)
            l.enabled = v > 0
        } catch (_: Throwable) {
            return
        }
        prefs.edit().putInt("gain", v).apply()
        state.value = state.value.copy(gainMb = v)
    }

    fun release() {
        try {
            eq?.release()
        } catch (_: Throwable) {
        }
        try {
            bass?.release()
        } catch (_: Throwable) {
        }
        try {
            loud?.release()
        } catch (_: Throwable) {
        }
        eq = null
        bass = null
        loud = null
        sessionId = 0
    }
}

/** Lê o espectro (FFT) da música que está tocando e entrega barras de 0..1 para a UI. */
class SpectrumTap {

    companion object {
        const val BARS = 28
    }

    val bars = MutableStateFlow(FloatArray(BARS))

    private var viz: Visualizer? = null
    private var sessionId = 0
    private var previous = FloatArray(BARS)

    fun attach(audioSessionId: Int) {
        if (audioSessionId == 0) return
        if (audioSessionId == sessionId && viz != null) return
        release()
        try {
            val v = Visualizer(audioSessionId)
            v.captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            v.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(vis: Visualizer?, waveform: ByteArray?, rate: Int) = Unit
                    override fun onFftDataCapture(vis: Visualizer?, fft: ByteArray?, rate: Int) {
                        if (fft != null) bars.value = compute(fft)
                    }
                },
                Visualizer.getMaxCaptureRate() / 2,
                /* waveform = */ false,
                /* fft = */ true
            )
            v.enabled = true
            viz = v
            sessionId = audioSessionId
        } catch (t: Throwable) {
            viz = null
            sessionId = 0
        }
    }

    private fun compute(fft: ByteArray): FloatArray {
        val bins = fft.size / 2 // bin 0 = DC/Nyquist; o resto são pares (real, imag)
        val out = FloatArray(BARS)
        for (b in 0 until BARS) {
            // distribuição logarítmica: graves ocupam menos bins, agudos mais
            val start = (1 + (bins - 2) * (b.toFloat() / BARS).pow(2.0f)).toInt().coerceIn(1, bins - 1)
            val end = (1 + (bins - 2) * ((b + 1).toFloat() / BARS).pow(2.0f)).toInt()
                .coerceIn(start + 1, bins)
            var peak = 0f
            for (k in start until end) {
                val re = fft[2 * k].toFloat()
                val im = fft[2 * k + 1].toFloat()
                peak = max(peak, hypot(re, im))
            }
            val level = (ln(1f + peak) / ln(1f + 181f)).coerceIn(0f, 1f)
            // sobe rápido, desce devagar
            out[b] = max(level, previous[b] * 0.82f)
        }
        previous = out
        return out.copyOf()
    }

    fun release() {
        try {
            viz?.enabled = false
            viz?.release()
        } catch (_: Throwable) {
        }
        viz = null
        sessionId = 0
        previous = FloatArray(BARS)
        bars.value = FloatArray(BARS)
    }
}
