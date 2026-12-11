package de.wirzwei.app

import android.app.Application
import de.wirzwei.app.reminders.Notifications
import de.wirzwei.app.reminders.ReminderWorker
import org.osmdroid.config.Configuration

class WirZweiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        ReminderWorker.schedule(this)
        Configuration.getInstance().userAgentValue = packageName
    }
}
