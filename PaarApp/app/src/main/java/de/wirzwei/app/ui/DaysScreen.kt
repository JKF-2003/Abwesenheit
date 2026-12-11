package de.wirzwei.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.wirzwei.app.data.AppState
import de.wirzwei.app.data.DateMath
import de.wirzwei.app.data.DayType
import de.wirzwei.app.data.SpecialDay
import de.wirzwei.app.reminders.ReminderWorker
import java.time.LocalDate
import java.util.UUID

private val REMINDER_OPTIONS = listOf(0 to "Am Tag", 1 to "1 Tag vorher", 3 to "3 Tage vorher", 7 to "1 Woche vorher", 14 to "2 Wochen vorher", 30 to "1 Monat vorher")

@Composable
fun DaysScreen(state: AppState, onUpdate: ((AppState) -> AppState) -> Unit) {
    val context = LocalContext.current
    val today = LocalDate.now()
    var editing by remember { mutableStateOf<SpecialDay?>(null) }
    var creating by remember { mutableStateOf(false) }

    val list = state.allDays()
        .map { it to DateMath.nextOccurrence(it, today) }
        .sortedBy { it.second }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text("Besondere Tage", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Du bekommst eine Benachrichtigung zu den eingestellten Zeitpunkten.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(list, key = { it.first.id }) { (day, date) ->
                DayCard(day, date, today, onClick = { if (!day.builtIn) editing = day })
            }
        }
        ExtendedFloatingActionButton(
            onClick = { creating = true },
            icon = { Icon(Icons.Default.Add, null) },
            text = { Text("Tag hinzufügen") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        )
    }

    if (creating || editing != null) {
        DayDialog(
            initial = editing,
            partnerName = state.partnerName,
            onDismiss = { creating = false; editing = null },
            onSave = { day ->
                onUpdate { s -> s.copy(days = s.days.filter { it.id != day.id } + day) }
                creating = false; editing = null
                ReminderWorker.runNow(context)
            },
            onDelete = editing?.let { d ->
                {
                    onUpdate { s -> s.copy(days = s.days.filter { it.id != d.id }) }
                    editing = null
                }
            }
        )
    }
}

@Composable
private fun DayCard(day: SpecialDay, date: LocalDate, today: LocalDate, onClick: () -> Unit) {
    val until = DateMath.daysUntil(date, today)
    val count = DateMath.countAt(day, date)
    val isToday = until == 0L
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(day.type.emoji, fontSize = 32.sp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(day.title, fontWeight = FontWeight.SemiBold, color = if (isToday) Color.White else Color.Unspecified)
                val sub = buildString {
                    append(date.format(GermanWeekday))
                    if (count != null) append(
                        when (day.type) {
                            DayType.BIRTHDAY -> " · wird $count"
                            DayType.ANNIVERSARY -> " · $count. Jahrestag"
                            DayType.OTHER -> " · zum $count. Mal"
                        }
                    )
                }
                Text(sub, style = MaterialTheme.typography.bodySmall, color = if (isToday) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                if (day.builtIn) Text("automatisch aus eurem Startdatum", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isToday) Text("Heute!", color = Color.White, fontWeight = FontWeight.Bold)
                else {
                    Text("$until", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(if (until == 1L) "Tag" else "Tage", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayDialog(
    initial: SpecialDay?,
    partnerName: String,
    onDismiss: () -> Unit,
    onSave: (SpecialDay) -> Unit,
    onDelete: (() -> Unit)?
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: DayType.BIRTHDAY) }
    var date by remember {
        mutableStateOf(initial?.let { LocalDate.of(it.year ?: 2000, it.month, it.day) })
    }
    var yearKnown by remember { mutableStateOf(initial?.year != null || initial == null) }
    var reminders by remember { mutableStateOf(initial?.remindDaysBefore?.toSet() ?: setOf(7, 1, 0)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Neuer besonderer Tag" else "Tag bearbeiten") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DayType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text("${t.emoji} ${t.label}") })
                    }
                }
                OutlinedTextField(
                    title, { title = it },
                    label = { Text("Bezeichnung") },
                    placeholder = {
                        Text(when (type) {
                            DayType.BIRTHDAY -> "Geburtstag von $partnerName"
                            DayType.ANNIVERSARY -> "Erstes Date"
                            DayType.OTHER -> "Valentinstag"
                        })
                    },
                    singleLine = true
                )
                if (title.isBlank()) {
                    AssistChip(
                        onClick = {
                            title = when (type) {
                                DayType.BIRTHDAY -> "Geburtstag von $partnerName"
                                DayType.ANNIVERSARY -> "Erstes Date"
                                DayType.OTHER -> "Valentinstag"
                            }
                        },
                        label = { Text("Vorschlag übernehmen") }
                    )
                }
                DateField("Datum", date, { date = it })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(yearKnown, { yearKnown = it })
                    Text("Jahr zählt mit (z. B. für das Alter)")
                }
                Text("Erinnern:", fontWeight = FontWeight.Medium)
                REMINDER_OPTIONS.forEach { (d, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(d in reminders, { checked -> reminders = if (checked) reminders + d else reminders - d })
                        Text(label)
                    }
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Löschen", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && date != null,
                onClick = {
                    val d = date!!
                    onSave(
                        SpecialDay(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            title = title.trim(),
                            type = type,
                            month = d.monthValue,
                            day = d.dayOfMonth,
                            year = if (yearKnown) d.year else null,
                            remindDaysBefore = reminders.sortedDescending()
                        )
                    )
                }
            ) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}
