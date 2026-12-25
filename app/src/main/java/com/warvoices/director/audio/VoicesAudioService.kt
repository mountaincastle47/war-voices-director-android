package com.warvoices.director.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.Uri
import android.os.Binder
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import android.util.Log
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import com.warvoices.director.MainActivity
import com.warvoices.director.R
import com.warvoices.director.engine.BedAnalysis
import com.warvoices.director.engine.DirectorConfig
import com.warvoices.director.engine.DirectorFilter
import com.warvoices.director.engine.Front
import com.warvoices.director.engine.INTERNAL_SR
import com.warvoices.director.engine.Manifest
import com.warvoices.director.engine.MixEngine
import com.warvoices.director.engine.ScheduledSpeech
import com.warvoices.director.engine.SpeechDirector
import com.warvoices.director.engine.SpeechRole
import com.warvoices.director.engine.StereoBedSource
import com.warvoices.director.engine.SubtitleCue
import com.warvoices.director.engine.VoicesConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

data class SubtitleLogLine(
    val timestampS: Double,
    val faction: String,
    val originalText: String?,
    val text: String,
    val isHeader: Boolean,
    val isNarration: Boolean,
)

data class HudState(
    val isRunning: Boolean = false,
    val paused: Boolean = false,
    val elapsedS: Double = 0.0,
    val seed: Long = 0L,
    val hasPack: Boolean = false,
    val packError: String? = null,
    val currentTitle: String = "Ready",
    val currentOperation: String = "",
    val currentMap: String = "",
    val currentFaction: String = "",
    val currentLanguage: String = "",
    val currentFront: Front = Front.WESTERN,
    val currentRole: SpeechRole = SpeechRole.BRIEFING,
    val clipElapsedS: Double = 0.0,
    val clipDurationS: Double = 0.0,
    val inPauseGap: Boolean = false,
    val matchingPoolSize: Int = 0,
    val usedFallbackPool: Boolean = false,
    val peakLDbfs: Float = -60f,
    val peakRDbfs: Float = -60f,
    val limiterGrDb: Float = 0f,
    val limiterActive: Boolean = false,
    val bedEnabled: Boolean = false,
    val bedError: String? = null,
    val bedAnalyzing: Boolean = false,
    val bedAnalysis: BedAnalysis? = null,
    val factions: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val historyVersion: Long = 0L,
    val history: List<SubtitleLogLine> = emptyList(),
)

private sealed class AudioCommand {
    data object SkipSpeech : AudioCommand()
    data object NextFront : AudioCommand()
    data class SetFilter(val filter: DirectorFilter) : AudioCommand()
    data class SetNarratorBridges(val enabled: Boolean, val speechesPerFront: Int) : AudioCommand()
    data class SetGapRange(val minS: Float, val maxS: Float) : AudioCommand()
    data class SwapBedReady(val bed: StereoBedSource?, val error: String?) : AudioCommand()
    data class SetLogLimit(val autoClear: Boolean, val maxLines: Int) : AudioCommand()
    data object ClearHistory : AudioCommand()
}

private data class DecodedSpeech(
    val event: ScheduledSpeech,
    val stereo: FloatArray,
)

class VoicesAudioService : Service() {
    inner class LocalBinder : Binder() {
        val service: VoicesAudioService get() = this@VoicesAudioService
    }

    private val binder = LocalBinder()
    private val _hudState = MutableStateFlow(HudState())
    val hudState: StateFlow<HudState> = _hudState.asStateFlow()

    @Volatile var currentConfig: VoicesConfig = VoicesConfig()
        private set

    @Volatile var currentManifest: Manifest? = null
        private set

    @Volatile var currentPack: PackSource? = null
        private set

    private val cmdQueue = ConcurrentLinkedQueue<AudioCommand>()
    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private var workerThread: Thread? = null
    private lateinit var decodeExecutor: ExecutorService
    private lateinit var controlThread: HandlerThread
    private lateinit var controlHandler: Handler
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var pausedByTransientFocusLoss = false

