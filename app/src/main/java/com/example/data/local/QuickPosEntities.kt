package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "products",
    indices = [
        Index(value = ["sku"], unique = true),
        Index(value = ["name"]),
        Index(value = ["category"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sku: String,
    val category: String,
    @ColumnInfo(name = "cost_price") val costPrice: Double = 0.0,
    @ColumnInfo(name = "selling_price") val sellingPrice: Double = 0.0,
    @ColumnInfo(name = "stock_qty") val stockQty: Double = 0.0,
    @ColumnInfo(name = "low_stock_threshold") val lowStockThreshold: Double = 10.0,
    @ColumnInfo(name = "image_path") val imagePath: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Entity(
    tableName = "customers",
    indices = [Index(value = ["name"])]
)
data class CustomerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String? = null,
    val address: String? = null,
    @ColumnInfo(name = "orders_count") val ordersCount: Int = 0,
    @ColumnInfo(name = "total_spent") val totalSpent: Double = 0.0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["customer_id"]),
        Index(value = ["created_at"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "customer_id") val customerId: String? = null,
    @ColumnInfo(name = "customer_name_snapshot") val customerNameSnapshot: String = "Walk-in",
    val subtotal: Double,
    @ColumnInfo(name = "discount_type") val discountType: String = "fixed", // "fixed" | "percent"
    @ColumnInfo(name = "discount_value") val discountValue: Double = 0.0,
    @ColumnInfo(name = "discount_amount") val discountAmount: Double = 0.0,
    @ColumnInfo(name = "tax_amount") val taxAmount: Double = 0.0,
    @ColumnInfo(name = "total_amount") val totalAmount: Double,
    @ColumnInfo(name = "total_cost") val totalCost: Double,
    val profit: Double,
    @ColumnInfo(name = "payment_method") val paymentMethod: String, // "Cash" | "Card" | "Mobile"
    val status: String = "completed",
    @ColumnInfo(name = "created_at") val createdAt: Long
)

@Entity(
    tableName = "transaction_items",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["transaction_id"]),
        Index(value = ["product_id"])
    ]
)
data class TransactionItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "product_id") val productId: String? = null,
    @ColumnInfo(name = "product_name_snapshot") val productNameSnapshot: String,
    @ColumnInfo(name = "sku_snapshot") val skuSnapshot: String? = null,
    val qty: Double,
    @ColumnInfo(name = "unit_cost") val unitCost: Double,
    @ColumnInfo(name = "unit_price") val unitPrice: Double
)

@Entity(
    tableName = "purchases",
    indices = [Index(value = ["created_at"])]
)
data class PurchaseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "supplier_name") val supplierName: String,
    val status: String = "received", // "received" | "pending"
    @ColumnInfo(name = "payment_method") val paymentMethod: String = "Cash",
    @ColumnInfo(name = "total_amount") val totalAmount: Double,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

@Entity(
    tableName = "purchase_items",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchase_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["purchase_id"]),
        Index(value = ["product_id"])
    ]
)
data class PurchaseItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "purchase_id") val purchaseId: String,
    @ColumnInfo(name = "product_id") val productId: String? = null,
    @ColumnInfo(name = "product_name_snapshot") val productNameSnapshot: String,
    val qty: Double,
    @ColumnInfo(name = "unit_cost") val unitCost: Double
)

@Entity(
    tableName = "expenses",
    indices = [Index(value = ["expense_date"])]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "expense_date") val expenseDate: Long,
    val description: String,
    val category: String,
    val amount: Double,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String
)

@Entity(tableName = "biometric_keys")
data class BiometricKeyEntity(
    @PrimaryKey val id: String,
    val label: String,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

data class TransactionWithItems(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "transaction_id"
    )
    val items: List<TransactionItemEntity>
)

data class PurchaseWithItems(
    @Embedded val purchase: PurchaseEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "purchase_id"
    )
    val items: List<PurchaseItemEntity>
)
