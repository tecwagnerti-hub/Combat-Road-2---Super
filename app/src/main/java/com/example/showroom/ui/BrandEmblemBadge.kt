package com.example.showroom.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.showroom.engine.model.ShowroomCarId
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite

/**
 * Returns the generated 8-angle turnaround reference sheet drawable resource ID for a car,
 * or null if that legacy car has no turnaround sheet generated.
 */
@DrawableRes
fun carTurnaroundSheetResId(carId: ShowroomCarId): Int? = when (carId) {
    ShowroomCarId.FERATTI_488_GTX -> R.drawable.img_sheet_feratti_488_1798632071468
    ShowroomCarId.PORSCHA_911_RS -> R.drawable.img_sheet_porscha_911_1798632072300
    ShowroomCarId.JAGUARD_FTYPE_R -> R.drawable.img_sheet_jaguard_ftype_1798632073843
    ShowroomCarId.FERATTI_250_GTR -> R.drawable.img_sheet_feratti_250gto_1798632073762
    ShowroomCarId.MERCEDEZ_300_SLX -> R.drawable.img_sheet_mercedez_300sl_1798632076776
    ShowroomCarId.BMV_507_ROADSTER -> R.drawable.img_sheet_bmv_507_1798632078080
    else -> null
}

/**
 * Copyright-safe variant manufacturer emblems drawn procedurally with crisp vector geometry.
 */
