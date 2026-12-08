package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.repository.AppSettings
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.QuickPosTopBar
import com.example.ui.components.SearchBarField
import com.example.ui.theme.MonoTextStyle
import com.example.util.Formatters
import com.example.util.ReportRow

@Composable
fun CustomersScreen(
    customers: List<CustomerEntity>,
    settings: AppSettings,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onSaveCustomer: (existingId: String?, name: String, phone: String?, address: String?, onDone: () -> Unit) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onExportPdf: (String, String, List<Pair<String, String>>, List<String>, List<ReportRow>) -> Unit
) {
    val currency = settings.currency
    var searchQuery by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var customerToDelete by remember { mutableStateOf<CustomerEntity?>(null) }

    val filteredCustomers = remember(customers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) customers
        else customers.filter {
            it.name.contains(q, ignoreCase = true) ||
                (it.phone?.contains(q, ignoreCase = true) == true) ||
                (it.address?.contains(q, ignoreCase = true) == true)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            QuickPosTopBar(
                title = "Customers",
                subtitle = "${customers.size} saved accounts",
                showMenuButton = showMenuButton,
                onMenuClick = onMenuClick,
                onExportPdf = {
                    val summary = listOf(
                        "Total Customers" to customers.size.toString(),
                        "Combined Spent" to Formatters.currency(customers.sumOf { it.totalSpent }, currency)
                    )
                    val rows = filteredCustomers.map {
                        ReportRow(
                            listOf(
                                it.name,
                                it.phone ?: "-",
                                it.ordersCount.toString(),
                                Formatters.currency(it.totalSpent, currency)
                            )
                        )
                    }
                    onExportPdf(
                        "Customer Directory Report",
                        "Accounts, Orders & Total Spent",
                        summary,
                        listOf("Customer", "Phone", "Orders", "Total Spent"),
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
                    .testTag("add_customer_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Customer")
                    Spacer(Modifier.width(6.dp))
                    Text("Add Customer")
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
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search customers...",
                    testTag = "customers_search_input"
                )
            }

            if (filteredCustomers.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "No customers found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(filteredCustomers, key = { it.id }) { cust ->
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
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cust.name.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cust.name, style = MaterialTheme.typography.titleSmall)
                                if (!cust.phone.isNullOrBlank()) {
                                    Text(
                                        text = cust.phone,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = "Orders: ${cust.ordersCount}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        text = "Total Spent: ${Formatters.currency(cust.totalSpent, currency)}",
                                        style = MonoTextStyle.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
                            }
                            IconButton(onClick = { editingCustomer = cust }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit ${cust.name}")
                            }
                            IconButton(onClick = { customerToDelete = cust }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete ${cust.name}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingCustomer != null) {
        CustomerEditorDialog(
            existing = editingCustomer,
            onDismiss = {
                showAddDialog = false
                editingCustomer = null
            },
            onSave = { name, phone, address ->
                onSaveCustomer(editingCustomer?.id, name, phone, address) {
                    showAddDialog = false
                    editingCustomer = null
                }
            }
        )
    }

    customerToDelete?.let { cust ->
        ConfirmDestructiveDialog(
            title = "Delete Customer",
            message = "Delete '${cust.name}'? Past transactions will retain '${cust.name}' as their snapshot name.",
            confirmText = "Delete",
            onConfirm = {
                onDeleteCustomer(cust.id)
                customerToDelete = null
            },
            onDismiss = { customerToDelete = null }
        )
    }
}

@Composable
private fun CustomerEditorDialog(
    existing: CustomerEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String?, String?) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Customer" else "Edit Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        error = "Customer name is required"
                    } else {
                        onSave(name, phone.takeIf { it.isNotBlank() }, address.takeIf { it.isNotBlank() })
                    }
                },
                modifier = Modifier.testTag("save_customer_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
