package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.IdProofType
import com.example.data.model.IssueCategory
import com.example.data.model.IssuePriority
import com.example.data.model.MaintenanceIssueEntity
import com.example.data.model.PAYMENT_MODE_DEPOSIT_DEDUCTION
import com.example.data.model.PAYMENT_MODE_REVERSAL
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMode
import com.example.data.model.RoomEntity
import com.example.data.model.RoomWithOccupancy
import com.example.data.model.TenantEntity
import com.example.data.model.parseReversedPaymentId
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.util.BillingMonthUtil
import com.example.ui.util.UpiQrUtil
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomFormDialog(
    initialRoom: RoomEntity? = null,
    existingRooms: List<RoomWithOccupancy> = emptyList(),
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (RoomEntity) -> Unit
) {
    var roomNumber by remember { mutableStateOf(initialRoom?.roomNumber ?: "") }
    var floorText by remember { mutableStateOf((initialRoom?.floor ?: 1).toString()) }
    var totalBeds by remember { mutableIntStateOf(initialRoom?.totalBeds ?: 2) }
    var rentText by remember { mutableStateOf(initialRoom?.rentPerBed?.toString() ?: "9500") }
    var depositText by remember { mutableStateOf(initialRoom?.securityDeposit?.toString() ?: "15000") }
    var hasAc by remember { mutableStateOf(initialRoom?.hasAc ?: true) }
    var hasAttachedBath by remember { mutableStateOf(initialRoom?.hasAttachedBath ?: true) }
    var notes by remember { mutableStateOf(initialRoom?.notes ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialRoom == null) {
                    stringResource(R.string.dialog_add_room)
                } else {
                    stringResource(R.string.dialog_edit_room)
                },
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = roomNumber,
                        onValueChange = {
                            roomNumber = it
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.label_room_number)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("room_number_input")
                    )
                    OutlinedTextField(
                        value = floorText,
                        onValueChange = { floorText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.label_floor)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("room_floor_input")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.label_total_beds),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3, 4, 6).forEach { count ->
                            FilterChip(
                                selected = totalBeds == count,
                                onClick = {
                                    totalBeds = count
                                    errorMessage = null
                                },
                                label = { Text(if (count == 1) "1 (Single)" else "$count Beds") }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = rentText,
                        onValueChange = {
                            rentText = it.filter { ch -> ch.isDigit() }
                            errorMessage = null
                        },
                        label = { Text("Rent ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("room_rent_input")
                    )
                    OutlinedTextField(
                        value = depositText,
                        onValueChange = { depositText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Deposit ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.label_has_ac), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = hasAc, onCheckedChange = { hasAc = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.label_attached_bath), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = hasAttachedBath, onCheckedChange = { hasAttachedBath = it })
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.label_notes)) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedNum = roomNumber.trim()
                    val rent = rentText.toIntOrNull() ?: 0
                    val deposit = depositText.toIntOrNull() ?: 0
                    val floor = floorText.toIntOrNull() ?: 0
                    val duplicateRoom = existingRooms.any { item ->
                        item.room.id != (initialRoom?.id ?: -1L) &&
                            item.room.roomNumber.trim().equals(trimmedNum, ignoreCase = true)
                    }
                    val occupiedBeds = initialRoom?.let { editing ->
                        existingRooms.firstOrNull { it.room.id == editing.id }?.occupiedBeds ?: 0
                    } ?: 0
                    when {
                        trimmedNum.isEmpty() -> errorMessage = "Please enter a room number."
                        duplicateRoom -> errorMessage = "Room $trimmedNum already exists."
                        initialRoom != null && totalBeds < occupiedBeds -> {
                            errorMessage = "Room $trimmedNum currently has $occupiedBeds occupied bed${if (occupiedBeds == 1) "" else "s"}. Vacate a resident first."
                        }
                        rent <= 0 -> errorMessage = "Please enter a valid monthly rent."
                        else -> onSave(
                            RoomEntity(
                                id = initialRoom?.id ?: 0L,
                                roomNumber = trimmedNum,
                                floor = floor,
                                totalBeds = totalBeds,
                                rentPerBed = rent,
                                securityDeposit = deposit,
                                hasAc = hasAc,
                                hasAttachedBath = hasAttachedBath,
                                notes = notes.trim(),
                                createdAt = initialRoom?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_room_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TenantFormDialog(
    rooms: List<RoomWithOccupancy>,
    preselectedRoomId: Long? = null,
    initialTenant: TenantEntity? = null,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (TenantEntity) -> Unit
) {
    val selectableRooms = remember(rooms, initialTenant) {
        rooms.filter { it.vacantBeds > 0 || it.room.id == initialTenant?.roomId }
    }
    val defaultRoom = remember(selectableRooms, preselectedRoomId, initialTenant) {
        selectableRooms.firstOrNull { it.room.id == (initialTenant?.roomId ?: preselectedRoomId) }
            ?: selectableRooms.firstOrNull()
    }

    var selectedRoom by remember { mutableStateOf(defaultRoom) }
    var roomMenuExpanded by remember { mutableStateOf(false) }

    var fullName by remember { mutableStateOf(initialTenant?.fullName ?: "") }
    var phone by remember { mutableStateOf(initialTenant?.phone ?: "") }
    var bedLabel by remember {
        mutableStateOf(
            initialTenant?.bedLabel ?: defaultRoom?.let {
                BillingMonthUtil.nextAvailableBedLabel(
                    it.room.totalBeds,
                    it.activeTenants.map { t -> t.bedLabel }.toSet()
                )
            } ?: "Bed A"
        )
    }
    var monthlyRentText by remember {
        mutableStateOf(
            (initialTenant?.monthlyRent ?: defaultRoom?.room?.rentPerBed ?: 9000).toString()
        )
    }
    var depositText by remember {
        mutableStateOf(
            (initialTenant?.securityDeposit ?: defaultRoom?.room?.securityDeposit ?: 15000).toString()
        )
    }
    var idProofType by remember {
        mutableStateOf(initialTenant?.idProofType ?: IdProofType.AADHAAR.label)
    }
    var idProofNumber by remember { mutableStateOf(initialTenant?.idProofNumber ?: "") }
    var checkInDateMillis by remember {
        mutableStateOf(initialTenant?.checkInDateMillis ?: System.currentTimeMillis())
    }
    var showCheckInDatePicker by remember { mutableStateOf(false) }
    var emergencyContact by remember { mutableStateOf(initialTenant?.emergencyContact ?: "") }
    var notes by remember { mutableStateOf(initialTenant?.notes ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val previewRent = monthlyRentText.toIntOrNull() ?: 0
    val realCurrentMonthKey = remember { BillingMonthUtil.currentMonthKey() }
    val checkInMonthKey = remember(checkInDateMillis) {
        BillingMonthUtil.monthKeyFromMillis(checkInDateMillis)
    }
    val billingPreviewText = remember(initialTenant, previewRent, realCurrentMonthKey, checkInMonthKey, checkInDateMillis, currencySymbol) {
        if (initialTenant != null || previewRent <= 0) {
            null
        } else {
            val currentLabel = BillingMonthUtil.formatMonthLabel(realCurrentMonthKey)
            when {
                checkInMonthKey < realCurrentMonthKey -> {
                    "Current month ($currentLabel): Full rent ${BillingMonthUtil.formatCurrency(previewRent, currencySymbol)} (earlier check-in)"
                }
                checkInMonthKey == realCurrentMonthKey -> {
                    val prorated = BillingMonthUtil.calculateRentForMonth(previewRent, realCurrentMonthKey, checkInDateMillis)
                    if (prorated.isProrated) {
                        "Current month ($currentLabel) pro-rated: ${BillingMonthUtil.formatCurrency(prorated.baseRent, currencySymbol)} (${prorated.billableDays}/${prorated.totalDays} days)"
                    } else {
                        "Current month ($currentLabel): Full rent ${BillingMonthUtil.formatCurrency(prorated.baseRent, currencySymbol)}"
                    }
                }
                else -> {
                    val futureLabel = BillingMonthUtil.formatMonthLabel(checkInMonthKey)
                    "Future check-in ($futureLabel): No bill created yet"
                }
            }
        }
    }

    if (showCheckInDatePicker) {
        val initialUtcMillis = remember(checkInDateMillis) {
            val local = Calendar.getInstance().apply { timeInMillis = checkInDateMillis }
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showCheckInDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedUtc ->
                            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = selectedUtc
                            }
                            checkInDateMillis = Calendar.getInstance().apply {
                                clear()
                                set(
                                    utc.get(Calendar.YEAR),
                                    utc.get(Calendar.MONTH),
                                    utc.get(Calendar.DAY_OF_MONTH),
                                    10,
                                    0
                                )
                            }.timeInMillis
                        }
                        showCheckInDatePicker = false
                    },
                    modifier = Modifier.testTag("confirm_checkin_date_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCheckInDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialTenant == null) {
                    stringResource(R.string.dialog_checkin_tenant)
                } else {
                    stringResource(R.string.dialog_edit_tenant)
                },
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            if (selectableRooms.isEmpty()) {
                Text(
                    text = "All rooms are full or no rooms exist yet. Add a room or increase bed capacity before checking in a tenant.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = {
                            fullName = it
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.label_full_name)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tenant_name_input")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = {
                            phone = it
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.label_phone)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tenant_phone_input")
                    )

                    ExposedDropdownMenuBox(
                        expanded = roomMenuExpanded,
                        onExpandedChange = { roomMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedRoom?.let {
                                "Room ${it.room.roomNumber} · Floor ${it.room.floor} (${it.vacantBeds} vacant)"
                            } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.label_select_room)) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomMenuExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = roomMenuExpanded,
                            onDismissRequest = { roomMenuExpanded = false }
                        ) {
                            selectableRooms.forEach { roomItem ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "Room ${roomItem.room.roomNumber} (${roomItem.room.sharingLabel}) · ${roomItem.vacantBeds} free"
                                        )
                                    },
                                    onClick = {
                                        selectedRoom = roomItem
                                        if (initialTenant == null) {
                                            monthlyRentText = roomItem.room.rentPerBed.toString()
                                            depositText = roomItem.room.securityDeposit.toString()
                                            bedLabel = BillingMonthUtil.nextAvailableBedLabel(
                                                roomItem.room.totalBeds,
                                                roomItem.activeTenants.map { it.bedLabel }.toSet()
                                            )
                                        }
                                        roomMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = bedLabel,
                            onValueChange = {
                                bedLabel = it
                                errorMessage = null
                            },
                            label = { Text(stringResource(R.string.label_bed_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = monthlyRentText,
                            onValueChange = {
                                monthlyRentText = it.filter { ch -> ch.isDigit() }
                                errorMessage = null
                            },
                            label = { Text("Rent ($currencySymbol)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = depositText,
                        onValueChange = { depositText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Deposit ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            onClick = { showCheckInDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tenant_checkin_date_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Check-in Date",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = BillingMonthUtil.formatDate(checkInDateMillis),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = "Select check-in date",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (billingPreviewText != null) {
                            Text(
                                text = billingPreviewText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("tenant_prorated_preview_text")
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.label_id_proof_type),
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IdProofType.entries.forEach { proof ->
                                FilterChip(
                                    selected = idProofType == proof.label,
                                    onClick = { idProofType = proof.label },
                                    label = { Text(proof.label) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = idProofNumber,
                        onValueChange = { idProofNumber = it },
                        label = { Text(stringResource(R.string.label_id_proof_number)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = emergencyContact,
                        onValueChange = { emergencyContact = it },
                        label = { Text(stringResource(R.string.label_emergency_contact)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(stringResource(R.string.label_notes)) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (selectableRooms.isNotEmpty()) {
                Button(
                    onClick = {
                        val name = fullName.trim()
                        val phoneTrimmed = phone.trim()
                        val phoneDigits = phoneTrimmed.filter(Char::isDigit)
                        val roomItem = selectedRoom
                        val room = roomItem?.room
                        val rent = monthlyRentText.toIntOrNull() ?: 0
                        val deposit = depositText.toIntOrNull() ?: 0
                        val effectiveBedLabel = bedLabel.trim().ifEmpty { "Bed A" }
                        val editingId = initialTenant?.id ?: -1L
                        val duplicatePhoneTenant = if (phoneDigits.isNotEmpty()) {
                            rooms.flatMap { it.activeTenants }.firstOrNull { existing ->
                                if (existing.id == editingId) return@firstOrNull false
                                val existingDigits = existing.phone.filter(Char::isDigit)
                                if (existingDigits.isEmpty()) return@firstOrNull false
                                existingDigits == phoneDigits ||
                                    (existingDigits.length >= 10 && phoneDigits.length >= 10 &&
                                        existingDigits.takeLast(10) == phoneDigits.takeLast(10))
                            }
                        } else null
                        val duplicateBedTenant = roomItem?.activeTenants?.firstOrNull { existing ->
                            existing.id != editingId &&
                                existing.bedLabel.trim().equals(effectiveBedLabel, ignoreCase = true)
                        }
                        when {
                            name.isEmpty() -> errorMessage = "Enter tenant's full name."
                            phoneDigits.length < 7 -> errorMessage = "Enter a valid contact phone number."
                            duplicatePhoneTenant != null -> {
                                errorMessage = "Phone already linked to active resident ${duplicatePhoneTenant.fullName}."
                            }
                            room == null -> errorMessage = "Select an available room."
                            duplicateBedTenant != null -> {
                                errorMessage = "$effectiveBedLabel in Room ${room.roomNumber} is occupied by ${duplicateBedTenant.fullName}."
                            }
                            rent <= 0 -> errorMessage = "Enter a valid monthly rent."
                            else -> onSave(
                                TenantEntity(
                                    id = initialTenant?.id ?: 0L,
                                    roomId = room.id,
                                    bedLabel = effectiveBedLabel,
                                    fullName = name,
                                    phone = phoneTrimmed,
                                    emergencyContact = emergencyContact.trim(),
                                    idProofType = idProofType,
                                    idProofNumber = idProofNumber.trim(),
                                    monthlyRent = rent,
                                    securityDeposit = deposit,
                                    checkInDateMillis = checkInDateMillis,
                                    checkOutDateMillis = initialTenant?.checkOutDateMillis,
                                    isActive = initialTenant?.isActive ?: true,
                                    notes = notes.trim()
                                )
                            )
                        }
                    },
                    modifier = Modifier.testTag("save_tenant_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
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
fun RecordPaymentDialog(
    tenantName: String,
    roomNumber: String,
    amountDue: Int,
    currentAmountPaid: Int,
    initialModeLabel: String,
    initialNote: String,
    currencySymbol: String,
    existingPayments: List<PaymentEntity> = emptyList(),
    onReversePayment: ((PaymentEntity) -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (newPaymentAmount: Int, mode: PaymentMode, note: String) -> Unit
) {
    val balanceDue = (amountDue - currentAmountPaid).coerceAtLeast(0)
    var amountText by remember(balanceDue) {
        mutableStateOf(if (balanceDue > 0) balanceDue.toString() else "")
    }
    var selectedMode by remember {
        mutableStateOf(
            PaymentMode.entries.firstOrNull { it.label == initialModeLabel } ?: PaymentMode.UPI
        )
    }
    var note by remember { mutableStateOf("") }
    val parsedAmount = amountText.toIntOrNull() ?: 0
    val exceedsBalance = parsedAmount > balanceDue
    val reversedPaymentIds = remember(existingPayments) {
        existingPayments.mapNotNull(::parseReversedPaymentId).toSet()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = stringResource(R.string.dialog_record_payment),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "$tenantName · Room $roomNumber",
                    style = MaterialTheme.typography.bodyMedium,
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
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Bill Due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                BillingMonthUtil.formatCurrency(amountDue, currencySymbol),
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Paid", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                BillingMonthUtil.formatCurrency(currentAmountPaid, currencySymbol),
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                BillingMonthUtil.formatCurrency(balanceDue, currencySymbol),
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("New Payment Amount ($currencySymbol)") },
                    isError = exceedsBalance,
                    supportingText = {
                        if (exceedsBalance) {
                            Text(
                                text = if (balanceDue > 0) {
                                    "Cannot exceed balance due (${BillingMonthUtil.formatCurrency(balanceDue, currencySymbol)})."
                                } else {
                                    "This bill is already paid in full."
                                },
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("payment_amount_error_text")
                            )
                        } else {
                            Text("Added as a new payment entry; earlier payments are kept.")
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input")
                )

                if (balanceDue > 0) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = parsedAmount == balanceDue,
                            onClick = { amountText = balanceDue.toString() },
                            label = { Text("Balance (${BillingMonthUtil.formatCurrency(balanceDue, currencySymbol)})") }
                        )
                        if (balanceDue >= 2) {
                            val halfBalance = balanceDue / 2
                            FilterChip(
                                selected = parsedAmount == halfBalance,
                                onClick = { amountText = halfBalance.toString() },
                                label = { Text("50% (${BillingMonthUtil.formatCurrency(halfBalance, currencySymbol)})") }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.label_payment_mode),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PaymentMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.label_payment_note)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (existingPayments.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Payment History (${existingPayments.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        existingPayments.forEach { payment ->
                            val isReversal = payment.paymentMode == PAYMENT_MODE_REVERSAL || payment.amount < 0
                            val isDepositDeduction = payment.paymentMode == PAYMENT_MODE_DEPOSIT_DEDUCTION
                            val isAlreadyReversed = payment.id in reversedPaymentIds
                            val sign = if (payment.amount >= 0) "+" else "-"
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "$sign${BillingMonthUtil.formatCurrency(kotlin.math.abs(payment.amount), currencySymbol)} · ${payment.paymentMode}",
                                            fontFamily = DmMonoFontFamily,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isReversal) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = BillingMonthUtil.formatDate(payment.paidAtMillis) +
                                                if (payment.referenceNote.isNotBlank()) " · ${payment.referenceNote}" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    when {
                                        isDepositDeduction -> {
                                            Text(
                                                text = "Locked",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp)
                                            )
                                        }
                                        isAlreadyReversed -> {
                                            Text(
                                                text = "Reversed",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp)
                                            )
                                        }
                                        !isReversal && onReversePayment != null -> {
                                            TextButton(
                                                onClick = { onReversePayment(payment) },
                                                modifier = Modifier.testTag("reverse_payment_button_${payment.id}")
                                            ) {
                                                Text("Reverse", color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedAmount, selectedMode, note) },
                enabled = parsedAmount > 0 && !exceedsBalance,
                modifier = Modifier.testTag("confirm_payment_button")
            ) {
                Text("Add Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IssueFormDialog(
    rooms: List<RoomWithOccupancy>,
    onDismiss: () -> Unit,
    onSave: (MaintenanceIssueEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedRoom by remember { mutableStateOf<RoomEntity?>(null) }
    var roomExpanded by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(IssueCategory.PLUMBING) }
    var selectedPriority by remember { mutableStateOf(IssuePriority.MEDIUM) }
    var description by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dialog_add_issue),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.label_issue_title)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("issue_title_input")
                )

                ExposedDropdownMenuBox(
                    expanded = roomExpanded,
                    onExpandedChange = { roomExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedRoom?.let { "Room ${it.roomNumber} (Floor ${it.floor})" } ?: "Common Area",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Location / Room") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = roomExpanded,
                        onDismissRequest = { roomExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Common Area") },
                            onClick = {
                                selectedRoom = null
                                roomExpanded = false
                            }
                        )
                        rooms.forEach { item ->
                            DropdownMenuItem(
                                text = { Text("Room ${item.room.roomNumber} · Floor ${item.room.floor}") },
                                onClick = {
                                    selectedRoom = item.room
                                    roomExpanded = false
                                }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.label_issue_priority),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IssuePriority.entries.forEach { priority ->
                            FilterChip(
                                selected = selectedPriority == priority,
                                onClick = { selectedPriority = priority },
                                label = { Text(priority.label) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.label_issue_category),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IssueCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category.label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.label_issue_description)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        errorMessage = "Please enter an issue summary."
                    } else {
                        onSave(
                            MaintenanceIssueEntity(
                                roomId = selectedRoom?.id,
                                roomNumberLabel = selectedRoom?.let { "Room ${it.roomNumber}" } ?: "Common Area",
                                title = trimmed,
                                category = selectedCategory.label,
                                priority = selectedPriority.name,
                                description = description.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_issue_button")
            ) {
                Text(stringResource(R.string.action_save))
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
fun CustomerPayRentDialog(
    propertyName: String,
    upiId: String,
    roomLabel: String,
    billingMonth: String,
    ownerSetMonthlyRent: Int,
    amountPayableNow: Int,
    currencySymbol: String,
    baseRent: Int = ownerSetMonthlyRent,
    electricityCharge: Int = 0,
    extraAdjustment: Int = 0,
    lateFeeApplied: Int = 0,
    onDismiss: () -> Unit,
    onConfirmPayment: (mode: PaymentMode, referenceNote: String) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    }
    var selectedMode by remember { mutableStateOf(PaymentMode.UPI) }
    var referenceNote by remember { mutableStateOf("") }
    var refError by remember { mutableStateOf<String?>(null) }
    val monthLabel = BillingMonthUtil.formatMonthLabel(billingMonth)
    val hasBreakdown = electricityCharge != 0 || extraAdjustment != 0 || lateFeeApplied != 0
    val requiresUtr = selectedMode != PaymentMode.CASH
    val upiUri = remember(upiId, propertyName, amountPayableNow, monthLabel, roomLabel) {
        if (upiId.isNotBlank()) {
            UpiQrUtil.buildUpiPayUri(
                upiId = upiId,
                payeeName = propertyName,
                amountInr = amountPayableNow,
                note = "PG Rent $monthLabel ($roomLabel)"
            )
        } else null
    }
    val qrBitmap = remember(upiUri) {
        upiUri?.toString()?.let { UpiQrUtil.generateQrBitmap(it, sizePx = 512) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Pay Rent · $monthLabel",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "$propertyName · $roomLabel",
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
                // Locked Owner-Set Rent Summary Card
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "AMOUNT SET BY PG OWNER",
                                fontFamily = DmMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = BillingMonthUtil.formatCurrency(amountPayableNow, currencySymbol),
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (hasBreakdown) {
                            val parts = buildList {
                                add("Base ${BillingMonthUtil.formatCurrency(baseRent, currencySymbol)}")
                                if (electricityCharge != 0) {
                                    add("Elec ${BillingMonthUtil.formatCurrency(electricityCharge, currencySymbol)}")
                                }
                                if (lateFeeApplied > 0) {
                                    add("Late Fee ${BillingMonthUtil.formatCurrency(lateFeeApplied, currencySymbol)}")
                                }
                                if (extraAdjustment != 0) {
                                    val sign = if (extraAdjustment > 0) "+" else "-"
                                    add("Adj $sign${BillingMonthUtil.formatCurrency(kotlin.math.abs(extraAdjustment), currencySymbol)}")
                                }
                            }
                            Text(
                                text = parts.joinToString(" + "),
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else if (amountPayableNow < ownerSetMonthlyRent) {
                            Text(
                                text = "Remaining balance of ${BillingMonthUtil.formatCurrency(ownerSetMonthlyRent, currencySymbol)} monthly rent",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Full monthly rent for $monthLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Choose Payment Mode",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PaymentMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = {
                                    selectedMode = mode
                                    refError = null
                                },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("pay_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                }

                if (selectedMode == PaymentMode.UPI) {
                    if (upiId.isNotBlank() && upiUri != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_upi_qr_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Scan to Pay ${BillingMonthUtil.formatCurrency(amountPayableNow, currencySymbol)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (qrBitmap != null) {
                                    Surface(
                                        color = Color.White,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        tonalElevation = 0.dp
                                    ) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = "UPI QR code to pay $propertyName",
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier
                                                .size(184.dp)
                                                .padding(8.dp)
                                                .background(Color.White)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Owner UPI ID",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = upiId,
                                            fontFamily = DmMonoFontFamily,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboardManager?.setPrimaryClip(ClipData.newPlainText("UPI ID", upiId))
                                            Toast.makeText(context, "UPI ID copied", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.testTag("copy_upi_id_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = "Copy UPI ID",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                FilledTonalButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW, upiUri)
                                        try {
                                            context.startActivity(intent)
                                        } catch (_: ActivityNotFoundException) {
                                            Toast.makeText(
                                                context,
                                                "No UPI app found on this device. Scan the QR or enter your UTR below.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("open_upi_app_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open UPI App", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "PG Owner hasn't added a UPI ID yet. Ask them to add one in Profile & Settings to generate your scannable QR code.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = referenceNote,
                    onValueChange = {
                        referenceNote = it
                        refError = null
                    },
                    label = {
                        Text(
                            if (requiresUtr) "UTR / Transaction Ref *"
                            else "Cash Handover Note (optional)"
                        )
                    },
                    placeholder = {
                        Text(
                            if (requiresUtr) "e.g. 419284019283"
                            else "e.g. Handed to manager"
                        )
                    },
                    isError = refError != null,
                    supportingText = refError?.let { msg ->
                        { Text(msg, color = MaterialTheme.colorScheme.error) }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_pay_ref_input")
                )

                Text(
                    text = if (requiresUtr) {
                        "Your payment & UTR are sent to the PG Owner for 1-tap verification. Once verified, your shareable receipt unlocks automatically."
                    } else {
                        "Cash submission notifies the PG Owner to confirm receipt and unlock your verified rent receipt."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedRef = referenceNote.trim()
                    if (requiresUtr && trimmedRef.length < 4) {
                        refError = "Enter your real UTR / transaction reference (min 4 chars)."
                    } else {
                        onConfirmPayment(selectedMode, trimmedRef)
                    }
                },
                modifier = Modifier.testTag("confirm_customer_pay_rent_button")
            ) {
                Text("Submit ${BillingMonthUtil.formatCurrency(amountPayableNow, currencySymbol)}")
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
fun CustomerComplaintDialog(
    roomLabel: String,
    onDismiss: () -> Unit,
    onSubmit: (title: String, category: IssueCategory, priority: IssuePriority, description: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(IssueCategory.PLUMBING) }
    var selectedPriority by remember { mutableStateOf(IssuePriority.MEDIUM) }
    var description by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = stringResource(R.string.customer_raise_complaint),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "For $roomLabel",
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
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.label_issue_title)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_complaint_title_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.label_issue_priority),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IssuePriority.entries.forEach { priority ->
                            FilterChip(
                                selected = selectedPriority == priority,
                                onClick = { selectedPriority = priority },
                                label = { Text(priority.label) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.label_issue_category),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IssueCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category.label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.label_issue_description)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        errorMessage = "Please enter a brief summary of the issue."
                    } else {
                        onSubmit(trimmed, selectedCategory, selectedPriority, description.trim())
                    }
                },
                modifier = Modifier.testTag("submit_customer_complaint_button")
            ) {
                Text("Submit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