@Composable
fun BrandEmblemBadge(
    carId: ShowroomCarId,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val strokeW = (w * 0.065f).coerceAtLeast(1.4f)

        when (carId) {
            ShowroomCarId.FORD_GT_2017 -> {
                // Forte Motorsport: metallic blue pill-oval + twin speed chevrons
                val ovalW = w * 0.96f
                val ovalH = h * 0.58f
                val tl = Offset(cx - ovalW * 0.5f, cy - ovalH * 0.5f)
                drawOval(color = Color(0xFF0B4F9E), topLeft = tl, size = Size(ovalW, ovalH))
                drawOval(color = Color(0xFFDCE4EE), topLeft = tl, size = Size(ovalW, ovalH), style = Stroke(strokeW))
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.62f)
                    lineTo(w * 0.36f, h * 0.38f)
                    lineTo(w * 0.66f, h * 0.38f)
                    lineTo(w * 0.62f, h * 0.46f)
                    lineTo(w * 0.43f, h * 0.46f)
                    lineTo(w * 0.41f, h * 0.52f)
                    lineTo(w * 0.58f, h * 0.52f)
                    lineTo(w * 0.55f, h * 0.59f)
                    lineTo(w * 0.38f, h * 0.59f)
                    lineTo(w * 0.36f, h * 0.62f)
                    close()
                }
                drawPath(p, color = Color(0xFFF6FBFF))
            }

            ShowroomCarId.AVENTADOR_SVJ -> {
                // Lambero Automobili: black/gold pentagon shield + geometric V-horns crest
                val shield = Path().apply {
                    moveTo(cx, h * 0.06f)
                    lineTo(w * 0.90f, h * 0.22f)
                    lineTo(w * 0.80f, h * 0.72f)
                    lineTo(cx, h * 0.95f)
                    lineTo(w * 0.20f, h * 0.72f)
                    lineTo(w * 0.10f, h * 0.22f)
                    close()
                }
                drawPath(shield, color = Color(0xFF101318))
                drawPath(shield, color = Color(0xFFE0B338), style = Stroke(strokeW))
                val horn = Path().apply {
                    moveTo(w * 0.24f, h * 0.34f)
                    lineTo(cx, h * 0.76f)
                    lineTo(w * 0.76f, h * 0.34f)
                    lineTo(w * 0.62f, h * 0.42f)
                    lineTo(cx, h * 0.58f)
                    lineTo(w * 0.38f, h * 0.42f)
                    close()
                }
                drawPath(horn, color = Color(0xFFF2C94C))
            }

            ShowroomCarId.VULCAN_GT3 -> {
                // Korsen Motorsport: dark hex + orange K slash
                val hex = Path().apply {
                    moveTo(cx, h * 0.06f)
                    lineTo(w * 0.90f, h * 0.28f)
                    lineTo(w * 0.90f, h * 0.72f)
                    lineTo(cx, h * 0.94f)
                    lineTo(w * 0.10f, h * 0.72f)
                    lineTo(w * 0.10f, h * 0.28f)
                    close()
                }
                drawPath(hex, color = Color(0xFF161A22))
                drawPath(hex, color = Color(0xFFE65319), style = Stroke(strokeW))
                drawLine(Color(0xFFFFB703), Offset(w * 0.36f, h * 0.26f), Offset(w * 0.36f, h * 0.74f), strokeWidth = w * 0.11f)
                drawLine(Color(0xFFE65319), Offset(w * 0.68f, h * 0.26f), Offset(w * 0.38f, h * 0.50f), strokeWidth = w * 0.10f)
                drawLine(Color(0xFFE65319), Offset(w * 0.42f, h * 0.48f), Offset(w * 0.70f, h * 0.74f), strokeWidth = w * 0.10f)
            }

            ShowroomCarId.MONZA_RS -> {
                // Valentino Corsa: crimson shield with silver checkered split
                val shield = Path().apply {
                    moveTo(w * 0.16f, h * 0.10f)
                    lineTo(w * 0.84f, h * 0.10f)
                    lineTo(w * 0.84f, h * 0.58f)
                    lineTo(cx, h * 0.94f)
                    lineTo(w * 0.16f, h * 0.58f)
                    close()
                }
                drawPath(shield, color = Color(0xFFB81D2A))
                drawPath(shield, color = Color(0xFFDCE3EB), style = Stroke(strokeW))
                drawRect(Color(0xFFDCE3EB), Offset(w * 0.34f, h * 0.26f), Size(w * 0.16f, h * 0.16f))
                drawRect(Color(0xFFDCE3EB), Offset(w * 0.50f, h * 0.42f), Size(w * 0.16f, h * 0.16f))
                drawRect(Color(0xFF14181E), Offset(w * 0.50f, h * 0.26f), Size(w * 0.16f, h * 0.16f))
                drawRect(Color(0xFF14181E), Offset(w * 0.34f, h * 0.42f), Size(w * 0.16f, h * 0.16f))
            }

            ShowroomCarId.TITAN_V8 -> {
                // Ironworks R&D: steel diamond crest with racing bar
                val diamond = Path().apply {
                    moveTo(cx, h * 0.08f)
                    lineTo(w * 0.94f, cy)
                    lineTo(cx, h * 0.92f)
                    lineTo(w * 0.06f, cy)
                    close()
                }
                drawPath(diamond, color = Color(0xFF28303B))
                drawPath(diamond, color = Color(0xFFAEB9C7), style = Stroke(strokeW))
                drawRect(Color(0xFFFF5E1A), Offset(w * 0.28f, h * 0.43f), Size(w * 0.44f, h * 0.14f))
                drawLine(Color(0xFFE6EEF5), Offset(cx, h * 0.22f), Offset(cx, h * 0.78f), strokeWidth = w * 0.08f)
            }

            ShowroomCarId.FERATTI_488_GTX,
            ShowroomCarId.FERATTI_250_GTR -> {
                // Feratti Corsa / Classico: variant yellow shield with tricolor crown & geometric soaring wing/crest
                val shield = Path().apply {
                    moveTo(w * 0.16f, h * 0.10f)
                    lineTo(w * 0.84f, h * 0.10f)
                    lineTo(w * 0.80f, h * 0.62f)
                    lineTo(cx, h * 0.95f)
                    lineTo(w * 0.20f, h * 0.62f)
                    close()
                }
                drawPath(shield, color = Color(0xFFF3C618))
                // Subtle tricolor top stripe bar
                val barY = h * 0.12f
                val barH = h * 0.10f
                drawRect(Color(0xFF009246), Offset(w * 0.18f, barY), Size(w * 0.21f, barH))
                drawRect(Color(0xFFF6F7F8), Offset(w * 0.39f, barY), Size(w * 0.22f, barH))
                drawRect(Color(0xFFCE2B37), Offset(w * 0.61f, barY), Size(w * 0.21f, barH))
                drawPath(shield, color = Color(0xFF15171C), style = Stroke(strokeW))
                // Abstract geometric winged crest (distinct from exact horse logo)
                val crest = Path().apply {
                    moveTo(w * 0.56f, h * 0.30f)
                    lineTo(w * 0.30f, h * 0.46f)
                    lineTo(w * 0.44f, h * 0.50f)
                    lineTo(w * 0.36f, h * 0.72f)
                    lineTo(w * 0.52f, h * 0.64f)
                    lineTo(w * 0.68f, h * 0.76f)
                    lineTo(w * 0.60f, h * 0.52f)
                    lineTo(w * 0.72f, h * 0.40f)
                    close()
                }
                drawPath(crest, color = Color(0xFF14161B))
            }

            ShowroomCarId.PORSCHA_911_RS -> {
                // Porscha Stuttgart: gold 4-quadrant shield with crimson/black stripes & center diamond
                val shield = Path().apply {
                    moveTo(w * 0.14f, h * 0.09f)
                    lineTo(w * 0.86f, h * 0.09f)
                    lineTo(w * 0.82f, h * 0.62f)
                    lineTo(cx, h * 0.94f)
                    lineTo(w * 0.18f, h * 0.62f)
                    close()
                }
                drawPath(shield, color = Color(0xFFDDA828))
                // Top-left & bottom-right dark bars
                drawRect(Color(0xFF191C22), Offset(w * 0.18f, h * 0.20f), Size(w * 0.31f, h * 0.09f))
                drawRect(Color(0xFF191C22), Offset(w * 0.18f, h * 0.35f), Size(w * 0.31f, h * 0.09f))
                // Top-right & bottom-left crimson motorsport stripes
                drawRect(Color(0xFFC81E2B), Offset(w * 0.51f, h * 0.14f), Size(w * 0.31f, h * 0.12f))
                drawRect(Color(0xFF191C22), Offset(w * 0.51f, h * 0.32f), Size(w * 0.31f, h * 0.12f))
                drawRect(Color(0xFFC81E2B), Offset(w * 0.24f, h * 0.50f), Size(w * 0.25f, h * 0.12f))
                drawRect(Color(0xFF191C22), Offset(w * 0.51f, h * 0.52f), Size(w * 0.25f, h * 0.12f))
                drawPath(shield, color = Color(0xFF121418), style = Stroke(strokeW))
                // Center crimson diamond
                val inner = Path().apply {
                    moveTo(cx, h * 0.32f)
                    lineTo(w * 0.62f, h * 0.50f)
                    lineTo(cx, h * 0.68f)
                    lineTo(w * 0.38f, h * 0.50f)
                    close()
                }
                drawPath(inner, color = Color(0xFFF3C618))
                drawPath(inner, color = Color(0xFF14161B), style = Stroke(strokeW * 0.7f))
            }

            ShowroomCarId.JAGUARD_FTYPE_R -> {
                // Jaguard Britain: British Racing Green chrome oval with stylized leaping feline chevron
                val ovalW = w * 0.96f
                val ovalH = h * 0.56f
                val tl = Offset(cx - ovalW * 0.5f, cy - ovalH * 0.5f)
                drawOval(color = Color(0xFF134B32), topLeft = tl, size = Size(ovalW, ovalH))
                drawOval(color = Color(0xFFD5DEE8), topLeft = tl, size = Size(ovalW, ovalH), style = Stroke(strokeW))
                val cat = Path().apply {
                    moveTo(w * 0.20f, h * 0.58f)
                    lineTo(w * 0.42f, h * 0.42f)
                    lineTo(w * 0.68f, h * 0.36f)
                    lineTo(w * 0.80f, h * 0.42f)
                    lineTo(w * 0.68f, h * 0.46f)
                    lineTo(w * 0.76f, h * 0.58f)
                    lineTo(w * 0.58f, h * 0.50f)
                    lineTo(w * 0.34f, h * 0.56f)
                    lineTo(w * 0.24f, h * 0.64f)
                    close()
                }
                drawPath(cat, color = Color(0xFFE6EEF5))
            }

            ShowroomCarId.MERCEDEZ_300_SLX -> {
                // Mercedez Werks: brushed silver ring with a distinctive 4-POINTED compass star (variant!)
                val r = w * 0.44f
                drawCircle(color = Color(0xFF161A20), radius = r, center = Offset(cx, cy))
                drawCircle(color = Color(0xFFD2DBE6), radius = r, center = Offset(cx, cy), style = Stroke(strokeW * 1.15f))
                val innerR = r * 0.22f
                val tipR = r * 0.88f
                val star = Path().apply {
                    moveTo(cx, cy - tipR)
                    lineTo(cx + innerR * 0.7f, cy - innerR * 0.7f)
                    lineTo(cx + tipR, cy)
                    lineTo(cx + innerR * 0.7f, cy + innerR * 0.7f)
                    lineTo(cx, cy + tipR)
                    lineTo(cx - innerR * 0.7f, cy + innerR * 0.7f)
                    lineTo(cx - tipR, cy)
                    lineTo(cx - innerR * 0.7f, cy - innerR * 0.7f)
                    close()
                }
                drawPath(star, color = Color(0xFFEAF0F7))
                drawCircle(color = Color(0xFF9EAAB8), radius = innerR * 0.42f, center = Offset(cx, cy))
            }

            ShowroomCarId.BMV_507_ROADSTER -> {
                // BMV Bavaria: dark chrome ring with 4 DIAGONAL blue/ivory sectors rotated 45° (variant!)
                val r = w * 0.44f
                drawCircle(color = Color(0xFF101318), radius = r, center = Offset(cx, cy))
                drawCircle(color = Color(0xFFDCE3EB), radius = r, center = Offset(cx, cy), style = Stroke(strokeW * 1.05f))
                val ir = r * 0.68f
                val tl = Offset(cx - ir, cy - ir)
                val sz = Size(ir * 2f, ir * 2f)
                drawArc(color = Color(0xFF1E78C8), startAngle = -135f, sweepAngle = 90f, useCenter = true, topLeft = tl, size = sz)
                drawArc(color = Color(0xFFF0EDE5), startAngle = -45f, sweepAngle = 90f, useCenter = true, topLeft = tl, size = sz)
                drawArc(color = Color(0xFF1E78C8), startAngle = 45f, sweepAngle = 90f, useCenter = true, topLeft = tl, size = sz)
                drawArc(color = Color(0xFFF0EDE5), startAngle = 135f, sweepAngle = 90f, useCenter = true, topLeft = tl, size = sz)
                drawCircle(color = Color(0xFFDCE3EB), radius = ir, center = Offset(cx, cy), style = Stroke(strokeW * 0.65f))
            }

            ShowroomCarId.KORSEN_V10_LM -> {
                val poly = Path().apply {
                    moveTo(cx, h * 0.08f)
                    lineTo(w * 0.88f, h * 0.30f)
                    lineTo(w * 0.74f, h * 0.88f)
                    lineTo(cx, h * 0.96f)
                    lineTo(w * 0.26f, h * 0.88f)
                    lineTo(w * 0.12f, h * 0.30f)
                    close()
                }
                drawPath(poly, color = Color(0xFF0E1B33))
                drawPath(poly, color = Color(0xFF38BDF8), style = Stroke(strokeW * 1.1f))
                drawLine(color = Color(0xFFFF5E1A), start = Offset(w * 0.28f, h * 0.68f), end = Offset(cx, h * 0.28f), strokeWidth = strokeW * 1.8f)
                drawLine(color = Color(0xFF38BDF8), start = Offset(w * 0.72f, h * 0.68f), end = Offset(cx, h * 0.28f), strokeWidth = strokeW * 1.8f)
            }
        }
    }
}

