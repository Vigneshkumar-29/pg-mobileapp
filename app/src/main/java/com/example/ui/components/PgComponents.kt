package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Timelapse
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.IssuePriority
import com.example.data.model.IssueStatus
import com.example.data.model.MoveOutStatus
import com.example.data.model.RentStatus
import com.example.data.model.TenantEntity
import com.example.data.model.ThemeMode
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.LocalNestPgDarkTheme
import com.example.ui.theme.StatusDueContainerDark
import com.example.ui.theme.StatusDueContainerLight
import com.example.ui.theme.StatusDueContentDark
import com.example.ui.theme.StatusDueRed
import com.example.ui.theme.StatusInProgressBlue
import com.example.ui.theme.StatusInProgressContainerDark
import com.example.ui.theme.StatusInProgressContainerLight
import com.example.ui.theme.StatusInProgressContentDark
import com.example.ui.theme.StatusPaidContainerDark
import com.example.ui.theme.StatusPaidContainerLight
import com.example.ui.theme.StatusPaidContentDark
import com.example.ui.theme.StatusPaidGreen
import com.example.ui.theme.StatusPartialAmber
import com.example.ui.theme.StatusPartialContainerDark
import com.example.ui.theme.StatusPartialContainerLight
import com.example.ui.theme.StatusPartialContentDark
import com.example.ui.util.BillingMonthUtil

/**
 * Unified flat tonal card with a 1dp hairline border and an optional semantic left accent strip.
 * Replaces scattered drop shadows and dark-mode sunken card backgrounds.
 */
@Composable
fun NestPgCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    accentColor: Color? = null,
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = modifier
        .fillMaxWidth()
        .clip(shape)
        .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m }

    Surface(
        color = containerColor,
        shape = shape,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = baseModifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (accentColor != null) {
                        Modifier.drawBehind {
                            drawRect(
                                color = accentColor,
                                size = Size(4.dp.toPx(), size.height)
                            )
                        }
                    } else {
                        Modifier
                    }
                ),
            content = content
        )
    }
}

