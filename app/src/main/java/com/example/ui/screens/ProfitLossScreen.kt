package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ExpenseEntity
import com.example.data.local.TransactionWithItems
import com.example.data.repository.AppSettings
import com.example.data.repository.ProfitAndLossSummary
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.ProfitTrendCard
import com.example.ui.components.QuickPosTopBar
import com.example.ui.components.RevenueProfitChartCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.InfoSky
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ProfitGreen
import com.example.util.Formatters
import com.example.util.ReportRow
import java.util.Calendar

private enum class DateRangePreset(val label: String) {
    LAST_7("Last 7d"),
    LAST_30("Last 30d"),
    LAST_90("Last 90d"),
    THIS_YEAR("This Year"),
    CUSTOM("Custom")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfitLossScreen(
    transactions: List<TransactionWithItems>,
    expenses: List<ExpenseEntity>,
    settings: AppSettings,
    computePnl: (Long, Long) -> ProfitAndLossSummary,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onExportPdf: (String, String, List<Pair<String, String>>, List<String>, List<ReportRow>) -> Unit
) {
    val currency = settings.currency
    var activePreset by remember { mutableStateOf(DateRangePreset.LAST_30) }
    val now = remember { System.currentTimeMillis() }

    fun rangeForPreset(preset: DateRangePreset): Pair<Long, Long> {
        val endCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val startCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            when (preset) {
                DateRangePreset.LAST_7 -> add(Calendar.DAY_OF_YEAR, -6)
                DateRangePreset.LAST_30 -> add(Calendar.DAY_OF_YEAR, -29)
                DateRangePreset.LAST_90 -> add(Calendar.DAY_OF_YEAR, -89)
                DateRangePreset.THIS_YEAR -> {
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                DateRangePreset.CUSTOM -> add(Calendar.DAY_OF_YEAR, -29)
            }
        }
        return startCal.timeInMillis to endCal.timeInMillis
    }

    var startMillis by remember { mutableLongStateOf(rangeForPreset(DateRangePreset.LAST_30).first) }
    var endMillis by remember { mutableLongStateOf(rangeForPreset(DateRangePreset.LAST_30).second) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    val pnl = remember(transactions, expenses, startMillis, endMillis) {
        computePnl(startMillis, endMillis)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            QuickPosTopBar(
                title = "Profit & Loss",
                subtitle = "${Formatters.dateOnly(startMillis)} – ${Formatters.dateOnly(endMillis)}",
                showMenuButton = showMenuButton,
                onMenuClick = onMenuClick,
                onExportPdf = {
                    val summary = listOf(
                        "Period" to "${Formatters.dateOnly(startMillis)} to ${Formatters.dateOnly(endMillis)}",
                        "Total Revenue" to Formatters.currency(pnl.totalRevenue, currency),
                        "Cost of Goods Sold (COGS)" to Formatters.currency(pnl.totalCogs, currency),
                        "Gross Profit (${Formatters.percent(pnl.grossMarginPercent)})" to Formatters.currency(pnl.grossProfit, currency),
                        "Operating Expenses" to Formatters.currency(pnl.operatingExpenses, currency),
                        "Net Profit (${Formatters.percent(pnl.netMarginPercent)})" to Formatters.currency(pnl.netProfit, currency)
                    )
                    val rows = pnl.series.map { pt ->
                        ReportRow(
                            listOf(
                                pt.label,
                                Formatters.currency(pt.revenue, currency),
                                Formatters.currency(pt.cogs, currency),
                                Formatters.currency(pt.expenses, currency),
                                Formatters.currency(pt.netProfit, currency)
                            )
                        )
                    }
                    onExportPdf(
                        "Profit & Loss Statement",
                        "${Formatters.dateOnly(startMillis)} - ${Formatters.dateOnly(endMillis)}",
                        summary,
                        listOf("Period", "Revenue", "COGS", "Expenses", "Net Profit"),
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Preset & Custom Date Selectors
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            DateRangePreset.LAST_7,
                            DateRangePreset.LAST_30,
                            DateRangePreset.LAST_90,
                            DateRangePreset.THIS_YEAR
                        ).forEach { preset ->
                            FilterChip(
                                selected = activePreset == preset,
                                onClick = {
                                    activePreset = preset
                                    val (s, e) = rangeForPreset(preset)
                                    startMillis = s
                                    endMillis = e
                                },
                                label = { Text(preset.label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickingStart = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CalendarToday, contentDescription = "Start date")
                            Spacer(Modifier.padding(horizontal = 4.dp))
                            Text("From: ${Formatters.dateOnly(startMillis)}")
                        }
                        OutlinedButton(
                            onClick = { pickingEnd = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CalendarToday, contentDescription = "End date")
                            Spacer(Modifier.padding(horizontal = 4.dp))
                            Text("To: ${Formatters.dateOnly(endMillis)}")
                        }
                    }
                }
            }

            // KPI Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "Total Revenue",
                            value = Formatters.currency(pnl.totalRevenue, currency),
                            icon = Icons.Filled.AttachMoney,
                            accentColor = EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Gross Profit",
                            value = Formatters.currency(pnl.grossProfit, currency),
                            subtitle = "${Formatters.percent(pnl.grossMarginPercent)} margin",
                            subtitleColor = ProfitGreen,
                            icon = Icons.Filled.TrendingUp,
                            accentColor = ProfitGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "Operating Expenses",
                            value = Formatters.currency(pnl.operatingExpenses, currency),
                            icon = Icons.Filled.MoneyOff,
                            accentColor = ExpenseRed,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Net Profit",
                            value = Formatters.currency(pnl.netProfit, currency),
                            subtitle = "${Formatters.percent(pnl.netMarginPercent)} margin",
                            subtitleColor = if (pnl.netProfit >= 0) ProfitGreen else ExpenseRed,
                            icon = Icons.Filled.AccountBalance,
                            accentColor = if (pnl.netProfit >= 0) InfoSky else ExpenseRed,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Income Statement Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Income Statement", style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider()
                        StatementRow("Revenue", Formatters.currency(pnl.totalRevenue, currency), false)
                        StatementRow(
                            "Cost of Goods Sold (COGS)",
                            "-${Formatters.currency(pnl.totalCogs, currency)}",
                            false
                        )
                        HorizontalDivider()
                        StatementRow(
                            "Gross Profit",
                            Formatters.currency(pnl.grossProfit, currency),
                            true,
                            valueColor = ProfitGreen
                        )
                        if (pnl.operatingExpenses == 0.0) {
                            StatementRow(
                                "Operating Expenses (None recorded)",
                                Formatters.currency(0.0, currency),
                                false
                            )
                        } else {
                            StatementRow(
                                "Total Operating Expenses",
                                "-${Formatters.currency(pnl.operatingExpenses, currency)}",
                                false,
                                valueColor = ExpenseRed
                            )
                        }
                        HorizontalDivider()
                        StatementRow(
                            "Net Profit / (Loss)",
                            Formatters.currency(pnl.netProfit, currency),
                            true,
                            valueColor = if (pnl.netProfit >= 0) ProfitGreen else ExpenseRed
                        )
                    }
                }
            }

            // Charts
            item {
                RevenueProfitChartCard(
                    title = "Revenue vs Expenses",
                    points = pnl.series,
                    currency = currency,
                    showExpensesBar = true
                )
            }
            item {
                ProfitTrendCard(
                    points = pnl.series,
                    currency = currency
                )
            }
        }
    }

    if (pickingStart) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.localMillisToUtcDatePickerMillis(startMillis)
        )
        DatePickerDialog(
            onDismissRequest = { pickingStart = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { pickedUtc ->
                        val newStart = Formatters.utcDatePickerMillisToLocalStartOfDay(pickedUtc)
                        startMillis = newStart
                        if (endMillis < newStart) {
                            endMillis = Formatters.utcDatePickerMillisToLocalEndOfDay(pickedUtc)
                        }
                        activePreset = DateRangePreset.CUSTOM
                    }
                    pickingStart = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (pickingEnd) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.localMillisToUtcDatePickerMillis(
                endMillis.coerceAtMost(now)
            )
        )
        DatePickerDialog(
            onDismissRequest = { pickingEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { pickedUtc ->
                        val newEnd = Formatters.utcDatePickerMillisToLocalEndOfDay(pickedUtc)
                        endMillis = newEnd
                        if (startMillis > newEnd) {
                            startMillis = Formatters.utcDatePickerMillisToLocalStartOfDay(pickedUtc)
                        }
                        activePreset = DateRangePreset.CUSTOM
                    }
                    pickingEnd = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEnd = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun StatementRow(
    label: String,
    value: String,
    bold: Boolean,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MonoTextStyle.copy(
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                color = valueColor
            )
        )
    }
}
