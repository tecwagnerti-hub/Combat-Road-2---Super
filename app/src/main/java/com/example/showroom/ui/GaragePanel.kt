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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SettingsInputComponent
import androidx.compose.material.icons.filled.WindPower
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.DecalStyle
import com.example.showroom.engine.model.GarageLightingPreset
import com.example.showroom.engine.model.PaintSwatch
import com.example.showroom.engine.model.RimStyle
import com.example.showroom.engine.model.SHOWROOM_PAINTS
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SkirtStyle
import com.example.showroom.engine.model.SpoilerStyle
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanel
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite

@Composable
fun GarageCustomizationPanel(
    carBuild: CarBuildConfig,
    activeTab: GarageTab,
    focusedRow: Int = -1, // 0=tabs, 1=items
    onSelectTab: (GarageTab) -> Unit,
    onSelectCar: (ShowroomCarId) -> Unit,
    onSelectPaint: (PaintSwatch) -> Unit,
    onSelectRim: (RimStyle) -> Unit,
    onSelectSpoiler: (SpoilerStyle) -> Unit,
    onSelectSkirt: (SkirtStyle) -> Unit = {},
    onSelectDecal: (DecalStyle) -> Unit = {},
    onSelectLighting: (GarageLightingPreset) -> Unit,
    onViewSheet: (ShowroomCarId) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabListState = rememberLazyListState()
    val carsListState = rememberLazyListState()
    val paintListState = rememberLazyListState()
    LaunchedEffect(activeTab) {
        tabListState.animateScrollToItem(GarageTab.entries.indexOf(activeTab).coerceAtLeast(0))
    }
    LaunchedEffect(carBuild.carId) {
        carsListState.animateScrollToItem(ShowroomCarId.entries.indexOf(carBuild.carId).coerceAtLeast(0))
    }
    LaunchedEffect(carBuild.paint.id) {
        val idx = SHOWROOM_PAINTS.indexOfFirst { it.id == carBuild.paint.id }
        if (idx >= 0) paintListState.animateScrollToItem(idx)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CarbonPanelGlass)
            .border(width = 1.dp, color = SteelBorder.copy(alpha = 0.8f))
            .navigationBarsPadding()
            .padding(top = 6.dp, bottom = 14.dp)
    ) {
        // Header strip with Back button & active vehicle label
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("garage_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = TelemetryWhite
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.action_garage),
                        style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.8.sp),
                        color = RaceAmber
                    )
                    Text(
                        text = "${carBuild.carId.displayName} • ${carBuild.paint.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TelemetrySubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (carTurnaroundSheetResId(carBuild.carId) != null) {
                    val btnShape = chamferShape(10f)
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(btnShape)
                            .background(CarbonPanel)
                            .border(1.dp, RaceAmber.copy(alpha = 0.7f), btnShape)
                            .clickable { onViewSheet(carBuild.carId) }
                            .testTag("garage_turnaround_button")
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GridView,
                            contentDescription = null,
                            tint = RaceAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_turnaround_sheet),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TelemetryWhite
                            ),
                            maxLines = 1
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(chamferShape(10f))
                        .background(RaceOrange.copy(alpha = 0.16f))
                        .border(1.dp, RaceOrange.copy(alpha = 0.6f), chamferShape(10f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${carBuild.carId.horsepower} CV",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = RaceAmber
                        )
                    )
                }
            }
        }

        // Category Tabs
        LazyRow(
            state = tabListState,
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            items(GarageTab.entries) { tab ->
                val selected = tab == activeTab
                val isFocused = focusedRow == 0 && selected
                val icon = when (tab) {
                    GarageTab.CARS -> Icons.Filled.DirectionsCar
                    GarageTab.PAINT -> Icons.Filled.Palette
                    GarageTab.RIMS -> Icons.Filled.SettingsInputComponent
                    GarageTab.AERO -> Icons.Filled.WindPower
                    GarageTab.SKIRTS -> Icons.Filled.Layers
                    GarageTab.DECALS -> Icons.Filled.AutoAwesome
                    GarageTab.LIGHTING -> Icons.Filled.Flare
                }
                val shape = chamferShape(12f)
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(shape)
                        .background(if (selected) RaceOrange else CarbonPanel)
                        .border(if (isFocused) 2.5.dp else 1.dp, if (isFocused) TelemetryWhite else if (selected) RaceAmber else SteelBorder, shape)
                        .clickable { onSelectTab(tab) }
                        .testTag("garage_tab_${tab.name.lowercase()}")
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) AsphaltObsidian else TelemetrySubtle,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = if (selected) AsphaltObsidian else TelemetryWhite,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Dynamic Tab Content
        when (activeTab) {
            GarageTab.CARS -> {
                LazyRow(
                    state = carsListState,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(ShowroomCarId.entries) { car ->
                        val selected = car == carBuild.carId
                        val isFocused = focusedRow == 1 && selected
                        val shape = chamferShape(16f)
                        Column(
                            modifier = Modifier
                                .width(184.dp)
                                .clip(shape)
                                .background(if (selected) RaceOrange.copy(alpha = 0.22f) else CarbonPanel)
                                .border(if (isFocused) 2.5.dp else 1.5.dp, if (isFocused) TelemetryWhite else if (selected) RaceOrange else SteelBorder, shape)
                                .clickable { onSelectCar(car) }
                                .testTag("car_option_${car.name.lowercase()}")
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = car.carClass,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) RaceAmber else TelemetrySubtle,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                BrandEmblemBadge(carId = car, size = 24.dp)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = car.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TelemetryWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${car.horsepower} CV • ${car.topSpeedKmh} km/h",
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetrySubtle
                            )
                        }
                    }
                }
            }
            GarageTab.PAINT -> {
                LazyRow(
                    state = paintListState,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(SHOWROOM_PAINTS) { swatch ->
                        val selected = swatch.id == carBuild.paint.id
                        val isFocused = focusedRow == 1 && selected
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onSelectPaint(swatch) }
                                .testTag("paint_${swatch.id}")
                                .padding(horizontal = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(swatch.hex.toInt() or 0xFF000000.toInt()))
                                    .border(
                                        width = if (isFocused) 3.5.dp else if (selected) 3.dp else 1.5.dp,
                                        color = if (isFocused) TelemetryWhite else if (selected) RaceAmber else SteelBorder,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = swatch.label,
                                        tint = if (swatch.hex == 0xFFDCE3EB || swatch.hex == 0xFFE8E2D5 || swatch.hex == 0xFFB8C2CE || swatch.hex == 0xFFF0B814) AsphaltObsidian else TelemetryWhite,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = swatch.label.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) RaceAmber else TelemetrySubtle,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            GarageTab.RIMS -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(RimStyle.entries) { rim ->
                        OptionChipCard(
                            title = rim.label,
                            subtitle = when (rim) {
                                RimStyle.SPLIT_FIVE -> "Liga leve • Prata"
                                RimStyle.TURBOFAN -> "Aero Carbono"
                                RimStyle.DEEP_MESH -> "Dourado Clássico"
                                RimStyle.BBS_MESH -> "Y-Spoke Champanhe"
                                RimStyle.TE37_SIX -> "Forjada Bronze"
                                RimStyle.CENTERLOCK_GT3 -> "Mono-porca Preto"
                                RimStyle.TURBINE_AERO -> "Aletas Esportivas"
                                RimStyle.DEEP_DISH_FIVE -> "Borda Cromada"
                            },
                            selected = rim == carBuild.rimStyle,
                            onClick = { onSelectRim(rim) },
                            testTag = "rim_${rim.name.lowercase()}"
                        )
                    }
                }
            }
            GarageTab.AERO -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(SpoilerStyle.entries) { spoiler ->
                        OptionChipCard(
                            title = spoiler.label,
                            subtitle = when (spoiler) {
                                SpoilerStyle.GT_WING -> "Alta carga downforce"
                                SpoilerStyle.DUCKTAIL -> "Equilíbrio de pista"
                                SpoilerStyle.CLEAN_LIP -> "Velocidade final"
                                SpoilerStyle.SWAN_NECK -> "Montagem superior"
                                SpoilerStyle.TIME_ATTACK -> "Máxima aderência"
                                SpoilerStyle.WHALE_TAIL -> "Clássico Turbo"
                                SpoilerStyle.LOW_CARBON_BLADE -> "Discreto • Carbono"
                                SpoilerStyle.TWIN_PLANE_GT -> "Duplo plano GT"
                            },
                            selected = spoiler == carBuild.spoilerStyle,
                            onClick = { onSelectSpoiler(spoiler) },
                            testTag = "spoiler_${spoiler.name.lowercase()}"
                        )
                    }
                }
            }
            GarageTab.SKIRTS -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(SkirtStyle.entries) { skirt ->
                        OptionChipCard(
                            title = skirt.label,
                            subtitle = when (skirt) {
                                SkirtStyle.NONE -> "Original de fábrica"
                                SkirtStyle.STREET -> "Acabamento limpo"
                                SkirtStyle.CARBON_GT -> "Lâmina + barbatana"
                                SkirtStyle.WIDE_AERO -> "Widebody de pista"
                            },
                            selected = skirt == carBuild.skirtStyle,
                            onClick = { onSelectSkirt(skirt) },
                            testTag = "skirt_${skirt.name.lowercase()}"
                        )
                    }
                }
            }
            GarageTab.DECALS -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(DecalStyle.entries) { decal ->
                        OptionChipCard(
                            title = decal.label,
                            subtitle = when (decal) {
                                DecalStyle.NONE -> "Pintura pura"
                                DecalStyle.DUAL_STRIPS -> "Capô e teto"
                                DecalStyle.SIDE_BOLT -> "Gráfico agressivo"
                                DecalStyle.APEX_CHEVRON -> "Listras triplas"
                                DecalStyle.CHECKER_TAIL -> "Bandeira lateral"
                            },
                            selected = decal == carBuild.decalStyle,
                            onClick = { onSelectDecal(decal) },
                            testTag = "decal_${decal.name.lowercase()}"
                        )
                    }
                }
            }
            GarageTab.LIGHTING -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(GarageLightingPreset.entries) { preset ->
                        val selected = preset == carBuild.lighting
                        val shape = chamferShape(16f)
                        Row(
                            modifier = Modifier
                                .height(64.dp)
                                .clip(shape)
                                .background(if (selected) RaceOrange.copy(alpha = 0.22f) else CarbonPanel)
                                .border(1.5.dp, if (selected) RaceOrange else SteelBorder, shape)
                                .clickable { onSelectLighting(preset) }
                                .testTag("lighting_${preset.name.lowercase()}")
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.ringGlowHex.toInt() or 0xFF000000.toInt()))
                                    .border(1.dp, TelemetryWhite.copy(alpha = 0.5f), CircleShape)
                            )
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) RaceAmber else TelemetryWhite,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionChipCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = chamferShape(16f)
    Column(
        modifier = Modifier
            .width(156.dp)
            .clip(shape)
            .background(if (selected) RaceOrange.copy(alpha = 0.22f) else CarbonPanel)
            .border(1.5.dp, if (selected) RaceOrange else SteelBorder, shape)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) RaceAmber else TelemetryWhite,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = TelemetrySubtle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
