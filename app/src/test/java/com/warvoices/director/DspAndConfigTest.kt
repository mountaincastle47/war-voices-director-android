package com.warvoices.director

import com.warvoices.director.engine.LookaheadLimiter
import com.warvoices.director.engine.MixEngine
import com.warvoices.director.engine.StereoBedSource
import com.warvoices.director.engine.VoicesConfig
import com.warvoices.director.engine.linToDb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DspAndConfigTest {
    private class ConstantBed(private val v: Float) : StereoBedSource {
        override fun nextFrame(out: FloatArray) {
            out[0] = v
            out[1] = v
        }
    }

    @Test
    fun brickwallLimiterCapsChaosSpikesAndNaNs() {
        val lim = LookaheadLimiter(48_000)
        val out = FloatArray(2)
        var maxPeak = 0f
        for (i in 0 until 20_000) {
            val inL = when {
                i % 500 == 0 -> Float.NaN
                i % 100 == 0 -> 25.0f
                else -> -3.5f
            }
            val inR = if (i % 77 == 0) Float.POSITIVE_INFINITY else 4.2f
            lim.process(inL, inR, out)
            assertTrue(out[0].isFinite() && out[1].isFinite())
            maxPeak = maxOf(maxPeak, abs(out[0]), abs(out[1]))
        }
        val peakDb = linToDb(maxPeak)
        assertTrue("Peak exceeded ceiling: $peakDb dBFS", peakDb <= -1.40f)
    }

    @Test
    fun bedToggleRampsSmoothlyWithoutClicking() {
        val mix = MixEngine(ConstantBed(0.5f), speechVol = 1f, bedVol = 0.4f, bedEnabled = false)
        val out = FloatArray(2)
        mix.nextFrame48k(out)
        assertEquals(0f, out[0], 1e-6f)

        mix.bedEnabled = true
        val samples = FloatArray(2400)
        for (i in samples.indices) {
            mix.nextFrame48k(out)
            samples[i] = out[0]
        }
        // Account for 5ms limiter lookahead; after ~2000 frames bed should be ramped up smoothly
        val late = samples.takeLast(100).average().toFloat()
        assertTrue("Bed should ramp up smoothly, got $late", late > 0.15f)
        for (i in 1 until samples.size) {
            assertTrue("Step discontinuity at $i", abs(samples[i] - samples[i - 1]) < 0.05f)
        }
    }

    @Test
    fun configSanitizesInvalidValues() {
        val dirty = VoicesConfig(
            speechVol = Float.NaN,
            bedVol = Float.POSITIVE_INFINITY,
            bedToSpeechRatio = Float.NaN,
            frontFilter = "  ",
            factionFilter = "",
            speechesPerFront = 0,
            gapMinS = Float.NEGATIVE_INFINITY,
            gapMaxS = 0.2f,
            logMaxLines = 5,
        ).sanitized()
        assertTrue(dirty.speechVol in 0f..1.5f)
        assertTrue(dirty.bedVol in 0f..1f)
        assertTrue(dirty.bedToSpeechRatio.isFinite())
        assertEquals("all", dirty.frontFilter)
        assertEquals("all", dirty.factionFilter)
        assertEquals(1, dirty.speechesPerFront)
        assertEquals(10, dirty.logMaxLines)
        assertTrue(dirty.gapMaxS >= dirty.gapMinS)

        val def = VoicesConfig()
        assertEquals(false, def.mediaPlayerMode)
        assertTrue(def.autoDelayMode)
        assertTrue(def.logAutoScroll)
        assertTrue(def.logAutoClear)
        assertEquals(150, def.logMaxLines)
        assertEquals(1.2f, def.gapMinS, 1e-4f)
        assertEquals(3.2f, def.gapMaxS, 1e-4f)
        assertTrue(def.selectedLanguages.isEmpty())

        val migrated = VoicesConfig(englishOnly = true, selectedLanguages = emptyList()).sanitized()
        assertEquals(listOf("English"), migrated.selectedLanguages)
        assertEquals(false, migrated.englishOnly)
    }
}
