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

    fun monthKeyFromMillis(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun daysInMonth(monthKey: String): Int {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return 30
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return 30
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    data class ProratedRent(
        val baseRent: Int,
        val billableDays: Int,
        val totalDays: Int,
        val isProrated: Boolean
    ) {
        val note: String
            get() = if (isProrated) "Pro-rated: $billableDays/$totalDays days from check-in" else ""
    }

    /**
     * Pro-rates rent for a tenant's check-in month (inclusive of the check-in day).
     * Subsequent months return the full monthlyRent unchanged.
     */
    fun calculateRentForMonth(
        monthlyRent: Int,
        billingMonth: String,
        checkInDateMillis: Long
    ): ProratedRent {
        val safeRent = monthlyRent.coerceAtLeast(0)
        val totalDays = daysInMonth(billingMonth)
        if (checkInDateMillis <= 0L) {
            return ProratedRent(safeRent, totalDays, totalDays, isProrated = false)
        }
        val checkInMonth = monthKeyFromMillis(checkInDateMillis)
        if (billingMonth != checkInMonth) {
            return ProratedRent(safeRent, totalDays, totalDays, isProrated = false)
        }
        val checkInCal = Calendar.getInstance().apply { timeInMillis = checkInDateMillis }
        val checkInDay = checkInCal.get(Calendar.DAY_OF_MONTH).coerceIn(1, totalDays)
        val billableDays = (totalDays - checkInDay + 1).coerceIn(1, totalDays)
        if (billableDays == totalDays) {
            return ProratedRent(safeRent, totalDays, totalDays, isProrated = false)
        }
        val prorated = kotlin.math.round((safeRent.toDouble() * billableDays) / totalDays.toDouble()).toInt()
        return ProratedRent(
            baseRent = prorated.coerceAtLeast(0),
            billableDays = billableDays,
            totalDays = totalDays,
            isProrated = true
        )
    }

    private fun utcDayEpoch(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
        return Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased.coerceIn(0, 11))
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, maxDay))
        }.timeInMillis / 86_400_000L
    }

    private fun utcDayEpochFromMillis(millis: Long): Long {
        val local = Calendar.getInstance().apply { timeInMillis = millis }
        return utcDayEpoch(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Returns how many calendar days past the billing month's rentDueDay today is.
     * Never returns overdue (> 0) for bills before the tenant's check-in month or
     * on/before the tenant's check-in date.
     */
    fun daysOverdue(
        billingMonth: String,
        rentDueDay: Int,
        checkInDateMillis: Long? = null,
        todayMillis: Long = System.currentTimeMillis()
    ): Int {
        val parts = billingMonth.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return 0
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return 0

        val todayDay = utcDayEpochFromMillis(todayMillis)
        val dueDayEpoch = utcDayEpoch(year, (month - 1).coerceIn(0, 11), rentDueDay)

        val effectiveDueDay = if (checkInDateMillis != null && checkInDateMillis > 0L) {
            val checkInMonth = monthKeyFromMillis(checkInDateMillis)
            if (billingMonth < checkInMonth) return 0
            val checkInDayEpoch = utcDayEpochFromMillis(checkInDateMillis)
            if (todayDay <= checkInDayEpoch) return 0
            if (billingMonth == checkInMonth) maxOf(dueDayEpoch, checkInDayEpoch) else dueDayEpoch
        } else {
            dueDayEpoch
        }

        return (todayDay - effectiveDueDay).toInt().coerceAtLeast(0)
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
