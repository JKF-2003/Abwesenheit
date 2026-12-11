package de.wirzwei.app.data

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Serializable
enum class DayType(val label: String, val emoji: String) {
    BIRTHDAY("Geburtstag", "🎂"),
    ANNIVERSARY("Jahrestag", "💞"),
    OTHER("Besonderer Tag", "⭐")
}

/** Ein jährlich wiederkehrender besonderer Tag. */
@Serializable
data class SpecialDay(
    val id: String,
    val title: String,
    val type: DayType,
    val month: Int,
    val day: Int,
    /** Ursprungsjahr (z. B. Geburtsjahr), um "wird 25" anzuzeigen. Optional. */
    val year: Int? = null,
    /** An wie vielen Tagen vorher erinnert werden soll (0 = am Tag selbst). */
    val remindDaysBefore: List<Int> = listOf(7, 1, 0),
    /** Automatisch aus dem Beziehungsstart erzeugt – nicht löschbar. */
    val builtIn: Boolean = false
)

@Serializable
data class AppState(
    val myName: String = "",
    val partnerName: String = "",
    /** Beginn der Beziehung als ISO-Datum (yyyy-MM-dd). */
    val startDate: String? = null,
    val days: List<SpecialDay> = emptyList(),
    val remindersEnabled: Boolean = true,
    val monthlyReminder: Boolean = false,
    /** Gemeinsamer Paar-Code für die Standortfreigabe. */
    val coupleCode: String? = null,
    val sharingEnabled: Boolean = false,
    /** Zufällige Kennung dieses Handys (für den Standortaustausch). */
    val deviceId: String = ""
) {
    val isSetUp: Boolean get() = startDate != null && myName.isNotBlank() && partnerName.isNotBlank()
    val start: LocalDate? get() = startDate?.let { LocalDate.parse(it) }

    /** Alle Tage inklusive des automatisch erzeugten Jahrestags. */
    fun allDays(): List<SpecialDay> {
        val s = start ?: return days
        val anniversary = SpecialDay(
            id = ANNIVERSARY_ID,
            title = "Unser Jahrestag",
            type = DayType.ANNIVERSARY,
            month = s.monthValue,
            day = s.dayOfMonth,
            year = s.year,
            remindDaysBefore = listOf(14, 7, 1, 0),
            builtIn = true
        )
        return listOf(anniversary) + days
    }

    companion object {
        const val ANNIVERSARY_ID = "builtin-anniversary"
    }
}

object DateMath {
    /** Nächstes Vorkommen eines jährlichen Datums ab [today] (inklusive heute). 29.2. → 28.2. in Nicht-Schaltjahren. */
    fun nextOccurrence(month: Int, day: Int, today: LocalDate = LocalDate.now()): LocalDate {
        fun inYear(y: Int): LocalDate {
            val ym = java.time.YearMonth.of(y, month)
            return ym.atDay(minOf(day, ym.lengthOfMonth()))
        }
        val thisYear = inYear(today.year)
        return if (thisYear.isBefore(today)) inYear(today.year + 1) else thisYear
    }

    fun daysUntil(date: LocalDate, today: LocalDate = LocalDate.now()): Long =
        ChronoUnit.DAYS.between(today, date)

    fun nextOccurrence(day: SpecialDay, today: LocalDate = LocalDate.now()) =
        nextOccurrence(day.month, day.day, today)

    /** Wie oft sich der Tag beim nächsten Vorkommen jährt (z. B. Alter), falls Jahr bekannt. */
    fun countAt(day: SpecialDay, occurrence: LocalDate): Int? =
        day.year?.let { occurrence.year - it }?.takeIf { it > 0 }

    /** Nächster Monatstag (gleicher Tag im Monat wie der Start). */
    fun nextMonthly(start: LocalDate, today: LocalDate = LocalDate.now()): LocalDate {
        var m = 1L
        while (true) {
            val d = start.plusMonths(m)
            if (!d.isBefore(today)) return d
            m++
        }
    }

    fun describeCountdown(days: Long): String = when (days) {
        0L -> "Heute! 🎉"
        1L -> "Morgen"
        else -> "in $days Tagen"
    }
}
