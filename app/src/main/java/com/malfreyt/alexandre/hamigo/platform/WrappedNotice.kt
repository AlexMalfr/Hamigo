package com.malfreyt.alexandre.hamigo.platform

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import com.malfreyt.alexandre.hamigo.*
import java.time.*

internal object WrappedNotice {
    const val CHANNEL = "annual_wrapped"
    const val ACTION = "com.malfreyt.alexandre.hamigo.WRAPPED"
    const val ID = 2784
    private const val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    /** No private stats on the lock screen. Mark only a successful post, locally per installation. */
    @Synchronized
    fun check(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
        if (context.applicationContext is DiagnosticContext || ReviewAccess.active(context)) return
        val prefs = context.getSharedPreferences("wrapped_notices", Context.MODE_PRIVATE)
        val ready = context.getSharedPreferences("hamigo", Context.MODE_PRIVATE).getBoolean("welcomed", false)
        val year = wrappedYear(now.toLocalDate())
        val key = "posted-$year"
        val manager = context.getSystemService(NotificationManager::class.java)
        if (year == null) manager.cancel(ID)
        var retry = false
        if (ready && year != null && !prefs.getBoolean(key, false)) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Hamigo Wrapped",
                NotificationManager.IMPORTANCE_LOW).apply {
                description = "Ton bilan annuel en décembre"
                setSound(null, null)
                enableVibration(false)
            })
            if (manager.areNotificationsEnabled() &&
                (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
                manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE) {
                if (manager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) retry = true
                else {
                    val launch = Intent(context, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra("hamigo_wrapped", year)
                    val content = PendingIntent.getActivity(context, ID, launch, flags)
                    val title = "Hamigo Wrapped $year"
                    val message = "Ton année radio en replay. Pico a fait le montage !"
                    val timeout = Duration.between(now, LocalDate.of(year+1,1,1).atStartOfDay(now.zone))
                    val notice = Notification.Builder(context, CHANNEL)
                        .setSmallIcon(R.drawable.ic_notification_radio)
                        .setLargeIcon(WrappedArtwork.picture(year, true))
                        .setColor(WrappedArtwork.dark)
                        .setContentTitle(title).setContentText(message)
                        .setStyle(Notification.BigPictureStyle().bigPicture(WrappedArtwork.picture(year,false))
                            .bigLargeIcon(null as Bitmap?).setSummaryText(message))
                        .setContentIntent(content)
                        .setAutoCancel(true).setOnlyAlertOnce(true)
                        .setCategory(Notification.CATEGORY_EVENT)
                        .setVisibility(Notification.VISIBILITY_PRIVATE)
                        .setTimeoutAfter(timeout.toMillis().coerceIn(1L, Duration.ofDays(3).toMillis()))
                        .build()
                    try {
                        manager.notify(ID, notice)
                        prefs.edit().putBoolean(key, true).apply()
                    } catch (_: SecurityException) { /* Permission changed during delivery. */ }
                }
            }
        }
        // One non-waking, inexact alarm. Recheck the civil date even after delayed delivery.
        val next = when {
            retry -> now.plusHours(3)
            else -> LocalDate.of(now.year + if (year == null) 0 else 1, 12, 1)
                .atTime(10,0).atZone(now.zone)
        }
        val pending = PendingIntent.getBroadcast(context, ID,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION), flags)
        context.getSystemService(AlarmManager::class.java)
            .set(AlarmManager.RTC, next.toInstant().toEpochMilli(), pending)
    }
}
