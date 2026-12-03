package com.example.ui

import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.data.ExpenseItem
import com.example.data.TravelItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VoyageSuccess
import com.example.ui.theme.VoyageSuccessContainer
import com.example.util.CurrencyConverter
import com.example.util.ReceiptAttachment
import com.example.util.ReceiptStorage
import com.example.util.TravelDateUtils
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun EmptyStatePlaceholder(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.widthIn(max = 360.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TravelDetailDialog(
    item: TravelItem,
    onDismiss: () -> Unit,
    onChangeType: (String) -> Unit = {},
    onToggleCompleted: (Boolean) -> Unit = {},
    onUpdateDocument: (ReceiptAttachment?) -> Unit = {}
) {
    val displayType = effectiveTravelType(item)
    val indicatorColor = travelTypeColor(displayType)
    val typeIcon = travelTypeIcon(displayType)
    val isCompleted = item.status.equals("Completed", ignoreCase = true)
    val isHotel = displayType == "hotel"

    val categoryOptions = listOf(
        "flight" to "Flight",
        "train" to "Train",
        "bus" to "Bus",
        "taxi" to "Taxi",
        "hotel" to "Hotel",
        "plan" to "Plan"
    )

    var currentDoc by remember(item.id, item.documentPath) {
        mutableStateOf(
            if (item.documentPath.isNotBlank()) {
                ReceiptAttachment(
                    path = item.documentPath,
                    mimeType = item.documentMimeType.ifBlank { "image/jpeg" },
                    name = item.documentName.ifBlank { "Reference Document" }
                )
            } else null
        )
    }

    val primarySchedule = item.startDateTime.ifBlank { item.dateTimeStr }
    val secondarySchedule = item.endDateTime

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(22.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .background(indicatorColor.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = typeIcon,
                                contentDescription = null,
                                tint = indicatorColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (displayType == "plan") "PLAN" else displayType.uppercase(Locale.ROOT),
                                style = MaterialTheme.typography.labelSmall,
                                color = indicatorColor
                            )
                        }
                        Box(
                            modifier = Modifier
                                .background(
                                    if (isCompleted) VoyageSuccessContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = when {
                                    isCompleted && isHotel -> "CHECKED OUT"
                                    isCompleted -> "COMPLETED"
                                    else -> "UPCOMING"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCompleted) VoyageSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Dialog",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = "Location",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = item.location.ifBlank { "Location not specified" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Event,
                                contentDescription = "Primary Schedule",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHotel) {
                                    "Check-in: ${primarySchedule.ifBlank { "Not specified" }}"
                                } else {
                                    "Departure / Date: ${primarySchedule.ifBlank { "Not specified" }}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (secondarySchedule.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isHotel) Icons.Rounded.Logout else Icons.Rounded.EventAvailable,
                                    contentDescription = "End Schedule",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isHotel) {
                                        "Check-out: $secondarySchedule"
                                    } else {
                                        "Arrival / End: $secondarySchedule"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                if (isCompleted) {
                    OutlinedButton(
                        onClick = { onToggleCompleted(false) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("detail_toggle_completed_btn")
                    ) {
                        Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Move Back to Upcoming Plan", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Button(
                        onClick = { onToggleCompleted(true) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("detail_toggle_completed_btn")
                    ) {
                        Icon(Icons.Rounded.TaskAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHotel) "Mark Checked Out (Move to History)" else "Mark Completed (Move to History)",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "TIMELINE CATEGORY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categoryOptions.forEach { (key, label) ->
                        val isSelected = if (key == "plan") {
                            displayType !in setOf("flight", "train", "bus", "taxi", "hotel")
                        } else {
                            displayType == key
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { onChangeType(key) },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("detail_type_chip_$key")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "EXTRACTED DETAILS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.details.ifBlank { "No additional notes provided." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                ReceiptAttachmentSection(
                    attachment = currentDoc,
                    isMandatory = false,
                    title = "Reference Document",
                    subDir = ReceiptStorage.DOCUMENTS_DIR,
                    optionalHint = "Keep your ticket, boarding pass, or booking PDF/photo here for offline reference.",
                    allowRemoval = true,
                    onAttachmentChanged = { updated ->
                        currentDoc = updated
                        onUpdateDocument(updated)
                    }
                )
            }
        }
    }
}

@Composable
fun ReceiptAttachmentSection(
    attachment: ReceiptAttachment?,
    isMandatory: Boolean,
    onAttachmentChanged: (ReceiptAttachment?) -> Unit,
    allowRemoval: Boolean = true,
    title: String = "Receipt Attachment",
    subDir: String = "receipts",
    optionalHint: String = "Attach a photo or PDF receipt for your records."
) {
    val context = LocalContext.current
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            cameraUri?.let { uri ->
                val fallback = if (subDir == ReceiptStorage.DOCUMENTS_DIR) "Camera Document.jpg" else "Camera Receipt.jpg"
                val saved = ReceiptStorage.saveFromUri(context, uri, fallback, subDir)
                if (saved != null) {
                    onAttachmentChanged(saved)
                } else {
                    Toast.makeText(context, "Could not save captured file.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                val uri = createTempImageUri(context)
                cameraUri = uri
                cameraLauncher.launch(uri)
            } catch (e: Exception) {
                Toast.makeText(context, "Unable to open camera: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Camera permission is required to photograph a document.", Toast.LENGTH_LONG).show()
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { selected ->
            val fallback = if (subDir == ReceiptStorage.DOCUMENTS_DIR) "Reference Document" else "Uploaded Receipt"
            val saved = ReceiptStorage.saveFromUri(context, selected, fallback, subDir)
            if (saved != null) {
                onAttachmentChanged(saved)
            } else {
                Toast.makeText(context, "Selected file is empty or unreadable.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val borderColor = when {
        attachment != null -> VoyageSuccess.copy(alpha = 0.45f)
        isMandatory -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outline
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = when {
                attachment != null -> VoyageSuccessContainer.copy(alpha = 0.35f)
                isMandatory -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            }
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Receipt,
                        contentDescription = null,
                        tint = if (isMandatory && attachment == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Box(
                    modifier = Modifier
                        .background(
                            when {
                                attachment != null -> VoyageSuccessContainer
                                isMandatory -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = when {
                            attachment != null -> "ATTACHED"
                            isMandatory -> "REQUIRED"
                            else -> "OPTIONAL"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            attachment != null -> VoyageSuccess
                            isMandatory -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            if (attachment != null) {
                val previewBitmap = remember(attachment.path) {
                    if (!attachment.mimeType.contains("pdf", ignoreCase = true)) {
                        ReceiptStorage.decodeSampledBitmap(attachment.path, 720)
                    } else null
                }

                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Receipt Preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                ReceiptStorage.openReceiptFile(context, attachment.path, attachment.mimeType)
                            }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                ReceiptStorage.openReceiptFile(context, attachment.path, attachment.mimeType)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (attachment.mimeType.contains("pdf", true)) {
                                Icons.Rounded.PictureAsPdf
                            } else {
                                Icons.Rounded.Image
                            },
                            contentDescription = null,
                            tint = VoyageSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = attachment.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = {
                            ReceiptStorage.openReceiptFile(context, attachment.path, attachment.mimeType)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Open", style = MaterialTheme.typography.labelMedium)
                    }
                    if (allowRemoval) {
                        IconButton(
                            onClick = { onAttachmentChanged(null) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("remove_receipt_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove Receipt",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = if (isMandatory) {
                        "Business expenses on a Business trip require a receipt photo or PDF."
                    } else {
                        optionalHint
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isMandatory) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val hasCam = ContextCompat.checkSelfPermission(
                            context,
                            android.Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasCam) {
                            try {
                                val uri = createTempImageUri(context)
                                cameraUri = uri
                                cameraLauncher.launch(uri)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Unable to open camera: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            permissionLauncher.launch(android.Manifest.permission.CAMERA)
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("attach_receipt_camera_btn")
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (attachment == null) "Camera" else "Retake", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = {
                        filePickerLauncher.launch(arrayOf("image/*", "application/pdf"))
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("attach_receipt_file_btn")
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (attachment == null) "Upload" else "Replace", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun ExpenseDetailDialog(
    item: ExpenseItem,
    isBusinessTrip: Boolean = false,
    homeCurrency: String = CurrencyConverter.defaultDeviceCurrency(),
    convertToHome: (Double, String) -> Double = { amt, _ -> amt },
    onDismiss: () -> Unit,
    onUpdateReceipt: (ReceiptAttachment) -> Unit = {}
) {
    val themeColor = if (item.isWorkRelated) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
    val bgColor = if (item.isWorkRelated) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer
    val effectiveHome = homeCurrency.ifBlank { CurrencyConverter.defaultDeviceCurrency() }
    val normalizedCurr = CurrencyConverter.normalizeCurrencyCode(item.currency).ifBlank { effectiveHome }
    val hasConversion = normalizedCurr != effectiveHome && CurrencyConverter.canConvert(normalizedCurr, effectiveHome)
    val convertedAmount = if (hasConversion) convertToHome(item.amount, normalizedCurr) else item.amount

    var currentAttachment by remember(item.id, item.receiptPath) {
        mutableStateOf(
            if (item.receiptPath.isNotBlank()) {
                ReceiptAttachment(
                    path = item.receiptPath,
                    mimeType = item.receiptMimeType.ifBlank { "image/jpeg" },
                    name = item.receiptName.ifBlank { "Receipt" }
                )
            } else {
                null
            }
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(22.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(bgColor, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (item.isWorkRelated) "WORK / BUSINESS" else "PERSONAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = themeColor
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Dialog",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = item.merchant,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "$normalizedCurr ${"%,.2f".format(Locale.US, item.amount)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = themeColor,
                    fontSize = 26.sp
                )
                if (hasConversion) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "≈ $effectiveHome ${"%,.2f".format(Locale.US, convertedAmount)} (local currency)",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Date: ${item.dateTimeStr}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Reason / Description: ${item.itemsSummary}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(16.dp))
                ReceiptAttachmentSection(
                    attachment = currentAttachment,
                    isMandatory = isBusinessTrip && item.isWorkRelated,
                    allowRemoval = false,
                    onAttachmentChanged = { updated ->
                        if (updated != null) {
                            currentAttachment = updated
                            onUpdateReceipt(updated)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "SOURCE RECEIPT DATA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.rawText,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        modifier = Modifier.padding(12.dp),
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTravelDialog(
    onDismiss: () -> Unit,
    onConfirm: (TravelItem) -> Unit
) {
    var type by remember { mutableStateOf("Flight") }
    var title by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var startDateStr by remember { mutableStateOf("") }
    var endDateStr by remember { mutableStateOf("") }
    var documentAttachment by remember { mutableStateOf<ReceiptAttachment?>(null) }

    val typesList = listOf("Flight", "Train", "Bus", "Taxi", "Hotel", "Itinerary")
    val isHotel = type == "Hotel"

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(22.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Add Travel Plan",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    typesList.forEach { category ->
                        val isSelected = type == category
                        FilterChip(
                            selected = isSelected,
                            onClick = { type = category },
                            label = {
                                Text(
                                    text = category,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(
                            if (isHotel) "Hotel / Property Name"
                            else "Title (e.g. Shinkansen to Kyoto)"
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text(if (isHotel) "Hotel Address / City" else "Destination / Route") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = startDateStr,
                    onValueChange = { startDateStr = it },
                    label = {
                        Text(
                            if (isHotel) "Check-in Date & Time"
                            else "Departure / Travel Date & Time"
                        )
                    },
                    placeholder = {
                        Text(
                            if (isHotel) "e.g. Jun 29, 2026, 3:00 PM"
                            else "e.g. Jun 28, 2026, 11:30 AM"
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_travel_start_date"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = endDateStr,
                    onValueChange = { endDateStr = it },
                    label = {
                        Text(
                            if (isHotel) "Check-out Date & Time"
                            else "Arrival Date & Time (Optional)"
                        )
                    },
                    placeholder = {
                        Text(
                            if (isHotel) "e.g. Jul 05, 2026, 11:00 AM"
                            else "e.g. Jun 29, 2026, 3:00 PM"
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_travel_end_date"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = {
                        Text(
                            if (isHotel) "Room Type / Confirmation Code / Notes"
                            else "Booking Reference / Seat / Notes"
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                ReceiptAttachmentSection(
                    attachment = documentAttachment,
                    isMandatory = false,
                    title = "Reference Document",
                    subDir = ReceiptStorage.DOCUMENTS_DIR,
                    optionalHint = "Optionally attach ticket or booking confirmation (PDF/photo).",
                    onAttachmentChanged = { documentAttachment = it }
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                val rawStart = startDateStr.trim()
                                val rawEnd = endDateStr.trim()
                                val formattedStart = TravelDateUtils.formatReadableDateTime(rawStart)
                                val formattedEnd = TravelDateUtils.formatReadableDateTime(rawEnd)
                                val parsedTimestamp = TravelDateUtils.parseDateTimeToEpochMillis(rawStart)
                                    ?: System.currentTimeMillis()
                                val combinedDateStr = when {
                                    formattedStart.isNotBlank() && formattedEnd.isNotBlank() ->
                                        "$formattedStart -> $formattedEnd"
                                    formattedStart.isNotBlank() -> formattedStart
                                    else -> "Upcoming"
                                }
                                onConfirm(
                                    TravelItem(
                                        type = type.lowercase(Locale.ROOT),
                                        title = title.trim(),
                                        dateTimeStr = combinedDateStr,
                                        startDateTime = formattedStart,
                                        endDateTime = formattedEnd,
                                        timestamp = parsedTimestamp,
                                        location = destination.ifBlank { "Destination TBD" },
                                        details = details.trim(),
                                        documentPath = documentAttachment?.path.orEmpty(),
                                        documentMimeType = documentAttachment?.mimeType.orEmpty(),
                                        documentName = documentAttachment?.name.orEmpty()
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        enabled = title.isNotBlank(),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Save Plan", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun AddExpenseDialog(
    isBusinessTrip: Boolean = false,
    homeCurrency: String = CurrencyConverter.defaultDeviceCurrency(),
    convertToHome: (Double, String) -> Double = { amt, _ -> amt },
    canConvertToHome: (String) -> Boolean = { true },
    receiptScanState: ExpenseReceiptScanUiState = ExpenseReceiptScanUiState(),
    onScanReceipt: (ReceiptAttachment) -> Unit = {},
    onClearReceiptScan: () -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (ExpenseItem) -> Unit
) {
    val effectiveHome = homeCurrency.ifBlank { CurrencyConverter.defaultDeviceCurrency() }
    var merchant by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(effectiveHome) }
    var isWorkRelated by remember(isBusinessTrip) { mutableStateOf(isBusinessTrip) }
    var itemsSummary by remember { mutableStateOf("") }
    var receiptAttachment by remember { mutableStateOf<ReceiptAttachment?>(null) }
    var scannedDateTimeStr by remember { mutableStateOf("") }
    var scannedTimestamp by remember { mutableStateOf<Long?>(null) }
    var appliedScanPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(receiptScanState.details, receiptScanState.scannedAttachmentPath) {
        val details = receiptScanState.details ?: return@LaunchedEffect
        val scanPath = receiptScanState.scannedAttachmentPath
        if (scanPath != null && scanPath == receiptAttachment?.path && scanPath != appliedScanPath) {
            if (details.provider.isNotBlank()) merchant = details.provider
            if (details.amount > 0.0) amountStr = "%.2f".format(Locale.US, details.amount)
            if (details.currency.isNotBlank()) currency = details.currency
            if (details.recommendedDescription.isNotBlank()) itemsSummary = details.recommendedDescription
            isWorkRelated = details.isWorkRelated
            if (details.dateTimeStr.isNotBlank()) scannedDateTimeStr = details.dateTimeStr
            if (details.timestamp > 0L) scannedTimestamp = details.timestamp
            appliedScanPath = scanPath
        }
    }

    val isReceiptMandatory = isBusinessTrip && isWorkRelated
    val parsedAmount = amountStr.replace(",", "").toDoubleOrNull() ?: 0.0
    val normalizedCurrency = CurrencyConverter.normalizeCurrencyCode(currency).ifBlank { effectiveHome }
    val showLocalConversion = parsedAmount > 0.0 && normalizedCurrency != effectiveHome
    val canConvert = canConvertToHome(normalizedCurrency)
    val convertedPreview = if (showLocalConversion && canConvert) convertToHome(parsedAmount, normalizedCurrency) else 0.0
    val canSave = merchant.isNotBlank() && parsedAmount > 0 && !receiptScanState.isScanning && (!isReceiptMandatory || receiptAttachment != null)

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(22.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Log Expense",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Dialog",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                ReceiptAttachmentSection(
                    attachment = receiptAttachment,
                    isMandatory = isReceiptMandatory,
                    title = "Scan Receipt (Auto-Fills Details)",
                    optionalHint = "Camera or upload a receipt photo/PDF to capture provider, total & reason.",
                    onAttachmentChanged = { updated ->
                        receiptAttachment = updated
                        appliedScanPath = null
                        if (updated != null) {
                            onScanReceipt(updated)
                        } else {
                            onClearReceiptScan()
                        }
                    }
                )

                if (receiptScanState.isScanning) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Scanning receipt for provider, total & reason...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                } else if (receiptAttachment != null && receiptScanState.error != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = receiptScanState.error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { receiptAttachment?.let(onScanReceipt) },
                            modifier = Modifier.testTag("retry_scan_receipt_btn")
                        ) {
                            Text("Retry Scan", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else if (receiptAttachment != null && receiptScanState.details != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(VoyageSuccessContainer.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = VoyageSuccess,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Receipt details captured • Review below",
                                style = MaterialTheme.typography.bodySmall,
                                color = VoyageSuccess
                            )
                        }
                        TextButton(
                            onClick = {
                                appliedScanPath = null
                                receiptAttachment?.let(onScanReceipt)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("rescan_receipt_btn")
                        ) {
                            Text("Re-scan", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it },
                    label = { Text("Provider / Merchant (e.g. Uber, Starbucks)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_merchant_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Total Amount") },
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("expense_amount_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it.uppercase(Locale.ROOT) },
                        label = { Text("Currency") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expense_currency_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                if (showLocalConversion) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CurrencyExchange,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (canConvert) "Local ($effectiveHome)" else "Rate unavailable",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (canConvert) {
                                "≈ $effectiveHome ${"%,.2f".format(Locale.US, convertedPreview)}"
                            } else {
                                normalizedCurrency
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = itemsSummary,
                    onValueChange = { itemsSummary = it },
                    label = { Text("Reason / Description (Recommended)") },
                    placeholder = { Text("e.g. Airport transfer, Client dinner") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_summary_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBusinessTrip) "Business-related expense" else "Work-related expense",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isBusinessTrip) {
                            Text(
                                text = if (isWorkRelated) "Receipt required for claim" else "Marked as personal (receipt optional)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = isWorkRelated,
                        onCheckedChange = { isWorkRelated = it },
                        modifier = Modifier.testTag("expense_work_switch")
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (canSave) {
                                val fallbackDate = SimpleDateFormat("MMM dd, yyyy, h:mm a", Locale.ROOT).format(Date())
                                val rawNote = receiptAttachment?.let { "Scanned receipt: ${it.name}" }
                                    ?: "Manually recorded expense."
                                onConfirm(
                                    ExpenseItem(
                                        merchant = merchant.trim(),
                                        amount = parsedAmount,
                                        currency = normalizedCurrency,
                                        isWorkRelated = isWorkRelated,
                                        dateTimeStr = scannedDateTimeStr.ifBlank { fallbackDate },
                                        timestamp = scannedTimestamp ?: System.currentTimeMillis(),
                                        itemsSummary = itemsSummary.trim().ifBlank { "Travel expense" },
                                        rawText = rawNote,
                                        receiptPath = receiptAttachment?.path.orEmpty(),
                                        receiptMimeType = receiptAttachment?.mimeType.orEmpty(),
                                        receiptName = receiptAttachment?.name.orEmpty()
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        enabled = canSave,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_expense_btn")
                    ) {
                        Text("Save Expense", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
