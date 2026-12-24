package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DashboardSummary
import com.example.data.model.LateFeeType
import com.example.data.model.PgProfileEntity
import com.example.data.model.ThemeMode
import com.example.ui.components.ChangeOwnerPinDialog
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.NestPgCard
import com.example.ui.components.ThemeModeSelector
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.util.ShareQrPosterUtil
import com.example.ui.util.UpiQrUtil
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OwnerProfileSettingsScreen(
    profile: PgProfileEntity,
    summary: DashboardSummary,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSaveProfile: (PgProfileEntity) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onChangePin: (currentPin: String, newPin: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onResetDemoData: () -> Unit = {},
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onBack)

    // Editable Property Identity fields (survive rotation)
    var propertyName by rememberSaveable(profile.propertyName) { mutableStateOf(profile.propertyName) }
    var address by rememberSaveable(profile.address) { mutableStateOf(profile.address) }
    var managerName by rememberSaveable(profile.managerName) { mutableStateOf(profile.managerName) }
    var managerPhone by rememberSaveable(profile.managerPhone) { mutableStateOf(profile.managerPhone) }
    var upiId by rememberSaveable(profile.upiId) { mutableStateOf(profile.upiId) }

    // Editable Billing & Late Fee fields (survive rotation)
    var rentDueDayText by rememberSaveable(profile.rentDueDay) { mutableStateOf(profile.rentDueDay.toString()) }
    var lateFeeEnabled by rememberSaveable(profile.lateFeeEnabled) { mutableStateOf(profile.lateFeeEnabled) }
    var lateFeeGraceText by rememberSaveable(profile.lateFeeGraceDays) { mutableStateOf(profile.lateFeeGraceDays.toString()) }
    var lateFeeType by rememberSaveable(profile.lateFeeType) { mutableStateOf(profile.lateFeeRuleType) }
    var lateFeeAmountText by rememberSaveable(profile.lateFeeAmount) { mutableStateOf(profile.lateFeeAmount.toString()) }

    var showChangePinDialog by rememberSaveable { mutableStateOf(false) }
    var showResetDemoConfirm by rememberSaveable { mutableStateOf(false) }
    var isSharingPoster by remember { mutableStateOf(false) }

    val effectiveUpi = upiId.trim()
    val effectivePropertyName = propertyName.trim().ifEmpty { "My PG Residence" }
    val qrBitmap: Bitmap? = remember(effectiveUpi, effectivePropertyName) {
        if (effectiveUpi.isBlank()) {
            null
        } else {
            val uri = UpiQrUtil.buildUpiPayUri(
                upiId = effectiveUpi,
                payeeName = effectivePropertyName,
                amountInr = 0,
                note = "$effectivePropertyName Rent"
            ).toString()
            UpiQrUtil.generateQrBitmap(uri, sizePx = 480)
        }
    }

    val ownerInitials = remember(profile.managerName, profile.propertyName) {
        val source = profile.managerName.trim().ifBlank { profile.propertyName.trim().ifBlank { "PG" } }
        source.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "PG" }
    }

    val propertyDirty = propertyName.trim() != profile.propertyName ||
        address.trim() != profile.address ||
        managerName.trim() != profile.managerName ||
        managerPhone.trim() != profile.managerPhone ||
        upiId.trim() != profile.upiId

    val parsedDueDay = rentDueDayText.toIntOrNull()?.coerceIn(1, 28) ?: profile.rentDueDay
    val parsedGrace = lateFeeGraceText.toIntOrNull()?.coerceIn(0, 30) ?: profile.lateFeeGraceDays
    val parsedFeeAmount = lateFeeAmountText.toIntOrNull()?.coerceAtLeast(0) ?: profile.lateFeeAmount

    val billingDirty = parsedDueDay != profile.rentDueDay ||
        lateFeeEnabled != profile.lateFeeEnabled ||
        parsedGrace != profile.lateFeeGraceDays ||
        lateFeeType != profile.lateFeeRuleType ||
        parsedFeeAmount != profile.lateFeeAmount

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.owner_settings_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("owner_settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Owner & Property Identity Card
                item {
                    NestPgCard(cornerRadius = 20.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = ownerInitials,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.propertyName.ifBlank { stringResource(R.string.default_pg_name) },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = profile.managerName.ifBlank { "PG Owner Workspace" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "${summary.totalRooms} rooms · ${summary.activeTenants} active residents",
                                            fontFamily = DmMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Property & Owner Details",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            OutlinedTextField(
                                value = propertyName,
                                onValueChange = { propertyName = it },
                                label = { Text(stringResource(R.string.label_pg_name)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_pg_name_input")
                            )

                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                label = { Text(stringResource(R.string.label_pg_address)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_pg_address_input")
                            )

                            OutlinedTextField(
                                value = managerName,
                                onValueChange = { managerName = it },
                                label = { Text(stringResource(R.string.label_manager_name)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_manager_name_input")
                            )

                            OutlinedTextField(
                                value = managerPhone,
                                onValueChange = { managerPhone = it },
                                label = { Text(stringResource(R.string.label_manager_phone)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_manager_phone_input")
                            )

                            OutlinedTextField(
                                value = upiId,
                                onValueChange = { upiId = it },
                                label = { Text(stringResource(R.string.label_owner_upi_id)) },
                                placeholder = { Text("e.g. yourpg@okaxis") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_upi_id_input")
                            )

                            Button(
                                onClick = {
                                    onSaveProfile(
                                        profile.copy(
                                            propertyName = propertyName.trim().ifEmpty { "My PG Residence" },
                                            address = address.trim(),
                                            managerName = managerName.trim(),
                                            managerPhone = managerPhone.trim(),
                                            upiId = upiId.trim()
                                        )
                                    )
                                },
                                enabled = propertyDirty,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_property_details_button")
                            ) {
                                Text("Save Property Details")
                            }
                        }
                    }
                }

                // 2. Payments & Shareable UPI QR Poster Card
                item {
                    NestPgCard(cornerRadius = 20.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QrCode2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Payments & UPI QR Poster",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Share a printable QR card on WhatsApp or notice boards",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (qrBitmap != null) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Pure white backing ensures reliable QR scanning in Dark mode
                                    Surface(
                                        color = Color.White,
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        tonalElevation = 0.dp
                                    ) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = "PG rent payment UPI QR code",
                                            contentScale = ContentScale.Fit,
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier
                                                .size(188.dp)
                                                .padding(12.dp)
                                        )
                                    }

                                    Text(
                                        text = effectiveUpi,
                                        fontFamily = DmMonoFontFamily,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    if (upiId.trim() != profile.upiId) {
                                        Text(
                                            text = "Previewing unsaved UPI ID — tap Save Property Details above to store it.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("PG UPI ID", effectiveUpi))
                                                onNotify("UPI ID copied")
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("copy_owner_upi_button")
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Copy UPI")
                                        }

                                        Button(
                                            onClick = {
                                                isSharingPoster = true
                                                scope.launch {
                                                    val res = ShareQrPosterUtil.shareUpiQrPoster(
                                                        context = context,
                                                        propertyName = effectivePropertyName,
                                                        upiId = effectiveUpi,
                                                        managerPhone = managerPhone.trim(),
                                                        address = address.trim()
                                                    )
                                                    isSharingPoster = false
                                                    res.onFailure { err ->
                                                        onNotify(err.message ?: "Unable to share QR poster")
                                                    }
                                                }
                                            },
                                            enabled = !isSharingPoster,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("share_upi_qr_poster_button")
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isSharingPoster) "Preparing..." else stringResource(R.string.action_share_qr_poster))
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Add your PG UPI ID above (for example yourpg@okaxis) to generate a scannable payment QR and shareable poster for residents.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Billing & Late Fee Rules Card
                item {
                    NestPgCard(cornerRadius = 20.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Billing & Late Fee Rules",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            OutlinedTextField(
                                value = rentDueDayText,
                                onValueChange = { rentDueDayText = it.filter(Char::isDigit).take(2) },
                                label = { Text(stringResource(R.string.label_rent_due_day)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_due_day_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto Late Fee Rules",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Suggest fees for bills overdue past grace days",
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
                                            modifier = Modifier.testTag("settings_late_fee_type_${type.name.lowercase()}")
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = lateFeeGraceText,
                                        onValueChange = { lateFeeGraceText = it.filter(Char::isDigit).take(2) },
                                        label = { Text("Grace Days") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_late_fee_grace_input")
                                    )
                                    OutlinedTextField(
                                        value = lateFeeAmountText,
                                        onValueChange = { lateFeeAmountText = it.filter(Char::isDigit).take(5) },
                                        label = { Text("Fee (${profile.currencySymbol})") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_late_fee_amount_input")
                                    )
                                }

                                Text(
                                    text = if (lateFeeType == LateFeeType.FLAT) {
                                        "Example: ${profile.currencySymbol}$parsedFeeAmount flat fee after $parsedGrace grace day(s)"
                                    } else {
                                        "Example: ${profile.currencySymbol}$parsedFeeAmount/day after $parsedGrace grace day(s)"
                                    },
                                    fontFamily = DmMonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Button(
                                onClick = {
                                    onSaveProfile(
                                        profile.copy(
                                            rentDueDay = parsedDueDay,
                                            lateFeeEnabled = lateFeeEnabled,
                                            lateFeeGraceDays = parsedGrace,
                                            lateFeeType = lateFeeType.name,
                                            lateFeeAmount = parsedFeeAmount
                                        )
                                    )
                                },
                                enabled = billingDirty,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_billing_rules_button")
                            ) {
                                Text("Save Billing Rules")
                            }
                        }
                    }
                }

                // 4. Appearance Card
                item {
                    ThemeModeSelector(
                        selectedMode = profile.appThemeMode,
                        onSelectMode = onSelectThemeMode
                    )
                }

                // 5. Security Card
                item {
                    NestPgCard(cornerRadius = 20.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Owner Login PIN",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "4-digit PIN protects owner workspace access",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { showChangePinDialog = true },
                                modifier = Modifier.testTag("open_change_pin_button")
                            ) {
                                Text(stringResource(R.string.action_change_pin))
                            }
                        }
                    }
                }

                // 6. Offline Backup & Restore Card
                item {
                    NestPgCard(cornerRadius = 20.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Offline Backup & Restore",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Save a local JSON copy of all rooms, residents, bills, and settings before switching phones.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onExportBackup,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_export_backup_button")
                                ) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export JSON")
                                }
                                OutlinedButton(
                                    onClick = onRestoreBackup,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_restore_backup_button")
                                ) {
                                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Restore")
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Demo Showcase Data",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Reload fresh sample rooms, active residents, an overdue previous-month bill, UTR verification item, move-out notice, and issues. Your PIN and theme stay saved.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = { showResetDemoConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_reset_demo_data_button")
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_reset_demo_data))
                            }
                        }
                    }
                }

                // 7. Account & App Info
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_settings_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_sign_out))
                        }
                        Text(
                            text = stringResource(R.string.offline_mode_footer),
                            fontFamily = DmMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showChangePinDialog) {
        ChangeOwnerPinDialog(
            onDismiss = { showChangePinDialog = false },
            onChangePin = onChangePin
        )
    }

    if (showResetDemoConfirm) {
        ConfirmActionDialog(
            title = "Reset Demo Data?",
            message = "This replaces all current rooms, residents, rent bills, move-out notices, and issues with fresh demo records (including an overdue previous-month bill). Your Owner PIN and theme preference will be kept.",
            confirmLabel = "Reset Demo",
            isDestructive = true,
            confirmTestTag = "confirm_reset_demo_button",
            onDismiss = { showResetDemoConfirm = false },
            onConfirm = {
                showResetDemoConfirm = false
                onResetDemoData()
            }
        )
    }
}
