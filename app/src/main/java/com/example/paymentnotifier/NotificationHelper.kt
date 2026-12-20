package com.example.paymentnotifier

import android.Manifest
import android.app.AlarmManager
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
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Locale

object NotificationHelper {
    const val CHANNEL_ID = "payment_panel_channel"
    const val NOTIFICATION_ID = 1001
    const val ACTION_MARK_NEXT_PAID = "com.example.paymentnotifier.ACTION_MARK_NEXT_PAID"
    const val ACTION_REFRESH = "com.example.paymentnotifier.ACTION_REFRESH"
    const val ACTION_DAILY_UPDATE = "com.example.paymentnotifier.ACTION_DAILY_UPDATE"

    fun createChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_desc)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showOrUpdatePanel(context: Context) {
        createChannel(context)
        if (!hasPermission(context)) return

        val today = LocalDate.now()
        val unpaid = PaymentRepository.getUnpaidSorted(context)
        val next30Total = PaymentRepository.getNext30DaysTotal(context, today)
        val overdueTotal = PaymentRepository.getOverdueTotal(context, today)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val markPaidIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_MARK_NEXT_PAID
        }
        val markPaidPending = PendingIntent.getBroadcast(
            context,
            1,
            markPaidIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val refreshIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_REFRESH
        }
        val refreshPending = PendingIntent.getBroadcast(
            context,
            2,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_payment_notification)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Mark Next Paid", markPaidPending)
            .addAction(0, "Refresh", refreshPending)

        if (unpaid.isEmpty()) {
            builder.setContentTitle("All Payments Paid")
                .setContentText("No pending insurance, loan, or energy bills.")
        } else {
            val first = unpaid.first()
            val daysFirst = ChronoUnit.DAYS.between(today, first.dueDate())
            val dueBadge = formatRelativeDays(daysFirst)

            val summaryLine = String.format(
                Locale.US,
                "30d due: $%,.2f | Overdue: $%,.2f",
                next30Total,
                overdueTotal
            )

            builder.setContentTitle(
                String.format(Locale.US, "Next: %s — $%,.2f", first.title, first.amount)
            )
            builder.setContentText("${first.shortDate()} ($dueBadge) • $summaryLine")

            val inbox = NotificationCompat.InboxStyle()
                .setBigContentTitle("Upcoming Payments Schedule")
                .setSummaryText(summaryLine)

            unpaid.take(7).forEach { item ->
                val d = ChronoUnit.DAYS.between(today, item.dueDate())
                val prefix = when {
                    d < 0 -> "OVERDUE ${item.displayDate()}"
                    d == 0L -> "TODAY"
                    else -> item.shortDate()
                }
                val gstSuffix = if (item.gst > 0.0) {
                    String.format(Locale.US, " (GST $%.2f)", item.gst)
                } else {
                    ""
                }
                inbox.addLine(
                    String.format(
                        Locale.US,
                        "%s — %s: $%,.2f%s",
                        prefix,
                        item.title,
                        item.amount,
                        gstSuffix
                    )
                )
            }
            builder.setStyle(inbox)
        }

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
    }

    fun scheduleDailyRefresh(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_DAILY_UPDATE
        }
        val pending = PendingIntent.getBroadcast(
            context,
            3,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cal = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pending
        )
    }

    fun formatRelativeDays(days: Long): String {
        return when {
            days < 0L -> "${-days}d overdue"
            days == 0L -> "Due today"
            days == 1L -> "Tomorrow"
            else -> "In ${days}d"
        }
    }
}
