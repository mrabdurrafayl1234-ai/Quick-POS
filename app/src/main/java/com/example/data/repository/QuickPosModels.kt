package com.example.data.repository

enum class DiscountType(val storageValue: String) {
    FIXED("fixed"),
    PERCENT("percent");

    companion object {
        fun fromStorage(value: String): DiscountType =
            entries.firstOrNull { it.storageValue.equals(value, ignoreCase = true) } ?: FIXED
    }
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    CARD("Card"),
    MOBILE("Mobile");

    companion object {
        fun fromLabel(label: String): PaymentMethod =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: CASH
    }
}

enum class PurchaseStatus(val storageValue: String, val label: String) {
    RECEIVED("received", "received"),
    PENDING("pending", "pending");

    companion object {
        fun fromStorage(value: String): PurchaseStatus =
            entries.firstOrNull { it.storageValue.equals(value, ignoreCase = true) } ?: RECEIVED
    }
}

data class SupportedCurrency(
    val code: String,
    val label: String
) {
    companion object {
        val ALL = listOf(
            SupportedCurrency("PKR", "PKR — Pakistani Rupee"),
            SupportedCurrency("$", "$ — US Dollar"),
            SupportedCurrency("€", "€ — Euro"),
            SupportedCurrency("£", "£ — British Pound"),
            SupportedCurrency("AED", "AED — UAE Dirham"),
            SupportedCurrency("SAR", "SAR — Saudi Riyal"),
            SupportedCurrency("INR", "INR — Indian Rupee"),
            SupportedCurrency("BDT", "BDT — Bangladeshi Taka"),
            SupportedCurrency("TRY", "TRY — Turkish Lira"),
            SupportedCurrency("MYR", "MYR — Malaysian Ringgit")
        )
    }
}

data class AppSettings(
    val businessName: String = "A.H TRADERS",
    val phone: String = "+92 300 4128890",
    val address: String = "Main Grain & Wholesale Market, Block C, Lahore",
    val currency: String = "PKR",
    val taxRatePercent: Double = 0.0,
    val passwordEnabled: Boolean = false,
    val posFolderUri: String? = null
)

data class CartItem(
    val productId: String,
    val name: String,
    val sku: String,
    val unitCost: Double,
    val unitPrice: Double,
    val maxStock: Double,
    val qty: Double = 1.0,
    val imagePath: String? = null
) {
    val lineTotal: Double get() = unitPrice * qty
    val lineCost: Double get() = unitCost * qty
}

data class TransactionItemDraft(
    val productId: String?,
    val productNameSnapshot: String,
    val skuSnapshot: String?,
    val qty: Double,
    val unitCost: Double,
    val unitPrice: Double
)

data class PurchaseItemDraft(
    val productId: String?,
    val productNameSnapshot: String,
    val qty: Double,
    val unitCost: Double
)

data class PurchaseMutationResult(
    val purchaseId: String,
    val stockClampedWarning: String? = null
)

data class DailyFinancialPoint(
    val dayStartMillis: Long,
    val label: String,
    val revenue: Double,
    val cogs: Double,
    val expenses: Double,
    val grossProfit: Double,
    val netProfit: Double
)

data class PaymentBreakdown(
    val method: PaymentMethod,
    val amount: Double,
    val count: Int,
    val shareFraction: Float
)

data class DashboardSummary(
    val totalRevenue: Double = 0.0,
    val totalProfit: Double = 0.0,
    val totalOrders: Int = 0,
    val totalCustomers: Int = 0,
    val lowStockCount: Int = 0,
    val last7Days: List<DailyFinancialPoint> = emptyList(),
    val paymentBreakdown: List<PaymentBreakdown> = emptyList()
)

data class ProfitAndLossSummary(
    val totalRevenue: Double = 0.0,
    val totalCogs: Double = 0.0,
    val grossProfit: Double = 0.0,
    val grossMarginPercent: Double = 0.0,
    val operatingExpenses: Double = 0.0,
    val netProfit: Double = 0.0,
    val netMarginPercent: Double = 0.0,
    val series: List<DailyFinancialPoint> = emptyList()
)
