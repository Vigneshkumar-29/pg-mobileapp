package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.EditorialChipTextLight
import com.example.ui.theme.EditorialDarkCaption
import com.example.ui.theme.EditorialDarkMutedLabel
import com.example.ui.theme.EditorialHoney
import com.example.ui.theme.EditorialHoneyBorder
import com.example.ui.theme.EditorialHoneyChip
import com.example.ui.theme.EditorialHoneyDeep
import com.example.ui.theme.EditorialHoneySoft
import com.example.ui.theme.EditorialHoneyTrayBorderDark
import com.example.ui.theme.EditorialHoneyTrayBottomDark
import com.example.ui.theme.EditorialHoneyTrayBottomLight
import com.example.ui.theme.EditorialHoneyTrayDark
import com.example.ui.theme.EditorialInk
import com.example.ui.theme.EditorialInkBorderDark
import com.example.ui.theme.EditorialInkBorderLight
import com.example.ui.theme.EditorialInkElevated
import com.example.ui.theme.EditorialInkMuted
import com.example.ui.theme.LocalNestPgDarkTheme
import com.example.ui.util.BillingMonthUtil

/**
 * Friendly avatar greeting header inspired by editorial fintech layouts.
 * Enforces 48.dp touch targets for all trailing circular icon controls.
 */
@Composable
fun GreetingHeaderRow(
    initials: String,
    greeting: String,
    displayName: String,
    subtitleBadge: String? = null,
    modifier: Modifier = Modifier,
    trailingActions: @Composable () -> Unit = {}
) {
    val isDark = LocalNestPgDarkTheme.current
    val avatarBg = if (isDark) EditorialHoney else EditorialInk
    val avatarFg = if (isDark) EditorialInk else Color.White

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                color = avatarBg,
                contentColor = avatarFg,
                shape = CircleShape,
                border = BorderStroke(1.5.dp, if (isDark) EditorialHoneyBorder else EditorialHoney),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initials,
                        fontFamily = DmMonoFontFamily,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (!subtitleBadge.isNullOrBlank()) {
                        Surface(
                            color = if (isDark) EditorialHoneyTrayDark else EditorialHoneySoft,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, if (isDark) EditorialHoneyTrayBorderDark else EditorialHoneyBorder)
                        ) {
                            Text(
                                text = subtitleBadge,
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isDark) EditorialHoney else EditorialHoneyDeep,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            trailingActions()
        }
    }
}

/**
 * Circular hairline-bordered action icon button with guaranteed 48.dp touch target.
 */
@Composable
fun HeaderCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val isDark = LocalNestPgDarkTheme.current
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick, role = Role.Button)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (isDark) EditorialHoney else EditorialInk,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Split dual-metric white summary card inspired by the Current Balance | Bonus Balance panel.
 * Features a centered floating circular emblem above the vertical divider.
 */
