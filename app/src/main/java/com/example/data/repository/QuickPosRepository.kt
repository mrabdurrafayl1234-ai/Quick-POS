package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppSettingEntity
import com.example.data.local.BiometricKeyEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.PurchaseItemEntity
import com.example.data.local.PurchaseWithItems
import com.example.data.local.QuickPosDatabase
import com.example.data.local.QuickPosSeeder
import com.example.data.local.SettingKeys
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionItemEntity
import com.example.data.local.TransactionWithItems
import com.example.security.PasswordHasher
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID
import kotlin.math.max
import kotlin.random.Random

class QuickPosRepository(
    private val db: QuickPosDatabase,
    private val passwordHasher: PasswordHasher = PasswordHasher()
) {
    private val productDao = db.productDao()
    private val customerDao = db.customerDao()
    private val transactionDao = db.transactionDao()
    private val purchaseDao = db.purchaseDao()
    private val expenseDao = db.expenseDao()
    private val settingsDao = db.settingsDao()

    val productsFlow: Flow<List<ProductEntity>> = productDao.observeAll()
    val customersFlow: Flow<List<CustomerEntity>> = customerDao.observeAll()
    val transactionsFlow: Flow<List<TransactionWithItems>> = transactionDao.observeAllWithItems()
    val purchasesFlow: Flow<List<PurchaseWithItems>> = purchaseDao.observeAllWithItems()
    val expensesFlow: Flow<List<ExpenseEntity>> = expenseDao.observeAll()
    val biometricKeysFlow: Flow<List<BiometricKeyEntity>> = settingsDao.observeBiometricKeys()

    val settingsFlow: Flow<AppSettings> = settingsDao.observeAllSettings().map { list ->
        val map = list.associate { it.key to it.value }
        AppSettings(
            businessName = map[SettingKeys.BUSINESS_NAME] ?: "A.H TRADERS",
            phone = map[SettingKeys.BUSINESS_PHONE] ?: "+92 300 4128890",
            address = map[SettingKeys.BUSINESS_ADDRESS] ?: "Main Grain & Wholesale Market, Block C, Lahore",
            currency = map[SettingKeys.CURRENCY] ?: "PKR",
            taxRatePercent = map[SettingKeys.TAX_RATE_PERCENT]?.toDoubleOrNull() ?: 0.0,
            passwordEnabled = (map[SettingKeys.PASSWORD_ENABLED]?.toBoolean() == true) &&
                !map[SettingKeys.PASSWORD_HASH].isNullOrBlank() &&
                !map[SettingKeys.PASSWORD_SALT].isNullOrBlank(),
            posFolderUri = map[SettingKeys.POS_FOLDER_URI]?.takeIf { it.isNotBlank() }
        )
    }

    val dashboardSummaryFlow: Flow<DashboardSummary> = combine(
        transactionsFlow,
        expensesFlow,
        productsFlow,
        customersFlow
    ) { txns, expenses, products, customers ->
        computeDashboardSummary(txns, expenses, products, customers)
    }

    suspend fun isSeeded(): Boolean {
        return settingsDao.getSetting(SettingKeys.SEEDED_V1) != null
    }

    suspend fun ensureSeededIfNeeded() {
        val seeded = settingsDao.getSetting(SettingKeys.SEEDED_V1)
        val now = System.currentTimeMillis()
        if (seeded == null) {
            db.withTransaction {
                if (settingsDao.getSetting(SettingKeys.SEEDED_V1) != null) return@withTransaction
                settingsDao.upsertSettings(
                    QuickPosSeeder.defaultSettings(passwordHasher) +
                        AppSettingEntity(SettingKeys.SEEDED_IMAGES_V2, "1")
                )
                productDao.upsertAll(QuickPosSeeder.initialProducts(now))
                customerDao.upsertAll(QuickPosSeeder.initialCustomers(now))
                val (txns, txnItems) = QuickPosSeeder.initialTransactions(now)
                txns.forEach { transactionDao.insertTransaction(it) }
                transactionDao.insertItems(txnItems)
                val (purchases, purchaseItems) = QuickPosSeeder.initialPurchases(now)
                purchases.forEach { purchaseDao.insertPurchase(it) }
                purchaseDao.insertItems(purchaseItems)
                expenseDao.upsertAll(QuickPosSeeder.initialExpenses(now))
            }
            return
        }

        val imagesSeeded = settingsDao.getSetting(SettingKeys.SEEDED_IMAGES_V2)
        if (imagesSeeded == null) {
            db.withTransaction {
                if (settingsDao.getSetting(SettingKeys.SEEDED_IMAGES_V2) != null) return@withTransaction
                val defaultsById = QuickPosSeeder.initialProducts(now).associateBy { it.id }
                val existing = productDao.getAll()
                existing.forEach { prod ->
                    if (prod.imagePath == null) {
                        val defaultPath = defaultsById[prod.id]?.imagePath
                        if (defaultPath != null) {
                            productDao.upsert(prod.copy(imagePath = defaultPath))
                        }
                    }
                }
                settingsDao.upsertSetting(AppSettingEntity(SettingKeys.SEEDED_IMAGES_V2, "1"))
            }
        }
    }

    // --- Authentication & Settings ---

    suspend fun verifyAppPassword(password: String): Boolean {
        if (!isPasswordProtected()) return true
        val salt = settingsDao.getSetting(SettingKeys.PASSWORD_SALT) ?: return true
        val hash = settingsDao.getSetting(SettingKeys.PASSWORD_HASH) ?: return true
        return passwordHasher.verifyPassword(password, salt, hash)
    }

    suspend fun isPasswordProtected(): Boolean {
        val enabled = settingsDao.getSetting(SettingKeys.PASSWORD_ENABLED)?.toBoolean() ?: false
        val hasHash = !settingsDao.getSetting(SettingKeys.PASSWORD_HASH).isNullOrBlank() &&
            !settingsDao.getSetting(SettingKeys.PASSWORD_SALT).isNullOrBlank()
        return enabled && hasHash
    }

    suspend fun changeAppPassword(currentPassword: String?, newPassword: String): Result<Unit> {
        if (newPassword.length < 4) {
            return Result.failure(IllegalArgumentException("Password must be at least 4 characters"))
        }
        val currentlyEnabled = isPasswordProtected()
        if (currentlyEnabled) {
            val current = currentPassword.orEmpty()
            if (!verifyAppPassword(current)) {
                return Result.failure(IllegalArgumentException("Current password is incorrect"))
            }
        }
        val (salt, hash) = passwordHasher.hashPassword(newPassword)
        db.withTransaction {
            settingsDao.upsertSettings(
                listOf(
                    AppSettingEntity(SettingKeys.PASSWORD_ENABLED, "true"),
                    AppSettingEntity(SettingKeys.PASSWORD_SALT, salt),
                    AppSettingEntity(SettingKeys.PASSWORD_HASH, hash)
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun removeAppPassword(currentPassword: String?): Result<Unit> {
        val currentlyEnabled = isPasswordProtected()
        if (currentlyEnabled) {
            val current = currentPassword.orEmpty()
            if (current.isEmpty() || !verifyAppPassword(current)) {
                return Result.failure(IllegalArgumentException("Current password is incorrect"))
            }
        }
        db.withTransaction {
            settingsDao.upsertSetting(AppSettingEntity(SettingKeys.PASSWORD_ENABLED, "false"))
            settingsDao.deleteSetting(SettingKeys.PASSWORD_SALT)
            settingsDao.deleteSetting(SettingKeys.PASSWORD_HASH)
        }
        return Result.success(Unit)
    }

    suspend fun registerBiometricKey(label: String): Result<Unit> {
        val cleanLabel = label.trim()
        if (cleanLabel.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter a label for this biometric key"))
        }
        val count = settingsDao.getBiometricCount()
        if (count >= 3) {
            return Result.failure(IllegalStateException("Maximum of 3 biometric keys already registered"))
        }
        settingsDao.insertBiometricKey(
            BiometricKeyEntity(
                id = "bio-${UUID.randomUUID().toString().take(8)}",
                label = cleanLabel,
                createdAt = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    suspend fun deleteBiometricKey(id: String) {
        settingsDao.deleteBiometricKey(id)
    }

    suspend fun updateBusinessProfile(name: String, phone: String, address: String): Result<Unit> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Business Name is required"))
        }
        db.withTransaction {
            settingsDao.upsertSettings(
                listOf(
                    AppSettingEntity(SettingKeys.BUSINESS_NAME, cleanName),
                    AppSettingEntity(SettingKeys.BUSINESS_PHONE, phone.trim()),
                    AppSettingEntity(SettingKeys.BUSINESS_ADDRESS, address.trim())
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun updateCurrency(currencyCode: String) {
        settingsDao.upsertSetting(AppSettingEntity(SettingKeys.CURRENCY, currencyCode))
    }

    suspend fun updatePosFolderUri(uri: String?) {
        if (uri.isNullOrBlank()) {
            settingsDao.deleteSetting(SettingKeys.POS_FOLDER_URI)
        } else {
            settingsDao.upsertSetting(AppSettingEntity(SettingKeys.POS_FOLDER_URI, uri))
        }
    }

    suspend fun getPosFolderUri(): String? {
        return settingsDao.getSetting(SettingKeys.POS_FOLDER_URI)?.takeIf { it.isNotBlank() }
    }

    // --- Products CRUD ---

    suspend fun saveProduct(
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        costPrice: Double,
        sellingPrice: Double,
        stockQty: Double,
        lowStockThreshold: Double = 10.0,
        imagePath: String? = null
    ): Result<ProductEntity> {
        val cleanName = name.trim()
        val cleanSku = sku.trim()
        val cleanCategory = category.trim().ifEmpty { "General" }
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Product name is required"))
        if (cleanSku.isEmpty()) return Result.failure(IllegalArgumentException("SKU is required"))
        if (costPrice < 0 || sellingPrice < 0 || stockQty < 0) {
            return Result.failure(IllegalArgumentException("Prices and stock cannot be negative"))
        }

        return try {
            val duplicateSku = productDao.getBySku(cleanSku)
            if (duplicateSku != null && duplicateSku.id != existingId) {
                return Result.failure(IllegalArgumentException("A product with SKU '$cleanSku' already exists"))
            }

            val entity = ProductEntity(
                id = existingId ?: "prd-${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                sku = cleanSku,
                category = cleanCategory,
                costPrice = costPrice,
                sellingPrice = sellingPrice,
                stockQty = stockQty,
                lowStockThreshold = lowStockThreshold.coerceAtLeast(0.0),
                imagePath = imagePath,
                updatedAt = System.currentTimeMillis()
            )
            productDao.upsert(entity)
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String) {
        productDao.deleteById(productId)
    }

    // --- Customers CRUD ---

    suspend fun saveCustomer(
        existingId: String?,
        name: String,
        phone: String?,
        address: String?
    ): Result<CustomerEntity> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Customer name is required"))
        return try {
            val now = System.currentTimeMillis()
            val existing = if (existingId != null) customerDao.getById(existingId) else null
            val entity = CustomerEntity(
                id = existingId ?: "cust-${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                address = address?.trim()?.takeIf { it.isNotEmpty() },
                ordersCount = existing?.ordersCount ?: 0,
                totalSpent = existing?.totalSpent ?: 0.0,
                updatedAt = now
            )
            customerDao.upsert(entity)
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(customerId: String) {
        customerDao.deleteById(customerId)
    }

    // --- Transactions Atomic Sync (Create / Edit / Delete) ---

    suspend fun commitSale(
        cartItems: List<CartItem>,
        customerId: String?,
        discountType: DiscountType,
        discountValue: Double,
        taxRatePercent: Double,
        paymentMethod: PaymentMethod
    ): Result<TransactionWithItems> {
        if (cartItems.isEmpty()) {
            return Result.failure(IllegalArgumentException("Cart is empty"))
        }

        val now = System.currentTimeMillis()
        val txnId = generateTransactionId()

        return try {
            val result = db.withTransaction {
                val customer = if (customerId != null) customerDao.getById(customerId) else null
                val customerSnapshot = customer?.name ?: "Walk-in"

                var subtotal = 0.0
                var totalCost = 0.0
                val itemEntities = mutableListOf<TransactionItemEntity>()

                for (item in cartItems) {
                    if (item.qty <= 0.0) {
                        throw IllegalArgumentException("Quantity for ${item.name} must be greater than zero")
                    }
                    val dbProduct = productDao.getById(item.productId)
                        ?: throw IllegalArgumentException("${item.name} is no longer available in catalog")
                    if (item.qty > dbProduct.stockQty + 0.0001) {
                        throw IllegalArgumentException(
                            "Insufficient stock for ${dbProduct.name} (${Formatters.qty(dbProduct.stockQty)} available)"
                        )
                    }
                    val unitCost = dbProduct.costPrice
                    val unitPrice = item.unitPrice
                    subtotal += unitPrice * item.qty
                    totalCost += unitCost * item.qty

                    val newStock = max(0.0, dbProduct.stockQty - item.qty)
                    productDao.updateStock(dbProduct.id, newStock, now)

                    itemEntities += TransactionItemEntity(
                        id = "ti-${UUID.randomUUID().toString().take(10)}",
                        transactionId = txnId,
                        productId = dbProduct.id,
                        productNameSnapshot = item.name,
                        skuSnapshot = item.sku,
                        qty = item.qty,
                        unitCost = unitCost,
                        unitPrice = unitPrice
                    )
                }

                val cleanDiscountVal = discountValue.coerceAtLeast(0.0)
                val discountAmount = when (discountType) {
                    DiscountType.FIXED -> cleanDiscountVal.coerceAtMost(subtotal)
                    DiscountType.PERCENT -> (subtotal * (cleanDiscountVal.coerceAtMost(100.0) / 100.0))
                }
                val discountedSubtotal = (subtotal - discountAmount).coerceAtLeast(0.0)
                val taxAmount = discountedSubtotal * (taxRatePercent.coerceAtLeast(0.0) / 100.0)
                val totalAmount = discountedSubtotal + taxAmount
                val profit = totalAmount - totalCost

                val txnEntity = TransactionEntity(
                    id = txnId,
                    customerId = customer?.id,
                    customerNameSnapshot = customerSnapshot,
                    subtotal = subtotal,
                    discountType = discountType.storageValue,
                    discountValue = cleanDiscountVal,
                    discountAmount = discountAmount,
                    taxAmount = taxAmount,
                    totalAmount = totalAmount,
                    totalCost = totalCost,
                    profit = profit,
                    paymentMethod = paymentMethod.label,
                    status = "completed",
                    createdAt = now
                )

                transactionDao.insertTransaction(txnEntity)
                transactionDao.insertItems(itemEntities)

                if (customer != null) {
                    customerDao.updateStats(
                        id = customer.id,
                        ordersCount = customer.ordersCount + 1,
                        totalSpent = customer.totalSpent + totalAmount,
                        updatedAt = now
                    )
                }

                TransactionWithItems(txnEntity, itemEntities)
            }

            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        transactionId: String,
        updatedItems: List<TransactionItemDraft>,
        customerId: String?,
        discountType: DiscountType,
        discountValue: Double,
        paymentMethod: PaymentMethod
    ): Result<TransactionWithItems> {
        if (updatedItems.isEmpty()) {
            return Result.failure(IllegalArgumentException("Transaction must contain at least one item"))
        }

        val now = System.currentTimeMillis()
        return try {
            val updated = db.withTransaction {
                val existing = transactionDao.getWithItemsById(transactionId)
                    ?: throw IllegalArgumentException("Transaction not found")
                val oldTxn = existing.transaction

                // Compute old vs new quantities per productId for atomic stock delta
                val oldQtyByProduct = existing.items
                    .filter { it.productId != null }
                    .groupBy { it.productId!! }
                    .mapValues { (_, items) -> items.sumOf { it.qty } }

                val newQtyByProduct = updatedItems
                    .filter { it.productId != null }
                    .groupBy { it.productId!! }
                    .mapValues { (_, items) -> items.sumOf { it.qty } }

                val allProductIds = oldQtyByProduct.keys + newQtyByProduct.keys
                for (pid in allProductIds) {
                    val oldQty = oldQtyByProduct[pid] ?: 0.0
                    val newQty = newQtyByProduct[pid] ?: 0.0
                    val deltaQty = newQty - oldQty // positive means more sold => reduce stock
                    if (deltaQty != 0.0) {
                        val prod = productDao.getById(pid)
                        if (prod != null) {
                            if (deltaQty > prod.stockQty + 0.0001) {
                                throw IllegalArgumentException(
                                    "Insufficient stock for ${prod.name} (${Formatters.qty(prod.stockQty)} additional available)"
                                )
                            }
                            val adjustedStock = max(0.0, prod.stockQty - deltaQty)
                            productDao.updateStock(pid, adjustedStock, now)
                        } else if (deltaQty > 0.0) {
                            throw IllegalArgumentException("Cannot increase quantity for a deleted product")
                        }
                    }
                }

            var subtotal = 0.0
            var totalCost = 0.0
            val newItemEntities = updatedItems.map { draft ->
                subtotal += draft.unitPrice * draft.qty
                totalCost += draft.unitCost * draft.qty
                TransactionItemEntity(
                    id = "ti-${UUID.randomUUID().toString().take(10)}",
                    transactionId = transactionId,
                    productId = draft.productId,
                    productNameSnapshot = draft.productNameSnapshot,
                    skuSnapshot = draft.skuSnapshot,
                    qty = draft.qty,
                    unitCost = draft.unitCost,
                    unitPrice = draft.unitPrice
                )
            }

            val cleanDiscountVal = discountValue.coerceAtLeast(0.0)
            val discountAmount = when (discountType) {
                DiscountType.FIXED -> cleanDiscountVal.coerceAtMost(subtotal)
                DiscountType.PERCENT -> subtotal * (cleanDiscountVal.coerceAtMost(100.0) / 100.0)
            }
            val taxRatio = if (oldTxn.subtotal - oldTxn.discountAmount > 0.0) {
                oldTxn.taxAmount / (oldTxn.subtotal - oldTxn.discountAmount)
            } else 0.0
            val discountedSubtotal = (subtotal - discountAmount).coerceAtLeast(0.0)
            val taxAmount = discountedSubtotal * taxRatio
            val totalAmount = discountedSubtotal + taxAmount
            val profit = totalAmount - totalCost

            val newCustomer = if (customerId != null) customerDao.getById(customerId) else null
            val customerSnapshot = newCustomer?.name ?: "Walk-in"

            // Sync customer spend & order count
            if (oldTxn.customerId == newCustomer?.id) {
                if (newCustomer != null) {
                    val deltaTotal = totalAmount - oldTxn.totalAmount
                    customerDao.updateStats(
                        id = newCustomer.id,
                        ordersCount = newCustomer.ordersCount,
                        totalSpent = max(0.0, newCustomer.totalSpent + deltaTotal),
                        updatedAt = now
                    )
                }
            } else {
                if (oldTxn.customerId != null) {
                    customerDao.getById(oldTxn.customerId)?.let { oldCust ->
                        customerDao.updateStats(
                            id = oldCust.id,
                            ordersCount = max(0, oldCust.ordersCount - 1),
                            totalSpent = max(0.0, oldCust.totalSpent - oldTxn.totalAmount),
                            updatedAt = now
                        )
                    }
                }
                if (newCustomer != null) {
                    customerDao.updateStats(
                        id = newCustomer.id,
                        ordersCount = newCustomer.ordersCount + 1,
                        totalSpent = newCustomer.totalSpent + totalAmount,
                        updatedAt = now
                    )
                }
            }

            val updatedEntity = oldTxn.copy(
                customerId = newCustomer?.id,
                customerNameSnapshot = customerSnapshot,
                subtotal = subtotal,
                discountType = discountType.storageValue,
                discountValue = cleanDiscountVal,
                discountAmount = discountAmount,
                taxAmount = taxAmount,
                totalAmount = totalAmount,
                totalCost = totalCost,
                profit = profit,
                paymentMethod = paymentMethod.label
            )

            transactionDao.updateTransaction(updatedEntity)
            transactionDao.deleteItemsByTransactionId(transactionId)
            transactionDao.insertItems(newItemEntities)
            TransactionWithItems(updatedEntity, newItemEntities)
        }

            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> {
        val now = System.currentTimeMillis()
        return try {
            db.withTransaction {
                val existing = transactionDao.getWithItemsById(transactionId) ?: return@withTransaction
                val txn = existing.transaction

                // Restore sold quantities back into products.stock_qty (gracefully skipping deleted products)
                for (item in existing.items) {
                    val pid = item.productId ?: continue
                    val prod = productDao.getById(pid) ?: continue
                    productDao.updateStock(pid, prod.stockQty + item.qty, now)
                }

                // Roll back customer orders_count (-1) and total_spent (-totalAmount)
                val cid = txn.customerId
                if (cid != null) {
                    customerDao.getById(cid)?.let { cust ->
                        customerDao.updateStats(
                            id = cid,
                            ordersCount = max(0, cust.ordersCount - 1),
                            totalSpent = max(0.0, cust.totalSpent - txn.totalAmount),
                            updatedAt = now
                        )
                    }
                }

                transactionDao.deleteById(transactionId)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Expenses Atomic Sync ---

    suspend fun saveExpense(
        existingId: String?,
        expenseDate: Long,
        description: String,
        category: String,
        amount: Double
    ): Result<ExpenseEntity> {
        val cleanDesc = description.trim()
        val cleanCat = category.trim().ifEmpty { "General" }
        if (cleanDesc.isEmpty()) return Result.failure(IllegalArgumentException("Description is required"))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero"))

        return try {
            val now = System.currentTimeMillis()
            val existing = if (existingId != null) expenseDao.getById(existingId) else null
            val entity = ExpenseEntity(
                id = existingId ?: "exp-${UUID.randomUUID().toString().take(8)}",
                expenseDate = expenseDate,
                description = cleanDesc,
                category = cleanCat,
                amount = amount,
                createdAt = existing?.createdAt ?: now
            )
            expenseDao.upsert(entity)
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String) {
        expenseDao.deleteById(expenseId)
    }

    // --- Purchasing Atomic Sync ---

    suspend fun createPurchase(
        supplierName: String,
        status: PurchaseStatus,
        paymentMethod: PaymentMethod,
        items: List<PurchaseItemDraft>
    ): Result<PurchaseMutationResult> {
        val cleanSupplier = supplierName.trim()
        if (cleanSupplier.isEmpty()) return Result.failure(IllegalArgumentException("Supplier name is required"))
        if (items.isEmpty()) return Result.failure(IllegalArgumentException("Add at least one item"))

        val now = System.currentTimeMillis()
        val purchaseId = "PUR-${(10000..99999).random()}"

        return try {
            db.withTransaction {
                val totalAmount = items.sumOf { it.qty * it.unitCost }
                val purchase = PurchaseEntity(
                    id = purchaseId,
                    supplierName = cleanSupplier,
                    status = status.storageValue,
                    paymentMethod = paymentMethod.label,
                    totalAmount = totalAmount,
                    createdAt = now
                )
                val purchaseItems = items.map { draft ->
                    PurchaseItemEntity(
                        id = "pi-${UUID.randomUUID().toString().take(8)}",
                        purchaseId = purchaseId,
                        productId = draft.productId,
                        productNameSnapshot = draft.productNameSnapshot,
                        qty = draft.qty,
                        unitCost = draft.unitCost
                    )
                }
                purchaseDao.insertPurchase(purchase)
                purchaseDao.insertItems(purchaseItems)

                if (status == PurchaseStatus.RECEIVED) {
                    for (draft in items) {
                        val pid = draft.productId ?: continue
                        val prod = productDao.getById(pid) ?: continue
                        productDao.updateStock(pid, prod.stockQty + draft.qty, now)
                    }
                }
            }
            Result.success(PurchaseMutationResult(purchaseId))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePurchase(
        purchaseId: String,
        supplierName: String,
        newStatus: PurchaseStatus,
        paymentMethod: PaymentMethod,
        newItems: List<PurchaseItemDraft>
    ): Result<PurchaseMutationResult> {
        val cleanSupplier = supplierName.trim()
        if (cleanSupplier.isEmpty()) return Result.failure(IllegalArgumentException("Supplier name is required"))
        if (newItems.isEmpty()) return Result.failure(IllegalArgumentException("Add at least one item"))

        val now = System.currentTimeMillis()
        val clampedProductNames = mutableListOf<String>()

        return try {
            db.withTransaction {
                val existing = purchaseDao.getWithItemsById(purchaseId)
                    ?: throw IllegalArgumentException("Purchase order not found")
                val oldStatus = PurchaseStatus.fromStorage(existing.purchase.status)

                val oldAddedByProduct = if (oldStatus == PurchaseStatus.RECEIVED) {
                    existing.items.filter { it.productId != null }
                        .groupBy { it.productId!! }
                        .mapValues { (_, list) -> list.sumOf { it.qty } }
                } else emptyMap()

                val newAddedByProduct = if (newStatus == PurchaseStatus.RECEIVED) {
                    newItems.filter { it.productId != null }
                        .groupBy { it.productId!! }
                        .mapValues { (_, list) -> list.sumOf { it.qty } }
                } else emptyMap()

                val allPids = oldAddedByProduct.keys + newAddedByProduct.keys
                for (pid in allPids) {
                    val oldAdded = oldAddedByProduct[pid] ?: 0.0
                    val newAdded = newAddedByProduct[pid] ?: 0.0
                    val delta = newAdded - oldAdded
                    if (delta != 0.0) {
                        val prod = productDao.getById(pid)
                        if (prod != null) {
                            val rawNewStock = prod.stockQty + delta
                            if (rawNewStock < 0.0) {
                                clampedProductNames += prod.name
                            }
                            productDao.updateStock(pid, max(0.0, rawNewStock), now)
                        }
                    }
                }

                val totalAmount = newItems.sumOf { it.qty * it.unitCost }
                val updatedPurchase = existing.purchase.copy(
                    supplierName = cleanSupplier,
                    status = newStatus.storageValue,
                    paymentMethod = paymentMethod.label,
                    totalAmount = totalAmount
                )
                val updatedItemEntities = newItems.map { draft ->
                    PurchaseItemEntity(
                        id = "pi-${UUID.randomUUID().toString().take(8)}",
                        purchaseId = purchaseId,
                        productId = draft.productId,
                        productNameSnapshot = draft.productNameSnapshot,
                        qty = draft.qty,
                        unitCost = draft.unitCost
                    )
                }
                purchaseDao.updatePurchase(updatedPurchase)
                purchaseDao.deleteItemsByPurchaseId(purchaseId)
                purchaseDao.insertItems(updatedItemEntities)
            }

            val warning = if (clampedProductNames.isNotEmpty()) {
                "Stock clamped at 0 for ${clampedProductNames.distinct().joinToString(", ")} because units were already sold."
            } else null

            Result.success(PurchaseMutationResult(purchaseId, warning))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePurchase(purchaseId: String): Result<PurchaseMutationResult> {
        val now = System.currentTimeMillis()
        val clampedProductNames = mutableListOf<String>()

        return try {
            db.withTransaction {
                val existing = purchaseDao.getWithItemsById(purchaseId) ?: return@withTransaction
                val status = PurchaseStatus.fromStorage(existing.purchase.status)
                if (status == PurchaseStatus.RECEIVED) {
                    for (item in existing.items) {
                        val pid = item.productId ?: continue
                        val prod = productDao.getById(pid) ?: continue
                        val rawStock = prod.stockQty - item.qty
                        if (rawStock < 0.0) {
                            clampedProductNames += prod.name
                        }
                        productDao.updateStock(pid, max(0.0, rawStock), now)
                    }
                }
                purchaseDao.deleteById(purchaseId)
            }

            val warning = if (clampedProductNames.isNotEmpty()) {
                "Stock clamped at 0 for ${clampedProductNames.distinct().joinToString(", ")} because some units were already sold."
            } else null
            Result.success(PurchaseMutationResult(purchaseId, warning))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Danger Zone ---

    suspend fun deleteAllProducts() {
        db.withTransaction {
            productDao.deleteAll()
        }
    }

    suspend fun deleteAllTransactions() {
        val now = System.currentTimeMillis()
        db.withTransaction {
            transactionDao.deleteAll()
            customerDao.resetAllStats(now)
        }
    }

    suspend fun deleteAllExpenses() {
        db.withTransaction {
            expenseDao.deleteAll()
        }
    }

    // --- Analytics Calculations ---

    fun computeProfitAndLoss(
        transactions: List<TransactionWithItems>,
        expenses: List<ExpenseEntity>,
        startMillis: Long,
        endMillis: Long
    ): ProfitAndLossSummary {
        val filteredTxns = transactions
            .map { it.transaction }
            .filter { it.createdAt in startMillis..endMillis }
        val filteredExpenses = expenses.filter { it.expenseDate in startMillis..endMillis }

        val totalRevenue = filteredTxns.sumOf { it.totalAmount }
        val totalCogs = filteredTxns.sumOf { it.totalCost }
        val grossProfit = totalRevenue - totalCogs
        val grossMargin = if (totalRevenue > 0.0) (grossProfit / totalRevenue) * 100.0 else 0.0
        val operatingExpenses = filteredExpenses.sumOf { it.amount }
        val netProfit = grossProfit - operatingExpenses
        val netMargin = if (totalRevenue > 0.0) (netProfit / totalRevenue) * 100.0 else 0.0

        val series = buildDailySeries(filteredTxns, filteredExpenses, startMillis, endMillis)

        return ProfitAndLossSummary(
            totalRevenue = totalRevenue,
            totalCogs = totalCogs,
            grossProfit = grossProfit,
            grossMarginPercent = grossMargin,
            operatingExpenses = operatingExpenses,
            netProfit = netProfit,
            netMarginPercent = netMargin,
            series = series
        )
    }

    private fun computeDashboardSummary(
        txns: List<TransactionWithItems>,
        expenses: List<ExpenseEntity>,
        products: List<ProductEntity>,
        customers: List<CustomerEntity>
    ): DashboardSummary {
        val completed = txns.map { it.transaction }
        val totalRevenue = completed.sumOf { it.totalAmount }
        val totalGrossProfit = completed.sumOf { it.profit }
        val totalOrders = completed.size
        val lowStockCount = products.count { it.stockQty <= it.lowStockThreshold }

        val endMillis = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            timeInMillis = endMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        val start7d = cal.timeInMillis
        val last7Days = buildDailySeries(completed, expenses, start7d, endMillis)

        val paymentTotals = PaymentMethod.entries.map { method ->
            val matching = completed.filter { it.paymentMethod.equals(method.label, ignoreCase = true) }
            val amt = matching.sumOf { it.totalAmount }
            method to (amt to matching.size)
        }
        val grandPaymentSum = paymentTotals.sumOf { it.second.first }
        val breakdown = paymentTotals.map { (method, pair) ->
            val share = if (grandPaymentSum > 0.0) (pair.first / grandPaymentSum).toFloat() else 0f
            PaymentBreakdown(method, pair.first, pair.second, share)
        }

        return DashboardSummary(
            totalRevenue = totalRevenue,
            totalProfit = totalGrossProfit,
            totalOrders = totalOrders,
            totalCustomers = customers.size,
            lowStockCount = lowStockCount,
            last7Days = last7Days,
            paymentBreakdown = breakdown
        )
    }

    internal fun buildDailySeries(
        txns: List<TransactionEntity>,
        expenses: List<ExpenseEntity>,
        startMillis: Long,
        endMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<DailyFinancialPoint> {
        val normalizedStart = minOf(startMillis, endMillis)
        val normalizedEnd = maxOf(startMillis, endMillis)

        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = normalizedStart
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = normalizedEnd
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }

        val dayIntervals = mutableListOf<Pair<Long, Long>>()
        while (cal.timeInMillis <= endCal.timeInMillis) {
            val dayStart = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val nextDayStart = cal.timeInMillis
            val dayEnd = (nextDayStart - 1L).coerceAtMost(endCal.timeInMillis)
            dayIntervals += dayStart to dayEnd
        }

        val maxBuckets = 14
        if (dayIntervals.size <= maxBuckets) {
            return dayIntervals.map { (bucketStart, bucketEnd) ->
                val dayTxns = txns.filter { it.createdAt in bucketStart..bucketEnd }
                val dayExps = expenses.filter { it.expenseDate in bucketStart..bucketEnd }
                val rev = dayTxns.sumOf { it.totalAmount }
                val cogs = dayTxns.sumOf { it.totalCost }
                val exp = dayExps.sumOf { it.amount }
                val gross = rev - cogs
                DailyFinancialPoint(
                    dayStartMillis = bucketStart,
                    label = Formatters.shortDay(bucketStart),
                    revenue = rev,
                    cogs = cogs,
                    expenses = exp,
                    grossProfit = gross,
                    netProfit = gross - exp
                )
            }
        } else {
            // Group into ~8 evenly spaced periods for longer ranges (30d / 90d / Year)
            val startDayMillis = dayIntervals.first().first
            val span = (endCal.timeInMillis - startDayMillis).coerceAtLeast(1L)
            val bucketCount = 8
            val step = span / bucketCount
            return (0 until bucketCount).map { idx ->
                val bStart = startDayMillis + idx * step
                val bEnd = if (idx == bucketCount - 1) endCal.timeInMillis else (bStart + step - 1)
                val bTxns = txns.filter { it.createdAt in bStart..bEnd }
                val bExps = expenses.filter { it.expenseDate in bStart..bEnd }
                val rev = bTxns.sumOf { it.totalAmount }
                val cogs = bTxns.sumOf { it.totalCost }
                val exp = bExps.sumOf { it.amount }
                val gross = rev - cogs
                DailyFinancialPoint(
                    dayStartMillis = bStart,
                    label = Formatters.shortDay(bStart),
                    revenue = rev,
                    cogs = cogs,
                    expenses = exp,
                    grossProfit = gross,
                    netProfit = gross - exp
                )
            }
        }
    }

    private fun generateTransactionId(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..8).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        return "TXN-$suffix"
    }
}
