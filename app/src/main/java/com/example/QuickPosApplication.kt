package com.example

import android.app.Application
import com.example.data.local.QuickPosDatabase
import com.example.data.repository.QuickPosRepository
import com.example.util.BackupManager
import com.example.util.ImageStorageManager
import com.example.util.PdfReportAndReceiptExporter
import com.example.util.PosFolderStorageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class QuickPosApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()

    @Volatile
    private var _database: QuickPosDatabase? = null

    val database: QuickPosDatabase
        get() = _database ?: synchronized(this) {
            _database ?: QuickPosDatabase.create(this).also { _database = it }
        }

    private val _repositoryFlow = MutableStateFlow<QuickPosRepository?>(null)
    val repositoryFlow: StateFlow<QuickPosRepository?> = _repositoryFlow.asStateFlow()

    val repository: QuickPosRepository
        get() = _repositoryFlow.value ?: synchronized(this) {
            _repositoryFlow.value ?: QuickPosRepository(database).also {
                _repositoryFlow.value = it
            }
        }

    lateinit var posFolderStorage: PosFolderStorageManager
        private set

    lateinit var imageStorage: ImageStorageManager
        private set

    lateinit var pdfExporter: PdfReportAndReceiptExporter
        private set

    lateinit var backupManager: BackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        posFolderStorage = PosFolderStorageManager(this)
        imageStorage = ImageStorageManager(this)
        pdfExporter = PdfReportAndReceiptExporter(this, posFolderStorage)
        backupManager = BackupManager(this)
        appScope.launch {
            ensureInitializedAndPosFolderSynced()
        }
    }

    suspend fun ensureInitializedAndPosFolderSynced() {
        initMutex.withLock {
            if (!repository.isSeeded()) {
                val existingBackupUri = posFolderStorage.findReadableBackupOnFreshInstall()
                if (existingBackupUri != null) {
                    backupManager.restoreBackupFromUri(
                        sourceUri = existingBackupUri,
                        onBeforeSwap = { closeDatabaseForRestore() },
                        onAfterSwap = { reopenDatabaseAfterRestore() }
                    )
                }
            }
            repository.ensureSeededIfNeeded()
            val savedTreeUri = repository.getPosFolderUri()
            val parsedSavedUri = savedTreeUri?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
            if (savedTreeUri != null && !posFolderStorage.isSafTreeAccessible(parsedSavedUri)) {
                repository.updatePosFolderUri(null)
            }
            val activeTreeUri = repository.getPosFolderUri()
            if (!posFolderStorage.isPosFolderHealthy(activeTreeUri)) {
                backupManager.syncBackupToPosFolder(database, posFolderStorage, activeTreeUri)
            }
        }
    }

    fun closeDatabaseForRestore() {
        synchronized(this) {
            _repositoryFlow.value = null
            _database?.close()
            _database = null
        }
    }

    fun reopenDatabaseAfterRestore() {
        synchronized(this) {
            val freshDb = QuickPosDatabase.create(this)
            _database = freshDb
            _repositoryFlow.value = QuickPosRepository(freshDb)
        }
    }
}
