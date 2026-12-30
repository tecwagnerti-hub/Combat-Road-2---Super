package com.example.showroom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.showroom.auth.GoogleAuthState
import com.example.showroom.auth.GooglePlayerProfile
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite

/**
 * Botão/chip compacto "Entrar com Google" integrado ao cabeçalho do Apex Garage.
 * Mantém alvo de toque mínimo de 48dp e exibe avatar + nome quando conectado.
 */
@Composable
fun GoogleAccountButton(
    authState: GoogleAuthState,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showProfileDialog by remember { mutableStateOf(false) }
    val cdAccount = stringResource(R.string.cd_google_account)

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics { contentDescription = cdAccount },
        contentAlignment = Alignment.Center
    ) {
        when (authState) {
            is GoogleAuthState.SignedIn -> {
                val profile = authState.profile
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(chamferShape(12f))
                        .background(CarbonPanelGlass)
                        .border(1.dp, RaceAmber.copy(alpha = 0.75f), chamferShape(12f))
                        .clickable { showProfileDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("google_profile_chip"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayerAvatarCircle(profile = profile, sizeDp = 26)
                    Column(modifier = Modifier.widthIn(max = 128.dp)) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = TelemetryWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = RaceAmber,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = "GOOGLE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = RaceAmber,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (showProfileDialog) {
                    GoogleProfileDialog(
                        profile = profile,
                        onDismiss = { showProfileDialog = false },
                        onSignOut = {
                            showProfileDialog = false
                            onSignOutClick()
                        }
                    )
                }
            }

            GoogleAuthState.Loading -> {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(chamferShape(12f))
                        .background(CarbonPanelGlass)
                        .border(1.dp, SteelBorder.copy(alpha = 0.8f), chamferShape(12f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("google_auth_loading"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = RaceAmber,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.auth_connecting),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TelemetryWhite,
                        maxLines = 1
                    )
                }
            }

            else -> {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(chamferShape(12f))
                        .background(CarbonPanelGlass)
                        .border(1.dp, SteelBorder.copy(alpha = 0.85f), chamferShape(12f))
                        .clickable { onSignInClick() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("google_sign_in_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountCircle,
                        contentDescription = null,
                        tint = RaceOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_sign_in_google),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.4.sp
                        ),
                        color = TelemetryWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerAvatarCircle(
    profile: GooglePlayerProfile,
    sizeDp: Int
) {
    val avatarUrl = profile.avatarUrl
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(AsphaltObsidian)
            .border(1.dp, RaceAmber.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = profile.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(sizeDp.dp)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = profile.displayName.take(1).uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = (sizeDp * 0.45f).sp
                ),
                color = RaceAmber
            )
        }
    }
}

@Composable
private fun GoogleProfileDialog(
    profile: GooglePlayerProfile,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonPanelGlass,
        titleContentColor = TelemetryWhite,
        textContentColor = TelemetrySubtle,
        icon = {
            Icon(
                imageVector = Icons.Filled.SportsEsports,
                contentDescription = null,
                tint = RaceAmber
            )
        },
        title = {
            Text(
                text = stringResource(R.string.auth_profile_title),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp)
            )
        },
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlayerAvatarCircle(profile = profile, sizeDp = 46)
                Column {
                    Text(
                        text = profile.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TelemetryWhite
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.auth_profile_id_label, profile.id),
                        style = MaterialTheme.typography.bodySmall,
                        color = TelemetrySubtle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("google_profile_close_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = null,
                    tint = TelemetrySubtle,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = " Fechar",
                    color = TelemetrySubtle
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onSignOut,
                modifier = Modifier.testTag("google_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = RaceOrange,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = " " + stringResource(R.string.action_sign_out),
                    color = RaceOrange,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}
