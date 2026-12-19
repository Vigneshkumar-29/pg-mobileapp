package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.IdProofType
import com.example.data.model.IssueCategory
import com.example.data.model.IssuePriority
import com.example.data.model.LateFeeType
import com.example.data.model.MaintenanceIssueEntity
import com.example.data.model.PaymentMode
import com.example.data.model.PgProfileEntity
import com.example.data.model.RoomEntity
import com.example.data.model.RoomWithOccupancy
import com.example.data.model.TenantEntity
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.util.BillingMonthUtil
import com.example.ui.util.UpiQrUtil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomFormDialog(
    initialRoom: RoomEntity? = null,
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
                                onClick = { totalBeds = count },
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
                    when {
                        trimmedNum.isEmpty() -> errorMessage = "Please enter a room number."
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
    var emergencyContact by remember { mutableStateOf(initialTenant?.emergencyContact ?: "") }
    var notes by remember { mutableStateOf(initialTenant?.notes ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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
                            onValueChange = { bedLabel = it },
                            label = { Text(stringResource(R.string.label_bed_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = monthlyRentText,
                            onValueChange = { monthlyRentText = it.filter { ch -> ch.isDigit() } },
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
                        val room = selectedRoom?.room
                        val rent = monthlyRentText.toIntOrNull() ?: 0
                        val deposit = depositText.toIntOrNull() ?: 0
                        when {
                            name.isEmpty() -> errorMessage = "Enter tenant's full name."
                            phoneTrimmed.isEmpty() -> errorMessage = "Enter a contact phone number."
                            room == null -> errorMessage = "Select an available room."
                            rent <= 0 -> errorMessage = "Enter a valid monthly rent."
                            else -> onSave(
                                TenantEntity(
                                    id = initialTenant?.id ?: 0L,
                                    roomId = room.id,
                                    bedLabel = bedLabel.trim().ifEmpty { "Bed A" },
                                    fullName = name,
                                    phone = phoneTrimmed,
                                    emergencyContact = emergencyContact.trim(),
                                    idProofType = idProofType,
                                    idProofNumber = idProofNumber.trim(),
                                    monthlyRent = rent,
                                    securityDeposit = deposit,
                                    checkInDateMillis = initialTenant?.checkInDateMillis ?: System.currentTimeMillis(),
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
    onDismiss: () -> Unit,
    onConfirm: (amountPaid: Int, mode: PaymentMode, note: String) -> Unit
) {
    val defaultAmount = if (currentAmountPaid > 0) currentAmountPaid else amountDue
    var amountText by remember { mutableStateOf(defaultAmount.toString()) }
    var selectedMode by remember {
        mutableStateOf(
            PaymentMode.entries.firstOrNull { it.label == initialModeLabel } ?: PaymentMode.UPI
        )
    }
    var note by remember { mutableStateOf(initialNote) }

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
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Total Rent Due: ${BillingMonthUtil.formatCurrency(amountDue, currencySymbol)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("${stringResource(R.string.label_amount_paid)} ($currencySymbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input")
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = amountText.toIntOrNull() == amountDue,
                        onClick = { amountText = amountDue.toString() },
                        label = { Text("Full (${BillingMonthUtil.formatCurrency(amountDue, currencySymbol)})") }
                    )
                    FilterChip(
                        selected = amountText.toIntOrNull() == amountDue / 2,
                        onClick = { amountText = (amountDue / 2).toString() },
                        label = { Text("50%") }
                    )
                    FilterChip(
                        selected = amountText.toIntOrNull() == 0,
                        onClick = { amountText = "0" },
                        label = { Text("Mark Unpaid") }
                    )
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val paid = amountText.toIntOrNull() ?: 0
                    onConfirm(paid, selectedMode, note)
                },
                modifier = Modifier.testTag("confirm_payment_button")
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
fun PropertySettingsDialog(
    profile: PgProfileEntity,
    onDismiss: () -> Unit,
    onSave: (PgProfileEntity) -> Unit,
    onExportBackup: () -> Unit = {},
    onRestoreBackup: () -> Unit = {}
) {
    var propertyName by remember { mutableStateOf(profile.propertyName) }
    var address by remember { mutableStateOf(profile.address) }
    var managerName by remember { mutableStateOf(profile.managerName) }
    var managerPhone by remember { mutableStateOf(profile.managerPhone) }
    var rentDueDayText by remember { mutableStateOf(profile.rentDueDay.toString()) }
    var ownerPinText by remember { mutableStateOf(profile.ownerPin) }
    var upiIdText by remember { mutableStateOf(profile.upiId) }
    var lateFeeEnabled by remember { mutableStateOf(profile.lateFeeEnabled) }
    var lateFeeGraceText by remember { mutableStateOf(profile.lateFeeGraceDays.toString()) }
    var lateFeeType by remember { mutableStateOf(profile.lateFeeRuleType) }
    var lateFeeAmountText by remember { mutableStateOf(profile.lateFeeAmount.toString()) }
    var pinError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dialog_property_settings),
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
                    value = propertyName,
                    onValueChange = { propertyName = it },
                    label = { Text(stringResource(R.string.label_pg_name)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pg_name_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.label_pg_address)) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = managerName,
                    onValueChange = { managerName = it },
                    label = { Text(stringResource(R.string.label_manager_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = managerPhone,
                    onValueChange = { managerPhone = it },
                    label = { Text(stringResource(R.string.label_manager_phone)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rentDueDayText,
                    onValueChange = { rentDueDayText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.label_rent_due_day)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = upiIdText,
                    onValueChange = { upiIdText = it },
                    label = { Text(stringResource(R.string.label_owner_upi_id)) },
                    placeholder = { Text("e.g. mypg@okaxis") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_upi_id_input")
                )
                OutlinedTextField(
                    value = ownerPinText,
                    onValueChange = {
                        ownerPinText = it.filter { ch -> ch.isDigit() }.take(4)
                        pinError = null
                    },
                    label = { Text(stringResource(R.string.label_owner_pin)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_owner_pin_input")
                )
                if (pinError != null) {
                    Text(
                        text = pinError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Late Fee Rules Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Late Fee Rules",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Auto-calculate overdue penalties",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = lateFeeEnabled,
                        onCheckedChange = { lateFeeEnabled = it },
                        modifier = Modifier.testTag("settings_late_fee_switch")
                    )
                }

                if (lateFeeEnabled) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LateFeeType.entries.forEach { type ->
                            FilterChip(
                                selected = lateFeeType == type,
                                onClick = { lateFeeType = type },
                                label = { Text(type.label) },
                                modifier = Modifier.testTag("late_fee_type_${type.name.lowercase()}")
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = lateFeeGraceText,
                            onValueChange = { lateFeeGraceText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Grace Days") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_grace_days_input")
                        )
                        OutlinedTextField(
                            value = lateFeeAmountText,
                            onValueChange = { lateFeeAmountText = it.filter { ch -> ch.isDigit() } },
                            label = {
                                Text(
                                    if (lateFeeType == LateFeeType.PER_DAY) "₹ per Day"
                                    else "Flat ₹ Fee"
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_late_fee_amount_input")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Offline Backup & Restore Section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Offline Backup & Restore",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Save your rooms, tenants, rent bills, and notices to a JSON file or restore anytime — no cloud needed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onExportBackup,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_export_backup_button")
                        ) {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Backup", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onRestoreBackup,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_restore_backup_button")
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Restore", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (ownerPinText.length != 4) {
                        pinError = "Owner PIN must be exactly 4 digits."
                        return@Button
                    }
                    val dueDay = (rentDueDayText.toIntOrNull() ?: 5).coerceIn(1, 28)
                    val graceDays = (lateFeeGraceText.toIntOrNull() ?: 3).coerceIn(0, 20)
                    val feeAmount = (lateFeeAmountText.toIntOrNull() ?: 0).coerceAtLeast(0)
                    onSave(
                        profile.copy(
                            propertyName = propertyName.trim().ifEmpty { "My PG Residence" },
                            address = address.trim(),
                            managerName = managerName.trim(),
                            managerPhone = managerPhone.trim(),
                            currencySymbol = "₹",
                            rentDueDay = dueDay,
                            ownerPin = ownerPinText,
                            upiId = upiIdText.trim(),
                            lateFeeEnabled = lateFeeEnabled,
                            lateFeeGraceDays = graceDays,
                            lateFeeType = lateFeeType.name,
                            lateFeeAmount = feeAmount
                        )
                    )
                },
                modifier = Modifier.testTag("save_property_button")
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
    val clipboardManager = LocalClipboardManager.current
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
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(16.dp),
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
                                        shadowElevation = 1.dp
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
                                            clipboardManager.setText(AnnotatedString(upiId))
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
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "PG Owner hasn't added a UPI ID yet. Ask them to add one in Property Settings to generate your scannable QR code.",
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
