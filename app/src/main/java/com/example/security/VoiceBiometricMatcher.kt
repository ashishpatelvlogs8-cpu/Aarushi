package com.example.security

import androidx.annotation.StringRes
import com.example.R
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class BiometricSensitivity(
    val thresholdScore: Float,
    @StringRes val labelRes: Int,
) {
    RELAXED(0.70f, R.string.bio_sensitivity_relaxed),
    BALANCED(0.78f, R.string.bio_sensitivity_balanced),
    STRICT(0.85f, R.string.bio_sensitivity_strict),
}

enum class SecurityTimeoutOption(
    val durationMs: Long,
    @StringRes val labelRes: Int,
) {
    EVERY_COMMAND(0L, R.string.bio_timeout_every),
    TWO_MINUTES(120_000L, R.string.bio_timeout_two_min),
    FIVE_MINUTES(300_000L, R.string.bio_timeout_five_min),
    UNTIL_LOCKED(-1L, R.string.bio_timeout_until_locked),
}

enum class VoiceSampleIssue {
    TOO_QUIET,
    TOO_SHORT,
    INVALID_PROFILE,
}

data class VoicePrintVector(
    val features: List<Float>,
    val medianPitchHz: Float,
    val voicedFrameCount: Int,
) {
    fun toSerializedString(): String {
        val pitchStr = String.format(Locale.US, "%.4f", medianPitchHz)
        val featStr = features.joinToString(",") { String.format(Locale.US, "%.6f", it) }
        return "$pitchStr|$voicedFrameCount|$featStr"
    }

    companion object {
        const val FEATURE_COUNT = 30

        fun fromSerializedString(raw: String?): VoicePrintVector? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split('|')
            if (parts.size != 3) return null
            val pitch = parts[0].toFloatOrNull() ?: return null
            val frames = parts[1].toIntOrNull() ?: 0
            val floats = parts[2].split(',').mapNotNull { it.trim().toFloatOrNull() }
            if (floats.size != FEATURE_COUNT) return null
            return VoicePrintVector(
                features = normalizeL2(floats),
                medianPitchHz = pitch,
                voicedFrameCount = frames,
            )
        }

        internal fun normalizeL2(values: List<Float>): List<Float> {
            val norm = sqrt(values.sumOf { (it * it).toDouble() }).toFloat()
            if (norm <= 1e-6f) return values
            return values.map { it / norm }
        }
    }
}

sealed interface VoiceSampleExtraction {
    data class Success(val vector: VoicePrintVector) : VoiceSampleExtraction
    data class Rejected(val issue: VoiceSampleIssue) : VoiceSampleExtraction
}

data class VoiceVerificationResult(
    val matched: Boolean,
    val similarityScore: Float,
    val confidencePercent: Int,
    val thresholdPercent: Int,
    val qualityIssue: VoiceSampleIssue? = null,
)

object VoiceBiometricMatcher {
    const val SAMPLE_RATE_HZ = 16_000
    const val REQUIRED_ENROLL_SAMPLES = 3
    const val MIN_MATCH_THRESHOLD = 0.60f
    const val MAX_MATCH_THRESHOLD = 0.95f
    const val DEFAULT_MATCH_THRESHOLD = 0.78f

    fun clampThreshold(threshold: Float): Float =
        threshold.coerceIn(MIN_MATCH_THRESHOLD, MAX_MATCH_THRESHOLD)

    private const val FRAME_SIZE = 400 // 25ms @ 16kHz
    private const val HOP_SIZE = 160   // 10ms @ 16kHz
    private const val FFT_SIZE = 512
    private const val NUM_MEL_BANDS = 18
    private const val NUM_MFCC = 13 // excluding c0 -> c1..c13
    private const val MIN_VOICED_FRAMES = 10
    private const val MIN_SIGNAL_RMS = 0.015f

    private val hammingWindow: FloatArray by lazy {
        FloatArray(FRAME_SIZE) { n ->
            (0.54 - 0.46 * cos((2.0 * PI * n) / (FRAME_SIZE - 1))).toFloat()
        }
    }

    private val melFilterBank: Array<FloatArray> by lazy {
        buildMelFilterBank(
            numFilters = NUM_MEL_BANDS,
            fftSize = FFT_SIZE,
            sampleRate = SAMPLE_RATE_HZ,
            minFreqHz = 80.0,
            maxFreqHz = 7600.0,
        )
    }

