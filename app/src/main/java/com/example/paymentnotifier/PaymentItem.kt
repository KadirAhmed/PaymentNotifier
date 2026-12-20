package com.example.paymentnotifier

import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class PaymentItem(
    val id: String,
    val title: String,
    val category: String,
    val amount: Double,
    val gst: Double,
    val dueDateIso: String,
    val recurrence: String,
    val isPaid: Boolean
) {
    fun dueDate(): LocalDate = LocalDate.parse(dueDateIso)

    fun displayDate(): String {
        val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        return dueDate().format(fmt)
    }

    fun shortDate(): String {
        val fmt = DateTimeFormatter.ofPattern("EEE dd/MM")
        return dueDate().format(fmt)
    }
}
