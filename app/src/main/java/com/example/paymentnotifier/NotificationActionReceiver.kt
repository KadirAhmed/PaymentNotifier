package com.example.paymentnotifier

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NotificationHelper.ACTION_MARK_NEXT_PAID -> {
                PaymentRepository.markNextUnpaidAsPaid(context)
                NotificationHelper.showOrUpdatePanel(context)
            }
            NotificationHelper.ACTION_REFRESH,
            NotificationHelper.ACTION_DAILY_UPDATE -> {
                NotificationHelper.showOrUpdatePanel(context)
            }
        }
    }
}