    fun extractVoicePrint(
        pcmSamples: ShortArray,
        sampleCount: Int = pcmSamples.size,
    ): VoiceSampleExtraction {
        val count = sampleCount.coerceIn(0, pcmSamples.size)
        if (count < FRAME_SIZE * 4) {
            return VoiceSampleExtraction.Rejected(VoiceSampleIssue.TOO_SHORT)
        }

        val normalized = FloatArray(count) { i -> pcmSamples[i] / 32768f }

        // Remove DC offset
        val meanDc = normalized.average().toFloat()
        for (i in normalized.indices) {
            normalized[i] -= meanDc
        }

        // First-pass RMS per frame for VAD
        val frameOffsets = mutableListOf<Int>()
        val frameRmsList = mutableListOf<Float>()
        var offset = 0
        var maxFrameRms = 0f
        while (offset + FRAME_SIZE <= count) {
            var sumSq = 0.0
            for (i in 0 until FRAME_SIZE) {
                val s = normalized[offset + i]
                sumSq += s * s
            }
            val rms = sqrt(sumSq / FRAME_SIZE).toFloat()
            frameOffsets.add(offset)
            frameRmsList.add(rms)
            if (rms > maxFrameRms) maxFrameRms = rms
            offset += HOP_SIZE
        }

        if (maxFrameRms < MIN_SIGNAL_RMS) {
            return VoiceSampleExtraction.Rejected(VoiceSampleIssue.TOO_QUIET)
        }

        val vadThreshold = max(MIN_SIGNAL_RMS * 0.65f, maxFrameRms * 0.16f)
        val voicedIndices = frameOffsets.indices.filter { frameRmsList[it] >= vadThreshold }
        if (voicedIndices.size < MIN_VOICED_FRAMES) {
            return VoiceSampleExtraction.Rejected(VoiceSampleIssue.TOO_SHORT)
        }

        // Apply pre-emphasis
        val emphasized = FloatArray(count)
        emphasized[0] = normalized[0]
        for (i in 1 until count) {
            emphasized[i] = normalized[i] - 0.97f * normalized[i - 1]
        }

        val mfccFrames = ArrayList<FloatArray>(voicedIndices.size)
        val pitchValues = ArrayList<Float>(voicedIndices.size)
        val centroids = ArrayList<Float>(voicedIndices.size)
        val zcrs = ArrayList<Float>(voicedIndices.size)

        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)
        val powerSpectrum = FloatArray(FFT_SIZE / 2 + 1)

        for (frameIdx in voicedIndices) {
            val start = frameOffsets[frameIdx]

            // Zero-crossing rate & pitch on un-emphasized frame
            val zcr = computeZcr(normalized, start, FRAME_SIZE)
            zcrs.add(zcr)
            val pitchHz = estimatePitchAutocorrelation(normalized, start, FRAME_SIZE, SAMPLE_RATE_HZ)
            if (pitchHz != null) {
                pitchValues.add(pitchHz)
            }

            // Hamming window + zero-padded FFT
            real.fill(0f)
            imag.fill(0f)
            for (i in 0 until FRAME_SIZE) {
                real[i] = emphasized[start + i] * hammingWindow[i]
            }
            fftInPlace(real, imag)

            var magSum = 0f
            var weightedFreqSum = 0f
            val binHz = SAMPLE_RATE_HZ.toFloat() / FFT_SIZE
            for (k in 0..FFT_SIZE / 2) {
                val re = real[k]
                val im = imag[k]
                val pow = re * re + im * im
                powerSpectrum[k] = pow
                val mag = sqrt(pow)
                magSum += mag
                weightedFreqSum += mag * (k * binHz)
            }

            if (magSum > 1e-6f) {
                centroids.add((weightedFreqSum / magSum) / (SAMPLE_RATE_HZ / 2f))
            }

            // Mel filterbank log energies -> DCT c1..c13
            val logMel = FloatArray(NUM_MEL_BANDS)
            for (m in 0 until NUM_MEL_BANDS) {
                val bank = melFilterBank[m]
                var energy = 1e-7f
                for (k in bank.indices) {
                    energy += powerSpectrum[k] * bank[k]
                }
                logMel[m] = ln(energy)
            }

            val mfcc = FloatArray(NUM_MFCC)
            for (c in 1..NUM_MFCC) {
                var sum = 0.0
                for (m in 0 until NUM_MEL_BANDS) {
                    sum += logMel[m] * cos(PI * c * (m + 0.5) / NUM_MEL_BANDS)
                }
                mfcc[c - 1] = sum.toFloat()
            }
            mfccFrames.add(mfcc)
        }

