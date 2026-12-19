package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.PgProfileEntity
import com.example.data.model.RentRecordWithDetails
import com.example.data.model.RentStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.OverdueBadge
import com.example.ui.components.RentStatusBadge
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.util.BillingMonthUtil
import com.example.ui.util.ShareReceiptUtil
import com.example.ui.viewmodel.PgUiState
import com.example.ui.viewmodel.RentFilter

@Composable
fun RentScreen(
    uiState: PgUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onGenerateDues: () -> Unit,
    onSelectFilter: (RentFilter) -> Unit,
    onRecordPayment: (RentRecordWithDetails) -> Unit,
    onQuickMarkPaid: (RentRecordWithDetails) -> Unit,
    onApprovePayment: (RentRecordWithDetails) -> Unit,
    onRejectPayment: (RentRecordWithDetails) -> Unit,
    onEditBillCharges: (RentRecordWithDetails) -> Unit,
    onApplyLateFees: () -> Unit,
    onWaiveLateFee: (RentRecordWithDetails) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currency = uiState.profile.currencySymbol
    val summary = uiState.summary

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.rent_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                FilledTonalButton(
                    onClick = onGenerateDues,
                    modifier = Modifier.testTag("generate_dues_button")
                ) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (summary.unbilledActiveTenantsCount > 0) {
                            "Bill (${summary.unbilledActiveTenantsCount})"
                        } else {
                            stringResource(R.string.btn_generate_dues)
                        }
                    )
                }
            }
        }

        item {
            MonthSelectorBar(
                billingMonth = uiState.selectedBillingMonth,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth
            )
        }

        // Collection Progress Summary Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Collected",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = BillingMonthUtil.formatCurrency(summary.collectedRent, currency),
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Pending",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = BillingMonthUtil.formatCurrency(summary.pendingRent, currency),
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (summary.collectionPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        strokeCap = StrokeCap.Round
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = buildString {
                                append("${summary.collectionPercent}% collected · Due day ${uiState.profile.rentDueDay}")
                                if (summary.pendingVerificationCount > 0) {
                                    append(" · ${summary.pendingVerificationCount} to verify")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${uiState.monthRentRecords.size} bills",
                            fontFamily = DmMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Overdue & Late Fee Automation Banner
        val overdueInMonth = uiState.monthRentRecords.filter { it.isOverdue }
        if (overdueInMonth.isNotEmpty()) {
            item {
                val overdueTotal = overdueInMonth.sumOf { it.balanceDue }
                val unappliedCount = overdueInMonth.count { it.pendingLateFeeDelta > 0 }
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rent_overdue_banner")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${overdueInMonth.size} Overdue · ${BillingMonthUtil.formatCurrency(overdueTotal, currency)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = if (uiState.profile.lateFeeEnabled && unappliedCount > 0) {
                                        "$unappliedCount bill${if (unappliedCount == 1) "" else "s"} past ${uiState.profile.lateFeeGraceDays}-day grace period"
                                    } else {
                                        "Send a reminder with UPI ID and due amount"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    ShareReceiptUtil.shareBulkOverdueReminders(
                                        context = context,
                                        profile = uiState.profile,
                                        overdueRecords = overdueInMonth
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("rent_remind_all_overdue_button")
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Remind All", style = MaterialTheme.typography.labelMedium)
                            }
                            if (uiState.profile.lateFeeEnabled && unappliedCount > 0) {
                                FilledTonalButton(
                                    onClick = onApplyLateFees,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("rent_apply_late_fees_button")
                                ) {
                                    Text("Apply Late Fees ($unappliedCount)", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Filter Chips
        item {
            val verifyingInMonth = uiState.monthRentRecords.count { it.rentStatus == RentStatus.VERIFYING }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RentFilter.entries) { filter ->
                    val chipLabel = when {
                        filter == RentFilter.OVERDUE && overdueInMonth.isNotEmpty() ->
                            "${filter.label} (${overdueInMonth.size})"
                        filter == RentFilter.VERIFYING && verifyingInMonth > 0 ->
                            "${filter.label} ($verifyingInMonth)"
                        else -> filter.label
                    }
                    FilterChip(
                        selected = uiState.rentFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(chipLabel) },
                        modifier = Modifier.testTag("rent_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (uiState.filteredRentRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Payments,
                    title = if (uiState.monthRentRecords.isEmpty()) {
                        stringResource(R.string.empty_rent_title)
                    } else {
                        "No ${uiState.rentFilter.label.lowercase()} invoices"
                    },
                    subtitle = if (uiState.monthRentRecords.isEmpty()) {
                        stringResource(R.string.empty_rent_subtitle)
                    } else {
                        "Switch the filter above to view all invoices for this month."
                    },
                    primaryActionLabel = if (uiState.monthRentRecords.isEmpty() && summary.activeTenants > 0) {
                        stringResource(R.string.btn_generate_dues)
                    } else null,
                    onPrimaryAction = if (uiState.monthRentRecords.isEmpty() && summary.activeTenants > 0) {
                        onGenerateDues
                    } else null
                )
            }
        } else {
            items(uiState.filteredRentRecords, key = { it.record.id }) { item ->
                RentInvoiceCard(
                    item = item,
                    profile = uiState.profile,
                    onOpenPaymentDialog = { onRecordPayment(item) },
                    onQuickMarkPaid = { onQuickMarkPaid(item) },
                    onApprovePayment = { onApprovePayment(item) },
                    onRejectPayment = { onRejectPayment(item) },
                    onEditBillCharges = { onEditBillCharges(item) },
                    onWaiveLateFee = { onWaiveLateFee(item) },
                    onShareReceipt = {
                        ShareReceiptUtil.shareRentReceipt(
                            context = context,
                            profile = uiState.profile,
                            tenantName = item.tenantName,
                            roomNumber = item.roomNumber,
                            bedLabel = item.bedLabel,
                            record = item.record
                        )
                    },
                    onShareReminder = {
                        ShareReceiptUtil.shareRentReminder(
                            context = context,
                            profile = uiState.profile,
                            details = item
                        )
                    }
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RentInvoiceCard(
    item: RentRecordWithDetails,
    profile: PgProfileEntity,
    onOpenPaymentDialog: () -> Unit,
    onQuickMarkPaid: () -> Unit,
    onApprovePayment: () -> Unit,
    onRejectPayment: () -> Unit,
    onEditBillCharges: () -> Unit,
    onWaiveLateFee: () -> Unit,
    onShareReceipt: () -> Unit,
    onShareReminder: () -> Unit
) {
    val record = item.record
    val currencySymbol = profile.currencySymbol

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenPaymentDialog)
            .testTag("rent_card_${record.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.tenantName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Room ${item.roomNumber}${if (item.bedLabel.isNotBlank()) " · ${item.bedLabel}" else ""}",
                        fontFamily = DmMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.isOverdue) {
                        OverdueBadge(item.overdueDays)
                    }
                    RentStatusBadge(item.rentStatus)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${BillingMonthUtil.formatCurrency(record.amountPaid, currencySymbol)} / ${BillingMonthUtil.formatCurrency(record.amountDue, currencySymbol)}",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (record.hasVariableCharges) {
                    val parts = buildList {
                        add("Base ${BillingMonthUtil.formatCurrency(record.effectiveBaseRent, currencySymbol)}")
                        if (record.electricityCharge != 0) {
                            add("Elec +${BillingMonthUtil.formatCurrency(record.electricityCharge, currencySymbol)}")
                        }
                        if (record.lateFeeApplied > 0) {
                            add("Late +${BillingMonthUtil.formatCurrency(record.lateFeeApplied, currencySymbol)}")
                        }
                        if (record.extraAdjustment != 0) {
                            val sign = if (record.extraAdjustment > 0) "+" else "-"
                            add("Adj $sign${BillingMonthUtil.formatCurrency(kotlin.math.abs(record.extraAdjustment), currencySymbol)}")
                        }
                    }
                    Text(
                        text = parts.joinToString(" · "),
                        fontFamily = DmMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                val metaText = when {
                    item.rentStatus == RentStatus.VERIFYING ->
                        "Submitted ${BillingMonthUtil.formatCurrency(record.submittedAmount.takeIf { it > 0 } ?: item.balanceDue, currencySymbol)} via ${record.submittedMode.ifBlank { "UPI" }} · Awaiting your check"
                    record.paymentMode.isNotBlank() && record.paidDateMillis != null ->
                        "${record.paymentMode} · ${BillingMonthUtil.formatDate(record.paidDateMillis)} · Tap card to edit"
                    item.balanceDue > 0 ->
                        "Balance: ${BillingMonthUtil.formatCurrency(item.balanceDue, currencySymbol)} · Tap card for partial"
                    else -> "Settled"
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Streamlined action bar per invoice status
            when (item.rentStatus) {
                RentStatus.VERIFYING -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Ref: ${record.submittedRef.ifBlank { "Not provided" }}",
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onApprovePayment,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("rent_verify_approve_${record.id}")
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Verify & Mark Paid", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = onRejectPayment,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("rent_verify_flag_${record.id}")
                                ) {
                                    Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Flag", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                RentStatus.PAID -> {
                    FilledTonalButton(
                        onClick = onShareReceipt,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("rent_share_receipt_${record.id}")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Receipt", style = MaterialTheme.typography.labelMedium)
                    }
                }

                RentStatus.PENDING, RentStatus.PARTIAL -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onQuickMarkPaid,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mark Paid", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = onShareReminder,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("rent_remind_${record.id}")
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remind", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onEditBillCharges,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("rent_edit_utility_${record.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = "Add utility charges",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (record.lateFeeApplied > 0 && item.rentStatus != RentStatus.PAID) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Late fee applied: ${BillingMonthUtil.formatCurrency(record.lateFeeApplied, currencySymbol)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    androidx.compose.material3.TextButton(
                        onClick = onWaiveLateFee,
                        modifier = Modifier.testTag("rent_waive_late_fee_${record.id}")
                    ) {
                        Text("Waive Fee", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (record.note.isNotBlank()) {
                Text(
                    text = "Note: ${record.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
