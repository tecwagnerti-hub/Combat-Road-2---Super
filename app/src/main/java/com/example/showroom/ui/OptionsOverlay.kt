package com.example.showroom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.showroom.engine.model.AntiAliasingMode
import com.example.showroom.engine.model.AtmosphereQuality
import com.example.showroom.engine.model.GraphicsPreset
import com.example.showroom.engine.model.GraphicsSettings
import com.example.showroom.engine.model.ReflectionQuality
import com.example.showroom.engine.model.ShadowQuality
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanel
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite
import com.example.ui.theme.TrackGreen
import kotlin.math.roundToInt

const val OPTIONS_ROW_COUNT = 14

private val selectablePresets = listOf(
    GraphicsPreset.BAIXO,
    GraphicsPreset.MEDIO,
    GraphicsPreset.ALTO,
    GraphicsPreset.ULTRA,
    GraphicsPreset.EXTREMO
)

fun adjustOptionRow(
    settings: GraphicsSettings,
    rowIndex: Int,
    delta: Int,
    onUpdateSettings: (GraphicsSettings) -> Unit
) {
    when (rowIndex) {
        0 -> {
            val cur = selectablePresets.indexOf(settings.preset).takeIf { it >= 0 } ?: 3
            val next = (cur + delta + selectablePresets.size) % selectablePresets.size
            val preset = selectablePresets[next]
            onUpdateSettings(GraphicsSettings.forPreset(preset).copy(showFpsCounter = settings.showFpsCounter))
        }
        1 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                drawDistanceScale = ((settings.drawDistanceScale + delta * 0.10f) * 100f).roundToInt() / 100f
                    .coerceIn(0.55f, 1.65f)
            )
        )
        2 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                detailDensity = ((settings.detailDensity + delta * 0.10f) * 100f).roundToInt() / 100f
                    .coerceIn(0.40f, 1.40f)
            )
        )
        3 -> {
            val all = AntiAliasingMode.entries
            val next = (all.indexOf(settings.antiAliasing) + delta + all.size) % all.size
            onUpdateSettings(settings.copy(preset = GraphicsPreset.PERSONALIZADO, antiAliasing = all[next]))
        }
        4 -> {
            val all = ShadowQuality.entries
            val next = (all.indexOf(settings.shadowQuality) + delta + all.size) % all.size
            onUpdateSettings(settings.copy(preset = GraphicsPreset.PERSONALIZADO, shadowQuality = all[next]))
        }
        5 -> {
            val all = ReflectionQuality.entries
            val next = (all.indexOf(settings.reflectionQuality) + delta + all.size) % all.size
            onUpdateSettings(settings.copy(preset = GraphicsPreset.PERSONALIZADO, reflectionQuality = all[next]))
        }
        6 -> {
            val all = AtmosphereQuality.entries
            val next = (all.indexOf(settings.atmosphereQuality) + delta + all.size) % all.size
            onUpdateSettings(settings.copy(preset = GraphicsPreset.PERSONALIZADO, atmosphereQuality = all[next]))
        }
        7 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                particleDensity = ((settings.particleDensity + delta * 0.15f) * 100f).roundToInt() / 100f
                    .coerceIn(0.25f, 1.50f)
            )
        )
        8 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                motionBlurEnabled = !settings.motionBlurEnabled
            )
        )
        9 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                motionBlurStrength = ((settings.motionBlurStrength + delta * 0.15f) * 100f).roundToInt() / 100f
                    .coerceIn(0.0f, 1.25f)
            )
        )
        10 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                rearViewMirrorEnabled = !settings.rearViewMirrorEnabled
            )
        )
        11 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                resolutionScale = ((settings.resolutionScale + delta * 0.05f) * 100f).roundToInt() / 100f
                    .coerceIn(0.65f, 1.25f)
            )
        )
        12 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                bloomGlowStrength = ((settings.bloomGlowStrength + delta * 0.15f) * 100f).roundToInt() / 100f
                    .coerceIn(0.0f, 1.40f)
            )
        )
        13 -> onUpdateSettings(settings.copy(showFpsCounter = !settings.showFpsCounter))
    }
}

