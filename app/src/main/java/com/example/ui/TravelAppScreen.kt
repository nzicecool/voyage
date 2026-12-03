package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ExpenseItem
import com.example.data.TravelItem
import com.example.data.Trip
import com.example.ui.theme.VoyageNavy
import com.example.ui.theme.VoyageNavyMid

enum class ActiveTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    Timeline("Timeline", Icons.Rounded.CalendarMonth, "tab_timeline"),
    Expenses("Expenses", Icons.Rounded.ReceiptLong, "tab_expenses"),
    Scanner("AI Scanner", Icons.Rounded.DocumentScanner, "tab_scanner"),
    Settings("Settings", Icons.Rounded.Settings, "tab_settings")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TravelAppScreen(
    viewModel: TravelViewModel,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(ActiveTab.Timeline) }

    val travelList by viewModel.travelItems.collectAsState()
    val expenseList by viewModel.expenseItems.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    val scanResult by viewModel.scanResult.collectAsState()
    val activeTrips by viewModel.activeTrips.collectAsState()
    val archivedTrips by viewModel.archivedTrips.collectAsState()
    val activeTripId by viewModel.activeTripId.collectAsState()

    val pendingExpenseForReceipt by viewModel.pendingExpenseForReceipt.collectAsState()
    val homeCurrency by viewModel.homeCurrency.collectAsState()
    val expenseReceiptScanState by viewModel.expenseReceiptScanState.collectAsState()

    var showAddTravelDialog by remember { mutableStateOf(false) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var showEditActiveTripDialog by remember { mutableStateOf(false) }
    var showClaimSummaryDialog by remember { mutableStateOf(false) }
    var tripToArchive by remember { mutableStateOf<Trip?>(null) }
    var selectedTravelItem by remember { mutableStateOf<TravelItem?>(null) }
    var selectedExpenseItem by remember { mutableStateOf<ExpenseItem?>(null) }

    val activeTrip = activeTrips.find { it.id == activeTripId }
    val isActiveTripBusiness = activeTrip?.tripType?.equals("Business", ignoreCase = true) == true

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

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
                                val tripMeta = when {
                                    activeTrip == null -> "NO ACTIVE TRIP"
                                    isActiveTripBusiness && activeTrip.companyCode.isNotBlank() ->
                                        "${activeTrip.name.uppercase()} • BUSINESS (${activeTrip.companyCode})"
                                    isActiveTripBusiness ->
                                        "${activeTrip.name.uppercase()} • BUSINESS"
                                    else -> activeTrip.name.uppercase()
                                }
                                Text(
                                    text = tripMeta,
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
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                                .clickable { activeTab = ActiveTab.Settings }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Luggage,
                                    contentDescription = "Manage Trips",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (activeTrip != null) "Switch Trip" else "New Trip",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        ActiveTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (activeTripId != -1) {
                    if (activeTab == ActiveTab.Timeline) {
                        FloatingActionButton(
                            onClick = { showAddTravelDialog = true },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("add_travel_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add Travel Plan",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    } else if (activeTab == ActiveTab.Expenses) {
                        FloatingActionButton(
                            onClick = {
                                viewModel.clearExpenseReceiptScanState()
                                showAddExpenseDialog = true
                            },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("add_expense_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add Expense",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        ActiveTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    ) {
                        if (activeTripId == -1 && activeTab != ActiveTab.Settings) {
                            StartJourneyEmptyCard(
                                archivedCount = archivedTrips.size,
                                onNavigateToSettings = { activeTab = ActiveTab.Settings }
                            )
                        } else {
                            when (activeTab) {
                                ActiveTab.Timeline -> TimelineTabContent(
                                    travelItems = travelList,
                                    onItemClick = { selectedTravelItem = it },
                                    onDeleteClick = { viewModel.deleteTravelItem(it.id) },
                                    onToggleCompleted = { item, completed ->
                                        viewModel.updateTravelItemStatus(item.id, completed)
                                    }
                                )
                                ActiveTab.Expenses -> ExpensesTabContent(
                                    expenseItems = expenseList,
                                    activeTrip = activeTrip,
                                    viewModel = viewModel,
                                    onItemClick = { selectedExpenseItem = it },
                                    onDeleteClick = { viewModel.deleteExpense(it.id) },
                                    onEditTrip = { showEditActiveTripDialog = true },
                                    onCompleteTripAndSummarize = {
                                        activeTrip?.let {
                                            viewModel.setTripCompleted(it, true)
                                            showClaimSummaryDialog = true
                                        }
                                    },
                                    onReopenTrip = {
                                        activeTrip?.let { viewModel.setTripCompleted(it, false) }
                                    },
                                    onOpenClaimSummary = { showClaimSummaryDialog = true },
                                    onArchiveTrip = {
                                        activeTrip?.let { tripToArchive = it }
                                    }
                                )
                                ActiveTab.Scanner -> ScannerTabContent(
                                    viewModel = viewModel,
                                    isProcessing = isProcessing,
                                    scanResult = scanResult,
                                    onDismissResult = { viewModel.clearScanResult() }
                                )
                                ActiveTab.Settings -> SettingsTabContent(
                                    viewModel = viewModel
                                )
                            }
                        }
                    }
                }
            }
        }

        selectedTravelItem?.let { item ->
            TravelDetailDialog(
                item = item,
                onDismiss = { selectedTravelItem = null },
                onChangeType = { newType ->
                    viewModel.updateTravelItemType(item.id, newType)
                    selectedTravelItem = item.copy(type = newType)
                },
                onToggleCompleted = { completed ->
                    viewModel.updateTravelItemStatus(item.id, completed)
                    selectedTravelItem = item.copy(status = if (completed) "Completed" else "Upcoming")
                },
                onUpdateDocument = { attachment ->
                    val path = attachment?.path.orEmpty()
                    val mime = attachment?.mimeType.orEmpty()
                    val name = attachment?.name.orEmpty()
                    viewModel.updateTravelItemDocument(item.id, path, mime, name)
                    selectedTravelItem = item.copy(
                        documentPath = path,
                        documentMimeType = mime,
                        documentName = name
                    )
                }
            )
        }

        selectedExpenseItem?.let { item ->
            ExpenseDetailDialog(
                item = item,
                isBusinessTrip = isActiveTripBusiness,
                homeCurrency = homeCurrency,
                convertToHome = { amt, curr -> viewModel.convertToHomeCurrency(amt, curr) },
                onDismiss = { selectedExpenseItem = null },
                onUpdateReceipt = { attachment ->
                    viewModel.updateExpenseReceipt(
                        id = item.id,
                        receiptPath = attachment.path,
                        receiptMimeType = attachment.mimeType,
                        receiptName = attachment.name
                    )
                    selectedExpenseItem = item.copy(
                        receiptPath = attachment.path,
                        receiptMimeType = attachment.mimeType,
                        receiptName = attachment.name
                    )
                }
            )
        }

        if (showAddTravelDialog) {
            AddTravelDialog(
                onDismiss = { showAddTravelDialog = false },
                onConfirm = { newItem ->
                    viewModel.addTravelItem(newItem)
                    showAddTravelDialog = false
                }
            )
        }

        if (showAddExpenseDialog) {
            AddExpenseDialog(
                isBusinessTrip = isActiveTripBusiness,
                homeCurrency = homeCurrency,
                convertToHome = { amt, curr -> viewModel.convertToHomeCurrency(amt, curr) },
                canConvertToHome = { curr -> viewModel.canConvertToHomeCurrency(curr) },
                receiptScanState = expenseReceiptScanState,
                onScanReceipt = { attachment -> viewModel.scanExpenseReceiptAttachment(attachment) },
                onClearReceiptScan = { viewModel.clearExpenseReceiptScanState() },
                onDismiss = {
                    viewModel.clearExpenseReceiptScanState()
                    showAddExpenseDialog = false
                },
                onConfirm = { newItem ->
                    viewModel.addExpense(newItem)
                    viewModel.clearExpenseReceiptScanState()
                    showAddExpenseDialog = false
                }
            )
        }

        if (showEditActiveTripDialog && activeTrip != null) {
            TripFormDialog(
                initialTrip = activeTrip,
                onDismiss = { showEditActiveTripDialog = false },
                onArchiveTrip = {
                    showEditActiveTripDialog = false
                    tripToArchive = activeTrip
                },
                onConfirm = { name, desc, tripType, companyCode, isCompleted ->
                    viewModel.updateTrip(
                        activeTrip.copy(
                            name = name,
                            description = desc,
                            tripType = tripType,
                            companyCode = companyCode,
                            isCompleted = isCompleted
                        )
                    )
                    showEditActiveTripDialog = false
                }
            )
        }

        tripToArchive?.let { archiving ->
            ArchiveTripConfirmDialog(
                trip = archiving,
                onConfirm = {
                    viewModel.archiveTrip(archiving.id)
                    tripToArchive = null
                },
                onDismiss = { tripToArchive = null }
            )
        }

        if (showClaimSummaryDialog && activeTrip != null) {
            BusinessClaimSummaryDialog(
                trip = activeTrip,
                expenses = expenseList,
                homeCurrency = homeCurrency,
                convertToHome = { amt, curr -> viewModel.convertToHomeCurrency(amt, curr) },
                onAttachReceipt = { item ->
                    showClaimSummaryDialog = false
                    selectedExpenseItem = item
                },
                onDismiss = { showClaimSummaryDialog = false }
            )
        }

        pendingExpenseForReceipt?.let { pending ->
            PendingReceiptRequiredDialog(
                pending = pending,
                homeCurrency = homeCurrency,
                convertToHome = { amt, curr -> viewModel.convertToHomeCurrency(amt, curr) },
                onAttachAndSave = { attachment ->
                    viewModel.confirmPendingExpenseWithReceipt(
                        receiptPath = attachment.path,
                        receiptMimeType = attachment.mimeType,
                        receiptName = attachment.name
                    )
                },
                onSaveAsPersonal = {
                    viewModel.confirmPendingExpenseAsPersonal()
                },
                onDismiss = {
                    viewModel.dismissPendingExpense()
                }
            )
        }
    }
}

@Composable
private fun StartJourneyEmptyCard(
    archivedCount: Int = 0,
    onNavigateToSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(28.dp))
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_voyage_hero),
                        contentDescription = "Voyage Illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        VoyageNavy.copy(alpha = 0.25f),
                                        VoyageNavyMid.copy(alpha = 0.78f)
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Text(
                            text = "Start Your Journey",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (archivedCount > 0) {
                            "Create a new active trip or browse your archived trip records in Settings."
                        } else {
                            "Create your first named trip to begin scanning boarding passes, hotel confirmations, and receipts with Gemini AI."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onNavigateToSettings,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Luggage,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (archivedCount > 0) "Create New Trip" else "Create Your First Trip",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    if (archivedCount > 0) {
                        OutlinedButton(
                            onClick = onNavigateToSettings,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("browse_archived_trips_btn")
                        ) {
                            Icon(
                                Icons.Rounded.Inventory2,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Browse Archived Trips ($archivedCount)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
