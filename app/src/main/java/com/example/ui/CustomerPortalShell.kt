package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CustomerComplaintDialog
import com.example.ui.components.CustomerPayRentDialog
import com.example.ui.components.SubmitMoveOutDialog
import com.example.ui.screens.CustomerComplaintsScreen
import com.example.ui.screens.CustomerProfileScreen
import com.example.ui.screens.CustomerRentScreen
import com.example.ui.screens.CustomerStayScreen
import com.example.ui.util.BillingMonthUtil
import com.example.ui.viewmodel.PgUiState
import com.example.ui.viewmodel.PgViewModel

private data class PayRentTarget(
    val billingMonth: String,
    val ownerSetMonthlyRent: Int,
    val amountPayableNow: Int,
    val baseRent: Int,
    val electricityCharge: Int,
    val extraAdjustment: Int,
    val lateFeeApplied: Int
)

enum class CustomerDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    STAY(R.string.cnav_stay, Icons.Filled.Bed, Icons.Outlined.Bed, "cnav_stay"),
    RENT(R.string.cnav_rent, Icons.Filled.Payments, Icons.Outlined.Payments, "cnav_rent"),
    COMPLAINTS(R.string.cnav_complaints, Icons.Filled.Build, Icons.Outlined.Build, "cnav_complaints"),
    PROFILE(R.string.cnav_profile, Icons.Filled.Person, Icons.Outlined.Person, "cnav_profile")
}

