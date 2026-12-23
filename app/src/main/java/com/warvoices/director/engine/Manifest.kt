package com.warvoices.director.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json

@Serializable
enum class Front(val id: String, val displayName: String, val badgeLabel: String) {
    @SerialName("western")
    WESTERN("western", "Western Front", "WESTERN"),

    @SerialName("italian")
    ITALIAN("italian", "Italian Front", "ITALIAN"),

    @SerialName("eastern")
    EASTERN("eastern", "Eastern Front", "EASTERN"),

    @SerialName("middle_east")
    MIDDLE_EAST("middle_east", "Middle East", "MIDDLE EAST"),

    @SerialName("air_assault")
    AIR_ASSAULT("air_assault", "Air Assault", "AIR ASSAULT"),

    @SerialName("other")
    OTHER("other", "Other", "OTHER");

    companion object {
        fun fromId(raw: String): Front? {
            val key = raw.trim().lowercase()
            return entries.firstOrNull { it.id == key }
        }
    }
}

@Serializable
enum class SpeechRole(val displayName: String) {
    @SerialName("attacker")
    ATTACKER("Attacker"),

    @SerialName("defender")
    DEFENDER("Defender"),

    @SerialName("briefing")
    BRIEFING("Briefing"),

    @SerialName("narration")
    NARRATION("Narrator"),

    @SerialName("victory")
    VICTORY("Victory"),
}

@Serializable
data class SubtitleCue(
    @SerialName("start_s") val startS: Double = 0.0,
    @SerialName("end_s") val endS: Double = 0.0,
    @SerialName("original_text") val originalText: String? = null,
    val text: String = "",
)

@Serializable
data class Speech(
    val id: String,
    val title: String,
    val operation: String,
    val map: String,
    val faction: String,
    val language: String,
    val front: Front = Front.OTHER,
    val role: SpeechRole = SpeechRole.BRIEFING,
    @SerialName("source_video") val sourceVideo: String = "",
    @SerialName("clip_path") val clipPath: String,
    @SerialName("duration_s") val durationS: Double,
    val cues: List<SubtitleCue> = emptyList(),
) {
    fun isEnglish(): Boolean {
        val lang = language.trim().lowercase()
        return lang == "en" || lang.startsWith("english")
    }

    fun isNarration(): Boolean = role == SpeechRole.NARRATION

    fun isVictory(): Boolean = role == SpeechRole.VICTORY
}

@Serializable
data class Manifest(
    val version: Int = 2,
    @SerialName("sample_rate") val sampleRate: Int = 48_000,
    val channels: Int = 2,
    val speeches: List<Speech> = emptyList(),
    @Transient var factions: List<String> = emptyList(),
    @Transient var languages: List<String> = emptyList(),
) {
    fun validateAndIndex(): Manifest {
        require(speeches.isNotEmpty()) { "Manifest contains zero speeches" }
        require(sampleRate == 48_000) { "Expected 48000 Hz manifest, found $sampleRate Hz" }

        val seenIds = HashSet<String>()
        val factionSet = sortedSetOf<String>()
        val languageSet = sortedSetOf<String>()
        val fixedSpeeches = ArrayList<Speech>(speeches.size)

        for (sp in speeches) {
            require(sp.id.isNotBlank()) { "Manifest contains a speech with an empty id" }
            require(seenIds.add(sp.id)) { "Duplicate speech id in manifest: ${sp.id}" }
            require(sp.durationS.isFinite() && sp.durationS > 0.0) {
                "Speech ${sp.id} has invalid duration_s: ${sp.durationS}"
            }
            if (sp.faction.isNotBlank() && !sp.isNarration() && !sp.faction.equals("Narrator", ignoreCase = true)) {
                factionSet.add(sp.faction.trim())
            }
            if (sp.language.isNotBlank() && !sp.isNarration()) {
                languageSet.add(sp.language.trim())
            }

            var prevStart = -1.0
            val fixedCues = ArrayList<SubtitleCue>(sp.cues.size)
            for (cue in sp.cues) {
                require(cue.startS.isFinite() && cue.endS.isFinite()) {
                    "Speech ${sp.id} has non-finite cue timestamp"
                }
                val s = cue.startS.coerceAtLeast(0.0)
                val e = cue.endS.coerceAtLeast(s)
                require(s + 0.05 >= prevStart) {
                    "Speech ${sp.id} has non-monotonic cue start $s after $prevStart"
                }
                prevStart = s
                fixedCues.add(cue.copy(startS = s, endS = e))
            }
            fixedSpeeches.add(sp.copy(cues = fixedCues))
        }

        return copy(
            speeches = fixedSpeeches,
            factions = factionSet.toList(),
            languages = languageSet.toList(),
        )
    }

    fun availableFronts(): List<Front> = speeches.map { it.front }.distinct().sortedBy { it.ordinal }

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        fun parseJson(raw: String): Manifest {
            return json.decodeFromString(serializer(), raw).validateAndIndex()
        }
    }
}
