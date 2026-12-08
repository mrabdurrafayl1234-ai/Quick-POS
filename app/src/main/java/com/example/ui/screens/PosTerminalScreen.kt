package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.CustomerEntity
import com.example.data.local.ProductEntity
import com.example.data.local.TransactionWithItems
import com.example.data.repository.AppSettings
import com.example.data.repository.CartItem
import com.example.data.repository.DiscountType
import com.example.data.repository.PaymentMethod
import com.example.ui.components.BarcodeCanvasView
import com.example.ui.components.ProductBannerImage
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.QuickPosTopBar
import com.example.ui.components.SearchBarField
import com.example.ui.components.VerticalGridScroller
import com.example.ui.components.VerticalListScroller
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosTerminalScreen(
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    cartItems: List<CartItem>,
    selectedCustomerId: String?,
    discountType: DiscountType,
    discountInput: String,
    paymentMethod: PaymentMethod,
    completedReceipt: TransactionWithItems?,
    settings: AppSettings,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onAddToCart: (ProductEntity) -> Unit,
    onUpdateQty: (String, Double) -> Unit,
    onUpdatePrice: (String, Double) -> Unit,
    onRemoveCartItem: (String) -> Unit,
    onClearCart: () -> Unit,
    onSelectCustomer: (String?) -> Unit,
    onSetDiscountType: (DiscountType) -> Unit,
    onSetDiscountInput: (String) -> Unit,
    onSetPaymentMethod: (PaymentMethod) -> Unit,
    onCheckout: () -> Unit,
    onPrintReceipt: (TransactionWithItems) -> Unit,
    onShareReceiptPdf: (TransactionWithItems) -> Unit,
    onDismissReceipt: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    var showCategoryDropdown by remember { mutableStateOf(false) }
    var showCartSheet by remember { mutableStateOf(false) }

    val categories = remember(products) {
        listOf("All Categories") + products.map { it.category }.distinct().sorted()
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            val matchesCat = selectedCategory == "All Categories" || p.category == selectedCategory
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                p.name.contains(q, ignoreCase = true) ||
                p.sku.contains(q, ignoreCase = true) ||
                p.category.contains(q, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    val totalCartCount = remember(cartItems) { cartItems.size }

    fun submitSkuSearch(raw: String, clearIfMatched: Boolean) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val exactSku = products.firstOrNull {
            it.sku.equals(trimmed, ignoreCase = true)
        }
        if (exactSku != null) {
            onAddToCart(exactSku)
            if (clearIfMatched) searchQuery = ""
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 820.dp

        LaunchedEffect(isWide) {
            if (isWide) showCartSheet = false
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                QuickPosTopBar(
                    title = "POS Terminal",
                    subtitle = settings.businessName,
                    showMenuButton = showMenuButton,
                    onMenuClick = onMenuClick
                )
            },
            floatingActionButton = {
                if (!isWide) {
                    FloatingActionButton(
                        onClick = { showCartSheet = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .testTag("open_cart_fab")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BadgedBox(
                                badge = {
                                    if (totalCartCount > 0) {
                                        Badge {
                                            Text("$totalCartCount")
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ShoppingCart,
                                    contentDescription = "Open Cart"
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            val subtotal = cartItems.sumOf { it.lineTotal }
                            Text(
                                text = if (cartItems.isEmpty()) "Cart"
                                else Formatters.currency(subtotal, settings.currency),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Catalog column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Search + Category Filter
                    SearchBarField(
                        query = searchQuery,
                        onQueryChange = { query ->
                            if (query.endsWith("\n") || query.endsWith("\r")) {
                                val clean = query.trimEnd('\n', '\r')
                                searchQuery = clean
                                submitSkuSearch(clean, clearIfMatched = true)
                            } else {
                                searchQuery = query
                            }
                        },
                        placeholder = "Search products...",
                        testTag = "pos_search_input",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { submitSkuSearch(searchQuery, clearIfMatched = true) },
                            onDone = { submitSkuSearch(searchQuery, clearIfMatched = true) }
                        )
                    )

                    Spacer(Modifier.height(10.dp))

                    Box {
                        OutlinedButton(
                            onClick = { showCategoryDropdown = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("pos_category_filter")
                        ) {
                            Text(selectedCategory)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select category")
                        }
                        DropdownMenu(
                            expanded = showCategoryDropdown,
                            onDismissRequest = { showCategoryDropdown = false }
                        ) {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat) },
                                    onClick = {
                                        selectedCategory = cat
                                        showCategoryDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    if (filteredProducts.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching products found",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val gridState = rememberLazyGridState()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Adaptive(minSize = 164.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(end = 18.dp, bottom = 88.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredProducts, key = { it.id }) { product ->
                                    PosProductCard(
                                        product = product,
                                        currency = settings.currency,
                                        inCartQty = cartItems.firstOrNull { it.productId == product.id }?.qty ?: 0.0,
                                        onClick = { onAddToCart(product) }
                                    )
                                }
                            }
                            VerticalGridScroller(
                                gridState = gridState,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight()
                                    .padding(top = 2.dp, bottom = 88.dp),
                                testTag = "pos_products_scroller"
                            )
                        }
                    }
                }

                // Side-by-side persistent cart on wide tablets
                if (isWide) {
                    Surface(
                        modifier = Modifier
                            .width(380.dp)
                            .fillMaxHeight(),
                        tonalElevation = 2.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        CartSheetContent(
                            cartItems = cartItems,
                            customers = customers,
                            selectedCustomerId = selectedCustomerId,
                            discountType = discountType,
                            discountInput = discountInput,
                            paymentMethod = paymentMethod,
                            settings = settings,
                            showCloseButton = false,
                            onClose = {},
                            onClearCart = onClearCart,
                            onSelectCustomer = onSelectCustomer,
                            onUpdateQty = onUpdateQty,
                            onUpdatePrice = onUpdatePrice,
                            onRemoveItem = onRemoveCartItem,
                            onSetDiscountType = onSetDiscountType,
                            onSetDiscountInput = onSetDiscountInput,
                            onSetPaymentMethod = onSetPaymentMethod,
                            onCheckout = onCheckout
                        )
                    }
                }
            }
        }
    }

    if (showCartSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = sheetState,
            dragHandle = null
        ) {
            CartSheetContent(
                cartItems = cartItems,
                customers = customers,
                selectedCustomerId = selectedCustomerId,
                discountType = discountType,
                discountInput = discountInput,
                paymentMethod = paymentMethod,
                settings = settings,
                showCloseButton = true,
                onClose = { showCartSheet = false },
                onClearCart = onClearCart,
                onSelectCustomer = onSelectCustomer,
                onUpdateQty = onUpdateQty,
                onUpdatePrice = onUpdatePrice,
                onRemoveItem = onRemoveCartItem,
                onSetDiscountType = onSetDiscountType,
                onSetDiscountInput = onSetDiscountInput,
                onSetPaymentMethod = onSetPaymentMethod,
                onCheckout = {
                    showCartSheet = false
                    onCheckout()
                }
            )
        }
    }

    if (completedReceipt != null) {
        ReceiptCompleteDialog(
            txnWithItems = completedReceipt,
            settings = settings,
            onPrint = { onPrintReceipt(completedReceipt) },
            onSharePdf = { onShareReceiptPdf(completedReceipt) },
            onDone = onDismissReceipt
        )
    }
}

@Composable
private fun PosProductCard(
    product: ProductEntity,
    currency: String,
    inCartQty: Double,
    onClick: () -> Unit
) {
    val outOfStock = product.stockQty <= 0.0
    val lowStock = !outOfStock && product.stockQty <= product.lowStockThreshold

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (outOfStock) 0.55f else 1f)
            .clickable(enabled = !outOfStock, onClick = onClick)
            .testTag("pos_product_card_${product.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (inCartQty > 0.0) 1.5.dp else 1.dp,
            color = if (inCartQty > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
            ) {
                ProductBannerImage(
                    imagePath = product.imagePath,
                    productName = product.name,
                    modifier = Modifier.fillMaxSize()
                )
                if (inCartQty > 0.0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "${Formatters.qty(inCartQty)} in cart",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "${Formatters.qty(product.stockQty)} left",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = when {
                            outOfStock -> ExpenseRed
                            lowStock -> WarningAmber
                            else -> ProfitGreen
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    minLines = 2
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = product.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = Formatters.currency(product.sellingPrice, currency),
                    style = MonoTextStyle.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartSheetContent(
    cartItems: List<CartItem>,
    customers: List<CustomerEntity>,
    selectedCustomerId: String?,
    discountType: DiscountType,
    discountInput: String,
    paymentMethod: PaymentMethod,
    settings: AppSettings,
    showCloseButton: Boolean,
    onClose: () -> Unit,
    onClearCart: () -> Unit,
    onSelectCustomer: (String?) -> Unit,
    onUpdateQty: (String, Double) -> Unit,
    onUpdatePrice: (String, Double) -> Unit,
    onRemoveItem: (String) -> Unit,
    onSetDiscountType: (DiscountType) -> Unit,
    onSetDiscountInput: (String) -> Unit,
    onSetPaymentMethod: (PaymentMethod) -> Unit,
    onCheckout: () -> Unit
) {
    val currency = settings.currency
    var showCustomerMenu by remember { mutableStateOf(false) }
    var editingCartItem by remember { mutableStateOf<CartItem?>(null) }

    val selectedCustomerName = remember(customers, selectedCustomerId) {
        customers.firstOrNull { it.id == selectedCustomerId }?.name ?: "Walk-in Customer"
    }

    val subtotal = cartItems.sumOf { it.lineTotal }
    val rawDiscount = discountInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val discountAmount = when (discountType) {
        DiscountType.FIXED -> rawDiscount.coerceAtMost(subtotal)
        DiscountType.PERCENT -> subtotal * (rawDiscount.coerceAtMost(100.0) / 100.0)
    }
    val afterDiscount = (subtotal - discountAmount).coerceAtLeast(0.0)
    val taxAmount = afterDiscount * (settings.taxRatePercent.coerceAtLeast(0.0) / 100.0)
    val totalAmount = afterDiscount + taxAmount

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val sheetProductsMaxHeight = if (constraints.hasBoundedHeight) {
            (maxHeight * 0.30f).coerceIn(110.dp, 196.dp)
        } else {
            196.dp
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (!showCloseButton) Modifier.fillMaxHeight() else Modifier)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Cart (${cartItems.size} items)",
                    style = MaterialTheme.typography.titleLarge
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (cartItems.isNotEmpty()) {
                        TextButton(
                            onClick = onClearCart,
                            modifier = Modifier.testTag("cart_clear_all_button")
                        ) {
                            Text("Clear all", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (showCloseButton) {
                        IconButton(onClick = onClose, modifier = Modifier.testTag("cart_close_button")) {
                            Icon(Icons.Filled.Close, contentDescription = "Close cart")
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            if (cartItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingCart,
                            contentDescription = "Empty Cart",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Cart is empty",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // Customer Selector
                Box {
                    OutlinedButton(
                        onClick = { showCustomerMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cart_customer_selector"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = "Customer")
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = selectedCustomerName,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select customer")
                    }
                    DropdownMenu(
                        expanded = showCustomerMenu,
                        onDismissRequest = { showCustomerMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Walk-in Customer") },
                            onClick = {
                                onSelectCustomer(null)
                                showCustomerMenu = false
                            }
                        )
                        customers.forEach { cust ->
                            DropdownMenuItem(
                                text = { Text(cust.name) },
                                onClick = {
                                    onSelectCustomer(cust.id)
                                    showCustomerMenu = false
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Cart products with dedicated LazyColumn + VerticalListScroller
                val productsListState = rememberLazyListState()
                val canScrollProducts by remember(productsListState) {
                    derivedStateOf {
                        productsListState.canScrollBackward || productsListState.canScrollForward
                    }
                }
                Box(
                    modifier = if (!showCloseButton) {
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = sheetProductsMaxHeight)
                    }
                ) {
                    LazyColumn(
                        state = productsListState,
                        modifier = (if (!showCloseButton) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                            .testTag("cart_products_list"),
                        contentPadding = PaddingValues(end = if (canScrollProducts) 24.dp else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(cartItems, key = { it.productId }) { item ->
                            CartProductRow(
                                item = item,
                                currency = currency,
                                onUpdateQty = onUpdateQty,
                                onRemoveItem = onRemoveItem,
                                onEditItem = { editingCartItem = item }
                            )
                        }
                    }
                    VerticalListScroller(
                        listState = productsListState,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(),
                        testTag = "cart_items_scroller"
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Checkout controls (Discount, Payment, Totals, Charge)
                val footerScrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (showCloseButton) Modifier.weight(1f, fill = false) else Modifier)
                        .verticalScroll(footerScrollState),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Discount controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(0.95f)) {
                            SegmentedButton(
                                selected = discountType == DiscountType.FIXED,
                                onClick = { onSetDiscountType(DiscountType.FIXED) },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                            ) {
                                Text(currency)
                            }
                            SegmentedButton(
                                selected = discountType == DiscountType.PERCENT,
                                onClick = { onSetDiscountType(DiscountType.PERCENT) },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                            ) {
                                Text("%")
                            }
                        }

                        OutlinedTextField(
                            value = discountInput,
                            onValueChange = { onSetDiscountInput(Formatters.filterDecimalInput(it)) },
                            label = { Text("Discount") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1.05f)
                                .testTag("cart_discount_input")
                        )
                    }

                    // Payment Method selector
                    Text("Payment Method", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { onSetPaymentMethod(method) },
                                label = { Text(method.label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("payment_method_${method.label.lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    // Order Totals
                    SummaryLine("Subtotal", Formatters.currency(subtotal, currency))
                    if (discountAmount > 0.0) {
                        SummaryLine("Discount", "-${Formatters.currency(discountAmount, currency)}")
                    }
                    SummaryLine("Tax", Formatters.currency(taxAmount, currency))
                    SummaryLine(
                        "Total",
                        Formatters.currency(totalAmount, currency),
                        bold = true
                    )

                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onCheckout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("charge_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Charge ${Formatters.currency(totalAmount, currency)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }

    editingCartItem?.let { item ->
        EditCartItemDialog(
            item = item,
            currency = currency,
            onDismiss = { editingCartItem = null },
            onApply = { newQty, newUnitPrice ->
                onUpdatePrice(item.productId, newUnitPrice)
                onUpdateQty(item.productId, newQty)
                editingCartItem = null
            }
        )
    }
}

@Composable
private fun CartProductRow(
    item: CartItem,
    currency: String,
    onUpdateQty: (String, Double) -> Unit,
    onRemoveItem: (String) -> Unit,
    onEditItem: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cart_product_row_${item.productId}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductThumbnail(
                imagePath = item.imagePath,
                productName = item.name,
                sizeDp = 38
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onEditItem)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${Formatters.currency(item.unitPrice, currency)} ea.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit ${item.name} amount",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onUpdateQty(item.productId, item.qty - 1.0) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity")
                }
                CartInlineQuantityField(
                    qty = item.qty,
                    productId = item.productId,
                    onQtyCommitted = { newQty -> onUpdateQty(item.productId, newQty) }
                )
                IconButton(
                    onClick = { onUpdateQty(item.productId, item.qty + 1.0) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase quantity")
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.padding(start = 6.dp)
            ) {
                Text(
                    text = Formatters.currency(item.lineTotal, currency),
                    style = MonoTextStyle.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.clickable(onClick = onEditItem)
                )
                IconButton(
                    onClick = { onRemoveItem(item.productId) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Remove item",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CartInlineQuantityField(
    qty: Double,
    productId: String,
    onQtyCommitted: (Double) -> Unit
) {
    var text by remember(productId) { mutableStateOf(Formatters.qty(qty)) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(qty) {
        val parsed = text.toDoubleOrNull()
        if (!isFocused || parsed == null || kotlin.math.abs(parsed - qty) > 0.0001) {
            text = Formatters.qty(qty)
        }
    }

    Box(
        modifier = Modifier
            .width(54.dp)
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        BasicTextField(
            value = text,
            onValueChange = { raw ->
                val filtered = Formatters.filterDecimalInput(raw)
                text = filtered
                val parsed = filtered.toDoubleOrNull()
                if (parsed != null && parsed > 0.0) {
                    onQtyCommitted(parsed)
                }
            },
            singleLine = true,
            textStyle = MonoTextStyle.copy(
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .onFocusChanged { focusState ->
                    isFocused = focusState.isFocused
                    if (!focusState.isFocused) {
                        val parsed = text.toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            text = Formatters.qty(qty)
                        } else {
                            onQtyCommitted(parsed)
                        }
                    }
                }
                .testTag("cart_qty_input_$productId")
        )
    }
}

@Composable
private fun EditCartItemDialog(
    item: CartItem,
    currency: String,
    onDismiss: () -> Unit,
    onApply: (newQty: Double, newUnitPrice: Double) -> Unit
) {
    var qtyText by remember(item.productId) { mutableStateOf(Formatters.qty(item.qty)) }
    var unitPriceText by remember(item.productId) { mutableStateOf(Formatters.qty(item.unitPrice)) }
    var error by remember { mutableStateOf<String?>(null) }

    val parsedQty = qtyText.toDoubleOrNull() ?: 0.0
    val parsedPrice = unitPriceText.toDoubleOrNull() ?: 0.0
    val previewTotal = (parsedQty * parsedPrice).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Available stock: ${Formatters.qty(item.maxStock)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = Formatters.filterDecimalInput(it) },
                    label = { Text("Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_cart_qty_input")
                )
                OutlinedTextField(
                    value = unitPriceText,
                    onValueChange = { unitPriceText = Formatters.filterDecimalInput(it) },
                    label = { Text("Unit Selling Price ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_cart_price_input")
                )
                Text(
                    text = "Line Total: ${Formatters.currency(previewTotal, currency)}",
                    style = MonoTextStyle.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = qtyText.toDoubleOrNull() ?: 0.0
                    val p = unitPriceText.toDoubleOrNull() ?: -1.0
                    if (q <= 0.0 || p < 0.0) {
                        error = "Enter a valid positive quantity and non-negative price"
                    } else {
                        onApply(q, p)
                    }
                },
                modifier = Modifier.testTag("apply_cart_item_edit_button")
            ) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SummaryLine(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MonoTextStyle.copy(
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        )
    }
}

@Composable
fun ReceiptCompleteDialog(
    txnWithItems: TransactionWithItems,
    settings: AppSettings,
    onPrint: () -> Unit,
    onSharePdf: () -> Unit,
    onDone: () -> Unit
) {
    val txn = txnWithItems.transaction
    val currency = settings.currency

    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Transaction Complete",
                    tint = ProfitGreen,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Transaction Complete",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = settings.businessName.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = Formatters.dateTime(txn.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = Formatters.currency(txn.totalAmount, currency),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${txn.id} • Paid via ${txn.paymentMethod} • ${txn.customerNameSnapshot}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                txnWithItems.items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.productNameSnapshot, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "${Formatters.qty(item.qty)} x ${Formatters.currency(item.unitPrice, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.currency(item.qty * item.unitPrice, currency),
                            style = MonoTextStyle
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                SummaryLine("Subtotal", Formatters.currency(txn.subtotal, currency))
                if (txn.discountAmount > 0.0) {
                    SummaryLine("Discount", "-${Formatters.currency(txn.discountAmount, currency)}")
                }
                if (txn.taxAmount > 0.0) {
                    SummaryLine("Tax", Formatters.currency(txn.taxAmount, currency))
                }
                SummaryLine("Total", Formatters.currency(txn.totalAmount, currency), bold = true)

                Spacer(Modifier.height(14.dp))
                BarcodeCanvasView(code = txn.id)
                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPrint,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_print_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = "Print Receipt")
                        Spacer(Modifier.width(6.dp))
                        Text("Print")
                    }
                    OutlinedButton(
                        onClick = onSharePdf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_pdf_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share Receipt PDF")
                        Spacer(Modifier.width(6.dp))
                        Text("PDF")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("receipt_done_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Done")
                }
            }
        }
    }
}
