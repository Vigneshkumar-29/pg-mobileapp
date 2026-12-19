package com.example.ui.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object BillingMonthUtil {

    fun currentMonthKey(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun shiftMonth(monthKey: String, deltaMonths: Int): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    fun formatMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return monthKey
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return monthKey
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatDate(millis: Long?): String {
        if (millis == null || millis <= 0L) return "-"
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun formatCurrency(amount: Int, symbol: String = "₹"): String {
        val locale = if (symbol == "₹") Locale("en", "IN") else Locale.US
        val formatted = NumberFormat.getNumberInstance(locale).format(amount)
        return "$symbol$formatted"
    }

    fun nextAvailableBedLabel(totalBeds: Int, occupiedLabels: Set<String>): String {
        val normalized = occupiedLabels.map { it.trim().lowercase() }.toSet()
        for (i in 0 until totalBeds.coerceAtLeast(1)) {
            val letter = ('A' + (i % 26))
            val candidate = "Bed $letter"
            if (candidate.lowercase() !in normalized) {
                return candidate
            }
        }
        return "Bed ${occupiedLabels.size + 1}"
    }

    fun initialsFor(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "PG"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }

    fun todayDayOfWeek(): Int {
        return when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    /**
     * Returns how many calendar days past the billing month's rentDueDay today is.
     * Returns 0 if today is on or before the due date.
     */
    fun daysOverdue(billingMonth: String, rentDueDay: Int): Int {
        val parts = billingMonth.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return 0
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return 0

        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dueCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, rentDueDay.coerceIn(1, maxDay))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMillis = today.timeInMillis - dueCal.timeInMillis
        if (diffMillis <= 0L) return 0
        return (diffMillis / 86_400_000L).toInt()
    }

    fun computeSuggestedLateFee(
        daysOverdue: Int,
        enabled: Boolean,
        graceDays: Int,
        feeType: com.example.data.model.LateFeeType,
        feeAmount: Int
    ): Int {
        if (!enabled || feeAmount <= 0) return 0
        val chargeableDays = daysOverdue - graceDays.coerceAtLeast(0)
        if (chargeableDays <= 0) return 0
        return when (feeType) {
            com.example.data.model.LateFeeType.FLAT -> feeAmount
            com.example.data.model.LateFeeType.PER_DAY -> chargeableDays * feeAmount
        }
    }
}
