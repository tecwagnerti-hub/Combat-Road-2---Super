package com.example.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.example.showroom.ui.MotorsportDarkIndication

private val ApexDarkColorScheme = darkColorScheme(
    primary = RaceOrange,
    onPrimary = AsphaltObsidian,
    primaryContainer = RaceOrangeContainer,
    onPrimaryContainer = RaceAmber,
    secondary = SignalCyan,
    onSecondary = AsphaltObsidian,
    secondaryContainer = CarbonPanel,
    onSecondaryContainer = TelemetryWhite,
    tertiary = RaceAmber,
    onTertiary = AsphaltObsidian,
    background = AsphaltObsidian,
    onBackground = TelemetryWhite,
    surface = GarageDeepSlate,
    onSurface = TelemetryWhite,
    surfaceVariant = CarbonPanel,
    onSurfaceVariant = TelemetrySubtle,
    outline = SteelBorder,
    outlineVariant = SteelMuted,
    error = CrimsonAlert,
    onError = TelemetryWhite
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ApexDarkColorScheme,
        typography = Typography
    ) {
        CompositionLocalProvider(
            LocalIndication provides MotorsportDarkIndication,
            content = content
        )
    }
}
