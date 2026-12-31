package com.example.showroom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.showroom.engine.model.AiDifficulty
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.model.RaceTrack
import com.example.showroom.engine.model.SHOWROOM_TRACKS
import com.example.showroom.engine.model.ShowroomCarId
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanel
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite
import com.example.ui.theme.TrackGreen

@Composable
fun RaceMenuOverlay(
    selectedCar: ShowroomCarId,
    selectedMode: RaceMode,
    selectedTrack: RaceTrack,
    selectedAiDifficulty: AiDifficulty,
    isRelentlessUnlocked: Boolean = false,
    launchCountdown: Int?,
    raceLaunchedBanner: Boolean,
    focusedSection: Int = -1, // 0=modes, 1=tracks, 2=ai, 3=start/options
    focusedActionIndex: Int = 0, // 0=start, 1=options, 2=back
    onSelectMode: (RaceMode) -> Unit,
    onSelectTrack: (RaceTrack) -> Unit,
    onSelectAiDifficulty: (AiDifficulty) -> Unit,
    onOpenOptions: () -> Unit,
    onStartRace: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modeListState = rememberLazyListState()
    val trackListState = rememberLazyListState()
    val aiListState = rememberLazyListState()

    LaunchedEffect(selectedMode) {
        val idx = RaceMode.entries.indexOf(selectedMode)
        if (idx >= 0) modeListState.animateScrollToItem(idx)
    }
    LaunchedEffect(selectedTrack.id) {
        val idx = SHOWROOM_TRACKS.indexOfFirst { it.id == selectedTrack.id }
        if (idx >= 0) trackListState.animateScrollToItem(idx)
    }
    LaunchedEffect(selectedAiDifficulty) {
        val idx = AiDifficulty.entries.indexOf(selectedAiDifficulty)
        if (idx >= 0) aiListState.animateScrollToItem(idx)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Bottom docked GRID 2 event & circuit launcher (keeps 3D car visible above!)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            AsphaltObsidian.copy(alpha = 0f),
                            AsphaltObsidian.copy(alpha = 0.88f),
                            CarbonPanelGlass
                        )
                    )
                )
                .navigationBarsPadding()
                .padding(top = 8.dp, bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val backFocused = focusedSection == 3 && focusedActionIndex == 2
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .motorsportFocusedBorder(backFocused, chamferShape(10f))
                            .testTag("race_menu_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = if (backFocused) RaceAmber else TelemetryWhite
                        )
                    }
                    Column {
                        Text(
                            text = "SELEÇÃO DE CORRIDA",
                            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.6.sp),
                            color = RaceAmber,
                            maxLines = 1
                        )
                        Text(
                            text = "${selectedCar.displayName} • ${selectedTrack.name} • ${selectedTrack.timeOfDay} • IA ${selectedAiDifficulty.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TelemetrySubtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MotorsportSecondaryButton(
                        text = "OPÇÕES",
                        icon = Icons.Filled.Tune,
                        onClick = onOpenOptions,
                        testTag = "race_menu_options_button",
                        height = 48.dp,
                        isFocused = focusedSection == 3 && focusedActionIndex == 1
                    )
                    MotorsportPrimaryButton(
                        text = stringResource(R.string.action_start_race),
                        icon = Icons.Filled.Flag,
                        onClick = onStartRace,
                        testTag = "start_race_button",
                        height = 48.dp,
                        isFocused = focusedSection == 3 && focusedActionIndex == 0
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Race Mode Chips
            LazyRow(
                state = modeListState,
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(RaceMode.entries) { _, mode ->
                    val selected = mode == selectedMode
                    val isFocused = focusedSection == 0 && selected
                    val isCombat = mode == RaceMode.COMBAT_ROAD
                    val shape = chamferShape(12f)
                    val combatAccent = Color(0xFFA855F7)
                    val combatEdge = Color(0xFF00E5FF)
                    val bgColor = when {
                        selected && isCombat -> combatAccent
                        selected -> RaceOrange
                        isCombat -> Color(0xFF231634)
                        else -> CarbonPanel
                    }
                    val borderColor = when {
                        isFocused -> TelemetryWhite
                        selected && isCombat -> combatEdge
                        selected -> RaceAmber
                        isCombat -> combatAccent.copy(alpha = 0.85f)
                        else -> SteelBorder
                    }
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(shape)
                            .background(bgColor)
                            .border(if (isFocused) 2.5.dp else if (isCombat) 1.5.dp else 1.dp, borderColor, shape)
                            .clickable { onSelectMode(mode) }
                            .testTag("race_mode_${mode.name.lowercase()}")
                            .padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isCombat) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = if (selected) Color.White else combatEdge,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = when {
                                    selected && isCombat -> Color.White
                                    selected -> AsphaltObsidian
                                    else -> TelemetryWhite
                                },
                                maxLines = 1
                            )
                            Text(
                                text = mode.shortDesc,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = when {
                                    selected && isCombat -> Color.White.copy(alpha = 0.88f)
                                    selected -> AsphaltObsidian.copy(alpha = 0.8f)
                                    isCombat -> Color(0xFFD8B4FE)
                                    else -> TelemetrySubtle
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(7.dp))

            // Track Selection Cards (8 real-world-inspired circuits + Silverstone Metro Loop 360°)
            LazyRow(
                state = trackListState,
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(SHOWROOM_TRACKS) { _, track ->
                    val selected = track.id == selectedTrack.id
                    val isFocused = focusedSection == 1 && selected
                    val shape = chamferShape(18f)
                    val accentBorder = when {
                        isFocused -> TelemetryWhite
                        selected && track.hasLoop360 -> SignalCyan
                        selected -> RaceOrange
                        else -> SteelBorder
                    }
                    Column(
                        modifier = Modifier
                            .width(226.dp)
                            .clip(shape)
                            .background(
                                when {
                                    selected && track.hasLoop360 -> Color(0xFF0E2634)
                                    selected -> RaceOrange.copy(alpha = 0.22f)
                                    else -> CarbonPanel
                                }
                            )
                            .border(if (isFocused) 2.5.dp else 1.5.dp, accentBorder, shape)
                            .clickable { onSelectTrack(track) }
                            .testTag("track_card_${track.id}")
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Place,
                                    contentDescription = null,
                                    tint = if (track.hasLoop360) SignalCyan else if (selected) RaceAmber else TelemetrySubtle,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = track.country,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (track.hasLoop360) SignalCyan else if (selected) RaceAmber else TelemetrySubtle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = track.difficulty,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        track.hasLoop360 -> SignalCyan
                                        selected -> TrackGreen
                                        else -> TelemetryWhite
                                    }
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = track.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TelemetryWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (track.signatureFeature.isNotEmpty()) {
                            Text(
                                text = track.signatureFeature,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (track.hasLoop360) SignalCyan else RaceAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${track.lengthKm}km",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = TelemetrySubtle
                            )
                            Text(
                                text = "${track.turns}c",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = TelemetrySubtle
                            )
                            Text(
                                text = track.weatherLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = TelemetrySubtle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(7.dp))

            // AI Difficulty Tier Row
            LazyRow(
                state = aiListState,
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    Text(
                        text = "IA:",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = TelemetrySubtle,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                }
                itemsIndexed(AiDifficulty.entries) { _, tier ->
                    val isLocked = !tier.unlockedByDefault && !isRelentlessUnlocked
                    val selected = tier == selectedAiDifficulty
                    val isFocused = focusedSection == 2 && selected
                    val shape = chamferShape(10f)
                    val tierAccent = if (tier == AiDifficulty.IMPLACAVEL) Color(0xFFFF3B30) else SignalCyan
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(shape)
                            .background(
                                when {
                                    isLocked -> CarbonPanel.copy(alpha = 0.55f)
                                    selected -> tierAccent.copy(alpha = 0.24f)
                                    else -> CarbonPanel
                                }
                            )
                            .border(
                                width = if (isFocused) 2.5.dp else 1.dp,
                                color = when {
                                    isFocused -> TelemetryWhite
                                    isLocked -> SteelBorder.copy(alpha = 0.55f)
                                    selected -> tierAccent
                                    else -> SteelBorder
                                },
                                shape = shape
                            )
                            .clickable(enabled = !isLocked) { onSelectAiDifficulty(tier) }
                            .testTag("ai_diff_${tier.name.lowercase()}")
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (isLocked) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Bloqueado até vencer no modo Profissional",
                                    tint = TelemetrySubtle,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = tier.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = when {
                                        isLocked -> TelemetrySubtle
                                        selected -> tierAccent
                                        else -> TelemetryWhite
                                    },
                                    maxLines = 1
                                )
                                Text(
                                    text = when {
                                        isLocked -> "Vença no Profissional"
                                        tier == AiDifficulty.IMPLACAVEL -> "Apelativo • +1s Nitro"
                                        else -> tier.shortDesc.substringBefore(" •")
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = TelemetrySubtle,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Animated 3-2-1-GO Launch Countdown Overlay
        AnimatedVisibility(
            visible = launchCountdown != null || raceLaunchedBanner,
            enter = fadeIn() + scaleIn(animationSpec = spring(dampingRatio = 0.7f)),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val shape = chamferShape(28f)
            Column(
                modifier = Modifier
                    .clip(shape)
                    .background(AsphaltObsidian.copy(alpha = 0.86f))
                    .border(2.dp, if (launchCountdown == 0 || raceLaunchedBanner) TrackGreen else RaceOrange, shape)
                    .padding(horizontal = 36.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    launchCountdown != null && launchCountdown > 0 -> {
                        Text(
                            text = "LARGADA EM",
                            style = MaterialTheme.typography.labelMedium,
                            color = TelemetrySubtle
                        )
                        Text(
                            text = "$launchCountdown",
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp),
                            color = RaceAmber
                        )
                    }
                    launchCountdown == 0 -> {
                        Text(
                            text = "LARGADA!",
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 42.sp),
                            color = TrackGreen
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = TrackGreen,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${selectedTrack.name.uppercase()} PRONTO",
                            style = MaterialTheme.typography.titleLarge,
                            color = TelemetryWhite
                        )
                        Text(
                            text = "Conecte este evento ao loop de corrida do seu jogo",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TelemetrySubtle
                        )
                    }
                }
            }
        }
    }
}
