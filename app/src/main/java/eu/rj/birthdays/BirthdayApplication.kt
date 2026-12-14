package eu.rj.birthdays

import android.app.Application
import eu.rj.birthdays.backup.BackupScheduler
import eu.rj.birthdays.notify.Reminders

class BirthdayApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Reminders.createChannels(this)
        Reminders.schedule(this)
        BackupScheduler.scheduleDaily(this)
    }
}
