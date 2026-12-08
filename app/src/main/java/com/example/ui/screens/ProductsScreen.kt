package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ProductEntity
import com.example.data.repository.AppSettings
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.QuickPosTopBar
import com.example.ui.components.SearchBarField
import com.example.ui.components.VerticalListScroller
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.InfoSky
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters
import com.example.util.ReportRow

@Composable
fun ProductsScreen(
    products: List<ProductEntity>,
    settings: AppSettings,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onSaveProduct: (
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        cost: Double,
        selling: Double,
        stock: Double,
        threshold: Double,
        imagePath: String?,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onCreateCameraTempUri: () -> Uri,
    onCompressImage: (Uri, (String?) -> Unit) -> Unit,
    onExportPdf: (String, String, List<Pair<String, String>>, List<String>, List<ReportRow>) -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val currency = settings.currency
    var searchQuery by remember { mutableStateOf("") }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var productToDelete by remember { mutableStateOf<ProductEntity?>(null) }

    val filteredProducts = remember(products, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) products
        else products.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.sku.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true)
        }
    }

    val totalSellingValue = remember(products) { products.sumOf { it.sellingPrice * it.stockQty } }
    val totalCostValue = remember(products) { products.sumOf { it.costPrice * it.stockQty } }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            QuickPosTopBar(
                title = "Products",
                subtitle = "${products.size} items in catalog",
                showMenuButton = showMenuButton,
                onMenuClick = onMenuClick,
                onExportPdf = {
                    val summary = listOf(
                        "Total Products" to products.size.toString(),
                        "Stock Value (Selling)" to Formatters.currency(totalSellingValue, currency),
                        "Stock Value (Cost)" to Formatters.currency(totalCostValue, currency)
                    )
                    val rows = filteredProducts.map {
                        ReportRow(
                            listOf(
                                it.name,
                                it.sku,
                                it.category,
                                Formatters.currency(it.costPrice, currency),
                                Formatters.currency(it.sellingPrice, currency),
                                Formatters.qty(it.stockQty)
                            )
                        )
                    }
                    onExportPdf(
                        "Product Inventory Report",
                        "Catalog & Stock Valuation",
                        summary,
                        listOf("Product", "SKU", "Category", "Cost", "Selling", "Stock"),
                        rows
                    )
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("add_product_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Product")
                    Spacer(Modifier.width(6.dp))
                    Text("Add Product")
                }
            }
        }
    ) { innerPadding ->
        val listState = rememberLazyListState()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 22.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "Total Products",
                        value = products.size.toString(),
                        icon = Icons.Filled.Inventory2,
                        accentColor = InfoSky,
                        modifier = Modifier.weight(0.85f)
                    )
                    KpiMetricCard(
                        title = "Stock Value (Selling)",
                        value = Formatters.currency(totalSellingValue, currency),
                        icon = Icons.Filled.PriceCheck,
                        accentColor = EmeraldPrimary,
                        modifier = Modifier.weight(1.15f)
                    )
                }
            }
            item {
                KpiMetricCard(
                    title = "Stock Value (Cost)",
                    value = Formatters.currency(totalCostValue, currency),
                    icon = Icons.Filled.MonetizationOn,
                    accentColor = WarningAmber,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search products by name, SKU, or category...",
                    testTag = "products_search_input"
                )
            }

            if (filteredProducts.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "No products found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(filteredProducts, key = { it.id }) { product ->
                    ProductRowCard(
                        product = product,
                        currency = currency,
                        onEdit = { editingProduct = product },
                        onDelete = { productToDelete = product }
                    )
                }
            }
        }
            VerticalListScroller(
                listState = listState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(top = 12.dp, bottom = 92.dp, end = 4.dp),
                testTag = "products_list_scroller"
            )
        }
    }

    if (showAddDialog || editingProduct != null) {
        ProductEditorDialog(
            existing = editingProduct,
            currency = currency,
            onCreateCameraTempUri = onCreateCameraTempUri,
            onCompressImage = onCompressImage,
            onShowMessage = onShowMessage,
            onDismiss = {
                showAddDialog = false
                editingProduct = null
            },
            onSave = { name, sku, category, cost, selling, stock, threshold, imagePath ->
                onSaveProduct(
                    editingProduct?.id,
                    name,
                    sku,
                    category,
                    cost,
                    selling,
                    stock,
                    threshold,
                    imagePath
                ) {
                    showAddDialog = false
                    editingProduct = null
                }
            }
        )
    }

    productToDelete?.let { prod ->
        ConfirmDestructiveDialog(
            title = "Delete Product",
            message = "Delete '${prod.name}' (${prod.sku})? Historical transaction records will preserve item snapshots.",
            confirmText = "Delete",
            onConfirm = {
                onDeleteProduct(prod.id)
                productToDelete = null
            },
            onDismiss = { productToDelete = null }
        )
    }
}

