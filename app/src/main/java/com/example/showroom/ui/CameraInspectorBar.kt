package com.example.showroom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.showroom.engine.model.CameraPreset
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite

@Composable
fun CameraInspectorBar(
    activePreset: CameraPreset,
    turntableSpin: Boolean,
    focusedSlot: Int = -1, // 0=presets, 1=turntable, 2=back
    onSelectPreset: (CameraPreset) -> Unit,
    onToggleTurntable: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(activePreset) {
        val idx = CameraPreset.entries.indexOf(activePreset)
        if (idx >= 0) listState.animateScrollToItem(idx)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.hint_orbit),
            style = MaterialTheme.typography.labelSmall,
            color = TelemetryWhite.copy(alpha = 0.72f)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(chamferShape(18f))
                .background(CarbonPanelGlass)
                .border(1.dp, SteelBorder, chamferShape(18f))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .motorsportFocusedBorder(focusedSlot == 2, chamferShape(10f))
                    .testTag("camera_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = if (focusedSlot == 2) RaceAmber else TelemetryWhite
                )
            }

            LazyRow(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(CameraPreset.entries) { preset ->
                    val selected = preset == activePreset
                    val isFocused = focusedSlot == 0 && selected
                    val shape = chamferShape(12f)
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(shape)
                            .background(if (selected) RaceOrange else AsphaltObsidian.copy(alpha = 0.7f))
                            .border(if (isFocused) 2.5.dp else 1.dp, if (isFocused) TelemetryWhite else if (selected) RaceAmber else SteelBorder, shape)
                            .clickable { onSelectPreset(preset) }
                            .testTag("cam_preset_${preset.name.lowercase()}")
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = null,
                                tint = if (selected) AsphaltObsidian else TelemetrySubtle,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = preset.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) AsphaltObsidian else TelemetryWhite,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onToggleTurntable,
                modifier = Modifier
                    .motorsportFocusedBorder(focusedSlot == 1, chamferShape(10f))
                    .testTag("toggle_turntable_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Autorenew,
                    contentDescription = stringResource(R.string.cd_auto_orbit),
                    tint = if (turntableSpin || focusedSlot == 1) RaceAmber else TelemetrySubtle
                )
            }
        }
    }
}
