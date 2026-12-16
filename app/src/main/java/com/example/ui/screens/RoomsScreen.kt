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
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.RoomWithOccupancy
import com.example.ui.components.BedSlotsRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.util.BillingMonthUtil
import com.example.ui.viewmodel.PgUiState

@Composable
fun RoomsScreen(
    uiState: PgUiState,
    onSelectFloor: (Int?) -> Unit,
    onToggleVacantOnly: () -> Unit,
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
                        FilterChip(
                            selected = uiState.vacantOnly,
                            onClick = onToggleVacantOnly,
                            label = { Text(stringResource(R.string.filter_vacant_only)) },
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
                    } else {
                        "No rooms match your filter"
                    },
                    subtitle = if (uiState.rooms.isEmpty()) {
                        stringResource(R.string.empty_rooms_subtitle)
                    } else {
                        "Try clearing the floor or vacancy filter to see all rooms."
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

        item { Spacer(Modifier.height(76.dp)) }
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
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("room_card_${room.roomNumber}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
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
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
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

                StatusPill(
                    text = if (roomWithOccupancy.isFull) "Full" else "${roomWithOccupancy.vacantBeds} Free",
                    containerColor = if (roomWithOccupancy.isFull) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (roomWithOccupancy.isFull) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
            }

            BedSlotsRow(
                totalBeds = room.totalBeds,
                activeTenants = roomWithOccupancy.activeTenants
            )

            if (roomWithOccupancy.vacantBeds > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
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
                        Text("Assign Bed", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
