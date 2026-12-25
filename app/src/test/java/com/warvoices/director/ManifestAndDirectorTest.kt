package com.warvoices.director

import com.warvoices.director.engine.DirectorConfig
import com.warvoices.director.engine.DirectorFilter
import com.warvoices.director.engine.Front
import com.warvoices.director.engine.Manifest
import com.warvoices.director.engine.Speech
import com.warvoices.director.engine.SpeechDirector
import com.warvoices.director.engine.SpeechRole
import com.warvoices.director.engine.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManifestAndDirectorTest {
    private fun syntheticManifest(count: Int): Manifest {
        val fronts = listOf(Front.WESTERN, Front.ITALIAN, Front.EASTERN, Front.MIDDLE_EAST, Front.AIR_ASSAULT)
        val factions = listOf(
            "British Empire" to "English",
            "German Empire" to "German",
            "Kingdom of Italy" to "Italian",
            "Ottoman Empire" to "Turkish",
            "Russian Empire" to "Russian",
        )
        val speeches = (0 until count).map { i ->
            val (fac, lang) = factions[i % factions.size]
            Speech(
                id = "sp_$i",
                title = "Speech $i",
                operation = "Op ${i / 2}",
                map = "Map $i",
                faction = fac,
                language = lang,
                front = fronts[i % fronts.size],
                role = if (i % 2 == 0) SpeechRole.ATTACKER else SpeechRole.DEFENDER,
                sourceVideo = "test",
                clipPath = "clips/sp_$i.opus",
                durationS = 20.0,
                cues = listOf(SubtitleCue(0.0, 5.0, if (lang != "English") "Orig $i" else null, "Text $i")),
            )
        }
        return Manifest(version = 2, sampleRate = 48_000, channels = 2, speeches = speeches).validateAndIndex()
    }

    @Test
    fun manifestParsesBilingualAndExcludesNarratorFromFactions() {
        val raw = """
            {
              "version": 2,
              "sample_rate": 48000,
              "channels": 2,
              "speeches": [
                {
                  "id": "narr_1",
                  "title": "Intro",
                  "operation": "Op",
                  "map": "Map",
                  "faction": "Narrator",
                  "language": "English",
                  "front": "western",
                  "role": "narration",
                  "clip_path": "clips/narr_1.opus",
                  "duration_s": 12.0,
                  "cues": [{ "start_s": 0.0, "end_s": 6.0, "text": "Historical intro." }]
                },
                {
                  "id": "de_1",
                  "title": "German",
                  "operation": "Op",
                  "map": "Map",
                  "faction": "German Empire",
                  "language": "German",
                  "front": "western",
                  "role": "attacker",
                  "clip_path": "clips/de_1.opus",
                  "duration_s": 18.0,
                  "cues": [{ "start_s": 0.0, "end_s": 8.0, "original_text": "Vorwärts!", "text": "Forward!" }]
                }
              ]
            }
        """.trimIndent()
        val m = Manifest.parseJson(raw)
        assertEquals(2, m.speeches.size)
        assertEquals(listOf("German Empire"), m.factions)
        assertTrue(m.speeches[0].isNarration())
        assertEquals("Vorwärts!", m.speeches[1].cues[0].originalText)
        assertEquals("Forward!", m.speeches[1].cues[0].text)
    }

    @Test
    fun shuffleBagCycles100PercentAcross5Seeds() {
        val m = syntheticManifest(20)
        for (seed in listOf(1L, 42L, 1337L, 20261224L, 999_999L)) {
            val dir = SpeechDirector(m, DirectorConfig(seed = seed, narratorBridges = false))
            val seen = HashSet<Int>()
            var prev = -1
            repeat(20) {
                val ev = dir.nextSpeech()
                assertNotEquals(prev, ev.speechIdx)
                assertTrue("Repeated early for seed=$seed", seen.add(ev.speechIdx))
                prev = ev.speechIdx
            }
            assertEquals(20, seen.size)
        }
    }

    @Test
    fun narratorBridgesTransitionBetweenFrontsAndRespectTriggerNextFront() {
        val base = syntheticManifest(10).speeches.toMutableList()
        for ((i, fr) in listOf(
            Front.WESTERN,
            Front.ITALIAN,
            Front.EASTERN,
            Front.MIDDLE_EAST,
            Front.AIR_ASSAULT,
        ).withIndex()) {
            base.add(
                Speech(
                    id = "narr_$i",
                    title = "${fr.displayName} Intro",
                    operation = "Op",
                    map = "Map",
                    faction = "Narrator",
                    language = "English",
                    front = fr,
                    role = SpeechRole.NARRATION,
                    clipPath = "clips/narr_$i.opus",
                    durationS = 15.0,
                ),
            )
            base.add(
                Speech(
                    id = "vic_$i",
                    title = "${fr.displayName} Victory",
                    operation = "Op",
                    map = "Map",
                    faction = "British Empire",
                    language = "English",
                    front = fr,
                    role = SpeechRole.VICTORY,
                    clipPath = "clips/vic_$i.opus",
                    durationS = 18.0,
                ),
            )
        }
        val m = Manifest(version = 2, sampleRate = 48_000, channels = 2, speeches = base).validateAndIndex()
        val dir = SpeechDirector(m, DirectorConfig(seed = 99L, narratorBridges = true, speechesPerFront = 2))

        val e0 = dir.nextSpeech()
        val e1 = dir.nextSpeech()
        val e2 = dir.nextSpeech()
        val e3 = dir.nextSpeech()
        val e4 = dir.nextSpeech()
        assertTrue(e0.speech.isNarration())
        assertEquals(e0.speech.front, e1.speech.front)
        assertFalse(e1.speech.isNarration() || e1.speech.isVictory())
        assertEquals(e0.speech.front, e2.speech.front)
        assertFalse(e2.speech.isNarration() || e2.speech.isVictory())
        // Post-battle Victory speech plays right before transitioning to the next Front
        assertEquals(e0.speech.front, e3.speech.front)
        assertTrue(e3.speech.isVictory())
        // Next Front starts with a new Woman's Narration bridge
        assertNotEquals(e0.speech.front, e4.speech.front)
        assertTrue(e4.speech.isNarration())

        val prevFront = e4.speech.front
        dir.triggerNextFront()
        val e5 = dir.nextSpeech()
        assertNotEquals(prevFront, e5.speech.front)
    }

    @Test
    fun startupAlwaysStartsWithIntroNarrationAcross50Seeds() {
        val base = syntheticManifest(20).speeches.toMutableList()
        // Only add native intro narrations for western/italian/eastern/middle_east (NOT air_assault),
        // matching the real bundled pack, plus outro conclusions that must NOT play as the opener.
        for ((i, fr) in listOf(Front.WESTERN, Front.ITALIAN, Front.EASTERN, Front.MIDDLE_EAST).withIndex()) {
            base.add(
                Speech(
                    id = "narr_intro_$i",
                    title = "${fr.displayName} (Narrator Intro)",
                    operation = "Op",
                    map = "Map",
                    faction = "Narrator",
                    language = "English",
                    front = fr,
                    role = SpeechRole.NARRATION,
                    clipPath = "clips/narr_intro_$i.opus",
                    durationS = 20.0,
                ),
            )
            base.add(
                Speech(
                    id = "narr_outro_$i",
                    title = "${fr.displayName} (Narrator Conclusion)",
                    operation = "Op",
                    map = "Map",
                    faction = "Narrator",
                    language = "English",
                    front = fr,
                    role = SpeechRole.NARRATION,
                    clipPath = "clips/narr_outro_$i.opus",
                    durationS = 20.0,
                ),
            )
        }
        val m = Manifest(version = 2, sampleRate = 48_000, channels = 2, speeches = base).validateAndIndex()
        for (seed in 1L..50L) {
            val dir = SpeechDirector(m, DirectorConfig(seed = seed * 7919L, narratorBridges = true))
            val first = dir.nextSpeech()
            assertTrue("Seed $seed did not start with narration: ${first.speech.id}", first.speech.isNarration())
            assertFalse("Seed $seed started with outro conclusion: ${first.speech.id}", first.speech.id.contains("outro"))
            assertNotEquals("Seed $seed started on air_assault with no native intro", Front.AIR_ASSAULT, first.speech.front)
            assertTrue("Narration post-gap should be >= 1500ms", first.postGapMs >= 1500)
        }
    }

    @Test
    fun filtersAndEmptyFilterFallbackAndDeterminism() {
        val m = syntheticManifest(20)
        val d1 = SpeechDirector(m, DirectorConfig(seed = 12345L, narratorBridges = false, filter = DirectorFilter(languages = listOf("English"))))
        val d2 = SpeechDirector(m, DirectorConfig(seed = 12345L, narratorBridges = false, filter = DirectorFilter(languages = listOf("English"))))
        repeat(8) {
            val a = d1.nextSpeech()
            val b = d2.nextSpeech()
            assertEquals(a.speech.id, b.speech.id)
            assertEquals(a.postGapMs, b.postGapMs)
            assertTrue(a.speech.isEnglish())
            assertFalse(a.usedFallbackPool)
        }

        d1.setFilter(DirectorFilter(front = Front.WESTERN, faction = "Ottoman Empire", languages = listOf("English")))
        val fb = d1.nextSpeech()
        assertTrue(fb.usedFallbackPool)
        assertEquals(20, fb.matchingPoolSize)

        d1.setFilter(DirectorFilter(languages = listOf("German", "Russian")))
        repeat(10) {
            val lang = d1.nextSpeech().speech.language
            assertTrue("Unexpected language $lang", lang == "German" || lang == "Russian")
        }
    }

    @Test
    fun bundledManifestLoadsAndCyclesAll191ClipsWithoutError() {
        val f = java.io.File("src/bundled/assets/manifest.json")
        if (!f.exists()) return
        val m = Manifest.parseJson(f.readText(Charsets.UTF_8))
        assertEquals(191, m.speeches.size)
        assertEquals(28, m.speeches.count { it.isNarration() })
        assertEquals(24, m.speeches.count { it.isVictory() })
        assertFalse(m.factions.contains("Narrator"))

        // Stress-cycle across multiple seeds & filter modes
        for (seed in listOf(1L, 42L, 2026L)) {
            val dir = SpeechDirector(m, DirectorConfig(seed = seed, narratorBridges = true, speechesPerFront = 3))
            var prevId = ""
            repeat(120) {
                val ev = dir.nextSpeech()
                assertNotEquals("Back-to-back repeat for seed=$seed", prevId, ev.speech.id)
                prevId = ev.speech.id
            }
        }
        val enDir = SpeechDirector(m, DirectorConfig(seed = 77L, narratorBridges = false, filter = DirectorFilter(languages = listOf("English"))))
        repeat(60) {
            assertTrue(enDir.nextSpeech().speech.isEnglish())
        }
        assertEquals(listOf("English", "French", "German", "Italian", "Russian", "Turkish"), m.languages)
        val multiDir = SpeechDirector(m, DirectorConfig(seed = 78L, narratorBridges = false, filter = DirectorFilter(languages = listOf("French", "German"))))
        repeat(40) {
            val lang = multiDir.nextSpeech().speech.language
            assertTrue("Unexpected language $lang", lang == "French" || lang == "German")
        }
        val pinnedDir = SpeechDirector(m, DirectorConfig(seed = 88L, narratorBridges = true, speechesPerFront = 2, filter = DirectorFilter(front = Front.WESTERN)))
        repeat(30) {
            assertEquals(Front.WESTERN, pinnedDir.nextSpeech().speech.front)
        }
    }
}
