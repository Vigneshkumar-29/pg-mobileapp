package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bathroom
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.IssuePriority
import com.example.data.model.IssueStatus
import com.example.data.model.MaintenanceIssueEntity
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.MoveOutStatus
import com.example.data.model.RentRecordEntity
import com.example.data.model.RentStatus
import com.example.ui.components.AmberCapPillButton
import com.example.ui.components.BentoMiniMetricTile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FolderTabOption
import com.example.ui.components.FolderTabbedTray
import com.example.ui.components.GreetingHeaderRow
import com.example.ui.components.HeaderCircleIconButton
import com.example.ui.components.IssueStatusBadge
import com.example.ui.components.MoveOutStatusBadge
import com.example.ui.components.NestPgCard
import com.example.ui.components.PriorityBadge
import com.example.ui.components.RentStatusBadge
import com.example.ui.components.SplitMetricCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StepProgressTracker
import com.example.ui.components.issueStatusAccentColor
import com.example.ui.components.moveOutAccentColor
import com.example.ui.components.rentStatusAccentColor
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.EditorialHoney
import com.example.ui.theme.EditorialHoneyDeep
import com.example.ui.theme.EditorialInk
import com.example.ui.theme.LocalNestPgDarkTheme
import com.example.ui.util.BillingMonthUtil
import com.example.ui.util.ShareReceiptUtil
import com.example.ui.viewmodel.PgUiState

private enum class StayDeskTab(val label: String) {
    ROOM("My Room"),
    MOVE_OUT("Move-Out"),
    DESK("PG Desk")
}

private enum class CustomerIssueTab(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    RESOLVED("Resolved")
}

