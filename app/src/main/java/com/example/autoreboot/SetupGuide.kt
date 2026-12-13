package com.example.autoreboot

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val GUIDE = "https://github.com/Aspyro-dev/AutoReboot-DPC#quick-start--scan-a-qr-code"
private const val RELEASES = "https://github.com/Aspyro-dev/AutoReboot-DPC/releases"

private fun openSetupIntent(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Open the corresponding page manually.", Toast.LENGTH_LONG).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, "Android blocked this page. Open it manually.", Toast.LENGTH_LONG).show()
    }
}

@Composable
internal fun SetupGuideDialog(owner: Boolean, secure: Boolean, dismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Setup guide") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Device Owner: " + if (owner) "Granted" else "Required",
                    fontWeight = FontWeight.Bold,
                    color = if (owner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
                if (!owner) {
                    Text("AutoReboot must be enrolled as Device Owner during Android's initial setup. Installing the APK alone cannot enable automatic reboot.")
                    Text("1. Check the QR release", fontWeight = FontWeight.Bold)
                    Text("Open the official release on a second screen. Make sure AutoReboot-QR.png and its matching signed APK are available. Do not reset your phone if the QR is missing or the release is unsuitable.")
                    TextButton(
                        onClick = { openSetupIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES))) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Open QR releases") }
                    Text("2. Back up before resetting", fontWeight = FontWeight.Bold)
                    Text("Factory reset erases your phone. Verify your backup and account recovery credentials. Device Owner is a powerful management role and may prevent ordinary uninstall. Use only a phone you own and control.")
                    Text("3. Scan during initial setup", fontWeight = FontWeight.Bold)
                    Text("At the Welcome screen, tap the same spot six times. Connect to Wi-Fi if prompted, scan the release QR from the second screen, then review and accept Android's management disclosures.")
                    Text("4. Complete setup", fontWeight = FontWeight.Bold)
                    Text("Android downloads and verifies the APK. Finish setup and reopen AutoReboot to check Device Owner: Granted. No USB debugging or computer software is needed.")
                }
                Text(
                    "Screen lock: " + if (secure) "Configured" else "Required",
                    fontWeight = FontWeight.Bold,
                )
                if (!secure) {
                    Text("Set a PIN, pattern or password to enable secure-lock monitoring.")
                    TextButton(
                        onClick = { openSetupIntent(context, Intent(Settings.ACTION_SECURITY_SETTINGS)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Open screen lock settings") }
                }
                Text("After activation, return here and check Device Owner: Granted. Automatic reboot defaults to 10 hours. Updates must use the same signing certificate; they do not normally require another reset.")
                TextButton(
                    onClick = { openSetupIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(GUIDE))) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Open full setup guide") }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("Done") } },
    )
}
