package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.IdProofType
import com.example.data.model.RoomWithOccupancy
import com.example.data.model.TenantEntity
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.util.BillingMonthUtil
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TenantFormScreen(
    rooms: List<RoomWithOccupancy>,
    preselectedRoomId: Long? = null,
    initialTenant: TenantEntity? = null,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (TenantEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val selectableRooms = remember(rooms, initialTenant) {
        rooms.filter { it.vacantBeds > 0 || it.room.id == initialTenant?.roomId }
    }
    val defaultRoom = remember(selectableRooms, preselectedRoomId, initialTenant) {
        selectableRooms.firstOrNull { it.room.id == (initialTenant?.roomId ?: preselectedRoomId) }
            ?: selectableRooms.firstOrNull()
    }
    val formKey = "${initialTenant?.id ?: 0L}_${preselectedRoomId ?: -1L}"

    val initRoomId = defaultRoom?.room?.id ?: -1L
    val initFullName = initialTenant?.fullName ?: ""
    val initPhone = initialTenant?.phone ?: ""
    val initBedLabel = remember(formKey, defaultRoom) {
        initialTenant?.bedLabel ?: defaultRoom?.let {
            BillingMonthUtil.nextAvailableBedLabel(
                it.room.totalBeds,
                it.activeTenants.map { t -> t.bedLabel }.toSet()
            )
        } ?: "Bed A"
    }
    val initMonthlyRent = (initialTenant?.monthlyRent ?: defaultRoom?.room?.rentPerBed ?: 9000).toString()
    val initDeposit = (initialTenant?.securityDeposit ?: defaultRoom?.room?.securityDeposit ?: 15000).toString()
    val initIdProofType = initialTenant?.idProofType ?: IdProofType.AADHAAR.label
    val initIdProofNumber = initialTenant?.idProofNumber ?: ""
    val initCheckInMillis = rememberSaveable(formKey) {
        initialTenant?.checkInDateMillis ?: System.currentTimeMillis()
    }
    val initEmergencyContact = initialTenant?.emergencyContact ?: ""
    val initNotes = initialTenant?.notes ?: ""

    // Saveable initial snapshot for dirty check across rotation
    val snapRoomId by rememberSaveable(formKey) { mutableLongStateOf(initRoomId) }
    val snapBedLabel by rememberSaveable(formKey) { mutableStateOf(initBedLabel) }
    val snapMonthlyRent by rememberSaveable(formKey) { mutableStateOf(initMonthlyRent) }
    val snapDeposit by rememberSaveable(formKey) { mutableStateOf(initDeposit) }

    // Editable saveable form fields
    var selectedRoomId by rememberSaveable(formKey) { mutableLongStateOf(initRoomId) }
    var roomMenuExpanded by remember { mutableStateOf(false) }

    var fullName by rememberSaveable(formKey) { mutableStateOf(initFullName) }
    var phone by rememberSaveable(formKey) { mutableStateOf(initPhone) }
    var bedLabel by rememberSaveable(formKey) { mutableStateOf(initBedLabel) }
    var monthlyRentText by rememberSaveable(formKey) { mutableStateOf(initMonthlyRent) }
    var depositText by rememberSaveable(formKey) { mutableStateOf(initDeposit) }
    var idProofType by rememberSaveable(formKey) { mutableStateOf(initIdProofType) }
    var idProofNumber by rememberSaveable(formKey) { mutableStateOf(initIdProofNumber) }
    var checkInDateMillis by rememberSaveable(formKey) { mutableLongStateOf(initCheckInMillis) }
    var showCheckInDatePicker by rememberSaveable(formKey) { mutableStateOf(false) }
    var emergencyContact by rememberSaveable(formKey) { mutableStateOf(initEmergencyContact) }
    var notes by rememberSaveable(formKey) { mutableStateOf(initNotes) }

    var showDiscardDialog by rememberSaveable(formKey) { mutableStateOf(false) }

    // Inline field errors (saveable across rotation)
    var nameError by rememberSaveable(formKey) { mutableStateOf<String?>(null) }
    var phoneError by rememberSaveable(formKey) { mutableStateOf<String?>(null) }
    var roomError by rememberSaveable(formKey) { mutableStateOf<String?>(null) }
    var bedError by rememberSaveable(formKey) { mutableStateOf<String?>(null) }
    var rentError by rememberSaveable(formKey) { mutableStateOf<String?>(null) }

    val selectedRoom = selectableRooms.firstOrNull { it.room.id == selectedRoomId } ?: defaultRoom

    val isDirty = fullName != initFullName ||
        phone != initPhone ||
        selectedRoomId != snapRoomId ||
        bedLabel != snapBedLabel ||
        monthlyRentText != snapMonthlyRent ||
        depositText != snapDeposit ||
        idProofType != initIdProofType ||
        idProofNumber != initIdProofNumber ||
        checkInDateMillis != initCheckInMillis ||
        emergencyContact != initEmergencyContact ||
        notes != initNotes

    val requestClose: () -> Unit = {
        if (isDirty) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    BackHandler(enabled = !showCheckInDatePicker && !showDiscardDialog) {
        requestClose()
    }

    val submitForm: () -> Unit = {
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

        val nextNameErr = if (name.isEmpty()) "Enter tenant's full name." else null
        val nextPhoneErr = when {
            phoneDigits.length < 7 -> "Enter a valid contact phone number."
            duplicatePhoneTenant != null -> "Already linked to active resident ${duplicatePhoneTenant.fullName}."
            else -> null
        }
        val nextRoomErr = if (room == null) "Select an available room." else null
        val nextBedErr = if (duplicateBedTenant != null && room != null) {
            "$effectiveBedLabel in Room ${room.roomNumber} is occupied by ${duplicateBedTenant.fullName}."
        } else null
        val nextRentErr = if (rent <= 0) "Enter a valid monthly rent." else null

        nameError = nextNameErr
        phoneError = nextPhoneErr
        roomError = nextRoomErr
        bedError = nextBedErr
        rentError = nextRentErr

        if (nextNameErr == null && nextPhoneErr == null && nextRoomErr == null && nextBedErr == null && nextRentErr == null && room != null) {
            onSave(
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
    }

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
                checkInMonthKey < realCurrentMonthKey ->
                    "Current month ($currentLabel): Full rent ${BillingMonthUtil.formatCurrency(previewRent, currencySymbol)} (earlier check-in)"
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

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("tenant_form_screen")
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = requestClose,
                            modifier = Modifier.testTag("tenant_form_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close tenant form"
                            )
                        }
                    },
                    title = {
                        Text(
                            text = if (initialTenant == null) {
                                stringResource(R.string.dialog_checkin_tenant)
                            } else {
                                stringResource(R.string.dialog_edit_tenant)
                            },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    actions = {
                        if (selectableRooms.isNotEmpty()) {
                            Button(
                                onClick = submitForm,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .testTag("save_tenant_button")
                            ) {
                                Text(stringResource(R.string.action_save))
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            if (selectableRooms.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "All rooms are full or no rooms exist yet. Add a room or increase bed capacity before checking in a tenant.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Section 1: Guest
                        TenantFormSectionCard(title = "Guest") {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = {
                                    fullName = it
                                    nameError = null
                                },
                                label = { Text(stringResource(R.string.label_full_name)) },
                                singleLine = true,
                                isError = nameError != null,
                                supportingText = nameError?.let { msg ->
                                    {
                                        Text(
                                            text = msg,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.testTag("tenant_name_error")
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tenant_name_input")
                            )

                            OutlinedTextField(
                                value = phone,
                                onValueChange = {
                                    phone = it
                                    phoneError = null
                                },
                                label = { Text(stringResource(R.string.label_phone)) },
                                singleLine = true,
                                isError = phoneError != null,
                                supportingText = phoneError?.let { msg ->
                                    {
                                        Text(
                                            text = msg,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.testTag("tenant_phone_error")
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tenant_phone_input")
                            )
                        }

                        // Section 2: Room & Rent
                        TenantFormSectionCard(title = "Room & Rent") {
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
                                    isError = roomError != null,
                                    supportingText = roomError?.let { msg ->
                                        {
                                            Text(
                                                text = msg,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.testTag("tenant_room_error")
                                            )
                                        }
                                    },
                                    label = { Text(stringResource(R.string.label_select_room)) },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomMenuExpanded)
                                    },
                                    shape = RoundedCornerShape(14.dp),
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
                                                selectedRoomId = roomItem.room.id
                                                roomError = null
                                                bedError = null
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
                                        bedError = null
                                    },
                                    label = { Text(stringResource(R.string.label_bed_label)) },
                                    singleLine = true,
                                    isError = bedError != null,
                                    supportingText = bedError?.let { msg ->
                                        {
                                            Text(
                                                text = msg,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.testTag("tenant_bed_error")
                                            )
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Right) }
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tenant_bed_input")
                                )
                                OutlinedTextField(
                                    value = monthlyRentText,
                                    onValueChange = {
                                        monthlyRentText = it.filter { ch -> ch.isDigit() }
                                        rentError = null
                                    },
                                    label = { Text("Rent ($currencySymbol)") },
                                    singleLine = true,
                                    isError = rentError != null,
                                    supportingText = rentError?.let { msg ->
                                        {
                                            Text(
                                                text = msg,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.testTag("tenant_rent_error")
                                            )
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tenant_rent_input")
                                )
                            }

                            OutlinedTextField(
                                value = depositText,
                                onValueChange = { depositText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Deposit ($currencySymbol)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tenant_deposit_input")
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    onClick = { showCheckInDatePicker = true },
                                    shape = RoundedCornerShape(14.dp),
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
                                AnimatedVisibility(visible = billingPreviewText != null) {
                                    Text(
                                        text = billingPreviewText.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("tenant_prorated_preview_text")
                                    )
                                }
                            }
                        }

                        // Section 3: ID & Contact
                        TenantFormSectionCard(title = "ID & Contact") {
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
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tenant_id_number_input")
                            )

                            OutlinedTextField(
                                value = emergencyContact,
                                onValueChange = { emergencyContact = it },
                                label = { Text(stringResource(R.string.label_emergency_contact)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tenant_emergency_input")
                            )

                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text(stringResource(R.string.label_notes)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        submitForm()
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tenant_notes_input")
                            )
                        }

                        Spacer(Modifier.height(24.dp))
                    }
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

    if (showDiscardDialog) {
        ConfirmActionDialog(
            title = "Discard Changes?",
            message = "You have unsaved tenant details. Closing now will discard your edits.",
            confirmLabel = "Discard",
            dismissLabel = "Keep Editing",
            isDestructive = true,
            confirmTestTag = "confirm_discard_tenant_button",
            dismissTestTag = "keep_editing_tenant_button",
            onDismiss = { showDiscardDialog = false },
            onConfirm = {
                showDiscardDialog = false
                onDismiss()
            }
        )
    }
}

@Composable
private fun TenantFormSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title.uppercase(),
                fontFamily = DmMonoFontFamily,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}
