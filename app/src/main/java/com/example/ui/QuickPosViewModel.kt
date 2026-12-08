package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.QuickPosApplication
import com.example.data.local.BiometricKeyEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseWithItems
import com.example.data.local.TransactionWithItems
import com.example.data.repository.AppSettings
import com.example.data.repository.CartItem
import com.example.data.repository.DashboardSummary
import com.example.data.repository.DiscountType
import com.example.data.repository.PaymentMethod
import com.example.data.repository.ProfitAndLossSummary
import com.example.data.repository.PurchaseItemDraft
import com.example.data.repository.PurchaseStatus
import com.example.data.repository.QuickPosRepository
import com.example.data.repository.TransactionItemDraft
import com.example.util.Formatters
import com.example.util.PosFolderImportCandidate
import com.example.util.ReportRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class QuickPosViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as QuickPosApplication
    private val repoFlow = app.repositoryFlow

    private fun repo(): QuickPosRepository = app.repository

    val settings: StateFlow<AppSettings> = repoFlow
        .flatMapLatest { it?.settingsFlow ?: flowOf(AppSettings()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val products: StateFlow<List<ProductEntity>> = repoFlow
        .flatMapLatest { it?.productsFlow ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = repoFlow
        .flatMapLatest { it?.customersFlow ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val transactions: StateFlow<List<TransactionWithItems>> = repoFlow
        .flatMapLatest { it?.transactionsFlow ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val purchases: StateFlow<List<PurchaseWithItems>> = repoFlow
        .flatMapLatest { it?.purchasesFlow ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repoFlow
        .flatMapLatest { it?.expensesFlow ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val biometricKeys: StateFlow<List<BiometricKeyEntity>> = repoFlow
        .flatMapLatest { it?.biometricKeysFlow ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dashboardSummary: StateFlow<DashboardSummary> = repoFlow
        .flatMapLatest { it?.dashboardSummaryFlow ?: flowOf(DashboardSummary()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardSummary())

    // Lock Screen State
    private val _isLocked = MutableStateFlow(true)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _lockChecked = MutableStateFlow(false)
    val lockChecked: StateFlow<Boolean> = _lockChecked.asStateFlow()

    private val _lockError = MutableStateFlow<String?>(null)
    val lockError: StateFlow<String?> = _lockError.asStateFlow()

    // POS Cart State
    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    private val _selectedCustomerId = MutableStateFlow<String?>(null)
    val selectedCustomerId: StateFlow<String?> = _selectedCustomerId.asStateFlow()

    private val _discountType = MutableStateFlow(DiscountType.FIXED)
    val discountType: StateFlow<DiscountType> = _discountType.asStateFlow()

    private val _discountInput = MutableStateFlow("")
    val discountInput: StateFlow<String> = _discountInput.asStateFlow()

    private val _selectedPaymentMethod = MutableStateFlow(PaymentMethod.CASH)
    val selectedPaymentMethod: StateFlow<PaymentMethod> = _selectedPaymentMethod.asStateFlow()

    private val _completedReceipt = MutableStateFlow<TransactionWithItems?>(null)
    val completedReceipt: StateFlow<TransactionWithItems?> = _completedReceipt.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private val _importFolderCandidates = MutableStateFlow<Pair<Uri, List<PosFolderImportCandidate>>?>(null)
    val importFolderCandidates: StateFlow<Pair<Uri, List<PosFolderImportCandidate>>?> = _importFolderCandidates.asStateFlow()

    private var posSyncJob: Job? = null

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                app.ensureInitializedAndPosFolderSynced()
                val protected = repo().isPasswordProtected()
                _isLocked.value = protected
                _lockChecked.value = true
            }
        }
        viewModelScope.launch {
            repoFlow
                .flatMapLatest { repo -> repo?.productsFlow ?: emptyFlow() }
                .collect { catalog ->
                    val byId = catalog.associateBy { it.id }
                    _cartItems.update { current ->
                        if (current.isEmpty()) current
                        else current.mapNotNull { item ->
                            val live = byId[item.productId] ?: return@mapNotNull null
                            if (live.stockQty <= 0.0) return@mapNotNull null
                            item.copy(
                                name = live.name,
                                sku = live.sku,
                                unitCost = live.costPrice,
                                maxStock = live.stockQty,
                                qty = item.qty.coerceAtMost(live.stockQty),
                                imagePath = live.imagePath
                            )
                        }
                    }
                }
        }
    }

    fun showMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }

    fun ensurePosFolderSyncedOnResume() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                app.ensureInitializedAndPosFolderSynced()
            }
        }
    }

    private fun schedulePosFolderAutoSync() {
        posSyncJob?.cancel()
        posSyncJob = viewModelScope.launch {
            delay(1_200L)
            withContext(Dispatchers.IO) {
                val savedUri = repo().getPosFolderUri()
                val parsedUri = savedUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                val activeUri = if (savedUri != null && !app.posFolderStorage.isSafTreeAccessible(parsedUri)) {
                    repo().updatePosFolderUri(null)
                    null
                } else {
                    savedUri
                }
                app.backupManager.syncBackupToPosFolder(app.database, app.posFolderStorage, activeUri)
            }
        }
    }

    // --- Lock Screen Actions ---

    fun unlockWithPassword(password: String) {
        viewModelScope.launch {
            val valid = withContext(Dispatchers.IO) {
                repo().verifyAppPassword(password)
            }
            if (valid) {
                _lockError.value = null
                _isLocked.value = false
            } else {
                _lockError.value = "Incorrect password. Please try again."
            }
        }
    }

    fun unlockViaBiometric() {
        _lockError.value = null
        _isLocked.value = false
    }

    fun lockTerminalIfProtected() {
        viewModelScope.launch {
            val protected = withContext(Dispatchers.IO) { repo().isPasswordProtected() }
            if (protected) {
                _lockError.value = null
                _isLocked.value = true
            }
        }
    }

    // --- POS Cart Actions ---

    fun addProductToCart(product: ProductEntity) {
        if (product.stockQty <= 0.0) {
            showMessage("${product.name} is out of stock")
            return
        }
        _cartItems.update { current ->
            val existing = current.find { it.productId == product.id }
            if (existing != null) {
                if (existing.qty >= product.stockQty - 0.0001) {
                    showMessage("Only ${Formatters.qty(product.stockQty)} left in stock")
                    current
                } else {
                    val nextQty = minOf(existing.qty + 1.0, product.stockQty)
                    if (existing.qty + 1.0 > product.stockQty + 0.0001) {
                        showMessage("Adjusted to max available stock (${Formatters.qty(product.stockQty)})")
                    }
                    current.map {
                        if (it.productId == product.id) it.copy(qty = nextQty, maxStock = product.stockQty)
                        else it
                    }
                }
            } else {
                val initialQty = minOf(1.0, product.stockQty)
                current + CartItem(
                    productId = product.id,
                    name = product.name,
                    sku = product.sku,
                    unitCost = product.costPrice,
                    unitPrice = product.sellingPrice,
                    maxStock = product.stockQty,
                    qty = initialQty,
                    imagePath = product.imagePath
                )
            }
        }
    }

    fun updateCartItemQty(productId: String, newQty: Double) {
        val liveStock = products.value.firstOrNull { it.id == productId }?.stockQty
        _cartItems.update { current ->
            if (newQty <= 0.0) {
                current.filterNot { it.productId == productId }
            } else {
                current.mapNotNull { item ->
                    if (item.productId == productId) {
                        val effectiveMax = (liveStock ?: item.maxStock).coerceAtLeast(0.0)
                        if (effectiveMax <= 0.0) {
                            showMessage("${item.name} is out of stock")
                            null
                        } else {
                            val clamped = newQty.coerceAtMost(effectiveMax)
                            if (newQty > effectiveMax + 0.0001) {
                                showMessage("Max available stock is ${Formatters.qty(effectiveMax)}")
                            }
                            item.copy(qty = clamped, maxStock = effectiveMax)
                        }
                    } else item
                }
            }
        }
    }

    fun updateCartItemPrice(productId: String, newUnitPrice: Double) {
        val cleanPrice = newUnitPrice.coerceAtLeast(0.0)
        _cartItems.update { current ->
            current.map { item ->
                if (item.productId == productId) item.copy(unitPrice = cleanPrice) else item
            }
        }
    }

    fun removeCartItem(productId: String) {
        _cartItems.update { current -> current.filterNot { it.productId == productId } }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _selectedCustomerId.value = null
        _discountType.value = DiscountType.FIXED
        _discountInput.value = ""
        _selectedPaymentMethod.value = PaymentMethod.CASH
    }

    fun selectCustomerForCart(customerId: String?) {
        _selectedCustomerId.value = customerId
    }

    fun setDiscountType(type: DiscountType) {
        _discountType.value = type
    }

    fun setDiscountInput(input: String) {
        _discountInput.value = input
    }

    fun setPaymentMethod(method: PaymentMethod) {
        _selectedPaymentMethod.value = method
    }

    fun checkoutSale(onSuccess: (TransactionWithItems) -> Unit = {}) {
        val items = _cartItems.value
        if (items.isEmpty()) {
            showMessage("Cart is empty")
            return
        }
        val discountVal = _discountInput.value.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val currentSettings = settings.value
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repo().commitSale(
                    cartItems = items,
                    customerId = _selectedCustomerId.value,
                    discountType = _discountType.value,
                    discountValue = discountVal,
                    taxRatePercent = currentSettings.taxRatePercent,
                    paymentMethod = _selectedPaymentMethod.value
                )
            }
            result.onSuccess { txn ->
                clearCart()
                _completedReceipt.value = txn
                schedulePosFolderAutoSync()
                onSuccess(txn)
            }.onFailure { err ->
                showMessage(err.message ?: "Checkout failed")
            }
        }
    }

    fun dismissCompletedReceipt() {
        _completedReceipt.value = null
    }

    // --- Products CRUD ---

    fun saveProduct(
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        costPrice: Double,
        sellingPrice: Double,
        stockQty: Double,
        lowStockThreshold: Double,
        imagePath: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repo().saveProduct(
                    existingId, name, sku, category, costPrice, sellingPrice,
                    stockQty, lowStockThreshold, imagePath
                )
            }
            res.onSuccess {
                showMessage(if (existingId == null) "Product added" else "Product updated")
                schedulePosFolderAutoSync()
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to save product")
            }
        }
    }

    fun deleteProduct(productId: String) {
        _cartItems.update { current -> current.filterNot { it.productId == productId } }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo().deleteProduct(productId) }
            showMessage("Product deleted")
            schedulePosFolderAutoSync()
        }
    }

    fun createCameraTempUri(): Uri {
        return app.imageStorage.createCameraTempUri()
    }

    fun compressAndSaveImage(uri: Uri, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { app.imageStorage.saveCompressedProductImage(uri) }
            res.onSuccess { path -> onResult(path) }
                .onFailure { err ->
                    showMessage(err.message ?: "Failed to process image")
                    onResult(null)
                }
        }
    }

    // --- Customers CRUD ---

    fun saveCustomer(
        existingId: String?,
        name: String,
        phone: String?,
        address: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repo().saveCustomer(existingId, name, phone, address)
            }
            res.onSuccess {
                showMessage(if (existingId == null) "Customer added" else "Customer updated")
                schedulePosFolderAutoSync()
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to save customer")
            }
        }
    }

    fun deleteCustomer(customerId: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo().deleteCustomer(customerId) }
            showMessage("Customer deleted")
            schedulePosFolderAutoSync()
        }
    }

    // --- Transactions Edit / Delete ---

    fun updateTransaction(
        transactionId: String,
        updatedItems: List<TransactionItemDraft>,
        customerId: String?,
        discountType: DiscountType,
        discountValue: Double,
        paymentMethod: PaymentMethod,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repo().updateTransaction(
                    transactionId, updatedItems, customerId, discountType, discountValue, paymentMethod
                )
            }
            res.onSuccess {
                showMessage("Transaction updated & inventory synchronized")
                schedulePosFolderAutoSync()
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to update transaction")
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { repo().deleteTransaction(transactionId) }
            res.onSuccess {
                showMessage("Transaction deleted. Items returned to stock.")
                schedulePosFolderAutoSync()
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to delete transaction")
            }
        }
    }

    // --- Expenses CRUD ---

    fun saveExpense(
        existingId: String?,
        expenseDate: Long,
        description: String,
        category: String,
        amount: Double,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repo().saveExpense(existingId, expenseDate, description, category, amount)
            }
            res.onSuccess {
                showMessage(if (existingId == null) "Expense added" else "Expense updated")
                schedulePosFolderAutoSync()
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to save expense")
            }
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo().deleteExpense(expenseId) }
            showMessage("Expense deleted. P&L updated.")
            schedulePosFolderAutoSync()
        }
    }

    // --- Purchasing CRUD ---

    fun createPurchase(
        supplierName: String,
        status: PurchaseStatus,
        paymentMethod: PaymentMethod,
        items: List<PurchaseItemDraft>,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repo().createPurchase(supplierName, status, paymentMethod, items)
            }
            res.onSuccess {
                showMessage("Purchase order saved")
                schedulePosFolderAutoSync()
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to save purchase")
            }
        }
    }

    fun updatePurchase(
        purchaseId: String,
        supplierName: String,
        status: PurchaseStatus,
        paymentMethod: PaymentMethod,
        items: List<PurchaseItemDraft>,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repo().updatePurchase(purchaseId, supplierName, status, paymentMethod, items)
            }
            res.onSuccess { result ->
                showMessage(result.stockClampedWarning ?: "Purchase order updated")
                schedulePosFolderAutoSync()
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to update purchase")
            }
        }
    }

    fun deletePurchase(purchaseId: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { repo().deletePurchase(purchaseId) }
            res.onSuccess { result ->
                showMessage(result.stockClampedWarning ?: "Purchase order deleted & stock synced")
                schedulePosFolderAutoSync()
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to delete purchase")
            }
        }
    }

    // --- P&L Computation ---

    fun computeProfitAndLoss(startMillis: Long, endMillis: Long): ProfitAndLossSummary {
        return repo().computeProfitAndLoss(
            transactions = transactions.value,
            expenses = expenses.value,
            startMillis = startMillis,
            endMillis = endMillis
        )
    }

    // --- Settings, Security, Backup & Danger Zone ---

    fun changePassword(current: String?, newPassword: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { repo().changeAppPassword(current, newPassword) }
            res.onSuccess {
                showMessage("App password updated")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to change password")
            }
        }
    }

    fun removePassword(current: String?, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { repo().removeAppPassword(current) }
            res.onSuccess {
                _lockError.value = null
                _isLocked.value = false
                showMessage("Password lock removed")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to remove password")
            }
        }
    }

    fun registerBiometricKey(label: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { repo().registerBiometricKey(label) }
            res.onSuccess {
                showMessage("Biometric key '$label' registered")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to register biometric")
            }
        }
    }

    fun deleteBiometricKey(id: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo().deleteBiometricKey(id) }
            showMessage("Biometric key removed")
        }
    }

    fun saveBusinessProfile(name: String, phone: String, address: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { repo().updateBusinessProfile(name, phone, address) }
            res.onSuccess {
                showMessage("Business profile saved")
                schedulePosFolderAutoSync()
            }.onFailure { err -> showMessage(err.message ?: "Failed to save profile") }
        }
    }

    fun saveCurrency(code: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo().updateCurrency(code) }
            showMessage("Currency updated to $code")
            schedulePosFolderAutoSync()
        }
    }

    fun activePosFolderLabel(customUri: String?): String {
        return app.posFolderStorage.describeActivePosFolder(customUri)
    }

    fun syncPosFolderNow() {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val customUri = repo().getPosFolderUri()
                app.backupManager.syncBackupToPosFolder(app.database, app.posFolderStorage, customUri)
            }
            res.onSuccess { path -> showMessage("Synced to $path") }
                .onFailure { err -> showMessage(err.message ?: "POS folder sync failed") }
        }
    }

    fun setCustomPosFolderUri(treeUri: Uri?) {
        viewModelScope.launch {
            if (treeUri != null) {
                runCatching {
                    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    app.contentResolver.takePersistableUriPermission(treeUri, flags)
                }
            }
            val uriStr = treeUri?.toString()
            withContext(Dispatchers.IO) {
                repo().updatePosFolderUri(uriStr)
                app.backupManager.syncBackupToPosFolder(app.database, app.posFolderStorage, uriStr)
            }.onSuccess { path ->
                showMessage("POS folder linked & synced ($path)")
            }.onFailure { err ->
                showMessage(err.message ?: "Updated POS folder")
            }
        }
    }

    fun resetStorageLocation() {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val previousUri = repo().getPosFolderUri()?.let { runCatching { Uri.parse(it) }.getOrNull() }
                if (previousUri != null) {
                    runCatching {
                        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        app.contentResolver.releasePersistableUriPermission(previousUri, flags)
                    }
                }
                repo().updatePosFolderUri(null)
                app.backupManager.syncBackupToPosFolder(app.database, app.posFolderStorage, null)
            }
            res.onSuccess { path ->
                showMessage("Storage location reset to default ($path)")
            }.onFailure { err ->
                showMessage(err.message ?: "Storage location reset to default POS folder")
            }
        }
    }

    fun exportBackup(destinationUri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                app.backupManager.exportBackupToUri(app.database, destinationUri)
            }
            res.onSuccess { showMessage(it) }
                .onFailure { err -> showMessage(err.message ?: "Backup export failed") }
        }
    }

    fun restoreBackup(sourceUri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                app.backupManager.restoreBackupFromUri(
                    sourceUri = sourceUri,
                    onBeforeSwap = { app.closeDatabaseForRestore() },
                    onAfterSwap = { app.reopenDatabaseAfterRestore() }
                )
            }
            res.onSuccess {
                clearCart()
                showMessage("Backup restored successfully")
                schedulePosFolderAutoSync()
            }.onFailure { err -> showMessage(err.message ?: "Backup restore failed") }
        }
    }

    fun inspectDataFolderForImport(treeUri: Uri) {
        viewModelScope.launch {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                app.contentResolver.takePersistableUriPermission(treeUri, flags)
            }
            val candidates = withContext(Dispatchers.IO) {
                app.posFolderStorage.scanFolderForImportCandidates(treeUri)
            }
            when {
                candidates.isEmpty() -> {
                    showMessage("No QuickPOS backup (.zip) or quickpos.db found in selected folder")
                }
                candidates.size == 1 -> {
                    importCandidate(treeUri, candidates.first())
                }
                else -> {
                    _importFolderCandidates.value = treeUri to candidates
                }
            }
        }
    }

    fun importCandidate(folderTreeUri: Uri, candidate: PosFolderImportCandidate) {
        _importFolderCandidates.value = null
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val restoreResult = if (candidate.isRawDb) {
                    val siblingImages = app.posFolderStorage.readSiblingProductImagesFromFolder(folderTreeUri)
                    app.backupManager.restoreRawDatabaseFromUri(
                        dbUri = candidate.uri,
                        siblingImages = siblingImages,
                        onBeforeSwap = { app.closeDatabaseForRestore() },
                        onAfterSwap = { app.reopenDatabaseAfterRestore() }
                    )
                } else {
                    app.backupManager.restoreBackupFromUri(
                        sourceUri = candidate.uri,
                        onBeforeSwap = { app.closeDatabaseForRestore() },
                        onAfterSwap = { app.reopenDatabaseAfterRestore() }
                    )
                }
                if (restoreResult.isSuccess) {
                    val linkedUri = if (app.posFolderStorage.isSafTreeAccessible(folderTreeUri)) {
                        val str = folderTreeUri.toString()
                        repo().updatePosFolderUri(str)
                        str
                    } else {
                        repo().getPosFolderUri()
                    }
                    app.backupManager.syncBackupToPosFolder(app.database, app.posFolderStorage, linkedUri)
                }
                restoreResult
            }
            res.onSuccess {
                clearCart()
                showMessage("Data imported from POS folder successfully")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to import POS data folder")
            }
        }
    }

    fun dismissImportCandidates() {
        _importFolderCandidates.value = null
    }

    fun deleteAllProducts() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo().deleteAllProducts() }
            clearCart()
            showMessage("All products deleted")
            schedulePosFolderAutoSync()
        }
    }

    fun deleteAllTransactions() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo().deleteAllTransactions() }
            showMessage("All transactions deleted")
            schedulePosFolderAutoSync()
        }
    }

    fun deleteAllExpenses() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo().deleteAllExpenses() }
            showMessage("All expenses deleted")
            schedulePosFolderAutoSync()
        }
    }

    // --- Printing & PDF Exports ---

    fun printReceipt(txn: TransactionWithItems) {
        val currentSettings = settings.value
        viewModelScope.launch {
            runCatching {
                val prepared = withContext(Dispatchers.IO) {
                    app.pdfExporter.generateReceiptPdfWithPageCount(txn, currentSettings)
                }
                val jobName = "${currentSettings.businessName} Receipt ${txn.transaction.id}"
                app.pdfExporter.printPreparedPdf(prepared.file, jobName, prepared.pageCount)
            }.onFailure { err ->
                showMessage(err.message ?: "Unable to print receipt")
            }
        }
    }

    fun shareReceiptPdf(txn: TransactionWithItems) {
        val currentSettings = settings.value
        viewModelScope.launch {
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    app.pdfExporter.generateReceiptPdf(txn, currentSettings)
                }
                app.pdfExporter.sharePdfFile(file, "Share Receipt ${txn.transaction.id}").getOrThrow()
            }.onFailure { err ->
                showMessage(err.message ?: "No app available to share or open PDF")
            }
        }
    }

    fun exportReportPdf(
        title: String,
        subtitle: String,
        summaryLines: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<ReportRow>
    ) {
        val currentSettings = settings.value
        viewModelScope.launch {
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    app.pdfExporter.generateTabularReportPdf(
                        title = title,
                        subtitle = subtitle,
                        businessName = currentSettings.businessName,
                        summaryLines = summaryLines,
                        headers = headers,
                        rows = rows,
                        customPosFolderUri = currentSettings.posFolderUri
                    )
                }
                app.pdfExporter.sharePdfFile(file, "Export $title PDF").getOrThrow()
            }.onFailure { err ->
                showMessage(err.message ?: "No app available to share or open PDF")
            }
        }
    }
}
