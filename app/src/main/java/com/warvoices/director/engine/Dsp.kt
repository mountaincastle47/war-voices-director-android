package com.warvoices.director.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

const val INTERNAL_SR = 48_000
private const val LIMITER_CEILING_DB = -1.5
private val LIMITER_CEILING_LIN = Math.pow(10.0, LIMITER_CEILING_DB / 20.0).toFloat()

fun linToDb(v: Float): Float {
    val clean = if (v.isFinite()) abs(v) else 0f
    return if (clean <= 1e-6f) -60.0f else (20.0 * log10(clean.toDouble())).toFloat().coerceAtLeast(-60.0f)
}

fun dbToLin(db: Float): Float = Math.pow(10.0, db.toDouble() / 20.0).toFloat()

fun formatBedLabel(path: String): String {
    val name = path.substringAfterLast('/').substringAfterLast('\\')
    val stem = name.substringBeforeLast('.', name)
    val words = stem.replace('_', ' ').replace('-', ' ').trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return if (words.isEmpty()) "Ambience Loop" else words.joinToString(" ")
}

data class BedAnalysis(
    val analyzedS: Float,
    val rmsDbfs: Float,
    val speechBandDbfs: Float,
    val peakDbfs: Float,
    val optimalBedVol: Float,
)

interface StereoBedSource {
    fun nextFrame(out: FloatArray) // writes [L, R]
    fun close() {}
}