@Composable
fun SplitMetricCard(
    emblemIcon: ImageVector,
    leftLabel: String,
    leftValue: String,
    leftCaption: String? = null,
    onLeftClick: (() -> Unit)? = null,
    rightLabel: String,
    rightValue: String,
    rightCaption: String? = null,
    rightValueColor: Color = MaterialTheme.colorScheme.onSurface,
    onRightClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalNestPgDarkTheme.current
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 18.dp, start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .let { m -> if (onLeftClick != null) m.clickable(onClick = onLeftClick) else m }
                        .semantics(mergeDescendants = true) {
                            contentDescription = listOfNotNull(leftLabel, leftValue, leftCaption).joinToString(", ")
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = leftLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = leftValue,
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!leftCaption.isNullOrBlank()) {
                        Text(
                            text = leftCaption,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDark) EditorialHoney else EditorialHoneyDeep,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(52.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .let { m -> if (onRightClick != null) m.clickable(onClick = onRightClick) else m }
                        .semantics(mergeDescendants = true) {
                            contentDescription = listOfNotNull(rightLabel, rightValue, rightCaption).joinToString(", ")
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = rightLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = rightValue,
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        color = rightValueColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!rightCaption.isNullOrBlank()) {
                        Text(
                            text = rightCaption,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Centered floating emblem badge straddling the top hairline
        Surface(
            color = if (isDark) EditorialHoney else EditorialInk,
            contentColor = if (isDark) EditorialInk else EditorialHoney,
            shape = CircleShape,
            border = BorderStroke(3.dp, MaterialTheme.colorScheme.background),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = emblemIcon,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

/**
 * Signature pill CTA inspired by the Deposit / Withdraw capsule buttons:
 * Ink-Black pill housing a warm Honey-Gold inner icon cap on the left.
 */
@Composable
fun AmberCapPillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    useLightCap: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = LocalNestPgDarkTheme.current
    val pillBg = if (isDark) EditorialInkElevated else EditorialInk
    val pillBorder = if (isDark) {
        if (useLightCap) EditorialInkBorderDark else EditorialHoneyBorder.copy(alpha = 0.65f)
    } else {
        EditorialInk
    }
    val capBg = if (useLightCap) Color.White else EditorialHoney
    val capFg = EditorialInk

    Surface(
        color = pillBg,
        contentColor = Color.White,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, pillBorder),
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick, role = Role.Button)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = capBg,
                contentColor = capFg,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            )
        }
    }
}

/**
 * Navigation item descriptor for the floating dark ink pill bottom bar.
 */
data class FloatingPillNavItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0,
    val showDot: Boolean = false,
    val testTag: String
)

/**
 * Signature floating dark ink pill navigation bar with white active circle indicator.
 * Respects system navigationBars insets and enforces >= 48.dp touch targets on every icon.
 */
