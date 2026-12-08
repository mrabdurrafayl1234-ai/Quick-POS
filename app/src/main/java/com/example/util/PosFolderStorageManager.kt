package com.example.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.ByteArrayOutputStream
import java.io.File

data class PosFolderImportCandidate(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isRawDb: Boolean
)

/**
 * Manages the user-visible "POS" folder inside device storage with zero broad storage permissions:
 * - On Android 10+ (API 29+): writes via MediaStore into Internal Storage -> Documents/POS/
 *   (with automatic fallback to Download/POS/ if an OEM restricts non-document MIME types).
 * - Automatically recreates the POS folder if it was deleted by the user.
 * - Supports selecting, resetting, or importing a custom "POS" folder via Storage Access Framework (OpenDocumentTree).
 * - On Android 7-9 (API 24-28): writes into app-external POS/ folder without requiring storage permissions.
 * - Also maintains a mirror inside app-private filesDir/POS/.
 */
class PosFolderStorageManager(private val context: Context) {

    companion object {
        const val ROOT_FOLDER_NAME = "POS"
        const val SUBFOLDER_BACKUPS = "Backups"
        const val SUBFOLDER_RECEIPTS = "Receipts"
        const val SUBFOLDER_REPORTS = "Reports"
        const val LATEST_BACKUP_FILENAME = "QuickPOS_Latest_Backup.zip"
    }

    fun appPrivatePosDir(subfolder: String? = null): File {
        val root = File(context.filesDir, ROOT_FOLDER_NAME)
        val target = if (subfolder.isNullOrBlank()) root else File(root, subfolder)
        if (!target.exists()) target.mkdirs()
        return target
    }

    fun describeActivePosFolder(customTreeUri: String?): String {
        if (!customTreeUri.isNullOrBlank()) {
            val parsed = runCatching { Uri.parse(customTreeUri) }.getOrNull()
            if (parsed != null && isSafTreeAccessible(parsed)) {
                val docName = resolveTreeDisplayName(parsed) ?: ROOT_FOLDER_NAME
                return if (docName.equals(ROOT_FOLDER_NAME, ignoreCase = true)) {
                    "Custom Storage / $docName"
                } else {
                    "Custom Storage / $docName / $ROOT_FOLDER_NAME"
                }
            }
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Internal Storage / Documents / $ROOT_FOLDER_NAME"
        } else {
            "Device Storage / Android / data / ... / $ROOT_FOLDER_NAME"
        }
    }

    fun isSafTreeAccessible(treeUri: Uri?): Boolean {
        if (treeUri == null || !hasPersistedWritePermission(treeUri)) return false
        return resolveTreeDisplayName(treeUri) != null
    }

    /**
     * Checks whether the POS folder and its latest backup still exist and are readable.
     * Returns false if the user deleted the POS folder or backup file so callers can recreate & resync it.
     */
    fun isPosFolderHealthy(customTreeUri: String?): Boolean {
        val parsedTree = customTreeUri?.takeIf { it.isNotBlank() }?.let {
            runCatching { Uri.parse(it) }.getOrNull()
        }
        if (parsedTree != null) {
            if (!isSafTreeAccessible(parsedTree)) return false
            return hasSafBackupFile(parsedTree)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val docsHealthy = hasMediaStoreBackupFile(
                collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                relativePath = "${Environment.DIRECTORY_DOCUMENTS}/$ROOT_FOLDER_NAME/$SUBFOLDER_BACKUPS"
            )
            if (docsHealthy) return true

            val dlHealthy = hasMediaStoreBackupFile(
                collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$ROOT_FOLDER_NAME/$SUBFOLDER_BACKUPS"
            )
            return dlHealthy
        }

        val extBase = context.getExternalFilesDir(null) ?: context.filesDir
        val backupFile = File(File(File(extBase, ROOT_FOLDER_NAME), SUBFOLDER_BACKUPS), LATEST_BACKUP_FILENAME)
        return backupFile.exists() && backupFile.length() > 0L
    }