        // Mean & Std Dev across voiced frames for c1..c13
        val means = FloatArray(NUM_MFCC)
        for (frame in mfccFrames) {
            for (i in 0 until NUM_MFCC) {
                means[i] += frame[i]
            }
        }
        for (i in 0 until NUM_MFCC) {
            means[i] /= mfccFrames.size
        }

        val stds = FloatArray(NUM_MFCC)
        for (frame in mfccFrames) {
            for (i in 0 until NUM_MFCC) {
                val diff = frame[i] - means[i]
                stds[i] += diff * diff
            }
        }
        for (i in 0 until NUM_MFCC) {
            stds[i] = sqrt(stds[i] / mfccFrames.size)
        }

        val medianPitchHz = if (pitchValues.isNotEmpty()) {
            val sorted = pitchValues.sorted()
            sorted[sorted.size / 2]
        } else {
            0f
        }
        val pitchSpread = if (pitchValues.size >= 3) {
            val meanP = pitchValues.average().toFloat()
            sqrt(pitchValues.map { (it - meanP) * (it - meanP) }.average()).toFloat()
        } else {
            0f
        }
        val avgCentroid = if (centroids.isNotEmpty()) centroids.average().toFloat() else 0.25f
        val avgZcr = if (zcrs.isNotEmpty()) zcrs.average().toFloat() else 0.1f

        val rawFeatures = ArrayList<Float>(VoicePrintVector.FEATURE_COUNT)
        for (i in 0 until NUM_MFCC) rawFeatures.add(means[i])
        for (i in 0 until NUM_MFCC) rawFeatures.add(stds[i] * 0.45f)
        // Prosodic + spectral brightness cues scaled to match MFCC magnitude range
        rawFeatures.add((medianPitchHz / 200f) * 3.5f)
        rawFeatures.add((pitchSpread / 60f) * 1.5f)
        rawFeatures.add(avgCentroid * 4.0f)
        rawFeatures.add(avgZcr * 4.0f)