@Composable
fun FloatingInkPillNavBar(
    items: List<FloatingPillNavItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalNestPgDarkTheme.current
    val pillContainer = if (isDark) EditorialInkElevated else EditorialInk
    val pillBorder = if (isDark) EditorialInkBorderDark else EditorialInkBorderLight

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = pillContainer,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, pillBorder),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.height(64.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items.forEach { item ->
                    val selected = item.id == selectedId
                    val circleSize by animateDpAsState(
                        targetValue = if (selected) 48.dp else 0.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "nav_circle_size"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = when {
                            selected -> EditorialInk
                            else -> EditorialDarkCaption
                        },
                        animationSpec = tween(180),
                        label = "nav_icon_tint"
                    )

                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(item.id) }
                            )
                            .testTag(item.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(circleSize)
                                    .clip(CircleShape)
                                    .background(if (isDark) EditorialHoney else Color.White)
                            )
                        }

                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )

                        if (item.badgeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-6).dp, y = 7.dp)
                                    .clip(CircleShape)
                                    .background(EditorialHoney)
                                    .border(1.5.dp, pillContainer, CircleShape)
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (item.badgeCount > 9) "9+" else item.badgeCount.toString(),
                                    fontFamily = DmMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EditorialInk,
                                    maxLines = 1
                                )
                            }
                        } else if (item.showDot) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-10).dp, y = 10.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(EditorialHoney)
                                    .border(1.5.dp, pillContainer, CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tab descriptor for FolderTabbedTray.
 */
data class FolderTabOption(
    val id: String,
    val label: String,
    val count: Int? = null,
    val icon: ImageVector? = null,
    val testTag: String? = null
)

/**
 * Iconic folder-tabbed honey-gold tray inspired by the Top Events amber surface in Image 1.
 * Hosts a rounded pill tab strip along the top edge seamlessly connected to the warm content tray.
 */
@Composable
fun FolderTabbedTray(
    tabs: List<FolderTabOption>,
    selectedTabId: String,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    trailingHeader: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalNestPgDarkTheme.current
    val trayBrush = if (isDark) {
        Brush.verticalGradient(listOf(EditorialHoneyTrayDark, EditorialHoneyTrayBottomDark))
    } else {
        Brush.verticalGradient(listOf(EditorialHoney, EditorialHoneyTrayBottomLight))
    }
    val trayBorder = if (isDark) EditorialHoneyTrayBorderDark else EditorialHoneyBorder

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // Optional row label above the tray
        if (!title.isNullOrBlank() || trailingHeader != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                trailingHeader?.invoke()
            }
        }

        // Scrollable folder tab pills sitting cleanly on top of the amber tray
        if (tabs.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(tabs) { _, tab ->
                    val isSelected = tab.id == selectedTabId
                    val pillBg = when {
                        isSelected && isDark -> EditorialHoney
                        isSelected -> Color.White
                        isDark -> EditorialHoneyTrayDark
                        else -> EditorialHoneyChip
                    }
                    val pillFg = when {
                        isSelected -> EditorialInk
                        isDark -> EditorialHoney
                        else -> EditorialChipTextLight
                    }
                    val pillBorder = when {
                        isSelected -> if (isDark) EditorialHoney else Color.White
                        isDark -> EditorialHoneyTrayBorderDark
                        else -> EditorialHoneyBorder
                    }

                    Surface(
                        color = pillBg,
                        contentColor = pillFg,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, pillBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = { onSelectTab(tab.id) }, role = Role.Tab)
                            .let { m -> if (tab.testTag != null) m.testTag(tab.testTag) else m }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (tab.icon != null) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                            if (tab.count != null) {
                                Surface(
                                    color = if (isDark && !isSelected) {
                                        EditorialHoneyBorder.copy(alpha = 0.25f)
                                    } else {
                                        EditorialInk.copy(alpha = 0.1f)
                                    },
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = tab.count.toString(),
                                        fontFamily = DmMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = pillFg,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        // Warm Honey-Gold editorial tray body
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(trayBrush)
                .border(1.dp, trayBorder, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                content()
            }
        }
    }
}

/**
 * Data point for the smooth 6-month rent collection sparkline chart.
 */
data class CollectionTrendPoint(
    val monthKey: String,
    val shortLabel: String,
    val collected: Int,
    val expected: Int,
    val isSelected: Boolean = false
)

/**
 * Smooth dual-series cubic-Bezier collection trend chart (Collected vs Expected).
 * Animates line draw-in smoothly and lets users tap any month label to inspect its exact figures.
 */
@Composable
fun CollectionTrendSparklineCard(
    points: List<CollectionTrendPoint>,
    currencySymbol: String,
    title: String = "Collection Trend",
    subtitle: String = "Last 6 billing months",
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalNestPgDarkTheme.current
    var played by remember { mutableStateOf(false) }
    LaunchedEffect(points) { played = true }
    val drawProgress by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "sparkline_progress"
    )

    val defaultSelectedKey = remember(points) {
        (points.firstOrNull { it.isSelected } ?: points.lastOrNull())?.monthKey.orEmpty()
    }
    var inspectedMonthKey by rememberSaveable { mutableStateOf(defaultSelectedKey) }
    val selectedPoint = remember(points, inspectedMonthKey) {
        points.firstOrNull { it.monthKey == inspectedMonthKey }
            ?: points.firstOrNull { it.isSelected }
            ?: points.lastOrNull()
    }

    val maxVal = remember(points) {
        points.maxOfOrNull { maxOf(it.collected, it.expected) }?.coerceAtLeast(1) ?: 1
    }
    val hasData = remember(points) { points.any { it.collected > 0 || it.expected > 0 } }
    val hasExpectedSeries = remember(points) { points.any { it.expected > 0 } }
    val selectedPct = remember(selectedPoint) {
        val pt = selectedPoint ?: return@remember 0
        if (pt.expected <= 0) 0 else ((pt.collected.toFloat() / pt.expected.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }

    val strokeColor = if (isDark) EditorialHoney else EditorialInk
    val expectedStrokeColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    val fillTopColor = EditorialHoney.copy(alpha = if (isDark) 0.34f else 0.45f)
    val fillBottomColor = EditorialHoney.copy(alpha = 0.02f)
    val guideColor = MaterialTheme.colorScheme.outlineVariant
    val dotOuterColor = EditorialHoney
    val dotInnerColor = EditorialInk

    NestPgCard(
        cornerRadius = 22.dp,
        onClick = onClick,
        modifier = modifier.testTag("overview_collection_trend_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selectedPoint != null && hasData) {
                    Spacer(Modifier.width(8.dp))
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("chart_selected_readout")
                    ) {
                        Text(
                            text = BillingMonthUtil.formatCurrency(selectedPoint.collected, currencySymbol),
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isDark) EditorialHoney else EditorialInk
                        )
                        val meta = if (selectedPoint.expected > 0) {
                            "${selectedPoint.shortLabel} · $selectedPct% of ${BillingMonthUtil.formatCurrency(selectedPoint.expected, currencySymbol)}"
                        } else {
                            selectedPoint.shortLabel
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            if (hasData && hasExpectedSeries) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 3.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(strokeColor)
                        )
                        Text(
                            text = "Collected",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 2.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(expectedStrokeColor)
                        )
                        Text(
                            text = "Expected",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!hasData) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Generate monthly bills to see your collection curve",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                ) {
                    val horizontalPad = 14.dp.toPx()
                    val topPad = 12.dp.toPx()
                    val bottomPad = 10.dp.toPx()
                    val usableWidth = (size.width - horizontalPad * 2).coerceAtLeast(1f)
                    val usableHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = topPad + usableHeight * frac
                        drawLine(
                            color = guideColor,
                            start = Offset(horizontalPad, y),
                            end = Offset(size.width - horizontalPad, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (frac == 1f) null else dashEffect
                        )
                    }

                    val count = points.size
                    if (count < 2) return@Canvas
                    val stepX = usableWidth / (count - 1)
                    val collectedCoords = points.mapIndexed { idx, pt ->
                        val x = horizontalPad + idx * stepX
                        val norm = (pt.collected.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                        Offset(x, topPad + usableHeight * (1f - norm))
                    }
                    val expectedCoords = points.mapIndexed { idx, pt ->
                        val x = horizontalPad + idx * stepX
                        val norm = (pt.expected.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                        Offset(x, topPad + usableHeight * (1f - norm))
                    }

                    fun buildSmoothPath(coords: List<Offset>): Path = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.lastIndex) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }

                    val expectedPath = buildSmoothPath(expectedCoords)
                    val linePath = buildSmoothPath(collectedCoords)
                    val areaPath = Path().apply {
                        addPath(linePath)
                        lineTo(collectedCoords.last().x, topPad + usableHeight)
                        lineTo(collectedCoords.first().x, topPad + usableHeight)
                        close()
                    }

                    clipRect(right = size.width * drawProgress) {
                        if (hasExpectedSeries) {
                            drawPath(
                                path = expectedPath,
                                color = expectedStrokeColor,
                                style = Stroke(
                                    width = 1.8.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                    pathEffect = dashEffect
                                )
                            )
                        }
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(fillTopColor, fillBottomColor),
                                startY = topPad,
                                endY = topPad + usableHeight
                            )
                        )
                        drawPath(
                            path = linePath,
                            color = strokeColor,
                            style = Stroke(
                                width = 2.6.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Highlight active point
                    val activeKey = selectedPoint?.monthKey
                    collectedCoords.forEachIndexed { idx, pt ->
                        val isSel = points[idx].monthKey == activeKey
                        if (isSel && drawProgress >= (idx.toFloat() / collectedCoords.lastIndex.coerceAtLeast(1))) {
                            drawLine(
                                color = EditorialHoney.copy(alpha = 0.5f),
                                start = Offset(pt.x, topPad),
                                end = Offset(pt.x, topPad + usableHeight),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = dashEffect
                            )
                            drawCircle(color = dotOuterColor, radius = 7.dp.toPx(), center = pt)
                            drawCircle(color = dotInnerColor, radius = 3.2.dp.toPx(), center = pt)
                        } else if (drawProgress > 0.85f) {
                            drawCircle(
                                color = strokeColor.copy(alpha = 0.45f),
                                radius = 2.8.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                }

                // Tappable month selector row (>= 48dp touch targets)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val activeKey = selectedPoint?.monthKey
                    points.forEach { pt ->
                        val isSel = pt.monthKey == activeKey
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Tab) { inspectedMonthKey = pt.monthKey }
                                .testTag("chart_month_${pt.monthKey}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = if (isSel) {
                                    if (isDark) EditorialHoneyTrayDark else EditorialHoneySoft
                                } else Color.Transparent,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = pt.shortLabel,
                                    fontFamily = DmMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSel) {
                                        if (isDark) EditorialHoney else EditorialHoneyDeep
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact Bento KPI tile designed for 2-column summary rows across Owner and Resident dashboards.
 * Supports high-contrast Obsidian ink style or crisp light tonal style with optional progress bar.
 */
@Composable
fun BentoMiniMetricTile(
    eyebrow: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    darkStyle: Boolean = false,
    progressFraction: Float? = null,
    accentColor: Color = EditorialHoney,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    val isDark = LocalNestPgDarkTheme.current
    val animatedProgress by animateFloatAsState(
        targetValue = (progressFraction ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(480),
        label = "bento_tile_progress"
    )
    val bgColor = when {
        darkStyle && isDark -> EditorialInkMuted
        darkStyle -> EditorialInk
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val borderColor = when {
        darkStyle && isDark -> EditorialHoneyBorder.copy(alpha = 0.4f)
        darkStyle -> EditorialInk
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val eyebrowColor = if (darkStyle) EditorialDarkMutedLabel else MaterialTheme.colorScheme.onSurfaceVariant
    val valueColor = if (darkStyle) accentColor else MaterialTheme.colorScheme.onSurface
    val captionColor = if (darkStyle) EditorialDarkCaption else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(20.dp))
            .let { m -> if (onClick != null) m.clickable(onClick = onClick, role = Role.Button) else m }
            .semantics(mergeDescendants = true) {
                contentDescription = "$eyebrow: $value, $caption"
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = eyebrow.uppercase(),
                    fontFamily = DmMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = eyebrowColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (icon != null) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (darkStyle) accentColor else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = value,
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (progressFraction != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (darkStyle) Color.White.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(accentColor)
                    )
                }
            }
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = captionColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * High-contrast dark ink highlight tile for ratio metrics.
 */
@Composable
fun EditorialDarkHighlightTile(
    title: String,
    leftPercent: Int,
    leftLabel: String,
    rightPercent: Int,
    rightLabel: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalNestPgDarkTheme.current
    val fillFrac by animateFloatAsState(
        targetValue = (leftPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "dark_tile_bar"
    )
    Surface(
        color = if (isDark) EditorialInkMuted else EditorialInk,
        contentColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, if (isDark) EditorialHoneyBorder.copy(alpha = 0.4f) else EditorialInk),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(20.dp))
            .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m }
            .semantics(mergeDescendants = true) {
                contentDescription = "$title: $leftPercent% $leftLabel, $rightPercent% $rightLabel"
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = EditorialDarkMutedLabel
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fillFrac)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(EditorialHoney)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "$leftPercent%",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = EditorialHoney
                    )
                    Text(
                        text = leftLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = EditorialDarkCaption
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$rightPercent%",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color.White
                    )
                    Text(
                        text = rightLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = EditorialDarkCaption
                    )
                }
            }
        }
    }
}
