package com.sothuchi.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sothuchi.app.MainActivity
import com.sothuchi.app.R
import com.sothuchi.app.data.AppDatabase
import com.sothuchi.app.data.Prefs
import com.sothuchi.app.data.Settings
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import com.sothuchi.app.l10n.L10n

/** Evening nudge to write down the day's spending. Skipped on days something was already recorded. */
class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        L10n.init(applicationContext)
        val s = Prefs(applicationContext).settings.value
        if (!s.reminderOn) return Result.success()
        Reminder.scheduleNext(applicationContext, s)
        val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (AppDatabase.get(applicationContext).dao().txnsCreatedSince(startOfDay) > 0) return Result.success()
        Reminder.notify(
            applicationContext,
            L10n.pick(s.lang, "What did you spend today?", "Hôm nay bạn tiêu gì?"),
            L10n.pick(s.lang, "Takes a few seconds, and at month end you'll know where it went.", "Ghi lại chỉ mất vài giây, cuối tháng sẽ biết tiền đi đâu."),
        )
        return Result.success()
    }
}

object Reminder {
    private const val CHANNEL = "daily_reminder"
    private const val WORK = "daily_reminder_next"
    /** The repeating job of earlier builds. */
    private const val OLD_WORK = "daily_reminder"

    /**
     * Each run schedules the next one for the chosen time of day, so the time never drifts.
     * [timeChanged] replaces the pending run; without it (app start) a pending run is left alone, even an
     * overdue one the phone has not got round to yet.
     */
    fun sync(context: Context, s: Settings, timeChanged: Boolean) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(OLD_WORK)
        if (!s.reminderOn) { wm.cancelUniqueWork(WORK); return }
        enqueue(wm, s, if (timeChanged) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP)
    }

    /** Called by the running reminder: queued behind it, so it does not cancel itself. */
    fun scheduleNext(context: Context, s: Settings) =
        enqueue(WorkManager.getInstance(context), s, ExistingWorkPolicy.APPEND_OR_REPLACE)

    private fun enqueue(wm: WorkManager, s: Settings, policy: ExistingWorkPolicy) {
        val now = LocalDateTime.now()
        var next = now.with(LocalTime.of(s.reminderHour.coerceIn(0, 23), s.reminderMinute.coerceIn(0, 59), 0, 0))
        // A run can start a little early; a minute's margin keeps it from scheduling the same evening again.
        if (!next.isAfter(now.plusMinutes(1))) next = next.plusDays(1)
        val req = OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(Duration.between(now, next)).build()
        wm.enqueueUniqueWork(WORK, policy, req)
    }

    /** Returns false when the phone won't show it (notifications not allowed, or this channel is switched off). */
    fun notify(context: Context, title: String, text: String): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, L10n.pick(Prefs(context).settings.value.lang, "Daily reminder", "Nhắc ghi chép"), NotificationManager.IMPORTANCE_DEFAULT))
        if (nm.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                // SINGLE_TOP: hand the tap to the running screen instead of rebuilding it and losing what is on it.
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_ADD, true)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open).setAutoCancel(true)
            .build()
        return runCatching { NotificationManagerCompat.from(context).notify(1, n) }.isSuccess
    }
}