@Composable
fun BrandedLoadingScreen(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "brand_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val alpha by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .size(72.dp)
                    .scale(pulse)
                    .alpha(alpha)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Apartment,
                        contentDescription = stringResource(R.string.app_name),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Preparing your residence workspace…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun rentStatusAccentColor(status: RentStatus, isOverdue: Boolean = false): Color {
    val isDark = LocalNestPgDarkTheme.current
    return when {
        isOverdue -> if (isDark) StatusDueContentDark else StatusDueRed
        status == RentStatus.PAID -> if (isDark) StatusPaidContentDark else StatusPaidGreen
        status == RentStatus.VERIFYING -> if (isDark) StatusInProgressContentDark else StatusInProgressBlue
        status == RentStatus.PARTIAL -> if (isDark) StatusPartialContentDark else StatusPartialAmber
        else -> if (isDark) StatusDueContentDark else StatusDueRed
    }
}

@Composable
fun issueStatusAccentColor(status: IssueStatus): Color {
    val isDark = LocalNestPgDarkTheme.current
    return when (status) {
        IssueStatus.OPEN -> if (isDark) StatusDueContentDark else StatusDueRed
        IssueStatus.IN_PROGRESS -> if (isDark) StatusInProgressContentDark else StatusInProgressBlue
        IssueStatus.RESOLVED -> if (isDark) StatusPaidContentDark else StatusPaidGreen
    }
}

@Composable
fun moveOutAccentColor(status: MoveOutStatus): Color {
    val isDark = LocalNestPgDarkTheme.current
    return when (status) {
        MoveOutStatus.REQUESTED -> if (isDark) StatusPartialContentDark else StatusPartialAmber
        MoveOutStatus.APPROVED -> if (isDark) StatusInProgressContentDark else StatusInProgressBlue
        MoveOutStatus.SETTLED -> if (isDark) StatusPaidContentDark else StatusPaidGreen
        MoveOutStatus.CANCELLED -> MaterialTheme.colorScheme.outline
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RentStatusBadge(status: RentStatus, modifier: Modifier = Modifier) {
    val isDark = LocalNestPgDarkTheme.current
    val (bg, fg, icon) = when (status) {
        RentStatus.PAID -> Triple(
            if (isDark) StatusPaidContainerDark else StatusPaidContainerLight,
            if (isDark) StatusPaidContentDark else StatusPaidGreen,
            Icons.Filled.CheckCircle
        )
        RentStatus.PARTIAL -> Triple(
            if (isDark) StatusPartialContainerDark else StatusPartialContainerLight,
            if (isDark) StatusPartialContentDark else StatusPartialAmber,
            Icons.Filled.Timelapse
        )
        RentStatus.VERIFYING -> Triple(
            if (isDark) StatusInProgressContainerDark else StatusInProgressContainerLight,
            if (isDark) StatusInProgressContentDark else StatusInProgressBlue,
            Icons.Filled.HourglassTop
        )
        RentStatus.PENDING -> Triple(
            if (isDark) StatusDueContainerDark else StatusDueContainerLight,
            if (isDark) StatusDueContentDark else StatusDueRed,
            Icons.Filled.Schedule
        )
    }
    StatusPill(text = status.label, containerColor = bg, contentColor = fg, icon = icon, modifier = modifier)
}

@Composable
fun OverdueBadge(overdueDays: Int, modifier: Modifier = Modifier) {
    val isDark = LocalNestPgDarkTheme.current
    val bg = if (isDark) StatusDueContainerDark else StatusDueContainerLight
    val fg = if (isDark) StatusDueContentDark else StatusDueRed
    StatusPill(
        text = "${overdueDays}d overdue",
        containerColor = bg,
        contentColor = fg,
        icon = Icons.Filled.WarningAmber,
        modifier = modifier
    )
}

@Composable
fun MoveOutStatusBadge(status: MoveOutStatus, modifier: Modifier = Modifier) {
    val isDark = LocalNestPgDarkTheme.current
    val (bg, fg, icon) = when (status) {
        MoveOutStatus.REQUESTED -> Triple(
            if (isDark) StatusPartialContainerDark else StatusPartialContainerLight,
            if (isDark) StatusPartialContentDark else StatusPartialAmber,
            Icons.Filled.Schedule
        )
        MoveOutStatus.APPROVED -> Triple(
            if (isDark) StatusInProgressContainerDark else StatusInProgressContainerLight,
            if (isDark) StatusInProgressContentDark else StatusInProgressBlue,
            Icons.Filled.EventAvailable
        )
        MoveOutStatus.SETTLED -> Triple(
            if (isDark) StatusPaidContainerDark else StatusPaidContainerLight,
            if (isDark) StatusPaidContentDark else StatusPaidGreen,
            Icons.Filled.CheckCircle
        )
        MoveOutStatus.CANCELLED -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Filled.Cancel
        )
    }
    StatusPill(text = status.label, containerColor = bg, contentColor = fg, icon = icon, modifier = modifier)
}

@Composable
fun IssueStatusBadge(status: IssueStatus, modifier: Modifier = Modifier) {
    val isDark = LocalNestPgDarkTheme.current
    val (bg, fg, icon) = when (status) {
        IssueStatus.OPEN -> Triple(
            if (isDark) StatusDueContainerDark else StatusDueContainerLight,
            if (isDark) StatusDueContentDark else StatusDueRed,
            Icons.Filled.ErrorOutline
        )
        IssueStatus.IN_PROGRESS -> Triple(
            if (isDark) StatusInProgressContainerDark else StatusInProgressContainerLight,
            if (isDark) StatusInProgressContentDark else StatusInProgressBlue,
            Icons.Filled.Build
        )
        IssueStatus.RESOLVED -> Triple(
            if (isDark) StatusPaidContainerDark else StatusPaidContainerLight,
            if (isDark) StatusPaidContentDark else StatusPaidGreen,
            Icons.Filled.CheckCircle
        )
    }
    StatusPill(text = status.label, containerColor = bg, contentColor = fg, icon = icon, modifier = modifier)
}

@Composable
fun PriorityBadge(priority: IssuePriority, modifier: Modifier = Modifier) {
    val isDark = LocalNestPgDarkTheme.current
    val (bg, fg, icon) = when (priority) {
        IssuePriority.URGENT -> Triple(
            if (isDark) StatusDueContainerDark else StatusDueContainerLight,
            if (isDark) StatusDueContentDark else StatusDueRed,
            Icons.Filled.PriorityHigh
        )
        IssuePriority.MEDIUM -> Triple(
            if (isDark) StatusPartialContainerDark else StatusPartialContainerLight,
            if (isDark) StatusPartialContentDark else StatusPartialAmber,
            Icons.Filled.Flag
        )
        IssuePriority.LOW -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Filled.Remove
        )
    }
    StatusPill(text = priority.label, containerColor = bg, contentColor = fg, icon = icon, modifier = modifier)
}

/**
 * Compact 3-step horizontal progress rail for Maintenance Issues & Move-Out Notices.
 */
@Composable
fun StepProgressTracker(
    steps: List<String>,
    activeStepIndex: Int,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val clampedIndex = activeStepIndex.coerceIn(0, (steps.size - 1).coerceAtLeast(0))
    val trackBg = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { idx, _ ->
                val isCompleted = idx < clampedIndex
                val isActive = idx == clampedIndex
                val dotColor by animateColorAsState(
                    targetValue = if (isCompleted || isActive) accentColor else trackBg,
                    animationSpec = tween(220),
                    label = "step_dot_color"
                )

                Box(
                    modifier = Modifier
                        .size(if (isActive) 18.dp else 14.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(10.dp)
                        )
                    } else if (isActive) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }

                if (idx < steps.lastIndex) {
                    val segFill by animateFloatAsState(
                        targetValue = if (idx < clampedIndex) 1f else 0f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 240f),
                        label = "step_seg_fill"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .padding(horizontal = 3.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(trackBg)
                    ) {
                        if (segFill > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(segFill)
                                    .height(3.dp)
                                    .background(accentColor)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            steps.forEachIndexed { idx, label ->
                val highlighted = idx <= clampedIndex
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (idx == clampedIndex) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp
                    ),
                    color = if (highlighted) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = when (idx) {
                        0 -> TextAlign.Start
                        steps.lastIndex -> TextAlign.End
                        else -> TextAlign.Center
                    }
                )
            }
        }
    }
}

