package de.wirzwei.app

import de.wirzwei.app.data.AppState
import de.wirzwei.app.data.DateMath
import de.wirzwei.app.data.DayType
import de.wirzwei.app.data.SpecialDay
import de.wirzwei.app.reminders.ReminderWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DateLogicTest {
    private val today = LocalDate.of(2026, 12, 11)

    @Test fun nextOccurrenceLaterThisYear() =
        assertEquals(LocalDate.of(2026, 12, 24), DateMath.nextOccurrence(12, 24, today))

    @Test fun nextOccurrenceToday() =
        assertEquals(today, DateMath.nextOccurrence(12, 11, today))

    @Test fun nextOccurrenceNextYear() =
        assertEquals(LocalDate.of(2027, 3, 1), DateMath.nextOccurrence(3, 1, today))

    @Test fun leapDayFallsBackTo28th() =
        assertEquals(LocalDate.of(2027, 2, 28), DateMath.nextOccurrence(2, 29, today))

    @Test fun remindersFireOnConfiguredDays() {
        val bday = SpecialDay("b", "Geburtstag von Lisa", DayType.BIRTHDAY, 12, 18, 2001, listOf(7, 1, 0))
        val state = AppState("Max", "Lisa", "2023-12-11", listOf(bday))
        val due = ReminderWorker.dueReminders(state, today)
        // Geburtstag in 7 Tagen + Jahrestag heute (3 Jahre)
        assertTrue(due.any { it.title.contains("In 7 Tagen") && it.title.contains("wird 25") })
        assertTrue(due.any { it.title.startsWith("💞 Heute") && it.title.contains("3 Jahre") })
        assertEquals(2, due.size)
    }

    @Test fun milestoneReminder() {
        val state = AppState("Max", "Lisa", today.minusDays(1000).toString())
        assertTrue(ReminderWorker.dueReminders(state, today).any { it.title.contains("1000 Tage") })
    }
}
