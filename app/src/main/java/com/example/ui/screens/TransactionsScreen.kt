package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.local.TransactionWithItems
import com.example.data.repository.AppSettings
import com.example.data.repository.DiscountType
import com.example.data.repository.PaymentMethod
import com.example.data.repository.TransactionItemDraft
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.QuickPosTopBar
import com.example.ui.components.SearchBarField
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ProfitGreen
import com.example.util.Formatters
import com.example.util.ReportRow

@Composable
fun TransactionsScreen(
    transactions: List<TransactionWithItems>,
    customers: List<CustomerEntity>,
    settings: AppSettings,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onUpdateTransaction: (
        transactionId: String,
        items: List<TransactionItemDraft>,
        customerId: String?,
        discountType: DiscountType,
        discountValue: Double,
        paymentMethod: PaymentMethod,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onPrintReceipt: (TransactionWithItems) -> Unit,
    onShareReceiptPdf: (TransactionWithItems) -> Unit,
    onExportPdf: (String, String, List<Pair<String, String>>, List<String>, List<ReportRow>) -> Unit
) {
    val currency = settings.currency
    var searchQuery by remember { mutableStateOf("") }
    var viewingTxn by remember { mutableStateOf<TransactionWithItems?>(null) }
    var editingTxn by remember { mutableStateOf<TransactionWithItems?>(null) }
    var deletingTxn by remember { mutableStateOf<TransactionWithItems?>(null) }

    val filtered = remember(transactions, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) transactions
        else transactions.filter { twi ->
            val t = twi.transaction
            t.id.contains(q, ignoreCase = true) ||
                t.customerNameSnapshot.contains(q, ignoreCase = true) ||
                t.paymentMethod.contains(q, ignoreCase = true)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            QuickPosTopBar(
                title = "Transactions",
                subtitle = "${transactions.size} completed orders",
                showMenuButton = showMenuButton,
                onMenuClick = onMenuClick,
                onExportPdf = {
                    val summary = listOf(
                        "Total Transactions" to filtered.size.toString(),
                        "Total Sales" to Formatters.currency(filtered.sumOf { it.transaction.totalAmount }, currency),
                        "Total Profit" to Formatters.currency(filtered.sumOf { it.transaction.profit }, currency)
                    )
                    val rows = filtered.map { twi ->
                        val t = twi.transaction
                        ReportRow(
                            listOf(
                                t.id,
                                Formatters.dateOnly(t.createdAt),
                                t.customerNameSnapshot,
                                twi.items.size.toString(),
                                Formatters.currency(t.totalAmount, currency),
                                Formatters.currency(t.profit, currency)
                            )
                        )
                    }
                    onExportPdf(
                        "Transactions Report",
                        "Sales Ledger & Profit Breakdown",
                        summary,
                        listOf("Txn #", "Date", "Customer", "Items", "Total", "Profit"),
                        rows
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search transactions by ID, customer, or payment...",
                    testTag = "transactions_search_input"
                )
            }

            if (filtered.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "No transactions found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(filtered, key = { it.transaction.id }) { twi ->
                    val t = twi.transaction
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = t.id,
                                    style = MonoTextStyle.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = ProfitGreen.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = t.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ProfitGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = Formatters.dateTime(t.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${t.customerNameSnapshot} • ${twi.items.size} items • ${t.paymentMethod}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "Profit: ${Formatters.currency(t.profit, currency)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ProfitGreen
                                    )
                                }
                                Text(
                                    text = Formatters.currency(t.totalAmount, currency),
                                    style = MonoTextStyle.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(
                                    onClick = { viewingTxn = twi },
                                    modifier = Modifier.testTag("view_txn_${t.id}")
                                ) {
                                    Icon(Icons.Filled.Visibility, contentDescription = "View ${t.id}")
                                }
                                IconButton(
                                    onClick = { editingTxn = twi },
                                    modifier = Modifier.testTag("edit_txn_${t.id}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit ${t.id}")
                                }
                                IconButton(
                                    onClick = { deletingTxn = twi },
                                    modifier = Modifier.testTag("delete_txn_${t.id}")
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete ${t.id}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    viewingTxn?.let { twi ->
        ReceiptCompleteDialog(
            txnWithItems = twi,
            settings = settings,
            onPrint = { onPrintReceipt(twi) },
            onSharePdf = { onShareReceiptPdf(twi) },
            onDone = { viewingTxn = null }
        )
    }

    editingTxn?.let { twi ->
        EditTransactionDialog(
            txnWithItems = twi,
            customers = customers,
            currency = currency,
            onDismiss = { editingTxn = null },
            onSave = { items, customerId, discType, discVal, payMethod ->
                onUpdateTransaction(
                    twi.transaction.id,
                    items,
                    customerId,
                    discType,
                    discVal,
                    payMethod
                ) {
                    editingTxn = null
                }
            }
        )
    }

    deletingTxn?.let { twi ->
        ConfirmDestructiveDialog(
            title = "Delete Transaction ${twi.transaction.id}?",
            message = "This order will be removed, sold items will be returned to inventory stock, and Dashboard/P&L/Customer totals will be rolled back automatically.",
            confirmText = "Delete & Rollback",
            onConfirm = {
                onDeleteTransaction(twi.transaction.id)
                deletingTxn = null
            },
            onDismiss = { deletingTxn = null }
        )
    }
}

@Composable
private fun EditTransactionDialog(
    txnWithItems: TransactionWithItems,
    customers: List<CustomerEntity>,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (
        items: List<TransactionItemDraft>,
        customerId: String?,
        discountType: DiscountType,
        discountValue: Double,
        paymentMethod: PaymentMethod
    ) -> Unit
) {
    val txn = txnWithItems.transaction
    val editableItems = remember(txn.id) {
        mutableStateListOf<TransactionItemDraft>().apply {
            addAll(
                txnWithItems.items.map {
                    TransactionItemDraft(
                        productId = it.productId,
                        productNameSnapshot = it.productNameSnapshot,
                        skuSnapshot = it.skuSnapshot,
                        qty = it.qty,
                        unitCost = it.unitCost,
                        unitPrice = it.unitPrice
                    )
                }
            )
        }
    }
    var selectedCustomerId by remember { mutableStateOf(txn.customerId) }
    var showCustomerMenu by remember { mutableStateOf(false) }
    var discountType by remember { mutableStateOf(DiscountType.fromStorage(txn.discountType)) }
    var discountInput by remember { mutableStateOf(if (txn.discountValue > 0) Formatters.qty(txn.discountValue) else "") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.fromLabel(txn.paymentMethod)) }

    val selectedCustomerName = customers.firstOrNull { it.id == selectedCustomerId }?.name ?: "Walk-in Customer"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${txn.id}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box {
                    OutlinedButton(
                        onClick = { showCustomerMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedCustomerName, modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "Customer")
                    }
                    DropdownMenu(
                        expanded = showCustomerMenu,
                        onDismissRequest = { showCustomerMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Walk-in Customer") },
                            onClick = {
                                selectedCustomerId = null
                                showCustomerMenu = false
                            }
                        )
                        customers.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.name) },
                                onClick = {
                                    selectedCustomerId = c.id
                                    showCustomerMenu = false
                                }
                            )
                        }
                    }
                }

                editableItems.forEachIndexed { index, item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.productNameSnapshot, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    Formatters.currency(item.unitPrice, currency),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (item.qty > 1.0) {
                                        editableItems[index] = item.copy(qty = item.qty - 1.0)
                                    }
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                            }
                            Text(
                                text = Formatters.qty(item.qty),
                                style = MonoTextStyle,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = { editableItems[index] = item.copy(qty = item.qty + 1.0) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase")
                            }
                            if (editableItems.size > 1) {
                                IconButton(
                                    onClick = { editableItems.removeAt(index) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove item",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(0.95f)) {
                        SegmentedButton(
                            selected = discountType == DiscountType.FIXED,
                            onClick = { discountType = DiscountType.FIXED },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text(currency) }
                        SegmentedButton(
                            selected = discountType == DiscountType.PERCENT,
                            onClick = { discountType = DiscountType.PERCENT },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text("%") }
                    }
                    OutlinedTextField(
                        value = discountInput,
                        onValueChange = { discountInput = Formatters.filterDecimalInput(it) },
                        label = { Text("Discount") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.05f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.forEach { pm ->
                        FilterChip(
                            selected = paymentMethod == pm,
                            onClick = { paymentMethod = pm },
                            label = { Text(pm.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dVal = discountInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onSave(editableItems.toList(), selectedCustomerId, discountType, dVal, paymentMethod)
                },
                modifier = Modifier.testTag("save_transaction_edit_button")
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
