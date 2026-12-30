package com.example.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Snapshot of real-time decoded PCM audio energy used to drive the reactive neon border.
 */
data class AudioSpectrumSnapshot(
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treble: Float = 0f,
    val overall: Float = 0f,
    val bands: List<Float> = emptyBands,
    val isActive: Boolean = false,
) {
    companion object {
        const val BAND_COUNT = 32
        val emptyBands: List<Float> = List(BAND_COUNT) { 0f }
    }
}

/**
 * Shared live bridge between the Media3 AudioProcessor (inside RadioPlaybackService)
 * and the Compose UI (inside MainActivity). Zero microphone permissions required!
 */
object AudioSpectrumBridge {
    private val _snapshot = MutableStateFlow(AudioSpectrumSnapshot())
    val snapshot: StateFlow<AudioSpectrumSnapshot> = _snapshot.asStateFlow()

    private val _liveBitrateKbps = MutableStateFlow<Int?>(null)
    val liveBitrateKbps: StateFlow<Int?> = _liveBitrateKbps.asStateFlow()

    private val _liveTrackTitle = MutableStateFlow<String?>(null)
    val liveTrackTitle: StateFlow<String?> = _liveTrackTitle.asStateFlow()

    private val _streamArtwork = MutableStateFlow<CoverArtwork?>(null)
    val streamArtwork: StateFlow<CoverArtwork?> = _streamArtwork.asStateFlow()

    private val _resolvedArtworkUrl = MutableStateFlow<String?>(null)
    val resolvedArtworkUrl: StateFlow<String?> = _resolvedArtworkUrl.asStateFlow()

    internal fun emit(snapshot: AudioSpectrumSnapshot) {
        _snapshot.value = snapshot
    }

    internal fun clearSpectrum() {
        _snapshot.value = AudioSpectrumSnapshot(isActive = false)
    }

    internal fun setBitrate(kbps: Int?) {
        _liveBitrateKbps.value = kbps
    }

    internal fun setTrackTitle(title: String?) {
        _liveTrackTitle.value = title
    }

    internal fun setStreamArtwork(artwork: CoverArtwork?) {
        _streamArtwork.value = artwork
    }

    internal fun setResolvedArtworkUrl(url: String?) {
        _resolvedArtworkUrl.value = url
    }
}

/**
 * Lightweight zero-permission pass-through Media3 AudioProcessor that taps decoded PCM samples
 * and runs a compact windowed FFT to extract 32 smooth frequency bands plus bass/mid/treble energy.
 */
@UnstableApi
class AudioReactiveProcessor : BaseAudioProcessor() {

