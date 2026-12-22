package com.example.ui.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.model.PgProfileEntity
import com.example.data.model.RentRecordEntity
import com.example.data.model.RentRecordWithDetails

object ShareReceiptUtil {

    fun shareRentReceipt(
        context: Context,
        profile: PgProfileEntity,
        tenantName: String,
        roomNumber: String,
        bedLabel: String,
        record: RentRecordEntity
    ) {
        val currency = profile.currencySymbol
        val monthLabel = BillingMonthUtil.formatMonthLabel(record.billingMonth)
        val paidDate = BillingMonthUtil.formatDate(record.paidDateMillis)

        val receiptText = buildString {
            appendLine("RENT RECEIPT — ${profile.propertyName.uppercase()}")
            if (profile.address.isNotBlank()) appendLine(profile.address)
            appendLine("--------------------------------")
            appendLine("Resident: $tenantName")
            appendLine("Room: $roomNumber${if (bedLabel.isNotBlank()) " ($bedLabel)" else ""}")
            appendLine("Billing Month: $monthLabel")
            appendLine("Base Rent: ${BillingMonthUtil.formatCurrency(record.effectiveBaseRent, currency)}")
            if (record.electricityCharge != 0) {
                appendLine("Electricity / Utility: ${BillingMonthUtil.formatCurrency(record.electricityCharge, currency)}")
            }
            if (record.lateFeeApplied > 0) {
                appendLine("Late Fee: +${BillingMonthUtil.formatCurrency(record.lateFeeApplied, currency)}")
            }
            if (record.extraAdjustment != 0) {
                val sign = if (record.extraAdjustment > 0) "+" else "-"
                appendLine("Adjustments: $sign${BillingMonthUtil.formatCurrency(kotlin.math.abs(record.extraAdjustment), currency)}")
            }
            appendLine("Total Paid: ${BillingMonthUtil.formatCurrency(record.amountPaid, currency)}")
            if (record.paymentMode.isNotBlank()) appendLine("Payment Mode: ${record.paymentMode}")
            appendLine("Paid Date: $paidDate")
            if (record.note.isNotBlank()) appendLine("Reference: ${record.note}")
            appendLine("Status: VERIFIED PAID")
            if (profile.managerName.isNotBlank()) {
                appendLine("--------------------------------")
                appendLine("Issued by: ${profile.managerName}${if (profile.managerPhone.isNotBlank()) " (${profile.managerPhone})" else ""}")
            }
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Rent Receipt - $monthLabel - $tenantName")
            putExtra(Intent.EXTRA_TEXT, receiptText)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Rent Receipt"))
    }

    fun shareRentReminder(
        context: Context,
        profile: PgProfileEntity,
        details: RentRecordWithDetails
    ) {
        val currency = profile.currencySymbol
        val monthLabel = BillingMonthUtil.formatMonthLabel(details.record.billingMonth)
        val balance = BillingMonthUtil.formatCurrency(details.balanceDue, currency)
        val isOverdue = details.isOverdue

        val reminderText = buildString {
            appendLine("Hi ${details.tenantName.substringBefore(" ")},")
            appendLine()
            if (isOverdue) {
                appendLine("URGENT REMINDER: Your $monthLabel PG rent at ${profile.propertyName} (Room ${details.roomNumber}) is overdue by ${details.overdueDays} day${if (details.overdueDays == 1) "" else "s"}.")
            } else {
                appendLine("Friendly reminder for your $monthLabel PG rent at ${profile.propertyName} (Room ${details.roomNumber}).")
            }
            if (details.record.hasVariableCharges) {
                appendLine("• Base Rent: ${BillingMonthUtil.formatCurrency(details.record.effectiveBaseRent, currency)}")
                if (details.record.electricityCharge != 0) {
                    appendLine("• Electricity / Utility: ${BillingMonthUtil.formatCurrency(details.record.electricityCharge, currency)}")
                }
                if (details.record.lateFeeApplied > 0) {
                    appendLine("• Late Fee Applied: +${BillingMonthUtil.formatCurrency(details.record.lateFeeApplied, currency)}")
                }
                if (details.record.extraAdjustment != 0) {
                    val sign = if (details.record.extraAdjustment > 0) "+" else "-"
                    appendLine("• Adjustments: $sign${BillingMonthUtil.formatCurrency(kotlin.math.abs(details.record.extraAdjustment), currency)}")
                }
            }
            appendLine("Amount Due: $balance (Due day: ${profile.rentDueDay})")
            if (isOverdue && profile.lateFeeEnabled && details.pendingLateFeeDelta > 0) {
                appendLine("Note: A late fee of ${BillingMonthUtil.formatCurrency(details.pendingLateFeeDelta, currency)} applies after the ${profile.lateFeeGraceDays}-day grace period.")
            } else if (!isOverdue && profile.lateFeeEnabled && profile.lateFeeAmount > 0) {
                val ruleLabel = if (profile.lateFeeRuleType == com.example.data.model.LateFeeType.PER_DAY) {
                    "${BillingMonthUtil.formatCurrency(profile.lateFeeAmount, currency)}/day"
                } else {
                    "${BillingMonthUtil.formatCurrency(profile.lateFeeAmount, currency)} flat"
                }
                appendLine("Note: Late fee ($ruleLabel) applies after ${profile.lateFeeGraceDays} grace day${if (profile.lateFeeGraceDays == 1) "" else "s"}.")
            }
            if (profile.upiId.isNotBlank()) {
                appendLine("UPI ID: ${profile.upiId}")
            }
            appendLine()
            append("Please pay and submit your UTR reference in NestPG so we can verify and issue your receipt. Thank you!")
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_SUBJECT,
                if (isOverdue) "Overdue PG Rent Reminder - $monthLabel" else "PG Rent Reminder - $monthLabel"
            )
            putExtra(Intent.EXTRA_TEXT, reminderText)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Send Rent Reminder"))
    }

    fun shareBulkOverdueReminders(
        context: Context,
        profile: PgProfileEntity,
        overdueRecords: List<RentRecordWithDetails>
    ) {
        if (overdueRecords.isEmpty()) return
        val currency = profile.currencySymbol
        val totalDue = overdueRecords.sumOf { it.balanceDue }
        val text = buildString {
            appendLine("${profile.propertyName} — Overdue Rent Reminder")
            appendLine("--------------------------------")
            overdueRecords.forEachIndexed { index, item ->
                val monthLabel = BillingMonthUtil.formatMonthLabel(item.record.billingMonth)
                append("${index + 1}. ${item.tenantName} (Room ${item.roomNumber}) — ")
                append("${BillingMonthUtil.formatCurrency(item.balanceDue, currency)} ")
                appendLine("(${item.overdueDays}d overdue · $monthLabel)")
            }
            appendLine("--------------------------------")
            appendLine("Total Overdue: ${BillingMonthUtil.formatCurrency(totalDue, currency)}")
            if (profile.upiId.isNotBlank()) {
                appendLine("Pay via UPI: ${profile.upiId}")
            }
            append("Kindly clear pending rent at the earliest and share your UTR reference in NestPG.")
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Overdue Rent Summary - ${profile.propertyName}")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Overdue Reminders"))
    }

    fun dialPhoneSafely(context: Context, phone: String) {
        val cleaned = phone.trim()
        if (cleaned.isBlank()) {
            Toast.makeText(context, "Phone number not added yet", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No phone dialer available on this device", Toast.LENGTH_SHORT).show()
        }
    }
}
