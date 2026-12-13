package com.example.autoreboot

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

internal fun durationLabel(ms: Long): String {
    val minutes = ms / MINUTE
    val (value, unit) = if (minutes < 60) minutes to "minute" else minutes / 60 to "hour"
    return "$value $unit" + if (value == 1L) "" else "s"
}

private data class Status(val title: String, val detail: String, val warning: Boolean = false)

private fun Dashboard.status() = when {
    !device.owner -> Status("Setup required", "Enroll AutoReboot using the QR code during Android setup. Open the setup guide before resetting your phone.", true)
    !device.secure -> Status("Screen lock required", "Set a PIN, pattern or password in Android settings.", true)
    !settings.enabled -> Status("Paused", "Turn on automatic reboot to start monitoring locks.")
    !connected -> Status("Monitor offline", "Waiting for Android to connect the admin service.", true)
    !device.userUnlocked -> Status("First unlock needed", "Unlock once after restarting to resume monitoring.")
    error != null -> Status("Needs attention", "$error. Check recent activity.", true)
    alarm?.checkingLock == true -> Status("Checking lock", "The countdown starts when Android confirms a secure lock.")
    alarm != null -> Status("Counting down", "Unlock to cancel this reboot.")
    else -> Status("Ready", "The timer starts when the phone locks. Unlocking resets it.")
}

@Composable
internal fun AutoRebootScreen(state: Dashboard, update: (Settings) -> Unit) {
    var selecting by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val settings = state.settings
    Surface(Modifier.fillMaxSize(), color = colors.background, contentColor = colors.onSurface) {
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 540.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(R.drawable.ic_launcher_foreground), null,
                        Modifier.size(44.dp).background(colors.primaryContainer, RoundedCornerShape(14.dp)),
                        tint = colors.primary,
                    )
                    Text("AutoReboot", Modifier.padding(start = 12.dp), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                TimerCard(state)
                if (!state.device.owner || !state.device.secure) {
                    Button(onClick = { showSetup = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Set up AutoReboot")
                    }
                }
                Surface(shape = RoundedCornerShape(22.dp)) {
                    Column {
                        val available = state.device.owner && state.device.secure
                        Row(
                            Modifier.fillMaxWidth().toggleable(
                                value = settings.enabled && available,
                                enabled = available,
                                role = Role.Switch,
                                onValueChange = { update(settings.copy(enabled = it)) },
                            ).padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Automatic reboot", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            Switch(checked = settings.enabled && available, enabled = available, onCheckedChange = null)
                        }
                        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = colors.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button) { selecting = true }
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Lock duration", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            Text(durationLabel(settings.duration), color = colors.primary, fontWeight = FontWeight.SemiBold)
                            Icon(painterResource(R.drawable.chevron), null, Modifier.padding(start = 4.dp), colors.primary)
                        }
                    }
                }
                Text("Device status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Surface(shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Detail("Device Owner", if (state.device.owner) "Granted" else "Required")
                        Detail("Screen lock", when {
                            !state.device.secure -> "Not configured"
                            state.device.locked -> "Locked"
                            else -> "Unlocked"
                        })
                        Detail("Admin service", if (state.connected) "Connected" else "Offline")
                        if (state.alarm != null) Detail("Alarm", if (state.exact) "Exact" else "Inexact")
                    }
                }
                Surface(shape = RoundedCornerShape(22.dp)) {
                    Column {
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button) { expanded = !expanded }
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Recent activity", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            Text(if (expanded) "Hide" else "Show", color = colors.primary, fontWeight = FontWeight.SemiBold)
                        }
                        if (expanded) ActivityLog(state.events)
                    }
                }
            }
        }
    }
    if (showSetup) SetupGuideDialog(state.device.owner, state.device.secure) { showSetup = false }
    if (selecting) DurationDialog(settings.duration, { selecting = false }) {
        update(settings.copy(duration = it))
        selecting = false
    }
}

@Composable
private fun TimerCard(state: Dashboard) {
    val status = state.status()
    val deadline = state.alarm?.takeUnless { it.checkingLock }?.deadline
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val remaining by produceState(initialValue = 0L, deadline, lifecycle) {
        if (deadline != null) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                value = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
                if (value > 0) delay(1000)
            } while (value > 0)
        }
    }
    val colors = MaterialTheme.colorScheme
    val accent = when {
        status.warning -> colors.error
        !state.settings.enabled -> colors.onSurfaceVariant
        else -> colors.primary
    }
    val rim = Brush.linearGradient(listOf(colors.outlineVariant, accent.copy(alpha = 0.48f)))
    Column(
        Modifier.fillMaxWidth().border(1.dp, rim, RoundedCornerShape(26.dp)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier.background(accent.copy(alpha = 0.13f), CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp).background(accent, CircleShape))
            Text(status.title, Modifier.padding(start = 8.dp), color = accent, style = MaterialTheme.typography.labelLarge)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (deadline == null) "Reboot after" else "Time remaining", color = colors.onSurfaceVariant)
                val seconds = (remaining + 999) / 1000
                val value = when {
                    deadline == null -> durationLabel(state.settings.duration)
                    remaining == 0L -> "Due now"
                    else -> "%02d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
                }
                Text(value, color = colors.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 34.sp,
                    lineHeight = 40.sp, letterSpacing = (-1).sp)
            }
            if (LocalDensity.current.fontScale <= 1.15f) {
                val fraction = if (deadline == null) 0.82f else remaining.toFloat() / state.settings.duration
                Dial(if (state.settings.enabled) colors.primary else colors.onSurfaceVariant, fraction)
            }
        }
        Text(status.detail, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Dial(color: Color, fraction: Float) {
    Canvas(Modifier.size(76.dp)) {
        val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        drawArc(color.copy(alpha = 0.2f), 0f, 360f, false, style = stroke)
        drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, style = stroke)
        repeat(12) {
            rotate(it * 30f) {
                drawLine(color.copy(alpha = 0.65f), Offset(center.x, 8.dp.toPx()),
                    Offset(center.x, 11.dp.toPx()), 1.5.dp.toPx(), StrokeCap.Round)
            }
        }
        drawLine(color, center, center - Offset(0f, 18.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
        drawLine(color, center, center + Offset(11.dp.toPx(), 7.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
        drawCircle(color, 3.dp.toPx())
    }
}

@Composable
private fun Detail(name: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ActivityLog(events: List<String>) {
    val formatter = DateTimeFormatter.ofPattern("dd MMM · HH:mm:ss").withZone(ZoneId.systemDefault())
    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
        if (events.isEmpty()) Text("No activity yet.")
        events.forEach { entry ->
            val time = entry.substringBefore('|').toLongOrNull() ?: return@forEach
            Text(formatter.format(Instant.ofEpochMilli(time)), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium)
            Text(entry.substringAfter('|'), Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DurationDialog(selected: Long, dismiss: () -> Unit, choose: (Long) -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        title = { Text("Lock duration") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                Text("Choose how long the phone must stay locked.", Modifier.padding(bottom = 12.dp))
                durations.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { duration ->
                            val active = duration == selected
                            val palette = MaterialTheme.colorScheme
                            Surface(
                                modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = if (active) palette.primary else palette.background,
                                contentColor = if (active) palette.onPrimary else palette.onSurface,
                            ) {
                                Box(
                                    Modifier.selectable(active, role = Role.RadioButton) { choose(duration) }
                                        .heightIn(min = 48.dp).padding(6.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Text(durationLabel(duration), fontWeight = FontWeight.Medium) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}