@Composable
fun OptionsOverlay(
    settings: GraphicsSettings,
    focusedRow: Int,
    onFocusRow: (Int) -> Unit,
    onUpdateSettings: (GraphicsSettings) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(focusedRow) {
        val target = focusedRow.coerceIn(0, OPTIONS_ROW_COUNT - 1)
        listState.animateScrollToItem(target)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AsphaltObsidian.copy(alpha = 0.84f))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        val panelShape = chamferShape(24f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .heightIn(max = 420.dp)
                .clip(panelShape)
                .background(CarbonPanelGlass)
                .border(1.5.dp, RaceOrange, panelShape)
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = RaceAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "OPÇÕES / GRÁFICOS",
                            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.6.sp),
                            color = RaceAmber
                        )
                        Text(
                            text = "Preset: ${settings.preset.label} • Alcance ${settings.effectiveDrawFarPlane().toInt()}m • Setas/Joystick: ajustar • ESC/B: fechar",
                            style = MaterialTheme.typography.labelSmall,
                            color = TelemetrySubtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("options_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Fechar opções",
                        tint = TelemetryWhite
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Options list (15 rows)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Row 0: Presets
                item {
                    val isFocused = focusedRow == 0
                    val shape = chamferShape(12f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (isFocused) RaceOrange.copy(alpha = 0.16f) else CarbonPanel)
                            .border(if (isFocused) 2.dp else 1.dp, if (isFocused) RaceAmber else SteelBorder, shape)
                            .clickable { onFocusRow(0) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "PRESET GRÁFICO",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isFocused) RaceAmber else TelemetryWhite,
                            modifier = Modifier.widthIn(min = 120.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            selectablePresets.forEach { preset ->
                                val active = settings.preset == preset
                                val chipShape = chamferShape(8f)
                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(chipShape)
                                        .background(if (active) RaceOrange else AsphaltObsidian)
                                        .border(1.dp, if (active) RaceAmber else SteelBorder, chipShape)
                                        .clickable {
                                            onFocusRow(0)
                                            onUpdateSettings(
                                                GraphicsSettings.forPreset(preset)
                                                    .copy(showFpsCounter = settings.showFpsCounter)
                                            )
                                        }
                                        .testTag("gfx_preset_${preset.name.lowercase()}")
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = if (active) AsphaltObsidian else TelemetryWhite
                                    )
                                }
                            }
                        }
                    }
                }

                // Row 1: Draw Distance
                item {
                    OptionStepperRow(
                        label = "DISTÂNCIA DE VISÃO",
                        value = "${(settings.drawDistanceScale * 100).roundToInt()}% (${settings.effectiveDrawFarPlane().toInt()}m)",
                        isFocused = focusedRow == 1,
                        testTag = "gfx_draw_distance",
                        onStep = { d ->
                            onFocusRow(1)
                            adjustOptionRow(settings, 1, d, onUpdateSettings)
                        }
                    )
                }

                // Row 2: Detail Density
                item {
                    OptionStepperRow(
                        label = "DENSIDADE DE DETALHES",
                        value = "${(settings.detailDensity * 100).roundToInt()}%",
                        isFocused = focusedRow == 2,
                        testTag = "gfx_detail_density",
                        onStep = { d ->
                            onFocusRow(2)
                            adjustOptionRow(settings, 2, d, onUpdateSettings)
                        }
                    )
                }

                // Row 3: Anti-Aliasing
                item {
                    OptionStepperRow(
                        label = "ANTI-SERRILHADO (AA)",
                        value = settings.antiAliasing.label,
                        isFocused = focusedRow == 3,
                        testTag = "gfx_aa_mode",
                        onStep = { d ->
                            onFocusRow(3)
                            adjustOptionRow(settings, 3, d, onUpdateSettings)
                        }
                    )
                }

                // Row 4: Shadows
                item {
                    OptionStepperRow(
                        label = "QUALIDADE DE SOMBRAS",
                        value = settings.shadowQuality.label,
                        isFocused = focusedRow == 4,
                        testTag = "gfx_shadows",
                        onStep = { d ->
                            onFocusRow(4)
                            adjustOptionRow(settings, 4, d, onUpdateSettings)
                        }
                    )
                }

                // Row 5: Reflections
                item {
                    OptionStepperRow(
                        label = "REFLEXOS DA PINTURA",
                        value = settings.reflectionQuality.label,
                        isFocused = focusedRow == 5,
                        testTag = "gfx_reflections",
                        onStep = { d ->
                            onFocusRow(5)
                            adjustOptionRow(settings, 5, d, onUpdateSettings)
                        }
                    )
                }

                // Row 6: Atmosphere
                item {
                    OptionStepperRow(
                        label = "ATMOSFERA & NEBLINA",
                        value = settings.atmosphereQuality.label,
                        isFocused = focusedRow == 6,
                        testTag = "gfx_atmosphere",
                        onStep = { d ->
                            onFocusRow(6)
                            adjustOptionRow(settings, 6, d, onUpdateSettings)
                        }
                    )
                }

                // Row 7: Particles
                item {
                    OptionStepperRow(
                        label = "DENSIDADE DE PARTÍCULAS",
                        value = "${(settings.particleDensity * 100).roundToInt()}%",
                        isFocused = focusedRow == 7,
                        testTag = "gfx_particles",
                        onStep = { d ->
                            onFocusRow(7)
                            adjustOptionRow(settings, 7, d, onUpdateSettings)
                        }
                    )
                }

                // Row 8: Motion Blur toggle
                item {
                    OptionToggleRow(
                        label = "MOTION BLUR",
                        enabled = settings.motionBlurEnabled,
                        isFocused = focusedRow == 8,
                        testTag = "gfx_motion_blur_toggle",
                        onToggle = {
                            onFocusRow(8)
                            adjustOptionRow(settings, 8, 1, onUpdateSettings)
                        }
                    )
                }

                // Row 9: Motion Blur strength
                item {
                    OptionStepperRow(
                        label = "FORÇA DO MOTION BLUR",
                        value = "${(settings.motionBlurStrength * 100).roundToInt()}%",
                        isFocused = focusedRow == 9,
                        testTag = "gfx_motion_blur_strength",
                        onStep = { d ->
                            onFocusRow(9)
                            adjustOptionRow(settings, 9, d, onUpdateSettings)
                        }
                    )
                }

                // Row 10: Rear-View Mirror toggle
                item {
                    OptionToggleRow(
                        label = "RETROVISOR 3D AO VIVO",
                        enabled = settings.rearViewMirrorEnabled,
                        isFocused = focusedRow == 10,
                        testTag = "gfx_rear_mirror_toggle",
                        onToggle = {
                            onFocusRow(10)
                            adjustOptionRow(settings, 10, 1, onUpdateSettings)
                        }
                    )
                }

                // Row 11: Resolution Scale
                item {
                    OptionStepperRow(
                        label = "ESCALA DE RESOLUÇÃO",
                        value = "${(settings.resolutionScale * 100).roundToInt()}%",
                        isFocused = focusedRow == 11,
                        testTag = "gfx_res_scale",
                        onStep = { d ->
                            onFocusRow(11)
                            adjustOptionRow(settings, 11, d, onUpdateSettings)
                        }
                    )
                }

                // Row 12: Bloom / Glow
                item {
                    OptionStepperRow(
                        label = "BRILHO / GLOW (BLOOM)",
                        value = "${(settings.bloomGlowStrength * 100).roundToInt()}%",
                        isFocused = focusedRow == 12,
                        testTag = "gfx_bloom",
                        onStep = { d ->
                            onFocusRow(12)
                            adjustOptionRow(settings, 12, d, onUpdateSettings)
                        }
                    )
                }

                // Row 13: FPS Counter
                item {
                    OptionToggleRow(
                        label = "CONTADOR DE FPS",
                        enabled = settings.showFpsCounter,
                        isFocused = focusedRow == 13,
                        testTag = "gfx_fps_toggle",
                        onToggle = {
                            onFocusRow(13)
                            adjustOptionRow(settings, 13, 1, onUpdateSettings)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                MotorsportPrimaryButton(
                    text = "CONCLUIR",
                    icon = Icons.Filled.Check,
                    onClick = onDismiss,
                    testTag = "options_apply_button",
                    height = 48.dp
                )
            }
        }
    }
}

