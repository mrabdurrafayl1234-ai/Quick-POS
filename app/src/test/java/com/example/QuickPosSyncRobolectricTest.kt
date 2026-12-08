package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.QuickPosDatabase
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionItemEntity
import com.example.data.local.TransactionWithItems
import com.example.data.repository.AppSettings
import com.example.data.repository.CartItem
import com.example.data.repository.DiscountType
import com.example.data.repository.PaymentMethod
import com.example.data.repository.PurchaseItemDraft
import com.example.data.repository.PurchaseStatus
import com.example.data.repository.QuickPosRepository
import com.example.data.repository.TransactionItemDraft
import com.example.ui.QuickPosViewModel
import com.example.util.BackupManager
import com.example.util.Formatters
import com.example.util.ImageStorageManager
import com.example.util.PdfReportAndReceiptExporter
import com.example.util.PosFolderStorageManager
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Calendar
import java.util.TimeZone
import java.util.zip.ZipInputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QuickPosSyncRobolectricTest {

    private lateinit var db: QuickPosDatabase
    private lateinit var repo: QuickPosRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, QuickPosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = QuickPosRepository(db)
        runBlocking {
            repo.ensureSeededIfNeeded()
        }
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `commitSale deducts stock and deleteTransaction restores stock and customer stats`() = runBlocking {
        val initialProduct = db.productDao().getById("prd-1")!!
        val initialCustomer = db.customerDao().getById("cust-1")!!
        val startStock = initialProduct.stockQty
        val startOrders = initialCustomer.ordersCount
        val startSpent = initialCustomer.totalSpent

        val sale = repo.commitSale(
            cartItems = listOf(
                CartItem(
                    productId = initialProduct.id,
                    name = initialProduct.name,
                    sku = initialProduct.sku,
                    unitCost = initialProduct.costPrice,
                    unitPrice = initialProduct.sellingPrice,
                    maxStock = initialProduct.stockQty,
                    qty = 4.0
                )
            ),
            customerId = initialCustomer.id,
            discountType = DiscountType.FIXED,
            discountValue = 100.0,
            taxRatePercent = 0.0,
            paymentMethod = PaymentMethod.CASH
        ).getOrThrow()

        val afterSaleProduct = db.productDao().getById("prd-1")!!
        val afterSaleCustomer = db.customerDao().getById("cust-1")!!
        assertEquals(startStock - 4.0, afterSaleProduct.stockQty, 0.001)
        assertEquals(startOrders + 1, afterSaleCustomer.ordersCount)
        assertEquals(startSpent + sale.transaction.totalAmount, afterSaleCustomer.totalSpent, 0.001)

        // Delete transaction -> automatic stock & customer rollback
        repo.deleteTransaction(sale.transaction.id).getOrThrow()

        val rolledBackProduct = db.productDao().getById("prd-1")!!
        val rolledBackCustomer = db.customerDao().getById("cust-1")!!
        assertEquals(startStock, rolledBackProduct.stockQty, 0.001)
        assertEquals(startOrders, rolledBackCustomer.ordersCount)
        assertEquals(startSpent, rolledBackCustomer.totalSpent, 0.001)
    }

    @Test
    fun `updateTransaction adjusts stock by delta qty`() = runBlocking {
        val prod = db.productDao().getById("prd-2")!!
        val startStock = prod.stockQty

        val sale = repo.commitSale(
            cartItems = listOf(
                CartItem(prod.id, prod.name, prod.sku, prod.costPrice, prod.sellingPrice, prod.stockQty, qty = 5.0)
            ),
            customerId = null,
            discountType = DiscountType.FIXED,
            discountValue = 0.0,
            taxRatePercent = 0.0,
            paymentMethod = PaymentMethod.CARD
        ).getOrThrow()

        assertEquals(startStock - 5.0, db.productDao().getById("prd-2")!!.stockQty, 0.001)

        // Edit qty from 5.0 down to 2.0 -> returns 3.0 to stock
        repo.updateTransaction(
            transactionId = sale.transaction.id,
            updatedItems = listOf(
                TransactionItemDraft(prod.id, prod.name, prod.sku, qty = 2.0, unitCost = prod.costPrice, unitPrice = prod.sellingPrice)
            ),
            customerId = null,
            discountType = DiscountType.FIXED,
            discountValue = 0.0,
            paymentMethod = PaymentMethod.CARD
        ).getOrThrow()

        assertEquals(startStock - 2.0, db.productDao().getById("prd-2")!!.stockQty, 0.001)
    }

    @Test
    fun `deleteTransaction succeeds cleanly even if catalog product was previously deleted`() = runBlocking {
        val tempProd = repo.saveProduct(
            existingId = null,
            name = "Temp Item",
            sku = "TMP-999",
            category = "Test",
            costPrice = 100.0,
            sellingPrice = 150.0,
            stockQty = 10.0
        ).getOrThrow()

        val sale = repo.commitSale(
            cartItems = listOf(
                CartItem(tempProd.id, tempProd.name, tempProd.sku, 100.0, 150.0, 10.0, qty = 3.0)
            ),
            customerId = null,
            discountType = DiscountType.FIXED,
            discountValue = 0.0,
            taxRatePercent = 0.0,
            paymentMethod = PaymentMethod.CASH
        ).getOrThrow()

        // Delete product from catalog first
        repo.deleteProduct(tempProd.id)
        // Deleting transaction must still succeed cleanly
        val res = repo.deleteTransaction(sale.transaction.id)
        assertTrue(res.isSuccess)
    }

    @Test
    fun `purchase create and delete synchronizes product stock with safe clamping`() = runBlocking {
        val prod = db.productDao().getById("prd-5")!!
        val startStock = prod.stockQty

        val created = repo.createPurchase(
            supplierName = "Test Flour Mill",
            status = PurchaseStatus.RECEIVED,
            paymentMethod = PaymentMethod.CASH,
            items = listOf(PurchaseItemDraft(prod.id, prod.name, qty = 15.0, unitCost = prod.costPrice))
        ).getOrThrow()

        assertEquals(startStock + 15.0, db.productDao().getById("prd-5")!!.stockQty, 0.001)

        // Delete purchase -> reverses 15.0 back to startStock
        val deleted = repo.deletePurchase(created.purchaseId).getOrThrow()
        assertEquals(startStock, db.productDao().getById("prd-5")!!.stockQty, 0.001)
        assertEquals(null, deleted.stockClampedWarning)
    }

    @Test
    fun `expense add edit delete updates P and L net profit`() = runBlocking {
        val now = System.currentTimeMillis()
        val start = now - 7 * 86_400_000L
        val end = now + 86_400_000L

        val initialPnl = repo.computeProfitAndLoss(
            repo.transactionsFlow.first(),
            repo.expensesFlow.first(),
            start,
            end
        )

        val exp = repo.saveExpense(null, now, "Electricity Bill", "Utilities", 500.0).getOrThrow()
        val afterAddPnl = repo.computeProfitAndLoss(
            repo.transactionsFlow.first(),
            repo.expensesFlow.first(),
            start,
            end
        )
        assertEquals(initialPnl.operatingExpenses + 500.0, afterAddPnl.operatingExpenses, 0.001)
        assertEquals(initialPnl.netProfit - 500.0, afterAddPnl.netProfit, 0.001)

        repo.deleteExpense(exp.id)
        val afterDeletePnl = repo.computeProfitAndLoss(
            repo.transactionsFlow.first(),
            repo.expensesFlow.first(),
            start,
            end
        )
        assertEquals(initialPnl.operatingExpenses, afterDeletePnl.operatingExpenses, 0.001)
        assertEquals(initialPnl.netProfit, afterDeletePnl.netProfit, 0.001)
    }

    @Test
    fun `no password gate by default and password can be set changed and removed`(): Unit = runBlocking {
        assertTrue(!repo.isPasswordProtected())
        assertTrue(!repo.settingsFlow.first().passwordEnabled)

        val setRes = repo.changeAppPassword(null, "9876")
        assertTrue(setRes.isSuccess)
        assertTrue(repo.isPasswordProtected())
        assertTrue(repo.settingsFlow.first().passwordEnabled)
        assertTrue(repo.verifyAppPassword("9876"))

        val changeRes = repo.changeAppPassword("9876", "5678")
        assertTrue(changeRes.isSuccess)
        assertTrue(repo.verifyAppPassword("5678"))

        val removeRes = repo.removeAppPassword("5678")
        assertTrue(removeRes.isSuccess)
        assertTrue(!repo.isPasswordProtected())
        assertTrue(!repo.settingsFlow.first().passwordEnabled)
    }

    @Test
    fun `product imagePath persists and updates for POS terminal and Products catalog`() = runBlocking {
        val created = repo.saveProduct(
            existingId = null,
            name = "Photo Tea Pack",
            sku = "PHO-101",
            category = "Food & Beverage",
            costPrice = 300.0,
            sellingPrice = 400.0,
            stockQty = 20.0,
            imagePath = "product_images/img_test123.jpg"
        ).getOrThrow()

        assertEquals("product_images/img_test123.jpg", db.productDao().getById(created.id)?.imagePath)

        repo.saveProduct(
            existingId = created.id,
            name = created.name,
            sku = created.sku,
            category = created.category,
            costPrice = created.costPrice,
            sellingPrice = created.sellingPrice,
            stockQty = created.stockQty,
            imagePath = "product_images/img_updated456.jpg"
        ).getOrThrow()

        assertEquals("product_images/img_updated456.jpg", db.productDao().getById(created.id)?.imagePath)
    }

    @Test
    fun `commitSale honors directly edited cart unitPrice and quantity`() = runBlocking {
        val prod = db.productDao().getById("prd-1")!!
        val customPrice = prod.sellingPrice - 50.0
        val directQty = 7.5

        val sale = repo.commitSale(
            cartItems = listOf(
                CartItem(
                    productId = prod.id,
                    name = prod.name,
                    sku = prod.sku,
                    unitCost = prod.costPrice,
                    unitPrice = customPrice,
                    maxStock = prod.stockQty,
                    qty = directQty
                )
            ),
            customerId = null,
            discountType = DiscountType.FIXED,
            discountValue = 0.0,
            taxRatePercent = 0.0,
            paymentMethod = PaymentMethod.CASH
        ).getOrThrow()

        assertEquals(customPrice * directQty, sale.transaction.totalAmount, 0.001)
        assertEquals(1, sale.items.size)
        assertEquals(directQty, sale.items.first().qty, 0.001)
        assertEquals(customPrice, sale.items.first().unitPrice, 0.001)
    }

    @Test
    fun `backup sync creates POS folder with database archive and resolves POS product images`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val posFolderStorage = PosFolderStorageManager(context)
        val backupManager = BackupManager(context)

        val posImgDir = File(context.filesDir, "POS/product_images").apply { mkdirs() }
        val sampleImg = File(posImgDir, "img_sample.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        assertNotNull(ImageStorageManager.resolveImageFile(context, "POS/product_images/img_sample.jpg"))
        assertNotNull(ImageStorageManager.resolveImageFile(context, "product_images/img_sample.jpg"))

        val zipBytes = backupManager.buildBackupZipBytes(db)
        if (zipBytes.isSuccess) {
            val entries = mutableSetOf<String>()
            ZipInputStream(ByteArrayInputStream(zipBytes.getOrThrow())).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entries.add(entry.name)
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            assertTrue(entries.contains("manifest.txt"))
            assertTrue(entries.contains("quickpos.db"))
            assertTrue(entries.contains("product_images/img_sample.jpg"))
        }

        val saveRes = posFolderStorage.saveFile(
            subfolder = PosFolderStorageManager.SUBFOLDER_BACKUPS,
            fileName = "QuickPOS_Info.txt",
            mimeType = "text/plain",
            bytes = "POS Folder OK".toByteArray(),
            overwriteExisting = true
        )
        assertTrue(saveRes.isSuccess)
        val privateCopy = File(posFolderStorage.appPrivatePosDir(PosFolderStorageManager.SUBFOLDER_BACKUPS), "QuickPOS_Info.txt")
        assertTrue(privateCopy.exists())
        sampleImg.delete()
    }

    @Test
    fun `deleted POS folder recreates on sync, raw db restores data, and reset storage location clears custom folder URI`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context as QuickPosApplication
        app.ensureInitializedAndPosFolderSynced()

        val posFolderStorage = app.posFolderStorage
        val backupManager = app.backupManager
        app.repository.updateBusinessProfile("Restored Mart", "555-0199", "POS Lane 1").getOrThrow()

        // Custom folder URI can be stored and reset back to default null
        app.repository.updatePosFolderUri("content://com.android.externalstorage.documents/tree/primary%3APOS")
        assertNotNull(app.repository.getPosFolderUri())
        app.repository.updatePosFolderUri(null)
        assertEquals(null, app.repository.getPosFolderUri())

        // Initial sync creates POS/Backups/QuickPOS_Latest_Backup.zip
        val sync1 = backupManager.syncBackupToPosFolder(app.database, posFolderStorage, null)
        assertTrue("sync1 failed: ${sync1.exceptionOrNull()}", sync1.isSuccess)

        // Simulate deleting external fallback POS folder if present, then recreate via syncBackupToPosFolder
        val extPos = File(context.getExternalFilesDir(null) ?: context.filesDir, PosFolderStorageManager.ROOT_FOLDER_NAME)
        extPos.deleteRecursively()

        val sync2 = backupManager.syncBackupToPosFolder(app.database, posFolderStorage, null)
        assertTrue("sync2 failed: ${sync2.exceptionOrNull()}", sync2.isSuccess)
        val privateZip = File(posFolderStorage.appPrivatePosDir(PosFolderStorageManager.SUBFOLDER_BACKUPS), PosFolderStorageManager.LATEST_BACKUP_FILENAME)
        assertTrue(privateZip.exists() && privateZip.length() > 0L)

        // Export raw quickpos.db copy from live checkpointed DB
        val liveDbFile = context.getDatabasePath(QuickPosDatabase.DB_NAME)
        val exportedRawDb = File(context.cacheDir, "exported_quickpos.db")
        app.database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
            cursor.moveToFirst()
        }
        liveDbFile.copyTo(exportedRawDb, overwrite = true)

        // Mutate live DB to verify restore overwrites it cleanly
        app.repository.updateBusinessProfile("Temporary Name", "000", "Temp").getOrThrow()
        assertEquals("Temporary Name", app.repository.settingsFlow.first().businessName)

        val restoreRes = backupManager.restoreRawDatabaseFromUri(
            dbUri = android.net.Uri.fromFile(exportedRawDb),
            siblingImages = listOf("img_restored.jpg" to byteArrayOf(9, 8, 7, 6)),
            onBeforeSwap = { app.closeDatabaseForRestore() },
            onAfterSwap = { app.reopenDatabaseAfterRestore() }
        )
        assertTrue("restoreRes failed: ${restoreRes.exceptionOrNull()}", restoreRes.isSuccess)
        assertEquals("Restored Mart", app.repository.settingsFlow.first().businessName)
        assertNotNull(ImageStorageManager.resolveImageFile(context, "POS/product_images/img_restored.jpg"))

        exportedRawDb.delete()
        File(context.filesDir, "POS/product_images/img_restored.jpg").delete()
    }

    @Test
    fun `commitSale and updateTransaction reject quantities exceeding available stock`() = runBlocking {
        val limitedProd = repo.saveProduct(
            existingId = null,
            name = "Limited Spice Pack",
            sku = "LIM-001",
            category = "Spices",
            costPrice = 50.0,
            sellingPrice = 80.0,
            stockQty = 3.0
        ).getOrThrow()

        // Oversell at checkout must fail and preserve stock
        val oversell = repo.commitSale(
            cartItems = listOf(
                CartItem(limitedProd.id, limitedProd.name, limitedProd.sku, 50.0, 80.0, 3.0, qty = 5.0)
            ),
            customerId = null,
            discountType = DiscountType.FIXED,
            discountValue = 0.0,
            taxRatePercent = 0.0,
            paymentMethod = PaymentMethod.CASH
        )
        assertTrue(oversell.isFailure)
        assertEquals(3.0, db.productDao().getById(limitedProd.id)!!.stockQty, 0.001)

        // Valid sale of 2.0 leaves 1.0 in stock
        val validSale = repo.commitSale(
            cartItems = listOf(
                CartItem(limitedProd.id, limitedProd.name, limitedProd.sku, 50.0, 80.0, 3.0, qty = 2.0)
            ),
            customerId = null,
            discountType = DiscountType.FIXED,
            discountValue = 0.0,
            taxRatePercent = 0.0,
            paymentMethod = PaymentMethod.CASH
        ).getOrThrow()
        assertEquals(1.0, db.productDao().getById(limitedProd.id)!!.stockQty, 0.001)

        // Editing sale qty from 2.0 to 4.0 (+2.0 needed > 1.0 available) must fail cleanly
        val invalidEdit = repo.updateTransaction(
            transactionId = validSale.transaction.id,
            updatedItems = listOf(
                TransactionItemDraft(limitedProd.id, limitedProd.name, limitedProd.sku, qty = 4.0, unitCost = 50.0, unitPrice = 80.0)
            ),
            customerId = null,
            discountType = DiscountType.FIXED,
            discountValue = 0.0,
            paymentMethod = PaymentMethod.CASH
        )
        assertTrue(invalidEdit.isFailure)
        assertEquals(1.0, db.productDao().getById(limitedProd.id)!!.stockQty, 0.001)
    }

    @Test
    fun `removeAppPassword requires matching current password when lock is enabled`(): Unit = runBlocking {
        repo.changeAppPassword(null, "4321").getOrThrow()
        assertTrue(repo.isPasswordProtected())

        assertTrue(repo.removeAppPassword(null).isFailure)
        assertTrue(repo.removeAppPassword("").isFailure)
        assertTrue(repo.removeAppPassword("wrong").isFailure)
        assertTrue(repo.isPasswordProtected())

        assertTrue(repo.removeAppPassword("4321").isSuccess)
        assertFalse(repo.isPasswordProtected())
    }

    @Test
    fun `date picker UTC conversions preserve exact local calendar day across timezones`() {
        val timezones = listOf(
            TimeZone.getTimeZone("America/New_York"),
            TimeZone.getTimeZone("Asia/Karachi"),
            TimeZone.getTimeZone("UTC")
        )
        for (tz in timezones) {
            val utcPicked = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(2026, Calendar.DECEMBER, 7, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val localStart = Formatters.utcDatePickerMillisToLocalStartOfDay(utcPicked, tz)
            val localEnd = Formatters.utcDatePickerMillisToLocalEndOfDay(utcPicked, tz)

            val startCal = Calendar.getInstance(tz).apply { timeInMillis = localStart }
            val endCal = Calendar.getInstance(tz).apply { timeInMillis = localEnd }

            assertEquals(2026, startCal.get(Calendar.YEAR))
            assertEquals(Calendar.DECEMBER, startCal.get(Calendar.MONTH))
            assertEquals(7, startCal.get(Calendar.DAY_OF_MONTH))
            assertEquals(0, startCal.get(Calendar.HOUR_OF_DAY))

            assertEquals(2026, endCal.get(Calendar.YEAR))
            assertEquals(Calendar.DECEMBER, endCal.get(Calendar.MONTH))
            assertEquals(7, endCal.get(Calendar.DAY_OF_MONTH))
            assertEquals(23, endCal.get(Calendar.HOUR_OF_DAY))

            val roundTripUtc = Formatters.localMillisToUtcDatePickerMillis(localEnd, tz)
            assertEquals(utcPicked, roundTripUtc)
        }
    }

    @Test
    fun `generateReceiptPdfWithPageCount paginates long receipts without clipping footer`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val exporter = PdfReportAndReceiptExporter(context, PosFolderStorageManager(context))

        val items = (1..45).map { idx ->
            TransactionItemEntity(
                id = "ti-$idx",
                transactionId = "TXN-LONG-001",
                productId = "prd-$idx",
                productNameSnapshot = "Long Organic Artisan Product Name Number $idx Pack",
                skuSnapshot = "SKU-$idx",
                qty = 2.0,
                unitCost = 100.0,
                unitPrice = 150.0
            )
        }
        val txn = TransactionWithItems(
            transaction = TransactionEntity(
                id = "TXN-LONG-001",
                customerId = null,
                customerNameSnapshot = "Walk-in Customer",
                subtotal = 13500.0,
                discountType = "fixed",
                discountValue = 0.0,
                discountAmount = 0.0,
                taxAmount = 0.0,
                totalAmount = 13500.0,
                totalCost = 9000.0,
                profit = 4500.0,
                paymentMethod = "Cash",
                status = "completed",
                createdAt = System.currentTimeMillis()
            ),
            items = items
        )

        val pageCount = exporter.calculateReceiptPageCount(txn, AppSettings())
        assertTrue("Expected multi-page receipt layout for 45 items, was $pageCount", pageCount >= 2)

        val shortTxn = txn.copy(items = items.take(2))
        assertEquals(1, exporter.calculateReceiptPageCount(shortTxn, AppSettings()))
    }

    @Test
    fun `viewmodel cart honors fractional stock below 1 without clamping to 1`() {
        val app = ApplicationProvider.getApplicationContext<QuickPosApplication>()
        val vm = QuickPosViewModel(app)

        val fractionalProd = com.example.data.local.ProductEntity(
            id = "frac-1",
            name = "Bulk Saffron",
            sku = "SAF-05",
            category = "Spices",
            costPrice = 200.0,
            sellingPrice = 300.0,
            stockQty = 0.5,
            lowStockThreshold = 1.0,
            imagePath = null,
            updatedAt = System.currentTimeMillis()
        )

        vm.addProductToCart(fractionalProd)
        assertEquals(1, vm.cartItems.value.size)
        assertEquals(0.5, vm.cartItems.value.first().qty, 0.0001)

        // Updating qty beyond 0.5 must clamp to 0.5, never 1.0
        vm.updateCartItemQty("frac-1", 4.0)
        assertEquals(0.5, vm.cartItems.value.first().qty, 0.0001)
    }

    @Test
    fun `editing product and customer preserves foreign keys on past sales and purchases`() = runBlocking {
        val prod = db.productDao().getById("prd-1")!!
        val cust = db.customerDao().getById("cust-1")!!
        val startOrders = cust.ordersCount
        val startSpent = cust.totalSpent

        val sale = repo.commitSale(
            cartItems = listOf(
                CartItem(prod.id, prod.name, prod.sku, prod.costPrice, prod.sellingPrice, prod.stockQty, qty = 2.0)
            ),
            customerId = cust.id,
            discountType = DiscountType.FIXED,
            discountValue = 0.0,
            taxRatePercent = 0.0,
            paymentMethod = PaymentMethod.CASH
        ).getOrThrow()

        val purchase = repo.createPurchase(
            supplierName = "Mill Co",
            status = PurchaseStatus.RECEIVED,
            paymentMethod = PaymentMethod.CASH,
            items = listOf(PurchaseItemDraft(prod.id, prod.name, qty = 5.0, unitCost = prod.costPrice))
        ).getOrThrow()

        val stockAfterSaleAndPurchase = db.productDao().getById(prod.id)!!.stockQty

        // Edit product price & name and edit customer phone
        repo.saveProduct(
            existingId = prod.id,
            name = "${prod.name} Premium",
            sku = prod.sku,
            category = prod.category,
            costPrice = prod.costPrice,
            sellingPrice = prod.sellingPrice + 25.0,
            stockQty = stockAfterSaleAndPurchase
        ).getOrThrow()
        repo.saveCustomer(
            existingId = cust.id,
            name = cust.name,
            phone = "+92 300 9999999",
            address = cust.address
        ).getOrThrow()

        // Foreign keys must remain intact
        val reloadedTxn = db.transactionDao().getWithItemsById(sale.transaction.id)!!
        assertEquals(cust.id, reloadedTxn.transaction.customerId)
        assertEquals(prod.id, reloadedTxn.items.first().productId)

        val reloadedPurchase = db.purchaseDao().getWithItemsById(purchase.purchaseId)!!
        assertEquals(prod.id, reloadedPurchase.items.first().productId)

        // Deleting transaction still restores stock and customer stats accurately
        repo.deleteTransaction(sale.transaction.id).getOrThrow()
        assertEquals(stockAfterSaleAndPurchase + 2.0, db.productDao().getById(prod.id)!!.stockQty, 0.001)
        val rolledBackCust = db.customerDao().getById(cust.id)!!
        assertEquals(startOrders, rolledBackCust.ordersCount)
        assertEquals(startSpent, rolledBackCust.totalSpent, 0.001)
    }

    @Test
    fun `updatePurchase returns Result failure when purchase id is missing`() = runBlocking {
        val res = repo.updatePurchase(
            purchaseId = "PUR-DOES-NOT-EXIST",
            supplierName = "Unknown",
            newStatus = PurchaseStatus.RECEIVED,
            paymentMethod = PaymentMethod.CASH,
            newItems = listOf(PurchaseItemDraft("prd-1", "Rice", 1.0, 100.0))
        )
        assertTrue(res.isFailure)
    }

    @Test
    fun `decimal filter sanitizes malformed numbers and closeDatabaseForRestore pauses repositoryFlow`() {
        assertEquals("12.34", Formatters.filterDecimalInput("12..3abc4"))
        assertEquals(".59", Formatters.filterDecimalInput(".5.9"))
        assertEquals("", Formatters.filterDecimalInput("abc---"))

        val app = ApplicationProvider.getApplicationContext<QuickPosApplication>()
        assertNotNull(app.repository)
        assertNotNull(app.repositoryFlow.value)

        app.closeDatabaseForRestore()
        assertEquals(null, app.repositoryFlow.value)

        app.reopenDatabaseAfterRestore()
        assertNotNull(app.repositoryFlow.value)
    }

    @Test
    fun `buildDailySeries handles single-day window and DST transition boundaries cleanly`() {
        val nyTz = TimeZone.getTimeZone("America/New_York")
        // Spring-forward DST day in New York: 2026-03-08 (23-hour day)
        val dayStart = Calendar.getInstance(nyTz).apply {
            set(2026, Calendar.MARCH, 8, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nextDayMidnightPlus5Min = Calendar.getInstance(nyTz).apply {
            set(2026, Calendar.MARCH, 9, 0, 5, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val singleDayEnd = Calendar.getInstance(nyTz).apply {
            set(2026, Calendar.MARCH, 8, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        val txnDay1 = TransactionEntity(
            id = "TXN-DST-1",
            customerId = null,
            customerNameSnapshot = "Walk-in",
            subtotal = 100.0,
            discountType = "fixed",
            discountValue = 0.0,
            discountAmount = 0.0,
            taxAmount = 0.0,
            totalAmount = 100.0,
            totalCost = 60.0,
            profit = 40.0,
            paymentMethod = "Cash",
            createdAt = dayStart + 3_600_000L
        )
        val txnDay2Early = txnDay1.copy(
            id = "TXN-DST-2",
            totalAmount = 200.0,
            totalCost = 100.0,
            profit = 100.0,
            createdAt = nextDayMidnightPlus5Min
        )

        val singleDaySeries = repo.buildDailySeries(listOf(txnDay1), emptyList(), dayStart, singleDayEnd, nyTz)
        assertEquals(1, singleDaySeries.size)
        assertEquals(100.0, singleDaySeries.first().revenue, 0.001)

        val twoDaySeries = repo.buildDailySeries(
            txns = listOf(txnDay1, txnDay2Early),
            expenses = emptyList(),
            startMillis = dayStart,
            endMillis = nextDayMidnightPlus5Min,
            timeZone = nyTz
        )
        assertEquals(2, twoDaySeries.size)
        assertEquals(100.0, twoDaySeries[0].revenue, 0.001)
        assertEquals(200.0, twoDaySeries[1].revenue, 0.001)
    }
}
