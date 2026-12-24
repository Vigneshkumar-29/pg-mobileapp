package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.PgProfileEntity
import com.example.data.model.RentRecordWithDetails
import com.example.data.model.RentStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FolderTabOption
import com.example.ui.components.FolderTabbedTray
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.NestPgCard
import com.example.ui.components.OverdueBadge
import com.example.ui.components.RentStatusBadge
import com.example.ui.components.rentStatusAccentColor
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.EditorialHoney
import com.example.ui.theme.EditorialHoneyDeep
import com.example.ui.theme.EditorialInk
import com.example.ui.theme.LocalNestPgDarkTheme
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
    onSearchChange: (String) -> Unit,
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
            val isDark = LocalNestPgDarkTheme.current
            NestPgCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                cornerRadius = 22.dp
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
                                color = MaterialTheme.colorScheme.onSurface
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
                                color = if (isDark) EditorialHoney else EditorialHoneyDeep
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (summary.collectionPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = if (isDark) EditorialHoney else EditorialInk,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                NestPgCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                    accentColor = MaterialTheme.colorScheme.error,
                    cornerRadius = 18.dp,
                    modifier = Modifier.testTag("rent_overdue_banner")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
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
                                    color = MaterialTheme.colorScheme.onErrorContainer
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
                                Text(
                                    text = "Remind All",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (uiState.profile.lateFeeEnabled && unappliedCount > 0) {
                                FilledTonalButton(
                                    onClick = onApplyLateFees,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("rent_apply_late_fees_button")
                                ) {
                                    Text(
                                        text = "Late Fees ($unappliedCount)",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.monthRentRecords.isNotEmpty() || uiState.rentSearchQuery.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = uiState.rentSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search name, room, phone or note...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.rentSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.testTag("rent_search_clear_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rent_search_input")
                )
            }
        }

        // Filter Tabs & Invoice Ledger inside Signature Honey-Gold FolderTabbedTray
        item {
            val verifyingInMonth = uiState.monthRentRecords.count { it.rentStatus == RentStatus.VERIFYING }
            val paidInMonth = uiState.monthRentRecords.count { it.rentStatus == RentStatus.PAID }
            val unpaidInMonth = uiState.monthRentRecords.count { it.rentStatus != RentStatus.PAID }
            val pendingInMonth = uiState.monthRentRecords.count { it.rentStatus == RentStatus.PENDING }
            val partialInMonth = uiState.monthRentRecords.count { it.rentStatus == RentStatus.PARTIAL }
            val tabs = RentFilter.entries.map { filter ->
                val count = when (filter) {
                    RentFilter.ALL -> uiState.monthRentRecords.size
                    RentFilter.UNPAID -> unpaidInMonth
                    RentFilter.OVERDUE -> overdueInMonth.size
                    RentFilter.VERIFYING -> verifyingInMonth
                    RentFilter.PENDING -> pendingInMonth
                    RentFilter.PARTIAL -> partialInMonth
                    RentFilter.PAID -> paidInMonth
                }
                FolderTabOption(
                    id = filter.name,
                    label = filter.label,
                    count = count,
                    testTag = "rent_filter_${filter.name.lowercase()}"
                )
            }

            FolderTabbedTray(
                tabs = tabs,
                selectedTabId = uiState.rentFilter.name,
                onSelectTab = { id ->
                    RentFilter.entries.firstOrNull { it.name == id }?.let(onSelectFilter)
                },
                title = "Monthly Ledger"
            ) {
                if (uiState.filteredRentRecords.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Payments,
                        title = when {
                            uiState.monthRentRecords.isEmpty() -> stringResource(R.string.empty_rent_title)
                            uiState.rentSearchQuery.isNotBlank() -> "No invoices match \"${uiState.rentSearchQuery.trim()}\""
                            else -> "No ${uiState.rentFilter.label.lowercase()} invoices"
                        },
                        subtitle = when {
                            uiState.monthRentRecords.isEmpty() -> stringResource(R.string.empty_rent_subtitle)
                            uiState.rentSearchQuery.isNotBlank() -> "Try clearing your search or switching tabs."
                            else -> "Switch the tab above to view other invoices for this month."
                        },
                        primaryActionLabel = if (uiState.monthRentRecords.isEmpty() && summary.activeTenants > 0) {
                            stringResource(R.string.btn_generate_dues)
                        } else null,
                        onPrimaryAction = if (uiState.monthRentRecords.isEmpty() && summary.activeTenants > 0) {
                            onGenerateDues
                        } else null
                    )
                } else {
                    uiState.filteredRentRecords.forEach { item ->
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
            }
        }

        item { Spacer(Modifier.height(104.dp)) }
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
    val accentColor = rentStatusAccentColor(item.rentStatus, item.isOverdue)

    NestPgCard(
        accentColor = accentColor,
        cornerRadius = 18.dp,
        onClick = onOpenPaymentDialog,
        modifier = Modifier.testTag("rent_card_${record.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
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
                Spacer(Modifier.width(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (item.isOverdue) {
                        OverdueBadge(item.overdueDays)
                    }
                    RentStatusBadge(item.rentStatus)
                }
            }

            // Fintech ledger financial row: breakdown meta left, prominent amount right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Paid ${BillingMonthUtil.formatCurrency(record.amountPaid, currencySymbol)} of ${BillingMonthUtil.formatCurrency(record.amountDue, currencySymbol)}",
                        fontFamily = DmMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            "Submitted via ${record.submittedMode.ifBlank { "UPI" }} · Awaiting check"
                        record.paymentMode.isNotBlank() && record.paidDateMillis != null ->
                            "${record.paymentMode} · ${BillingMonthUtil.formatDate(record.paidDateMillis)}"
                        item.balanceDue > 0 ->
                            "Tap card for partial payment"
                        else -> "Settled"
                    }
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = when (item.rentStatus) {
                            RentStatus.PAID -> "PAID"
                            RentStatus.VERIFYING -> "SUBMITTED"
                            else -> "BALANCE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when (item.rentStatus) {
                            RentStatus.PAID -> BillingMonthUtil.formatCurrency(record.amountPaid, currencySymbol)
                            RentStatus.VERIFYING -> BillingMonthUtil.formatCurrency(
                                record.submittedAmount.takeIf { it > 0 } ?: item.balanceDue,
                                currencySymbol
                            )
                            else -> BillingMonthUtil.formatCurrency(item.balanceDue, currencySymbol)
                        },
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = accentColor
                    )
                }
            }

            // Streamlined action bar per invoice status
            when (item.rentStatus) {
                RentStatus.VERIFYING -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                    Text(
                                        text = "Verify & Paid",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                OutlinedButton(
                                    onClick = onRejectPayment,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("rent_verify_flag_${record.id}")
                                ) {
                                    Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Flag",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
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
                        Text(
                            text = "Share Receipt",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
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
                            Text(
                                text = "Mark Paid",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        FilledTonalButton(
                            onClick = onShareReminder,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("rent_remind_${record.id}")
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Remind",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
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
            } else if (record.lateFeeWaived && item.rentStatus != RentStatus.PAID) {
                Text(
                    text = "Late fee waived",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("rent_late_fee_waived_${record.id}")
                )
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
