package com.example.paymentnotifier

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

object PaymentRepository {
    private const val PREFS_NAME = "payment_notifier_prefs"
    private const val KEY_PAYMENTS = "payments_json"
    private const val KEY_INITIALIZED = "seeded_v1"

    fun getPayments(context: Context): MutableList<PaymentItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            val seeded = seedDefaults()
            savePayments(context, seeded)
            prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
            return seeded.toMutableList()
        }
        val raw = prefs.getString(KEY_PAYMENTS, "[]") ?: "[]"
        val arr = JSONArray(raw)
        val result = mutableListOf<PaymentItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            result.add(
                PaymentItem(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    category = obj.getString("category"),
                    amount = obj.getDouble("amount"),
                    gst = obj.optDouble("gst", 0.0),
                    dueDateIso = obj.getString("dueDateIso"),
                    recurrence = obj.optString("recurrence", "One-off"),
                    isPaid = obj.optBoolean("isPaid", false)
                )
            )
        }
        result.sortBy { it.dueDateIso }
        return result
    }

    fun savePayments(context: Context, list: List<PaymentItem>) {
        val arr = JSONArray()
        for (item in list.sortedBy { it.dueDateIso }) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("category", item.category)
                put("amount", item.amount)
                put("gst", item.gst)
                put("dueDateIso", item.dueDateIso)
                put("recurrence", item.recurrence)
                put("isPaid", item.isPaid)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PAYMENTS, arr.toString())
            .apply()
    }

    fun togglePaid(context: Context, id: String) {
        val list = getPayments(context)
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0) {
            list[idx] = list[idx].copy(isPaid = !list[idx].isPaid)
            savePayments(context, list)
        }
    }

    fun markNextUnpaidAsPaid(context: Context): PaymentItem? {
        val list = getPayments(context)
        val idx = list.indexOfFirst { !it.isPaid }
        if (idx >= 0) {
            val updated = list[idx].copy(isPaid = true)
            list[idx] = updated
            savePayments(context, list)
            return updated
        }
        return null
    }

    fun addPayment(context: Context, item: PaymentItem) {
        val list = getPayments(context)
        list.add(item)
        savePayments(context, list)
    }

    fun getUnpaidSorted(context: Context): List<PaymentItem> {
        return getPayments(context).filter { !it.isPaid }.sortedBy { it.dueDateIso }
    }

    fun getOverdueTotal(context: Context, today: LocalDate = LocalDate.now()): Double {
        return getUnpaidSorted(context)
            .filter { it.dueDate().isBefore(today) }
            .sumOf { it.amount }
    }

    fun getNext30DaysTotal(context: Context, today: LocalDate = LocalDate.now()): Double {
        val end = today.plusDays(30)
        return getUnpaidSorted(context)
            .filter { !it.dueDate().isBefore(today) && !it.dueDate().isAfter(end) }
            .sumOf { it.amount }
    }

    fun getInsuranceGstTotal(context: Context): Double {
        return getPayments(context)
            .filter { it.category == "Insurance" }
            .sumOf { it.gst }
    }

    private fun seedDefaults(): List<PaymentItem> {
        val items = mutableListOf<PaymentItem>()

        // 1. Insurance Premium (12 monthly installments, total $2,382.10, GST $198.67)
        val insuranceRows = listOf(
            Triple("2026-12-02", 198.49, 16.51),
            Triple("2027-01-02", 198.51, 16.56),
            Triple("2027-02-02", 198.51, 16.56),
            Triple("2027-03-02", 198.51, 16.56),
            Triple("2027-04-02", 198.51, 16.56),
            Triple("2027-05-02", 198.51, 16.56),
            Triple("2027-06-02", 198.51, 16.56),
            Triple("2027-07-02", 198.51, 16.56),
            Triple("2027-08-02", 198.51, 16.56),
            Triple("2027-09-02", 198.51, 16.56),
            Triple("2027-10-02", 198.51, 16.56),
            Triple("2027-11-02", 198.51, 16.56)
        )
        insuranceRows.forEachIndexed { index, (dateStr, amount, gst) ->
            items.add(
                PaymentItem(
                    id = "ins_${index + 1}",
                    title = "Insurance Premium",
                    category = "Insurance",
                    amount = amount,
                    gst = gst,
                    dueDateIso = dateStr,
                    recurrence = "Monthly (${index + 1}/12)",
                    isPaid = false
                )
            )
        }

        // 2. Weekly Loan Repayment ($111.80 every Tuesday starting 22/12/2026 — 52 weeks)
        var loanDate = LocalDate.of(2026, 12, 22)
        for (week in 1..52) {
            items.add(
                PaymentItem(
                    id = "loan_$week",
                    title = "Loan Repayment",
                    category = "Loan",
                    amount = 111.80,
                    gst = 0.0,
                    dueDateIso = loanDate.toString(),
                    recurrence = "Weekly (Tue)",
                    isPaid = false
                )
            )
            loanDate = loanDate.plusWeeks(1)
        }

        // 3. Fortnightly Metered Energy ($113.00 every second Thursday starting 24/12/2026 — 26 fortnights)
        var energyDate = LocalDate.of(2026, 12, 24)
        for (cycle in 1..26) {
            items.add(
                PaymentItem(
                    id = "energy_$cycle",
                    title = "Metered Energy",
                    category = "Energy",
                    amount = 113.00,
                    gst = 0.0,
                    dueDateIso = energyDate.toString(),
                    recurrence = "Fortnightly (Thu)",
                    isPaid = false
                )
            )
            energyDate = energyDate.plusWeeks(2)
        }

        return items.sortedBy { it.dueDateIso }
    }
}