@Composable
fun CustomerStayScreen(
    uiState: PgUiState,
    onSignOut: () -> Unit,
    onRaiseComplaint: () -> Unit,
    onPayCurrentMonthRent: () -> Unit,
    onSubmitMoveOut: () -> Unit,
    onCancelMoveOut: (MoveOutNoticeEntity) -> Unit,
    onOpenRentTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val portal = uiState.customerPortal
    val tenant = portal.tenant
    val room = portal.room
    val profile = uiState.profile
    val currency = profile.currencySymbol

    if (tenant == null || !tenant.isActive) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateCard(
                icon = Icons.Filled.Bed,
                title = "Resident profile unavailable",
                subtitle = "Your stay record was marked vacated or removed by the PG Owner. Sign out to log in again.",
                primaryActionLabel = stringResource(R.string.action_sign_out),
                onPrimaryAction = onSignOut
            )
        }
        return
    }

    var selectedStayTab by rememberSaveable { mutableStateOf(StayDeskTab.ROOM) }
    val currentRent = portal.currentMonthRent
    val isPaid = portal.isCurrentMonthPaid
    val isVerifying = portal.isCurrentMonthVerifying
    val status = portal.currentMonthStatus
    val balance = portal.currentMonthBalance
    val activeMonthLabel = BillingMonthUtil.formatMonthLabel(
        currentRent?.billingMonth ?: portal.currentBillingMonth.ifBlank { BillingMonthUtil.currentMonthKey() }
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Editorial Resident Greeting Header
        item {
            GreetingHeaderRow(
                initials = BillingMonthUtil.initialsFor(tenant.fullName),
                greeting = "Hey,",
                displayName = tenant.fullName.substringBefore(" "),
                subtitleBadge = room?.let { "ROOM ${it.roomNumber}" } ?: tenant.bedLabel.uppercase(),
                trailingActions = {
                    HeaderCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = stringResource(R.string.cd_sign_out),
                        onClick = onSignOut,
                        testTag = "customer_sign_out_button"
                    )
                }
            )
        }

        // 2. Split Dual-Metric Summary Card (Rent Due | Deposit Held)
        item {
            SplitMetricCard(
                emblemIcon = Icons.Filled.Bed,
                leftLabel = when {
                    isPaid -> "$activeMonthLabel Paid"
                    isVerifying -> "Awaiting Check"
                    else -> "Rent Due"
                },
                leftValue = when {
                    isPaid -> BillingMonthUtil.formatCurrency(portal.currentMonthAmountPaid, currency)
                    isVerifying -> BillingMonthUtil.formatCurrency(
                        currentRent?.submittedAmount?.takeIf { it > 0 } ?: balance,
                        currency
                    )
                    else -> BillingMonthUtil.formatCurrency(balance, currency)
                },
                leftCaption = when {
                    isPaid -> "Verified receipt ready"
                    isVerifying -> "UTR submitted"
                    else -> "Due day ${profile.rentDueDay}"
                },
                rightValueColor = MaterialTheme.colorScheme.onSurface,
                onLeftClick = onOpenRentTab,
                rightLabel = "Deposit Held",
                rightValue = BillingMonthUtil.formatCurrency(tenant.securityDeposit, currency),
                rightCaption = tenant.bedLabel,
                onRightClick = { selectedStayTab = StayDeskTab.MOVE_OUT },
                modifier = Modifier.testTag("customer_rent_summary_card")
            )
        }

        // 2b. Bento 2-Column Resident Status Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoMiniMetricTile(
                    eyebrow = "My Room",
                    value = room?.let { "Room ${it.roomNumber}" } ?: tenant.bedLabel,
                    caption = "${tenant.bedLabel} · ${room?.sharingLabel ?: "Active stay"}",
                    darkStyle = true,
                    accentColor = EditorialHoney,
                    icon = Icons.Filled.Bed,
                    onClick = { selectedStayTab = StayDeskTab.ROOM },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 104.dp)
                        .testTag("customer_stay_bento_room")
                )
                BentoMiniMetricTile(
                    eyebrow = "Open Issues",
                    value = "${portal.openComplaintsCount}",
                    caption = if (portal.openComplaintsCount == 0) "All resolved" else "Tap to raise update",
                    darkStyle = false,
                    accentColor = if (portal.openComplaintsCount > 0) EditorialHoneyDeep else MaterialTheme.colorScheme.primary,
                    icon = if (portal.openComplaintsCount > 0) Icons.Filled.Build else Icons.Filled.CheckCircle,
                    onClick = onRaiseComplaint,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 104.dp)
                        .testTag("customer_stay_bento_issues")
                )
            }
        }

        // 3. Signature Dual Ink-Black + Amber-Cap Pill CTAs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AmberCapPillButton(
                    label = when {
                        isPaid && currentRent != null -> "Receipt"
                        isVerifying -> "View Rent"
                        else -> "Pay Rent"
                    },
                    icon = if (isPaid && currentRent != null) Icons.Filled.Share else Icons.Filled.Payments,
                    onClick = {
                        when {
                            isPaid && currentRent != null -> {
                                ShareReceiptUtil.shareRentReceipt(
                                    context = context,
                                    profile = profile,
                                    tenantName = tenant.fullName,
                                    roomNumber = room?.roomNumber ?: "-",
                                    bedLabel = tenant.bedLabel,
                                    record = currentRent
                                )
                            }
                            !isPaid && !isVerifying && balance > 0 -> onPayCurrentMonthRent()
                            else -> onOpenRentTab()
                        }
                    },
                    testTag = if (isPaid) "customer_stay_share_receipt_button" else "customer_stay_pay_rent_button",
                    modifier = Modifier.weight(1f)
                )
                AmberCapPillButton(
                    label = "Raise Issue",
                    icon = Icons.Filled.Build,
                    onClick = onRaiseComplaint,
                    useLightCap = true,
                    testTag = "customer_quick_complaint",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Payment flagged / verification notice banner if active
        if (currentRent != null && (isVerifying || currentRent.note.startsWith("Payment flagged:"))) {
            item {
                val flagged = !isVerifying && currentRent.note.startsWith("Payment flagged:")
                NestPgCard(
                    containerColor = if (flagged) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    borderColor = if (flagged) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    cornerRadius = 18.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (flagged) Icons.Filled.WarningAmber else Icons.Filled.HourglassTop,
                            contentDescription = null,
                            tint = if (flagged) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (flagged) {
                                currentRent.note
                            } else {
                                "Submitted via ${currentRent.submittedMode.ifBlank { "UPI" }} · UTR: ${currentRent.submittedRef}. Waiting for owner check."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (flagged) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // 4. Signature Folder-Tabbed Honey-Gold Resident Tray
        item {
            val stayTabs = listOf(
                FolderTabOption(StayDeskTab.ROOM.name, StayDeskTab.ROOM.label, testTag = "stay_tab_room"),
                FolderTabOption(
                    StayDeskTab.MOVE_OUT.name,
                    StayDeskTab.MOVE_OUT.label,
                    count = if (portal.moveOutNotice != null) 1 else null,
                    testTag = "stay_tab_moveout"
                ),
                FolderTabOption(StayDeskTab.DESK.name, StayDeskTab.DESK.label, testTag = "stay_tab_desk")
            )

            FolderTabbedTray(
                tabs = stayTabs,
                selectedTabId = selectedStayTab.name,
                onSelectTab = { id ->
                    StayDeskTab.entries.firstOrNull { it.name == id }?.let { selectedStayTab = it }
                },
                title = profile.propertyName.ifBlank { "My Residence" }
            ) {
                when (selectedStayTab) {
                    StayDeskTab.ROOM -> {
                        NestPgCard(cornerRadius = 18.dp) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "My Room & Bed",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = if (room != null) {
                                                "Room ${room.roomNumber} · Floor ${room.floor} · ${room.sharingLabel}"
                                            } else {
                                                tenant.bedLabel
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        text = tenant.bedLabel,
                                        containerColor = EditorialInk,
                                        contentColor = EditorialHoney
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StayMetricChip(
                                        label = "Monthly Rent",
                                        value = BillingMonthUtil.formatCurrency(tenant.monthlyRent, currency),
                                        modifier = Modifier.weight(1f)
                                    )
                                    StayMetricChip(
                                        label = "Check-In",
                                        value = BillingMonthUtil.formatDate(tenant.checkInDateMillis),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RentStatusBadge(status)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (room?.hasAc == true) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Filled.AcUnit,
                                                    contentDescription = "AC",
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text("AC", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        if (room?.hasAttachedBath == true) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Filled.Bathroom,
                                                    contentDescription = "Attached Bathroom",
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text("Bath", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    StayDeskTab.MOVE_OUT -> {
                        CustomerMoveOutCard(
                            depositHeld = tenant.securityDeposit,
                            pendingBalance = portal.currentPendingBalance,
                            notice = portal.moveOutNotice,
                            currencySymbol = currency,
                            onSubmitMoveOut = onSubmitMoveOut,
                            onCancelMoveOut = onCancelMoveOut
                        )
                    }

                    StayDeskTab.DESK -> {
                        NestPgCard(cornerRadius = 18.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column {
                                    Text(
                                        text = profile.managerName.ifBlank { "PG Management Desk" },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = profile.address.ifBlank { profile.propertyName },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (profile.managerPhone.isNotBlank()) {
                                        Text(
                                            text = profile.managerPhone,
                                            fontFamily = DmMonoFontFamily,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (profile.managerPhone.isNotBlank()) {
                                    Button(
                                        onClick = { ShareReceiptUtil.dialPhoneSafely(context, profile.managerPhone) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("customer_quick_call_manager")
                                    ) {
                                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.customer_call_manager))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(104.dp)) }
    }
}

@Composable
private fun CustomerMoveOutCard(
    depositHeld: Int,
    pendingBalance: Int,
    notice: MoveOutNoticeEntity?,
    currencySymbol: String,
    onSubmitMoveOut: () -> Unit,
    onCancelMoveOut: (MoveOutNoticeEntity) -> Unit
) {
    val accentColor = notice?.let { moveOutAccentColor(it.moveOutStatus) }
    NestPgCard(
        accentColor = accentColor,
        cornerRadius = 20.dp,
        modifier = Modifier.testTag("customer_moveout_card")
    ) {
        Column(
            modifier = Modifier.padding(start = if (accentColor != null) 18.dp else 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Move-Out & Deposit",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                if (notice != null) {
                    MoveOutStatusBadge(notice.moveOutStatus)
                }
            }

            if (notice == null) {
                Text(
                    text = "Planning to vacate? Submit a timestamped 30-day digital notice to lock in your ${BillingMonthUtil.formatCurrency(depositHeld, currencySymbol)} security deposit settlement.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onSubmitMoveOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_give_moveout_notice_button")
                ) {
                    Text("Give Move-Out Notice")
                }
            } else {
                val estimatedRefund = if (notice.moveOutStatus == MoveOutStatus.SETTLED) {
                    notice.netRefundAmount
                } else {
                    (notice.depositHeld - pendingBalance).coerceAtLeast(0)
                }
                if (notice.moveOutStatus != MoveOutStatus.CANCELLED) {
                    val moveOutStep = when (notice.moveOutStatus) {
                        MoveOutStatus.REQUESTED -> 0
                        MoveOutStatus.APPROVED -> 1
                        MoveOutStatus.SETTLED -> 2
                        MoveOutStatus.CANCELLED -> 0
                    }
                    StepProgressTracker(
                        steps = listOf("Requested", "Approved", "Settled"),
                        activeStepIndex = moveOutStep,
                        accentColor = moveOutAccentColor(notice.moveOutStatus),
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Planned Vacate: ${BillingMonthUtil.formatDate(notice.plannedVacateDateMillis)}",
                            fontFamily = DmMonoFontFamily,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Notice filed on ${BillingMonthUtil.formatDate(notice.noticeDateMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (notice.reason.isNotBlank()) {
                            Text(
                                text = "Reason: ${notice.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (notice.moveOutStatus == MoveOutStatus.SETTLED) "Settled Net Refund" else "Est. Deposit Refund",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = BillingMonthUtil.formatCurrency(estimatedRefund, currencySymbol),
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (notice.moveOutStatus == MoveOutStatus.SETTLED && pendingBalance > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Amount Still Owed",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = BillingMonthUtil.formatCurrency(pendingBalance, currencySymbol),
                                    fontFamily = DmMonoFontFamily,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("customer_moveout_still_owed_text")
                                )
                            }
                        }
                    }
                }
                if (notice.moveOutStatus == MoveOutStatus.REQUESTED) {
                    TextButton(
                        onClick = { onCancelMoveOut(notice) },
                        modifier = Modifier.testTag("customer_cancel_moveout_button")
                    ) {
                        Text("Withdraw Notice")
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerRentScreen(
    uiState: PgUiState,
    onPayForMonth: (
        billingMonth: String,
        amountDue: Int,
        balanceDue: Int,
        baseRent: Int,
        electricityCharge: Int,
        extraAdjustment: Int,
        lateFeeApplied: Int
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val portal = uiState.customerPortal
    val tenant = portal.tenant
    val room = portal.room
    val currency = uiState.profile.currencySymbol
    val currentMonthKey = portal.currentBillingMonth.ifBlank { BillingMonthUtil.currentMonthKey() }
    val hasUnbilledCurrentMonth = tenant != null && tenant.isActive && portal.currentMonthRent == null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.customer_my_rent_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Due day ${uiState.profile.rentDueDay} · Monthly rent ${BillingMonthUtil.formatCurrency(tenant?.monthlyRent ?: 0, currency)}",
                    fontFamily = DmMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            val isDark = LocalNestPgDarkTheme.current
            NestPgCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                cornerRadius = 22.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Total Paid", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = BillingMonthUtil.formatCurrency(portal.totalPaidAllTime, currency),
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Pending", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = BillingMonthUtil.formatCurrency(portal.currentPendingBalance, currency),
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = if (portal.currentPendingBalance > 0) {
                                if (isDark) EditorialHoney else EditorialHoneyDeep
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Deposit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = BillingMonthUtil.formatCurrency(tenant?.securityDeposit ?: 0, currency),
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // If Owner hasn't generated this month's bill yet, still let Customer pay their Owner-set monthly rent
        if (hasUnbilledCurrentMonth && tenant != null) {
            item {
                NestPgCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    cornerRadius = 20.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${BillingMonthUtil.formatMonthLabel(currentMonthKey)} · Current Month",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Owner-set rent: ${BillingMonthUtil.formatCurrency(tenant.monthlyRent, currency)}",
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = {
                                onPayForMonth(
                                    currentMonthKey,
                                    tenant.monthlyRent,
                                    tenant.monthlyRent,
                                    tenant.monthlyRent,
                                    0,
                                    0,
                                    0
                                )
                            },
                            modifier = Modifier.testTag("customer_pay_unbilled_month_button")
                        ) {
                            Text(stringResource(R.string.customer_pay_now))
                        }
                    }
                }
            }
        }

        if (portal.rentHistory.isEmpty() && !hasUnbilledCurrentMonth) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Payments,
                    title = "No rent invoices yet",
                    subtitle = "Your monthly rent bills and payment receipts will appear here."
                )
            }
        } else {
            items(portal.rentHistory, key = { it.id }) { record ->
                CustomerRentReceiptCard(
                    record = record,
                    currencySymbol = currency,
                    onPayNow = {
                        val balance = (record.amountDue - record.amountPaid).coerceAtLeast(0)
                        onPayForMonth(
                            record.billingMonth,
                            record.amountDue,
                            balance,
                            record.effectiveBaseRent,
                            record.electricityCharge,
                            record.extraAdjustment,
                            record.lateFeeApplied
                        )
                    },
                    onShareReceipt = {
                        if (tenant != null) {
                            ShareReceiptUtil.shareRentReceipt(
                                context = context,
                                profile = uiState.profile,
                                tenantName = tenant.fullName,
                                roomNumber = room?.roomNumber ?: "-",
                                bedLabel = tenant.bedLabel,
                                record = record
                            )
                        }
                    }
                )
            }
        }

        item { Spacer(Modifier.height(104.dp)) }
    }
}

@Composable
private fun CustomerRentReceiptCard(
    record: RentRecordEntity,
    currencySymbol: String,
    onPayNow: () -> Unit,
    onShareReceipt: () -> Unit
) {
    val status = RentStatus.fromName(record.status)
    val balance = (record.amountDue - record.amountPaid).coerceAtLeast(0)
    val accentColor = rentStatusAccentColor(status)

    NestPgCard(
        accentColor = accentColor,
        cornerRadius = 18.dp,
        modifier = Modifier.testTag("customer_rent_receipt_${record.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = BillingMonthUtil.formatMonthLabel(record.billingMonth),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                RentStatusBadge(status)
            }

            if (record.hasVariableCharges) {
                val breakdown = buildList {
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
                }.joinToString(" · ")
                Text(
                    text = breakdown,
                    fontFamily = DmMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Fintech receipt row: paid breakdown left, prominent status amount right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Paid ${BillingMonthUtil.formatCurrency(record.amountPaid, currencySymbol)} of ${BillingMonthUtil.formatCurrency(record.amountDue, currencySymbol)}",
                        fontFamily = DmMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (balance > 0 && status != RentStatus.VERIFYING) {
                        Text(
                            text = "Tap Pay Now to settle",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = when (status) {
                            RentStatus.PAID -> "PAID"
                            RentStatus.VERIFYING -> "SUBMITTED"
                            else -> "DUE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when (status) {
                            RentStatus.PAID -> BillingMonthUtil.formatCurrency(record.amountPaid, currencySymbol)
                            RentStatus.VERIFYING -> BillingMonthUtil.formatCurrency(
                                record.submittedAmount.takeIf { it > 0 } ?: balance,
                                currencySymbol
                            )
                            else -> BillingMonthUtil.formatCurrency(balance, currencySymbol)
                        },
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = accentColor
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    status == RentStatus.PAID -> {
                        FilledTonalButton(
                            onClick = onShareReceipt,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("customer_share_receipt_${record.id}")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Receipt",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    status == RentStatus.VERIFYING -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HourglassTop,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Verifying",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = accentColor
                            )
                        }
                    }
                    balance > 0 -> {
                        Button(
                            onClick = onPayNow,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("customer_pay_invoice_${record.id}")
                        ) {
                            Text(
                                text = stringResource(R.string.customer_pay_now),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (status == RentStatus.VERIFYING) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Submitted ${BillingMonthUtil.formatCurrency(record.submittedAmount.takeIf { it > 0 } ?: balance, currencySymbol)} via ${record.submittedMode.ifBlank { "UPI" }} · UTR: ${record.submittedRef.ifBlank { "—" }}. Waiting for PG Owner confirmation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            val meta = buildString {
                if (record.paymentMode.isNotBlank()) append("Paid via ${record.paymentMode}")
                if (record.paidDateMillis != null) {
                    if (isNotEmpty()) append(" · ")
                    append(BillingMonthUtil.formatDate(record.paidDateMillis))
                }
            }
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (record.note.isNotBlank()) {
                if (record.note.startsWith("Payment flagged:") && status != RentStatus.PAID) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = record.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Ref: ${record.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun CustomerComplaintsScreen(
    uiState: PgUiState,
    onRaiseComplaint: () -> Unit,
    modifier: Modifier = Modifier
) {
    val portal = uiState.customerPortal
    val issues = portal.myIssues
    var selectedTab by rememberSaveable { mutableStateOf(CustomerIssueTab.ALL) }
    val activeIssues = issues.filter { IssueStatus.fromName(it.status) != IssueStatus.RESOLVED }
    val resolvedIssues = issues.filter { IssueStatus.fromName(it.status) == IssueStatus.RESOLVED }
    val visibleIssues = when (selectedTab) {
        CustomerIssueTab.ALL -> issues
        CustomerIssueTab.ACTIVE -> activeIssues
        CustomerIssueTab.RESOLVED -> resolvedIssues
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.customer_complaints_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${portal.openComplaintsCount} Active · ${issues.size} Total Requests",
                    fontFamily = DmMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            val tabs = listOf(
                FolderTabOption(CustomerIssueTab.ALL.name, "All", count = issues.size, testTag = "cissue_tab_all"),
                FolderTabOption(CustomerIssueTab.ACTIVE.name, "Active", count = activeIssues.size, testTag = "cissue_tab_active"),
                FolderTabOption(CustomerIssueTab.RESOLVED.name, "Resolved", count = resolvedIssues.size, testTag = "cissue_tab_resolved")
            )
            FolderTabbedTray(
                tabs = tabs,
                selectedTabId = selectedTab.name,
                onSelectTab = { id ->
                    CustomerIssueTab.entries.firstOrNull { it.name == id }?.let { selectedTab = it }
                },
                title = "My Requests"
            ) {
                if (visibleIssues.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Build,
                        title = if (issues.isEmpty()) "No complaints raised yet" else "No ${selectedTab.label.lowercase()} complaints",
                        subtitle = "Need plumbing, Wi-Fi, electrical, or housekeeping help? Log a request and track when the PG Owner resolves it.",
                        primaryActionLabel = stringResource(R.string.customer_raise_complaint),
                        onPrimaryAction = onRaiseComplaint
                    )
                } else {
                    visibleIssues.forEach { issue ->
                        CustomerComplaintCard(issue = issue)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(148.dp)) }
    }
}

@Composable
private fun CustomerComplaintCard(issue: MaintenanceIssueEntity) {
    val status = IssueStatus.fromName(issue.status)
    val priority = IssuePriority.fromName(issue.priority)
    val accentColor = issueStatusAccentColor(status)
    val stepIndex = when (status) {
        IssueStatus.OPEN -> 0
        IssueStatus.IN_PROGRESS -> 1
        IssueStatus.RESOLVED -> 2
    }

    NestPgCard(
        accentColor = accentColor,
        cornerRadius = 18.dp,
        modifier = Modifier.testTag("customer_complaint_card_${issue.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PriorityBadge(priority)
                    IssueStatusBadge(status)
                }
                Text(
                    text = BillingMonthUtil.formatDate(issue.createdAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = issue.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "${issue.roomNumberLabel} · ${issue.category}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (issue.description.isNotBlank()) {
                Text(
                    text = issue.description,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            StepProgressTracker(
                steps = listOf("Open", "In Progress", "Resolved"),
                activeStepIndex = stepIndex,
                accentColor = accentColor,
                modifier = Modifier.padding(vertical = 2.dp)
            )

            if (status == IssueStatus.RESOLVED && issue.resolvedAtMillis != null) {
                Text(
                    text = "Resolved on ${BillingMonthUtil.formatDate(issue.resolvedAtMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun StayMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
