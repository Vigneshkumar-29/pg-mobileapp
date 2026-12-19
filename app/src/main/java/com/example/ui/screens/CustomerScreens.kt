package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IssueStatusBadge
import com.example.ui.components.MoveOutStatusBadge
import com.example.ui.components.PriorityBadge
import com.example.ui.components.RentStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.util.BillingMonthUtil
import com.example.ui.util.ShareReceiptUtil
import com.example.ui.viewmodel.PgUiState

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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Personalized Resident Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_pg_hero_1797341423109),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x550E2D2B), Color(0xDD0B2422))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xCCDA6941),
                            contentColor = Color.White,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "RESIDENT · ${room?.let { "ROOM ${it.roomNumber}" } ?: "ASSIGNED"}",
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        FilledTonalIconButton(
                            onClick = onSignOut,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color(0xAA102C2A),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("customer_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.cd_sign_out)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Welcome, ${tenant.fullName.substringBefore(" ")}",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${profile.propertyName} · ${tenant.bedLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE5F2F0),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Room & Stay Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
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
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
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
                            label = "Deposit Held",
                            value = BillingMonthUtil.formatCurrency(tenant.securityDeposit, currency),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Checked in ${BillingMonthUtil.formatDate(tenant.checkInDateMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (room?.hasAc == true) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.AcUnit,
                                        contentDescription = "AC",
                                        tint = MaterialTheme.colorScheme.primary,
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
                                        tint = MaterialTheme.colorScheme.primary,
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

        // Current Rent Status Card
        item {
            val currentRent = portal.currentMonthRent
            val isPaid = portal.isCurrentMonthPaid
            val isVerifying = portal.isCurrentMonthVerifying
            val status = portal.currentMonthStatus
            val balance = portal.currentMonthBalance
            val activeMonthLabel = BillingMonthUtil.formatMonthLabel(
                currentRent?.billingMonth ?: portal.currentBillingMonth.ifBlank { BillingMonthUtil.currentMonthKey() }
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenRentTab)
                    .testTag("customer_rent_summary_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Rent · $activeMonthLabel",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Due by day ${profile.rentDueDay} · Set by PG Owner",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        RentStatusBadge(status)
                    }

                    if (currentRent != null && currentRent.hasVariableCharges) {
                        val breakdown = buildList {
                            add("Base ${BillingMonthUtil.formatCurrency(currentRent.effectiveBaseRent, currency)}")
                            if (currentRent.electricityCharge != 0) {
                                add("Elec +${BillingMonthUtil.formatCurrency(currentRent.electricityCharge, currency)}")
                            }
                            if (currentRent.lateFeeApplied > 0) {
                                add("Late +${BillingMonthUtil.formatCurrency(currentRent.lateFeeApplied, currency)}")
                            }
                            if (currentRent.extraAdjustment != 0) {
                                val sign = if (currentRent.extraAdjustment > 0) "+" else "-"
                                add("Adj $sign${BillingMonthUtil.formatCurrency(kotlin.math.abs(currentRent.extraAdjustment), currency)}")
                            }
                        }.joinToString(" · ")
                        Text(
                            text = breakdown,
                            fontFamily = DmMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = when {
                                    isPaid -> "Verified Paid"
                                    isVerifying -> "Awaiting Owner Check"
                                    else -> "Amount Due"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = when {
                                    isPaid -> BillingMonthUtil.formatCurrency(portal.currentMonthAmountPaid, currency)
                                    isVerifying -> BillingMonthUtil.formatCurrency(
                                        currentRent?.submittedAmount?.takeIf { it > 0 } ?: balance,
                                        currency
                                    )
                                    else -> BillingMonthUtil.formatCurrency(balance, currency)
                                },
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = if (isPaid) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                }
                            )
                        }
                        when {
                            isPaid && currentRent != null -> {
                                FilledTonalButton(
                                    onClick = {
                                        ShareReceiptUtil.shareRentReceipt(
                                            context = context,
                                            profile = profile,
                                            tenantName = tenant.fullName,
                                            roomNumber = room?.roomNumber ?: "-",
                                            bedLabel = tenant.bedLabel,
                                            record = currentRent
                                        )
                                    },
                                    modifier = Modifier.testTag("customer_stay_share_receipt_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Receipt")
                                }
                            }
                            isVerifying -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.HourglassTop,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Verifying UTR",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            !isPaid && balance > 0 -> {
                                Button(
                                    onClick = onPayCurrentMonthRent,
                                    modifier = Modifier.testTag("customer_stay_pay_rent_button")
                                ) {
                                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.customer_pay_rent))
                                }
                            }
                            else -> {
                                TextButton(onClick = onOpenRentTab) {
                                    Text("View Rent")
                                }
                            }
                        }
                    }

                    if (isVerifying && currentRent != null) {
                        Text(
                            text = "Submitted via ${currentRent.submittedMode.ifBlank { "UPI" }} · UTR: ${currentRent.submittedRef}",
                            fontFamily = DmMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (currentRent != null && currentRent.note.startsWith("Payment flagged:")) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = currentRent.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Move-Out Notice & Deposit Protection Card
        item {
            CustomerMoveOutCard(
                depositHeld = tenant.securityDeposit,
                pendingBalance = portal.currentPendingBalance,
                notice = portal.moveOutNotice,
                currencySymbol = currency,
                onSubmitMoveOut = onSubmitMoveOut,
                onCancelMoveOut = onCancelMoveOut
            )
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CustomerQuickTile(
                    icon = Icons.Filled.Build,
                    label = stringResource(R.string.customer_raise_complaint),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onRaiseComplaint,
                    testTag = "customer_quick_complaint",
                    modifier = Modifier.weight(1f)
                )
                CustomerQuickTile(
                    icon = Icons.Filled.Call,
                    label = stringResource(R.string.customer_call_manager),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        if (profile.managerPhone.isNotBlank()) {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${profile.managerPhone}"))
                            context.startActivity(intent)
                        }
                    },
                    testTag = "customer_quick_call_manager",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Compact PG Management Contact Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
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
                            text = profile.managerName.ifBlank { "PG Management Desk" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = profile.address.ifBlank { profile.propertyName },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (profile.managerPhone.isNotBlank()) {
                        Spacer(Modifier.width(10.dp))
                        FilledTonalButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${profile.managerPhone}"))
                                context.startActivity(intent)
                            }
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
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
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_moveout_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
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
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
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
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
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
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Pending", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = BillingMonthUtil.formatCurrency(portal.currentPendingBalance, currency),
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = if (portal.currentPendingBalance > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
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
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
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

        item { Spacer(Modifier.height(24.dp)) }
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

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_rent_receipt_${record.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Paid ${BillingMonthUtil.formatCurrency(record.amountPaid, currencySymbol)} / ${BillingMonthUtil.formatCurrency(record.amountDue, currencySymbol)}",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (balance > 0 && status != RentStatus.VERIFYING) {
                        Text(
                            text = "Due ${BillingMonthUtil.formatCurrency(balance, currencySymbol)}",
                            fontFamily = DmMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                when {
                    status == RentStatus.PAID -> {
                        FilledTonalButton(
                            onClick = onShareReceipt,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("customer_share_receipt_${record.id}")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Receipt", style = MaterialTheme.typography.labelMedium)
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
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Verifying",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    balance > 0 -> {
                        Button(
                            onClick = onPayNow,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("customer_pay_invoice_${record.id}")
                        ) {
                            Text(
                                text = stringResource(R.string.customer_pay_now),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            if (status == RentStatus.VERIFYING) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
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
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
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

        if (issues.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Build,
                    title = "No complaints raised yet",
                    subtitle = "Need plumbing, Wi-Fi, electrical, or housekeeping help? Log a request and track when the PG Owner resolves it.",
                    primaryActionLabel = stringResource(R.string.customer_raise_complaint),
                    onPrimaryAction = onRaiseComplaint
                )
            }
        } else {
            items(issues, key = { it.id }) { issue ->
                CustomerComplaintCard(issue = issue)
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
private fun CustomerComplaintCard(issue: MaintenanceIssueEntity) {
    val status = IssueStatus.fromName(issue.status)
    val priority = IssuePriority.fromName(issue.priority)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_complaint_card_${issue.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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

@Composable
private fun CustomerQuickTile(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
