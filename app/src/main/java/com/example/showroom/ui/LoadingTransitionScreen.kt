package com.example.showroom.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite

enum class LoadingSituation(
    val title: String,
    val subtitle: String,
    val imageResId: Int,
    val tip: String,
    val accentHex: Long
) {
    GARAGE_STARTUP(
        title = "APEX GARAGE",
        subtitle = "PREPARANDO SHOWROOM 3D",
        imageResId = R.drawable.img_load_pack_race_1798647312435,
        tip = "Use a garagem para personalizar pintura, rodas e aerofólio antes de ir à pista.",
        accentHex = 0xFFFF5E1A
    ),
    CLASSIC_RACE(
        title = "INTERLAGOS GP",
        subtitle = "CARREGANDO CORRIDA",
        imageResId = R.drawable.img_load_pack_race_1798647312435,
        tip = "Em alta velocidade o carro fica mais pesado — antecipe as entradas de curva.",
        accentHex = 0xFFFF9F1C
    ),
    COMBAT_ROAD(
        title = "COMBAT ROAD",
        subtitle = "ZONA DE COMBATE ATIVA",
        imageResId = R.drawable.img_load_combat_explosion_1798647312444,
        tip = "Deslize em qualquer lugar da tela: lados trocam slot, cima atira à frente, baixo atrás.",
        accentHex = 0xFF22D3EE
    ),
    RESTARTING(
        title = "REINICIANDO",
        subtitle = "RESETANDO PISTA E VEÍCULOS",
        imageResId = R.drawable.img_load_crash_drama_1798647312024,
        tip = "Pegue os ícones brilhantes na pista — o nitro recarrega muito devagar sem pickup!",
        accentHex = 0xFFFF5E1A
    ),
    EXIT_TO_GARAGE(
        title = "RETORNANDO",
        subtitle = "LIBERANDO MEMÓRIA DA CORRIDA",
        imageResId = R.drawable.img_load_crash_drama_1798647312024,
        tip = "Na garagem você pode inspecionar todos os ângulos de cada máquina.",
        accentHex = 0xFFFF9F1C
    )
}

@Composable
fun LoadingTransitionScreen(
    situation: LoadingSituation,
    progress: Float,
    stageLabel: String,
    modifier: Modifier = Modifier
) {
    val accent = Color(situation.accentHex)
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = 220),
        label = "loading_bar"
    )
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(situation.imageResId)
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AsphaltObsidian)
            .testTag("loading_transition_screen")
    ) {
        // Fullscreen cinematic race / explosion / crash artwork decoded asynchronously via Coil 2
        AsyncImage(
            model = situation.imageResId,
            contentDescription = situation.title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Modern GRID 2 dramatic dark vignette & lower gradient scrim for razor-sharp readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to AsphaltObsidian.copy(alpha = 0.62f),
                            0.35f to AsphaltObsidian.copy(alpha = 0.16f),
                            0.68f to AsphaltObsidian.copy(alpha = 0.68f),
                            1.0f to AsphaltObsidian.copy(alpha = 0.96f)
                        )
                    )
                )
        )

        // Subtle left-to-right motorsport accent strip along bottom edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .height(3.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(accent, RaceAmber, Color.Transparent)
                    )
                )
        )

        // Top-left situation badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 24.dp, top = 16.dp)
                .clip(slantButtonShape(14f))
                .background(CarbonPanelGlass.copy(alpha = 0.88f))
                .border(1.2.dp, accent.copy(alpha = 0.85f), slantButtonShape(14f))
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Text(
                text = situation.subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp
                ),
                color = accent
            )
        }

        // Bottom modern GRID 2 loading telemetry block
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = situation.title,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 34.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.2.sp
                        ),
                        color = TelemetryWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = situation.tip,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            letterSpacing = 0.3.sp
                        ),
                        color = TelemetrySubtle
                    )
                }

                Spacer(modifier = Modifier.width(20.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${(smoothProgress * 100).toInt()}%",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent
                    )
                    Text(
                        text = stageLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = TelemetryWhite.copy(alpha = 0.85f)
                    )
                }
            }

            // Sharp chamfered modern GRID 2 progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(slantButtonShape(8f))
                    .background(CarbonPanelGlass.copy(alpha = 0.92f))
                    .border(1.dp, SteelBorder, slantButtonShape(8f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(smoothProgress)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(RaceOrange, accent, SignalCyan.copy(alpha = if (situation == LoadingSituation.COMBAT_ROAD) 1f else 0.7f))
                            )
                        )
                )
            }
        }
    }
}
