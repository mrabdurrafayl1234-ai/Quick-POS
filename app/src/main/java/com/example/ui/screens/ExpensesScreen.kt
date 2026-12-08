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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ExpenseEntity
import com.example.data.repository.AppSettings
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.QuickPosTopBar
import com.example.ui.components.SearchBarField
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.MonoTextStyle
import com.example.util.Formatters
import com.example.util.ReportRow

@Composable
fun ExpensesScreen(
    expenses: List<ExpenseEntity>,
    settings: AppSettings,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onSaveExpense: (
        existingId: String?,
        dateMillis: Long,
        description: String,
        category: String,
        amount: Double,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onExportPdf: (String, String, List<Pair<String, String>>, List<String>, List<ReportRow>) -> Unit
) {
    val currency = settings.currency
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var deletingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }

    val filtered = remember(expenses, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) expenses
        else expenses.filter {
            it.description.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true)
        }
    }

    val totalAmount = remember(filtered) { filtered.sumOf { it.amount } }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            QuickPosTopBar(
                title = "Expenses",
                subtitle = "Total: ${Formatters.currency(totalAmount, currency)}",
                showMenuButton = showMenuButton,
                onMenuClick = onMenuClick,
                onExportPdf = {
                    val summary = listOf(
                        "Total Expenses" to Formatters.currency(totalAmount, currency),
                        "Records" to filtered.size.toString()
                    )
                    val rows = filtered.map {
                        ReportRow(
                            listOf(
                                Formatters.dateOnly(it.expenseDate),
                                it.description,
                                it.category,
                                Formatters.currency(it.amount, currency)
                            )
                        )
                    }
                    onExportPdf(
                        "Operating Expenses Report",
                        "Expense Ledger",
                        summary,
                        listOf("Date", "Description", "Category", "Amount"),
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
                    .testTag("add_expense_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Expense")
                    Spacer(Modifier.width(6.dp))
                    Text("Add Expense")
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
                Surface(
                    color = ExpenseRed.copy(alpha = 0.1f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Running Total (${filtered.size} items)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Total: ${Formatters.currency(totalAmount, currency)}",
                            style = MonoTextStyle.copy(fontWeight = FontWeight.Bold, color = ExpenseRed),
                            modifier = Modifier.testTag("expenses_total_text")
                        )
                    }
                }
            }

            item {
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search expenses...",
                    testTag = "expenses_search_input"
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
                            text = "No expenses found",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { exp ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.description, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${Formatters.dateOnly(exp.expenseDate)} • ${exp.category}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = Formatters.currency(exp.amount, currency),
                                style = MonoTextStyle.copy(fontWeight = FontWeight.Bold, color = ExpenseRed)
                            )
                            IconButton(
                                onClick = { editingExpense = exp },
                                modifier = Modifier.testTag("edit_expense_${exp.id}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit ${exp.description}")
                            }
                            IconButton(
                                onClick = { deletingExpense = exp },
                                modifier = Modifier.testTag("delete_expense_${exp.id}")
                            ) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete ${exp.description}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingExpense != null) {
        ExpenseEditorDialog(
            existing = editingExpense,
            currency = currency,
            onDismiss = {
                showAddDialog = false
                editingExpense = null
            },
            onSave = { dateMillis, desc, cat, amt ->
                onSaveExpense(editingExpense?.id, dateMillis, desc, cat, amt) {
                    showAddDialog = false
                    editingExpense = null
                }
            }
        )
    }

    deletingExpense?.let { exp ->
        ConfirmDestructiveDialog(
            title = "Delete Expense",
            message = "Delete '${exp.description}' (${Formatters.currency(exp.amount, currency)})? Operating Expenses and Net Profit in P&L will be updated immediately.",
            confirmText = "Delete",
            onConfirm = {
                onDeleteExpense(exp.id)
                deletingExpense = null
            },
            onDismiss = { deletingExpense = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseEditorDialog(
    existing: ExpenseEntity?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, Double) -> Unit
) {
    var dateMillis by remember { mutableLongStateOf(existing?.expenseDate ?: System.currentTimeMillis()) }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Rent & Utilities") }
    var amount by remember { mutableStateOf(existing?.amount?.let { Formatters.qty(it) } ?: "") }
    var pickingDate by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Expense" else "Edit Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { pickingDate = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.CalendarToday, contentDescription = "Select Date")
                    Spacer(Modifier.width(8.dp))
                    Text("Date: ${Formatters.dateOnly(dateMillis)}")
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_description_input")
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_category_input")
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = Formatters.filterDecimalInput(it) },
                    label = { Text("Amount ($currency) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (description.isBlank() || amt <= 0.0) {
                        error = "Description and positive amount are required"
                    } else {
                        onSave(dateMillis, description, category, amt)
                    }
                },
                modifier = Modifier.testTag("save_expense_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (pickingDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.localMillisToUtcDatePickerMillis(dateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        dateMillis = Formatters.utcDatePickerMillisToLocalStartOfDay(it)
                    }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingDate = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
