package com.example.showroom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.showroom.update.AvailableUpdate
import com.example.showroom.update.UpdateUiState
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite
import com.example.ui.theme.TrackGreen
import java.io.File
import java.util.Locale

private fun formatMegabytes(bytes: Long): String {
    val mb = bytes / (1024f * 1024f)
    return String.format(Locale.US, "%.1f MB", mb)
}

private fun sanitizeNotes(raw: String): String {
    return raw
        .lines()
        .map { line ->
            line
                .trim()
                .removePrefix("### ")
                .removePrefix("## ")
                .removePrefix("# ")
                .replace("**", "")
                .replace("`", "")
        }
        .filter { it.isNotBlank() && !it.startsWith("Arquivo:") }
        .take(10)
        .joinToString("\n")
}

@Composable
fun UpdateDialogOverlay(
    state: UpdateUiState,
    onUpdateNow: (AvailableUpdate) -> Unit,
    onIgnore: (AvailableUpdate) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onInstallReady: (AvailableUpdate, File) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state !is UpdateUiState.Idle,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AsphaltObsidian.copy(alpha = 0.78f))
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            when (state) {
                is UpdateUiState.Idle -> Unit
                is UpdateUiState.Available -> AvailableCard(
                    update = state.update,
                    onUpdateNow = { onUpdateNow(state.update) },
                    onIgnore = { onIgnore(state.update) }
                )
                is UpdateUiState.Downloading -> DownloadingCard(
                    state = state,
                    onCancel = onCancelDownload
                )
                is UpdateUiState.NeedsInstallPermission -> PermissionCard(
                    update = state.update,
                    onOpenSettings = onOpenPermissionSettings,
                    onIgnore = { onIgnore(state.update) }
                )
                is UpdateUiState.ReadyToInstall -> ReadyCard(
                    update = state.update,
                    onInstall = { onInstallReady(state.update, state.apkFile) },
                    onDismiss = onDismiss
                )
                is UpdateUiState.Error -> ErrorCard(
                    state = state,
                    onRetry = { onUpdateNow(state.update) },
                    onDismiss = onDismiss
                )
            }
        }
    }
}

@Composable
private fun UpdateCardContainer(
    accentColor: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .clip(chamferShape(22f))
            .background(CarbonPanelGlass)
            .border(1.5.dp, accentColor, chamferShape(22f))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        content()
    }
}

@Composable
private fun AvailableCard(
    update: AvailableUpdate,
    onUpdateNow: () -> Unit,
    onIgnore: () -> Unit
) {
    val notes = sanitizeNotes(update.releaseNotes)
    UpdateCardContainer(accentColor = RaceOrange) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(slantButtonShape(12f))
                    .background(RaceOrange.copy(alpha = 0.22f))
                    .border(1.dp, RaceOrange, slantButtonShape(12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = null,
                    tint = RaceAmber,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.update_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    ),
                    color = RaceAmber
                )
                Text(
                    text = stringResource(R.string.update_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TelemetrySubtle
                )
            }
            if (update.sizeBytes > 0L) {
                Box(
                    modifier = Modifier
                        .clip(slantButtonShape(10f))
                        .background(AsphaltObsidian.copy(alpha = 0.8f))
                        .border(1.dp, SteelBorder, slantButtonShape(10f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = formatMegabytes(update.sizeBytes),
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 10.sp,
                        color = SignalCyan
                    )
                }
            }
        }

        Text(
            text = stringResource(
                R.string.update_version_compare,
                BuildConfig.VERSION_NAME,
                BuildConfig.VERSION_CODE,
                update.versionName,
                if (update.buildNumber > 0) update.buildNumber else BuildConfig.VERSION_CODE + 1
            ),
            fontFamily = JetBrainsMonoFont,
            fontSize = 11.sp,
            color = TelemetryWhite
        )

        if (notes.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 112.dp)
                    .clip(chamferShape(12f))
                    .background(AsphaltObsidian.copy(alpha = 0.72f))
                    .border(1.dp, SteelBorder.copy(alpha = 0.75f), chamferShape(12f))
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                    color = TelemetrySubtle
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MotorsportSecondaryButton(
                text = stringResource(R.string.update_action_ignore),
                icon = Icons.Filled.Close,
                onClick = onIgnore,
                testTag = "update_ignore_button",
                modifier = Modifier.weight(1f)
            )
            MotorsportPrimaryButton(
                text = stringResource(R.string.update_action_now),
                icon = Icons.Filled.Download,
                onClick = onUpdateNow,
                testTag = "update_confirm_button",
                modifier = Modifier.weight(1.25f)
            )
        }
    }
}

