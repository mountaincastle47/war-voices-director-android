package com.warvoices.director.engine

import kotlin.math.roundToInt

/**
 * Fast, deterministic SplitMix64 + Xoroshiro-style PRNG so seeded playback and exports
 * match identically across runs with zero external dependencies.
 */
class SeededRng(seed: Long) {
    private var state: Long = if (seed == 0L) 0x9E3779B97F4A7C15UL.toLong() else seed

    fun nextLong(): Long {
        var z = state + 0x9E3779B97F4A7C15UL.toLong()
        state = z
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
        return z xor (z ushr 31)
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be > 0" }
        val raw = nextLong() and Long.MAX_VALUE
        return (raw % bound.toLong()).toInt()
    }

    fun nextIntRange(lo: Int, hi: Int): Int {
        return if (hi <= lo) lo else lo + nextInt(hi - lo + 1)
    }
}

data class DirectorFilter(
    val front: Front? = null,
    val faction: String? = null,
    val languages: List<String> = emptyList(),
) {
    fun matchesLanguage(sp: Speech): Boolean {
        if (languages.isEmpty()) return true
        return languages.any { it.equals(sp.language.trim(), ignoreCase = true) }
    }

    companion object {
        fun fromConfig(frontId: String, faction: String, languages: List<String>): DirectorFilter {
            val front = if (frontId.equals("all", ignoreCase = true)) null else Front.fromId(frontId)
            val fac = if (faction.equals("all", ignoreCase = true) || faction.isBlank()) null else faction
            return DirectorFilter(front = front, faction = fac, languages = languages)
        }
    }
}

data class DirectorConfig(
    val seed: Long = 0L,
    val filter: DirectorFilter = DirectorFilter(),
    val gapMinS: Float = 2.0f,
    val gapMaxS: Float = 5.0f,
    val narratorBridges: Boolean = true,
    val speechesPerFront: Int = 3,
)

data class ScheduledSpeech(
    val speechIdx: Int,
    val speech: Speech,
    val postGapMs: Int,
    val usedFallbackPool: Boolean,
    val matchingPoolSize: Int,
)

