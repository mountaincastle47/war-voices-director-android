package com.warvoices.director

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.warvoices.director.audio.BedItem
import com.warvoices.director.audio.ConfigStore
import com.warvoices.director.audio.ExportRequest
import com.warvoices.director.audio.ExportSummary
import com.warvoices.director.audio.HudState
import com.warvoices.director.audio.VoicesAudioService
import com.warvoices.director.audio.runOfflineExport
import com.warvoices.director.audio.scanBundledBeds
import com.warvoices.director.engine.DirectorConfig
import com.warvoices.director.engine.DirectorFilter
import com.warvoices.director.engine.VoicesConfig
import com.warvoices.director.ui.WarVoicesAppScreen
import com.warvoices.director.ui.WarVoicesTheme
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private var audioService by mutableStateOf<VoicesAudioService?>(null)
    private var bound = false

    private var configState by mutableStateOf(VoicesConfig())
    private var bedsState by mutableStateOf<List<BedItem>>(emptyList())
    private var exportRunning by mutableStateOf(false)
    private var exportProgress by mutableFloatStateOf(0f)
    private var exportSummary by mutableStateOf<ExportSummary?>(null)
    private var exportError by mutableStateOf<String?>(null)
    private var exportCancel = AtomicBoolean(false)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val s = (service as VoicesAudioService.LocalBinder).service
            audioService = s
            bound = true
            if (!s.hudState.value.hasPack) {
                s.reloadPack()
            }
            configState = s.currentConfig
            bedsState = scanBundledBeds(this@MainActivity)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            audioService = null
            bound = false
        }
    }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    private val pickBedLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val src = uri.toString()
            audioService?.selectBed(src)
            syncConfig()
        }
    }

    private val pickPackFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val uriStr = uri.toString()
            val updated = configState.copy(customPackUri = uriStr).sanitized()
            ConfigStore.save(this, updated)
            configState = updated
            audioService?.reloadPack(uriStr)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configState = ConfigStore.load(this)
        bedsState = scanBundledBeds(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val intent = Intent(this, VoicesAudioService::class.java)
        bindService(intent, connection, Context.BIND_AUTO_CREATE)

        setContent {
            WarVoicesTheme {
                val svc = audioService
                val hud = if (svc != null) {
                    svc.hudState.collectAsState().value
                } else {
                    HudState()
                }
                WarVoicesAppScreen(
                    hud = hud,
                    config = configState,
                    beds = bedsState,
                    exportRunning = exportRunning,
                    exportProgress = exportProgress,
                    exportSummary = exportSummary,
                    exportError = exportError,
                    onPlayPause = { audioService?.togglePause() },
                    onSkipSpeech = { audioService?.skipSpeech() },
                    onNextFront = { audioService?.nextFront() },
                    onStop = { audioService?.stopEngine() },
                    onSelectFront = { f ->
                        audioService?.setFilters(f, configState.factionFilter, configState.selectedLanguages)
                        syncConfig()
                    },
                    onSelectFaction = { fac ->
                        audioService?.setFilters(configState.frontFilter, fac, configState.selectedLanguages)
                        syncConfig()
                    },
                    onToggleLanguage = { lang ->
                        val next = if (lang == null) {
                            emptyList()
                        } else if (configState.selectedLanguages.any { it.equals(lang, ignoreCase = true) }) {
                            configState.selectedLanguages.filterNot { it.equals(lang, ignoreCase = true) }
                        } else {
                            (configState.selectedLanguages + lang).sortedBy { it.lowercase() }
                        }
                        audioService?.setFilters(configState.frontFilter, configState.factionFilter, next)
                        syncConfig()
                    },
                    onToggleNarratorBridges = { nb ->
                        audioService?.setNarratorBridges(nb)
                        syncConfig()
                    },
                    onSpeechVolChange = { v ->
                        audioService?.updateSpeechVol(v)
                        syncConfig()
                    },
                    onBedVolChange = { v ->
                        audioService?.updateBedVol(v)
                        syncConfig()
                    },
                    onToggleAutoDelay = { enabled ->
                        audioService?.setAutoDelayMode(enabled)
                        syncConfig()
                    },
                    onGapMaxChange = { g ->
                        audioService?.setGapMax(g)
                        syncConfig()
                    },
                    onToggleRatioLock = {
                        audioService?.toggleRatioLock()
                        syncConfig()
                    },
                    onResetVolumes = {
                        audioService?.resetOptimalVolumes()
                        syncConfig()
                    },
                    onResetAllSettings = {
                        audioService?.resetAllSettings()
                        syncConfig()
                    },
                    onToggleBed = {
                        audioService?.toggleBed()
                        syncConfig()
                    },
                    onSelectBed = { src ->
                        audioService?.selectBed(src)
                        syncConfig()
                    },
                    onBrowseBed = {
                        pickBedLauncher.launch(arrayOf("audio/*"))
                    },
                    onAnalyzeBed = {
                        audioService?.analyzeSelectedBed(apply = true)
                        syncConfig()
                    },
                    onSetMediaPlayerMode = { enabled ->
                        audioService?.setMediaPlayerMode(enabled)
                        syncConfig()
                    },
                    onToggleAutoScroll = { asc ->
                        audioService?.setLogAutoScroll(asc)
                        syncConfig()
                    },
                    onToggleAutoClear = { ac ->
                        audioService?.setLogLimit(ac, configState.logMaxLines)
                        syncConfig()
                    },
                    onSetLogMaxLines = { cap ->
                        audioService?.setLogLimit(configState.logAutoClear, cap)
                        syncConfig()
                    },
                    onClearHistory = { audioService?.clearHistory() },
                    onImportPackFolder = {
                        pickPackFolderLauncher.launch(null)
                    },
                    onStartExport = { mins, seedText, front, faction, languages, narr, incBed ->
                        startExport(mins, seedText, front, faction, languages, narr, incBed)
                    },
                    onCancelExport = {
                        exportCancel.set(true)
                    },
                )
            }
        }
    }

    override fun onDestroy() {
        if (bound) {
            unbindService(connection)
            bound = false
        }
        super.onDestroy()
    }

    private fun syncConfig() {
        audioService?.let { configState = it.currentConfig }
    }

    private fun startExport(
        minutes: Double,
        seedText: String,
        front: String,
        faction: String,
        languages: List<String>,
        narratorBridges: Boolean,
        includeBed: Boolean,
    ) {
        val svc = audioService ?: return
        val mf = svc.currentManifest ?: run {
            exportError = "No speech pack loaded."
            return
        }
        val pack = svc.currentPack ?: return
        val seed = seedText.trim().toLongOrNull() ?: Random.nextLong()
        exportCancel = AtomicBoolean(false)
        exportRunning = true
        exportProgress = 0f
        exportSummary = null
        exportError = null

        val req = ExportRequest(
            minutes = minutes,
            seed = seed,
            directorCfg = DirectorConfig(
                seed = seed,
                filter = DirectorFilter.fromConfig(front, faction, languages),
                gapMinS = configState.gapMinS,
                gapMaxS = configState.gapMaxS,
                narratorBridges = narratorBridges,
                speechesPerFront = configState.speechesPerFront,
            ),
            bedSource = if (includeBed) configState.selectedBed else null,
            speechVol = configState.speechVol,
            bedVol = configState.bedVol,
            fileBaseName = "voices_${minutes.toInt()}m_seed${seed and 0xFFFF}",
        )

        Thread({
            try {
                val res = runOfflineExport(this, pack, mf, req, exportCancel) { p ->
                    runOnUiThread { exportProgress = p }
                }
                runOnUiThread {
                    exportRunning = false
                    exportSummary = res
                }
            } catch (e: Exception) {
                runOnUiThread {
                    exportRunning = false
                    exportError = e.message ?: "Export failed"
                }
            }
        }, "war-voices-export").start()
    }
}
