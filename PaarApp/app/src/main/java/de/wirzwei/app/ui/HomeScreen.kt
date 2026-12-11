package de.wirzwei.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import de.wirzwei.app.data.AppState
import de.wirzwei.app.data.DateMath
import de.wirzwei.app.reminders.ReminderWorker
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.temporal.ChronoUnit

@Composable
fun HomeScreen(state: AppState, onUpdate: ((AppState) -> AppState) -> Unit) {
    val context = LocalContext.current
    val start = state.start ?: return
    var showSettings by remember { mutableStateOf(false) }

    // Benachrichtigungen erlauben (Android 13+)
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        ReminderWorker.runNow(context)
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else ReminderWorker.runNow(context)
    }

    // Live-Uhr
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) { now = LocalDateTime.now(); delay(1000) }
    }
    val today = now.toLocalDate()
    val period = Period.between(start, today)
    val totalDays = ChronoUnit.DAYS.between(start, today)
    val duration = Duration.between(start.atStartOfDay(), now)

    val heartScale by rememberInfiniteTransition(label = "heart").animateFloat(
        1f, 1.12f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "scale"
    )

    Column(
        Modifier
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${state.myName} & ${state.partnerName}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Einstellungen") }
        }

        // Hauptkarte mit dem Zähler
        Box(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(listOf(Color(0xFFFF8FA8), Color(0xFFE0245E))),
                    RoundedCornerShape(28.dp)
                )
                .padding(24.dp)
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("❤️", fontSize = 48.sp, modifier = Modifier.scale(heartScale))
                Spacer(Modifier.height(6.dp))
                Text("Zusammen seit", color = Color.White.copy(alpha = 0.9f))
                Text(
                    formatNumber(totalDays),
                    color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Bold
                )
                Text(if (totalDays == 1L) "Tag" else "Tagen", color = Color.White, fontSize = 20.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    describePeriod(period),
                    color = Color.White, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                Text("seit ${start.format(GermanWeekday)}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
            }
        }

        // Laufende Zähler
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Stunden", formatNumber(duration.toHours()), Modifier.weight(1f))
            StatTile("Minuten", formatNumber(duration.toMinutes()), Modifier.weight(1f))
            StatTile("Sekunden", formatNumber(duration.seconds), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Wochen", formatNumber(totalDays / 7), Modifier.weight(1f))
            StatTile("Monate", formatNumber(ChronoUnit.MONTHS.between(start, today)), Modifier.weight(1f))
            StatTile("Herzschläge*", formatNumber(duration.toMinutes() * 70), Modifier.weight(1f))
        }

        // Meilensteine
        SectionCard("Nächste Meilensteine") {
            milestones(start, today).forEach { (label, date) ->
                val d = DateMath.daysUntil(date, today)
                InfoRow(label, "${date.format(GermanDate)} · ${DateMath.describeCountdown(d)}")
            }
        }

        // Kommende besondere Tage
        val upcoming = state.allDays()
            .map { it to DateMath.nextOccurrence(it, today) }
            .sortedBy { it.second }
            .take(3)
        if (upcoming.isNotEmpty()) {
            SectionCard("Als Nächstes") {
                upcoming.forEach { (day, date) ->
                    val d = DateMath.daysUntil(date, today)
                    InfoRow("${day.type.emoji} ${day.title}", "${date.format(GermanDayMonth)} · ${DateMath.describeCountdown(d)}")
                }
            }
        }
        Text(
            "* geschätzt mit 70 Schlägen pro Minute",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
    }

    if (showSettings) SettingsDialog(state, onDismiss = { showSettings = false }, onSave = { s ->
        onUpdate { s }
        showSettings = false
    })
}

private fun describePeriod(p: Period): String {
    val parts = mutableListOf<String>()
    if (p.years > 0) parts += "${p.years} ${if (p.years == 1) "Jahr" else "Jahre"}"
    if (p.months > 0) parts += "${p.months} ${if (p.months == 1) "Monat" else "Monate"}"
    parts += "${p.days} ${if (p.days == 1) "Tag" else "Tage"}"
    return parts.joinToString(", ")
}

/** Ein paar schöne Meilensteine, die als Nächstes kommen. */
private fun milestones(start: LocalDate, today: LocalDate): List<Pair<String, LocalDate>> {
    val total = ChronoUnit.DAYS.between(start, today)
    val list = mutableListOf<Pair<String, LocalDate>>()
    val nextHundred = (total / 100 + 1) * 100
    list += "${formatNumber(nextHundred)} Tage" to start.plusDays(nextHundred)
    val special = listOf(365L, 500L, 777L, 1000L, 1111L, 1500L, 2000L, 2222L, 2500L, 3000L, 3333L, 4000L, 5000L, 10000L)
        .firstOrNull { it > total && it != nextHundred }
    if (special != null) list += "${formatNumber(special)} Tage" to start.plusDays(special)
    val years = Period.between(start, today).years + 1
    list += "$years. Jahrestag" to start.plusYears(years.toLong())
    return list.sortedBy { it.second }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(Modifier.padding(vertical = 12.dp, horizontal = 8.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            HorizontalDivider()
            content()
        }
    }
}

@Composable
fun InfoRow(left: String, right: String) {
    Column {
        Text(left, fontWeight = FontWeight.Medium)
        Text(right, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsDialog(state: AppState, onDismiss: () -> Unit, onSave: (AppState) -> Unit) {
    var me by remember { mutableStateOf(state.myName) }
    var partner by remember { mutableStateOf(state.partnerName) }
    var start by remember { mutableStateOf(state.start) }
    var reminders by remember { mutableStateOf(state.remindersEnabled) }
    var monthly by remember { mutableStateOf(state.monthlyReminder) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Einstellungen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(me, { me = it }, label = { Text("Dein Name") }, singleLine = true)
                OutlinedTextField(partner, { partner = it }, label = { Text("Name deines Partners") }, singleLine = true)
                DateField("Zusammen seit", start, { start = it }, allowFuture = false)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Erinnerungen", Modifier.weight(1f))
                    Switch(reminders, { reminders = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Auch an jeden Monatstag erinnern", Modifier.weight(1f))
                    Switch(monthly, { monthly = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = me.isNotBlank() && partner.isNotBlank() && start != null,
                onClick = {
                    onSave(state.copy(myName = me.trim(), partnerName = partner.trim(), startDate = start.toString(), remindersEnabled = reminders, monthlyReminder = monthly))
                }
            ) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}
