package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.MoveOutStatus
import com.example.data.model.RentRecordWithDetails
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.util.BillingMonthUtil
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditRentBillDialog(
    recordDetails: RentRecordWithDetails,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (baseRent: Int, electricityCharge: Int, extraAdjustment: Int, note: String) -> Unit
) {
    val record = recordDetails.record
    var baseRentText by rememberSaveable(record.id) { mutableStateOf(record.effectiveBaseRent.toString()) }
    var electricityText by rememberSaveable(record.id) { mutableStateOf(record.electricityCharge.toString()) }
    var isDiscount by rememberSaveable(record.id) { mutableStateOf(record.extraAdjustment < 0) }
    var adjustmentAbsText by rememberSaveable(record.id) { mutableStateOf(kotlin.math.abs(record.extraAdjustment).toString()) }
    var note by rememberSaveable(record.id) { mutableStateOf(record.note) }

    val baseVal = baseRentText.toIntOrNull() ?: 0
    val elecVal = electricityText.toIntOrNull() ?: 0
    val adjAbs = adjustmentAbsText.toIntOrNull() ?: 0
    val signedAdj = if (isDiscount) -adjAbs else adjAbs
    val totalDue = (baseVal + elecVal + signedAdj + record.lateFeeApplied).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Monthly Bill & Utilities",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = "${recordDetails.tenantName} · Room ${recordDetails.roomNumber} · ${BillingMonthUtil.formatMonthLabel(record.billingMonth)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = baseRentText,
                    onValueChange = { baseRentText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Base Monthly Rent ($currencySymbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_base_rent_input")
                )

                OutlinedTextField(
                    value = electricityText,
                    onValueChange = { electricityText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("AC / Electricity Split ($currencySymbol)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_electricity_input")
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 400, 650, 900, 1200).forEach { preset ->
                        FilterChip(
                            selected = elecVal == preset,
                            onClick = { electricityText = preset.toString() },
                            label = {
                                Text(
                                    if (preset == 0) "No Elec"
                                    else "+${BillingMonthUtil.formatCurrency(preset, currencySymbol)}"
                                )
                            }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isDiscount,
                            onClick = { isDiscount = false },
                            label = { Text("+ Extra / Late Fee") }
                        )
                        FilterChip(
                            selected = isDiscount,
                            onClick = { isDiscount = true },
                            label = { Text("- Mess Cut / Discount") }
                        )
                    }
                    OutlinedTextField(
                        value = adjustmentAbsText,
                        onValueChange = { adjustmentAbsText = it.filter { ch -> ch.isDigit() } },
                        label = {
                            Text(
                                if (isDiscount) "Deduction Amount ($currencySymbol)"
                                else "Extra Charge Amount ($currencySymbol)"
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bill_adjustment_input")
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Meter Reading / Note (optional)") },
                    placeholder = { Text("e.g. AC sub-meter 58 units") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Updated Total Due",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (record.lateFeeApplied > 0) {
                                    "Includes ${BillingMonthUtil.formatCurrency(record.lateFeeApplied, currencySymbol)} late fee"
                                } else {
                                    "Visible immediately to resident"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = BillingMonthUtil.formatCurrency(totalDue, currencySymbol),
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(baseVal, elecVal, signedAdj, note.trim()) },
                enabled = baseVal > 0,
                modifier = Modifier.testTag("save_bill_breakdown_button")
            ) {
                Text("Update Bill")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RejectPaymentDialog(
    recordDetails: RentRecordWithDetails,
    onDismiss: () -> Unit,
    onConfirmReject: (reason: String) -> Unit
) {
    val quickReasons = listOf(
        "Amount not credited in bank",
        "UTR reference mismatch",
        "Incorrect transfer amount",
        "Duplicate screenshot / ref"
    )
    var reason by rememberSaveable(recordDetails.record.id) { mutableStateOf(quickReasons.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Flag,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Flag Payment Submission",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${recordDetails.tenantName} (Room ${recordDetails.roomNumber}) submitted Ref: ${recordDetails.record.submittedRef.ifBlank { "No UTR" }}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickReasons.forEach { preset ->
                        FilterChip(
                            selected = reason == preset,
                            onClick = { reason = preset },
                            label = { Text(preset) }
                        )
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason shown to resident") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reject_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmReject(reason.trim()) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_reject_payment_button")
            ) {
                Text("Flag & Revert")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubmitMoveOutDialog(
    depositHeld: Int,
    pendingRent: Int,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSubmit: (plannedVacateDateMillis: Long, reason: String) -> Unit
) {
    val noticeOptions = listOf(30, 45, 60, 15)
    var selectedDays by rememberSaveable { mutableIntStateOf(30) }
    var reason by rememberSaveable { mutableStateOf("") }
    val now by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    val plannedMillis = now + TimeUnit.DAYS.toMillis(selectedDays.toLong())
    val estimatedRefund = (depositHeld - pendingRent).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Give Move-Out Notice",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Submitting a digital notice timestamps your vacate request so there is zero confusion over your 30-day notice period and security deposit refund.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Planned Vacate Timeline",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        noticeOptions.forEach { days ->
                            FilterChip(
                                selected = selectedDays == days,
                                onClick = { selectedDays = days },
                                label = { Text("$days Days") },
                                modifier = Modifier.testTag("moveout_days_$days")
                            )
                        }
                    }
                    Text(
                        text = "Planned Move-Out Date: ${BillingMonthUtil.formatDate(plannedMillis)}",
                        fontFamily = DmMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (selectedDays < 30) {
                        Text(
                            text = "Note: Less than 30 days' notice may be subject to PG house-rule deductions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Security Deposit Held", style = MaterialTheme.typography.bodySmall)
                            Text(
                                BillingMonthUtil.formatCurrency(depositHeld, currencySymbol),
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        if (pendingRent > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Current Pending Dues", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "-${BillingMonthUtil.formatCurrency(pendingRent, currencySymbol)}",
                                    fontFamily = DmMonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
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
                                "Estimated Refund",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                BillingMonthUtil.formatCurrency(estimatedRefund, currencySymbol),
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (optional)") },
                    placeholder = { Text("e.g. Relocating office, shifting to flat") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("moveout_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(plannedMillis, reason.trim()) },
                modifier = Modifier.testTag("confirm_submit_moveout_button")
            ) {
                Text("Submit Notice")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun SettleMoveOutDialog(
    notice: MoveOutNoticeEntity,
    currentPendingRent: Int,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onApproveOnly: () -> Unit,
    onSettleAndVacate: (pendingRentDeducted: Int, otherDeductions: Int, deductionNote: String) -> Unit
) {
    val deposit = notice.depositHeld.coerceAtLeast(0)
    var pendingRentText by rememberSaveable(notice.id) {
        mutableStateOf(currentPendingRent.coerceAtMost(deposit).toString())
    }
    var otherDeductionsText by rememberSaveable(notice.id) { mutableStateOf("0") }
    var deductionNote by rememberSaveable(notice.id) { mutableStateOf(notice.deductionNote) }

    val pendingVal = pendingRentText.toIntOrNull() ?: 0
    val otherVal = otherDeductionsText.toIntOrNull() ?: 0
    val totalDeductions = pendingVal + otherVal
    val exceedsDeposit = totalDeductions > deposit
    val maxRentAllowed = (deposit - otherVal).coerceAtLeast(0)
    val netRefund = (deposit - totalDeductions).coerceAtLeast(0)
    val remainingRentOwed = (currentPendingRent - pendingVal).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Move-Out & Deposit Settlement",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = "${notice.tenantName} · Room ${notice.roomNumberLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Notice Filed: ${BillingMonthUtil.formatDate(notice.noticeDateMillis)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            MoveOutStatusBadge(notice.moveOutStatus)
                        }
                        Text(
                            text = "Planned Vacate: ${BillingMonthUtil.formatDate(notice.plannedVacateDateMillis)}",
                            fontFamily = DmMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (notice.reason.isNotBlank()) {
                            Text(
                                text = "Reason: ${notice.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (notice.moveOutStatus == MoveOutStatus.REQUESTED) {
                    FilledTonalButton(
                        onClick = onApproveOnly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("acknowledge_moveout_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Acknowledge Notice (Vacating Later)")
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Text(
                    text = "Final Checkout & Refund Calculation",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Security Deposit Held", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        BillingMonthUtil.formatCurrency(deposit, currencySymbol),
                        fontFamily = DmMonoFontFamily,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (currentPendingRent > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Unpaid Rent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            BillingMonthUtil.formatCurrency(currentPendingRent, currencySymbol),
                            fontFamily = DmMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = pendingRentText,
                    onValueChange = { pendingRentText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Deduct Pending Rent / Utility ($currencySymbol)") },
                    supportingText = if (currentPendingRent > maxRentAllowed || exceedsDeposit) {
                        {
                            Text("Max rent deductible from deposit: ${BillingMonthUtil.formatCurrency(maxRentAllowed, currencySymbol)}")
                        }
                    } else null,
                    isError = exceedsDeposit,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settle_pending_rent_input")
                )

                OutlinedTextField(
                    value = otherDeductionsText,
                    onValueChange = { otherDeductionsText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Cleaning / Damage Deductions ($currencySymbol)") },
                    isError = exceedsDeposit,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settle_other_deductions_input")
                )

                if (exceedsDeposit) {
                    Text(
                        text = "Total deductions (${BillingMonthUtil.formatCurrency(totalDeductions, currencySymbol)}) cannot exceed the deposit (${BillingMonthUtil.formatCurrency(deposit, currencySymbol)}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("settle_deduction_error_text")
                    )
                }

                OutlinedTextField(
                    value = deductionNote,
                    onValueChange = { deductionNote = it },
                    label = { Text("Settlement Note (optional)") },
                    placeholder = { Text("e.g. Room keys returned, painting deduction") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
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
                            Column {
                                Text(
                                    text = "Net Refund Payable",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Frees the bed immediately",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = BillingMonthUtil.formatCurrency(netRefund, currencySymbol),
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!exceedsDeposit && remainingRentOwed > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Tenant still owes (kept unpaid)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = BillingMonthUtil.formatCurrency(remainingRentOwed, currencySymbol),
                                    fontFamily = DmMonoFontFamily,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("settle_tenant_still_owes_text")
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSettleAndVacate(pendingVal, otherVal, deductionNote.trim()) },
                enabled = !exceedsDeposit,
                modifier = Modifier.testTag("confirm_settle_moveout_button")
            ) {
                Text("Settle & Vacate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun RestoreBackupConfirmDialog(
    bundle: com.example.data.backup.PgBackupBundle,
    onDismiss: () -> Unit,
    onConfirmRestore: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Restore Backup?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Restoring will replace all data currently on this phone with the backup created on ${BillingMonthUtil.formatDate(bundle.exportedAtMillis)}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                            text = bundle.profile.propertyName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${bundle.rooms.size} rooms · ${bundle.tenants.size} tenants · ${bundle.rentRecords.size} rent bills",
                            fontFamily = DmMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${bundle.moveOutNotices.size} move-out notices · ${bundle.issues.size} issues",
                            fontFamily = DmMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmRestore,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_restore_backup_button")
            ) {
                Text("Replace & Restore")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun ChangeOwnerPinDialog(
    onDismiss: () -> Unit,
    onChangePin: (currentPin: String, newPin: String, onResult: (Result<Unit>) -> Unit) -> Unit
) {
    var currentPin by rememberSaveable { mutableStateOf("") }
    var newPin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }
    var showPins by rememberSaveable { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val transformation = if (showPins) VisualTransformation.None else PasswordVisualTransformation()

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Change Owner PIN",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Verify your current 4-digit PIN before setting a new one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        currentPin = it.filter(Char::isDigit).take(4)
                        errorMessage = null
                    },
                    label = { Text("Current PIN") },
                    singleLine = true,
                    visualTransformation = transformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    trailingIcon = {
                        IconButton(onClick = { showPins = !showPins }) {
                            Icon(
                                imageVector = if (showPins) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPins) "Hide PINs" else "Show PINs"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_pin_current_input")
                )

                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        newPin = it.filter(Char::isDigit).take(4)
                        errorMessage = null
                    },
                    label = { Text("New 4-Digit PIN") },
                    singleLine = true,
                    visualTransformation = transformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_pin_new_input")
                )

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        confirmPin = it.filter(Char::isDigit).take(4)
                        errorMessage = null
                    },
                    label = { Text("Confirm New PIN") },
                    singleLine = true,
                    visualTransformation = transformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_pin_confirm_input")
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("change_pin_error_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        currentPin.length != 4 -> errorMessage = "Enter your current 4-digit PIN."
                        newPin.length != 4 -> errorMessage = "New PIN must be exactly 4 digits."
                        newPin != confirmPin -> errorMessage = "New PIN and confirmation do not match."
                        else -> {
                            isSaving = true
                            onChangePin(currentPin, newPin) { result ->
                                isSaving = false
                                result.onSuccess { onDismiss() }
                                    .onFailure { err ->
                                        errorMessage = err.message ?: "Unable to update PIN."
                                    }
                            }
                        }
                    }
                },
                enabled = !isSaving && currentPin.length == 4 && newPin.length == 4 && confirmPin.length == 4,
                modifier = Modifier.testTag("confirm_change_pin_button")
            ) {
                Text(if (isSaving) "Saving..." else "Update PIN")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean = true,
    confirmTestTag: String = "confirm_action_button",
    dismissLabel: String? = null,
    dismissTestTag: String? = null,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.testTag(confirmTestTag)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = if (dismissTestTag != null) Modifier.testTag(dismissTestTag) else Modifier
            ) {
                Text(dismissLabel ?: stringResource(R.string.action_cancel))
            }
        }
    )
}
