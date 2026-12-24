package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bathroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.RoomWithOccupancy
import com.example.ui.components.BedSlotsRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NestPgCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.EditorialChipTextLight
import com.example.ui.theme.EditorialHoney
import com.example.ui.theme.EditorialHoneyDeep
import com.example.ui.theme.EditorialHoneySoft
import com.example.ui.theme.EditorialHoneyTrayDark
import com.example.ui.theme.EditorialInk
import com.example.ui.theme.LocalNestPgDarkTheme
import com.example.ui.util.BillingMonthUtil
import com.example.ui.viewmodel.PgUiState

@Composable
fun RoomsScreen(
    uiState: PgUiState,
    onSelectFloor: (Int?) -> Unit,
    onToggleVacantOnly: () -> Unit,
    onSearchChange: (String) -> Unit,
    onAddRoom: () -> Unit,
    onSelectRoom: (RoomWithOccupancy) -> Unit,
    onQuickCheckIn: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = uiState.profile.currencySymbol
    val summary = uiState.summary

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.rooms_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${summary.totalRooms} Rooms · ${summary.occupiedBeds}/${summary.totalBeds} Beds Occupied · ${summary.vacantBeds} Vacant",
                    fontFamily = DmMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (uiState.rooms.isNotEmpty() || uiState.roomSearchQuery.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = uiState.roomSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search room number, floor or guest...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.roomSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.testTag("room_search_clear_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_search_input")
                )
            }
        }

        if (uiState.rooms.isNotEmpty()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = uiState.selectedFloor == null,
                            onClick = { onSelectFloor(null) },
                            label = { Text(stringResource(R.string.filter_all_floors)) }
                        )
                    }
                    items(uiState.availableFloors) { floor ->
                        FilterChip(
                            selected = uiState.selectedFloor == floor,
                            onClick = { onSelectFloor(if (uiState.selectedFloor == floor) null else floor) },
                            label = { Text("Floor $floor") }
                        )
                    }
                    item {
                        val vacantRoomsCount = uiState.rooms.count { it.vacantBeds > 0 }
                        val vacantLabel = if (vacantRoomsCount > 0) {
                            "${stringResource(R.string.filter_vacant_only)} ($vacantRoomsCount)"
                        } else {
                            stringResource(R.string.filter_vacant_only)
                        }
                        FilterChip(
                            selected = uiState.vacantOnly,
                            onClick = onToggleVacantOnly,
                            label = { Text(vacantLabel) },
                            modifier = Modifier.testTag("filter_vacant_chip")
                        )
                    }
                }
            }
        }

        if (uiState.filteredRooms.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.MeetingRoom,
                    title = if (uiState.rooms.isEmpty()) {
                        stringResource(R.string.empty_rooms_title)
                    } else if (uiState.roomSearchQuery.isNotBlank()) {
                        "No rooms match \"${uiState.roomSearchQuery.trim()}\""
                    } else {
                        "No rooms match your filter"
                    },
                    subtitle = if (uiState.rooms.isEmpty()) {
                        stringResource(R.string.empty_rooms_subtitle)
                    } else {
                        "Try clearing your search, floor, or vacancy filter to see all rooms."
                    },
                    primaryActionLabel = if (uiState.rooms.isEmpty()) {
                        stringResource(R.string.action_add_room)
                    } else null,
                    onPrimaryAction = if (uiState.rooms.isEmpty()) onAddRoom else null
                )
            }
        } else {
            items(uiState.filteredRooms, key = { it.room.id }) { item ->
                RoomCard(
                    roomWithOccupancy = item,
                    currencySymbol = currency,
                    onClick = { onSelectRoom(item) },
                    onQuickCheckIn = { onQuickCheckIn(item.room.id) }
                )
            }
        }

        item { Spacer(Modifier.height(148.dp)) }
    }
}

@Composable
private fun RoomCard(
    roomWithOccupancy: RoomWithOccupancy,
    currencySymbol: String,
    onClick: () -> Unit,
    onQuickCheckIn: () -> Unit
) {
    val room = roomWithOccupancy.room
    val isDark = LocalNestPgDarkTheme.current
    val fillFraction = if (room.totalBeds > 0) {
        (roomWithOccupancy.occupiedBeds.toFloat() / room.totalBeds.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val accentColor = if (roomWithOccupancy.isFull) {
        if (isDark) EditorialHoney else EditorialInk
    } else {
        EditorialHoney
    }
    val badgeBg = when {
        !roomWithOccupancy.isFull && isDark -> EditorialHoney
        !roomWithOccupancy.isFull -> EditorialInk
        isDark -> EditorialHoneyTrayDark
        else -> EditorialHoneySoft
    }
    val badgeFg = when {
        !roomWithOccupancy.isFull && isDark -> EditorialInk
        !roomWithOccupancy.isFull -> androidx.compose.ui.graphics.Color.White
        isDark -> EditorialHoney
        else -> EditorialInk
    }
    val badgeSubFg = when {
        !roomWithOccupancy.isFull && isDark -> EditorialChipTextLight
        !roomWithOccupancy.isFull -> EditorialHoney
        isDark -> EditorialHoney
        else -> EditorialHoneyDeep
    }

    NestPgCard(
        accentColor = accentColor,
        cornerRadius = 20.dp,
        onClick = onClick,
        modifier = Modifier.testTag("room_card_${room.roomNumber}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {}
                ) {
                    Surface(
                        color = badgeBg,
                        contentColor = badgeFg,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = room.roomNumber,
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "FL ${room.floor}",
                                color = badgeSubFg,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = room.sharingLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${BillingMonthUtil.formatCurrency(room.rentPerBed, currencySymbol)}/bed",
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (room.hasAc) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.AcUnit,
                                        contentDescription = "AC",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text("AC", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (room.hasAttachedBath) {
                                Icon(
                                    imageVector = Icons.Filled.Bathroom,
                                    contentDescription = "Attached bathroom",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))
                StatusPill(
                    text = if (roomWithOccupancy.isFull) "Full" else "${roomWithOccupancy.vacantBeds} Free",
                    containerColor = if (roomWithOccupancy.isFull) {
                        if (isDark) EditorialHoneyTrayDark else EditorialHoneySoft
                    } else {
                        EditorialHoney
                    },
                    contentColor = if (roomWithOccupancy.isFull && isDark) {
                        EditorialHoney
                    } else {
                        EditorialInk
                    }
                )
            }

            LinearProgressIndicator(
                progress = { fillFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                strokeCap = StrokeCap.Round
            )

            BedSlotsRow(
                totalBeds = room.totalBeds,
                activeTenants = roomWithOccupancy.activeTenants
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${roomWithOccupancy.occupiedBeds}/${room.totalBeds} beds filled · Deposit ${BillingMonthUtil.formatCurrency(room.securityDeposit, currencySymbol)}",
                    fontFamily = DmMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (roomWithOccupancy.vacantBeds > 0) {
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onQuickCheckIn,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Assign Bed",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Text(
                        text = "At capacity",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}