private class Biquad(
    private val b0: Float,
    private val b1: Float,
    private val b2: Float,
    private val a1: Float,
    private val a2: Float,
) {
    private var z1 = 0f
    private var z2 = 0f

    fun process(x: Float): Float {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    companion object {
        fun bandpass(centerHz: Float, q: Float, sr: Float = INTERNAL_SR.toFloat()): Biquad {
            val w0 = 2.0 * Math.PI * centerHz / sr
            val alpha = sin(w0) / (2.0 * q)
            val cosW0 = cos(w0)
            val a0 = 1.0 + alpha
            return Biquad(
                b0 = (alpha / a0).toFloat(),
                b1 = 0f,
                b2 = (-alpha / a0).toFloat(),
                a1 = ((-2.0 * cosW0) / a0).toFloat(),
                a2 = ((1.0 - alpha) / a0).toFloat(),
            )
        }
    }
}

fun analyzeBedStream(bed: StereoBedSource, maxSeconds: Float = 45f): BedAnalysis {
    val maxFrames = (maxSeconds * INTERNAL_SR).toInt().coerceAtLeast(INTERNAL_SR)
    val bp = Biquad.bandpass(1100f, 0.7f)
    val frame = FloatArray(2)
    var sumSq = 0.0
    var speechSq = 0.0
    var peak = 0f
    var count = 0

    while (count < maxFrames) {
        bed.nextFrame(frame)
        val l = if (frame[0].isFinite()) frame[0] else 0f
        val r = if (frame[1].isFinite()) frame[1] else 0f
        val m = 0.5f * (l + r)
        val sb = bp.process(m)
        sumSq += 0.5 * (l * l + r * r)
        speechSq += sb * sb
        peak = max(peak, max(abs(l), abs(r)))
        count++
    }

    val rmsLin = sqrt(sumSq / max(1, count)).toFloat()
    val sbLin = sqrt(speechSq / max(1, count)).toFloat()
    val rmsDb = linToDb(rmsLin)
    val sbDb = linToDb(sbLin)
    val peakDb = linToDb(peak)

    // Keep speech-band ambience comfortably below normalized -16 LUFS speeches (~-34 dBFS target)
    val targetDb = -33.0f
    val refDb = max(rmsDb, sbDb + 2.0f)
    val deltaDb = (targetDb - refDb).coerceIn(-30f, 6f)
    val optVol = dbToLin(deltaDb).coerceIn(0.08f, 0.55f)

    return BedAnalysis(
        analyzedS = count.toFloat() / INTERNAL_SR.toFloat(),
        rmsDbfs = rmsDb,
        speechBandDbfs = sbDb,
        peakDbfs = peakDb,
        optimalBedVol = optVol,
    )
}

data class LimiterTelemetry(
    val peakLDbfs: Float,
    val peakRDbfs: Float,
    val grDb: Float,
    val limiting: Boolean,
)

/**
 * 5 ms lookahead stereo brickwall limiter capped at -1.5 dBFS.
 */
class LookaheadLimiter(sr: Int = INTERNAL_SR) {
    private val lookahead = (sr * 0.005).toInt().coerceAtLeast(16)
    private val delayL = FloatArray(lookahead)
    private val delayR = FloatArray(lookahead)
    private var idx = 0
    private var gain = 1.0f
    private val releaseCoeff = Math.exp(-1.0 / (sr * 0.060)).toFloat()
    private var maxPeakL = 0f
    private var maxPeakR = 0f
    private var minGain = 1.0f

    fun process(inL: Float, inR: Float, out: FloatArray) {
        val xL = if (inL.isFinite()) inL else 0f
        val xR = if (inR.isFinite()) inR else 0f

        val delayedL = delayL[idx]
        val delayedR = delayR[idx]
        delayL[idx] = xL
        delayR[idx] = xR
        idx = (idx + 1) % lookahead

        val absIn = max(abs(xL), abs(xR))
        val targetGain = if (absIn > LIMITER_CEILING_LIN) {
            LIMITER_CEILING_LIN / absIn
        } else {
            1.0f
        }
        gain = if (targetGain < gain) {
            targetGain
        } else {
            targetGain + (gain - targetGain) * releaseCoeff
        }

        var yL = delayedL * gain
        var yR = delayedR * gain
        // Hard safety clamp guarantees zero overflow above -1.5 dBFS even on impulses
        yL = yL.coerceIn(-LIMITER_CEILING_LIN, LIMITER_CEILING_LIN)
        yR = yR.coerceIn(-LIMITER_CEILING_LIN, LIMITER_CEILING_LIN)

        maxPeakL = max(maxPeakL, abs(yL))
        maxPeakR = max(maxPeakR, abs(yR))
        minGain = min(minGain, gain)

        out[0] = yL
        out[1] = yR
    }

    fun takeTelemetry(): LimiterTelemetry {
        val t = LimiterTelemetry(
            peakLDbfs = linToDb(maxPeakL),
            peakRDbfs = linToDb(maxPeakR),
            grDb = if (minGain < 0.999f) -linToDb(minGain) else 0f,
            limiting = minGain < 0.99f,
        )
        maxPeakL = 0f
        maxPeakR = 0f
        minGain = 1.0f
        return t
    }
}

class MixEngine(
    private var bed: StereoBedSource?,
    @Volatile var speechVol: Float = 1.0f,
    @Volatile var bedVol: Float = 0.25f,
    @Volatile var bedEnabled: Boolean = false,
) {
    val limiter = LookaheadLimiter(INTERNAL_SR)
    private var speechInterleaved = FloatArray(0)
    private var speechFrames = 0
    private var speechPos = 0
    private var pauseRemaining = 0
    private var bedGateGain = if (bedEnabled && bed != null) 1.0f else 0.0f
    private val bedRampStep = 1.0f / (INTERNAL_SR * 0.030f) // 30 ms click-free ramp
    private val fadeOutFrames = (INTERNAL_SR * 0.015f).toInt()
    private val edgeFadeInFrames = (INTERNAL_SR * 0.020f).toInt()
    private val edgeFadeOutFrames = (INTERNAL_SR * 0.030f).toInt()
    private var skipFadeRemaining = 0
    private val bedScratch = FloatArray(2)

    fun loadSpeechBuffer(interleavedStereo: FloatArray, postGapMs: Int) {
        speechInterleaved = interleavedStereo
        speechFrames = interleavedStereo.size / 2
        speechPos = 0
        pauseRemaining = ((postGapMs.coerceAtLeast(0).toLong() * INTERNAL_SR) / 1000L).toInt()
        skipFadeRemaining = 0
    }

    fun skipCurrentSpeech() {
        if (speechPos < speechFrames) {
            skipFadeRemaining = min(fadeOutFrames, speechFrames - speechPos)
        } else {
            pauseRemaining = 0
        }
    }

    fun swapBed(newBed: StereoBedSource?) {
        val old = bed
        bed = newBed
        old?.close()
    }

    fun isSpeechFinished(): Boolean = speechPos >= speechFrames && pauseRemaining <= 0

    fun inPauseGap(): Boolean = speechPos >= speechFrames && pauseRemaining > 0

    fun speechPosFrames(): Int = speechPos

    fun speechLenFrames(): Int = speechFrames

    fun nextFrame48k(out: FloatArray) {
        var spL = 0f
        var spR = 0f
        val sv = speechVol.coerceIn(0f, 1.5f)

        if (speechPos < speechFrames) {
            var g = 1.0f
            val base = speechPos * 2
            if (skipFadeRemaining > 0) {
                g = skipFadeRemaining.toFloat() / fadeOutFrames.coerceAtLeast(1).toFloat()
                skipFadeRemaining--
                if (skipFadeRemaining == 0) {
                    speechPos = speechFrames
                    pauseRemaining = 0
                }
            } else {
                // Unconditional subtle 20 ms fade-in / 30 ms fade-out safety net against clicks
                if (speechPos < edgeFadeInFrames) {
                    g *= speechPos.toFloat() / edgeFadeInFrames.toFloat()
                }
                val rem = speechFrames - speechPos
                if (rem in 1..edgeFadeOutFrames) {
                    g *= rem.toFloat() / edgeFadeOutFrames.toFloat()
                }
            }
            if (base + 1 < speechInterleaved.size) {
                spL = speechInterleaved[base] * sv * g
                spR = speechInterleaved[base + 1] * sv * g
            }
            if (speechPos < speechFrames) {
                speechPos++
            }
        } else if (pauseRemaining > 0) {
            pauseRemaining--
        }

        val targetBed = if (bedEnabled && bed != null) 1.0f else 0.0f
        bedGateGain = if (bedGateGain < targetBed) {
            min(targetBed, bedGateGain + bedRampStep)
        } else if (bedGateGain > targetBed) {
            max(targetBed, bedGateGain - bedRampStep)
        } else {
            bedGateGain
        }

        var bL = 0f
        var bR = 0f
        val activeBed = bed
        if (activeBed != null && bedGateGain > 1e-6f) {
            activeBed.nextFrame(bedScratch)
            val bg = bedGateGain * bedVol.coerceIn(0f, 1f)
            bL = bedScratch[0] * bg
            bR = bedScratch[1] * bg
        }

        limiter.process(spL + bL, spR + bR, out)
    }

    fun close() {
        bed?.close()
        bed = null
    }
}
