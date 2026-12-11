package de.wirzwei.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.wirzwei.app.data.AppState
import de.wirzwei.app.data.DayType
import de.wirzwei.app.data.SpecialDay
import java.time.LocalDate
import java.util.UUID

@Composable
fun OnboardingScreen(initial: AppState, onDone: (AppState) -> Unit) {
    var me by remember { mutableStateOf(initial.myName) }
    var partner by remember { mutableStateOf(initial.partnerName) }
    var start by remember { mutableStateOf(initial.start) }
    var myBirthday by remember { mutableStateOf<LocalDate?>(null) }
    var partnerBirthday by remember { mutableStateOf<LocalDate?>(null) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            Text("💕", fontSize = 64.sp)
            Text("Willkommen bei Wir Zwei", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                "Erzähl kurz von euch – dann zählt die App eure gemeinsame Zeit und erinnert dich an eure besonderen Tage.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(me, { me = it }, label = { Text("Dein Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(partner, { partner = it }, label = { Text("Name deiner Freundin / deines Partners") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            DateField("Zusammen seit", start, { start = it }, allowFuture = false)
            Text("Optional", style = MaterialTheme.typography.labelLarge, modifier = Modifier.fillMaxWidth())
            DateField("Geburtstag von ${partner.ifBlank { "deinem Partner" }}", partnerBirthday, { partnerBirthday = it }, allowFuture = false)
            DateField("Dein Geburtstag", myBirthday, { myBirthday = it }, allowFuture = false)
            Spacer(Modifier.height(8.dp))
            Button(
                enabled = me.isNotBlank() && partner.isNotBlank() && start != null,
                onClick = {
                    val days = buildList {
                        partnerBirthday?.let {
                            add(SpecialDay(UUID.randomUUID().toString(), "Geburtstag von ${partner.trim()}", DayType.BIRTHDAY, it.monthValue, it.dayOfMonth, it.year, listOf(14, 7, 1, 0)))
                        }
                        myBirthday?.let {
                            add(SpecialDay(UUID.randomUUID().toString(), "Mein Geburtstag", DayType.BIRTHDAY, it.monthValue, it.dayOfMonth, it.year, listOf(0)))
                        }
                    }
                    onDone(initial.copy(myName = me.trim(), partnerName = partner.trim(), startDate = start.toString(), days = initial.days + days))
                },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("Los geht's") }
        }
    }
}