/**
 * Fullscreen dark studio dialog displaying the generated 8-angle turnaround reference sheet
 * for the selected car using Coil 2 AsyncImage (with LocalInspectionMode-safe placeholder/error).
 */
@Composable
fun TurnaroundSheetDialog(
    carId: ShowroomCarId,
    onDismiss: () -> Unit
) {
    val sheetResId = carTurnaroundSheetResId(carId) ?: return
    val isPreview = LocalInspectionMode.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AsphaltObsidian.copy(alpha = 0.94f))
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 900.dp)
                    .clip(chamferShape(18f))
                    .background(CarbonPanelGlass)
                    .border(1.dp, SteelBorder, chamferShape(18f))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BrandEmblemBadge(carId = carId, size = 34.dp)
                        Column {
                            Text(
                                text = carId.displayName,
                                style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.4.sp),
                                color = TelemetryWhite
                            )
                            Text(
                                text = stringResource(
                                    R.string.turnaround_sheet_subtitle,
                                    carId.manufacturer,
                                    carId.year
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = RaceAmber
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("turnaround_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = TelemetryWhite
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .clip(chamferShape(12f))
                        .background(Color(0xFF0E1218))
                        .border(1.dp, SteelBorder.copy(alpha = 0.6f), chamferShape(12f)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = sheetResId,
                        contentDescription = stringResource(R.string.cd_turnaround_sheet, carId.displayName),
                        placeholder = if (isPreview) painterResource(sheetResId) else null,
                        error = if (isPreview) painterResource(sheetResId) else null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .testTag("turnaround_sheet_image")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.turnaround_sheet_caption),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TelemetrySubtle
                )
            }
        }
    }
}
