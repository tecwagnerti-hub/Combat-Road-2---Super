package com.example.showroom.crash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainActivity
import com.example.showroom.ui.chamferShape
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanel
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite

/**
 * Dedicated crash-log screen launched in a clean task whenever an uncaught exception occurs.
 * Shows the full stack trace, app version, Copy button, and Send Email button to tecwagnerti@gmail.com.
 */
class CrashLogActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val saved = CrashReporter.consumePendingReport(this)
        val report = intent.getStringExtra(CrashReporter.EXTRA_REPORT) ?: saved?.first ?: "Sem detalhes de erro registrados."
        val version = intent.getStringExtra(CrashReporter.EXTRA_VERSION) ?: saved?.second ?: CrashReporter.getAppVersionLabel(this)

        setContent {
            MyApplicationTheme {
                CrashLogScreen(
                    versionLabel = version,
                    report = report,
                    onCopy = {
                        copyLogToClipboard(report)
                    },
                    onSendEmail = {
                        sendLogByEmail(version, report)
                    },
                    onRestart = {
                        CrashReporter.clearPendingReport(this)
                        val restartIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        }
                        startActivity(restartIntent)
                        finish()
                    }
                )
            }
        }
    }

    private fun copyLogToClipboard(report: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Combat Road 2 - Super Crash Log", report))
        Toast.makeText(this, "Log copiado!", Toast.LENGTH_SHORT).show()
    }

    private fun sendLogByEmail(version: String, report: String) {
        val subject = "Combat Road 2 - Super Crash Log - $version"
        val mailUri = Uri.parse("mailto:${CrashReporter.SUPPORT_EMAIL}")
        val emailIntent = Intent(Intent.ACTION_SENDTO, mailUri).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(CrashReporter.SUPPORT_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, report)
        }
        try {
            startActivity(Intent.createChooser(emailIntent, "Enviar log de erro"))
        } catch (_: Throwable) {
            copyLogToClipboard(report)
            Toast.makeText(
                this,
                "Nenhum app de e-mail encontrado. Log copiado para ${CrashReporter.SUPPORT_EMAIL}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}

@Composable
private fun CrashLogScreen(
    versionLabel: String,
    report: String,
    onCopy: () -> Unit,
    onSendEmail: () -> Unit,
    onRestart: () -> Unit
) {
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    val panelShape = chamferShape(16f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AsphaltObsidian)
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.BugReport,
                    contentDescription = "Erro inesperado",
                    tint = CrimsonAlert,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "O JOGO FECHOU INESPERADAMENTE",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp
                        ),
                        color = CrimsonAlert
                    )
                    Text(
                        text = "Versão $versionLabel • Envie o relatório para ${CrashReporter.SUPPORT_EMAIL}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TelemetrySubtle
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(panelShape)
                    .background(CarbonPanel)
                    .border(1.dp, SteelBorder, panelShape)
                    .padding(12.dp)
            ) {
                Text(
                    text = report,
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = TelemetryWhite,
                    modifier = Modifier
                        .verticalScroll(vScroll)
                        .horizontalScroll(hScroll)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onCopy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("crash_copy_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = RaceAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("COPIAR LOG", color = TelemetryWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Button(
                    onClick = onSendEmail,
                    colors = ButtonDefaults.buttonColors(containerColor = RaceOrange, contentColor = AsphaltObsidian),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("crash_email_button")
                ) {
                    Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ENVIAR E-MAIL", fontWeight = FontWeight.Black, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("crash_restart_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = TelemetryWhite, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("REABRIR", color = TelemetryWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}
