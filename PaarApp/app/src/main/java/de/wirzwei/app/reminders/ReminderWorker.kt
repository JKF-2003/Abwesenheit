package de.wirzwei.app.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.wirzwei.app.data.AppState
import de.wirzwei.app.data.DateMath
import de.wirzwei.app.data.DayType
import de.wirzwei.app.data.Repository
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Läuft mehrmals täglich im Hintergrund und verschickt fällige Erinnerungen.
 * Jede Erinnerung wird nur einmal verschickt.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repo = Repository.get(applicationContext)
        val state = repo.current()
        if (!state.isSetUp || !state.remindersEnabled) return Result.success()

        val today = LocalDate.now()
        for (reminder in dueReminders(state, today)) {
            if (repo.markNotified(reminder.key)) {
                Notifications.showReminder(applicationContext, reminder.key.hashCode(), reminder.title, reminder.text)
            }
        }
        return Result.success()
    }

    data class Reminder(val key: String, val title: String, val text: String)

    companion object {
        private const val WORK_NAME = "special-day-reminders"

        fun schedule(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ReminderWorker>(4, TimeUnit.HOURS).build()
            )
        }

        /** Sofort einmal prüfen (z. B. nach dem Anlegen eines neuen Tages). */
        fun runNow(context: Context) {
            WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<ReminderWorker>().build())
        }

        fun dueReminders(state: AppState, today: LocalDate): List<Reminder> {
            val result = mutableListOf<Reminder>()
            for (day in state.allDays()) {
                val occ = DateMath.nextOccurrence(day, today)
                val until = DateMath.daysUntil(occ, today).toInt()
                if (until !in day.remindDaysBefore) continue
                val count = DateMath.countAt(day, occ)
                val what = when (day.type) {
                    DayType.BIRTHDAY -> if (count != null) "${day.title} (wird $count)" else day.title
                    DayType.ANNIVERSARY -> if (count != null) "${day.title} – $count ${if (count == 1) "Jahr" else "Jahre"}" else day.title
                    DayType.OTHER -> day.title
                }
                val title = when (until) {
                    0 -> "${day.type.emoji} Heute: $what"
                    1 -> "${day.type.emoji} Morgen: $what"
                    else -> "${day.type.emoji} In $until Tagen: $what"
                }
                val text = when {
                    until == 0 && day.type == DayType.ANNIVERSARY -> "Alles Liebe zum Jahrestag, ${state.myName} & ${state.partnerName}! 💕"
                    until == 0 -> "Heute ist es so weit – vergiss nicht, dich zu melden! 💌"
                    until <= 3 -> "Nur noch $until Tage – hast du schon etwas geplant?"
                    else -> "Am ${occ.dayOfMonth}.${occ.monthValue}.${occ.year} – noch Zeit für ein schönes Geschenk 🎁"
                }
                result += Reminder("${day.id}_${occ}_$until", title, text)
            }
            // Optional: Monatstag
            val start = state.start
            if (start != null && state.monthlyReminder) {
                val monthly = DateMath.nextMonthly(start, today)
                if (monthly == today) {
                    val months = java.time.temporal.ChronoUnit.MONTHS.between(start, monthly)
                    if (months % 12 != 0L) {
                        result += Reminder(
                            "monthly_$monthly",
                            "💗 $months Monate zusammen!",
                            "Heute sind ${state.myName} & ${state.partnerName} seit $months Monaten ein Paar."
                        )
                    }
                }
            }
            // Meilensteine (z. B. 1000 Tage)
            if (start != null) {
                val total = java.time.temporal.ChronoUnit.DAYS.between(start, today)
                if (total > 0 && total % 100 == 0L) {
                    result += Reminder(
                        "milestone_$total",
                        "🎉 $total Tage zusammen!",
                        "Heute ist ein Meilenstein: ${state.myName} & ${state.partnerName} sind seit $total Tagen zusammen."
                    )
                }
            }
            return result
        }
    }
}
