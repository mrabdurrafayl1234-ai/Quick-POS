package com.example.data.local

import com.example.security.PasswordHasher

object QuickPosSeeder {

    fun defaultSettings(@Suppress("UNUSED_PARAMETER") hasher: PasswordHasher): List<AppSettingEntity> {
        return listOf(
            AppSettingEntity(SettingKeys.SEEDED_V1, "1"),
            AppSettingEntity(SettingKeys.BUSINESS_NAME, "A.H TRADERS"),
            AppSettingEntity(SettingKeys.BUSINESS_PHONE, "+92 300 4128890"),
            AppSettingEntity(SettingKeys.BUSINESS_ADDRESS, "Main Grain & Wholesale Market, Block C, Lahore"),
            AppSettingEntity(SettingKeys.CURRENCY, "PKR"),
            AppSettingEntity(SettingKeys.TAX_RATE_PERCENT, "0"),
            AppSettingEntity(SettingKeys.PASSWORD_ENABLED, "false")
        )
    }

    fun initialProducts(now: Long): List<ProductEntity> = listOf(
        ProductEntity("prd-1", "Super Basmati Rice 5kg", "AHT-1001", "Food & Beverage", 1450.0, 1750.0, 90.0, 15.0, "drawable:food_beverage", now),
        ProductEntity("prd-2", "Tapal Danedar Tea 900g", "AHT-1002", "Food & Beverage", 1280.0, 1520.0, 48.0, 12.0, "drawable:food_beverage", now),
        ProductEntity("prd-3", "Dalda Cooking Oil 5L", "AHT-1003", "Oils & Ghee", 2420.0, 2750.0, 117.0, 20.0, "drawable:oils_ghee", now),
        ProductEntity("prd-4", "Refined White Sugar 50kg", "AHT-1004", "Bulk Staples", 6850.0, 7450.0, 8.0, 10.0, "drawable:bulk_staples", now),
        ProductEntity("prd-5", "Fine Chakki Atta 20kg", "AHT-1005", "Bulk Staples", 2300.0, 2650.0, 34.0, 15.0, "drawable:bulk_staples", now),
        ProductEntity("prd-6", "National Red Chilli 400g", "AHT-1006", "Spices", 380.0, 490.0, 5.0, 12.0, "drawable:spices_dairy", now),
        ProductEntity("prd-7", "Olpers Full Cream Milk 1L (Carton)", "AHT-1007", "Dairy", 3100.0, 3480.0, 22.0, 10.0, "drawable:spices_dairy", now),
        ProductEntity("prd-8", "Shan Biryani Masala Box", "AHT-1008", "Spices", 110.0, 150.0, 64.0, 15.0, "drawable:spices_dairy", now),
        ProductEntity("prd-9", "Surf Excel Washing Powder 2kg", "AHT-1009", "Household", 920.0, 1120.0, 6.0, 10.0, "drawable:household", now),
        ProductEntity("prd-10", "Nestle Mineral Water 1.5L (Pack)", "AHT-1010", "Food & Beverage", 420.0, 560.0, 0.0, 10.0, "drawable:food_beverage", now),
        ProductEntity("prd-11", "Knorr Noodles Family Pack", "AHT-1011", "Food & Beverage", 260.0, 340.0, 50.5, 12.0, "drawable:food_beverage", now),
        ProductEntity("prd-12", "Safeguard Soap 3-Pack", "AHT-1012", "Household", 340.0, 430.0, 7.0, 10.0, "drawable:household", now)
    )

    fun initialCustomers(now: Long): List<CustomerEntity> = listOf(
        CustomerEntity("cust-1", "Fiaz sath wala", "+92 301 5511201", "Sath Bazaar, Shop 12", 1, 17500.0, now),
        CustomerEntity("cust-2", "Irfan waseem block", "+92 321 7744102", "Waseem Block Market", 1, 13750.0, now),
        CustomerEntity("cust-3", "Jahanzeb", "+92 333 9981203", "Circular Road", 1, 14900.0, now),
        CustomerEntity("cust-4", "Ghulam Nabi store", "+92 300 6623404", "Model Town Link Road", 0, 0.0, now),
        CustomerEntity("cust-5", "Qari", "+92 345 2219805", "Madina Colony", 0, 0.0, now),
        CustomerEntity("cust-6", "Awais", "+92 312 8834506", "Gulberg Wholesale Plaza", 0, 0.0, now),
        CustomerEntity("cust-7", "Naveed", "+92 302 4412307", "Station Road", 0, 0.0, now),
        CustomerEntity("cust-8", "Faisal", "+92 331 5521008", "New Sabzi Mandi", 0, 0.0, now),
        CustomerEntity("cust-9", "Haji sab", "+92 300 1122309", "Akbari Mandi", 0, 0.0, now),
        CustomerEntity("cust-10", "mustafa", "+92 313 9900410", "Iqbal Town", 0, 0.0, now)
    )