@Composable
fun CustomerPortalShell(
    uiState: PgUiState,
    viewModel: PgViewModel,
    snackbarHostState: SnackbarHostState
) {
    var currentDestination by remember { mutableStateOf(CustomerDestination.STAY) }
    var showComplaintDialog by remember { mutableStateOf(false) }
    var showMoveOutDialog by remember { mutableStateOf(false) }
    var payRentTarget by remember { mutableStateOf<PayRentTarget?>(null) }

    BackHandler(enabled = currentDestination != CustomerDestination.STAY) {
        currentDestination = CustomerDestination.STAY
    }

    val openComplaints = uiState.customerPortal.openComplaintsCount
    val hasPendingRent = uiState.customerPortal.currentPendingBalance > 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        CustomerDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            when {
                                                dest == CustomerDestination.COMPLAINTS && openComplaints > 0 ->
                                                    Badge { Text(openComplaints.toString()) }
                                                dest == CustomerDestination.RENT && hasPendingRent ->
                                                    Badge()
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentDestination == CustomerDestination.COMPLAINTS && uiState.customerPortal.tenant != null) {
                    ExtendedFloatingActionButton(
                        onClick = { showComplaintDialog = true },
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.customer_raise_complaint)) },
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.testTag("fab_customer_complaint")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        CustomerDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            when {
                                                dest == CustomerDestination.COMPLAINTS && openComplaints > 0 ->
                                                    Badge { Text(openComplaints.toString()) }
                                                dest == CustomerDestination.RENT && hasPendingRent ->
                                                    Badge()
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 840.dp)

                    when (currentDestination) {
                        CustomerDestination.STAY -> {
                            CustomerStayScreen(
                                uiState = uiState,
                                onSignOut = { viewModel.logout() },
                                onRaiseComplaint = { showComplaintDialog = true },
                                onPayCurrentMonthRent = {
                                    val portal = uiState.customerPortal
                                    val curRent = portal.currentMonthRent
                                    val month = curRent?.billingMonth
                                        ?: portal.currentBillingMonth.ifBlank { BillingMonthUtil.currentMonthKey() }
                                    payRentTarget = PayRentTarget(
                                        billingMonth = month,
                                        ownerSetMonthlyRent = portal.currentMonthAmountDue,
                                        amountPayableNow = portal.currentMonthBalance,
                                        baseRent = curRent?.effectiveBaseRent ?: portal.currentMonthAmountDue,
                                        electricityCharge = curRent?.electricityCharge ?: 0,
                                        extraAdjustment = curRent?.extraAdjustment ?: 0,
                                        lateFeeApplied = curRent?.lateFeeApplied ?: 0
                                    )
                                },
                                onSubmitMoveOut = { showMoveOutDialog = true },
                                onCancelMoveOut = { viewModel.cancelMoveOutNotice(it) },
                                onOpenRentTab = { currentDestination = CustomerDestination.RENT },
                                modifier = contentModifier
                            )
                        }

                        CustomerDestination.RENT -> {
                            CustomerRentScreen(
                                uiState = uiState,
                                onPayForMonth = { month, monthlyRent, balanceDue, baseRent, elec, adj, lateFee ->
                                    payRentTarget = PayRentTarget(
                                        billingMonth = month,
                                        ownerSetMonthlyRent = monthlyRent,
                                        amountPayableNow = balanceDue,
                                        baseRent = baseRent,
                                        electricityCharge = elec,
                                        extraAdjustment = adj,
                                        lateFeeApplied = lateFee
                                    )
                                },
                                modifier = contentModifier
                            )
                        }

                        CustomerDestination.COMPLAINTS -> {
                            CustomerComplaintsScreen(
                                uiState = uiState,
                                onRaiseComplaint = { showComplaintDialog = true },
                                modifier = contentModifier
                            )
                        }

                        CustomerDestination.PROFILE -> {
                            CustomerProfileScreen(
                                uiState = uiState,
                                onSavePersonalInfo = { emergency, notes ->
                                    viewModel.updateCustomerPersonalInfo(emergency, notes)
                                },
                                onSelectThemeMode = { viewModel.updateThemeMode(it) },
                                onSignOut = { viewModel.logout() },
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }

    if (showComplaintDialog) {
        val roomLabel = uiState.customerPortal.room?.let { "Room ${it.roomNumber}" } ?: "Your Room"
        CustomerComplaintDialog(
            roomLabel = roomLabel,
            onDismiss = { showComplaintDialog = false },
            onSubmit = { title, category, priority, description ->
                showComplaintDialog = false
                viewModel.submitCustomerComplaint(title, category, priority, description)
            }
        )
    }

    payRentTarget?.let { target ->
        val tenant = uiState.customerPortal.tenant
        val room = uiState.customerPortal.room
        val roomLabel = buildString {
            append(room?.let { "Room ${it.roomNumber}" } ?: "Assigned Room")
            if (!tenant?.bedLabel.isNullOrBlank()) append(" · ${tenant!!.bedLabel}")
        }
        CustomerPayRentDialog(
            propertyName = uiState.profile.propertyName,
            upiId = uiState.profile.upiId,
            roomLabel = roomLabel,
            billingMonth = target.billingMonth,
            ownerSetMonthlyRent = target.ownerSetMonthlyRent,
            amountPayableNow = target.amountPayableNow,
            currencySymbol = uiState.profile.currencySymbol,
            baseRent = target.baseRent,
            electricityCharge = target.electricityCharge,
            extraAdjustment = target.extraAdjustment,
            lateFeeApplied = target.lateFeeApplied,
            onDismiss = { payRentTarget = null },
            onConfirmPayment = { mode, refNote ->
                viewModel.submitCustomerRentPayment(target.billingMonth, mode, refNote)
                payRentTarget = null
            }
        )
    }

    if (showMoveOutDialog) {
        val portal = uiState.customerPortal
        val tenant = portal.tenant
        if (tenant != null) {
            SubmitMoveOutDialog(
                depositHeld = tenant.securityDeposit,
                pendingRent = portal.currentPendingBalance,
                currencySymbol = uiState.profile.currencySymbol,
                onDismiss = { showMoveOutDialog = false },
                onSubmit = { plannedMillis, reason ->
                    showMoveOutDialog = false
                    viewModel.submitCustomerMoveOutNotice(plannedMillis, reason)
                }
            )
        } else {
            showMoveOutDialog = false
        }
    }
}
