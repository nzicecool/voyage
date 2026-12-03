package com.example.ui

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.TravelItem
import com.example.ui.theme.VoyageNavy
import com.example.ui.theme.VoyageNavyMid
import com.example.ui.theme.VoyageSuccess
import com.example.ui.theme.VoyageSuccessContainer
import java.util.*

internal fun effectiveTravelType(item: TravelItem): String {
    val cleaned = item.type.trim().lowercase(Locale.ROOT)
    when {
        cleaned == "flight" || cleaned == "flights" || cleaned.contains("flight") || cleaned.contains("boarding") || cleaned.contains("airline") -> return "flight"
        cleaned == "train" || cleaned == "trains" || cleaned.contains("train") || cleaned.contains("rail") -> return "train"
        cleaned == "bus" || cleaned == "buses" || cleaned.contains("bus") || cleaned.contains("coach") -> return "bus"
        cleaned == "taxi" || cleaned == "taxis" || cleaned.contains("taxi") || cleaned.contains("cab") || cleaned.contains("transfer") -> return "taxi"
        cleaned == "hotel" || cleaned == "hotels" || cleaned.contains("hotel") || cleaned.contains("lodging") -> return "hotel"
        cleaned == "plan" -> return "plan"
    }

    val combined = "${item.title}\n${item.details}\n${item.location}".lowercase(Locale.ROOT)
    val hasTaxiSignal = combined.contains("taxi") ||
        combined.contains("cab ") ||
        combined.contains("uber") ||
        combined.contains("lyft") ||
        combined.contains("grab") ||
        combined.contains("chauffeur") ||
        combined.contains("airport transfer") ||
        combined.contains("private transfer")

    val hasBusSignal = combined.contains("flixbus") ||
        combined.contains("greyhound") ||
        combined.contains("megabus") ||
        combined.contains("shuttle bus") ||
        combined.contains("express bus") ||
        combined.contains("coach service") ||
        Regex("""\bbus\b""").containsMatchIn(combined)

    val hasTrainSignal = combined.contains("shinkansen") ||
        combined.contains("eurostar") ||
        combined.contains("amtrak") ||
        combined.contains("tgv") ||
        combined.contains("railway") ||
        combined.contains("rail pass") ||
        combined.contains("train no") ||
        combined.contains("platform ") ||
        Regex("""\btrain\b""").containsMatchIn(combined)

    val hasHotelSignal = combined.contains("hotel") ||
        combined.contains("check-in") ||
        combined.contains("check-out") ||
        combined.contains("room type") ||
        combined.contains("resort") ||
        combined.contains("airbnb")

    val hasFlightSignal = combined.contains("flight") ||
        combined.contains("boarding pass") ||
        combined.contains("airlines") ||
        combined.contains("airways") ||
        combined.contains("pnr") ||
        combined.contains("terminal") ||
        combined.contains("airport") ||
        Regex("""\b[A-Z]{3}\s*(?:->|→|-|to)\s*[A-Z]{3}\b""").containsMatchIn("${item.title} ${item.location} ${item.details}")

    return when {
        hasTaxiSignal -> "taxi"
        hasBusSignal -> "bus"
        hasTrainSignal -> "train"
        hasFlightSignal -> "flight"
        hasHotelSignal -> "hotel"
        else -> cleaned.ifBlank { "itinerary" }
    }
}

internal fun travelTypeIcon(displayType: String) = when (displayType) {
    "flight" -> Icons.Rounded.FlightTakeoff
    "train" -> Icons.Rounded.Train
    "bus" -> Icons.Rounded.DirectionsBus
    "taxi" -> Icons.Rounded.LocalTaxi
    "hotel" -> Icons.Rounded.Hotel
    else -> Icons.Rounded.EventNote
}

@Composable
internal fun travelTypeColor(displayType: String): Color = when (displayType) {
    "flight", "train" -> MaterialTheme.colorScheme.primary
    "hotel", "bus" -> MaterialTheme.colorScheme.secondary
    else -> MaterialTheme.colorScheme.tertiary
}

