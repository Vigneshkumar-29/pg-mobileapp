package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.data.model.DashboardSummary
import com.example.data.model.PgProfileEntity
import com.example.ui.components.BentoMiniMetricTile
import com.example.ui.components.CollectionTrendPoint
import com.example.ui.components.CollectionTrendSparklineCard
import com.example.ui.screens.OverviewScreen
import com.example.ui.theme.NestPgTheme
import com.example.ui.viewmodel.PgUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class UiDesignSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bentoMiniMetricTile_enforcesTouchTargetAndFiresClick() {
        var darkClicked = false
        var lightClicked = false

        composeRule.setContent {
            NestPgTheme {
                Column(modifier = Modifier.padding(16.dp)) {
                    BentoMiniMetricTile(
                        eyebrow = "Occupancy",
                        value = "83%",
                        caption = "10/12 beds filled",
                        darkStyle = true,
                        progressFraction = 0.83f,
                        icon = Icons.Filled.HomeWork,
                        onClick = { darkClicked = true },
                        modifier = Modifier.testTag("test_bento_dark")
                    )
                    BentoMiniMetricTile(
                        eyebrow = "Action Queue",
                        value = "3",
                        caption = "1 overdue · 2 UTR",
                        darkStyle = false,
                        onClick = { lightClicked = true },
                        modifier = Modifier.testTag("test_bento_light")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("test_bento_dark")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.onNodeWithTag("test_bento_light")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(darkClicked)
        assertTrue(lightClicked)
    }

    @Test
    fun collectionTrendChart_showsLegendAndUpdatesReadoutOnMonthTap() {
        val points = listOf(
            CollectionTrendPoint("2026-07", "Jul", collected = 40000, expected = 50000, isSelected = false),
            CollectionTrendPoint("2026-08", "Aug", collected = 45000, expected = 50000, isSelected = false),
            CollectionTrendPoint("2026-09", "Sep", collected = 50000, expected = 50000, isSelected = true)
        )

        composeRule.setContent {
            NestPgTheme {
                CollectionTrendSparklineCard(
                    points = points,
                    currencySymbol = "₹",
                    title = "Collection Trend",
                    subtitle = "Last 3 months"
                )
            }
        }

        composeRule.onNodeWithText("Collected").assertIsDisplayed()
        composeRule.onNodeWithText("Expected").assertIsDisplayed()

        // Initial selected point is Sep (100% of 50,000)
        composeRule.onNodeWithTag("chart_selected_readout")
            .assertTextContains("Sep", substring = true)

        // Tap Jul month tab (must have >= 48dp touch height)
        composeRule.onNodeWithTag("chart_month_2026-07")
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.onNodeWithTag("chart_selected_readout")
            .assertTextContains("Jul · 80%", substring = true)
    }

    @Test
    fun overviewScreen_displaysBentoSummaryAndOpensRoomsFromOccupancyTile() {
        var roomsOpened = false
        val state = PgUiState(
            isLoaded = true,
            profile = PgProfileEntity(
                propertyName = "NestPG Residence",
                managerName = "Vignesh"
            ),
            summary = DashboardSummary(
                totalRooms = 6,
                totalBeds = 12,
                occupiedBeds = 9,
                vacantBeds = 3,
                activeTenants = 9,
                expectedRent = 90000,
                collectedRent = 60000,
                pendingRent = 30000,
                pendingRentCount = 3
            ),
            selectedBillingMonth = "2026-12"
        )

        composeRule.setContent {
            NestPgTheme {
                OverviewScreen(
                    uiState = state,
                    onOpenSettings = {},
                    onSignOut = {},
                    onAddRoom = {},
                    onCheckInTenant = {},
                    onGenerateRent = {},
                    onLogIssue = {},
                    onLoadSampleData = {},
                    onOpenRoomsTab = { roomsOpened = true },
                    onOpenRentTab = {},
                    onOpenIssuesTab = {},
                    onCollectRent = {},
                    onApprovePayment = {},
                    onRejectPayment = {},
                    onReviewMoveOutNotice = {},
                    onAdvanceIssue = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("overview_rent_card").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_occupancy_card")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithTag("overview_action_queue_card")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("overview_collection_trend_card").assertIsDisplayed()

        assertTrue(roomsOpened)
    }
}
