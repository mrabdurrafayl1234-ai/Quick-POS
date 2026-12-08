package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFolderUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.data.local.BiometricKeyEntity
import com.example.data.repository.AppSettings
import com.example.data.repository.SupportedCurrency
import com.example.security.BiometricHelper
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.QuickPosTopBar
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ProfitGreen
import com.example.util.Formatters
import com.example.util.PosFolderImportCandidate

@Composable
fun SettingsScreen(
    settings: AppSettings,
    biometricKeys: List<BiometricKeyEntity>,
    activePosFolderLabel: String,
    importCandidates: Pair<Uri, List<PosFolderImportCandidate>>?,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onChangePassword: (String?, String, () -> Unit) -> Unit,
    onRemovePassword: (String?, () -> Unit) -> Unit,
    onRegisterBiometric: (String, () -> Unit) -> Unit,
    onDeleteBiometric: (String) -> Unit,
    onSaveBusinessProfile: (String, String, String) -> Unit,
    onSaveCurrency: (String) -> Unit,
    onSyncPosFolder: () -> Unit,
    onSelectPosFolder: (Uri) -> Unit,
    onResetPosFolder: () -> Unit,
    onImportDataFolder: (Uri) -> Unit,
    onConfirmImportCandidate: (Uri, PosFolderImportCandidate) -> Unit,
    onDismissImportCandidates: () -> Unit,
    onExportBackup: (Uri) -> Unit,
    onRestoreBackup: (Uri) -> Unit,
    onDeleteAllProducts: () -> Unit,
    onDeleteAllTransactions: () -> Unit,
    onDeleteAllExpenses: () -> Unit,
    onNotify: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val canHardwareBiometric = remember(activity) {
        activity != null && BiometricHelper.canAuthenticate(activity)
    }

    // Password state
    var currentPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var passError by remember { mutableStateOf<String?>(null) }

    // Biometric state
    var bioLabel by remember { mutableStateOf("") }
    var bioError by remember { mutableStateOf<String?>(null) }

    // Business Profile state
    var bizName by remember(settings.businessName) { mutableStateOf(settings.businessName) }
    var bizPhone by remember(settings.phone) { mutableStateOf(settings.phone) }
    var bizAddress by remember(settings.address) { mutableStateOf(settings.address) }

    // Currency state
    var selectedCurrency by remember(settings.currency) { mutableStateOf(settings.currency) }
    var showCurrencyMenu by remember { mutableStateOf(false) }

    // Danger zone confirmation
    var pendingDangerAction by remember { mutableStateOf<String?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreBackup(uri)
    }

    val selectPosFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onSelectPosFolder(uri)
    }

    val importDataFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onImportDataFolder(uri)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            QuickPosTopBar(
                title = "Settings",
                subtitle = "Security, Profile, Currency & Backup",
                showMenuButton = showMenuButton,
                onMenuClick = onMenuClick
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. App Password Management
            item {
                SettingsSectionCard(
                    title = "App Password",
                    icon = Icons.Filled.Lock,
                    badgeText = if (settings.passwordEnabled) "Active" else "Off",
                    badgePositive = settings.passwordEnabled
                ) {
                    if (settings.passwordEnabled) {
                        OutlinedTextField(
                            value = currentPass,
                            onValueChange = { currentPass = it },
                            label = { Text("Current Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("current_password_input")
                        )
                    }
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("New Password (min 4 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_password_input")
                    )
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it },
                        label = { Text("Confirm Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("confirm_password_input")
                    )
                    if (passError != null) {
                        Text(passError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (settings.passwordEnabled && currentPass.isBlank()) {
                                    passError = "Enter your current password"
                                } else if (newPass.length < 4) {
                                    passError = "New password must be at least 4 characters"
                                } else if (newPass != confirmPass) {
                                    passError = "Passwords do not match"
                                } else {
                                    passError = null
                                    onChangePassword(
                                        currentPass.takeIf { settings.passwordEnabled },
                                        newPass
                                    ) {
                                        currentPass = ""
                                        newPass = ""
                                        confirmPass = ""
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("change_password_button")
                        ) {
                            Text(if (settings.passwordEnabled) "Change Password" else "Set Password")
                        }
                        if (settings.passwordEnabled) {
                            OutlinedButton(
                                onClick = {
                                    if (currentPass.isBlank()) {
                                        passError = "Enter your current password to remove lock"
                                    } else {
                                        passError = null
                                        onRemovePassword(currentPass) {
                                            currentPass = ""
                                            newPass = ""
                                            confirmPass = ""
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("remove_password_button")
                            ) {
                                Text("Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // 2. Biometric Fingerprint Management
            item {
                SettingsSectionCard(
                    title = "Biometric Authentication",
                    icon = Icons.Filled.Fingerprint,
                    badgeText = "${biometricKeys.size}/3 used",
                    badgePositive = biometricKeys.isNotEmpty()
                ) {
                    biometricKeys.forEach { key ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Fingerprint, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(key.label, style = MaterialTheme.typography.bodyMedium)
                                }
                                IconButton(onClick = { onDeleteBiometric(key.id) }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove ${key.label}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = bioLabel,
                        onValueChange = { bioLabel = it },
                        label = { Text("Biometric Label (e.g. Owner, Staff 1)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("biometric_label_input")
                    )
                    Text(
                        text = "Register up to 3 biometrics to enable biometric unlock when terminal lock is active. Removing all biometrics disables biometric unlock.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (bioError != null) {
                        Text(bioError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            if (bioLabel.isBlank()) {
                                bioError = "Enter a label before enrolling"
                                return@Button
                            }
                            bioError = null
                            if (canHardwareBiometric && activity != null) {
                                BiometricHelper.authenticate(
                                    activity = activity,
                                    title = "Enroll '${bioLabel.trim()}'",
                                    subtitle = "Verify your fingerprint or face to register",
                                    negativeButtonText = "Cancel",
                                    onSuccess = {
                                        onRegisterBiometric(bioLabel) { bioLabel = "" }
                                    },
                                    onError = { bioError = it }
                                )
                            } else {
                                onRegisterBiometric(bioLabel) { bioLabel = "" }
                            }
                        },
                        enabled = biometricKeys.size < 3,
                        modifier = Modifier.fillMaxWidth().testTag("register_biometric_button")
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = "Enroll Biometric")
                        Spacer(Modifier.width(8.dp))
                        Text("Register Biometric (${biometricKeys.size}/3)")
                    }
                }
            }

            // 3. Business Profile
            item {
                SettingsSectionCard(
                    title = "Business Profile",
                    icon = Icons.Filled.Storefront
                ) {
                    OutlinedTextField(
                        value = bizName,
                        onValueChange = { bizName = it },
                        label = { Text("Business Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("business_name_input")
                    )
                    OutlinedTextField(
                        value = bizPhone,
                        onValueChange = { bizPhone = it },
                        label = { Text("Phone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bizAddress,
                        onValueChange = { bizAddress = it },
                        label = { Text("Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveBusinessProfile(bizName, bizPhone, bizAddress) },
                        modifier = Modifier.fillMaxWidth().testTag("save_business_profile_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = "Save Settings")
                        Spacer(Modifier.width(8.dp))
                        Text("Save Settings")
                    }
                }
            }

            // 4. Currency Configuration
            item {
                SettingsSectionCard(
                    title = "Currency",
                    icon = Icons.Filled.Storefront
                ) {
                    val activeLabel = SupportedCurrency.ALL.firstOrNull { it.code == selectedCurrency }?.label
                        ?: selectedCurrency
                    Box {
                        OutlinedButton(
                            onClick = { showCurrencyMenu = true },
                            modifier = Modifier.fillMaxWidth().testTag("currency_selector_button")
                        ) {
                            Text(activeLabel, modifier = Modifier.weight(1f))
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select Currency")
                        }
                        DropdownMenu(
                            expanded = showCurrencyMenu,
                            onDismissRequest = { showCurrencyMenu = false }
                        ) {
                            SupportedCurrency.ALL.forEach { cur ->
                                DropdownMenuItem(
                                    text = { Text(cur.label) },
                                    onClick = {
                                        selectedCurrency = cur.code
                                        showCurrencyMenu = false
                                    }
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { onSaveCurrency(selectedCurrency) },
                        modifier = Modifier.fillMaxWidth().testTag("save_currency_button")
                    ) {
                        Text("Save Currency")
                    }
                }
            }

            // 5. POS Storage Folder & Offline Backup
            item {
                SettingsSectionCard(
                    title = "POS Storage Folder & Backup",
                    icon = Icons.Filled.FolderOpen,
                    badgeText = "POS Folder",
                    badgePositive = true
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Active Folder: $activePosFolderLabel",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Automatically saves Backups/QuickPOS_Latest_Backup.zip, Receipts/, and Reports/ inside the POS folder on your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSyncPosFolder,
                            modifier = Modifier.weight(1f).testTag("sync_pos_folder_button")
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = "Sync POS Folder")
                            Spacer(Modifier.width(6.dp))
                            Text("Sync to POS")
                        }
                        OutlinedButton(
                            onClick = {
                                try {
                                    selectPosFolderLauncher.launch(null)
                                } catch (_: ActivityNotFoundException) {
                                    onNotify("No folder picker available on this device")
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("select_pos_folder_button")
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = "Select POS Folder")
                            Spacer(Modifier.width(6.dp))
                            Text("Choose Folder")
                        }
                    }

                    Text(
                        text = "If you reinstall QuickPOS or delete the POS folder, the app automatically recreates & syncs the POS folder. Use Import Data Folder to restore from an existing POS folder, or Reset Storage Location to switch back to the default Documents/POS folder.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            try {
                                importDataFolderLauncher.launch(null)
                            } catch (_: ActivityNotFoundException) {
                                onNotify("No folder picker available on this device")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("import_data_folder_button")
                    ) {
                        Icon(Icons.Filled.DriveFolderUpload, contentDescription = "Import Data Folder")
                        Spacer(Modifier.width(8.dp))
                        Text("Import Data Folder (POS)")
                    }

                    OutlinedButton(
                        onClick = onResetPosFolder,
                        modifier = Modifier.fillMaxWidth().testTag("reset_storage_location_button")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = "Reset Storage Location")
                        Spacer(Modifier.width(8.dp))
                        Text("Reset Storage Location")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    exportBackupLauncher.launch("QuickPOS_Backup_${System.currentTimeMillis()}.zip")
                                } catch (_: ActivityNotFoundException) {
                                    onNotify("No file picker available to export backup")
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("export_backup_button")
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = "Export Backup")
                            Spacer(Modifier.width(6.dp))
                            Text("Export Backup File")
                        }
                        OutlinedButton(
                            onClick = {
                                try {
                                    restoreBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                                } catch (_: ActivityNotFoundException) {
                                    onNotify("No file picker available to restore backup")
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("restore_backup_button")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = "Restore Backup")
                            Spacer(Modifier.width(6.dp))
                            Text("Import / Restore Backup")
                        }
                    }
                }
            }

            // 6. Danger Zone
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, ExpenseRed.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = "Danger Zone", tint = ExpenseRed)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Danger Zone",
                                style = MaterialTheme.typography.titleMedium,
                                color = ExpenseRed
                            )
                        }
                        Text(
                            text = "Irreversible bulk deletion actions. Export a local backup first before wiping data.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { pendingDangerAction = "products" },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed)
                        ) {
                            Text("Delete all Products")
                        }
                        OutlinedButton(
                            onClick = { pendingDangerAction = "transactions" },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed)
                        ) {
                            Text("Delete all Transactions")
                        }
                        OutlinedButton(
                            onClick = { pendingDangerAction = "expenses" },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed)
                        ) {
                            Text("Delete all Expenses")
                        }
                    }
                }
            }
        }
    }

    pendingDangerAction?.let { action ->
        val (title, msg) = when (action) {
            "products" -> "Delete All Products?" to "All products in your catalog will be permanently deleted. Consider exporting a backup first."
            "transactions" -> "Delete All Transactions?" to "All completed sales and customer spend stats will be reset to zero. Consider exporting a backup first."
            else -> "Delete All Expenses?" to "All recorded expenses will be permanently deleted and P&L Operating Expenses reset to zero."
        }
        ConfirmDestructiveDialog(
            title = title,
            message = msg,
            confirmText = "Delete All",
            onConfirm = {
                when (action) {
                    "products" -> onDeleteAllProducts()
                    "transactions" -> onDeleteAllTransactions()
                    "expenses" -> onDeleteAllExpenses()
                }
                pendingDangerAction = null
            },
            onDismiss = { pendingDangerAction = null }
        )
    }

    importCandidates?.let { (folderUri, candidates) ->
        AlertDialog(
            onDismissRequest = onDismissImportCandidates,
            title = { Text("Select Backup to Import") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Multiple backups were found in this folder. Choose which one to restore:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    candidates.forEachIndexed { index, candidate ->
                        val sizeKb = ((candidate.sizeBytes + 1023L) / 1024L).coerceAtLeast(1L)
                        val modifiedStr = if (candidate.lastModified > 0L) {
                            Formatters.dateTime(candidate.lastModified)
                        } else {
                            "Unknown date"
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onConfirmImportCandidate(folderUri, candidate) }
                                .testTag("import_candidate_$index")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = candidate.displayName,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (candidate.isRawDb) {
                                        "Database File • $sizeKb KB • $modifiedStr"
                                    } else {
                                        "ZIP Backup • $sizeKb KB • $modifiedStr"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissImportCandidates) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeText: String? = null,
    badgePositive: Boolean = true,
    content: @Composable () -> Unit
) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium)
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (badgePositive) ProfitGreen.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (badgePositive) ProfitGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            content()
        }
    }
}
