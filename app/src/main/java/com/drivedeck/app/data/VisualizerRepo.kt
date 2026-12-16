package com.drivedeck.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

/**
 * Real spectrum of the audio output mix (session 0) via android.media.audiofx.Visualizer.
 * Needs RECORD_AUDIO (Android reads the playback output, not the microphone).
 * Many head units do not route Bluetooth audio through the mix or forbid session 0:
 * then [levels] stays null and the UI hides the visualizer. Nothing is simulated.
 */
object VisualizerRepo {
    const val BANDS = 28
    internal val _levels = MutableStateFlow<FloatArray?>(null)
    val levels: StateFlow<FloatArray?> = _levels
    private val _supported = MutableStateFlow<Boolean?>(null) // null = not tried yet
    val supported: StateFlow<Boolean?> = _supported

    private var viz: Visualizer? = null
    private val smooth = FloatArray(BANDS)
    private var peak = 1f

    fun hasPermission(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun start(ctx: Context) {
        if (viz != null || !hasPermission(ctx)) return
        try {
            val v = Visualizer(0)
            v.enabled = false
            v.captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            v.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(vz: Visualizer?, wave: ByteArray?, rate: Int) {}
                override fun onFftDataCapture(vz: Visualizer?, fft: ByteArray?, rate: Int) { fft?.let(::process) }
            }, (Visualizer.getMaxCaptureRate() / 2).coerceAtMost(20_000), false, true)
            v.enabled = true
            viz = v
            _supported.value = true
        } catch (_: Throwable) {
            _supported.value = false
            _levels.value = null
        }
    }

    fun stop() {
        try { viz?.enabled = false; viz?.release() } catch (_: Throwable) {}
        viz = null
        _levels.value = null
    }

    private fun process(fft: ByteArray) {
        val n = fft.size / 2
        if (n < 8) return
        val out = FloatArray(BANDS)
        var energy = 0f
        for (b in 0 until BANDS) {
            // Log-spaced bands from ~1 bin to n bins.
            val lo = (n.toDouble().pow(b.toDouble() / BANDS)).toInt().coerceIn(1, n - 1)
            val hi = (n.toDouble().pow((b + 1).toDouble() / BANDS)).toInt().coerceIn(lo + 1, n)
            var m = 0f
            for (k in lo until hi) {
                val re = fft[2 * k].toFloat(); val im = fft[2 * k + 1].toFloat()
                m = max(m, hypot(re, im))
            }
            val db = if (m > 0f) ln(1f + m) else 0f
            out[b] = db
            energy += m
        }
        if (energy < 1f) { // silent or not routed: show nothing rather than fake motion
            _levels.value = null
            return
        }
        val frameMax = out.max()
        peak = max(frameMax, peak * 0.995f)
        for (i in 0 until BANDS) {
            val v = (out[i] / peak).coerceIn(0f, 1f)
            smooth[i] = if (v > smooth[i]) v else smooth[i] * 0.82f + v * 0.18f
        }
        _levels.value = smooth.copyOf()
    }
}
