package com.warvoices.director.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.warvoices.director.audio.BedItem
import com.warvoices.director.audio.ExportSummary
import com.warvoices.director.audio.HudState
import com.warvoices.director.audio.SubtitleLogLine
import com.warvoices.director.engine.Front
import com.warvoices.director.engine.SpeechRole
import com.warvoices.director.engine.VoicesConfig
import com.warvoices.director.engine.formatBedLabel
import kotlin.math.roundToInt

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
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TacColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        HeaderCard(
            hud = hud,
            config = config,
            onSetMediaPlayerMode = onSetMediaPlayerMode,
        )

        Spacer(Modifier.height(6.dp))

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = TacColors.CardBg,
            contentColor = TacColors.AccentGreen,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .border(1.dp, TacColors.CardBorder, RoundedCornerShape(6.dp)),
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("LIVE PLAYER", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("OFFLINE EXPORT", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
            )
        }

        Spacer(Modifier.height(6.dp))

        if (selectedTab == 0) {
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

@Composable
private fun TacticalCard(
    modifier: Modifier = Modifier,
    bgColor: Color = TacColors.CardBg,
    borderColor: Color = TacColors.CardBorder,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            content()
        }
    }
}

@Composable
private fun HeaderCard(
    hud: HudState,
    config: VoicesConfig,
    onSetMediaPlayerMode: (Boolean) -> Unit,
) {
    TacticalCard {
        // Row 1: App Title + Limiter LED
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "WAR VOICES DIRECTOR",
                color = TacColors.AccentGreen,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                letterSpacing = 0.8.sp,
                maxLines = 1,
            )
            val limBg = if (hud.limiterActive) Color(0xFFD74132) else Color(0xFF1E2C26)
            val limFg = if (hud.limiterActive) Color.White else Color(0xFF6E9680)
            val limTxt = if (hud.limiterActive) {
                "LIM -%.1f dB".format(hud.limiterGrDb)
            } else {
                "LIM -1.5 OK"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(limBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    limTxt,
                    color = limFg,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Row 2: Front badge + clock/clips on left, Stereo VU on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(frontBadgeColor(hud.currentFront))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = hud.currentFront.badgeLabel,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${fmtHhMmSs(hud.elapsedS)} · ${hud.matchingPoolSize} clips",
                    color = TacColors.MutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                )
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                VuMeterBar("L", hud.peakLDbfs)
                Spacer(Modifier.height(3.dp))
                VuMeterBar("R", hud.peakRDbfs)
            }
        }

        Spacer(Modifier.height(6.dp))

        // Row 3: Mix (With Apps) vs Media Player mode toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CompactActionBtn(
                text = "🔊 Mix (With Apps)",
                fill = if (!config.mediaPlayerMode) TacColors.ActiveFill else TacColors.NeutralBtn,
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp),
                onClick = { onSetMediaPlayerMode(false) },
            )
            CompactActionBtn(
                text = "🎵 Media Player",
                fill = if (config.mediaPlayerMode) TacColors.ActiveFill else TacColors.NeutralBtn,
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp),
                onClick = { onSetMediaPlayerMode(true) },
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (config.mediaPlayerMode) {
                "Full notification & lock-screen player (pauses other media)"
            } else {
                "Plays alongside YouTube, Spotify & other apps"
            },
            color = TacColors.MutedText,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VuMeterBar(label: String, dbfs: Float) {
    val norm = ((dbfs + 48f) / 48f).coerceIn(0f, 1f)
    val barColor = when {
        dbfs > -3f -> TacColors.MeterRed
        dbfs > -10f -> TacColors.MeterYellow
        else -> TacColors.MeterGreen
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TacColors.MutedText, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .width(74.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(TacColors.MeterBg),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(norm)
                    .background(barColor),
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = "%5.1f".format(dbfs.coerceAtLeast(-60f)),
            color = TacColors.MutedText,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    onToggleAutoScroll: (Boolean) -> Unit,
    onToggleAutoClear: (Boolean) -> Unit,
    onSetLogMaxLines: (Int) -> Unit,
    onClearHistory: () -> Unit,
    onImportPackFolder: () -> Unit,
) {
    val logListState = rememberLazyListState()
    LaunchedEffect(hud.historyVersion, config.logAutoScroll) {
        if (config.logAutoScroll && hud.history.isNotEmpty()) {
            logListState.animateScrollToItem(hud.history.lastIndex)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        // Pack missing warning banner
        if (!hud.hasPack) {
            item {
                TacticalCard(bgColor = Color(0xFF2E1818), borderColor = Color(0xFFB44848)) {
                    Text(
                        text = "NO SPEECH PACK LOADED",
                        color = TacColors.RedSoft,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = hud.packError
                            ?: "Public build excludes copyrighted audio. Import a local folder containing manifest.json and clips/.",
                        color = Color.White,
                        fontSize = 11.5.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    CompactActionBtn(
                        text = "Import Pack Folder",
                        fill = TacColors.ActiveFill,
                        onClick = onImportPackFolder,
                    )
                }
            }
        }

        // 1. Now Playing & Transport Card
        item {
            TacticalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val (badgeTxt, badgeColor) = when {
                        hud.currentRole == SpeechRole.NARRATION -> "NARRATOR BRIDGE" to TacColors.Amber
                        hud.currentRole == SpeechRole.VICTORY -> "VICTORY SPEECH" to TacColors.Gold
                        else -> "NOW PLAYING" to TacColors.AccentHeader
                    }
                    Text(
                        text = badgeTxt,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp,
                    )
                    if (hud.usedFallbackPool) {
                        Text(
                            text = "FALLBACK POOL",
                            color = TacColors.Amber,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = if (hud.currentOperation.isNotBlank()) {
                        "${hud.currentOperation}  ·  ${hud.currentMap}"
                    } else {
                        hud.currentTitle
                    },
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hud.currentFaction.isNotBlank()) {
                    Text(
                        text = "${hud.currentFaction}  ·  ${hud.currentLanguage}  ·  ${hud.currentRole.displayName}",
                        color = TacColors.MutedText,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(6.dp))

                val progress = if (hud.clipDurationS > 0.1) {
                    (hud.clipElapsedS / hud.clipDurationS).toFloat().coerceIn(0f, 1f)
                } else 0f
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = when {
                        hud.inPauseGap -> TacColors.MutedText
                        hud.currentRole == SpeechRole.NARRATION -> TacColors.Amber
                        else -> TacColors.AccentGreen
                    },
                    trackColor = TacColors.MeterBg,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (hud.inPauseGap) {
                        "Inter-speech pause gap..."
                    } else {
                        "${fmtMmSs(hud.clipElapsedS)} / ${fmtMmSs(hud.clipDurationS)}"
                    },
                    color = TacColors.MutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                )

                Spacer(Modifier.height(8.dp))

                // Transport buttons row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val playLabel = when {
                        !hud.isRunning -> "▶ Start"
                        hud.paused -> "▶ Resume"
                        else -> "⏸ Pause"
                    }
                    CompactActionBtn(
                        text = playLabel,
                        fill = if (!hud.isRunning || hud.paused) TacColors.BedOnFill else TacColors.NeutralBtn,
                        enabled = hud.hasPack,
                        modifier = Modifier.weight(1.08f),
                        onClick = onPlayPause,
                    )
                    CompactActionBtn(
                        text = "⏭ Speech",
                        enabled = hud.isRunning,
                        modifier = Modifier.weight(0.95f),
                        onClick = onSkipSpeech,
                    )
                    CompactActionBtn(
                        text = "🗺 Front",
                        enabled = hud.hasPack,
                        modifier = Modifier.weight(0.9f),
                        onClick = onNextFront,
                    )
                    CompactActionBtn(
                        text = "■ Stop",
                        fill = if (hud.isRunning) TacColors.BedOffFill else TacColors.NeutralBtn,
                        enabled = hud.isRunning,
                        modifier = Modifier.weight(0.85f),
                        onClick = onStop,
                    )
                }
            }
        }

        // 2. Live Subtitles Card (prominent, spacious, readable)
        item {
            TacticalCard(bgColor = TacColors.LogBg) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "LIVE SUBTITLES (${hud.history.size})",
                        color = TacColors.AccentHeader,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                    )
                    CompactActionBtn(
                        text = "Clear",
                        modifier = Modifier.height(28.dp),
                        onClick = onClearHistory,
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    var linesMenu by remember { mutableStateOf(false) }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onToggleAutoScroll(!config.logAutoScroll) },
                    ) {
                        Checkbox(
                            checked = config.logAutoScroll,
                            onCheckedChange = onToggleAutoScroll,
                            colors = CheckboxDefaults.colors(checkedColor = TacColors.AccentGreen),
                            modifier = Modifier.size(26.dp),
                        )
                        Text("Auto-scroll", fontSize = 11.sp, color = Color.White)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onToggleAutoClear(!config.logAutoClear) },
                    ) {
                        Checkbox(
                            checked = config.logAutoClear,
                            onCheckedChange = onToggleAutoClear,
                            colors = CheckboxDefaults.colors(checkedColor = TacColors.AccentGreen),
                            modifier = Modifier.size(26.dp),
                        )
                        Text("Auto-clear", fontSize = 11.sp, color = Color.White)
                    }
                    Box {
                        TextButton(
                            onClick = { linesMenu = true },
                            enabled = config.logAutoClear,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp),
                        ) {
                            Text(
                                "${config.logMaxLines}L ▾",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (config.logAutoClear) TacColors.AccentGreen else TacColors.DimText,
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

                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = TacColors.CardBorder)
                Spacer(Modifier.height(6.dp))

                LazyColumn(
                    state = logListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 10.dp),
                ) {
                    if (hud.history.isEmpty()) {
                        item {
                            Text(
                                text = "Press ▶ Start to begin continuous battle speeches & live bilingual subtitles.",
                                color = TacColors.DimText,
                                fontSize = 12.5.sp,
                                fontStyle = FontStyle.Italic,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    } else {
                        items(hud.history) { line ->
                            SubtitleRow(line)
                        }
                    }
                }
            }
        }

        // 3. Filters & Audio Mix Card
        item {
            TacticalCard {
                Text(
                    text = "FILTERS & AUDIO MIX",
                    color = TacColors.AccentHeader,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                )
                Spacer(Modifier.height(8.dp))

                // Front & Faction dropdowns
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CompactDropdown(
                        current = if (config.frontFilter.equals("all", true)) "All Fronts"
                        else Front.fromId(config.frontFilter)?.displayName ?: "All Fronts",
                        options = listOf("all" to "All Fronts") + Front.entries.map { it.id to it.displayName },
                        onSelected = onSelectFront,
                        modifier = Modifier.weight(1f),
                    )
                    CompactDropdown(
                        current = if (config.factionFilter.equals("all", true)) "All Factions" else config.factionFilter,
                        options = listOf("all" to "All Factions") + hud.factions.map { it to it },
                        onSelected = onSelectFaction,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(6.dp))

                // Narrator Bridges checkbox
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onToggleNarratorBridges(!config.narratorBridges) },
                ) {
                    Checkbox(
                        checked = config.narratorBridges,
                        onCheckedChange = onToggleNarratorBridges,
                        colors = CheckboxDefaults.colors(checkedColor = TacColors.AccentGreen),
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        text = "Narrator Bridges (between fronts)",
                        fontSize = 11.5.sp,
                        color = Color.White,
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Languages (multi-select)",
                    fontSize = 10.5.sp,
                    color = TacColors.MutedText,
                )
                Spacer(Modifier.height(4.dp))
                LanguageChipRow(
                    available = hud.languages,
                    selected = config.selectedLanguages,
                    onToggle = onToggleLanguage,
                )

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = TacColors.CardBorder)
                Spacer(Modifier.height(8.dp))

                // Aligned Speech Vol slider
                MixSliderRow(
                    label = "Speech:",
                    value = (config.speechVol * 100f).roundToInt().toDouble(),
                    range = 0.0..150.0,
                    decimals = 0,
                    suffix = "%",
                    enabled = true,
                    onValueChange = { pct -> onSpeechVolChange((pct / 100.0).toFloat()) },
                )

                Spacer(Modifier.height(6.dp))

                // Auto Delay + Random Gap row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onToggleAutoDelay(!config.autoDelayMode) },
                    ) {
                        Checkbox(
                            checked = config.autoDelayMode,
                            onCheckedChange = onToggleAutoDelay,
                            colors = CheckboxDefaults.colors(checkedColor = TacColors.AccentGreen),
                            modifier = Modifier.size(26.dp),
                        )
                        Text(
                            text = "Auto Delay (1.2–3.2 s optimal)",
                            fontSize = 11.5.sp,
                            color = Color.White,
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                MixSliderRow(
                    label = "Max Gap:",
                    value = if (config.autoDelayMode) 3.2 else config.gapMaxS.toDouble(),
                    range = 0.5..6.0,
                    decimals = 1,
                    suffix = " s",
                    enabled = !config.autoDelayMode,
                    onValueChange = { s -> onGapMaxChange(s.toFloat()) },
                )

                Spacer(Modifier.height(8.dp))

                // Ratio Lock + Reset Vol + Reset All
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val lockLabel = if (config.volumeRatioLock) {
                        "🔒 Ratio (${(config.bedToSpeechRatio * 100f).roundToInt()}%)"
                    } else {
                        "🔓 Unlocked"
                    }
                    CompactActionBtn(
                        text = lockLabel,
                        fill = if (config.volumeRatioLock) TacColors.ActiveFill else TacColors.NeutralBtn,
                        modifier = Modifier.weight(1.1f),
                        onClick = onToggleRatioLock,
                    )
                    CompactActionBtn(
                        text = "↺ Reset Vol",
                        modifier = Modifier.weight(0.85f),
                        onClick = onResetVolumes,
                    )
                    CompactActionBtn(
                        text = "↺ Reset All",
                        fill = Color(0xFF3A2424),
                        modifier = Modifier.weight(0.85f),
                        onClick = onResetAllSettings,
                    )
                }
            }
        }

        // 4. Ambience Bed Card
        item {
            TacticalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "AMBIENCE BED (30ms RAMP)",
                        color = TacColors.AccentHeader,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                    )
                    Button(
                        onClick = onToggleBed,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (config.bedEnabled) TacColors.BedOnFill else TacColors.BedOffFill,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp),
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = if (config.bedEnabled) "BED: ON" else "BED: OFF",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    var bedMenuOpen by remember { mutableStateOf(false) }
                    val curLabel = config.selectedBed?.let { src ->
                        beds.firstOrNull { it.source == src }?.label ?: formatBedLabel(src)
                    } ?: "None (Speech Only)"

                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { bedMenuOpen = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp),
                            border = BorderStroke(1.dp, TacColors.CardBorder),
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            Text(
                                text = "$curLabel ▾",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        DropdownMenu(
                            expanded = bedMenuOpen,
                            onDismissRequest = { bedMenuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("None (Speech Only)", fontSize = 12.5.sp) },
                                onClick = {
                                    bedMenuOpen = false
                                    onSelectBed(null)
                                },
                            )
                            beds.forEach { b ->
                                DropdownMenuItem(
                                    text = { Text(b.label, fontSize = 12.5.sp) },
                                    onClick = {
                                        bedMenuOpen = false
                                        onSelectBed(b.source)
                                    },
                                )
                            }
                        }
                    }

                    CompactActionBtn(
                        text = "Browse...",
                        onClick = onBrowseBed,
                    )
                }

                Spacer(Modifier.height(8.dp))

                MixSliderRow(
                    label = "Bed Vol:",
                    value = (config.bedVol * 100f).roundToInt().toDouble(),
                    range = 0.0..100.0,
                    decimals = 0,
                    suffix = "%",
                    enabled = true,
                    onValueChange = { pct -> onBedVolChange((pct / 100.0).toFloat()) },
                )

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (hud.bedAnalyzing) "Analyzing ambience loudness..." else "Auto-level bed to speech",
                        color = if (hud.bedAnalyzing) TacColors.Amber else TacColors.MutedText,
                        fontSize = 11.sp,
                    )
                    CompactActionBtn(
                        text = if (hud.bedAnalyzing) "Analyzing..." else "⚡ Analyze",
                        enabled = !config.selectedBed.isNullOrBlank() && !hud.bedAnalyzing,
                        onClick = onAnalyzeBed,
                    )
                }

                hud.bedAnalysis?.let { a ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Analyzed (%.0fs): RMS %.1f · Speech %.1f · Peak %.1f dBFS → Opt %d%%".format(
                            a.analyzedS,
                            a.rmsDbfs,
                            a.speechBandDbfs,
                            a.peakDbfs,
                            (a.optimalBedVol * 100f).roundToInt(),
                        ),
                        color = Color(0xFF8AB09E),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                    )
                }
                hud.bedError?.let { err ->
                    Spacer(Modifier.height(4.dp))
                    Text(err, color = TacColors.RedSoft, fontSize = 11.sp)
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
            color = if (line.isNarration) TacColors.Amber else TacColors.Gold,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
        )
    } else if (!line.originalText.isNullOrBlank() && line.originalText.trim() != line.text.trim()) {
        Column {
            Text(
                text = "$ts ${line.originalText}",
                color = Color(0xFFE0E8EE),
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
            )
            Text(
                text = "↳ ${line.text}",
                color = TacColors.CyanSoft,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(start = 16.dp, top = 2.dp),
            )
        }
    } else {
        Text(
            text = "$ts ${line.text}",
            color = if (line.isNarration) TacColors.Amber else Color(0xFFE0E8EE),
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TacticalCard {
            Text(
                text = "OFFLINE SESSION EXPORTER",
                color = TacColors.AccentHeader,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Renders a deterministic stereo 48 kHz WAV into Music/VoicesOfWar/ with a synced bilingual transcript in Downloads/VoicesOfWar/.",
                color = TacColors.MutedText,
                fontSize = 11.5.sp,
            )

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it },
                    label = { Text("Minutes", fontSize = 11.5.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(color = Color.White, fontSize = 12.5.sp),
                )
                OutlinedTextField(
                    value = seedText,
                    onValueChange = { seedText = it },
                    label = { Text("Seed", fontSize = 11.5.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(color = Color.White, fontSize = 12.5.sp),
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactDropdown(
                    current = if (front.equals("all", true)) "All Fronts"
                    else Front.fromId(front)?.displayName ?: "All Fronts",
                    options = listOf("all" to "All Fronts") + Front.entries.map { it.id to it.displayName },
                    onSelected = { front = it },
                    modifier = Modifier.weight(1f),
                )
                CompactDropdown(
                    current = if (faction.equals("all", true)) "All Factions" else faction,
                    options = listOf("all" to "All Factions") + hud.factions.map { it to it },
                    onSelected = { faction = it },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { narratorBridges = !narratorBridges },
            ) {
                Checkbox(
                    checked = narratorBridges,
                    onCheckedChange = { narratorBridges = it },
                    colors = CheckboxDefaults.colors(checkedColor = TacColors.AccentGreen),
                    modifier = Modifier.size(26.dp),
                )
                Text("Narrator Bridges", fontSize = 11.5.sp, color = Color.White)
            }

            Spacer(Modifier.height(4.dp))
            Text("Languages", fontSize = 10.5.sp, color = TacColors.MutedText)
            Spacer(Modifier.height(4.dp))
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

            Spacer(Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(enabled = config.selectedBed != null) { includeBed = !includeBed },
            ) {
                Checkbox(
                    checked = includeBed,
                    enabled = config.selectedBed != null,
                    onCheckedChange = { includeBed = it },
                    colors = CheckboxDefaults.colors(checkedColor = TacColors.AccentGreen),
                    modifier = Modifier.size(26.dp),
                )
                Text(
                    "Include Selected Ambience Bed",
                    fontSize = 11.5.sp,
                    color = if (config.selectedBed != null) Color.White else TacColors.DimText,
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactActionBtn(
                    text = "Render Session",
                    fill = TacColors.ActiveFill,
                    enabled = !exportRunning && hud.hasPack,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val mins = minutesText.toDoubleOrNull()?.coerceIn(0.5, 180.0) ?: 10.0
                        onStartExport(mins, seedText, front, faction, exportLangs, narratorBridges, includeBed)
                    },
                )
                if (exportRunning) {
                    CompactActionBtn(
                        text = "Cancel",
                        fill = TacColors.BedOffFill,
                        onClick = onCancelExport,
                    )
                }
            }

            if (exportRunning) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { exportProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = TacColors.AccentGreen,
                    trackColor = TacColors.MeterBg,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${(exportProgress * 100).roundToInt()}%",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = TacColors.MutedText,
                )
            }

            exportError?.let { err ->
                Spacer(Modifier.height(8.dp))
                Text("Export error: $err", color = TacColors.RedSoft, fontSize = 12.sp)
            }
        }

        exportSummary?.let { rep ->
            TacticalCard(bgColor = Color(0xFF12261C), borderColor = Color(0xFF42A86E)) {
                Text("EXPORT COMPLETE", color = TacColors.AccentGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text("Audio: ${rep.audioDisplayPath}", fontSize = 11.5.sp, color = Color.White)
                Text("Transcript: ${rep.transcriptDisplayPath}", fontSize = 11.5.sp, color = Color.White)
                Text(
                    "%.1fs | %d clips | RMS %.1f dBFS | Peak %.1f dBFS".format(
                        rep.durationS,
                        rep.speechesPlayed,
                        rep.rmsDbfs,
                        rep.peakDbfs,
                    ),
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = TacColors.MutedText,
                )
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
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        LanguageChipBtn(
            label = "All",
            selected = selected.isEmpty(),
            onClick = { onToggle(null) },
        )
        langs.forEach { lang ->
            val active = selected.any { it.equals(lang, ignoreCase = true) }
            LanguageChipBtn(
                label = lang,
                selected = active,
                onClick = { onToggle(lang) },
            )
        }
    }
}

@Composable
private fun LanguageChipBtn(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(4.dp),
        color = if (selected) TacColors.ActiveFill else TacColors.NeutralBtn,
        border = BorderStroke(1.dp, if (selected) TacColors.AccentGreen else TacColors.CardBorder),
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else TacColors.MutedText,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun CompactDropdown(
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
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(1.dp, TacColors.CardBorder),
        ) {
            Text(
                text = "$current ▾",
                color = Color.White,
                fontSize = 11.5.sp,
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
private fun MixSliderRow(
    label: String,
    value: Double,
    range: ClosedFloatingPointRange<Double>,
    decimals: Int,
    suffix: String,
    enabled: Boolean,
    onValueChange: (Double) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = if (enabled) Color.White else TacColors.DimText,
            fontSize = 12.sp,
            modifier = Modifier.width(62.dp),
        )
        NumericInputBox(
            value = value,
            range = range,
            decimals = decimals,
            suffix = suffix,
            width = 68.dp,
            enabled = enabled,
            onCommit = onValueChange,
        )
        Spacer(Modifier.width(8.dp))
        Slider(
            value = value.toFloat().coerceIn(range.start.toFloat(), range.endInclusive.toFloat()),
            onValueChange = { onValueChange(it.toDouble()) },
            valueRange = range.start.toFloat()..range.endInclusive.toFloat(),
            enabled = enabled,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = TacColors.AccentGreen,
                activeTrackColor = TacColors.AccentHeader,
                inactiveTrackColor = Color(0xFF1F2A34),
            ),
        )
    }
}

@Composable
private fun NumericInputBox(
    value: Double,
    range: ClosedFloatingPointRange<Double>,
    decimals: Int,
    suffix: String,
    width: Dp,
    enabled: Boolean,
    onCommit: (Double) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var text by remember(value, focused) {
        mutableStateOf(
            if (focused) "%.${decimals}f".format(value)
            else "%.${decimals}f%s".format(value, suffix),
        )
    }

    fun commit() {
        val cleaned = text.filter { it.isDigit() || it == '-' || it == '+' || it == '.' }
        val parsed = cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceIn(range.start, range.endInclusive)
        if (parsed != null) {
            onCommit(parsed)
        }
    }

    Box(
        modifier = Modifier
            .width(width)
            .height(28.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (enabled) Color(0xFF182028) else Color(0xFF12161B))
            .border(
                1.dp,
                if (focused) TacColors.AccentGreen else TacColors.CardBorder,
                RoundedCornerShape(4.dp),
            )
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            enabled = enabled,
            singleLine = true,
            cursorBrush = SolidColor(TacColors.AccentGreen),
            textStyle = TextStyle(
                color = if (enabled) Color.White else TacColors.DimText,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (decimals > 0) KeyboardType.Decimal else KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    commit()
                    focusManager.clearFocus()
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { st ->
                    if (st.isFocused && !focused) {
                        focused = true
                        text = "%.${decimals}f".format(value)
                    } else if (!st.isFocused && focused) {
                        focused = false
                        commit()
                    }
                },
        )
    }
}

@Composable
private fun CompactActionBtn(
    text: String,
    modifier: Modifier = Modifier,
    fill: Color = TacColors.NeutralBtn,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(34.dp),
        shape = RoundedCornerShape(4.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = fill,
            contentColor = Color.White,
            disabledContainerColor = Color(0xFF182028),
            disabledContentColor = TacColors.DimText,
        ),
        border = BorderStroke(1.dp, TacColors.CardBorder),
    ) {
        Text(
            text = text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
