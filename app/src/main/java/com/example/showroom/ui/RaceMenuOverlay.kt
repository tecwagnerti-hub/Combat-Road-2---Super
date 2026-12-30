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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.model.RaceTrack
import com.example.showroom.engine.model.SHOWROOM_TRACKS
import com.example.showroom.engine.model.ShowroomCarId
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanel
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite
import com.example.ui.theme.TrackGreen

@Composable
fun RaceMenuOverlay(
    selectedCar: ShowroomCarId,
    selectedMode: RaceMode,
    selectedTrack: RaceTrack,
    launchCountdown: Int?,
    raceLaunchedBanner: Boolean,
    onSelectMode: (RaceMode) -> Unit,
    onSelectTrack: (RaceTrack) -> Unit,
    onStartRace: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                .padding(top = 10.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("race_menu_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TelemetryWhite
                        )
                    }
                    Column {
                        Text(
                            text = "SELEÇÃO DE CORRIDA",
                            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.6.sp),
                            color = RaceAmber
                        )
                        Text(
                            text = "${selectedCar.displayName} • ${selectedTrack.name} • ${selectedTrack.timeOfDay}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TelemetrySubtle
                        )
                    }
                }
                MotorsportPrimaryButton(
                    text = stringResource(R.string.action_start_race),
                    icon = Icons.Filled.Flag,
                    onClick = onStartRace,
                    testTag = "start_race_button",
                    height = 48.dp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Race Mode Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(RaceMode.entries) { mode ->
                    val selected = mode == selectedMode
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
                        selected && isCombat -> combatEdge
                        selected -> RaceAmber
                        isCombat -> combatAccent.copy(alpha = 0.85f)
                        else -> SteelBorder
                    }
                    Row(
                        modifier = Modifier
                            .height(50.dp)
                            .clip(shape)
                            .background(bgColor)
                            .border(if (isCombat) 1.5.dp else 1.dp, borderColor, shape)
                            .clickable { onSelectMode(mode) }
                            .testTag("race_mode_${mode.name.lowercase()}")
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isCombat) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = if (selected) Color.White else combatEdge,
                                modifier = Modifier.size(16.dp)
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

            Spacer(modifier = Modifier.height(10.dp))

            // Track Selection Cards
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(SHOWROOM_TRACKS) { track ->
                    val selected = track.id == selectedTrack.id
                    val shape = chamferShape(18f)
                    Column(
                        modifier = Modifier
                            .width(214.dp)
                            .clip(shape)
                            .background(if (selected) RaceOrange.copy(alpha = 0.22f) else CarbonPanel)
                            .border(1.5.dp, if (selected) RaceOrange else SteelBorder, shape)
                            .clickable { onSelectTrack(track) }
                            .testTag("track_card_${track.id}")
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Place,
                                    contentDescription = null,
                                    tint = if (selected) RaceAmber else TelemetrySubtle,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = track.country,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) RaceAmber else TelemetrySubtle
                                )
                            }
                            Text(
                                text = track.difficulty,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) TrackGreen else TelemetryWhite
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = track.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TelemetryWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${track.lengthKm} km",
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetrySubtle
                            )
                            Text(
                                text = "${track.turns} curvas",
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetrySubtle
                            )
                            Text(
                                text = "${track.laps} voltas",
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetrySubtle
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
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
