package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.navigation.QuickPosDestination
import com.example.ui.navigation.QuickPosRoutes
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.PosTerminalScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.ProfitLossScreen
import com.example.ui.screens.PurchasingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import kotlinx.coroutines.launch

@Composable
fun QuickPosAppShell(
    viewModel: QuickPosViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val biometricKeys by viewModel.biometricKeys.collectAsStateWithLifecycle()
    val dashboardSummary by viewModel.dashboardSummary.collectAsStateWithLifecycle()

    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val lockChecked by viewModel.lockChecked.collectAsStateWithLifecycle()
    val lockError by viewModel.lockError.collectAsStateWithLifecycle()

    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val selectedCustomerId by viewModel.selectedCustomerId.collectAsStateWithLifecycle()
    val discountType by viewModel.discountType.collectAsStateWithLifecycle()
    val discountInput by viewModel.discountInput.collectAsStateWithLifecycle()
    val paymentMethod by viewModel.selectedPaymentMethod.collectAsStateWithLifecycle()
    val completedReceipt by viewModel.completedReceipt.collectAsStateWithLifecycle()
    val importCandidates by viewModel.importFolderCandidates.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.ensurePosFolderSyncedOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (!lockChecked) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    if (isLocked && settings.passwordEnabled) {
        LockScreen(
            businessName = settings.businessName,
            biometricCount = biometricKeys.size,
            errorMessage = lockError,
            onUnlockPassword = { viewModel.unlockWithPassword(it) },
            onUnlockBiometricSuccess = { viewModel.unlockViaBiometric() }
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: QuickPosRoutes.ROUTE_DASHBOARD
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun navigateTo(route: String) {
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(QuickPosRoutes.ROUTE_DASHBOARD) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        scope.launch { drawerState.close() }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 900.dp

        val mainContent: @Composable (showMenuButton: Boolean) -> Unit = { showMenuBtn ->
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = QuickPosRoutes.ROUTE_DASHBOARD
                    ) {
                        composable(QuickPosRoutes.ROUTE_DASHBOARD) {
                            DashboardScreen(
                                summary = dashboardSummary,
                                recentTransactions = transactions,
                                settings = settings,
                                showMenuButton = showMenuBtn,
                                onMenuClick = { scope.launch { drawerState.open() } },
                                onOpenPosTerminal = { navigateTo(QuickPosRoutes.ROUTE_POS_TERMINAL) },
                                onOpenTransactions = { navigateTo(QuickPosRoutes.ROUTE_TRANSACTIONS) },
                                onExportPdf = viewModel::exportReportPdf
                            )
                        }
                        composable(QuickPosRoutes.ROUTE_POS_TERMINAL) {
                            PosTerminalScreen(
                                products = products,
                                customers = customers,
                                cartItems = cartItems,
                                selectedCustomerId = selectedCustomerId,
                                discountType = discountType,
                                discountInput = discountInput,
                                paymentMethod = paymentMethod,
                                completedReceipt = completedReceipt,
                                settings = settings,
                                showMenuButton = showMenuBtn,
                                onMenuClick = { scope.launch { drawerState.open() } },
                                onAddToCart = viewModel::addProductToCart,
                                onUpdateQty = viewModel::updateCartItemQty,
                                onUpdatePrice = viewModel::updateCartItemPrice,
                                onRemoveCartItem = viewModel::removeCartItem,
                                onClearCart = viewModel::clearCart,
                                onSelectCustomer = viewModel::selectCustomerForCart,
                                onSetDiscountType = viewModel::setDiscountType,
                                onSetDiscountInput = viewModel::setDiscountInput,
                                onSetPaymentMethod = viewModel::setPaymentMethod,
                                onCheckout = { viewModel.checkoutSale() },
                                onPrintReceipt = viewModel::printReceipt,
                                onShareReceiptPdf = viewModel::shareReceiptPdf,
                                onDismissReceipt = viewModel::dismissCompletedReceipt
                            )
                        }
                        composable(QuickPosRoutes.ROUTE_PRODUCTS) {
                            ProductsScreen(
                                products = products,
                                settings = settings,
                                showMenuButton = showMenuBtn,
                                onMenuClick = { scope.launch { drawerState.open() } },
                                onSaveProduct = viewModel::saveProduct,
                                onDeleteProduct = viewModel::deleteProduct,
                                onCreateCameraTempUri = viewModel::createCameraTempUri,
                                onCompressImage = viewModel::compressAndSaveImage,
                                onExportPdf = viewModel::exportReportPdf,
                                onShowMessage = viewModel::showMessage
                            )
                        }
                        composable(QuickPosRoutes.ROUTE_CUSTOMERS) {
                            CustomersScreen(
                                customers = customers,
                                settings = settings,
                                showMenuButton = showMenuBtn,
                                onMenuClick = { scope.launch { drawerState.open() } },
                                onSaveCustomer = viewModel::saveCustomer,
                                onDeleteCustomer = viewModel::deleteCustomer,
                                onExportPdf = viewModel::exportReportPdf
                            )
                        }
                        composable(QuickPosRoutes.ROUTE_TRANSACTIONS) {
                            TransactionsScreen(
                                transactions = transactions,
                                customers = customers,
                                settings = settings,
                                showMenuButton = showMenuBtn,
                                onMenuClick = { scope.launch { drawerState.open() } },
                                onUpdateTransaction = viewModel::updateTransaction,
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onPrintReceipt = viewModel::printReceipt,
                                onShareReceiptPdf = viewModel::shareReceiptPdf,
                                onExportPdf = viewModel::exportReportPdf
                            )
                        }
                        composable(QuickPosRoutes.ROUTE_PROFIT_LOSS) {
                            ProfitLossScreen(
                                transactions = transactions,
                                expenses = expenses,
                                settings = settings,
                                computePnl = viewModel::computeProfitAndLoss,
                                showMenuButton = showMenuBtn,
                                onMenuClick = { scope.launch { drawerState.open() } },
                                onExportPdf = viewModel::exportReportPdf
                            )
                        }
                        composable(QuickPosRoutes.ROUTE_EXPENSES) {
                            ExpensesScreen(
                                expenses = expenses,
                                settings = settings,
                                showMenuButton = showMenuBtn,
                                onMenuClick = { scope.launch { drawerState.open() } },
                                onSaveExpense = viewModel::saveExpense,
                                onDeleteExpense = viewModel::deleteExpense,
                                onExportPdf = viewModel::exportReportPdf
                            )
                        }
                        composable(QuickPosRoutes.ROUTE_PURCHASING) {
                            PurchasingScreen(
                                purchases = purchases,
                                products = products,
                                settings = settings,
                                showMenuButton = showMenuBtn,
                                onMenuClick = { scope.launch { drawerState.open() } },
                                onCreatePurchase = viewModel::createPurchase,
                                onUpdatePurchase = viewModel::updatePurchase,
                                onDeletePurchase = viewModel::deletePurchase,
                                onExportPdf = viewModel::exportReportPdf
                            )
                        }
                        composable(QuickPosRoutes.ROUTE_SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                biometricKeys = biometricKeys,
                                activePosFolderLabel = viewModel.activePosFolderLabel(settings.posFolderUri),
                                importCandidates = importCandidates,
                                showMenuButton = showMenuBtn,
                                onMenuClick = { scope.launch { drawerState.open() } },
                                onChangePassword = viewModel::changePassword,
                                onRemovePassword = viewModel::removePassword,
                                onRegisterBiometric = viewModel::registerBiometricKey,
                                onDeleteBiometric = viewModel::deleteBiometricKey,
                                onSaveBusinessProfile = viewModel::saveBusinessProfile,
                                onSaveCurrency = viewModel::saveCurrency,
                                onSyncPosFolder = viewModel::syncPosFolderNow,
                                onSelectPosFolder = viewModel::setCustomPosFolderUri,
                                onResetPosFolder = viewModel::resetStorageLocation,
                                onImportDataFolder = viewModel::inspectDataFolderForImport,
                                onConfirmImportCandidate = viewModel::importCandidate,
                                onDismissImportCandidates = viewModel::dismissImportCandidates,
                                onExportBackup = viewModel::exportBackup,
                                onRestoreBackup = viewModel::restoreBackup,
                                onDeleteAllProducts = viewModel::deleteAllProducts,
                                onDeleteAllTransactions = viewModel::deleteAllTransactions,
                                onDeleteAllExpenses = viewModel::deleteAllExpenses,
                                onNotify = viewModel::showMessage
                            )
                        }
                    }
                }
            }
        }

        if (isExpanded) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(modifier = Modifier.width(268.dp)) {
                        DrawerContentBody(
                            businessName = settings.businessName,
                            currentRoute = currentRoute,
                            passwordEnabled = settings.passwordEnabled,
                            showCloseButton = false,
                            onClose = {},
                            onNavigate = ::navigateTo,
                            onLock = { viewModel.lockTerminalIfProtected() }
                        )
                    }
                }
            ) {
                mainContent(false)
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.width(284.dp)) {
                        DrawerContentBody(
                            businessName = settings.businessName,
                            currentRoute = currentRoute,
                            passwordEnabled = settings.passwordEnabled,
                            showCloseButton = true,
                            onClose = { scope.launch { drawerState.close() } },
                            onNavigate = ::navigateTo,
                            onLock = {
                                scope.launch { drawerState.close() }
                                viewModel.lockTerminalIfProtected()
                            }
                        )
                    }
                }
            ) {
                mainContent(true)
            }
        }
    }
}

@Composable
private fun DrawerContentBody(
    businessName: String,
    currentRoute: String,
    passwordEnabled: Boolean,
    showCloseButton: Boolean,
    onClose: () -> Unit,
    onNavigate: (String) -> Unit,
    onLock: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(vertical = 12.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Image(
                    painter = painterResource(id = R.drawable.quickpos_launcher_icon_1796467674407),
                    contentDescription = "QuickPOS Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = businessName.uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Point of Sale",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (showCloseButton) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("drawer_close_button")) {
                    Icon(Icons.Filled.Close, contentDescription = "Close drawer")
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            QuickPosDestination.entries.forEach { dest ->
                val selected = currentRoute == dest.route
                NavigationDrawerItem(
                    label = { Text(dest.title) },
                    selected = selected,
                    onClick = { onNavigate(dest.route) },
                    icon = {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = dest.title
                        )
                    },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .testTag("nav_${dest.route}")
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "QuickPOS v1.0",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (passwordEnabled) {
                TextButton(onClick = onLock) {
                    Icon(Icons.Filled.Lock, contentDescription = "Lock Terminal")
                    Spacer(Modifier.width(4.dp))
                    Text("Lock")
                }
            }
        }
    }
}
