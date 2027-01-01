package com.example.showroom.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.showroom.engine.model.AiDifficulty
import com.example.showroom.engine.model.AntiAliasingMode
import com.example.showroom.engine.model.AtmosphereQuality
import com.example.showroom.engine.model.AudioSettings
import com.example.showroom.engine.model.ControlSettings
import com.example.showroom.engine.model.GraphicsPreset
import com.example.showroom.engine.model.GraphicsSettings
import com.example.showroom.engine.model.PowerUpSettings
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

enum class OptionsTab(val label: String, val icon: ImageVector) {
    SOUND("SOM", Icons.AutoMirrored.Filled.VolumeUp),
    GRAPHICS("GRÁFICOS", Icons.Filled.DisplaySettings),
    DIFFICULTY("DIFICULDADE", Icons.Filled.Speed),
    CONTROLS("CONTROLE", Icons.Filled.Gamepad),
    POWER_UPS("POWER-UPS", Icons.Filled.Bolt)
}

const val OPTIONS_ROW_COUNT = 15

/** Row IDs actually rendered inside the Graphics tab (skips row 1 = AI Difficulty). */
val GRAPHICS_OPTION_ROWS = listOf(0, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14)

private val selectablePresets = listOf(
    GraphicsPreset.BAIXO,
    GraphicsPreset.MEDIO,
    GraphicsPreset.ALTO,
    GraphicsPreset.ULTRA,
    GraphicsPreset.EXTREMO
)

private fun stepClampedPercent(current: Float, step: Float, min: Float, max: Float): Float {
    val raw = current + step
    val rounded = (raw * 100f).roundToInt() / 100f
    return rounded.coerceIn(min, max)
}

fun adjustOptionRow(
    settings: GraphicsSettings,
    aiDifficulty: AiDifficulty = AiDifficulty.INTERMEDIARIO,
    isRelentlessUnlocked: Boolean = false,
    rowIndex: Int,
    delta: Int,
    onUpdateSettings: (GraphicsSettings) -> Unit,
    onSelectAiDifficulty: (AiDifficulty) -> Unit = {}
) {
    when (rowIndex) {
        0 -> {
            val cur = selectablePresets.indexOf(settings.preset).takeIf { it >= 0 } ?: 3
            val next = (cur + delta + selectablePresets.size) % selectablePresets.size
            val preset = selectablePresets[next]
            onUpdateSettings(GraphicsSettings.forPreset(preset).copy(showFpsCounter = settings.showFpsCounter))
        }
        1 -> {
            val available = AiDifficulty.entries.filter { it.unlockedByDefault || isRelentlessUnlocked }
            val cur = available.indexOf(aiDifficulty).takeIf { it >= 0 } ?: 0
            val next = (cur + delta + available.size) % available.size
            onSelectAiDifficulty(available[next])
        }
        2 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                drawDistanceScale = stepClampedPercent(settings.drawDistanceScale, delta * 0.10f, 0.55f, 1.65f)
            )
        )
        3 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                detailDensity = stepClampedPercent(settings.detailDensity, delta * 0.10f, 0.40f, 1.40f)
            )
        )
        4 -> {
            val all = AntiAliasingMode.entries
            val next = (all.indexOf(settings.antiAliasing) + delta + all.size) % all.size
            onUpdateSettings(settings.copy(preset = GraphicsPreset.PERSONALIZADO, antiAliasing = all[next]))
        }
        5 -> {
            val all = ShadowQuality.entries
            val next = (all.indexOf(settings.shadowQuality) + delta + all.size) % all.size
            onUpdateSettings(settings.copy(preset = GraphicsPreset.PERSONALIZADO, shadowQuality = all[next]))
        }
        6 -> {
            val all = ReflectionQuality.entries
            val next = (all.indexOf(settings.reflectionQuality) + delta + all.size) % all.size
            onUpdateSettings(settings.copy(preset = GraphicsPreset.PERSONALIZADO, reflectionQuality = all[next]))
        }
        7 -> {
            val all = AtmosphereQuality.entries
            val next = (all.indexOf(settings.atmosphereQuality) + delta + all.size) % all.size
            onUpdateSettings(settings.copy(preset = GraphicsPreset.PERSONALIZADO, atmosphereQuality = all[next]))
        }
        8 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                particleDensity = stepClampedPercent(settings.particleDensity, delta * 0.15f, 0.25f, 1.50f)
            )
        )
        9 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                motionBlurEnabled = !settings.motionBlurEnabled
            )
        )
        10 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                motionBlurStrength = stepClampedPercent(settings.motionBlurStrength, delta * 0.15f, 0.0f, 1.25f)
            )
        )
        11 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                rearViewMirrorEnabled = !settings.rearViewMirrorEnabled
            )
        )
        12 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                resolutionScale = stepClampedPercent(settings.resolutionScale, delta * 0.05f, 0.65f, 1.25f)
            )
        )
        13 -> onUpdateSettings(
            settings.copy(
                preset = GraphicsPreset.PERSONALIZADO,
                bloomGlowStrength = stepClampedPercent(settings.bloomGlowStrength, delta * 0.15f, 0.0f, 1.40f)
            )
        )
        14 -> onUpdateSettings(settings.copy(showFpsCounter = !settings.showFpsCounter))
    }
}