    private val fftSize = 256
    private val halfSize = fftSize / 2
    private val window = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }
    private val sampleBuffer = FloatArray(fftSize)
    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val smoothBands = FloatArray(AudioSpectrumSnapshot.BAND_COUNT)

    private var bufferWriteIndex = 0
    private var lastEmitTimeMs = 0L
    private var smoothBass = 0f
    private var smoothMid = 0f
    private var smoothTreble = 0f
    private var smoothOverall = 0f

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        // Accept standard 16-bit PCM without altering the stream format
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        // Always pass audio straight through untouched
        val outputBuffer = replaceOutputBuffer(remaining)
        val duplicate = inputBuffer.duplicate()
        outputBuffer.put(inputBuffer)
        outputBuffer.flip()

        // Tap mono-averaged PCM samples for real-time neon reactivity
        val channels = max(1, inputAudioFormat.channelCount)
        val bytesPerFrame = channels * 2
        val availableFrames = duplicate.remaining() / bytesPerFrame

        for (frame in 0 until availableFrames) {
            var sum = 0f
            for (ch in 0 until channels) {
                val low = duplicate.get().toInt() and 0xFF
                val high = duplicate.get().toInt()
                val sample = ((high shl 8) or low).toShort()
                sum += sample / 32768f
            }
            sampleBuffer[bufferWriteIndex] = sum / channels
            bufferWriteIndex++

            if (bufferWriteIndex >= fftSize) {
                bufferWriteIndex = 0
                val now = android.os.SystemClock.elapsedRealtime()
                if (now - lastEmitTimeMs >= 33L) { // ~30fps reactive updates
                    lastEmitTimeMs = now
                    analyzeAndEmit()
                }
            }
        }
    }

    override fun onFlush() {
        bufferWriteIndex = 0
        smoothBass = 0f
        smoothMid = 0f
        smoothTreble = 0f
        smoothOverall = 0f
        smoothBands.fill(0f)
        AudioSpectrumBridge.clearSpectrum()
    }

    override fun onReset() {
        onFlush()
    }

    private fun analyzeAndEmit() {
        var rmsAccum = 0f
        for (i in 0 until fftSize) {
            val s = sampleBuffer[i]
            rmsAccum += s * s
            real[i] = s * window[i]
            imag[i] = 0f
        }
        val rms = sqrt(rmsAccum / fftSize)

        fftInPlace(real, imag)

        // Compute log-spaced magnitude buckets mapped across 32 perimeter bars
        val bandCount = AudioSpectrumSnapshot.BAND_COUNT
        var bassSum = 0f
        var midSum = 0f
        var trebleSum = 0f
        var bassCount = 0
        var midCount = 0
        var trebleCount = 0

        for (b in 0 until bandCount) {
            // Map band index exponentially across usable spectrum bins (1..halfSize-1)
            val startBin = 1 + ((b.toFloat() / bandCount).let { it * it } * (halfSize - 4)).toInt()
            val endBin = max(
                startBin + 1,
                1 + (((b + 1).toFloat() / bandCount).let { it * it } * (halfSize - 2)).toInt()
            ).coerceAtMost(halfSize)

            var magSum = 0f
            for (k in startBin until endBin) {
                val re = real[k]
                val im = imag[k]
                magSum += sqrt(re * re + im * im)
            }
            val avgMag = magSum / max(1, endBin - startBin)
            // Boost gentle highs slightly for balanced retro equalizer visuals
            val tiltBoost = 1f + (b.toFloat() / bandCount) * 2.2f
            val normalized = min(1f, (avgMag * 0.22f * tiltBoost).let {
                if (it < 0.03f) 0f else it
            })

            // Fast attack, graceful release
            val prev = smoothBands[b]
            val coeff = if (normalized > prev) 0.58f else 0.24f
            val smoothed = prev + (normalized - prev) * coeff
            smoothBands[b] = smoothed

            when {
                b < 7 -> {
                    bassSum += smoothed
                    bassCount++
                }
                b < 20 -> {
                    midSum += smoothed
                    midCount++
                }
                else -> {
                    trebleSum += smoothed
                    trebleCount++
                }
            }
        }

        val rawBass = (bassSum / max(1, bassCount)).coerceIn(0f, 1f)
        val rawMid = (midSum / max(1, midCount)).coerceIn(0f, 1f)
        val rawTreble = (trebleSum / max(1, trebleCount)).coerceIn(0f, 1f)
        val rawOverall = min(1f, max(rms * 3.1f, rawBass * 0.65f + rawMid * 0.35f))

        smoothBass += (rawBass - smoothBass) * if (rawBass > smoothBass) 0.62f else 0.22f
        smoothMid += (rawMid - smoothMid) * if (rawMid > smoothMid) 0.55f else 0.22f
        smoothTreble += (rawTreble - smoothTreble) * if (rawTreble > smoothTreble) 0.55f else 0.24f
        smoothOverall += (rawOverall - smoothOverall) * if (rawOverall > smoothOverall) 0.60f else 0.22f

        AudioSpectrumBridge.emit(
            AudioSpectrumSnapshot(
                bass = smoothBass,
                mid = smoothMid,
                treble = smoothTreble,
                overall = smoothOverall,
                bands = smoothBands.toList(),
                isActive = true,
            )
        )
    }

    private fun fftInPlace(re: FloatArray, im: FloatArray) {
        val n = re.size
        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]
                re[i] = re[j]
                re[j] = tr
                val ti = im[i]
                im[i] = im[j]
                im[j] = ti
            }
        }

        // Butterfly passes
        var len = 2
        while (len <= n) {
            val angle = -2.0 * PI / len
            val wLenRe = cos(angle).toFloat()
            val wLenIm = sin(angle).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                val half = len / 2
                for (k in 0 until half) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + half] * wRe - im[i + k + half] * wIm
                    val vIm = re[i + k + half] * wIm + im[i + k + half] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + half] = uRe - vRe
                    im[i + k + half] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }
}