    /**
     * Attempts to locate a readable POS backup on fresh install (e.g. if accessible on the device's
     * shared MediaStore or app-external POS folder without broad permissions).
     */
    fun findReadableBackupOnFreshInstall(): Uri? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            findMediaStoreBackupUri(
                collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                relativePath = "${Environment.DIRECTORY_DOCUMENTS}/$ROOT_FOLDER_NAME/$SUBFOLDER_BACKUPS"
            )?.let { return it }

            findMediaStoreBackupUri(
                collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$ROOT_FOLDER_NAME/$SUBFOLDER_BACKUPS"
            )?.let { return it }
        }

        val extBase = context.getExternalFilesDir(null) ?: context.filesDir
        val backupFile = File(File(File(extBase, ROOT_FOLDER_NAME), SUBFOLDER_BACKUPS), LATEST_BACKUP_FILENAME)
        if (backupFile.exists() && backupFile.length() > 0L) {
            return Uri.fromFile(backupFile)
        }
        return null
    }

    /**
     * Scans a user-picked data folder (e.g. Documents/POS or POS/) for restorable .zip backups or quickpos.db.
     */
    fun scanFolderForImportCandidates(treeUri: Uri): List<PosFolderImportCandidate> {
        val candidatesById = linkedMapOf<String, PosFolderImportCandidate>()
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return emptyList()

        val dirsToInspect = mutableListOf(rootDocId)
        val childDirs = listChildDirectories(treeUri, rootDocId)
        childDirs[SUBFOLDER_BACKUPS]?.let { dirsToInspect.add(it) }
        childDirs[ROOT_FOLDER_NAME]?.let { posChildId ->
            dirsToInspect.add(posChildId)
            val nestedDirs = listChildDirectories(treeUri, posChildId)
            nestedDirs[SUBFOLDER_BACKUPS]?.let { dirsToInspect.add(it) }
        }

        dirsToInspect.distinct().forEach { dirId ->
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirId)
            runCatching {
                context.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_SIZE,
                        DocumentsContract.Document.COLUMN_LAST_MODIFIED
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(0) ?: continue
                        val name = cursor.getString(1) ?: continue
                        val mime = cursor.getString(2) ?: ""
                        val size = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                        val modified = if (cursor.isNull(4)) 0L else cursor.getLong(4)
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue

                        val isZip = name.endsWith(".zip", ignoreCase = true) ||
                            mime.equals("application/zip", ignoreCase = true)
                        val isRawDb = name.equals("quickpos.db", ignoreCase = true)
                        if (isZip || isRawDb) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            candidatesById.putIfAbsent(
                                docId,
                                PosFolderImportCandidate(
                                    uri = docUri,
                                    displayName = name,
                                    sizeBytes = size,
                                    lastModified = modified,
                                    isRawDb = isRawDb
                                )
                            )
                        }
                    }
                }
            }
        }

        return candidatesById.values.sortedWith(
            compareBy<PosFolderImportCandidate> { it.isRawDb }
                .thenByDescending { it.lastModified }
                .thenBy { it.displayName }
        )
    }

    fun readSiblingProductImagesFromFolder(treeUri: Uri): List<Pair<String, ByteArray>> {
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return emptyList()
        val imageDirIds = mutableListOf<String>()
        val rootChildren = listChildDirectories(treeUri, rootDocId)
        rootChildren["product_images"]?.let { imageDirIds.add(it) }
        rootChildren[ROOT_FOLDER_NAME]?.let { posId ->
            listChildDirectories(treeUri, posId)["product_images"]?.let { imageDirIds.add(it) }
        }

        val result = mutableListOf<Pair<String, ByteArray>>()
        imageDirIds.forEach { dirId ->
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirId)
            runCatching {
                context.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(0) ?: continue
                        val name = cursor.getString(1) ?: continue
                        val mime = cursor.getString(2) ?: ""
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val bytes = context.contentResolver.openInputStream(docUri)?.use { input ->
                            val buffer = ByteArrayOutputStream()
                            input.copyTo(buffer)
                            buffer.toByteArray()
                        }
                        if (bytes != null) {
                            result.add(name to bytes)
                        }
                    }
                }
            }
        }
        return result
    }

    fun saveFile(
        subfolder: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        overwriteExisting: Boolean,
        customTreeUri: String? = null
    ): Result<String> {
        return try {
            // Always keep app-private POS/ copy updated too
            val privateFile = File(appPrivatePosDir(subfolder), fileName)
            privateFile.writeBytes(bytes)

            val parsedTree = customTreeUri?.takeIf { it.isNotBlank() }?.let {
                runCatching { Uri.parse(it) }.getOrNull()
            }

            if (parsedTree != null && isSafTreeAccessible(parsedTree)) {
                val safOk = writeToSafTree(
                    treeUri = parsedTree,
                    subfolder = subfolder,
                    fileName = fileName,
                    mimeType = mimeType,
                    bytes = bytes,
                    overwriteExisting = overwriteExisting
                )
                if (safOk) {
                    return Result.success(describeActivePosFolder(customTreeUri))
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val docsRel = "${Environment.DIRECTORY_DOCUMENTS}/$ROOT_FOLDER_NAME/$subfolder"
                val savedDocs = writeToMediaStoreCollection(
                    collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                    relativePath = docsRel,
                    fileName = fileName,
                    mimeType = mimeType,
                    bytes = bytes,
                    overwriteExisting = overwriteExisting
                )
                if (savedDocs) {
                    return Result.success("Internal Storage / Documents / $ROOT_FOLDER_NAME / $subfolder")
                }

                val dlRel = "${Environment.DIRECTORY_DOWNLOADS}/$ROOT_FOLDER_NAME/$subfolder"
                val savedDl = writeToMediaStoreCollection(
                    collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                    relativePath = dlRel,
                    fileName = fileName,
                    mimeType = mimeType,
                    bytes = bytes,
                    overwriteExisting = overwriteExisting
                )
                if (savedDl) {
                    return Result.success("Internal Storage / Download / $ROOT_FOLDER_NAME / $subfolder")
                }
            }

            // Legacy API 24-28 (zero-permission app external folder) or Robolectric fallback
            val extBase = context.getExternalFilesDir(null) ?: context.filesDir
            val targetDir = File(File(extBase, ROOT_FOLDER_NAME), subfolder).apply { mkdirs() }
            File(targetDir, fileName).writeBytes(bytes)
            Result.success(targetDir.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun hasPersistedWritePermission(uri: Uri): Boolean {
        return context.contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == uri && perm.isWritePermission
        }
    }

    private fun resolveTreeDisplayName(treeUri: Uri): String? {
        return runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            context.contentResolver.query(
                rootDocUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun hasSafBackupFile(treeUri: Uri): Boolean {
        return runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootName = resolveTreeDisplayName(treeUri) ?: return false
            val posBaseDocId = if (rootName.equals(ROOT_FOLDER_NAME, ignoreCase = true)) {
                rootDocId
            } else {
                listChildDirectories(treeUri, rootDocId)[ROOT_FOLDER_NAME] ?: return false
            }
            val backupsDocId = listChildDirectories(treeUri, posBaseDocId)[SUBFOLDER_BACKUPS] ?: return false
            val docId = findChildDocumentId(treeUri, backupsDocId, LATEST_BACKUP_FILENAME) ?: return false
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.openInputStream(docUri)?.use { it.read() >= 0 } ?: false
        }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun findMediaStoreBackupUri(collection: Uri, relativePath: String): Uri? {
        return runCatching {
            val resolver = context.contentResolver
            val normalizedRel = relativePath.trimEnd('/')
            val relWithSlash = "$normalizedRel/"
            val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? AND (${MediaStore.MediaColumns.RELATIVE_PATH} = ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} = ?)"
            val args = arrayOf("QuickPOS_Latest_Backup%.zip", relWithSlash, normalizedRel)
            resolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_MODIFIED),
                selection,
                args,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val uri = Uri.withAppendedPath(collection, id.toString())
                    val readable = runCatching {
                        resolver.openInputStream(uri)?.use { it.read() >= 0 } ?: false
                    }.getOrDefault(false)
                    if (readable) return uri
                }
            }
            null
        }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun hasMediaStoreBackupFile(collection: Uri, relativePath: String): Boolean {
        return findMediaStoreBackupUri(collection, relativePath) != null
    }

    private fun listChildDirectories(treeUri: Uri, parentDocId: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        runCatching {
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(2) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        result[name] = id
                    }
                }
            }
        }
        return result
    }

    private fun writeToSafTree(
        treeUri: Uri,
        subfolder: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        overwriteExisting: Boolean
    ): Boolean {
        return runCatching {
            val resolver = context.contentResolver
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootName = resolveTreeDisplayName(treeUri) ?: return false
            val posBaseDocId = if (rootName.equals(ROOT_FOLDER_NAME, ignoreCase = true)) {
                rootDocId
            } else {
                findOrCreateChildDir(treeUri, rootDocId, ROOT_FOLDER_NAME) ?: return false
            }
            val subDocId = findOrCreateChildDir(treeUri, posBaseDocId, subfolder) ?: return false
            val subDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, subDocId)

            if (overwriteExisting) {
                findChildDocumentId(treeUri, subDocId, fileName)?.let { existingId ->
                    val existingUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, existingId)
                    runCatching { DocumentsContract.deleteDocument(resolver, existingUri) }
                }
            }

            val createdUri = DocumentsContract.createDocument(resolver, subDocUri, mimeType, fileName)
                ?: return false
            resolver.openOutputStream(createdUri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return false
            true
        }.getOrDefault(false)
    }

    private fun findChildDocumentId(treeUri: Uri, parentDocId: String, displayName: String): String? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            ),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1)
                if (name.equals(displayName, ignoreCase = true)) {
                    return id
                }
            }
        }
        return null
    }

    private fun findOrCreateChildDir(treeUri: Uri, parentDocId: String, dirName: String): String? {
        val resolver = context.contentResolver
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1)
                val mime = cursor.getString(2)
                if (name.equals(dirName, ignoreCase = true) &&
                    mime == DocumentsContract.Document.MIME_TYPE_DIR
                ) {
                    return id
                }
            }
        }

        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val created = DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            dirName
        ) ?: return null
        return DocumentsContract.getDocumentId(created)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeToMediaStoreCollection(
        collection: Uri,
        relativePath: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        overwriteExisting: Boolean
    ): Boolean {
        return runCatching {
            val resolver = context.contentResolver
            val normalizedRel = relativePath.trimEnd('/')
            val relWithSlash = "$normalizedRel/"

            if (overwriteExisting) {
                val namePattern = if (fileName == LATEST_BACKUP_FILENAME) "QuickPOS_Latest_Backup%.zip" else fileName
                val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? AND (${MediaStore.MediaColumns.RELATIVE_PATH} = ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} = ?)"
                val args = arrayOf(namePattern, relWithSlash, normalizedRel)
                resolver.query(collection, arrayOf(MediaStore.MediaColumns._ID), selection, args, null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(0)
                        val existingUri = Uri.withAppendedPath(collection, id.toString())
                        runCatching { resolver.delete(existingUri, null, null) }
                    }
                }
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, normalizedRel)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val itemUri = resolver.insert(collection, values) ?: return false
            try {
                resolver.openOutputStream(itemUri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: throw IllegalStateException("Cannot open output stream for $itemUri")

                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(itemUri, doneValues, null, null)
                true
            } catch (e: Exception) {
                runCatching { resolver.delete(itemUri, null, null) }
                throw e
            }
        }.getOrDefault(false)
    }
}