@Composable
fun OptionsOverlay(
    settings: GraphicsSettings,
    aiDifficulty: AiDifficulty = AiDifficulty.INTERMEDIARIO,
    isRelentlessUnlocked: Boolean = false,
    audioSettings: AudioSettings = AudioSettings(),
    controlSettings: ControlSettings = ControlSettings(),
    powerUpSettings: PowerUpSettings = PowerUpSettings(),
    focusedRow: Int,
    onFocusRow: (Int) -> Unit,
    onUpdateSettings: (GraphicsSettings) -> Unit,
    onSelectAiDifficulty: (AiDifficulty) -> Unit = {},
    onUpdateAudioSettings: (AudioSettings) -> Unit = {},
    onUpdateControlSettings: (ControlSettings) -> Unit = {},
    onUpdatePowerUpSettings: (PowerUpSettings) -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(OptionsTab.GRAPHICS) }
    val listState = rememberLazyListState()
    LaunchedEffect(activeTab) {
        listState.scrollToItem(0)
    }
    LaunchedEffect(focusedRow, activeTab) {
        if (activeTab == OptionsTab.GRAPHICS) {
            val targetIdx = GRAPHICS_OPTION_ROWS.indexOf(focusedRow)
            if (targetIdx >= 0) {
                val visible = listState.layoutInfo.visibleItemsInfo
                val alreadyFullyVisible = visible.any {
                    it.index == targetIdx &&
                        it.offset >= listState.layoutInfo.viewportStartOffset &&
                        (it.offset + it.size) <= listState.layoutInfo.viewportEndOffset
                }
                if (!alreadyFullyVisible) {
                    listState.animateScrollToItem((targetIdx - 1).coerceAtLeast(0))
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AsphaltObsidian.copy(alpha = 0.86f))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        val panelShape = chamferShape(24f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 780.dp)
                .heightIn(max = 430.dp)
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
                            text = "OPÇÕES / ${activeTab.label}",
                            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.6.sp),
                            color = RaceAmber
                        )
                        Text(
                            text = when (activeTab) {
                                OptionsTab.SOUND -> "Controle de áudio e volume da corrida"
                                OptionsTab.GRAPHICS -> "Preset: ${settings.preset.label} • Alcance ${settings.effectiveDrawFarPlane().toInt()}m"
                                OptionsTab.DIFFICULTY -> "Dificuldade da IA: ${aiDifficulty.label}"
                                OptionsTab.CONTROLS -> "Vibração, sensibilidade e acelerador automático"
                                OptionsTab.POWER_UPS -> "Itens ativos no modo Combat Road"
                            },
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

            // 5 Category Tabs: Som | Gráficos | Dificuldade | Controle | Power-ups
            LazyRow(
                contentPadding = PaddingValues(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(OptionsTab.entries) { tab ->
                    val selected = tab == activeTab
                    val chipShape = chamferShape(10f)
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(chipShape)
                            .background(if (selected) RaceOrange else CarbonPanel)
                            .border(1.2.dp, if (selected) RaceAmber else SteelBorder, chipShape)
                            .clickable { activeTab = tab }
                            .testTag("options_tab_${tab.name.lowercase()}")
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = if (selected) AsphaltObsidian else TelemetrySubtle,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp
                            ),
                            color = if (selected) AsphaltObsidian else TelemetryWhite,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Active Tab Content
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (activeTab) {
                    OptionsTab.SOUND -> {
                        item {
                            OptionToggleRow(
                                label = "ÁUDIO DO JOGO",
                                enabled = audioSettings.soundEnabled,
                                isFocused = false,
                                testTag = "audio_enabled_toggle",
                                onToggle = {
                                    onUpdateAudioSettings(audioSettings.copy(soundEnabled = !audioSettings.soundEnabled))
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "VOLUME GERAL",
                                value = "${(audioSettings.masterVolume * 100).roundToInt()}%",
                                isFocused = false,
                                testTag = "audio_master_volume",
                                onStep = { d ->
                                    onUpdateAudioSettings(
                                        audioSettings.copy(masterVolume = stepClampedPercent(audioSettings.masterVolume, d * 0.10f, 0f, 1f))
                                    )
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "VOLUME DO MOTOR",
                                value = "${(audioSettings.engineVolume * 100).roundToInt()}%",
                                isFocused = false,
                                testTag = "audio_engine_volume",
                                onStep = { d ->
                                    onUpdateAudioSettings(
                                        audioSettings.copy(engineVolume = stepClampedPercent(audioSettings.engineVolume, d * 0.10f, 0f, 1f))
                                    )
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "EFEITOS SONOROS (SFX)",
                                value = "${(audioSettings.sfxVolume * 100).roundToInt()}%",
                                isFocused = false,
                                testTag = "audio_sfx_volume",
                                onStep = { d ->
                                    onUpdateAudioSettings(
                                        audioSettings.copy(sfxVolume = stepClampedPercent(audioSettings.sfxVolume, d * 0.10f, 0f, 1f))
                                    )
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "VOLUME DA MÚSICA",
                                value = "${(audioSettings.musicVolume * 100).roundToInt()}%",
                                isFocused = false,
                                testTag = "audio_music_volume",
                                onStep = { d ->
                                    onUpdateAudioSettings(
                                        audioSettings.copy(musicVolume = stepClampedPercent(audioSettings.musicVolume, d * 0.10f, 0f, 1f))
                                    )
                                }
                            )
                        }
                    }

                    OptionsTab.GRAPHICS -> {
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
                        item {
                            OptionStepperRow(
                                label = "DISTÂNCIA DE VISÃO",
                                value = "${(settings.drawDistanceScale * 100).roundToInt()}% (${settings.effectiveDrawFarPlane().toInt()}m)",
                                isFocused = focusedRow == 2,
                                testTag = "gfx_draw_distance",
                                onStep = { d ->
                                    onFocusRow(2)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 2, d, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "DENSIDADE DE DETALHES",
                                value = "${(settings.detailDensity * 100).roundToInt()}%",
                                isFocused = focusedRow == 3,
                                testTag = "gfx_detail_density",
                                onStep = { d ->
                                    onFocusRow(3)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 3, d, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "ANTI-SERRILHADO (AA)",
                                value = settings.antiAliasing.label,
                                isFocused = focusedRow == 4,
                                testTag = "gfx_aa_mode",
                                onStep = { d ->
                                    onFocusRow(4)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 4, d, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "QUALIDADE DE SOMBRAS",
                                value = settings.shadowQuality.label,
                                isFocused = focusedRow == 5,
                                testTag = "gfx_shadows",
                                onStep = { d ->
                                    onFocusRow(5)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 5, d, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "REFLEXOS DA PINTURA",
                                value = settings.reflectionQuality.label,
                                isFocused = focusedRow == 6,
                                testTag = "gfx_reflections",
                                onStep = { d ->
                                    onFocusRow(6)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 6, d, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "ATMOSFERA & NEBLINA",
                                value = settings.atmosphereQuality.label,
                                isFocused = focusedRow == 7,
                                testTag = "gfx_atmosphere",
                                onStep = { d ->
                                    onFocusRow(7)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 7, d, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "DENSIDADE DE PARTÍCULAS",
                                value = "${(settings.particleDensity * 100).roundToInt()}%",
                                isFocused = focusedRow == 8,
                                testTag = "gfx_particles",
                                onStep = { d ->
                                    onFocusRow(8)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 8, d, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionToggleRow(
                                label = "MOTION BLUR",
                                enabled = settings.motionBlurEnabled,
                                isFocused = focusedRow == 9,
                                testTag = "gfx_motion_blur_toggle",
                                onToggle = {
                                    onFocusRow(9)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 9, 1, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "FORÇA DO MOTION BLUR",
                                value = "${(settings.motionBlurStrength * 100).roundToInt()}%",
                                isFocused = focusedRow == 10,
                                testTag = "gfx_motion_blur_strength",
                                onStep = { d ->
                                    onFocusRow(10)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 10, d, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionToggleRow(
                                label = "RETROVISOR 3D AO VIVO",
                                enabled = settings.rearViewMirrorEnabled,
                                isFocused = focusedRow == 11,
                                testTag = "gfx_rear_mirror_toggle",
                                onToggle = {
                                    onFocusRow(11)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 11, 1, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "ESCALA DE RESOLUÇÃO",
                                value = "${(settings.resolutionScale * 100).roundToInt()}%",
                                isFocused = focusedRow == 12,
                                testTag = "gfx_res_scale",
                                onStep = { d ->
                                    onFocusRow(12)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 12, d, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "BRILHO / GLOW (BLOOM)",
                                value = "${(settings.bloomGlowStrength * 100).roundToInt()}%",
                                isFocused = focusedRow == 13,
                                testTag = "gfx_bloom",
                                onStep = { d ->
                                    onFocusRow(13)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 13, d, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                        item {
                            OptionToggleRow(
                                label = "CONTADOR DE FPS",
                                enabled = settings.showFpsCounter,
                                isFocused = focusedRow == 14,
                                testTag = "gfx_fps_toggle",
                                onToggle = {
                                    onFocusRow(14)
                                    adjustOptionRow(settings, aiDifficulty, isRelentlessUnlocked, 14, 1, onUpdateSettings, onSelectAiDifficulty)
                                }
                            )
                        }
                    }

                    OptionsTab.DIFFICULTY -> {
                        val available = AiDifficulty.entries.filter { it.unlockedByDefault || isRelentlessUnlocked }
                        items(available) { diff ->
                            val selected = diff == aiDifficulty
                            val accent = if (diff == AiDifficulty.IMPLACAVEL) Color(0xFFFF3B30) else SignalCyan
                            val shape = chamferShape(12f)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .clip(shape)
                                    .background(if (selected) accent.copy(alpha = 0.16f) else CarbonPanel)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) accent else SteelBorder, shape)
                                    .clickable { onSelectAiDifficulty(diff) }
                                    .testTag("options_diff_${diff.name.lowercase()}")
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = diff.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                                        color = if (selected) accent else TelemetryWhite
                                    )
                                    Text(
                                        text = diff.shortDesc,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TelemetrySubtle
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selecionado",
                                        tint = accent
                                    )
                                }
                            }
                        }
                        if (aiDifficulty == AiDifficulty.FACIL) {
                            item {
                                val shape = chamferShape(12f)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shape)
                                        .background(if (controlSettings.semiAutoAssist) SignalCyan.copy(alpha = 0.14f) else CarbonPanel)
                                        .border(
                                            width = if (controlSettings.semiAutoAssist) 1.5.dp else 1.dp,
                                            color = if (controlSettings.semiAutoAssist) SignalCyan else SteelBorder,
                                            shape = shape
                                        )
                                        .clickable {
                                            onUpdateControlSettings(
                                                controlSettings.copy(semiAutoAssist = !controlSettings.semiAutoAssist)
                                            )
                                        }
                                        .testTag("options_semi_condutor_toggle")
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(
                                            text = "SEMI-CONDUTOR (50%)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                                            color = if (controlSettings.semiAutoAssist) SignalCyan else TelemetryWhite
                                        )
                                        Text(
                                            text = "Abre e fecha curvas e freia antes delas. O seu controle sempre tem prioridade.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TelemetrySubtle
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(chamferShape(8f))
                                            .background(if (controlSettings.semiAutoAssist) SignalCyan else Color(0xFF1F2A36))
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (controlSettings.semiAutoAssist) "ON" else "OFF",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                            color = if (controlSettings.semiAutoAssist) AsphaltObsidian else TelemetrySubtle
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OptionsTab.CONTROLS -> {
                        item {
                            val shape = chamferShape(12f)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shape)
                                    .background(CarbonPanel)
                                    .border(1.dp, SteelBorder, shape)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "MODO DE DIREÇÃO",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                                    color = TelemetryWhite
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    com.example.showroom.engine.model.SteeringControlMode.entries.forEach { mode ->
                                        val selected = controlSettings.steeringMode == mode
                                        val chipShape = chamferShape(8f)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(chipShape)
                                                .background(if (selected) SignalCyan.copy(alpha = 0.22f) else Color(0xFF141B24))
                                                .border(
                                                    width = if (selected) 1.5.dp else 1.dp,
                                                    color = if (selected) SignalCyan else SteelBorder,
                                                    shape = chipShape
                                                )
                                                .clickable {
                                                    onUpdateControlSettings(controlSettings.copy(steeringMode = mode))
                                                }
                                                .testTag("ctrl_steering_mode_${mode.name.lowercase()}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (mode == com.example.showroom.engine.model.SteeringControlMode.JOYSTICK) "JOYSTICK" else "LATERAIS",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                                                color = if (selected) SignalCyan else TelemetrySubtle
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            OptionToggleRow(
                                label = "VIBRAÇÃO (CELULAR & JOYSTICK)",
                                enabled = controlSettings.vibrationEnabled,
                                isFocused = false,
                                testTag = "ctrl_vibration_toggle",
                                onToggle = {
                                    onUpdateControlSettings(controlSettings.copy(vibrationEnabled = !controlSettings.vibrationEnabled))
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "INTENSIDADE DA VIBRAÇÃO",
                                value = "${(controlSettings.vibrationStrength * 100).roundToInt()}%",
                                isFocused = false,
                                testTag = "ctrl_vibration_strength",
                                onStep = { d ->
                                    onUpdateControlSettings(
                                        controlSettings.copy(
                                            vibrationStrength = stepClampedPercent(controlSettings.vibrationStrength, d * 0.10f, 0.20f, 1.0f)
                                        )
                                    )
                                }
                            )
                        }
                        item {
                            OptionToggleRow(
                                label = "ACELERADOR AUTOMÁTICO",
                                enabled = controlSettings.autoThrottleDefault,
                                isFocused = false,
                                testTag = "ctrl_auto_throttle_toggle",
                                onToggle = {
                                    onUpdateControlSettings(controlSettings.copy(autoThrottleDefault = !controlSettings.autoThrottleDefault))
                                }
                            )
                        }
                        item {
                            OptionStepperRow(
                                label = "SENSIBILIDADE DA DIREÇÃO",
                                value = "${(controlSettings.steerSensitivity * 100).roundToInt()}%",
                                isFocused = false,
                                testTag = "ctrl_steer_sensitivity",
                                onStep = { d ->
                                    onUpdateControlSettings(
                                        controlSettings.copy(
                                            steerSensitivity = stepClampedPercent(controlSettings.steerSensitivity, d * 0.10f, 0.60f, 1.40f)
                                        )
                                    )
                                }
                            )
                        }
                    }

                    OptionsTab.POWER_UPS -> {
                        item {
                            OptionStepperRow(
                                label = "FREQUÊNCIA DE ITENS",
                                value = "${(powerUpSettings.spawnFrequency * 100).roundToInt()}%",
                                isFocused = false,
                                testTag = "pu_spawn_frequency",
                                onStep = { d ->
                                    onUpdatePowerUpSettings(
                                        powerUpSettings.copy(
                                            spawnFrequency = stepClampedPercent(powerUpSettings.spawnFrequency, d * 0.10f, 0.50f, 1.50f)
                                        )
                                    )
                                }
                            )
                        }
                        item {
                            OptionToggleRow(
                                label = "NITRO",
                                enabled = powerUpSettings.allowNitro,
                                isFocused = false,
                                testTag = "pu_toggle_nitro",
                                onToggle = { onUpdatePowerUpSettings(powerUpSettings.copy(allowNitro = !powerUpSettings.allowNitro)) }
                            )
                        }
                        item {
                            OptionToggleRow(
                                label = "MINA EXPLOSIVA",
                                enabled = powerUpSettings.allowMine,
                                isFocused = false,
                                testTag = "pu_toggle_mine",
                                onToggle = { onUpdatePowerUpSettings(powerUpSettings.copy(allowMine = !powerUpSettings.allowMine)) }
                            )
                        }
                        item {
                            OptionToggleRow(
                                label = "MANCHA DE ÓLEO",
                                enabled = powerUpSettings.allowOilSlick,
                                isFocused = false,
                                testTag = "pu_toggle_oil",
                                onToggle = { onUpdatePowerUpSettings(powerUpSettings.copy(allowOilSlick = !powerUpSettings.allowOilSlick)) }
                            )
                        }
                        item {
                            OptionToggleRow(
                                label = "DESCARGA DE ENERGIA",
                                enabled = powerUpSettings.allowEnergyBolt,
                                isFocused = false,
                                testTag = "pu_toggle_bolt",
                                onToggle = { onUpdatePowerUpSettings(powerUpSettings.copy(allowEnergyBolt = !powerUpSettings.allowEnergyBolt)) }
                            )
                        }
                        item {
                            OptionToggleRow(
                                label = "METRALHADORA",
                                enabled = powerUpSettings.allowMachineGun,
                                isFocused = false,
                                testTag = "pu_toggle_gun",
                                onToggle = { onUpdatePowerUpSettings(powerUpSettings.copy(allowMachineGun = !powerUpSettings.allowMachineGun)) }
                            )
                        }
                        item {
                            OptionToggleRow(
                                label = "SHELLSHOCK (ONDA ROXA)",
                                enabled = powerUpSettings.allowShellshock,
                                isFocused = false,
                                testTag = "pu_toggle_shellshock",
                                onToggle = { onUpdatePowerUpSettings(powerUpSettings.copy(allowShellshock = !powerUpSettings.allowShellshock)) }
                            )
                        }
                        item {
                            OptionToggleRow(
                                label = "REPARO",
                                enabled = powerUpSettings.allowRepair,
                                isFocused = false,
                                testTag = "pu_toggle_repair",
                                onToggle = { onUpdatePowerUpSettings(powerUpSettings.copy(allowRepair = !powerUpSettings.allowRepair)) }
                            )
                        }
                    }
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
    valueColor: Color = RaceAmber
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
