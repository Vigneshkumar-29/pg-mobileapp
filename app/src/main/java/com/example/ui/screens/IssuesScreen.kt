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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.IssuePriority
import com.example.data.model.IssueStatus
import com.example.data.model.MaintenanceIssueEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FolderTabOption
import com.example.ui.components.FolderTabbedTray
import com.example.ui.components.IssueStatusBadge
import com.example.ui.components.NestPgCard
import com.example.ui.components.PriorityBadge
import com.example.ui.components.StepProgressTracker
import com.example.ui.components.issueStatusAccentColor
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
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
            val tabs = IssueFilter.entries.map { filter ->
                val count = when (filter) {
                    IssueFilter.ACTIVE -> openCount + inProgressCount
                    IssueFilter.OPEN -> openCount
                    IssueFilter.IN_PROGRESS -> inProgressCount
                    IssueFilter.RESOLVED -> resolvedCount
                    IssueFilter.ALL -> uiState.issues.size
                }
                FolderTabOption(
                    id = filter.name,
                    label = filter.label,
                    count = count,
                    testTag = "issue_filter_${filter.name.lowercase()}"
                )
            }

            FolderTabbedTray(
                tabs = tabs,
                selectedTabId = uiState.issueFilter.name,
                onSelectTab = { id ->
                    IssueFilter.entries.firstOrNull { it.name == id }?.let(onSelectFilter)
                },
                title = "Maintenance Queue"
            ) {
                if (uiState.filteredIssues.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Build,
                        title = stringResource(R.string.empty_issues_title),
                        subtitle = stringResource(R.string.empty_issues_subtitle),
                        primaryActionLabel = stringResource(R.string.action_log_issue),
                        onPrimaryAction = onAddIssue
                    )
                } else {
                    uiState.filteredIssues.forEach { issue ->
                        IssueCard(
                            issue = issue,
                            onUpdateStatus = { next -> onUpdateStatus(issue, next) },
                            onDelete = { onDeleteIssue(issue) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(148.dp)) }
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
    val accentColor = issueStatusAccentColor(status)
    val stepIndex = when (status) {
        IssueStatus.OPEN -> 0
        IssueStatus.IN_PROGRESS -> 1
        IssueStatus.RESOLVED -> 2
    }

    NestPgCard(
        accentColor = accentColor,
        cornerRadius = 18.dp,
        modifier = Modifier.testTag("issue_card_${issue.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 14.dp, top = 10.dp, bottom = 14.dp),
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

            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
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

            StepProgressTracker(
                steps = listOf("Open", "In Progress", "Resolved"),
                activeStepIndex = stepIndex,
                accentColor = accentColor,
                modifier = Modifier.padding(vertical = 2.dp)
            )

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
                            Text(
                                text = "Start Work",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onUpdateStatus(IssueStatus.RESOLVED) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Resolve",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    IssueStatus.IN_PROGRESS -> {
                        Button(
                            onClick = { onUpdateStatus(IssueStatus.RESOLVED) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Mark Resolved",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    IssueStatus.RESOLVED -> {
                        FilledTonalButton(
                            onClick = { onUpdateStatus(IssueStatus.OPEN) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Reopen",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}
