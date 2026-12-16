package com.example.ui.util

import android.content.Context
import android.content.Intent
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

        val reminderText = buildString {
            appendLine("Hi ${details.tenantName.substringBefore(" ")},")
            appendLine()
            appendLine("Friendly reminder for your $monthLabel PG rent at ${profile.propertyName} (Room ${details.roomNumber}).")
            if (details.record.hasVariableCharges) {
                appendLine("• Base Rent: ${BillingMonthUtil.formatCurrency(details.record.effectiveBaseRent, currency)}")
                if (details.record.electricityCharge != 0) {
                    appendLine("• Electricity / Utility: ${BillingMonthUtil.formatCurrency(details.record.electricityCharge, currency)}")
                }
                if (details.record.extraAdjustment != 0) {
                    val sign = if (details.record.extraAdjustment > 0) "+" else "-"
                    appendLine("• Adjustments: $sign${BillingMonthUtil.formatCurrency(kotlin.math.abs(details.record.extraAdjustment), currency)}")
                }
            }
            appendLine("Amount Due: $balance (Due by day ${profile.rentDueDay})")
            if (profile.upiId.isNotBlank()) {
                appendLine("UPI ID: ${profile.upiId}")
            }
            appendLine()
            append("Please submit your payment in NestPG with the UTR reference so we can issue your verified receipt. Thank you!")
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "PG Rent Reminder - $monthLabel")
            putExtra(Intent.EXTRA_TEXT, reminderText)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Send Rent Reminder"))
    }
}