@Composable
fun TimelineTabContent(
    travelItems: List<TravelItem>,
    onItemClick: (TravelItem) -> Unit,
    onDeleteClick: (TravelItem) -> Unit,
    onToggleCompleted: (TravelItem, Boolean) -> Unit = { _, _ -> }
) {
    var timelineSection by remember { mutableStateOf("Upcoming") }
    var selectedFilter by remember { mutableStateOf("All") }
    val filters = listOf("All", "Flights", "Trains", "Buses", "Taxis", "Hotels", "Plans")

    val upcomingAll = remember(travelItems) {
        travelItems.filter { !it.status.equals("Completed", ignoreCase = true) }
    }
    val historyAll = remember(travelItems) {
        travelItems.filter { it.status.equals("Completed", ignoreCase = true) }
            .sortedByDescending { it.timestamp }
    }
    val sectionItems = if (timelineSection == "History") historyAll else upcomingAll

    val filteredItems = remember(sectionItems, selectedFilter) {
        when (selectedFilter) {
            "Flights" -> sectionItems.filter { effectiveTravelType(it) == "flight" }
            "Trains" -> sectionItems.filter { effectiveTravelType(it) == "train" }
            "Buses" -> sectionItems.filter { effectiveTravelType(it) == "bus" }
            "Taxis" -> sectionItems.filter { effectiveTravelType(it) == "taxi" }
            "Hotels" -> sectionItems.filter { effectiveTravelType(it) == "hotel" }
            "Plans" -> sectionItems.filter {
                effectiveTravelType(it) !in setOf("flight", "train", "bus", "taxi", "hotel")
            }
            else -> sectionItems
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Dynamic Hero Card with bespoke scenic travel artwork (only shows Upcoming plans)
        if (travelItems.isNotEmpty()) {
            val firstUpcoming = upcomingAll.firstOrNull()

            if (firstUpcoming != null) {
                val nextStopType = effectiveTravelType(firstUpcoming)
                val nextStopLoc = firstUpcoming.location.ifBlank { "Upcoming Destination" }
                val nextStopDateBadge = when {
                    nextStopType == "hotel" && firstUpcoming.startDateTime.isNotBlank() ->
                        "CHECK-IN: ${firstUpcoming.startDateTime}"
                    firstUpcoming.startDateTime.isNotBlank() -> firstUpcoming.startDateTime
                    firstUpcoming.dateTimeStr.isNotBlank() -> firstUpcoming.dateTimeStr
                    else -> "SCHEDULED"
                }
                val nextStopTitle = firstUpcoming.title
                val nextStopDetails = when {
                    nextStopType == "hotel" && firstUpcoming.endDateTime.isNotBlank() ->
                        "Check-out: ${firstUpcoming.endDateTime}" +
                            if (firstUpcoming.details.isNotBlank()) " • ${firstUpcoming.details}" else ""
                    firstUpcoming.details.isNotBlank() -> firstUpcoming.details
                    else -> "Tap to inspect itinerary details"
                }
                val heroIcon = travelTypeIcon(nextStopType)

                Card(
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .clickable { onItemClick(firstUpcoming) }
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_voyage_hero),
                            contentDescription = "Travel Horizon Backdrop",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            VoyageNavy.copy(alpha = 0.72f),
                                            VoyageNavyMid.copy(alpha = 0.88f)
                                        )
                                    )
                                )
                        )

                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "NEXT UPCOMING STOP",
                                        color = Color.White.copy(alpha = 0.75f),
                                        style = MaterialTheme.typography.labelSmall,
                                        letterSpacing = 1.4.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = nextStopLoc,
                                        color = Color.White,
                                        style = MaterialTheme.typography.headlineMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .background(Color.White.copy(alpha = 0.16f), CircleShape)
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = nextStopDateBadge.uppercase(Locale.ROOT),
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = heroIcon,
                                        contentDescription = "Next Stop Icon",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = nextStopTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = nextStopDetails,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "View Details",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            } else if (historyAll.isNotEmpty() && timelineSection == "Upcoming") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = VoyageSuccessContainer.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .border(1.dp, VoyageSuccess.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                        .clickable { timelineSection = "History" }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(VoyageSuccess.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TaskAlt,
                                contentDescription = null,
                                tint = VoyageSuccess,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "All Scheduled Plans Completed",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${historyAll.size} completed travel/stay item(s) moved to History.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "History",
                            style = MaterialTheme.typography.labelLarge,
                            color = VoyageSuccess
                        )
                    }
                }
            }
        }

        // Upcoming vs History Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                "Upcoming" to upcomingAll.size,
                "History" to historyAll.size
            ).forEach { (section, count) ->
                val selected = timelineSection == section
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { timelineSection = section }
                        .testTag("timeline_tab_${section.lowercase(Locale.ROOT)}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (section == "Upcoming") Icons.Rounded.Schedule else Icons.Rounded.History,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$section ($count)",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Section Header + Count
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (timelineSection == "History") "Completed History" else "Upcoming Itinerary",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${filteredItems.size} items",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (sectionItems.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                items(filters) { filter ->
                    val isSelected = selectedFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                text = filter,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 38.dp)
                    )
                }
            }
        }

        if (filteredItems.isEmpty()) {
            val emptyTitle = when {
                timelineSection == "History" && historyAll.isEmpty() -> "No Completed Travels Yet"
                timelineSection == "History" -> "No Completed $selectedFilter"
                upcomingAll.isEmpty() && historyAll.isNotEmpty() -> "No Upcoming Plans Left"
                upcomingAll.isEmpty() -> "No Itineraries Found"
                else -> "No Upcoming $selectedFilter"
            }
            val emptySubtitle = when {
                timelineSection == "History" -> "Tick off completed flights, trains, buses, taxis, or checked-out hotels to move them here."
                upcomingAll.isEmpty() && historyAll.isNotEmpty() -> "All items are marked completed and stored in History."
                upcomingAll.isEmpty() -> "Scan tickets or paste booking confirmations in the AI Scanner tab, or tap + to add plans."
                else -> "Switch category filters above or add a new booking."
            }
            EmptyStatePlaceholder(
                title = emptyTitle,
                subtitle = emptySubtitle,
                icon = if (timelineSection == "History") Icons.Rounded.History else Icons.Rounded.FlightTakeoff
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredItems, key = { it.id }) { item ->
                    TimelineItemCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        onToggleCompleted = { completed -> onToggleCompleted(item, completed) },
                        onDelete = { onDeleteClick(item) }
                    )
                }
            }
        }
    }
}

