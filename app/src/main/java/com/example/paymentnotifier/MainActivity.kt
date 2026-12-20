package com.example.paymentnotifier

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var tvNext30Total: TextView
    private lateinit var tvOverdueTotal: TextView
    private lateinit var tvGstTotal: TextView
    private lateinit var layoutPaymentList: LinearLayout
    private lateinit var chipGroupFilters: ChipGroup

    private var activeFilter = "Upcoming"

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            NotificationHelper.showOrUpdatePanel(this)
            NotificationHelper.scheduleDailyRefresh(this)
            Toast.makeText(this, "Pinned to notification panel", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(
                this,
                "Allow Notifications in Settings to view payments in the panel",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvNext30Total = findViewById(R.id.tvNext30Total)
        tvOverdueTotal = findViewById(R.id.tvOverdueTotal)
        tvGstTotal = findViewById(R.id.tvGstTotal)
        layoutPaymentList = findViewById(R.id.layoutPaymentList)
        chipGroupFilters = findViewById(R.id.chipGroupFilters)

        val btnPin = findViewById<MaterialButton>(R.id.btnPinNotification)
        val btnAdd = findViewById<MaterialButton>(R.id.btnAddPayment)

        btnPin.setOnClickListener {
            ensureNotificationAndPost()
        }

        btnAdd.setOnClickListener {
            showAddPaymentDialog()
        }

        chipGroupFilters.setOnCheckedStateChangeListener { _, checkedIds ->
            activeFilter = when (checkedIds.firstOrNull()) {
                R.id.chipInsurance -> "Insurance"
                R.id.chipLoan -> "Loan"
                R.id.chipEnergy -> "Energy"
                R.id.chipPaid -> "Paid"
                else -> "Upcoming"
            }
            refreshUi()
        }

        NotificationHelper.createChannel(this)
        NotificationHelper.scheduleDailyRefresh(this)
        ensureNotificationAndPost()
        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
        if (NotificationHelper.hasPermission(this)) {
            NotificationHelper.showOrUpdatePanel(this)
        }
    }

    private fun ensureNotificationAndPost() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasPermission(this)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            NotificationHelper.showOrUpdatePanel(this)
            Toast.makeText(this, "Notification panel updated", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshUi() {
        val today = LocalDate.now()
        tvNext30Total.text = String.format(
            Locale.US,
            "$%,.2f",
            PaymentRepository.getNext30DaysTotal(this, today)
        )
        tvOverdueTotal.text = String.format(
            Locale.US,
            "$%,.2f",
            PaymentRepository.getOverdueTotal(this, today)
        )
        tvGstTotal.text = String.format(
            Locale.US,
            "$%,.2f",
            PaymentRepository.getInsuranceGstTotal(this)
        )

        val all = PaymentRepository.getPayments(this)
        val filtered = when (activeFilter) {
            "Insurance" -> all.filter { it.category == "Insurance" && !it.isPaid }
            "Loan" -> all.filter { it.category == "Loan" && !it.isPaid }
            "Energy" -> all.filter { it.category == "Energy" && !it.isPaid }
            "Paid" -> all.filter { it.isPaid }.sortedByDescending { it.dueDateIso }
            else -> all.filter { !it.isPaid }.take(30)
        }

        layoutPaymentList.removeAllViews()
        val inflater = LayoutInflater.from(this)

        if (filtered.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "No payments in this view."
                textSize = 14f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
                setPadding(16, 32, 16, 32)
            }
            layoutPaymentList.addView(emptyTv)
            return
        }

        for (item in filtered) {
            val card = inflater.inflate(R.layout.item_payment, layoutPaymentList, false)
            val tvTitle = card.findViewById<TextView>(R.id.tvItemTitle)
            val tvMeta = card.findViewById<TextView>(R.id.tvItemMeta)
            val tvStatus = card.findViewById<TextView>(R.id.tvItemStatus)
            val tvAmount = card.findViewById<TextView>(R.id.tvItemAmount)
            val btnToggle = card.findViewById<MaterialButton>(R.id.btnTogglePaid)

            tvTitle.text = item.title
            val gstPart = if (item.gst > 0.0) {
                String.format(Locale.US, " • GST $%.2f", item.gst)
            } else {
                ""
            }
            tvMeta.text = "${item.displayDate()} • ${item.recurrence}$gstPart"
            tvAmount.text = String.format(Locale.US, "$%,.2f", item.amount)

            if (item.isPaid) {
                tvStatus.text = "PAID"
                tvStatus.setBackgroundColor(ContextCompat.getColor(this, R.color.status_paid_bg))
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.status_paid_text))
                btnToggle.text = "Undo"
            } else {
                val days = ChronoUnit.DAYS.between(today, item.dueDate())
                tvStatus.text = NotificationHelper.formatRelativeDays(days)
                when {
                    days < 0L -> {
                        tvStatus.setBackgroundColor(ContextCompat.getColor(this, R.color.status_overdue_bg))
                        tvStatus.setTextColor(ContextCompat.getColor(this, R.color.status_overdue_text))
                    }
                    days <= 7L -> {
                        tvStatus.setBackgroundColor(ContextCompat.getColor(this, R.color.status_soon_bg))
                        tvStatus.setTextColor(ContextCompat.getColor(this, R.color.status_soon_text))
                    }
                    else -> {
                        tvStatus.setBackgroundColor(ContextCompat.getColor(this, R.color.status_sched_bg))
                        tvStatus.setTextColor(ContextCompat.getColor(this, R.color.status_sched_text))
                    }
                }
                btnToggle.text = "Mark Paid"
            }

            btnToggle.setOnClickListener {
                PaymentRepository.togglePaid(this, item.id)
                refreshUi()
                if (NotificationHelper.hasPermission(this)) {
                    NotificationHelper.showOrUpdatePanel(this)
                }
            }

            layoutPaymentList.addView(card)
        }
    }

    private fun showAddPaymentDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_add_payment, null)
        val etTitle = view.findViewById<EditText>(R.id.etTitle)
        val etAmount = view.findViewById<EditText>(R.id.etAmount)
        val etGst = view.findViewById<EditText>(R.id.etGst)
        val etDueDate = view.findViewById<EditText>(R.id.etDueDate)
        val spCategory = view.findViewById<Spinner>(R.id.spCategory)

        val categories = arrayOf("Bill", "Insurance", "Loan", "Energy")
        spCategory.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, categories)
        etDueDate.setText(LocalDate.now().plusDays(7).toString())

        AlertDialog.Builder(this)
            .setTitle("Add Payment")
            .setView(view)
            .setPositiveButton("Save") { _, _ ->
                val title = etTitle.text.toString().trim()
                val amount = etAmount.text.toString().toDoubleOrNull()
                val gst = etGst.text.toString().toDoubleOrNull() ?: 0.0
                val dateStr = etDueDate.text.toString().trim()
                val validDate = runCatching { LocalDate.parse(dateStr) }.getOrNull()

                if (title.isEmpty() || amount == null || validDate == null) {
                    Toast.makeText(
                        this,
                        "Enter a valid title, amount, and date (YYYY-MM-DD)",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setPositiveButton
                }

                PaymentRepository.addPayment(
                    this,
                    PaymentItem(
                        id = "custom_${UUID.randomUUID()}",
                        title = title,
                        category = spCategory.selectedItem.toString(),
                        amount = amount,
                        gst = gst,
                        dueDateIso = validDate.toString(),
                        recurrence = "One-off",
                        isPaid = false
                    )
                )
                refreshUi()
                if (NotificationHelper.hasPermission(this)) {
                    NotificationHelper.showOrUpdatePanel(this)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