    @Volatile private var liveSpeechVol = 1.0f
    @Volatile private var liveBedVol = 0.25f
    @Volatile private var liveBedEnabled = false

    companion object {
        private const val CHANNEL_ID = "war_voices_playback"
        private const val NOTIF_ID = 4201
        private const val ACTION_PLAY_PAUSE = "com.warvoices.director.PLAY_PAUSE"
        private const val ACTION_SKIP = "com.warvoices.director.SKIP"
        private const val ACTION_NEXT_FRONT = "com.warvoices.director.NEXT_FRONT"
        private const val ACTION_TOGGLE_BED = "com.warvoices.director.TOGGLE_BED"
        private const val ACTION_STOP = "com.warvoices.director.STOP"
    }

    override fun onCreate() {
        super.onCreate()
        currentConfig = ConfigStore.load(this)
        liveSpeechVol = currentConfig.speechVol
        liveBedVol = currentConfig.bedVol
        liveBedEnabled = currentConfig.bedEnabled

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        decodeExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "war-voices-decode").apply { priority = Thread.NORM_PRIORITY - 1 }
        }
        controlThread = HandlerThread("war-voices-control").apply { start() }
        controlHandler = Handler(controlThread.looper)
        createNotificationChannel()
        mediaSession = MediaSessionCompat(this, "WarVoicesDirector").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() { setPaused(false) }
                override fun onPause() { setPaused(true) }
                override fun onSkipToNext() { skipSpeech() }
                override fun onStop() { stopEngine() }
            })
            isActive = currentConfig.mediaPlayerMode
        }

        // Load manifest immediately so UI filters work before playback starts
        reloadPack()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> togglePause()
            ACTION_SKIP -> skipSpeech()
            ACTION_NEXT_FRONT -> nextFront()
            ACTION_TOGGLE_BED -> toggleBed()
            ACTION_STOP -> {
                stopEngine()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopEngine()
        runCatching { decodeExecutor.shutdownNow() }
        runCatching { controlThread.quitSafely() }
        mediaSession.release()
        super.onDestroy()
    }

    fun reloadPack(customUri: String? = currentConfig.customPackUri): Boolean {
        val pack: PackSource? = when {
            !customUri.isNullOrBlank() -> PackSource.SafFolder(Uri.parse(customUri))
            hasBundledManifest(this) -> PackSource.BundledAssets
            else -> null
        }
        if (pack == null) {
            currentPack = null
            currentManifest = null
            _hudState.value = _hudState.value.copy(
                hasPack = false,
                packError = null,
                factions = emptyList(),
            )
            return false
        }

        return try {
            val mf = loadManifest(this, pack)
            currentPack = pack
            currentManifest = mf
            val nonNarr = mf.speeches.count { !it.isNarration() }
            Log.i("WarVoices", "Loaded pack (${pack.javaClass.simpleName}): ${mf.speeches.size} total clips ($nonNarr officer/victory, ${mf.speeches.size - nonNarr} narrator)")
            _hudState.value = _hudState.value.copy(
                hasPack = true,
                packError = null,
                factions = mf.factions,
                languages = mf.languages,
                matchingPoolSize = nonNarr,
            )
            true
        } catch (e: Exception) {
            Log.e("WarVoices", "Failed to load pack: ${e.message}", e)
            currentPack = null
            currentManifest = null
            _hudState.value = _hudState.value.copy(
                hasPack = false,
                packError = e.message ?: "Failed to load manifest.json",
                factions = emptyList(),
                languages = emptyList(),
            )
            false
        }
    }

    fun startPlaybackIfNeeded() {
        if (running.get()) {
            setPaused(false)
            return
        }
        val mf = currentManifest
        val pack = currentPack
        if (mf == null || pack == null) {
            if (!reloadPack()) return
        }
        val manifest = currentManifest ?: return
        val packSource = currentPack ?: return

        if (currentConfig.mediaPlayerMode) {
            mediaSession.isActive = true
            requestAudioFocus()
        } else {
            mediaSession.isActive = false
            abandonAudioFocus()
        }
        acquireWakeLock()
        running.set(true)
        paused.set(false)

        val seed = Random.nextLong()
        val intent = Intent(this, VoicesAudioService::class.java)
        startForegroundService(intent)
        startForeground(NOTIF_ID, buildNotification("Initializing...", "", false))

        workerThread = Thread({
            runAudioLoop(manifest, packSource, seed)
        }, "war-voices-audio").apply {
            priority = Thread.MAX_PRIORITY - 1
            start()
        }
    }

    fun stopEngine() {
        running.set(false)
        paused.set(false)
        workerThread?.interrupt()
        workerThread?.join(1500)
        workerThread = null
        releaseWakeLock()
        abandonAudioFocus()
        stopForeground(STOP_FOREGROUND_REMOVE)
        _hudState.value = _hudState.value.copy(isRunning = false, paused = false, peakLDbfs = -60f, peakRDbfs = -60f)
    }

    fun togglePause() {
        if (!running.get()) {
            startPlaybackIfNeeded()
        } else {
            setPaused(!paused.get())
        }
    }

    fun setPaused(p: Boolean) {
        pausedByTransientFocusLoss = false
        paused.set(p)
        if (!p && currentConfig.mediaPlayerMode && running.get()) {
            requestAudioFocus()
        }
        _hudState.value = _hudState.value.copy(paused = p)
        val st = _hudState.value
        if (currentConfig.mediaPlayerMode) {
            updateMediaSession(st)
        }
        updateNotification(st)
    }

    fun setMediaPlayerMode(enabled: Boolean) {
        if (currentConfig.mediaPlayerMode == enabled) return
        updateConfig { it.copy(mediaPlayerMode = enabled) }
        if (enabled) {
            mediaSession.isActive = true
            if (running.get() && !paused.get()) {
                requestAudioFocus()
            }
            updateMediaSession(_hudState.value)
        } else {
            pausedByTransientFocusLoss = false
            abandonAudioFocus()
            mediaSession.isActive = false
        }
        if (running.get()) {
            updateNotification(_hudState.value)
        }
    }

    fun skipSpeech() {
        cmdQueue.add(AudioCommand.SkipSpeech)
    }

    fun nextFront() {
        if (!running.get()) {
            startPlaybackIfNeeded()
        } else {
            cmdQueue.add(AudioCommand.NextFront)
        }
    }

    fun toggleBed() {
        val next = !currentConfig.bedEnabled
        updateConfig { it.copy(bedEnabled = next) }
        liveBedEnabled = next
        _hudState.value = _hudState.value.copy(bedEnabled = next)
        val st = _hudState.value
        updateNotification(st)
    }

    fun updateSpeechVol(vol: Float, applyRatio: Boolean = true) {
        val v = vol.coerceIn(0f, 1.5f)
        liveSpeechVol = v
        updateConfig { cfg ->
            if (applyRatio && cfg.volumeRatioLock) {
                val bv = (v * cfg.bedToSpeechRatio).coerceIn(0f, 1f)
                liveBedVol = bv
                cfg.copy(speechVol = v, bedVol = bv)
            } else {
                cfg.copy(speechVol = v)
            }
        }
    }

    fun updateBedVol(vol: Float) {
        val bv = vol.coerceIn(0f, 1f)
        liveBedVol = bv
        updateConfig { cfg ->
            val newRatio = if (cfg.volumeRatioLock && cfg.speechVol > 0.01f) {
                (bv / cfg.speechVol).coerceIn(0f, 1.5f)
            } else cfg.bedToSpeechRatio
            cfg.copy(bedVol = bv, bedToSpeechRatio = newRatio)
        }
    }

    fun toggleRatioLock() {
        updateConfig { cfg ->
            val locked = !cfg.volumeRatioLock
            val ratio = if (locked && cfg.speechVol > 0.01f) {
                (cfg.bedVol / cfg.speechVol).coerceIn(0f, 1.5f)
            } else cfg.bedToSpeechRatio
            cfg.copy(volumeRatioLock = locked, bedToSpeechRatio = ratio)
        }
    }

    fun resetOptimalVolumes() {
        val opt = _hudState.value.bedAnalysis?.optimalBedVol ?: 0.25f
        liveSpeechVol = 1.0f
        liveBedVol = opt.coerceIn(0f, 1f)
        updateConfig {
            it.copy(
                speechVol = 1.0f,
                bedVol = liveBedVol,
                volumeRatioLock = true,
                bedToSpeechRatio = opt.coerceIn(0f, 1.5f),
            )
        }
    }

    fun selectBed(source: String?) {
        updateConfig { it.copy(selectedBed = source) }
        submitAsyncBedLoad(source)
        if (source != null && currentConfig.autoAnalyzeBed) {
            analyzeSelectedBed(apply = true)
        }
    }

    private fun submitAsyncBedLoad(source: String?) {
        if (source.isNullOrBlank()) {
            cmdQueue.add(AudioCommand.SwapBedReady(null, null))
            return
        }
        decodeExecutor.submit {
            val result = runCatching { openBedSource(this, source) }
            cmdQueue.add(
                AudioCommand.SwapBedReady(
                    bed = result.getOrNull(),
                    error = result.exceptionOrNull()?.message,
                )
            )
        }
    }

    fun analyzeSelectedBed(apply: Boolean) {
        val src = currentConfig.selectedBed ?: return
        if (_hudState.value.bedAnalyzing) return
        _hudState.value = _hudState.value.copy(bedAnalyzing = true, bedError = null)
        Thread({
            try {
                val res = analyzeBedFile(this, src)
                if (apply) {
                    val bv = (currentConfig.speechVol * res.optimalBedVol).coerceIn(0f, 1f)
                    liveBedVol = bv
                    updateConfig {
                        it.copy(
                            volumeRatioLock = true,
                            bedToSpeechRatio = res.optimalBedVol.coerceIn(0f, 1.5f),
                            bedVol = bv,
                        )
                    }
                }
                _hudState.value = _hudState.value.copy(bedAnalyzing = false, bedAnalysis = res, bedError = null)
            } catch (e: Exception) {
                _hudState.value = _hudState.value.copy(bedAnalyzing = false, bedError = e.message)
            }
        }, "war-voices-bed-analyze").start()
    }

    fun setFilters(frontId: String, faction: String, languages: List<String>) {
        updateConfig { it.copy(frontFilter = frontId, factionFilter = faction, selectedLanguages = languages) }
        cmdQueue.add(AudioCommand.SetFilter(DirectorFilter.fromConfig(frontId, faction, languages)))
    }

    fun setNarratorBridges(enabled: Boolean, speechesPerFront: Int = currentConfig.speechesPerFront) {
        val spf = speechesPerFront.coerceIn(1, 10)
        updateConfig { it.copy(narratorBridges = enabled, speechesPerFront = spf) }
        cmdQueue.add(AudioCommand.SetNarratorBridges(enabled, spf))
    }

    fun setAutoDelayMode(enabled: Boolean) {
        updateConfig { it.copy(autoDelayMode = enabled) }
        if (enabled) {
            cmdQueue.add(AudioCommand.SetGapRange(1.2f, 3.2f))
        } else {
            cmdQueue.add(AudioCommand.SetGapRange(currentConfig.gapMinS, currentConfig.gapMaxS))
        }
    }

    fun setGapMax(maxS: Float) {
        val mx = maxS.coerceIn(0.5f, 6.0f)
        val mn = (mx * 0.4f).coerceIn(0.3f, mx)
        updateConfig { it.copy(autoDelayMode = false, gapMinS = mn, gapMaxS = mx) }
        cmdQueue.add(AudioCommand.SetGapRange(mn, mx))
    }

    fun resetAllSettings() {
        val defaults = VoicesConfig().copy(customPackUri = currentConfig.customPackUri).sanitized()
        currentConfig = defaults
        ConfigStore.save(this, defaults)
        liveSpeechVol = defaults.speechVol
        liveBedVol = defaults.bedVol
        liveBedEnabled = defaults.bedEnabled
        pausedByTransientFocusLoss = false
        abandonAudioFocus()
        mediaSession.isActive = defaults.mediaPlayerMode
        cmdQueue.add(AudioCommand.SetFilter(DirectorFilter()))
        cmdQueue.add(AudioCommand.SetNarratorBridges(defaults.narratorBridges, defaults.speechesPerFront))
        cmdQueue.add(AudioCommand.SetGapRange(defaults.gapMinS, defaults.gapMaxS))
        cmdQueue.add(AudioCommand.SwapBedReady(null, null))
        cmdQueue.add(AudioCommand.SetLogLimit(defaults.logAutoClear, defaults.logMaxLines))
        _hudState.value = _hudState.value.copy(
            bedEnabled = false,
            bedAnalysis = null,
            bedError = null,
        )
        if (running.get()) {
            updateNotification(_hudState.value)
        }
    }

    fun setLogAutoScroll(enabled: Boolean) {
        updateConfig { it.copy(logAutoScroll = enabled) }
    }

    fun setLogLimit(autoClear: Boolean, maxLines: Int) {
        val ml = maxLines.coerceIn(10, 2000)
        updateConfig { it.copy(logAutoClear = autoClear, logMaxLines = ml) }
        cmdQueue.add(AudioCommand.SetLogLimit(autoClear, ml))
    }

    fun clearHistory() {
        cmdQueue.add(AudioCommand.ClearHistory)
        _hudState.value = _hudState.value.copy(
            history = emptyList(),
            historyVersion = _hudState.value.historyVersion + 1L,
        )
    }

    private fun updateConfig(transform: (VoicesConfig) -> VoicesConfig) {
        val updated = transform(currentConfig).sanitized()
        currentConfig = updated
        ConfigStore.save(this, updated)
    }

    private fun runAudioLoop(manifest: Manifest, pack: PackSource, seed: Long) {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
        val cfg = currentConfig
        val director = SpeechDirector(
            manifest,
            DirectorConfig(
                seed = seed,
                filter = DirectorFilter.fromConfig(cfg.frontFilter, cfg.factionFilter, cfg.selectedLanguages),
                gapMinS = if (cfg.autoDelayMode) 1.2f else cfg.gapMinS,
                gapMaxS = if (cfg.autoDelayMode) 3.2f else cfg.gapMaxS,
                narratorBridges = cfg.narratorBridges,
                speechesPerFront = cfg.speechesPerFront,
            ),
        )

        val mix = MixEngine(null, liveSpeechVol, liveBedVol, liveBedEnabled)
        if (!cfg.selectedBed.isNullOrBlank()) {
            submitAsyncBedLoad(cfg.selectedBed)
        }

        val minBuf = AudioTrack.getMinBufferSize(
            INTERNAL_SR,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_FLOAT,
        ).coerceAtLeast(INTERNAL_SR / 2)
        val targetBufBytes = maxOf(minBuf * 4, (INTERNAL_SR * 8 * 400) / 1000)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(INTERNAL_SR)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .build()
            )
            .setBufferSizeInBytes(targetBufBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_NONE)
            .build()

        track.play()

        var pendingDecode: Future<DecodedSpeech>? = null

        fun schedulePrefetch() {
            if (pendingDecode != null || !running.get()) return
            val ev = director.nextSpeech()
            pendingDecode = runCatching {
                decodeExecutor.submit(Callable {
                    val stereo = runCatching { decodeClipStereo48k(this, pack, ev.speech.clipPath) }
                        .getOrElse { err ->
                            Log.e("WarVoices", "Decode failed for ${ev.speech.clipPath}: ${err.message}", err)
                            FloatArray(INTERNAL_SR)
                        }
                    DecodedSpeech(ev, stereo)
                })
            }.getOrNull()
        }

        fun invalidatePrefetch() {
            pendingDecode?.cancel(true)
            pendingDecode = null
        }

        val historyDeque = ArrayDeque<SubtitleLogLine>()
        var historyVersion = _hudState.value.historyVersion
        var logAutoClear = cfg.logAutoClear
        var logMaxLines = cfg.logMaxLines
        var elapsedS = 0.0
        var activeFaction = ""
        var activeIsNarration = false
        var activeCues: List<SubtitleCue> = emptyList()
        var nextCueIdx = 0
        val blockFrames = 1024
        val block = FloatArray(blockFrames * 2)
        val outPair = FloatArray(2)
        var lastUiMs = 0L
        var wasPaused = false

        _hudState.value = _hudState.value.copy(
            isRunning = true,
            paused = false,
            seed = seed,
            bedEnabled = liveBedEnabled,
            bedError = null,
            factions = manifest.factions,
            languages = manifest.languages,
        )

        schedulePrefetch()

        try {
            while (running.get()) {
                while (true) {
                    val cmd = cmdQueue.poll() ?: break
                    when (cmd) {
                        AudioCommand.SkipSpeech -> mix.skipCurrentSpeech()
                        AudioCommand.NextFront -> {
                            director.triggerNextFront()
                            invalidatePrefetch()
                            mix.skipCurrentSpeech()
                            schedulePrefetch()
                        }
                        is AudioCommand.SetFilter -> {
                            director.setFilter(cmd.filter)
                            invalidatePrefetch()
                            schedulePrefetch()
                            _hudState.value = _hudState.value.copy(matchingPoolSize = director.matchingIndices().size)
                        }
                        is AudioCommand.SetNarratorBridges -> {
                            director.setNarratorBridges(cmd.enabled, cmd.speechesPerFront)
                            invalidatePrefetch()
                            schedulePrefetch()
                        }
                        is AudioCommand.SetGapRange -> director.setGapRange(cmd.minS, cmd.maxS)
                        is AudioCommand.SwapBedReady -> {
                            mix.swapBed(cmd.bed)
                            _hudState.value = _hudState.value.copy(bedError = cmd.error)
                        }
                        is AudioCommand.SetLogLimit -> {
                            logAutoClear = cmd.autoClear
                            logMaxLines = cmd.maxLines
                            while (logAutoClear && historyDeque.size > logMaxLines) historyDeque.removeFirst()
                        }
                        AudioCommand.ClearHistory -> {
                            historyDeque.clear()
                            historyVersion++
                        }
                    }
                }

                mix.speechVol = liveSpeechVol
                mix.bedVol = liveBedVol
                mix.bedEnabled = liveBedEnabled

                val isPausedNow = paused.get()
                if (isPausedNow) {
                    if (!wasPaused) {
                        runCatching { track.pause() }
                        wasPaused = true
                    }
                    Thread.sleep(25)
                    continue
                } else if (wasPaused) {
                    runCatching { track.play() }
                    wasPaused = false
                }

                if (mix.isSpeechFinished()) {
                    if (pendingDecode == null) {
                        schedulePrefetch()
                    }
                    val future = pendingDecode
                    if (future != null && future.isDone) {
                        pendingDecode = null
                        val decoded = runCatching { future.get() }.getOrNull()
                        if (decoded != null) {
                            val ev = decoded.event
                            val sp = ev.speech
                            val stereo = decoded.stereo
                            Log.i(
                                "WarVoices",
                                "Playing [${sp.role.displayName}] ${sp.id} (${stereo.size / 2 / INTERNAL_SR}s, ${sp.front.badgeLabel}, ${sp.language}) underruns=${track.underrunCount}",
                            )
                            mix.loadSpeechBuffer(stereo, ev.postGapMs)
                            activeFaction = sp.faction
                            activeIsNarration = sp.isNarration()
                            activeCues = sp.cues
                            nextCueIdx = 0

                            val hdrLine = SubtitleLogLine(
                                timestampS = elapsedS,
                                faction = when {
                                    sp.isNarration() -> "NARRATOR"
                                    sp.isVictory() -> "VICTORY — ${sp.faction.uppercase()}"
                                    else -> sp.faction
                                },
                                originalText = null,
                                text = "— ${sp.operation} | ${sp.map} (${sp.language}, ${sp.role.displayName}) —",
                                isHeader = true,
                                isNarration = sp.isNarration(),
                            )
                            appendHistory(historyDeque, hdrLine, logAutoClear, logMaxLines)
                            historyVersion++

                            val snap = _hudState.value.copy(
                                currentTitle = sp.title,
                                currentOperation = sp.operation,
                                currentMap = sp.map,
                                currentFaction = sp.faction,
                                currentLanguage = sp.language,
                                currentFront = sp.front,
                                currentRole = sp.role,
                                clipElapsedS = 0.0,
                                clipDurationS = stereo.size / 2.0 / INTERNAL_SR,
                                inPauseGap = false,
                                matchingPoolSize = ev.matchingPoolSize,
                                usedFallbackPool = ev.usedFallbackPool,
                                historyVersion = historyVersion,
                                history = historyDeque.toList(),
                            )
                            _hudState.value = snap
                            updateMediaSession(snap)
                            updateNotification(snap)
                            schedulePrefetch()
                        }
                    }
                }

                val clipElapsed = mix.speechPosFrames().toDouble() / INTERNAL_SR
                var addedCue = false
                while (nextCueIdx < activeCues.size && activeCues[nextCueIdx].startS <= clipElapsed) {
                    val cue = activeCues[nextCueIdx++]
                    if (cue.text.isBlank() && cue.originalText.isNullOrBlank()) continue
                    appendHistory(
                        historyDeque,
                        SubtitleLogLine(
                            timestampS = elapsedS,
                            faction = activeFaction,
                            originalText = cue.originalText,
                            text = cue.text,
                            isHeader = false,
                            isNarration = activeIsNarration,
                        ),
                        logAutoClear,
                        logMaxLines,
                    )
                    historyVersion++
                    addedCue = true
                }

                for (i in 0 until blockFrames) {
                    mix.nextFrame48k(outPair)
                    block[i * 2] = outPair[0]
                    block[i * 2 + 1] = outPair[1]
                }
                track.write(block, 0, block.size, AudioTrack.WRITE_BLOCKING)
                elapsedS += blockFrames.toDouble() / INTERNAL_SR

                val now = System.currentTimeMillis()
                if (addedCue || now - lastUiMs >= 65L) {
                    lastUiMs = now
                    val tel = mix.limiter.takeTelemetry()
                    _hudState.value = _hudState.value.copy(
                        elapsedS = elapsedS,
                        clipElapsedS = mix.speechPosFrames().toDouble() / INTERNAL_SR,
                        clipDurationS = mix.speechLenFrames().toDouble() / INTERNAL_SR,
                        inPauseGap = mix.inPauseGap(),
                        peakLDbfs = tel.peakLDbfs,
                        peakRDbfs = tel.peakRDbfs,
                        limiterGrDb = tel.grDb,
                        limiterActive = tel.limiting,
                        bedEnabled = liveBedEnabled,
                        historyVersion = historyVersion,
                        history = if (addedCue) historyDeque.toList() else _hudState.value.history,
                    )
                }
            }
        } catch (_: InterruptedException) {
            // graceful shutdown
        } finally {
            pendingDecode?.cancel(true)
            Log.i("WarVoices", "Audio loop stopped. totalUnderruns=${runCatching { track.underrunCount }.getOrDefault(-1)}")
            runCatching { track.stop() }
            runCatching { track.release() }
            mix.close()
        }
    }

    private fun appendHistory(
        deque: ArrayDeque<SubtitleLogLine>,
        line: SubtitleLogLine,
        autoClear: Boolean,
        maxLines: Int,
    ) {
        deque.addLast(line)
        val cap = if (autoClear) maxLines else 5000
        while (deque.size > cap) deque.removeFirst()
    }

    private fun createNotificationChannel() {
        val mgr = getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(
            CHANNEL_ID,
            "War Voices Playback",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Controls for continuous pre-battle speech playback"
            setShowBadge(false)
        }
        mgr.createNotificationChannel(ch)
    }

    private fun servicePendingIntent(action: String, code: Int): PendingIntent {
        val intent = Intent(this, VoicesAudioService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildNotification(title: String, subtitle: String, isPaused: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val playPauseIcon = if (isPaused) R.drawable.ic_media_play else R.drawable.ic_media_pause
        val bedIcon = if (liveBedEnabled) R.drawable.ic_media_bed_on else R.drawable.ic_media_bed_off

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_voices)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openIntent)
            .setOngoing(!isPaused)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(playPauseIcon, if (isPaused) "Resume" else "Pause", servicePendingIntent(ACTION_PLAY_PAUSE, 1))
            .addAction(R.drawable.ic_media_skip, "Next", servicePendingIntent(ACTION_SKIP, 2))
            .addAction(R.drawable.ic_media_front, "Next Front", servicePendingIntent(ACTION_NEXT_FRONT, 3))
            .addAction(bedIcon, "Bed", servicePendingIntent(ACTION_TOGGLE_BED, 4))
            .addAction(R.drawable.ic_media_stop, "Stop", servicePendingIntent(ACTION_STOP, 5))

        if (currentConfig.mediaPlayerMode) {
            builder.setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        }
        return builder.build()
    }

    private fun updateNotification(st: HudState) {
        if (!running.get()) return
        controlHandler.post {
            if (!running.get()) return@post
            val title = when (st.currentRole) {
                SpeechRole.NARRATION -> "NARRATOR · ${st.currentFront.displayName}"
                SpeechRole.VICTORY -> "VICTORY · ${st.currentFaction} · ${st.currentMap}"
                else -> "${st.currentFaction} · ${st.currentMap}"
            }
            val subtitle = "${st.currentOperation} (${st.currentLanguage})"
            val mgr = getSystemService(NotificationManager::class.java)
            mgr.notify(NOTIF_ID, buildNotification(title, subtitle, st.paused))
        }
    }

    private fun updateMediaSession(st: HudState) {
        controlHandler.post {
            val state = if (st.paused) PlaybackStateCompat.STATE_PAUSED else PlaybackStateCompat.STATE_PLAYING
            mediaSession.setPlaybackState(
                PlaybackStateCompat.Builder()
                    .setActions(
                        PlaybackStateCompat.ACTION_PLAY or
                            PlaybackStateCompat.ACTION_PAUSE or
                            PlaybackStateCompat.ACTION_PLAY_PAUSE or
                            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                            PlaybackStateCompat.ACTION_STOP
                    )
                    .setState(state, (st.clipElapsedS * 1000).toLong(), 1.0f)
                    .build()
            )
            mediaSession.setMetadata(
                MediaMetadataCompat.Builder()
                    .putString(MediaMetadataCompat.METADATA_KEY_TITLE, st.currentTitle)
                    .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, st.currentFaction)
                    .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, st.currentFront.displayName)
                    .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, (st.clipDurationS * 1000).toLong())
                    .build()
            )
        }
    }

    private fun requestAudioFocus() {
        abandonAudioFocus()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener { change ->
                if (!currentConfig.mediaPlayerMode) return@setOnAudioFocusChangeListener
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS -> {
                        pausedByTransientFocusLoss = false
                        paused.set(true)
                        _hudState.value = _hudState.value.copy(paused = true)
                        updateNotification(_hudState.value)
                    }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        if (!paused.get()) {
                            pausedByTransientFocusLoss = true
                            paused.set(true)
                            _hudState.value = _hudState.value.copy(paused = true)
                            updateNotification(_hudState.value)
                        }
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        if (pausedByTransientFocusLoss) {
                            pausedByTransientFocusLoss = false
                            paused.set(false)
                            _hudState.value = _hudState.value.copy(paused = false)
                            updateNotification(_hudState.value)
                        }
                    }
                }
            }
            .build()
        focusRequest = req
        audioManager.requestAudioFocus(req)
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WarVoices::PlaybackLock").apply {
            setReferenceCounted(false)
            acquire(12 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        runCatching { wakeLock?.release() }
        wakeLock = null
    }
}
