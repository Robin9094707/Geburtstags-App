package eu.rj.birthdays

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

class BirthdayWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        createChannel(applicationContext)
        val today = LocalDate.now()
        BirthdayStore(applicationContext).load().forEach { entry ->
            val next = nextBirthday(birthDate(entry), today)
            val days = ChronoUnit.DAYS.between(today, next).toInt()
            if (days in entry.reminderDays) notifyOnce(entry, days, today)
        }
        return Result.success()
    }

    private fun notifyOnce(entry: BirthdayEntry, days: Int, today: LocalDate) {
        val prefs = applicationContext.getSharedPreferences("notification_state", Context.MODE_PRIVATE)
        val key = "${entry.id}_${today}_$days"
        if (prefs.getBoolean(key, false)) return
        if (ActivityCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return

        val whenText = when (days) { 0 -> "heute"; 1 -> "morgen"; else -> "in $days Tagen" }
        val icon = if (entry.kind == BirthdayKind.CAT) "🐾" else "🎂"
        val text = "$icon ${entry.name} hat $whenText Geburtstag."
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Geburtstagserinnerung")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(entry.id.hashCode() + days, notification)
        prefs.edit().putBoolean(key, true).apply()
    }

    companion object {
        private const val CHANNEL_ID = "birthday_reminders"

        fun schedule(context: Context) {
            createChannel(context)
            val request = PeriodicWorkRequestBuilder<BirthdayWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("birthday_daily_check", ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        private fun createChannel(context: Context) {
            val channel = NotificationChannel(CHANNEL_ID, "Geburtstagserinnerungen", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Erinnert an bevorstehende Geburtstage"
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