class SpeechDirector(
    val manifest: Manifest,
    initialCfg: DirectorConfig = DirectorConfig(),
) {
    private var cfg = initialCfg.copy(speechesPerFront = initialCfg.speechesPerFront.coerceIn(1, 10))
    private val rng = SeededRng(cfg.seed)
    private var globalPlaySeq = 0L
    private val lastPlayedSeq = LongArray(manifest.speeches.size) { 0L }
    private val hasPlayed = BooleanArray(manifest.speeches.size) { false }
    private val playCounts = IntArray(manifest.speeches.size) { 0 }
    private var lastSpeechIdx: Int = -1
    private var activeFront: Front? = null
    private var lastFront: Front? = null
    private var speechesInCurrentFront = 0
    private val frontPlayCounts = HashMap<Front, Int>()
    private var pendingFrontTransition = false
    private var pendingVictoryForFront: Front? = null
    var totalStarted: Long = 0L
        private set

    fun setFilter(filter: DirectorFilter) {
        val frontChanged = cfg.filter.front != filter.front
        cfg = cfg.copy(filter = filter)
        if (frontChanged) {
            activeFront = filter.front
            speechesInCurrentFront = 0
            pendingFrontTransition = cfg.narratorBridges
            pendingVictoryForFront = null
        }
    }

    fun setGapRange(minS: Float, maxS: Float) {
        val lo = if (minS.isFinite()) minS.coerceIn(0.0f, 15.0f) else 2.0f
        val hi = if (maxS.isFinite()) maxS.coerceIn(lo, 20.0f) else lo.coerceAtLeast(5.0f)
        cfg = cfg.copy(gapMinS = lo, gapMaxS = hi)
    }

    fun setNarratorBridges(enabled: Boolean, speechesPerFront: Int) {
        cfg = cfg.copy(
            narratorBridges = enabled,
            speechesPerFront = speechesPerFront.coerceIn(1, 10),
        )
    }

    fun triggerNextFront() {
        pendingVictoryForFront = null
        pendingFrontTransition = true
    }

    fun matchingIndices(): List<Int> {
        val f = cfg.filter
        val out = ArrayList<Int>()
        for (i in manifest.speeches.indices) {
            val sp = manifest.speeches[i]
            if (sp.isNarration()) continue
            if (cfg.narratorBridges && sp.isVictory()) continue
            if (f.front != null && sp.front != f.front) continue
            if (f.faction != null && !f.faction.equals("all", ignoreCase = true) && !sp.faction.equals(f.faction, ignoreCase = true)) {
                continue
            }
            if (!f.matchesLanguage(sp)) continue
            out.add(i)
        }
        return out
    }

    private fun isConclusionNarration(sp: Speech): Boolean =
        sp.isNarration() && (
            sp.id.contains("outro", ignoreCase = true) ||
                sp.title.contains("conclusion", ignoreCase = true)
            )

    private fun introNarrationsForFront(front: Front): List<Int> {
        val exact = ArrayList<Int>()
        for (i in manifest.speeches.indices) {
            val sp = manifest.speeches[i]
            if (sp.isNarration() && !isConclusionNarration(sp) && sp.front == front) {
                exact.add(i)
            }
        }
        if (exact.isNotEmpty()) return exact

        // If a front has no native intro narration (e.g., Air Assault), borrow a clean intro narration
        val anyIntro = ArrayList<Int>()
        for (i in manifest.speeches.indices) {
            val sp = manifest.speeches[i]
            if (sp.isNarration() && !isConclusionNarration(sp) && sp.front == Front.WESTERN) {
                anyIntro.add(i)
            }
        }
        if (anyIntro.isNotEmpty()) return anyIntro
        return manifest.speeches.indices.filter { manifest.speeches[it].isNarration() && !isConclusionNarration(manifest.speeches[it]) }
    }

    private fun hasNativeIntroNarration(front: Front): Boolean =
        manifest.speeches.any { it.isNarration() && !isConclusionNarration(it) && it.front == front }

    private fun victoriesForFront(front: Front): List<Int> {
        val f = cfg.filter
        val strict = ArrayList<Int>()
        for (i in manifest.speeches.indices) {
            val sp = manifest.speeches[i]
            if (!sp.isVictory() || sp.front != front) continue
            if (f.faction != null && !f.faction.equals("all", ignoreCase = true) && !sp.faction.equals(f.faction, ignoreCase = true)) {
                continue
            }
            if (!f.matchesLanguage(sp)) continue
            strict.add(i)
        }
        if (strict.isNotEmpty()) return strict
        return manifest.speeches.indices.filter {
            val sp = manifest.speeches[it]
            sp.isVictory() && sp.front == front
        }
    }

    private fun pickNextFront(available: List<Front>): Front {
        if (available.size == 1) return available[0]
        // On a fresh session (totalStarted == 0), prefer a front with its own native intro narration
        val startupPool = if (totalStarted == 0L) {
            val withIntro = available.filter { hasNativeIntroNarration(it) }
            withIntro.ifEmpty { available }
        } else {
            available
        }
        val candidates = startupPool.filter { it != lastFront }
        val active = candidates.ifEmpty { startupPool }
        val minPlays = active.minOf { frontPlayCounts[it] ?: 0 }
        val tier = active.filter { (frontPlayCounts[it] ?: 0) == minPlays }
        return tier[rng.nextInt(tier.size)]
    }

    private fun pickShuffleBag(pool: List<Int>): Int {
        if (pool.size == 1) return pool[0]
        val candidates = pool.filter { it != lastSpeechIdx }
        val active = candidates.ifEmpty { pool }
        val minPlays = active.minOf { playCounts[it] }
        val tier = active.filter { playCounts[it] == minPlays }
            .sortedBy { if (hasPlayed[it]) lastPlayedSeq[it] else 0L }

        val unplayed = tier.count { !hasPlayed[it] }
        if (unplayed > 0) {
            return tier[rng.nextInt(unplayed)]
        }
        val window = (tier.size / 2).coerceIn(1, tier.size)
        return tier[rng.nextInt(window)]
    }

    fun nextSpeech(): ScheduledSpeech {
        val matched = matchingIndices()
        val speechPool: List<Int>
        val usedFallback: Boolean
        if (matched.isEmpty()) {
            val nonNarr = manifest.speeches.indices.filter { !manifest.speeches[it].isNarration() }
            speechPool = nonNarr.ifEmpty { manifest.speeches.indices.toList() }
            usedFallback = true
        } else {
            speechPool = matched
            usedFallback = false
        }

        val matchingPoolSize = speechPool.size
        var chosenIdx: Int? = null

        if (cfg.narratorBridges) {
            val pinnedFront = cfg.filter.front
            if (pinnedFront != null) {
                val wantVictory = pendingVictoryForFront == pinnedFront ||
                    (!pendingFrontTransition &&
                        activeFront == pinnedFront &&
                        speechesInCurrentFront >= cfg.speechesPerFront * 2)
                if (wantVictory) {
                    val vics = victoriesForFront(pinnedFront)
                    pendingVictoryForFront = null
                    speechesInCurrentFront = 0
                    pendingFrontTransition = true
                    if (vics.isNotEmpty()) {
                        chosenIdx = pickShuffleBag(vics)
                    }
                }
                if (chosenIdx == null) {
                    val wantNarr = pendingFrontTransition || activeFront != pinnedFront
                    activeFront = pinnedFront
                    pendingFrontTransition = false
                    if (wantNarr) {
                        val narrs = introNarrationsForFront(pinnedFront)
                        if (narrs.isNotEmpty()) {
                            speechesInCurrentFront = 0
                            chosenIdx = pickShuffleBag(narrs)
                        }
                    }
                }
            } else {
                val fronts = ArrayList<Front>()
                for (i in speechPool) {
                    val fr = manifest.speeches[i].front
                    if (fr !in fronts) fronts.add(fr)
                }

                val activeValid = activeFront != null && activeFront in fronts

                // Play post-battle victory speech after finishing speechesPerFront, right before switching fronts
                if (activeValid && !pendingFrontTransition && speechesInCurrentFront >= cfg.speechesPerFront) {
                    val af = activeFront
                    if (af != null) {
                        val vics = victoriesForFront(af)
                        pendingVictoryForFront = null
                        pendingFrontTransition = true
                        speechesInCurrentFront = 0
                        if (vics.isNotEmpty()) {
                            chosenIdx = pickShuffleBag(vics)
                        }
                    }
                }

                if (chosenIdx == null) {
                    val needTransition = !activeValid || pendingFrontTransition
                    if (needTransition && fronts.isNotEmpty()) {
                        val nextFront = pickNextFront(fronts)
                        activeFront = nextFront
                        lastFront = nextFront
                        frontPlayCounts[nextFront] = (frontPlayCounts[nextFront] ?: 0) + 1
                        speechesInCurrentFront = 0
                        pendingFrontTransition = false
                        pendingVictoryForFront = null

                        val narrs = introNarrationsForFront(nextFront)
                        if (narrs.isNotEmpty()) {
                            chosenIdx = pickShuffleBag(narrs)
                        }
                    }
                }

                if (chosenIdx == null) {
                    val af = activeFront
                    if (af != null) {
                        val frontPool = speechPool.filter { manifest.speeches[it].front == af }
                        if (frontPool.isNotEmpty()) {
                            chosenIdx = pickShuffleBag(frontPool)
                            speechesInCurrentFront++
                        }
                    }
                }
            }
        }

        val finalIdx = chosenIdx ?: run {
            val idx = pickShuffleBag(speechPool)
            speechesInCurrentFront++
            idx
        }

        globalPlaySeq++
        lastPlayedSeq[finalIdx] = globalPlaySeq
        hasPlayed[finalIdx] = true
        playCounts[finalIdx]++
        lastSpeechIdx = finalIdx
        totalStarted++

        val loMs = (cfg.gapMinS.coerceIn(0.0f, 15.0f) * 1000.0f).roundToInt()
        val hiMs = (cfg.gapMaxS.coerceIn(cfg.gapMinS, 20.0f) * 1000.0f).roundToInt()
        val chosenSpeech = manifest.speeches[finalIdx]
        val rawGapMs = rng.nextIntRange(loMs, hiMs)
        val postGapMs = if (chosenSpeech.isNarration() || chosenSpeech.isVictory()) {
            rawGapMs.coerceAtLeast(1500)
        } else {
            rawGapMs
        }

        return ScheduledSpeech(
            speechIdx = finalIdx,
            speech = chosenSpeech,
            postGapMs = postGapMs,
            usedFallbackPool = usedFallback,
            matchingPoolSize = matchingPoolSize,
        )
    }
}