@Composable
fun TimelineItemCard(
    item: TravelItem,
    onClick: () -> Unit,
    onToggleCompleted: (Boolean) -> Unit = {},
    onDelete: () -> Unit
) {
    val displayType = effectiveTravelType(item)
    val indicatorColor = travelTypeColor(displayType)
    val typeIcon = travelTypeIcon(displayType)
    val isCompleted = item.status.equals("Completed", ignoreCase = true)
    val isHotel = displayType == "hotel"

    val primaryDateLabel = when {
        isHotel && item.startDateTime.isNotBlank() -> "Check-in: ${item.startDateTime}"
        item.startDateTime.isNotBlank() -> item.startDateTime
        item.dateTimeStr.isNotBlank() -> item.dateTimeStr
        else -> ""
    }
    val secondaryDateLabel = when {
        isHotel && item.endDateTime.isNotBlank() -> "Check-out: ${item.endDateTime}"
        !isHotel && item.endDateTime.isNotBlank() -> "Arrival: ${item.endDateTime}"
        else -> ""
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isCompleted) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .border(
                1.dp,
                if (isCompleted) VoyageSuccess.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(18.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            if (isCompleted) VoyageSuccessContainer else indicatorColor.copy(alpha = 0.12f),
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Rounded.TaskAlt else typeIcon,
                        contentDescription = displayType,
                        tint = if (isCompleted) VoyageSuccess else indicatorColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (displayType == "plan") "PLAN" else displayType.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall,
                            color = indicatorColor
                        )
                        Box(
                            modifier = Modifier
                                .background(
                                    if (isCompleted) VoyageSuccessContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = when {
                                    isCompleted && isHotel -> "Checked Out"
                                    isCompleted -> "Completed"
                                    else -> "Upcoming"
                                },
                                fontSize = 9.sp,
                                color = if (isCompleted) VoyageSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (primaryDateLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Event,
                                contentDescription = "Schedule",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = primaryDateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (secondaryDateLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isHotel) Icons.Rounded.Logout else Icons.Rounded.EventAvailable,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = secondaryDateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (item.location.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "Location",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = item.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (item.details.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.details.replace("\n", " • "),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (item.documentPath.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = "Document saved",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = item.documentName.ifBlank { "Reference doc saved" },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_travel_item_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete Plan",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilledTonalButton(
                    onClick = { onToggleCompleted(!isCompleted) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("toggle_travel_completed_${item.id}")
                ) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Rounded.Undo else Icons.Rounded.CheckCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isCompleted -> "Move to Upcoming"
                            isHotel -> "Mark Checked Out"
                            else -> "Mark Completed"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
