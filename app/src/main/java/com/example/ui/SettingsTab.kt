package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.api.getDebugAppCheckSecret
import com.example.data.Trip
import com.example.ui.theme.VoyageSuccess
import com.example.ui.theme.VoyageSuccessContainer
import com.example.util.CurrencyConverter
import com.example.util.TravelDateUtils

@Composable
fun SettingsTabContent(
    viewModel: TravelViewModel,
    modifier: Modifier = Modifier
) {
    val homeCountry by viewModel.homeCountry.collectAsState()
    val homeCity by viewModel.homeCity.collectAsState()
    val homeCurrency by viewModel.homeCurrency.collectAsState()
    val selectedModel by viewModel.selectedModel.collectAsState()

    val activeTrips by viewModel.activeTrips.collectAsState()
    val archivedTrips by viewModel.archivedTrips.collectAsState()
    val activeTripId by viewModel.activeTripId.collectAsState()

    var countryInput by remember(homeCountry) { mutableStateOf(homeCountry) }
    var cityInput by remember(homeCity) { mutableStateOf(homeCity) }
    var currencyInput by remember(homeCurrency) { mutableStateOf(homeCurrency) }

    var showCreateTripDialog by remember { mutableStateOf(false) }
    var tripToEdit by remember { mutableStateOf<Trip?>(null) }
    var tripToArchive by remember { mutableStateOf<Trip?>(null) }
    var tripToDelete by remember { mutableStateOf<Trip?>(null) }
    var tripForClaimSummary by remember { mutableStateOf<Trip?>(null) }
    var archivedTripToInspect by remember { mutableStateOf<Trip?>(null) }

    val expenseItems by viewModel.expenseItems.collectAsState()

    val context = LocalContext.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // --- AI Engine Status Card ---
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(VoyageSuccessContainer, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "Firebase AI Logic Active",
                            tint = VoyageSuccess,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gemini AI Engine Active",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Active model: ${selectedModel.displayName} • ${selectedModel.subtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (BuildConfig.DEBUG) {
            item {
                val clipboardManager = LocalClipboardManager.current
                val debugSecret = remember { getDebugAppCheckSecret(context) }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Device App Check Debug Token",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "If you install this debug APK directly on a physical phone, copy this token into Firebase Console → App Check → Apps → Manage debug tokens.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    RoundedCornerShape(12.dp)
                                )
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = debugSecret ?: "Not generated yet",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = {
                                    if (!debugSecret.isNullOrBlank()) {
                                        clipboardManager.setText(AnnotatedString(debugSecret))
                                        Toast.makeText(context, "Debug token copied", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                enabled = !debugSecret.isNullOrBlank(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("copy_debug_token_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy Debug Token",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // --- Localization Settings Card ---
        item {
            Text(
                text = "Localization Settings",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Set your home currency to automatically convert foreign receipts and travel expenses.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = countryInput,
                        onValueChange = { countryInput = it },
                        label = { Text("Home Country") },
                        placeholder = { Text("e.g. United States, Germany") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_home_country"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = cityInput,
                        onValueChange = { cityInput = it },
                        label = { Text("Home City") },
                        placeholder = { Text("e.g. New York, Berlin") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_home_city"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = currencyInput,
                        onValueChange = { currencyInput = it },
                        label = { Text("Home Currency Code") },
                        placeholder = { Text("e.g. USD, EUR, JPY, GBP") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_home_currency"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Column {
                        Text(
                            text = "POPULAR CURRENCIES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val popular = CurrencyConverter.popularCurrencies
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(popular) { curr ->
                                val isSelected = currencyInput.uppercase() == curr
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                        )
                                        .clickable { currencyInput = curr }
                                        .border(
                                            1.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = curr,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val finalCountry = countryInput.trim()
                            val finalCity = cityInput.trim()
                            val finalCurrency = currencyInput.trim().uppercase()
                            viewModel.updateHomeSettings(finalCountry, finalCity, finalCurrency)
                            Toast.makeText(context, "Localization settings saved!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_settings_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Localization Settings", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // --- Trip Management Section ---
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Active Trips & Destinations",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                FilledTonalButton(
                    onClick = { showCreateTripDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("create_trip_btn")
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Trip", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (activeTrips.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Luggage,
                            contentDescription = "No active trips",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = if (archivedTrips.isEmpty()) "No Trips Configured Yet" else "No Active Trips",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (archivedTrips.isEmpty()) {
                                "Create a named trip to organize itineraries, boarding passes, and receipts."
                            } else {
                                "Create a new trip or inspect/restore one of your archived trips below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { showCreateTripDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Create Trip", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        } else {
            items(activeTrips, key = { it.id }) { trip ->
                val isActive = trip.id == activeTripId
                val isBusiness = trip.tripType.equals("Business", ignoreCase = true)
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { viewModel.selectTrip(trip.id) }
                        .border(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .testTag("trip_card_${trip.id}")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isActive) Icons.Rounded.Check else if (isBusiness) Icons.Rounded.BusinessCenter else Icons.Rounded.Luggage,
                                    contentDescription = if (isActive) "Active Trip" else "Trip",
                                    tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = trip.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                if (isBusiness) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                RoundedCornerShape(6.dp)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (isBusiness) "BUSINESS" else "PERSONAL",
                                            fontSize = 9.sp,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isBusiness) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isBusiness && trip.isCompleted) {
                                        Box(
                                            modifier = Modifier
                                                .background(VoyageSuccessContainer, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "COMPLETED",
                                                fontSize = 9.sp,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VoyageSuccess
                                            )
                                        }
                                    }
                                }
                                if (trip.description.isNotEmpty()) {
                                    Text(
                                        text = trip.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isBusiness && trip.companyCode.isNotBlank()) {
                                    Text(
                                        text = "Company Code: ${trip.companyCode}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isActive) {
                                    Text(
                                        text = "ACTIVE TRIP",
                                        fontSize = 9.sp,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { tripToArchive = trip },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("archive_trip_${trip.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Archive,
                                    contentDescription = "Archive Trip",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { tripToEdit = trip },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("edit_trip_${trip.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit Trip",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { tripToDelete = trip },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("delete_trip_${trip.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete Trip",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (isBusiness && trip.isCompleted && isActive) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FilledTonalButton(
                                onClick = { tripForClaimSummary = trip },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 42.dp)
                                    .testTag("settings_claim_summary_btn_${trip.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Summarize,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("View Expense & Claim Summary", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // --- Archived Trips Section ---
        if (archivedTrips.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Archived Trips (${archivedTrips.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Tap to view details",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(archivedTrips, key = { "archived_${it.id}" }) { archivedTrip ->
                val isBusiness = archivedTrip.tripType.equals("Business", ignoreCase = true)
                val archivedDate = TravelDateUtils.formatEpochShort(archivedTrip.archivedAt)
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { archivedTripToInspect = archivedTrip }
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        .testTag("archived_trip_card_${archivedTrip.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(MaterialTheme.colorScheme.surface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Inventory2,
                                contentDescription = "Archived Trip",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = archivedTrip.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Box(
                                    modifier = Modifier
                                        .background(
                                            if (isBusiness) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isBusiness) "BUSINESS" else "PERSONAL",
                                        fontSize = 9.sp,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isBusiness) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (archivedTrip.description.isNotBlank()) {
                                Text(
                                    text = archivedTrip.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = buildString {
                                    if (archivedDate.isNotBlank()) append("Archived $archivedDate") else append("Archived")
                                    if (isBusiness && archivedTrip.companyCode.isNotBlank()) {
                                        append(" • Code: ${archivedTrip.companyCode}")
                                    }
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = {
                                viewModel.unarchiveTrip(archivedTrip.id)
                                Toast.makeText(context, "\"${archivedTrip.name}\" restored", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("quick_unarchive_trip_${archivedTrip.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Unarchive,
                                contentDescription = "Restore Trip",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateTripDialog) {
        TripFormDialog(
            initialTrip = null,
            onDismiss = { showCreateTripDialog = false },
            onConfirm = { name, desc, tripType, companyCode, _ ->
                viewModel.createTrip(
                    name = name,
                    description = desc,
                    tripType = tripType,
                    companyCode = companyCode
                )
                showCreateTripDialog = false
            }
        )
    }

    tripToEdit?.let { editing ->
        TripFormDialog(
            initialTrip = editing,
            onDismiss = { tripToEdit = null },
            onArchiveTrip = {
                tripToEdit = null
                tripToArchive = editing
            },
            onConfirm = { name, desc, tripType, companyCode, isCompleted ->
                viewModel.updateTrip(
                    editing.copy(
                        name = name,
                        description = desc,
                        tripType = tripType,
                        companyCode = companyCode,
                        isCompleted = isCompleted
                    )
                )
                tripToEdit = null
                Toast.makeText(context, "Trip updated", Toast.LENGTH_SHORT).show()
            }
        )
    }

    tripToArchive?.let { archiving ->
        ArchiveTripConfirmDialog(
            trip = archiving,
            onConfirm = {
                viewModel.archiveTrip(archiving.id)
                tripToArchive = null
                Toast.makeText(context, "\"${archiving.name}\" archived", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { tripToArchive = null }
        )
    }

    archivedTripToInspect?.let { archived ->
        ArchivedTripDetailDialog(
            trip = archived,
            viewModel = viewModel,
            onUnarchive = {
                viewModel.unarchiveTrip(archived.id)
                archivedTripToInspect = null
                Toast.makeText(context, "\"${archived.name}\" restored to Active Trips", Toast.LENGTH_SHORT).show()
            },
            onDeletePermanently = {
                archivedTripToInspect = null
                tripToDelete = archived
            },
            onDismiss = { archivedTripToInspect = null }
        )
    }

    tripForClaimSummary?.let { summaryTrip ->
        BusinessClaimSummaryDialog(
            trip = summaryTrip,
            expenses = expenseItems,
            homeCurrency = homeCurrency,
            convertToHome = { amt, curr -> viewModel.convertToHomeCurrency(amt, curr) },
            onAttachReceipt = { _ ->
                tripForClaimSummary = null
                Toast.makeText(context, "Open the Expenses tab to attach a missing receipt.", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { tripForClaimSummary = null }
        )
    }

    tripToDelete?.let { trip ->
        Dialog(onDismissRequest = { tripToDelete = null }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Delete Trip?",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error
                    )

                    Text(
                        text = "Delete \"${trip.name}\"? This permanently removes all itineraries, boarding passes, and receipts associated with this trip.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { tripToDelete = null },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Cancel", style = MaterialTheme.typography.labelLarge)
                        }

                        Button(
                            onClick = {
                                viewModel.deleteTrip(trip.id)
                                tripToDelete = null
                                Toast.makeText(context, "Trip deleted", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dialog_confirm_delete_trip_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Delete All", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
