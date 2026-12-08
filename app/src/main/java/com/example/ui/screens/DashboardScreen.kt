package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionWithItems
import com.example.data.repository.AppSettings
import com.example.data.repository.DashboardSummary
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.PaymentDonutChartCard
import com.example.ui.components.QuickPosTopBar
import com.example.ui.components.RevenueProfitChartCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.InfoSky
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters
import com.example.util.ReportRow

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    recentTransactions: List<TransactionWithItems>,
    settings: AppSettings,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onOpenPosTerminal: () -> Unit,
    onOpenTransactions: () -> Unit,
    onExportPdf: (String, String, List<Pair<String, String>>, List<String>, List<ReportRow>) -> Unit
) {
    val currency = settings.currency

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            QuickPosTopBar(
                title = "Dashboard",
                subtitle = settings.businessName,
                showMenuButton = showMenuButton,
                onMenuClick = onMenuClick,
                onExportPdf = {
                    val summaryLines = listOf(
                        "Total Revenue" to Formatters.currency(summary.totalRevenue, currency),
                        "Total Profit" to Formatters.currency(summary.totalProfit, currency),
                        "Total Orders" to summary.totalOrders.toString(),
                        "Customers" to summary.totalCustomers.toString(),
                        "Low Stock Items" to summary.lowStockCount.toString()
                    )
                    val rows = recentTransactions.take(25).map { t ->
                        ReportRow(
                            listOf(
                                t.transaction.id,
                                Formatters.dateOnly(t.transaction.createdAt),
                                t.transaction.customerNameSnapshot,
                                t.transaction.paymentMethod,
                                Formatters.currency(t.transaction.totalAmount, currency)
                            )
                        )
                    }
                    onExportPdf(
                        "Dashboard Summary",
                        "Business Performance & Recent Sales",
                        summaryLines,
                        listOf("Txn #", "Date", "Customer", "Payment", "Total"),
                        rows
                    )
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWide = maxWidth >= 720.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Quick POS launch banner
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = settings.businessName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (summary.lowStockCount > 0) {
                                        "${summary.lowStockCount} low stock items need restock"
                                    } else {
                                        "All inventory levels healthy"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Button(
                                onClick = onOpenPosTerminal,
                                modifier = Modifier.testTag("dashboard_open_pos_button")
                            ) {
                                Icon(Icons.Filled.PointOfSale, contentDescription = "Open POS")
                                Spacer(Modifier.width(6.dp))
                                Text("New Sale")
                            }
                        }
                    }
                }

                // KPI Grid
                item {
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KpiMetricCard(
                                title = "Total Revenue",
                                value = Formatters.currency(summary.totalRevenue, currency),
                                icon = Icons.Filled.AttachMoney,
                                accentColor = EmeraldPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                title = "Total Profit",
                                value = Formatters.currency(summary.totalProfit, currency),
                                icon = Icons.Filled.TrendingUp,
                                accentColor = ProfitGreen,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                title = "Total Orders",
                                value = summary.totalOrders.toString(),
                                icon = Icons.Filled.ReceiptLong,
                                accentColor = InfoSky,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                title = "Customers",
                                value = summary.totalCustomers.toString(),
                                subtitle = "${summary.lowStockCount} low stock items",
                                subtitleColor = if (summary.lowStockCount > 0) WarningAmber else ProfitGreen,
                                icon = Icons.Filled.People,
                                accentColor = WarningAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                KpiMetricCard(
                                    title = "Total Revenue",
                                    value = Formatters.currency(summary.totalRevenue, currency),
                                    icon = Icons.Filled.AttachMoney,
                                    accentColor = EmeraldPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiMetricCard(
                                    title = "Total Profit",
                                    value = Formatters.currency(summary.totalProfit, currency),
                                    icon = Icons.Filled.TrendingUp,
                                    accentColor = ProfitGreen,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                KpiMetricCard(
                                    title = "Total Orders",
                                    value = summary.totalOrders.toString(),
                                    icon = Icons.Filled.ReceiptLong,
                                    accentColor = InfoSky,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiMetricCard(
                                    title = "Customers",
                                    value = summary.totalCustomers.toString(),
                                    subtitle = "${summary.lowStockCount} low stock items",
                                    subtitleColor = if (summary.lowStockCount > 0) WarningAmber else ProfitGreen,
                                    icon = Icons.Filled.People,
                                    accentColor = WarningAmber,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Charts
                item {
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RevenueProfitChartCard(
                                title = "Revenue & Profit (7 Days)",
                                points = summary.last7Days,
                                currency = currency,
                                modifier = Modifier.weight(1f)
                            )
                            PaymentDonutChartCard(
                                breakdown = summary.paymentBreakdown,
                                currency = currency,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            RevenueProfitChartCard(
                                title = "Revenue & Profit (7 Days)",
                                points = summary.last7Days,
                                currency = currency
                            )
                            PaymentDonutChartCard(
                                breakdown = summary.paymentBreakdown,
                                currency = currency
                            )
                        }
                    }
                }

                // Recent Transactions Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent Transactions", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = onOpenTransactions) {
                            Text("View All")
                        }
                    }
                }

                if (recentTransactions.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = "No transactions yet. Start a sale from POS Terminal.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(recentTransactions.take(6), key = { it.transaction.id }) { txnWithItems ->
                        val txn = txnWithItems.transaction
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenTransactions),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = txn.id,
                                        style = MonoTextStyle.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${txn.customerNameSnapshot} • ${txnWithItems.items.size} items • ${txn.paymentMethod}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = Formatters.currency(txn.totalAmount, currency),
                                        style = MonoTextStyle.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = Formatters.dateOnly(txn.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
