package com.warvoices.director.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.warvoices.director.audio.BedItem
import com.warvoices.director.audio.ExportSummary
import com.warvoices.director.audio.HudState
import com.warvoices.director.audio.SubtitleLogLine
import com.warvoices.director.engine.Front
import com.warvoices.director.engine.SpeechRole
import com.warvoices.director.engine.VoicesConfig
import kotlin.math.roundToInt

enum class AppTab { LIVE, EXPORT }

@Composable
fun WarVoicesAppScreen(
    hud: HudState,
    config: VoicesConfig,
    beds: List<BedItem>,
    exportRunning: Boolean,
    exportProgress: Float,
    exportSummary: ExportSummary?,
    exportError: String?,
    onPlayPause: () -> Unit,
    onSkipSpeech: () -> Unit,
    onNextFront: () -> Unit,
    onStop: () -> Unit,
    onSelectFront: (String) -> Unit,
    onSelectFaction: (String) -> Unit,
    onToggleLanguage: (String?) -> Unit,
    onToggleNarratorBridges: (Boolean) -> Unit,
    onSpeechVolChange: (Float) -> Unit,
    onBedVolChange: (Float) -> Unit,
    onToggleAutoDelay: (Boolean) -> Unit,
    onGapMaxChange: (Float) -> Unit,
    onToggleRatioLock: () -> Unit,
    onResetVolumes: () -> Unit,
    onResetAllSettings: () -> Unit,
    onToggleBed: () -> Unit,
    onSelectBed: (String?) -> Unit,
    onBrowseBed: () -> Unit,
    onAnalyzeBed: () -> Unit,
    onSetMediaPlayerMode: (Boolean) -> Unit,
    onToggleAutoScroll: (Boolean) -> Unit,
    onToggleAutoClear: (Boolean) -> Unit,
    onSetLogMaxLines: (Int) -> Unit,
    onClearHistory: () -> Unit,
    onImportPackFolder: () -> Unit,
    onStartExport: (minutes: Double, seedText: String, front: String, faction: String, languages: List<String>, narratorBridges: Boolean, includeBed: Boolean) -> Unit,
    onCancelExport: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(AppTab.LIVE) }

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            NavigationBar(containerColor = CardDark) {
                NavigationBarItem(
                    selected = activeTab == AppTab.LIVE,
                    onClick = { activeTab = AppTab.LIVE },
                    icon = { Text("🎙", fontSize = 16.sp) },
                    label = { Text("Live Player") },
                )
                NavigationBarItem(
                    selected = activeTab == AppTab.EXPORT,
                    onClick = { activeTab = AppTab.EXPORT },
                    icon = { Text("💾", fontSize = 16.sp) },
                    label = { Text("Export") },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            HeaderCard(hud = hud)
            Spacer(modifier = Modifier.height(8.dp))

            if (activeTab == AppTab.LIVE) {
                LiveTab(
                    hud = hud,
                    config = config,
                    beds = beds,
                    onPlayPause = onPlayPause,
                    onSkipSpeech = onSkipSpeech,
                    onNextFront = onNextFront,
                    onStop = onStop,
                    onSelectFront = onSelectFront,
                    onSelectFaction = onSelectFaction,
                    onToggleLanguage = onToggleLanguage,
                    onToggleNarratorBridges = onToggleNarratorBridges,
                    onSpeechVolChange = onSpeechVolChange,
                    onBedVolChange = onBedVolChange,
                    onToggleAutoDelay = onToggleAutoDelay,
                    onGapMaxChange = onGapMaxChange,
                    onToggleRatioLock = onToggleRatioLock,
                    onResetVolumes = onResetVolumes,
                    onResetAllSettings = onResetAllSettings,
                    onToggleBed = onToggleBed,
                    onSelectBed = onSelectBed,
                    onBrowseBed = onBrowseBed,
                    onAnalyzeBed = onAnalyzeBed,
                    onSetMediaPlayerMode = onSetMediaPlayerMode,
                    onToggleAutoScroll = onToggleAutoScroll,
                    onToggleAutoClear = onToggleAutoClear,
                    onSetLogMaxLines = onSetLogMaxLines,
                    onClearHistory = onClearHistory,
                    onImportPackFolder = onImportPackFolder,
                )
            } else {
                ExportTab(
                    hud = hud,
                    config = config,
                    exportRunning = exportRunning,
                    exportProgress = exportProgress,
                    exportSummary = exportSummary,
                    exportError = exportError,
                    onStartExport = onStartExport,
                    onCancelExport = onCancelExport,
                )
            }
        }
    }
}

