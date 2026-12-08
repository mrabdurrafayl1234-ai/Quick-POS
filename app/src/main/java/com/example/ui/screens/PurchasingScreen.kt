package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseWithItems
import com.example.data.repository.AppSettings
import com.example.data.repository.PaymentMethod
import com.example.data.repository.PurchaseItemDraft
import com.example.data.repository.PurchaseStatus
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.QuickPosTopBar
import com.example.ui.components.SearchBarField
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.InfoSky
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters
import com.example.util.ReportRow

@Composable
fun PurchasingScreen(
    purchases: List<PurchaseWithItems>,
    products: List<ProductEntity>,
    settings: AppSettings,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onCreatePurchase: (String, PurchaseStatus, PaymentMethod, List<PurchaseItemDraft>, () -> Unit) -> Unit,
    onUpdatePurchase: (String, String, PurchaseStatus, PaymentMethod, List<PurchaseItemDraft>, () -> Unit) -> Unit,
    onDeletePurchase: (String) -> Unit,
    onExportPdf: (String, String, List<Pair<String, String>>, List<String>, List<ReportRow>) -> Unit
) {
    val currency = settings.currency
    var searchQuery by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var showNewDialog by remember { mutableStateOf(false) }
    var editingPurchase by remember { mutableStateOf<PurchaseWithItems?>(null) }
    var deletingPurchase by remember { mutableStateOf<PurchaseWithItems?>(null) }

    val filtered = remember(purchases, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) purchases
        else purchases.filter {
            it.purchase.supplierName.contains(q, ignoreCase = true) ||
                it.purchase.id.contains(q, ignoreCase = true)
        }
    }

    val totalCount = purchases.size
    val receivedCount = purchases.count { it.purchase.status == PurchaseStatus.RECEIVED.storageValue }
    val pendingCount = purchases.count { it.purchase.status == PurchaseStatus.PENDING.storageValue }
    val totalSpent = purchases.sumOf { it.purchase.totalAmount }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            QuickPosTopBar(
                title = "Purchasing",
                subtitle = "$totalCount supplier orders",
                showMenuButton = showMenuButton,
                onMenuClick = onMenuClick,
                onExportPdf = {
                    val summary = listOf(
                        "Total Purchases" to totalCount.toString(),
                        "Received" to receivedCount.toString(),
                        "Pending" to pendingCount.toString(),
                        "Total Spent" to Formatters.currency(totalSpent, currency)
                    )
                    val rows = filtered.map { pwi ->
                        val p = pwi.purchase
                        ReportRow(
                            listOf(
                                p.id,
                                p.supplierName,
                                p.status,
                                p.paymentMethod,
                                Formatters.dateOnly(p.createdAt),
                                Formatters.currency(p.totalAmount, currency)
                            )
                        )
                    }
                    onExportPdf(
                        "Purchasing Report",
                        "Supplier Procurement & Stock Receipts",
                        summary,
                        listOf("PO #", "Supplier", "Status", "Payment", "Date", "Total"),
                        rows
                    )
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewDialog = true },
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("new_purchase_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "New Purchase")
                    Spacer(Modifier.width(6.dp))
                    Text("New Purchase")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "Total Purchases",
                            value = totalCount.toString(),
                            icon = Icons.Filled.LocalShipping,
                            accentColor = InfoSky,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Total Spent",
                            value = Formatters.currency(totalSpent, currency),
                            icon = Icons.Filled.ShoppingBag,
                            accentColor = EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "Received",
                            value = receivedCount.toString(),
                            icon = Icons.Filled.CheckCircle,
                            accentColor = ProfitGreen,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Pending",
                            value = pendingCount.toString(),
                            icon = Icons.Filled.PendingActions,
                            accentColor = WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search purchases by supplier or PO #...",
                    testTag = "purchases_search_input"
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
                            text = "No purchase orders found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(filtered, key = { it.purchase.id }) { pwi ->
                    val p = pwi.purchase
                    val isExpanded = expandedId == p.id
                    val isReceived = p.status == PurchaseStatus.RECEIVED.storageValue

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedId = if (isExpanded) null else p.id },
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.supplierName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${p.id} • ${Formatters.dateOnly(p.createdAt)} • ${p.paymentMethod}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isReceived) ProfitGreen.copy(alpha = 0.14f) else WarningAmber.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = p.status,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isReceived) ProfitGreen else WarningAmber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${pwi.items.size} line items",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = Formatters.currency(p.totalAmount, currency),
                                        style = MonoTextStyle.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = "Expand purchase items"
                                    )
                                }
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(modifier = Modifier.padding(top = 10.dp)) {
                                    HorizontalDivider()
                                    Spacer(Modifier.height(8.dp))
                                    pwi.items.forEach { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 3.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${item.productNameSnapshot} (${Formatters.qty(item.qty)} x ${Formatters.currency(item.unitCost, currency)})",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = Formatters.currency(item.qty * item.unitCost, currency),
                                                style = MonoTextStyle
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        IconButton(onClick = { editingPurchase = pwi }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit Purchase")
                                        }
                                        IconButton(onClick = { deletingPurchase = pwi }) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete Purchase",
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
        }
    }

    if (showNewDialog || editingPurchase != null) {
        PurchaseEditorDialog(
            existing = editingPurchase,
            products = products,
            currency = currency,
            onDismiss = {
                showNewDialog = false
                editingPurchase = null
            },
            onSave = { supplier, status, payment, items ->
                val existing = editingPurchase
                if (existing == null) {
                    onCreatePurchase(supplier, status, payment, items) {
                        showNewDialog = false
                    }
                } else {
                    onUpdatePurchase(existing.purchase.id, supplier, status, payment, items) {
                        editingPurchase = null
                    }
                }
            }
        )
    }

    deletingPurchase?.let { pwi ->
        ConfirmDestructiveDialog(
            title = "Delete Purchase ${pwi.purchase.id}?",
            message = if (pwi.purchase.status == PurchaseStatus.RECEIVED.storageValue) {
                "Deleting this received purchase will reverse the received stock quantities from inventory and update Total Spent."
            } else {
                "Delete this pending purchase order from ${pwi.purchase.supplierName}?"
            },
            confirmText = "Delete",
            onConfirm = {
                onDeletePurchase(pwi.purchase.id)
                deletingPurchase = null
            },
            onDismiss = { deletingPurchase = null }
        )
    }
}

