package com.example

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.ExpenseItem
import com.example.data.TravelItem
import com.example.data.Trip
import com.example.ui.ActiveTab
import com.example.ui.BusinessClaimSummaryDialog
import com.example.ui.ExpensesTabContent
import com.example.ui.ScannerTabContent
import com.example.ui.TimelineTabContent
import com.example.ui.TravelViewModel
import com.example.ui.theme.VoyageTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class VoyageScreenshotsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var screenshotDir: File

    private val sampleTrip = Trip(
        id = 1,
        name = "Tokyo Client Summit",
        description = "Q3 Product Partner Meetings • Tokyo & Kyoto",
        tripType = "Business",
        companyCode = "CC-4092",
        isCompleted = true
    )

    private val sampleTravelItems = listOf(
        TravelItem(
            id = 1,
            tripId = 1,
            type = "flight",
            title = "ANA Flight NH11 (JFK → NRT)",
            dateTimeStr = "Jun 28, 2026, 11:30 AM -> Jun 29, 2026, 3:00 PM",
            startDateTime = "Jun 28, 2026, 11:30 AM",
            endDateTime = "Jun 29, 2026, 3:00 PM",
            timestamp = 1782646200000L,
            location = "Tokyo Narita Terminal 1",
            details = "Booking AX93L2 • Seat 22K (Window)",
            status = "Upcoming",
            documentPath = "/data/local/boarding_pass.pdf",
            documentName = "NH11_BoardingPass.pdf"
        ),
        TravelItem(
            id = 2,
            tripId = 1,
            type = "hotel",
            title = "Park Hyatt Tokyo (Shinjuku)",
            dateTimeStr = "Jun 29, 2026, 3:00 PM -> Jul 04, 2026, 11:00 AM",
            startDateTime = "Jun 29, 2026, 3:00 PM",
            endDateTime = "Jul 04, 2026, 11:00 AM",
            timestamp = 1782745200000L,
            location = "3-7-1-2 Nishi-Shinjuku, Tokyo",
            details = "Deluxe King • Ref PH-88241 • Breakfast Included",
            status = "Upcoming",
            documentPath = "/data/local/hotel.pdf",
            documentName = "ParkHyatt_Booking.pdf"
        ),
        TravelItem(
            id = 3,
            tripId = 1,
            type = "train",
            title = "Nozomi 27 Shinkansen (Tokyo → Kyoto)",
            dateTimeStr = "Jul 01, 2026, 10:00 AM -> Jul 01, 2026, 12:15 PM",
            startDateTime = "Jul 01, 2026, 10:00 AM",
            endDateTime = "Jul 01, 2026, 12:15 PM",
            timestamp = 1782896400000L,
            location = "Tokyo Station Track 16",
            details = "Ref JR-849201 • Car 7 Seat 12E",
            status = "Upcoming"
        ),
        TravelItem(
            id = 4,
            tripId = 1,
            type = "taxi",
            title = "MK Airport Private Transfer",
            dateTimeStr = "Jun 29, 2026, 4:00 PM",
            startDateTime = "Jun 29, 2026, 4:00 PM",
            timestamp = 1782748800000L,
            location = "Narita Airport → Shinjuku",
            details = "Ref MK-55190 • Sedan",
            status = "Upcoming"
        )
    )

    private val sampleExpenses = listOf(
        ExpenseItem(
            id = 1,
            tripId = 1,
            merchant = "Park Hyatt Tokyo",
            amount = 98400.0,
            currency = "JPY",
            isWorkRelated = true,
            dateTimeStr = "Jul 04, 2026",
            timestamp = 1783162800000L,
            itemsSummary = "5-night business hotel accommodation",
            rawText = "Park Hyatt Tokyo Invoice",
            receiptPath = "/data/local/hotel_receipt.pdf",
            receiptName = "ParkHyatt_Invoice.pdf"
        ),
        ExpenseItem(
            id = 2,
            tripId = 1,
            merchant = "JR Central Shinkansen",
            amount = 14170.0,
            currency = "JPY",
            isWorkRelated = true,
            dateTimeStr = "Jul 01, 2026",
            timestamp = 1782896400000L,
            itemsSummary = "Client site rail transit Tokyo to Kyoto",
            rawText = "JR Ticket Receipt",
            receiptPath = "/data/local/jr_receipt.jpg",
            receiptName = "JR_Receipt.jpg"
        ),
        ExpenseItem(
            id = 3,
            tripId = 1,
            merchant = "Ginza Kyubey Dining",
            amount = 18500.0,
            currency = "JPY",
            isWorkRelated = true,
            dateTimeStr = "Jun 30, 2026",
            timestamp = 1782820800000L,
            itemsSummary = "Client dinner meeting with partner team",
            rawText = "Dinner receipt",
            receiptPath = "/data/local/dinner.jpg",
            receiptName = "ClientDinner.jpg"
        ),
        ExpenseItem(
            id = 4,
            tripId = 1,
            merchant = "Shibuya Loft Souvenirs",
            amount = 4200.0,
            currency = "JPY",
            isWorkRelated = false,
            dateTimeStr = "Jul 02, 2026",
            timestamp = 1782993600000L,
            itemsSummary = "Personal travel gifts",
            rawText = "Personal purchase"
        )
    )

    @Before
    fun setup() {
        screenshotDir = File("../docs/screenshots").apply { mkdirs() }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun PreviewAppScaffold(
        activeTab: ActiveTab,
        showFab: Boolean = true,
        content: @Composable () -> Unit
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FlightTakeoff,
                                    contentDescription = "Voyage Logo",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Voyage",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "TOKYO CLIENT SUMMIT • BUSINESS (CC-4092)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Luggage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Switch Trip",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    ActiveTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = activeTab == tab,
                            onClick = {},
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                        )
                    }
                }
            },
            floatingActionButton = {
                if (showFab) {
                    FloatingActionButton(
                        onClick = {},
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add", modifier = Modifier.size(26.dp))
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                content()
            }
        }
    }

    @Test
    fun captureTimelineScreenshot() {
        composeTestRule.setContent {
            VoyageTheme(darkTheme = false) {
                PreviewAppScaffold(activeTab = ActiveTab.Timeline) {
                    TimelineTabContent(
                        travelItems = sampleTravelItems,
                        onItemClick = {},
                        onDeleteClick = {},
                        onToggleCompleted = { _, _ -> }
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(
            filePath = "${screenshotDir.path}/01_timeline_upcoming.png"
        )
    }

    @Test
    fun captureExpensesDashboardScreenshot() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TravelViewModel(app).apply { updateHomeCurrency("USD") }
        composeTestRule.setContent {
            VoyageTheme(darkTheme = false) {
                PreviewAppScaffold(activeTab = ActiveTab.Expenses) {
                    ExpensesTabContent(
                        expenseItems = sampleExpenses,
                        activeTrip = sampleTrip,
                        viewModel = vm,
                        onItemClick = {},
                        onDeleteClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(
            filePath = "${screenshotDir.path}/02_expenses_dashboard.png"
        )
    }

    @Test
    fun captureScannerScreenshot() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TravelViewModel(app)
        composeTestRule.setContent {
            VoyageTheme(darkTheme = false) {
                PreviewAppScaffold(activeTab = ActiveTab.Scanner, showFab = false) {
                    ScannerTabContent(
                        viewModel = vm,
                        isProcessing = false,
                        scanResult = null,
                        onDismissResult = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(
            filePath = "${screenshotDir.path}/03_ai_scanner.png"
        )
    }

    @Test
    fun captureBusinessClaimSummaryScreenshot() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TravelViewModel(app).apply { updateHomeCurrency("USD") }
        composeTestRule.setContent {
            VoyageTheme(darkTheme = false) {
                BusinessClaimSummaryDialog(
                    trip = sampleTrip,
                    expenses = sampleExpenses,
                    homeCurrency = "USD",
                    convertToHome = { amt, curr -> vm.convertToHomeCurrency(amt, curr) },
                    onAttachReceipt = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNode(isDialog()).captureRoboImage(
            filePath = "${screenshotDir.path}/04_claim_summary.png"
        )
    }
}
