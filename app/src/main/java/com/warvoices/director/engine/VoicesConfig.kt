package com.warvoices.director.engine

import kotlinx.serialization.Serializable

@Serializable
data class VoicesConfig(
    val speechVol: Float = 1.0f,
    val bedVol: Float = 0.25f,
    val bedEnabled: Boolean = false,
    val selectedBed: String? = null,
    val volumeRatioLock: Boolean = true,
    val bedToSpeechRatio: Float = 0.25f,
    val autoAnalyzeBed: Boolean = true,
    val frontFilter: String = "all",
    val factionFilter: String = "all",
    val englishOnly: Boolean = false,
    val selectedLanguages: List<String> = emptyList(),
    val narratorBridges: Boolean = true,
    val speechesPerFront: Int = 3,
    val autoDelayMode: Boolean = true,
    val gapMinS: Float = 1.2f,
    val gapMaxS: Float = 3.2f,
    val mediaPlayerMode: Boolean = false,
    val logAutoScroll: Boolean = true,
    val logAutoClear: Boolean = true,
    val logMaxLines: Int = 150,
    val customPackUri: String? = null,
) {
    fun sanitized(): VoicesConfig {
        val sv = if (speechVol.isFinite()) speechVol.coerceIn(0.0f, 1.5f) else 1.0f
        val bv = if (bedVol.isFinite()) bedVol.coerceIn(0.0f, 1.0f) else 0.25f
        val ratio = if (bedToSpeechRatio.isFinite()) bedToSpeechRatio.coerceIn(0.0f, 1.5f) else 0.25f
        val gMin = if (gapMinS.isFinite()) gapMinS.coerceIn(0.3f, 6.0f) else 1.2f
        val gMax = if (gapMaxS.isFinite()) gapMaxS.coerceIn(gMin, 6.0f) else gMin.coerceAtLeast(3.2f)
        val front = frontFilter.trim().ifEmpty { "all" }
        val faction = factionFilter.trim().ifEmpty { "all" }
        val rawLangs = if (englishOnly && selectedLanguages.isEmpty()) {
            listOf("English")
        } else {
            selectedLanguages
        }
        val dedupLangs = ArrayList<String>()
        for (lang in rawLangs) {
            val t = lang.trim()
            if (t.isNotEmpty() && dedupLangs.none { it.equals(t, ignoreCase = true) }) {
                dedupLangs.add(t)
            }
        }
        dedupLangs.sortBy { it.lowercase() }
        return copy(
            speechVol = sv,
            bedVol = bv,
            bedToSpeechRatio = ratio,
            frontFilter = front,
            factionFilter = faction,
            englishOnly = false,
            selectedLanguages = dedupLangs,
            speechesPerFront = speechesPerFront.coerceIn(1, 10),
            gapMinS = gMin,
            gapMaxS = gMax,
            logMaxLines = logMaxLines.coerceIn(10, 2000),
        )
    }
}