@Composable
fun OccupancyDonutRing(
    percent: Int,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    strokeWidth: Dp = 9.dp
) {
    val targetSweep = (percent.coerceIn(0, 100) / 100f) * 360f
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 220f),
        label = "occupancy_sweep"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val activeColor = MaterialTheme.colorScheme.primary
    val accentDot = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            if (animatedSweep > 0f) {
                drawArc(
                    color = if (percent >= 95) accentDot else activeColor,
                    startAngle = -90f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$percent%",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "FULL",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MonthSelectorBar(
    billingMonth: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPreviousMonth,
                modifier = Modifier.testTag("prev_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_prev_month)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = BillingMonthUtil.formatMonthLabel(billingMonth),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Billing Cycle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onNextMonth,
                modifier = Modifier.testTag("next_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_next_month)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BedSlotsRow(
    totalBeds: Int,
    activeTenants: List<TenantEntity>,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val occupiedCount = activeTenants.size
        activeTenants.forEach { tenant ->
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bed,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${tenant.bedLabel} · ${tenant.fullName.substringBefore(" ")}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        val vacant = (totalBeds - occupiedCount).coerceAtLeast(0)
        repeat(vacant) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bed,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Vacant",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                modifier = Modifier.size(60.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Spacer(Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPrimaryAction,
                        modifier = Modifier.testTag("empty_primary_action")
                    ) {
                        Text(primaryActionLabel, maxLines = 1, softWrap = false)
                    }
                    if (secondaryActionLabel != null && onSecondaryAction != null) {
                        FilledTonalButton(
                            onClick = onSecondaryAction,
                            modifier = Modifier.testTag("empty_secondary_action")
                        ) {
                            Text(secondaryActionLabel, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeModeSelector(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    NestPgCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.appearance_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Applies immediately across Owner and Resident views",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val icon = when (mode) {
                        ThemeMode.SYSTEM -> Icons.Filled.SettingsBrightness
                        ThemeMode.LIGHT -> Icons.Filled.LightMode
                        ThemeMode.DARK -> Icons.Filled.DarkMode
                    }
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.label) },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                    )
                }
            }
        }
    }
}
