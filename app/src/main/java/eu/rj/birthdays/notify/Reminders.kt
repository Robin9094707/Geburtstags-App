package eu.rj.birthdays.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import eu.rj.birthdays.MainActivity
import eu.rj.birthdays.R
import eu.rj.birthdays.data.Entry
import eu.rj.birthdays.data.Kind
import eu.rj.birthdays.data.Repository
import eu.rj.birthdays.data.daysUntil
import eu.rj.birthdays.data.humanYears
import eu.rj.birthdays.data.turning
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.math.roundToInt

object Reminders {
    const val CHANNEL_TODAY = "birthday_today"
    const val CHANNEL_SOON = "birthday_soon"
    const val EXTRA_ENTRY = "entryId"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_TODAY, "Geburtstage heute", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Benachrichtigt am Geburtstag selbst"
        })
        nm.createNotificationChannel(NotificationChannel(CHANNEL_SOON, "Bevorstehende Geburtstage", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Erinnert ein paar Tage vorher"
        })
    }

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("birthday_hourly_check", ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun show(context: Context, entry: Entry, days: Int, force: Boolean = false) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val prefs = context.getSharedPreferences("notification_state", Context.MODE_PRIVATE)
        val key = "${entry.id}_${LocalDate.now()}_$days"
        if (!force && prefs.getBoolean(key, false)) return

        val name = entry.nickname.ifBlank { entry.name }
        val t = entry.turning()
        val title = when (days) {
            0 -> if (entry.kind == Kind.HUMAN) "🎉 Heute hat $name Geburtstag!" else "${entry.displayEmoji} Happy Birthday, $name!"
            1 -> "🎂 Morgen hat $name Geburtstag"
            else -> "🎁 $name hat in $days Tagen Geburtstag"
        }
        val text = buildString {
            if (t != null) append(if (days == 0) "$name wird heute $t" else "$name wird $t")
            entry.humanYears()?.let { if (t != null) append(" (≈ ${it.roundToInt()} Menschenjahre)") }
            if (t != null) append(". ")
            val openGifts = entry.gifts.filterNot { it.done }
            if (days > 0 && openGifts.isNotEmpty()) append("Geschenkidee: ${openGifts.first().text}")
            else if (days == 0) append("Zeit zum Gratulieren! 💌")
            else append("Schon ein Geschenk? 🎁")
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ENTRY, entry.id)
        }
        val pi = PendingIntent.getActivity(context, entry.id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(context, if (days == 0) CHANNEL_TODAY else CHANNEL_SOON)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFFB4257A.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(if (days == 0) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(pi)
            .setAutoCancel(true)
        Repository.get(context).photo(entry.photoFile)?.let { f ->
            runCatching { BitmapFactory.decodeFile(f.absolutePath)?.let { builder.setLargeIcon(it.circleCrop()) } }
        }
        NotificationManagerCompat.from(context).notify(entry.id.hashCode() * 31 + days, builder.build())
        prefs.edit().putBoolean(key, true).apply()
    }

    private fun Bitmap.circleCrop(): Bitmap {
        val size = min(width, height)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val path = Path().apply { addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW) }
        canvas.clipPath(path)
        canvas.drawBitmap(this, ((size - width) / 2f), ((size - height) / 2f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = Repository.get(applicationContext)
        if (LocalTime.now().hour < repo.settings.value.reminderHour) return Result.success()
        Reminders.createChannels(applicationContext)
        repo.entries.value.forEach { entry ->
            val days = entry.daysUntil()
            if (days in entry.reminderDays) Reminders.show(applicationContext, entry, days)
        }
        return Result.success()
    }
}