@Composable
private fun HeaderCard(hud: HudState) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardDark),
        border = BorderStroke(1.dp, BorderDark),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "VOICES OF WAR",
                    color = BrassGold,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val badgeColor = when (hud.currentFront) {
                        Front.WESTERN -> Color(0xFF544830)
                        Front.ITALIAN -> Color(0xFF386044)
                        Front.EASTERN -> Color(0xFF4C526C)
                        Front.MIDDLE_EAST -> Color(0xFF8A5C2A)
                        Front.AIR_ASSAULT -> Color(0xFF3E607E)
                        Front.OTHER -> Color(0xFF4A4A4A)
                    }
                    Surface(
                        color = badgeColor,
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = hud.currentFront.badgeLabel,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${fmtHhMmSs(hud.elapsedS)} · ${hud.matchingPoolSize} clips",
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    color = if (hud.limiterActive) DangerRed else CardElevated,
                    shape = RoundedCornerShape(4.dp),
                ) {
                    Text(
                        text = if (hud.limiterActive) "LIM -${String.format("%.1f", hud.limiterGrDb)}dB" else "LIM -1.5 OK",
                        color = if (hud.limiterActive) Color.White else TextMuted,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                VuBar("L", hud.peakLDbfs)
                Spacer(modifier = Modifier.height(2.dp))
                VuBar("R", hud.peakRDbfs)
            }
        }
    }
}