@Composable
private fun OptionStepperRow(
    label: String,
    value: String,
    isFocused: Boolean,
    testTag: String,
    onStep: (Int) -> Unit,
    valueColor: androidx.compose.ui.graphics.Color = RaceAmber
) {
    val shape = chamferShape(12f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(shape)
            .background(if (isFocused) RaceOrange.copy(alpha = 0.16f) else CarbonPanel)
            .border(if (isFocused) 2.dp else 1.dp, if (isFocused) RaceAmber else SteelBorder, shape)
            .clickable { onStep(1) }
            .testTag(testTag)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (isFocused) RaceAmber else TelemetryWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onStep(-1) },
                modifier = Modifier.testTag("${testTag}_prev")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Diminuir $label",
                    tint = TelemetryWhite
                )
            }
            Text(
                text = value,
                fontFamily = JetBrainsMonoFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(min = 84.dp, max = 260.dp)
            )
            IconButton(
                onClick = { onStep(1) },
                modifier = Modifier.testTag("${testTag}_next")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Aumentar $label",
                    tint = TelemetryWhite
                )
            }
        }
    }
}

@Composable
private fun OptionToggleRow(
    label: String,
    enabled: Boolean,
    isFocused: Boolean,
    testTag: String,
    onToggle: () -> Unit
) {
    val shape = chamferShape(12f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(shape)
            .background(if (isFocused) RaceOrange.copy(alpha = 0.16f) else CarbonPanel)
            .border(if (isFocused) 2.dp else 1.dp, if (isFocused) RaceAmber else SteelBorder, shape)
            .clickable(onClick = onToggle)
            .testTag(testTag)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (isFocused) RaceAmber else TelemetryWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val badgeShape = chamferShape(8f)
        Box(
            modifier = Modifier
                .clip(badgeShape)
                .background(if (enabled) TrackGreen.copy(alpha = 0.22f) else AsphaltObsidian)
                .border(1.dp, if (enabled) TrackGreen else SteelBorder, badgeShape)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (enabled) "ATIVADO" else "DESLIGADO",
                fontFamily = JetBrainsMonoFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) TrackGreen else TelemetrySubtle
            )
        }
    }
}