@Composable
private fun DownloadingCard(
    state: UpdateUiState.Downloading,
    onCancel: () -> Unit
) {
    val pct = (state.progress * 100f).toInt().coerceIn(0, 100)
    UpdateCardContainer(accentColor = SignalCyan) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.update_downloading_title),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                ),
                color = SignalCyan
            )
            Text(
                text = "$pct%",
                fontFamily = JetBrainsMonoFont,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TelemetryWhite
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(slantButtonShape(8f))
                .background(SteelBorder.copy(alpha = 0.45f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(state.progress.coerceIn(0.02f, 1f))
                    .fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(RaceOrange, SignalCyan)))
            )
        }

        val progressLabel = if (state.totalBytes > 0L) {
            "${formatMegabytes(state.downloadedBytes)} / ${formatMegabytes(state.totalBytes)}"
        } else {
            formatMegabytes(state.downloadedBytes)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "v${state.update.versionName} • $progressLabel",
                fontFamily = JetBrainsMonoFont,
                fontSize = 11.sp,
                color = TelemetrySubtle
            )
            MotorsportSecondaryButton(
                text = stringResource(R.string.update_action_cancel),
                icon = Icons.Filled.Close,
                onClick = onCancel,
                testTag = "update_cancel_button"
            )
        }
    }
}

@Composable
private fun PermissionCard(
    update: AvailableUpdate,
    onOpenSettings: () -> Unit,
    onIgnore: () -> Unit
) {
    UpdateCardContainer(accentColor = RaceAmber) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = RaceAmber,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = stringResource(R.string.update_permission_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = RaceAmber
            )
        }
        Text(
            text = stringResource(R.string.update_permission_message),
            style = MaterialTheme.typography.bodySmall,
            color = TelemetryWhite
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MotorsportSecondaryButton(
                text = stringResource(R.string.update_action_ignore),
                icon = Icons.Filled.Close,
                onClick = onIgnore,
                testTag = "update_permission_ignore_button",
                modifier = Modifier.weight(1f)
            )
            MotorsportPrimaryButton(
                text = stringResource(R.string.update_action_permission),
                icon = Icons.Filled.Security,
                onClick = onOpenSettings,
                testTag = "update_permission_button",
                modifier = Modifier.weight(1.2f)
            )
        }
    }
}

@Composable
private fun ReadyCard(
    update: AvailableUpdate,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    UpdateCardContainer(accentColor = TrackGreen) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.InstallMobile,
                contentDescription = null,
                tint = TrackGreen,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = stringResource(R.string.update_ready_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = TrackGreen
            )
        }
        Text(
            text = stringResource(R.string.update_ready_message),
            style = MaterialTheme.typography.bodySmall,
            color = TelemetryWhite
        )
        Text(
            text = "v${update.versionName}" + if (update.buildNumber > 0) " • Build ${update.buildNumber}" else "",
            fontFamily = JetBrainsMonoFont,
            fontSize = 11.sp,
            color = TelemetrySubtle
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MotorsportSecondaryButton(
                text = stringResource(R.string.update_action_close),
                icon = Icons.Filled.Close,
                onClick = onDismiss,
                testTag = "update_ready_close_button",
                modifier = Modifier.weight(1f)
            )
            MotorsportPrimaryButton(
                text = stringResource(R.string.update_action_install),
                icon = Icons.Filled.InstallMobile,
                onClick = onInstall,
                testTag = "update_install_button",
                modifier = Modifier.weight(1.3f)
            )
        }
    }
}

@Composable
private fun ErrorCard(
    state: UpdateUiState.Error,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    UpdateCardContainer(accentColor = CrimsonAlert) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = CrimsonAlert,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = stringResource(R.string.update_error_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = CrimsonAlert
            )
        }
        Text(
            text = stringResource(
                if (state.isInstallerError) R.string.update_error_installer else R.string.update_error_download
            ),
            style = MaterialTheme.typography.bodySmall,
            color = TelemetryWhite
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MotorsportSecondaryButton(
                text = stringResource(R.string.update_action_close),
                icon = Icons.Filled.Close,
                onClick = onDismiss,
                testTag = "update_error_close_button",
                modifier = Modifier.weight(1f)
            )
            MotorsportPrimaryButton(
                text = stringResource(R.string.update_action_retry),
                icon = Icons.Filled.Refresh,
                onClick = onRetry,
                testTag = "update_retry_button",
                modifier = Modifier.weight(1.3f)
            )
        }
    }
}