@Composable
private fun VuBar(label: String, dbfs: Float) {
    val norm = ((dbfs + 60f) / 60f).coerceIn(0f, 1f)
    val fillCol = when {
        dbfs > -3f -> DangerRed
        dbfs > -12f -> BrassGold
        else -> OkGreen
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = TextMuted)
        Spacer(modifier = Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .width(68.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF0E0D0C)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(norm)
                    .height(6.dp)
                    .background(fillCol),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LiveTab(
    hud: HudState,
    config: VoicesConfig,
    beds: List<BedItem>,
    onPlayPause: () -> Unit,
    onSkipSpeech: () -> Unit,
    onNextFront: () -> Unit,
    onStop: () -> Unit,
    onSelectFront: (String) -> Unit,
    onSelectFaction: (String) -> Unit,
    onToggleLanguage: (String?) -> Unit,
    onToggleNarratorBridges: (Boolean) -> Unit,
    onSpeechVolChange: (Float) -> Unit,
    onBedVolChange: (Float) -> Unit,
    onToggleAutoDelay: (Boolean) -> Unit,
    onGapMaxChange: (Float) -> Unit,
    onToggleRatioLock: () -> Unit,
    onResetVolumes: () -> Unit,
    onResetAllSettings: () -> Unit,
    onToggleBed: () -> Unit,
    onSelectBed: (String?) -> Unit,
    onBrowseBed: () -> Unit,
    onAnalyzeBed: () -> Unit,
    onSetMediaPlayerMode: (Boolean) -> Unit,
    onToggleAutoScroll: (Boolean) -> Unit,
    onToggleAutoClear: (Boolean) -> Unit,
    onSetLogMaxLines: (Int) -> Unit,
    onClearHistory: () -> Unit,
    onImportPackFolder: () -> Unit,
) {
    val scroll = rememberScrollState()
    var showMixControls by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Pack missing banner (Public copyright-safe edition)
        if (!hud.hasPack) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2B1C16)),
                border = BorderStroke(1.dp, BrassGold),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "NO SPEECH PACK LOADED",
                        color = BrassGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = hud.packError
                            ?: "Import a folder containing manifest.json and clips/*.opus (or .flac/.ogg/.mp3) to start playback.",
                        color = TextPrimary,
                        fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onImportPackFolder,
                        colors = ButtonDefaults.buttonColors(containerColor = BrassDim),
                    ) {
                        Text("Import Speech Pack Folder…", color = Color.White)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Now Playing Card
        val nowPlayingAccent = when (hud.currentRole) {
            SpeechRole.NARRATION -> NarratorGold
            SpeechRole.VICTORY -> Color(0xFFF5D26E)
            else -> BorderDark
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            border = BorderStroke(1.dp, nowPlayingAccent),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                val statusLabel = when {
                    !hud.isRunning -> "READY"
                    hud.paused -> "PAUSED"
                    hud.inPauseGap -> "BETWEEN SPEECHES"
                    hud.currentRole == SpeechRole.NARRATION -> "NARRATOR"
                    hud.currentRole == SpeechRole.VICTORY -> "VICTORY"
                    else -> "NOW PLAYING"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = statusLabel,
                        color = when (hud.currentRole) {
                            SpeechRole.NARRATION -> NarratorGold
                            SpeechRole.VICTORY -> Color(0xFFF5D26E)
                            else -> BrassGold
                        },
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hud.currentOperation.isNotBlank()) "${hud.currentOperation} — ${hud.currentMap}" else hud.currentTitle,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (hud.currentFaction.isNotBlank()) {
                    Text(
                        text = "${hud.currentFaction} (${hud.currentLanguage}) · ${hud.currentFront.displayName} · ${hud.currentRole.displayName}",
                        color = TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                val frac = if (hud.clipDurationS > 0.0) {
                    (hud.clipElapsedS / hud.clipDurationS).toFloat().coerceIn(0f, 1f)
                } else 0f
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (hud.currentRole == SpeechRole.NARRATION) NarratorGold else BrassGold,
                    trackColor = CardElevated,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(fmtMmSs(hud.clipElapsedS), fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = TextMuted)
                    Text(fmtMmSs(hud.clipDurationS), fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = TextMuted)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Transport Buttons
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val playLabel = when {
                !hud.isRunning -> "▶ Start"
                hud.paused -> "▶ Resume"
                else -> "⏸ Pause"
            }
            Button(
                onClick = onPlayPause,
                enabled = hud.hasPack,
                colors = ButtonDefaults.buttonColors(containerColor = BrassDim),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            ) { Text(playLabel, color = Color.White, fontSize = 12.sp, maxLines = 1) }

            OutlinedButton(
                onClick = onSkipSpeech,
                enabled = hud.isRunning,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            ) { Text("⏭ Speech", fontSize = 12.sp, maxLines = 1) }

            OutlinedButton(
                onClick = onNextFront,
                enabled = hud.hasPack,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            ) { Text("🗺 Front", fontSize = 12.sp, maxLines = 1) }

            OutlinedButton(
                onClick = onStop,
                enabled = hud.isRunning,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) { Text("■", fontSize = 12.sp) }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Playback Mode Toggle: Mix (With Apps) vs Media Player
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = { onSetMediaPlayerMode(false) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!config.mediaPlayerMode) BrassDim else CardElevated,
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("🔊 Mix (With Apps)", color = Color.White, fontSize = 11.sp, maxLines = 1)
            }
            Button(
                onClick = { onSetMediaPlayerMode(true) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (config.mediaPlayerMode) BrassDim else CardElevated,
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("🎵 Media Player", color = Color.White, fontSize = 11.sp, maxLines = 1)
            }
        }
        Text(
            text = if (config.mediaPlayerMode) {
                "Full notification & lock-screen player (pauses other media)"
            } else {
                "Plays alongside YouTube, Spotify & other apps"
            },
            color = TextMuted,
            fontSize = 10.sp,
            modifier = Modifier.padding(top = 2.dp),
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Compact Filters, Mix & Ambience Sheet Trigger
        val summaryLang = when (config.selectedLanguages.size) {
            0 -> "All langs"
            1 -> config.selectedLanguages[0]
            else -> "${config.selectedLanguages.size} langs"
        }
        val summaryDelay = if (config.autoDelayMode) "Auto Delay" else "${String.format("%.1f", config.gapMaxS)}s"
        val summaryBed = if (config.bedEnabled) "Bed ON" else "Bed OFF"
        OutlinedButton(
            onClick = { showMixControls = true },
            border = BorderStroke(1.dp, BorderDark),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "⚙ Filters, Mix & Ambience",
                    color = BrassGold,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$summaryLang · ${(config.speechVol * 100).roundToInt()}% · $summaryDelay · $summaryBed",
                    color = TextMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        if (showMixControls) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showMixControls = false },
                sheetState = sheetState,
                containerColor = CardDark,
                contentColor = TextPrimary,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scroll)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "FILTERS, MIX & AMBIENCE",
                            color = BrassGold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                        TextButton(onClick = { showMixControls = false }) {
                            Text("Done", color = BrassGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactDropdown(
                            label = "Front",
                            current = if (config.frontFilter.equals("all", true)) "All Fronts"
                            else Front.fromId(config.frontFilter)?.displayName ?: "All Fronts",
                            options = listOf("all" to "All Fronts") + Front.entries.map { it.id to it.displayName },
                            onSelected = onSelectFront,
                            modifier = Modifier.weight(1f),
                        )
                        CompactDropdown(
                            label = "Faction",
                            current = if (config.factionFilter.equals("all", true)) "All Factions" else config.factionFilter,
                            options = listOf("all" to "All Factions") + hud.factions.map { it to it },
                            onSelected = onSelectFaction,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = config.narratorBridges,
                            onCheckedChange = onToggleNarratorBridges,
                            colors = CheckboxDefaults.colors(checkedColor = BrassGold),
                        )
                        Text("Narrator Bridges", fontSize = 12.sp, color = TextPrimary)
                    }

                    Text("Languages", fontSize = 11.5.sp, color = TextMuted)
                    LanguageChipRow(
                        available = hud.languages,
                        selected = config.selectedLanguages,
                        onToggle = onToggleLanguage,
                    )

                    LabeledSlider(
                        label = "Speech Vol",
                        valueText = "${(config.speechVol * 100).roundToInt()}%",
                        value = config.speechVol,
                        range = 0f..1.5f,
                        onValueChange = onSpeechVolChange,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = config.autoDelayMode,
                            onCheckedChange = onToggleAutoDelay,
                            colors = CheckboxDefaults.colors(checkedColor = BrassGold),
                        )
                        Text(
                            text = if (config.autoDelayMode) "Auto Delay (Optimal 1.2–3.2 s)" else "Auto Delay (Manual Gap)",
                            fontSize = 12.sp,
                            color = TextPrimary,
                        )
                    }
                    LabeledSlider(
                        label = "Random Gap",
                        valueText = if (config.autoDelayMode) "1.2–3.2s" else "${String.format("%.1f", config.gapMinS)}–${String.format("%.1f", config.gapMaxS)}s",
                        value = if (config.autoDelayMode) 3.2f else config.gapMaxS,
                        range = 0.5f..6.0f,
                        enabled = !config.autoDelayMode,
                        onValueChange = onGapMaxChange,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onToggleRatioLock,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.volumeRatioLock) BrassDim else CardElevated,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                if (config.volumeRatioLock) "🔒 Ratio Locked (${(config.bedToSpeechRatio * 100).roundToInt()}%)"
                                else "🔓 Ratio Unlocked",
                                fontSize = 11.sp,
                                color = Color.White,
                            )
                        }
                        OutlinedButton(
                            onClick = onResetVolumes,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) { Text("↺ Reset", fontSize = 11.sp) }
                    }

                    // Ambience Bed Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Button(
                            onClick = onToggleBed,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.bedEnabled) BrassDim else Color(0xFF4C2826),
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) { Text(if (config.bedEnabled) "BED: ON" else "BED: OFF", fontSize = 11.sp, color = Color.White) }

                        val currentBedLabel = beds.firstOrNull { it.source == config.selectedBed }?.label
                            ?: if (config.selectedBed == null) "None" else "Custom Loop"
                        CompactDropdown(
                            label = "Loop",
                            current = currentBedLabel,
                            options = listOf("" to "None (Speech Only)") + beds.map { it.source to it.label },
                            onSelected = { picked -> onSelectBed(picked.ifBlank { null }) },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = onBrowseBed,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) { Text("Browse", fontSize = 11.sp) }
                    }

                    LabeledSlider(
                        label = "Bed Vol",
                        valueText = "${(config.bedVol * 100).roundToInt()}%",
                        value = config.bedVol,
                        range = 0f..1f,
                        onValueChange = onBedVolChange,
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onAnalyzeBed,
                            enabled = config.selectedBed != null && !hud.bedAnalyzing,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(if (hud.bedAnalyzing) "Analyzing…" else "⚡ Analyze Bed", fontSize = 11.sp)
                        }
                        hud.bedAnalysis?.let { a ->
                            Text(
                                text = "Opt ${(a.optimalBedVol * 100).roundToInt()}% (RMS ${String.format("%.1f", a.rmsDbfs)} dB)",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = TextMuted,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onResetAllSettings,
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("↺ Reset All Settings to Default", color = Color(0xFFFFB4AA), fontSize = 12.sp)
                    }
                }
            }
        }

        // Live Bilingual Subtitles Log
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF131210)),
            border = BorderStroke(1.dp, BorderDark),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "LIVE SUBTITLES (${hud.history.size})",
                        color = BrassGold,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                    )
                    TextButton(
                        onClick = onClearHistory,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text("Clear", fontSize = 11.sp, color = TextMuted)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    var linesMenu by remember { mutableStateOf(false) }
                    Checkbox(
                        checked = config.logAutoScroll,
                        onCheckedChange = onToggleAutoScroll,
                        colors = CheckboxDefaults.colors(checkedColor = BrassGold),
                        modifier = Modifier.size(30.dp),
                    )
                    Text("Auto-scroll", fontSize = 11.sp, color = TextPrimary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Checkbox(
                        checked = config.logAutoClear,
                        onCheckedChange = onToggleAutoClear,
                        colors = CheckboxDefaults.colors(checkedColor = BrassGold),
                        modifier = Modifier.size(30.dp),
                    )
                    Text("Auto-clear", fontSize = 11.sp, color = TextPrimary)
                    Box {
                        TextButton(
                            onClick = { linesMenu = true },
                            enabled = config.logAutoClear,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        ) {
                            Text(
                                "${config.logMaxLines}L ▾",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (config.logAutoClear) BrassGold else TextMuted,
                            )
                        }
                        DropdownMenu(expanded = linesMenu, onDismissRequest = { linesMenu = false }) {
                            listOf(50, 100, 150, 300, 500).forEach { cap ->
                                DropdownMenuItem(
                                    text = { Text("$cap lines", fontSize = 12.sp) },
                                    onClick = {
                                        linesMenu = false
                                        onSetLogMaxLines(cap)
                                    },
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                val listState = rememberLazyListState()
                LaunchedEffect(hud.historyVersion, config.logAutoScroll) {
                    if (config.logAutoScroll && hud.history.isNotEmpty()) {
                        listState.animateScrollToItem(hud.history.lastIndex)
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(hud.history) { line ->
                        SubtitleRow(line)
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtitleRow(line: SubtitleLogLine) {
    val ts = "[${fmtHhMmSs(line.timestampS)}]"
    if (line.isHeader) {
        Text(
            text = "$ts ${line.faction} ${line.text}",
            color = if (line.isNarration) NarratorGold else BrassGold,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
        )
    } else if (!line.originalText.isNullOrBlank() && line.originalText.trim() != line.text.trim()) {
        Column {
            Text(
                text = "$ts ${line.originalText}",
                color = Color(0xFFF5F1E8),
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
            )
            Text(
                text = "↳ ${line.text}",
                color = TranslationCream,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(start = 18.dp, top = 2.dp),
            )
        }
    } else {
        Text(
            text = "$ts ${line.text}",
            color = if (line.isNarration) Color(0xFFF4E4BE) else TextPrimary,
            fontSize = 14.5.sp,
            lineHeight = 20.sp,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportTab(
    hud: HudState,
    config: VoicesConfig,
    exportRunning: Boolean,
    exportProgress: Float,
    exportSummary: ExportSummary?,
    exportError: String?,
    onStartExport: (Double, String, String, String, List<String>, Boolean, Boolean) -> Unit,
    onCancelExport: () -> Unit,
) {
    var minutesText by remember { mutableStateOf("10") }
    var seedText by remember { mutableStateOf("2026") }
    var front by remember { mutableStateOf(config.frontFilter) }
    var faction by remember { mutableStateOf(config.factionFilter) }
    var exportLangs by remember { mutableStateOf(config.selectedLanguages) }
    var narratorBridges by remember { mutableStateOf(config.narratorBridges) }
    var includeBed by remember { mutableStateOf(config.bedEnabled && config.selectedBed != null) }

    Card(
        colors = CardDefaults.cardColors(containerColor = CardDark),
        border = BorderStroke(1.dp, BorderDark),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "OFFLINE SESSION EXPORTER",
                color = BrassGold,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
            Text(
                text = "Renders a deterministic stereo 48 kHz WAV into Music/VoicesOfWar/ with a synced bilingual transcript in Downloads/VoicesOfWar/.",
                color = TextMuted,
                fontSize = 12.sp,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it },
                    label = { Text("Minutes") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = seedText,
                    onValueChange = { seedText = it },
                    label = { Text("Seed") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactDropdown(
                    label = "Front",
                    current = if (front.equals("all", true)) "All Fronts"
                    else Front.fromId(front)?.displayName ?: "All Fronts",
                    options = listOf("all" to "All Fronts") + Front.entries.map { it.id to it.displayName },
                    onSelected = { front = it },
                    modifier = Modifier.weight(1f),
                )
                CompactDropdown(
                    label = "Faction",
                    current = if (faction.equals("all", true)) "All Factions" else faction,
                    options = listOf("all" to "All Factions") + hud.factions.map { it to it },
                    onSelected = { faction = it },
                    modifier = Modifier.weight(1f),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = narratorBridges, onCheckedChange = { narratorBridges = it })
                Text("Narrator Bridges", fontSize = 12.sp)
            }
            Text("Languages", fontSize = 11.5.sp, color = TextMuted)
            LanguageChipRow(
                available = hud.languages,
                selected = exportLangs,
                onToggle = { lang ->
                    exportLangs = if (lang == null) {
                        emptyList()
                    } else if (exportLangs.any { it.equals(lang, ignoreCase = true) }) {
                        exportLangs.filterNot { it.equals(lang, ignoreCase = true) }
                    } else {
                        (exportLangs + lang).sortedBy { it.lowercase() }
                    }
                },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = includeBed,
                    enabled = config.selectedBed != null,
                    onCheckedChange = { includeBed = it },
                )
                Text("Include Selected Ambience Bed", fontSize = 12.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val mins = minutesText.toDoubleOrNull()?.coerceIn(0.5, 180.0) ?: 10.0
                        onStartExport(mins, seedText, front, faction, exportLangs, narratorBridges, includeBed)
                    },
                    enabled = !exportRunning && hud.hasPack,
                    colors = ButtonDefaults.buttonColors(containerColor = BrassDim),
                ) { Text("Render Session", color = Color.White) }
                if (exportRunning) {
                    OutlinedButton(onClick = onCancelExport) { Text("Cancel") }
                }
            }

            if (exportRunning) {
                LinearProgressIndicator(
                    progress = { exportProgress },
                    modifier = Modifier.fillMaxWidth(),
                    color = BrassGold,
                )
                Text("${(exportProgress * 100).roundToInt()}%", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = TextMuted)
            }

            exportSummary?.let { rep ->
                Surface(color = CardElevated, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Export Complete", color = OkGreen, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        Text("Audio: ${rep.audioDisplayPath}", fontSize = 11.sp, color = TextPrimary)
                        Text("Transcript: ${rep.transcriptDisplayPath}", fontSize = 11.sp, color = TextPrimary)
                        Text(
                            "${String.format("%.1f", rep.durationS)}s · ${rep.speechesPlayed} clips · RMS ${String.format("%.1f", rep.rmsDbfs)} dBFS · Peak ${String.format("%.1f", rep.peakDbfs)} dBFS",
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = TextMuted,
                        )
                    }
                }
            }

            exportError?.let { err ->
                Text("Export error: $err", color = DangerRed, fontSize = 12.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageChipRow(
    available: List<String>,
    selected: List<String>,
    onToggle: (String?) -> Unit,
) {
    val langs = if (available.isNotEmpty()) {
        available
    } else {
        listOf("English", "French", "German", "Italian", "Russian", "Turkish")
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        FilterChip(
            selected = selected.isEmpty(),
            onClick = { onToggle(null) },
            label = { Text("All", fontSize = 11.5.sp) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = BrassDim,
                selectedLabelColor = Color.White,
            ),
        )
        langs.forEach { lang ->
            val active = selected.any { it.equals(lang, ignoreCase = true) }
            FilterChip(
                selected = active,
                onClick = { onToggle(lang) },
                label = { Text(lang, fontSize = 11.5.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BrassDim,
                    selectedLabelColor = Color.White,
                ),
            )
        }
    }
}

@Composable
private fun CompactDropdown(
    label: String,
    current: String,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "$label: $current",
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, title) ->
                DropdownMenuItem(
                    text = { Text(title, fontSize = 12.sp) },
                    onClick = {
                        expanded = false
                        onSelected(value)
                    },
                )
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 11.5.sp, color = if (enabled) TextMuted else TextMuted.copy(alpha = 0.5f), modifier = Modifier.width(72.dp))
        Text(
            valueText,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = if (enabled) TextPrimary else TextMuted,
            modifier = Modifier.width(56.dp),
        )
        Slider(
            value = local,
            onValueChange = {
                local = it
                onValueChange(it)
            },
            enabled = enabled,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = BrassGold, activeTrackColor = BrassGold),
            modifier = Modifier.weight(1f),
        )
    }
}

private fun fmtMmSs(s: Double): String {
    val total = s.toInt().coerceAtLeast(0)
    return String.format("%02d:%02d", total / 60, total % 60)
}

private fun fmtHhMmSs(s: Double): String {
    val total = s.toInt().coerceAtLeast(0)
    return String.format("%02d:%02d:%02d", total / 3600, (total % 3600) / 60, total % 60)
}
