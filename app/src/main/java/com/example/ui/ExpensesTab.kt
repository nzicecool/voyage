package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.ExpenseItem
import com.example.data.Trip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VoyageSuccess
import com.example.ui.theme.VoyageSuccessContainer
import com.example.util.CurrencyConverter
import java.util.Locale

@Composable
fun ExpensesTabContent(
    expenseItems: List<ExpenseItem>,
    activeTrip: Trip?,
    viewModel: TravelViewModel,
    onItemClick: (ExpenseItem) -> Unit,
    onDeleteClick: (ExpenseItem) -> Unit,
    onEditTrip: () -> Unit = {},
    onCompleteTripAndSummarize: () -> Unit = {},
    onReopenTrip: () -> Unit = {},
    onOpenClaimSummary: () -> Unit = {},
    onArchiveTrip: () -> Unit = {}
) {
    val homeCurrency by viewModel.homeCurrency.collectAsState()
    val effectiveHomeCurrency = homeCurrency.ifBlank { CurrencyConverter.defaultDeviceCurrency() }
    val isBusinessTrip = activeTrip?.tripType?.equals("Business", ignoreCase = true) == true
    var showLocalCurrencyPicker by remember { mutableStateOf(false) }

    var filterMode by remember { mutableStateOf("All") }
    val filteredExpenses = remember(expenseItems, filterMode) {
        when (filterMode) {
            "Work" -> expenseItems.filter { it.isWorkRelated }
            "Personal" -> expenseItems.filter { !it.isWorkRelated }
            else -> expenseItems
        }
    }

    val totalWorkHome = expenseItems.filter { it.isWorkRelated }.sumOf { viewModel.convertToHomeCurrency(it.amount, it.currency) }
    val totalPersonalHome = expenseItems.filter { !it.isWorkRelated }.sumOf { viewModel.convertToHomeCurrency(it.amount, it.currency) }
    val totalAllHome = totalWorkHome + totalPersonalHome

    val currencyGroups = remember(expenseItems) {
        expenseItems.groupBy {
            CurrencyConverter.normalizeCurrencyCode(it.currency).ifBlank { effectiveHomeCurrency }
        }.mapValues { (_, list) -> list.sumOf { it.amount } }
    }
    val hasForeignCurrency = remember(currencyGroups, effectiveHomeCurrency) {
        currencyGroups.keys.any { !it.equals(effectiveHomeCurrency, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Expenses Dashboard",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showLocalCurrencyPicker = true }
                    .testTag("expenses_local_currency_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CurrencyExchange,
                        contentDescription = "Change Local Currency",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Local: $effectiveHomeCurrency",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        if (isBusinessTrip && activeTrip != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (activeTrip.isCompleted) {
                        VoyageSuccessContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    }
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .border(
                        1.dp,
                        if (activeTrip.isCompleted) VoyageSuccess.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BusinessCenter,
                                    contentDescription = null,
                                    tint = if (activeTrip.isCompleted) VoyageSuccess else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (activeTrip.isCompleted) "BUSINESS TRIP • COMPLETED" else "BUSINESS TRIP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (activeTrip.isCompleted) VoyageSuccess else MaterialTheme.colorScheme.secondary
                                )
                            }
                            Text(
                                text = if (activeTrip.companyCode.isNotBlank()) {
                                    "Company Code: ${activeTrip.companyCode}"
                                } else {
                                    "No company code set • Tap Edit to add"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clickable { onEditTrip() }
                                    .padding(top = 2.dp)
                            )
                        }
                        IconButton(
                            onClick = onEditTrip,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("expenses_edit_trip_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit Trip",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (activeTrip.isCompleted) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenClaimSummary,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .testTag("view_claim_summary_btn")
                            ) {
                                Icon(Icons.Rounded.Summarize, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Expense & Claim Summary", style = MaterialTheme.typography.labelMedium)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onReopenTrip,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("reopen_trip_btn")
                                ) {
                                    Text("Reopen", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = onArchiveTrip,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("expenses_archive_trip_btn")
                                ) {
                                    Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Archive Trip", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onCompleteTripAndSummarize,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .testTag("complete_business_trip_btn")
                        ) {
                            Icon(Icons.Rounded.TaskAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Complete Trip & Create Claim Summary", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Summary Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = "Expenses Summary",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "TOTAL IN $effectiveHomeCurrency (LOCAL)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$effectiveHomeCurrency ${"%,.2f".format(Locale.US, totalAllHome)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (hasForeignCurrency) {
                            val breakdownText = currencyGroups.entries.joinToString(" • ") { (curr, amt) ->
                                "$curr ${"%,.2f".format(Locale.US, amt)}"
                            }
                            Text(
                                text = "Original: $breakdownText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(MaterialTheme.colorScheme.secondary, CircleShape)
                            )
                            Text(
                                text = "Work Related",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$effectiveHomeCurrency ${"%,.2f".format(Locale.US, totalWorkHome)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(MaterialTheme.colorScheme.tertiary, CircleShape)
                            )
                            Text(
                                text = "Personal",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$effectiveHomeCurrency ${"%,.2f".format(Locale.US, totalPersonalHome)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val totalForBar = totalAllHome
                val workForBar = totalWorkHome
                val workRatio = if (totalForBar > 0) (workForBar / totalForBar).toFloat().coerceIn(0f, 1f) else 0.5f

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (totalForBar > 0) {
                        if (workRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(workRatio)
                                    .background(MaterialTheme.colorScheme.secondary)
                            )
                        }
                        if (1f - workRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(1f - workRatio)
                                    .background(MaterialTheme.colorScheme.tertiary)
                            )
                        }
                    }
                }
            }
        }

        // Category filter row
        if (expenseItems.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                listOf("All", "Work", "Personal").forEach { mode ->
                    FilterChip(
                        selected = filterMode == mode,
                        onClick = { filterMode = mode },
                        label = { Text(mode, style = MaterialTheme.typography.labelMedium) },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        if (filteredExpenses.isEmpty()) {
            EmptyStatePlaceholder(
                title = if (expenseItems.isEmpty()) "No Expenses Logged" else "No $filterMode Expenses",
                subtitle = "Snap receipts in the AI Scanner tab or tap + to scan & log an expense.",
                icon = Icons.Rounded.ReceiptLong
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredExpenses, key = { it.id }) { item ->
                    ExpenseItemCard(
                        item = item,
                        isBusinessTrip = isBusinessTrip,
                        viewModel = viewModel,
                        onClick = { onItemClick(item) },
                        onDelete = { onDeleteClick(item) }
                    )
                }
            }
        }
    }

    if (showLocalCurrencyPicker) {
        LocalCurrencyPickerDialog(
            currentCurrency = effectiveHomeCurrency,
            onDismiss = { showLocalCurrencyPicker = false },
            onSelect = { selected ->
                viewModel.updateHomeCurrency(selected)
                showLocalCurrencyPicker = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalCurrencyPickerDialog(
    currentCurrency: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    var customCode by remember(currentCurrency) { mutableStateOf(currentCurrency) }
    val normalizedPreview = CurrencyConverter.normalizeCurrencyCode(customCode)

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Local Currency",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Text(
                    text = "All foreign expenses convert automatically into your local currency.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CurrencyConverter.popularCurrencies.forEach { code ->
                        val selected = normalizedPreview == code
                        FilterChip(
                            selected = selected,
                            onClick = { customCode = code },
                            label = { Text(code, style = MaterialTheme.typography.labelMedium) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = customCode,
                    onValueChange = { customCode = it.uppercase(Locale.ROOT) },
                    label = { Text("Currency Code (e.g. LKR, USD, EUR)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("local_currency_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSelect(normalizedPreview.ifBlank { CurrencyConverter.defaultDeviceCurrency() }) },
                        enabled = normalizedPreview.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("apply_local_currency_btn")
                    ) {
                        Text("Apply")
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseItemCard(
    item: ExpenseItem,
    isBusinessTrip: Boolean = false,
    viewModel: TravelViewModel,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val themeColor = if (item.isWorkRelated) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
    val bgColor = if (item.isWorkRelated) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer
    val label = if (item.isWorkRelated) "Work" else "Personal"
    val hasReceipt = item.receiptPath.isNotBlank()
    val missingRequiredReceipt = isBusinessTrip && item.isWorkRelated && !hasReceipt

    val homeCurrency by viewModel.homeCurrency.collectAsState()
    val effectiveHome = homeCurrency.ifBlank { CurrencyConverter.defaultDeviceCurrency() }
    val normalizedItemCurr = CurrencyConverter.normalizeCurrencyCode(item.currency).ifBlank { effectiveHome }
    val hasConversion = normalizedItemCurr != effectiveHome && CurrencyConverter.canConvert(normalizedItemCurr, effectiveHome)
    val convertedAmount = if (hasConversion) viewModel.convertToHomeCurrency(item.amount, normalizedItemCurr) else 0.0

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(bgColor, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.isWorkRelated) Icons.Rounded.WorkOutline else Icons.Rounded.ShoppingBag,
                    contentDescription = label,
                    tint = themeColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.merchant,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .background(bgColor, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 9.sp,
                            color = themeColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = item.itemsSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = item.dateTimeStr,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (hasReceipt || missingRequiredReceipt) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (hasReceipt) Icons.Rounded.Receipt else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (hasReceipt) VoyageSuccess else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (hasReceipt) "Receipt attached" else "Receipt required",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (hasReceipt) VoyageSuccess else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "$normalizedItemCurr ${"%,.2f".format(Locale.US, item.amount)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = themeColor
                )
                if (hasConversion) {
                    Text(
                        text = "≈ $effectiveHome ${"%,.2f".format(Locale.US, convertedAmount)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_expense_item")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete Expense",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
