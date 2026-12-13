package com.example.autoreboot

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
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

private const val GUIDE = "https://github.com/Aspyro-dev/AutoReboot-DPC#quick-start"
private const val COMMAND = "adb -d shell dpm set-device-owner com.example.autoreboot/.AutoRebootDeviceAdmin"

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
                    Text("Android only lets a Device Owner reboot the phone. Installing the APK is not enough. Setup requires a trusted computer, a USB data cable and a compatible phone you own. No root is needed.")
                    Text("1. Back up your phone", fontWeight = FontWeight.Bold)
                    Text("Device Owner is a powerful management role and may prevent ordinary uninstall. Android may reject setup if accounts, other users or work profiles exist. Never reset or remove accounts without a verified backup.")
                    Text("2. Enable USB debugging", fontWeight = FontWeight.Bold)
                    Text("In Settings, tap Build number seven times. Open Developer options, enable USB debugging, connect the unlocked phone and approve your own computer.")
                    Text("3. Run the setup helper", fontWeight = FontWeight.Bold)
                    Text("On your computer, open the GitHub guide below. Download the ZIP, extract it and run the Windows or macOS/Linux helper. It checks the connection and asks before granting ownership.")
                    TextButton(
                        onClick = {
                            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
                                ClipData.newPlainText("AutoReboot activation", COMMAND),
                            )
                            Toast.makeText(context, "ADB command copied", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Copy ADB command") }
                    Text("If Android refuses enrollment, follow the troubleshooting guide. Do not force it.")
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
                Text("After activation, return here and check Device Owner: Granted. Automatic reboot defaults to 10 hours. Disable USB debugging and restore any temporary security changes; the app no longer needs a computer.")
                TextButton(
                    onClick = { openSetupIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(GUIDE))) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Open full setup guide") }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("Done") } },
    )
}
