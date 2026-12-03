package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.api.AiModelOption
import com.example.api.DocumentResult
import com.example.api.ExpenseReceiptDetails
import com.example.api.ExpenseReceiptScanResult
import com.example.api.GeminiManager
import com.example.data.AppDatabase
import com.example.data.ExpenseItem
import com.example.data.TravelItem
import com.example.data.Trip
import com.example.data.TravelRepository
import com.example.util.CurrencyConverter
import com.example.util.ReceiptAttachment
import com.example.util.ReceiptStorage
import com.example.util.TravelDateUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class FailedDoc(
    val id: String,
    val name: String,
    val type: String, // "TEXT" or "FILE"
    val textContent: String? = null,
    val filePath: String? = null,
    val mimeType: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val errorMessage: String? = null
)

data class PendingExpenseReceipt(
    val item: ExpenseItem,
    val modelDisplayName: String,
    val failedDocId: String? = null
)

data class ExpenseReceiptScanUiState(
    val isScanning: Boolean = false,
    val details: ExpenseReceiptDetails? = null,
    val error: String? = null,
    val scannedAttachmentPath: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class TravelViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: TravelRepository
    private val prefs = application.getSharedPreferences("voyage_prefs", Context.MODE_PRIVATE)

    private var activeAnalysisJob: Job? = null
    private var activeReceiptScanJob: Job? = null

    fun cancelActiveAnalysis() {
        activeAnalysisJob?.let {
            if (it.isActive) {
                it.cancel()
            }
        }
        activeAnalysisJob = null
        _isProcessing.value = false
        _scanResult.value = "Processing cancelled."
    }

    // --- Failed documents storage and loading ---
    private val _failedDocuments = MutableStateFlow<List<FailedDoc>>(emptyList())
    val failedDocuments: StateFlow<List<FailedDoc>> = _failedDocuments.asStateFlow()

    init {
        val database = AppDatabase.getDatabase(application)
        repository = TravelRepository(database.appDao())
        loadFailedDocuments()
    }

    // --- User Settings ---
    private val _homeCountry = MutableStateFlow(prefs.getString("home_country", "") ?: "")
    val homeCountry: StateFlow<String> = _homeCountry.asStateFlow()

    private val _homeCity = MutableStateFlow(prefs.getString("home_city", "") ?: "")
    val homeCity: StateFlow<String> = _homeCity.asStateFlow()

    private val _homeCurrency = MutableStateFlow(
        prefs.getString("home_currency", "")
            ?.takeIf { it.isNotBlank() }
            ?.let { CurrencyConverter.normalizeCurrencyCode(it) }
            ?.ifBlank { CurrencyConverter.defaultDeviceCurrency() }
            ?: CurrencyConverter.defaultDeviceCurrency()
    )
    val homeCurrency: StateFlow<String> = _homeCurrency.asStateFlow()

    fun updateHomeSettings(country: String, city: String, currency: String) {
        val normalizedCurrency = CurrencyConverter.normalizeCurrencyCode(currency)
            .ifBlank { CurrencyConverter.defaultDeviceCurrency() }
        prefs.edit().apply {
            putString("home_country", country)
            putString("home_city", city)
            putString("home_currency", normalizedCurrency)
            apply()
        }
        _homeCountry.value = country
        _homeCity.value = city
        _homeCurrency.value = normalizedCurrency
    }

    fun updateHomeCurrency(currency: String) {
        val normalizedCurrency = CurrencyConverter.normalizeCurrencyCode(currency)
            .ifBlank { CurrencyConverter.defaultDeviceCurrency() }
        prefs.edit().putString("home_currency", normalizedCurrency).apply()
        _homeCurrency.value = normalizedCurrency
    }

    // --- Trip Management ---
    val allTrips: StateFlow<List<Trip>> = repository.allTrips
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeTrips: StateFlow<List<Trip>> = allTrips
        .map { trips -> trips.filter { !it.isArchived } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val archivedTrips: StateFlow<List<Trip>> = allTrips
        .map { trips -> trips.filter { it.isArchived } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _activeTripId = MutableStateFlow(prefs.getInt("active_trip_id", -1))
    val activeTripId: StateFlow<Int> = _activeTripId.asStateFlow()

    init {
        // Auto-select first active (non-archived) trip if none is selected or the active one is archived/deleted
        viewModelScope.launch {
            activeTrips.collect { trips ->
                val currentActive = _activeTripId.value
                if (trips.isNotEmpty()) {
                    if (currentActive == -1 || trips.none { it.id == currentActive }) {
                        selectTrip(trips.first().id)
                    }
                } else if (currentActive != -1) {
                    selectTrip(-1)
                }
            }
        }
    }

    fun selectTrip(tripId: Int) {
        prefs.edit().putInt("active_trip_id", tripId).apply()
        _activeTripId.value = tripId
    }

    fun createTrip(
        name: String,
        description: String = "",
        tripType: String = "Personal",
        companyCode: String = ""
    ) {
        viewModelScope.launch {
            val normalizedType = if (tripType.equals("Business", ignoreCase = true)) "Business" else "Personal"
            val normalizedCode = if (normalizedType == "Business") companyCode.trim() else ""
            val newTripId = repository.insertTrip(
                Trip(
                    name = name,
                    description = description,
                    tripType = normalizedType,
                    companyCode = normalizedCode,
                    isCompleted = false,
                    isArchived = false,
                    archivedAt = 0L
                )
            )
            selectTrip(newTripId.toInt())
        }
    }

    fun updateTrip(trip: Trip) {
        viewModelScope.launch {
            val normalizedType = if (trip.tripType.equals("Business", ignoreCase = true)) "Business" else "Personal"
            val normalizedCode = if (normalizedType == "Business") trip.companyCode.trim() else ""
            val normalizedCompleted = if (normalizedType == "Business") trip.isCompleted else false
            repository.updateTrip(
                trip.copy(
                    name = trip.name.trim(),
                    description = trip.description.trim(),
                    tripType = normalizedType,
                    companyCode = normalizedCode,
                    isCompleted = normalizedCompleted
                )
            )
        }
    }

    fun setTripCompleted(trip: Trip, completed: Boolean) {
        updateTrip(trip.copy(isCompleted = completed))
    }

    fun archiveTrip(tripId: Int) {
        viewModelScope.launch {
            repository.setTripArchived(tripId, archived = true, archivedAt = System.currentTimeMillis())
        }
    }

    fun unarchiveTrip(tripId: Int) {
        viewModelScope.launch {
            repository.setTripArchived(tripId, archived = false, archivedAt = 0L)
            selectTrip(tripId)
        }
    }

    fun deleteTrip(tripId: Int) {
        viewModelScope.launch {
            repository.deleteTrip(tripId)
        }
    }

    fun getTravelItemsForTrip(tripId: Int): Flow<List<TravelItem>> = repository.getTravelItemsByTrip(tripId)

    fun getExpensesForTrip(tripId: Int): Flow<List<ExpenseItem>> = repository.getExpensesByTrip(tripId)

    // --- Dynamic Travel Items & Expenses based on Active Trip ---
    val travelItems: StateFlow<List<TravelItem>> = _activeTripId
        .flatMapLatest { tripId ->
            if (tripId == -1) flowOf(emptyList())
            else repository.getTravelItemsByTrip(tripId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val expenseItems: StateFlow<List<ExpenseItem>> = _activeTripId
        .flatMapLatest { tripId ->
            if (tripId == -1) flowOf(emptyList())
            else repository.getExpensesByTrip(tripId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // --- AI Model Selection ---
    private val _selectedModel = MutableStateFlow(
        run {
            val savedId = prefs.getString("selected_ai_model", AiModelOption.GEMINI_3_8_FLASH.modelId)
            AiModelOption.entries.firstOrNull { it.modelId == savedId } ?: AiModelOption.GEMINI_3_8_FLASH
        }
    )
    val selectedModel: StateFlow<AiModelOption> = _selectedModel.asStateFlow()

    fun selectModel(option: AiModelOption) {
        prefs.edit().putString("selected_ai_model", option.modelId).apply()
        _selectedModel.value = option
    }

    // --- Scanner State ---
    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _scanResult = MutableStateFlow<String?>(null)
    val scanResult: StateFlow<String?> = _scanResult.asStateFlow()

    private val _pendingExpenseForReceipt = MutableStateFlow<PendingExpenseReceipt?>(null)
    val pendingExpenseForReceipt: StateFlow<PendingExpenseReceipt?> = _pendingExpenseForReceipt.asStateFlow()

    private val _keepUploadedDocuments = MutableStateFlow(prefs.getBoolean("keep_uploaded_docs", true))
    val keepUploadedDocuments: StateFlow<Boolean> = _keepUploadedDocuments.asStateFlow()

    fun setKeepUploadedDocuments(keep: Boolean) {
        prefs.edit().putBoolean("keep_uploaded_docs", keep).apply()
        _keepUploadedDocuments.value = keep
    }

    private val _expenseReceiptScanState = MutableStateFlow(ExpenseReceiptScanUiState())
    val expenseReceiptScanState: StateFlow<ExpenseReceiptScanUiState> = _expenseReceiptScanState.asStateFlow()

    fun clearExpenseReceiptScanState() {
        activeReceiptScanJob?.cancel()
        activeReceiptScanJob = null
        _expenseReceiptScanState.value = ExpenseReceiptScanUiState()
    }

    fun scanExpenseReceiptAttachment(attachment: ReceiptAttachment) {
        activeReceiptScanJob?.cancel()
        activeReceiptScanJob = viewModelScope.launch {
            _expenseReceiptScanState.value = ExpenseReceiptScanUiState(
                isScanning = true,
                scannedAttachmentPath = attachment.path
            )
            try {
                val bytes = withContext(Dispatchers.IO) {
                    val file = File(attachment.path)
                    if (file.exists()) file.readBytes() else ByteArray(0)
                }
                if (bytes.isEmpty()) {
                    _expenseReceiptScanState.value = ExpenseReceiptScanUiState(
                        isScanning = false,
                        error = "Receipt file could not be read.",
                        scannedAttachmentPath = attachment.path
                    )
                    return@launch
                }

                val model = _selectedModel.value
                withTimeout(60_000L) {
                    when (val result = GeminiManager.analyzeExpenseReceiptBytes(bytes, attachment.mimeType, model)) {
                        is ExpenseReceiptScanResult.Success -> {
                            _expenseReceiptScanState.value = ExpenseReceiptScanUiState(
                                isScanning = false,
                                details = result.details,
                                scannedAttachmentPath = attachment.path
                            )
                        }
                        is ExpenseReceiptScanResult.Error -> {
                            _expenseReceiptScanState.value = ExpenseReceiptScanUiState(
                                isScanning = false,
                                error = result.message,
                                scannedAttachmentPath = attachment.path
                            )
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                _expenseReceiptScanState.value = ExpenseReceiptScanUiState(
                    isScanning = false,
                    error = "Receipt scan timed out. Please try again.",
                    scannedAttachmentPath = attachment.path
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _expenseReceiptScanState.value = ExpenseReceiptScanUiState(
                    isScanning = false,
                    error = e.localizedMessage ?: "Failed to scan receipt.",
                    scannedAttachmentPath = attachment.path
                )
            }
        }
    }

    // --- Actions ---
    fun addTravelItem(item: TravelItem) {
        val activeId = _activeTripId.value
        if (activeId != -1) {
            val parsedEpoch = TravelDateUtils.parseDateTimeToEpochMillis(item.startDateTime)
                ?: TravelDateUtils.parseDateTimeToEpochMillis(item.dateTimeStr)
                ?: item.timestamp
            viewModelScope.launch {
                repository.insertTravelItem(
                    item.copy(
                        tripId = activeId,
                        timestamp = parsedEpoch
                    )
                )
            }
        }
    }

    fun updateTravelItem(item: TravelItem) {
        viewModelScope.launch {
            repository.updateTravelItem(item)
        }
    }

    fun deleteTravelItem(id: Int) {
        viewModelScope.launch {
            repository.deleteTravelItem(id)
        }
    }

    fun updateTravelItemType(id: Int, newType: String) {
        viewModelScope.launch {
            repository.updateTravelItemType(id, newType.trim().lowercase(Locale.ROOT))
        }
    }

    fun updateTravelItemStatus(id: Int, completed: Boolean) {
        viewModelScope.launch {
            repository.updateTravelItemStatus(id, if (completed) "Completed" else "Upcoming")
        }
    }

    fun updateTravelItemDocument(id: Int, documentPath: String, documentMimeType: String, documentName: String) {
        viewModelScope.launch {
            repository.updateTravelItemDocument(id, documentPath, documentMimeType, documentName)
        }
    }

    private fun travelCategoryLabel(type: String): String = when (type.trim().lowercase(Locale.ROOT)) {
        "flight" -> "Flights"
        "train" -> "Trains"
        "bus" -> "Buses"
        "taxi" -> "Taxis"
        "hotel" -> "Hotels"
        else -> "Plans"
    }

    fun addExpense(item: ExpenseItem) {
        val activeId = _activeTripId.value
        if (activeId != -1) {
            val normalizedCurr = CurrencyConverter.normalizeCurrencyCode(item.currency)
                .ifBlank { _homeCurrency.value }
            viewModelScope.launch {
                repository.insertExpense(item.copy(tripId = activeId, currency = normalizedCurr))
            }
        }
    }

    fun deleteExpense(id: Int) {
        viewModelScope.launch {
            repository.deleteExpense(id)
        }
    }

    fun updateExpenseReceipt(id: Int, receiptPath: String, receiptMimeType: String, receiptName: String) {
        viewModelScope.launch {
            repository.updateExpenseReceipt(id, receiptPath, receiptMimeType, receiptName)
        }
    }

    private fun formatExpenseAmountWithConversion(item: ExpenseItem): String {
        val fromCode = CurrencyConverter.normalizeCurrencyCode(item.currency)
            .ifBlank { _homeCurrency.value }
        val homeCode = _homeCurrency.value
        val originalFormatted = "$fromCode ${"%.2f".format(Locale.US, item.amount)}"
        return if (homeCode.isNotBlank() && fromCode != homeCode && CurrencyConverter.canConvert(fromCode, homeCode)) {
            val converted = convertToHomeCurrency(item.amount, fromCode)
            "$originalFormatted (≈ $homeCode ${"%.2f".format(Locale.US, converted)})"
        } else {
            originalFormatted
        }
    }

    fun confirmPendingExpenseWithReceipt(receiptPath: String, receiptMimeType: String, receiptName: String) {
        val pending = _pendingExpenseForReceipt.value ?: return
        viewModelScope.launch {
            val itemWithReceipt = pending.item.copy(
                currency = CurrencyConverter.normalizeCurrencyCode(pending.item.currency).ifBlank { _homeCurrency.value },
                receiptPath = receiptPath,
                receiptMimeType = receiptMimeType,
                receiptName = receiptName
            )
            repository.insertExpense(itemWithReceipt)
            pending.failedDocId?.let { deleteFailedDocument(it) }
            _pendingExpenseForReceipt.value = null
            _scanResult.value = "Success: Logged ${formatExpenseAmountWithConversion(itemWithReceipt)} from \"${itemWithReceipt.merchant}\" (Business + Receipt) via ${pending.modelDisplayName}!"
        }
    }

    fun confirmPendingExpenseAsPersonal() {
        val pending = _pendingExpenseForReceipt.value ?: return
        viewModelScope.launch {
            val personalItem = pending.item.copy(
                currency = CurrencyConverter.normalizeCurrencyCode(pending.item.currency).ifBlank { _homeCurrency.value },
                isWorkRelated = false
            )
            repository.insertExpense(personalItem)
            pending.failedDocId?.let { deleteFailedDocument(it) }
            _pendingExpenseForReceipt.value = null
            _scanResult.value = "Success: Logged ${formatExpenseAmountWithConversion(personalItem)} from \"${personalItem.merchant}\" (Personal) via ${pending.modelDisplayName}!"
        }
    }

    fun dismissPendingExpense() {
        _pendingExpenseForReceipt.value = null
        _scanResult.value = "Cancelled: Business expense requires a receipt to save."
    }

    private fun isTripBusiness(tripId: Int): Boolean {
        return allTrips.value.firstOrNull { it.id == tripId }?.tripType?.equals("Business", ignoreCase = true) == true
    }

    fun clearScanResult() {
        _scanResult.value = null
    }

    fun processScannedText(text: String) {
        val activeId = _activeTripId.value
        if (activeId == -1) {
            _scanResult.value = "Error: Please create or select a trip first."
            return
        }
        if (text.isBlank()) {
            _scanResult.value = "Error: Input text cannot be empty."
            return
        }

        cancelActiveAnalysis()

        activeAnalysisJob = viewModelScope.launch {
            _isProcessing.value = true
            _scanResult.value = null

            try {
                val model = _selectedModel.value
                withTimeout(60_000L) {
                    when (val result = GeminiManager.analyzeDocument(text, model)) {
                        is DocumentResult.Travel -> {
                            repository.insertTravelItem(result.item.copy(tripId = activeId))
                            val category = travelCategoryLabel(result.item.type)
                            _scanResult.value = "Success: Added \"${result.item.title}\" under $category via ${model.displayName}!"
                        }
                        is DocumentResult.Expense -> {
                            val normalizedCurr = CurrencyConverter.normalizeCurrencyCode(result.item.currency)
                                .ifBlank { _homeCurrency.value }
                            val expenseItem = result.item.copy(tripId = activeId, currency = normalizedCurr)
                            if (isTripBusiness(activeId) && expenseItem.isWorkRelated) {
                                _pendingExpenseForReceipt.value = PendingExpenseReceipt(
                                    item = expenseItem,
                                    modelDisplayName = model.displayName
                                )
                            } else {
                                repository.insertExpense(expenseItem)
                                val typeStr = if (expenseItem.isWorkRelated) "Work" else "Personal"
                                _scanResult.value = "Success: Logged ${formatExpenseAmountWithConversion(expenseItem)} from \"${expenseItem.merchant}\" ($typeStr) via ${model.displayName}!"
                            }
                        }
                        is DocumentResult.Error -> {
                            _scanResult.value = "Error: ${result.message}"
                            val snippet = if (text.length > 25) text.take(25) + "..." else text
                            addFailedDocument(
                                name = "Text Scan: \"$snippet\"",
                                type = "TEXT",
                                textContent = text,
                                errorMessage = result.message
                            )
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                _scanResult.value = "Error: Request timed out (60 seconds limit exceeded)."
                val snippet = if (text.length > 25) text.take(25) + "..." else text
                addFailedDocument(
                    name = "Text Scan: \"$snippet\"",
                    type = "TEXT",
                    textContent = text,
                    errorMessage = "Request timed out (60s limit exceeded)"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "Failed to process document"
                _scanResult.value = "Exception: $errMsg"
                val snippet = if (text.length > 25) text.take(25) + "..." else text
                addFailedDocument(
                    name = "Text Scan: \"$snippet\"",
                    type = "TEXT",
                    textContent = text,
                    errorMessage = errMsg
                )
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun processScannedBytes(bytes: ByteArray, mimeType: String, docName: String = "Uploaded Document") {
        val activeId = _activeTripId.value
        if (activeId == -1) {
            _scanResult.value = "Error: Please create or select a trip first."
            return
        }
        if (bytes.isEmpty()) {
            _scanResult.value = "Error: Scanned file is empty."
            return
        }

        cancelActiveAnalysis()

        activeAnalysisJob = viewModelScope.launch {
            _isProcessing.value = true
            _scanResult.value = null

            try {
                val model = _selectedModel.value
                withTimeout(60_000L) {
                    when (val result = GeminiManager.analyzeDocumentBytes(bytes, mimeType, model)) {
                        is DocumentResult.Travel -> {
                            val savedDoc = if (_keepUploadedDocuments.value) {
                                ReceiptStorage.saveBytes(
                                    context = getApplication(),
                                    bytes = bytes,
                                    mimeType = mimeType,
                                    originalName = docName,
                                    subDir = ReceiptStorage.DOCUMENTS_DIR
                                )
                            } else null
                            repository.insertTravelItem(
                                result.item.copy(
                                    tripId = activeId,
                                    documentPath = savedDoc?.path.orEmpty(),
                                    documentMimeType = savedDoc?.mimeType.orEmpty(),
                                    documentName = savedDoc?.name.orEmpty()
                                )
                            )
                            val category = travelCategoryLabel(result.item.type)
                            val docNote = if (savedDoc != null) " + Saved Doc" else ""
                            _scanResult.value = "Success: Added \"${result.item.title}\" under $category$docNote via ${model.displayName}!"
                        }
                        is DocumentResult.Expense -> {
                            val mustKeepReceipt = _keepUploadedDocuments.value ||
                                (isTripBusiness(activeId) && result.item.isWorkRelated)
                            val savedReceipt = if (mustKeepReceipt) {
                                ReceiptStorage.saveBytes(
                                    context = getApplication(),
                                    bytes = bytes,
                                    mimeType = mimeType,
                                    originalName = docName
                                )
                            } else null
                            val normalizedCurr = CurrencyConverter.normalizeCurrencyCode(result.item.currency)
                                .ifBlank { _homeCurrency.value }
                            val expenseWithReceipt = result.item.copy(
                                tripId = activeId,
                                currency = normalizedCurr,
                                receiptPath = savedReceipt?.path.orEmpty(),
                                receiptMimeType = savedReceipt?.mimeType.orEmpty(),
                                receiptName = savedReceipt?.name.orEmpty()
                            )
                            repository.insertExpense(expenseWithReceipt)
                            val typeStr = if (expenseWithReceipt.isWorkRelated) "Work" else "Personal"
                            val receiptNote = if (savedReceipt != null) " + Receipt" else ""
                            _scanResult.value = "Success: Logged ${formatExpenseAmountWithConversion(expenseWithReceipt)} from \"${expenseWithReceipt.merchant}\" ($typeStr$receiptNote) via ${model.displayName}!"
                        }
                        is DocumentResult.Error -> {
                            _scanResult.value = "Error: ${result.message}"
                            addFailedDocument(
                                name = docName,
                                type = "FILE",
                                bytes = bytes,
                                mimeType = mimeType,
                                errorMessage = result.message
                            )
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                _scanResult.value = "Error: Request timed out (60 seconds limit exceeded)."
                addFailedDocument(
                    name = docName,
                    type = "FILE",
                    bytes = bytes,
                    mimeType = mimeType,
                    errorMessage = "Request timed out (60s limit exceeded)"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "Failed to process scanned document"
                _scanResult.value = "Exception: $errMsg"
                addFailedDocument(
                    name = docName,
                    type = "FILE",
                    bytes = bytes,
                    mimeType = mimeType,
                    errorMessage = errMsg
                )
            } finally {
                _isProcessing.value = false
            }
        }
    }

    // --- Failed documents persistence management ---
    private fun loadFailedDocuments() {
        val file = File(getApplication<Application>().filesDir, "failed_documents.json")
        if (!file.exists()) {
            _failedDocuments.value = emptyList()
            return
        }
        try {
            val jsonStr = file.readText()
            val jsonArray = JSONArray(jsonStr)
            val list = mutableListOf<FailedDoc>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(
                    FailedDoc(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        type = obj.getString("type"),
                        textContent = if (obj.has("textContent") && !obj.isNull("textContent")) obj.getString("textContent") else null,
                        filePath = if (obj.has("filePath") && !obj.isNull("filePath")) obj.getString("filePath") else null,
                        mimeType = if (obj.has("mimeType") && !obj.isNull("mimeType")) obj.getString("mimeType") else null,
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        errorMessage = if (obj.has("errorMessage") && !obj.isNull("errorMessage")) obj.getString("errorMessage") else null
                    )
                )
            }
            _failedDocuments.value = list
        } catch (e: Exception) {
            e.printStackTrace()
            _failedDocuments.value = emptyList()
        }
    }

    private fun saveFailedDocumentsList(list: List<FailedDoc>) {
        val file = File(getApplication<Application>().filesDir, "failed_documents.json")
        try {
            val jsonArray = JSONArray()
            for (doc in list) {
                val obj = JSONObject()
                obj.put("id", doc.id)
                obj.put("name", doc.name)
                obj.put("type", doc.type)
                obj.put("textContent", doc.textContent)
                obj.put("filePath", doc.filePath)
                obj.put("mimeType", doc.mimeType)
                obj.put("timestamp", doc.timestamp)
                obj.put("errorMessage", doc.errorMessage)
                jsonArray.put(obj)
            }
            file.writeText(jsonArray.toString())
            _failedDocuments.value = list
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun addFailedDocument(
        name: String,
        type: String,
        textContent: String? = null,
        bytes: ByteArray? = null,
        mimeType: String? = null,
        errorMessage: String? = null
    ) {
        val id = java.util.UUID.randomUUID().toString()
        var filePath: String? = null

        if (bytes != null) {
            try {
                val dir = File(getApplication<Application>().filesDir, "failed_docs")
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                val destFile = File(dir, "doc_$id.bin")
                destFile.writeBytes(bytes)
                filePath = destFile.absolutePath
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        val newDoc = FailedDoc(
            id = id,
            name = name,
            type = type,
            textContent = textContent,
            filePath = filePath,
            mimeType = mimeType,
            timestamp = System.currentTimeMillis(),
            errorMessage = errorMessage
        )

        val currentList = _failedDocuments.value.toMutableList()
        currentList.add(0, newDoc)
        saveFailedDocumentsList(currentList)
    }

    fun deleteFailedDocument(id: String) {
        val currentList = _failedDocuments.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == id }
        if (index != -1) {
            val doc = currentList[index]
            if (doc.filePath != null) {
                try {
                    File(doc.filePath).delete()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            currentList.removeAt(index)
            saveFailedDocumentsList(currentList)
        }
    }

    fun retryFailedDocument(id: String) {
        val doc = _failedDocuments.value.find { it.id == id } ?: return
        
        cancelActiveAnalysis()

        activeAnalysisJob = viewModelScope.launch {
            _isProcessing.value = true
            _scanResult.value = null
            
            val activeId = _activeTripId.value
            if (activeId == -1) {
                _scanResult.value = "Error: Please create or select a trip first."
                _isProcessing.value = false
                return@launch
            }

            try {
                val model = _selectedModel.value
                withTimeout(60_000L) {
                    if (doc.type == "TEXT") {
                        val text = doc.textContent ?: ""
                        when (val result = GeminiManager.analyzeDocument(text, model)) {
                            is DocumentResult.Travel -> {
                                repository.insertTravelItem(result.item.copy(tripId = activeId))
                                val category = travelCategoryLabel(result.item.type)
                                _scanResult.value = "Success: Added \"${result.item.title}\" under $category via ${model.displayName}!"
                                deleteFailedDocument(id)
                            }
                            is DocumentResult.Expense -> {
                                val normalizedCurr = CurrencyConverter.normalizeCurrencyCode(result.item.currency)
                                    .ifBlank { _homeCurrency.value }
                                val expenseItem = result.item.copy(tripId = activeId, currency = normalizedCurr)
                                if (isTripBusiness(activeId) && expenseItem.isWorkRelated) {
                                    _pendingExpenseForReceipt.value = PendingExpenseReceipt(
                                        item = expenseItem,
                                        modelDisplayName = model.displayName,
                                        failedDocId = id
                                    )
                                } else {
                                    repository.insertExpense(expenseItem)
                                    val typeStr = if (expenseItem.isWorkRelated) "Work" else "Personal"
                                    _scanResult.value = "Success: Logged ${formatExpenseAmountWithConversion(expenseItem)} from \"${expenseItem.merchant}\" ($typeStr) via ${model.displayName}!"
                                    deleteFailedDocument(id)
                                }
                            }
                            is DocumentResult.Error -> {
                                _scanResult.value = "Error: ${result.message}"
                                updateFailedDocumentError(id, result.message)
                            }
                        }
                    } else {
                        val filePath = doc.filePath ?: ""
                        val file = File(filePath)
                        if (!file.exists()) {
                            _scanResult.value = "Error: Scanned file no longer exists."
                            _isProcessing.value = false
                            return@withTimeout
                        }
                        val bytes = file.readBytes()
                        val mime = doc.mimeType ?: "image/jpeg"
                        when (val result = GeminiManager.analyzeDocumentBytes(bytes, mime, model)) {
                            is DocumentResult.Travel -> {
                                val savedDoc = if (_keepUploadedDocuments.value) {
                                    ReceiptStorage.saveBytes(
                                        context = getApplication(),
                                        bytes = bytes,
                                        mimeType = mime,
                                        originalName = doc.name,
                                        subDir = ReceiptStorage.DOCUMENTS_DIR
                                    )
                                } else null
                                repository.insertTravelItem(
                                    result.item.copy(
                                        tripId = activeId,
                                        documentPath = savedDoc?.path.orEmpty(),
                                        documentMimeType = savedDoc?.mimeType.orEmpty(),
                                        documentName = savedDoc?.name.orEmpty()
                                    )
                                )
                                val category = travelCategoryLabel(result.item.type)
                                val docNote = if (savedDoc != null) " + Saved Doc" else ""
                                _scanResult.value = "Success: Added \"${result.item.title}\" under $category$docNote via ${model.displayName}!"
                                deleteFailedDocument(id)
                            }
                            is DocumentResult.Expense -> {
                                val mustKeepReceipt = _keepUploadedDocuments.value ||
                                    (isTripBusiness(activeId) && result.item.isWorkRelated)
                                val savedReceipt = if (mustKeepReceipt) {
                                    ReceiptStorage.saveBytes(
                                        context = getApplication(),
                                        bytes = bytes,
                                        mimeType = mime,
                                        originalName = doc.name
                                    )
                                } else null
                                val normalizedCurr = CurrencyConverter.normalizeCurrencyCode(result.item.currency)
                                    .ifBlank { _homeCurrency.value }
                                val expenseWithReceipt = result.item.copy(
                                    tripId = activeId,
                                    currency = normalizedCurr,
                                    receiptPath = savedReceipt?.path.orEmpty(),
                                    receiptMimeType = savedReceipt?.mimeType.orEmpty(),
                                    receiptName = savedReceipt?.name.orEmpty()
                                )
                                repository.insertExpense(expenseWithReceipt)
                                val typeStr = if (expenseWithReceipt.isWorkRelated) "Work" else "Personal"
                                val receiptNote = if (savedReceipt != null) " + Receipt" else ""
                                _scanResult.value = "Success: Logged ${formatExpenseAmountWithConversion(expenseWithReceipt)} from \"${expenseWithReceipt.merchant}\" ($typeStr$receiptNote) via ${model.displayName}!"
                                deleteFailedDocument(id)
                            }
                            is DocumentResult.Error -> {
                                _scanResult.value = "Error: ${result.message}"
                                updateFailedDocumentError(id, result.message)
                            }
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                val errorMsg = "Request timed out (60 seconds limit exceeded)."
                _scanResult.value = "Error: $errorMsg"
                updateFailedDocumentError(id, errorMsg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errorMsg = e.localizedMessage ?: "Failed to process document"
                _scanResult.value = "Exception: $errorMsg"
                updateFailedDocumentError(id, errorMsg)
            } finally {
                _isProcessing.value = false
            }
        }
    }

    private fun updateFailedDocumentError(id: String, errorMessage: String) {
        val currentList = _failedDocuments.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == id }
        if (index != -1) {
            currentList[index] = currentList[index].copy(errorMessage = errorMessage)
            saveFailedDocumentsList(currentList)
        }
    }

    // --- Currency Conversion Helpers ---
    fun convertToHomeCurrency(amount: Double, fromCurrency: String): Double {
        return CurrencyConverter.convert(amount, fromCurrency, homeCurrency.value)
    }

    fun canConvertToHomeCurrency(fromCurrency: String): Boolean {
        return CurrencyConverter.canConvert(fromCurrency, homeCurrency.value)
    }

    // --- High-Quality Mock Preset Texts for Testing ---
    val presets = listOf(
        MockPreset(
            title = "Flight Ticket (JFK -> Tokyo)",
            category = "Flight",
            rawText = """
                Subject: Flight Confirmation - JFK to NRT - Booking Code: AX93L2
                Dear Traveler,
                Here is your itinerary:
                Flight: NH11 (All Nippon Airways)
                Departure: New York JFK - Jun 28, 2026, 11:30 AM
                Arrival: Tokyo Narita NRT - Jun 29, 2026, 3:00 PM
                Seat: 22K (Window)
                Status: Confirmed
            """.trimIndent()
        ),
        MockPreset(
            title = "Train Ticket (Tokyo -> Kyoto)",
            category = "Train",
            rawText = """
                Shinkansen E-Ticket Confirmation
                Booking Reference: JR-849201
                Train: Nozomi 27 (JR Central)
                Departure: Tokyo Station - Jun 30, 2026, 10:00 AM (Track 16)
                Arrival: Kyoto Station - Jun 30, 2026, 12:15 PM
                Car: 7 • Seat: 12E (Reserved)
            """.trimIndent()
        ),
        MockPreset(
            title = "Express Bus (Airport -> City)",
            category = "Bus",
            rawText = """
                Airport Limousine Bus Reservation
                Ticket Ref: BUS-77319
                Route: Narita Terminal 1 -> Shinjuku Expressway Bus Terminal
                Departure: Jun 29, 2026, 4:10 PM
                Seat: 4A • Bay 12
            """.trimIndent()
        ),
        MockPreset(
            title = "Airport Taxi Booking",
            category = "Taxi",
            rawText = """
                MK Taxi Airport Transfer Confirmation
                Booking Reference: MK-55190
                Pickup: Haneda Airport Arrivals Gate - Jul 05, 2026, 9:15 AM
                Dropoff: Park Hyatt Tokyo
                Vehicle: Sedan (Confirmed)
            """.trimIndent()
        ),
        MockPreset(
            title = "Hotel Booking (Shinjuku)",
            category = "Hotel",
            rawText = """
                Hotel Gracery Shinjuku Confirmation
                Booking ID: 9811234
                Check-in: Jun 29, 2026, 3:00 PM
                Check-out: Jul 05, 2026, 11:00 AM
                Address: 1-19-1 Kabukicho, Shinjuku, Tokyo
                Room Type: Standard Double, Non-Smoking
                Total Price: 112,000 JPY
            """.trimIndent()
        ),
        MockPreset(
            title = "Taxi Fare (Work Expense)",
            category = "Work Expense",
            rawText = """
                CAB CO. TOKYO
                DATE: 2026-06-29 16:30
                TAXI FARE RECEIPT
                FROM: NARITA AIRPORT
                TO: SHINJUKU GRACERY HOTEL
                FARE: 25,000 JPY
                CARD TRANSACTION: APPROVED
                BUSINESS PURPOSE: Airport Transfer
                THANK YOU FOR YOUR PATRONAGE!
            """.trimIndent()
        ),
        MockPreset(
            title = "Dinner Bill (Personal)",
            category = "Personal Expense",
            rawText = """
                ICHIRAN SHINJUKU
                STORE #042
                DATE: 2026-06-29 20:15
                1x TONKOTSU RAMEN   - 980 JPY
                1x KAEDAMA (REFILL) - 210 JPY
                1x GYOZA (5 PCS)    - 450 JPY
                TOTAL: 1,640 JPY
                CASH TENDERED
            """.trimIndent()
        )
    )
}

data class MockPreset(
    val title: String,
    val category: String,
    val rawText: String
)