    fun initialTransactions(now: Long): Pair<List<TransactionEntity>, List<TransactionItemEntity>> {
        val day = 86_400_000L
        val t1Time = now - 3 * day - 3_600_000L
        val t2Time = now - 2 * day - 7_200_000L
        val t3Time = now - 1 * day - 1_800_000L
        val t4Time = now - 5_400_000L

        val txns = listOf(
            TransactionEntity(
                id = "TXN-MVGXA3R8",
                customerId = "cust-1",
                customerNameSnapshot = "Fiaz sath wala",
                subtotal = 17500.0,
                discountType = "fixed",
                discountValue = 0.0,
                discountAmount = 0.0,
                taxAmount = 0.0,
                totalAmount = 17500.0,
                totalCost = 14500.0,
                profit = 3000.0,
                paymentMethod = "Cash",
                status = "completed",
                createdAt = t1Time
            ),
            TransactionEntity(
                id = "TXN-KX91PL04",
                customerId = "cust-2",
                customerNameSnapshot = "Irfan waseem block",
                subtotal = 13750.0,
                discountType = "fixed",
                discountValue = 0.0,
                discountAmount = 0.0,
                taxAmount = 0.0,
                totalAmount = 13750.0,
                totalCost = 12100.0,
                profit = 1650.0,
                paymentMethod = "Mobile",
                status = "completed",
                createdAt = t2Time
            ),
            TransactionEntity(
                id = "TXN-TR44BM82",
                customerId = "cust-3",
                customerNameSnapshot = "Jahanzeb",
                subtotal = 14900.0,
                discountType = "fixed",
                discountValue = 0.0,
                discountAmount = 0.0,
                taxAmount = 0.0,
                totalAmount = 14900.0,
                totalCost = 13700.0,
                profit = 1200.0,
                paymentMethod = "Card",
                status = "completed",
                createdAt = t3Time
            ),
            TransactionEntity(
                id = "TXN-WK70CD19",
                customerId = null,
                customerNameSnapshot = "Walk-in",
                subtotal = 4560.0,
                discountType = "fixed",
                discountValue = 160.0,
                discountAmount = 160.0,
                taxAmount = 0.0,
                totalAmount = 4400.0,
                totalCost = 3840.0,
                profit = 560.0,
                paymentMethod = "Cash",
                status = "completed",
                createdAt = t4Time
            )
        )

        val items = listOf(
            TransactionItemEntity("ti-1", "TXN-MVGXA3R8", "prd-1", "Super Basmati Rice 5kg", "AHT-1001", 10.0, 1450.0, 1750.0),
            TransactionItemEntity("ti-2", "TXN-KX91PL04", "prd-3", "Dalda Cooking Oil 5L", "AHT-1003", 5.0, 2420.0, 2750.0),
            TransactionItemEntity("ti-3", "TXN-TR44BM82", "prd-4", "Refined White Sugar 50kg", "AHT-1004", 2.0, 6850.0, 7450.0),
            TransactionItemEntity("ti-4", "TXN-WK70CD19", "prd-2", "Tapal Danedar Tea 900g", "AHT-1002", 3.0, 1280.0, 1520.0)
        )
        return txns to items
    }

    fun initialPurchases(now: Long): Pair<List<PurchaseEntity>, List<PurchaseItemEntity>> {
        val day = 86_400_000L
        val purchases = listOf(
            PurchaseEntity("PUR-88101", "Al-Noor Rice Mills", "received", "Cash", 72500.0, now - 4 * day),
            PurchaseEntity("PUR-88102", "Punjab Oil & Ghee Distributors", "pending", "Card", 48400.0, now - 1 * day)
        )
        val items = listOf(
            PurchaseItemEntity("pi-1", "PUR-88101", "prd-1", "Super Basmati Rice 5kg", 50.0, 1450.0),
            PurchaseItemEntity("pi-2", "PUR-88102", "prd-3", "Dalda Cooking Oil 5L", 20.0, 2420.0)
        )
        return purchases to items
    }

    fun initialExpenses(now: Long): List<ExpenseEntity> {
        val day = 86_400_000L
        return listOf(
            ExpenseEntity("exp-1", now - 2 * day, "Shop Rent & Utilities", "Rent & Utilities", 1800.0, now - 2 * day),
            ExpenseEntity("exp-2", now - 1 * day, "Delivery Van Fuel", "Transport", 650.0, now - 1 * day)
        )
    }
}

object SettingKeys {
    const val SEEDED_V1 = "seeded_v1"
    const val SEEDED_IMAGES_V2 = "seeded_images_v2"
    const val BUSINESS_NAME = "business_name"
    const val BUSINESS_PHONE = "business_phone"
    const val BUSINESS_ADDRESS = "business_address"
    const val CURRENCY = "currency"
    const val TAX_RATE_PERCENT = "tax_rate_percent"
    const val PASSWORD_ENABLED = "password_enabled"
    const val PASSWORD_SALT = "password_salt"
    const val PASSWORD_HASH = "password_hash"
    const val POS_FOLDER_URI = "pos_folder_uri"
}