@Composable
private fun ProductRowCard(
    product: ProductEntity,
    currency: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isLow = product.stockQty <= product.lowStockThreshold
    val isOut = product.stockQty <= 0.0

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.clickable(onClick = onEdit),
                contentAlignment = Alignment.BottomEnd
            ) {
                ProductThumbnail(
                    imagePath = product.imagePath,
                    productName = product.name,
                    sizeDp = 68
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    modifier = Modifier.padding(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = "Change ${product.name} photo",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(3.dp)
                            .size(12.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${product.sku} • ${product.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Cost: ${Formatters.currency(product.costPrice, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Sell: ${Formatters.currency(product.sellingPrice, currency)}",
                        style = MonoTextStyle.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = when {
                        isOut -> ExpenseRed.copy(alpha = 0.14f)
                        isLow -> WarningAmber.copy(alpha = 0.16f)
                        else -> ProfitGreen.copy(alpha = 0.14f)
                    }
                ) {
                    Text(
                        text = "Stock: ${Formatters.qty(product.stockQty)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = when {
                            isOut -> ExpenseRed
                            isLow -> WarningAmber
                            else -> ProfitGreen
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Column {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_product_${product.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit ${product.name}")
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_product_${product.id}")
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Delete ${product.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductEditorDialog(
    existing: ProductEntity?,
    currency: String,
    onCreateCameraTempUri: () -> Uri,
    onCompressImage: (Uri, (String?) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, Double, Double, Double, String?) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var sku by remember { mutableStateOf(existing?.sku ?: "AHT-${(1015..9999).random()}") }
    var category by remember { mutableStateOf(existing?.category ?: "Food & Beverage") }
    var cost by remember { mutableStateOf(existing?.costPrice?.let { Formatters.qty(it) } ?: "") }
    var selling by remember { mutableStateOf(existing?.sellingPrice?.let { Formatters.qty(it) } ?: "") }
    var stock by remember { mutableStateOf(existing?.stockQty?.let { Formatters.qty(it) } ?: "0") }
    var threshold by remember { mutableStateOf(existing?.lowStockThreshold?.let { Formatters.qty(it) } ?: "10") }
    var imagePath by remember { mutableStateOf(existing?.imagePath) }
    var pendingCameraUri by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onCompressImage(uri) { savedPath ->
                if (savedPath != null) imagePath = savedPath
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriStr = pendingCameraUri
        pendingCameraUri = null
        val uri = uriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (success && uri != null) {
            onCompressImage(uri) { savedPath ->
                if (savedPath != null) imagePath = savedPath
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Product" else "Edit Product") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        ProductThumbnail(
                            imagePath = imagePath,
                            productName = name.ifBlank { "Product" },
                            sizeDp = 76
                        )
                        if (imagePath != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .padding(2.dp)
                                    .clickable { imagePath = null }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove photo",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .padding(2.dp)
                                        .size(14.dp)
                                )
                            }
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    onShowMessage("No photo picker available on this device")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_product_gallery_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = "Pick from Gallery")
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery")
                        }
                        OutlinedButton(
                            onClick = {
                                try {
                                    val uri = onCreateCameraTempUri()
                                    pendingCameraUri = uri.toString()
                                    cameraLauncher.launch(uri)
                                } catch (_: ActivityNotFoundException) {
                                    pendingCameraUri = null
                                    onShowMessage("No camera app available on this device")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("capture_product_camera_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = "Take Photo")
                            Spacer(Modifier.width(6.dp))
                            Text("Camera")
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                )
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it },
                    label = { Text("SKU *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_sku_input")
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_category_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cost,
                        onValueChange = { cost = Formatters.filterDecimalInput(it) },
                        label = { Text("Cost ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_cost_input")
                    )
                    OutlinedTextField(
                        value = selling,
                        onValueChange = { selling = Formatters.filterDecimalInput(it) },
                        label = { Text("Selling ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_selling_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stock,
                        onValueChange = { stock = Formatters.filterDecimalInput(it) },
                        label = { Text("Stock Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_stock_input")
                    )
                    OutlinedTextField(
                        value = threshold,
                        onValueChange = { threshold = Formatters.filterDecimalInput(it) },
                        label = { Text("Low Alert") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val c = if (cost.isBlank()) 0.0 else cost.toDoubleOrNull()
                    val s = if (selling.isBlank()) 0.0 else selling.toDoubleOrNull()
                    val q = if (stock.isBlank()) 0.0 else stock.toDoubleOrNull()
                    val t = if (threshold.isBlank()) 10.0 else threshold.toDoubleOrNull()
                    if (name.isBlank() || sku.isBlank()) {
                        error = "Name and SKU are required"
                    } else if (c == null || s == null || q == null || t == null) {
                        error = "Enter valid numeric values for prices, stock, and alert threshold"
                    } else {
                        error = null
                        onSave(name, sku, category, c, s, q, t, imagePath)
                    }
                },
                modifier = Modifier.testTag("save_product_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