@Composable
private fun PurchaseEditorDialog(
    existing: PurchaseWithItems?,
    products: List<ProductEntity>,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (String, PurchaseStatus, PaymentMethod, List<PurchaseItemDraft>) -> Unit
) {
    var supplier by remember { mutableStateOf(existing?.purchase?.supplierName ?: "") }
    var status by remember {
        mutableStateOf(
            existing?.purchase?.status?.let { PurchaseStatus.fromStorage(it) } ?: PurchaseStatus.RECEIVED
        )
    }
    var paymentMethod by remember {
        mutableStateOf(
            existing?.purchase?.paymentMethod?.let { PaymentMethod.fromLabel(it) } ?: PaymentMethod.CASH
        )
    }

    val draftItems = remember(existing?.purchase?.id) {
        mutableStateListOf<PurchaseItemDraft>().apply {
            if (existing != null) {
                addAll(
                    existing.items.map {
                        PurchaseItemDraft(it.productId, it.productNameSnapshot, it.qty, it.unitCost)
                    }
                )
            }
        }
    }

    var selectedProduct by remember { mutableStateOf(products.firstOrNull()) }
    var showProductMenu by remember { mutableStateOf(false) }
    var qtyInput by remember { mutableStateOf("10") }
    var costInput by remember {
        mutableStateOf(products.firstOrNull()?.costPrice?.let { Formatters.qty(it) } ?: "")
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Purchase Order" else "Edit ${existing.purchase.id}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = { Text("Supplier Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("purchase_supplier_input")
                )

                Text("Fulfillment Status", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PurchaseStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("Payment Method", style = MaterialTheme.typography.labelMedium)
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

                HorizontalDivider()
                Text("Add Item from Catalog", style = MaterialTheme.typography.labelMedium)

                Box {
                    OutlinedButton(
                        onClick = { showProductMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedProduct?.name ?: "Select Product", modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select product")
                    }
                    DropdownMenu(
                        expanded = showProductMenu,
                        onDismissRequest = { showProductMenu = false }
                    ) {
                        products.forEach { prod ->
                            DropdownMenuItem(
                                text = { Text("${prod.name} (${Formatters.qty(prod.stockQty)} in stock)") },
                                onClick = {
                                    selectedProduct = prod
                                    costInput = Formatters.qty(prod.costPrice)
                                    showProductMenu = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = Formatters.filterDecimalInput(it) },
                        label = { Text("Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = costInput,
                        onValueChange = { costInput = Formatters.filterDecimalInput(it) },
                        label = { Text("Unit Cost ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedButton(
                    onClick = {
                        val prod = selectedProduct
                        val q = qtyInput.toDoubleOrNull()
                        val c = if (costInput.isBlank()) 0.0 else costInput.toDoubleOrNull()
                        if (prod == null) {
                            error = "Select a product first"
                        } else if (q == null || q <= 0.0 || c == null || c < 0.0) {
                            error = "Enter a valid positive quantity and non-negative unit cost"
                        } else {
                            error = null
                            draftItems += PurchaseItemDraft(prod.id, prod.name, q, c)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add line item")
                    Spacer(Modifier.width(6.dp))
                    Text("Add Line Item")
                }

                draftItems.forEachIndexed { idx, item ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.productNameSnapshot, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "${Formatters.qty(item.qty)} x ${Formatters.currency(item.unitCost, currency)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            IconButton(
                                onClick = { draftItems.removeAt(idx) },
                                modifier = Modifier.size(32.dp)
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

                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (supplier.isBlank()) {
                        error = "Supplier name is required"
                    } else if (draftItems.isEmpty()) {
                        error = "Add at least one item"
                    } else {
                        onSave(supplier, status, paymentMethod, draftItems.toList())
                    }
                },
                modifier = Modifier.testTag("save_purchase_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