        return VoiceSampleExtraction.Success(
            VoicePrintVector(
                features = VoicePrintVector.normalizeL2(rawFeatures),
                medianPitchHz = medianPitchHz,
                voicedFrameCount = voicedIndices.size,
            )
        )
    }

    fun mergeEnrollmentSamples(samples: List<VoicePrintVector>): VoicePrintVector? {
        if (samples.isEmpty()) return null
        val dim = VoicePrintVector.FEATURE_COUNT
        if (samples.any { it.features.size != dim }) return null

        val avgFeatures = FloatArray(dim)
        for (sample in samples) {
            for (i in 0 until dim) {
                avgFeatures[i] += sample.features[i]
            }
        }
        for (i in 0 until dim) {
            avgFeatures[i] /= samples.size
        }

        val validPitches = samples.map { it.medianPitchHz }.filter { it > 0f }
        val medianPitch = if (validPitches.isNotEmpty()) {
            val sorted = validPitches.sorted()
            sorted[sorted.size / 2]
        } else {
            0f
        }
        val totalFrames = samples.sumOf { it.voicedFrameCount }

        return VoicePrintVector(
            features = VoicePrintVector.normalizeL2(avgFeatures.toList()),
            medianPitchHz = medianPitch,
            voicedFrameCount = totalFrames,
        )
    }

    fun verifySample(
        enrolled: VoicePrintVector?,
        candidate: VoicePrintVector,
        sensitivity: BiometricSensitivity,
        customThreshold: Float? = null,
    ): VoiceVerificationResult {
        val effectiveThreshold = clampThreshold(customThreshold ?: sensitivity.thresholdScore)
        val thresholdPct = (effectiveThreshold * 100f).roundToInt()
        if (enrolled == null || enrolled.features.size != candidate.features.size) {
            return VoiceVerificationResult(
                matched = false,
                similarityScore = 0f,
                confidencePercent = 0,
                thresholdPercent = thresholdPct,
                qualityIssue = VoiceSampleIssue.INVALID_PROFILE,
            )
        }

        var dot = 0.0
        for (i in enrolled.features.indices) {
            dot += enrolled.features[i] * candidate.features[i]
        }
        // Cosine similarity in [-1, 1] -> map positive affinity cleanly to [0, 1]
        val spectralAffinity = ((dot.toFloat() + 1f) / 2f).coerceIn(0f, 1f)

        val finalScore = if (enrolled.medianPitchHz > 40f && candidate.medianPitchHz > 40f) {
            val semitoneRatio = abs(log10(candidate.medianPitchHz / enrolled.medianPitchHz) * 12f / log10(2f))
            // Smooth Gaussian falloff: ~1.0 at 0 semitones, ~0.88 at 2 semitones, ~0.35 at 6 semitones
            val pitchAffinity = kotlin.math.exp(-(semitoneRatio * semitoneRatio) / 18f).toFloat()
            (spectralAffinity * 0.78f + pitchAffinity * 0.22f).coerceIn(0f, 1f)
        } else {
            spectralAffinity
        }

        val confidencePercent = (finalScore * 100f).roundToInt().coerceIn(0, 100)
        return VoiceVerificationResult(
            matched = finalScore >= effectiveThreshold,
            similarityScore = finalScore,
            confidencePercent = confidencePercent,
            thresholdPercent = thresholdPct,
        )
    }

    private fun computeZcr(samples: FloatArray, start: Int, length: Int): Float {
        var crossings = 0
        for (i in 1 until length) {
            val prev = samples[start + i - 1]
            val curr = samples[start + i]
            if ((prev >= 0f && curr < 0f) || (prev < 0f && curr >= 0f)) {
                crossings++
            }
        }
        return crossings.toFloat() / length
    }

    private fun estimatePitchAutocorrelation(
        samples: FloatArray,
        start: Int,
        length: Int,
        sampleRate: Int,
    ): Float? {
        val minLag = sampleRate / 380 // ~42
        val maxLag = min(length / 2, sampleRate / 70) // ~200
        if (maxLag <= minLag) return null

        var r0 = 0.0
        for (i in 0 until length) {
            val v = samples[start + i]
            r0 += v * v
        }
        if (r0 <= 1e-6) return null

        var bestLag = -1
        var bestNorm = 0.0
        for (lag in minLag..maxLag) {
            var corr = 0.0
            var energyRight = 0.0
            val limit = length - lag
            for (i in 0 until limit) {
                val a = samples[start + i]
                val b = samples[start + i + lag]
                corr += a * b
                energyRight += b * b
            }
            val denom = sqrt(r0 * energyRight)
            if (denom > 1e-6) {
                val norm = corr / denom
                if (norm > bestNorm) {
                    bestNorm = norm
                    bestLag = lag
                }
            }
        }

        return if (bestLag > 0 && bestNorm >= 0.42) {
            sampleRate.toFloat() / bestLag
        } else {
            null
        }
    }

    private fun fftInPlace(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr
                val ti = imag[i]
                imag[i] = imag[j]
                imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang).toFloat()
            val wLenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                for (k in 0 until len / 2) {
                    val uRe = real[i + k]
                    val uIm = imag[i + k]
                    val idx = i + k + len / 2
                    val vRe = real[idx] * wRe - imag[idx] * wIm
                    val vIm = real[idx] * wIm + imag[idx] * wRe

                    real[i + k] = uRe + vRe
                    imag[i + k] = uIm + vIm
                    real[idx] = uRe - vRe
                    imag[idx] = uIm - vIm

                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }

    private fun buildMelFilterBank(
        numFilters: Int,
        fftSize: Int,
        sampleRate: Int,
        minFreqHz: Double,
        maxFreqHz: Double,
    ): Array<FloatArray> {
        fun hzToMel(hz: Double) = 2595.0 * log10(1.0 + hz / 700.0)
        fun melToHz(mel: Double) = 700.0 * (10.0.pow(mel / 2595.0) - 1.0)

        val lowMel = hzToMel(minFreqHz)
        val highMel = hzToMel(maxFreqHz)
        val melPoints = DoubleArray(numFilters + 2) { i ->
            lowMel + (highMel - lowMel) * i / (numFilters + 1)
        }
        val binPoints = IntArray(numFilters + 2) { i ->
            ((fftSize + 1) * melToHz(melPoints[i]) / sampleRate).toInt().coerceIn(0, fftSize / 2)
        }

        return Array(numFilters) { m ->
            val filter = FloatArray(fftSize / 2 + 1)
            val left = binPoints[m]
            val center = binPoints[m + 1]
            val right = binPoints[m + 2]

            if (center > left) {
                for (k in left until center) {
                    filter[k] = ((k - left).toFloat() / (center - left).toFloat()).coerceIn(0f, 1f)
                }
            }
            if (right > center) {
                for (k in center..right) {
                    filter[k] = ((right - k).toFloat() / (right - center).toFloat()).coerceIn(0f, 1f)
                }
            }
            filter
        }
    }
}
