package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.IssuePriority
import com.example.data.model.IssueStatus
import com.example.data.model.MaintenanceIssueEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IssueStatusBadge
import com.example.ui.components.PriorityBadge
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.util.BillingMonthUtil
import com.example.ui.viewmodel.IssueFilter
import com.example.ui.viewmodel.PgUiState

@Composable
fun IssuesScreen(
    uiState: PgUiState,
    onSelectFilter: (IssueFilter) -> Unit,
    onAddIssue: () -> Unit,
    onUpdateStatus: (MaintenanceIssueEntity, IssueStatus) -> Unit,
    onDeleteIssue: (MaintenanceIssueEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val openCount = uiState.issues.count { IssueStatus.fromName(it.status) == IssueStatus.OPEN }
    val inProgressCount = uiState.issues.count { IssueStatus.fromName(it.status) == IssueStatus.IN_PROGRESS }
    val resolvedCount = uiState.issues.count { IssueStatus.fromName(it.status) == IssueStatus.RESOLVED }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.issues_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "$openCount Open · $inProgressCount In Progress · $resolvedCount Resolved",
                    fontFamily = DmMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(IssueFilter.entries) { filter ->
                    FilterChip(
                        selected = uiState.issueFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("issue_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (uiState.filteredIssues.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Build,
                    title = stringResource(R.string.empty_issues_title),
                    subtitle = stringResource(R.string.empty_issues_subtitle),
                    primaryActionLabel = stringResource(R.string.action_log_issue),
                    onPrimaryAction = onAddIssue
                )
            }
        } else {
            items(uiState.filteredIssues, key = { it.id }) { issue ->
                IssueCard(
                    issue = issue,
                    onUpdateStatus = { next -> onUpdateStatus(issue, next) },
                    onDelete = { onDeleteIssue(issue) }
                )
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
private fun IssueCard(
    issue: MaintenanceIssueEntity,
    onUpdateStatus: (IssueStatus) -> Unit,
    onDelete: () -> Unit
) {
    val status = IssueStatus.fromName(issue.status)
    val priority = IssuePriority.fromName(issue.priority)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("issue_card_${issue.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PriorityBadge(priority)
                    IssueStatusBadge(status)
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = issue.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                val reporterSuffix = if (issue.raisedByName.isNotBlank()) " · By ${issue.raisedByName}" else ""
                Text(
                    text = "${issue.roomNumberLabel} · ${issue.category}$reporterSuffix · ${BillingMonthUtil.formatDate(issue.createdAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (issue.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = issue.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (status) {
                    IssueStatus.OPEN -> {
                        FilledTonalButton(
                            onClick = { onUpdateStatus(IssueStatus.IN_PROGRESS) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start Work", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onUpdateStatus(IssueStatus.RESOLVED) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Resolve", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    IssueStatus.IN_PROGRESS -> {
                        Button(
                            onClick = { onUpdateStatus(IssueStatus.RESOLVED) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mark Resolved", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    IssueStatus.RESOLVED -> {
                        FilledTonalButton(
                            onClick = { onUpdateStatus(IssueStatus.OPEN) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reopen", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
