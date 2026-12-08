package com.example.util

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.example.data.local.QuickPosDatabase
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupManager(private val context: Context) {

    fun buildBackupZipBytes(db: QuickPosDatabase): Result<ByteArray> {
        return try {
            val writableDb = db.openHelper.writableDatabase
            writableDb.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                cursor.moveToFirst()
            }

            val dbFile = context.getDatabasePath(QuickPosDatabase.DB_NAME)
            if (!dbFile.exists()) {
                return Result.failure(IllegalStateException("Database file not found"))
            }

            val dbBytes = dbFile.readBytes()
            val checksum = sha256Hex(dbBytes)
            val imageDirs = listOf(
                File(context.filesDir, "POS/product_images"),
                File(context.filesDir, "product_images")
            )

            val baos = ByteArrayOutputStream()
            ZipOutputStream(BufferedOutputStream(baos)).use { zip ->
                // 1. manifest.txt with version & checksum
                zip.putNextEntry(ZipEntry("manifest.txt"))
                val manifest = "schema_version=1\ndb_sha256=$checksum\ntimestamp=${System.currentTimeMillis()}\n"
                zip.write(manifest.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                // 2. quickpos.db
                zip.putNextEntry(ZipEntry("quickpos.db"))
                zip.write(dbBytes)
                zip.closeEntry()

                // 3. product_images/*
                val seenNames = mutableSetOf<String>()
                imageDirs.forEach { dir ->
                    if (dir.exists() && dir.isDirectory) {
                        dir.listFiles()?.forEach { file ->
                            if (file.isFile && seenNames.add(file.name)) {
                                zip.putNextEntry(ZipEntry("product_images/${file.name}"))
                                FileInputStream(file).use { it.copyTo(zip) }
                                zip.closeEntry()
                            }
                        }
                    }
                }
            }
            Result.success(baos.toByteArray())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun syncBackupToPosFolder(
        db: QuickPosDatabase,
        posFolderStorage: PosFolderStorageManager,
        customTreeUri: String? = null
    ): Result<String> {
        val zipBytes = buildBackupZipBytes(db).getOrElse { return Result.failure(it) }
        val saveZipResult = posFolderStorage.saveFile(
            subfolder = PosFolderStorageManager.SUBFOLDER_BACKUPS,
            fileName = "QuickPOS_Latest_Backup.zip",
            mimeType = "application/zip",
            bytes = zipBytes,
            overwriteExisting = true,
            customTreeUri = customTreeUri
        )

        val readmeBytes = (
            "QuickPOS Storage Folder\n" +
                "Last Sync: ${Formatters.dateTime(System.currentTimeMillis())}\n" +
                "Contents:\n" +
                "- Backups/QuickPOS_Latest_Backup.zip (Full database backup & product images)\n" +
                "- Receipts/ (Saved transaction receipt PDFs)\n" +
                "- Reports/ (Saved inventory, sales, P&L, expense, and purchase PDF reports)\n"
            ).toByteArray(Charsets.UTF_8)
        posFolderStorage.saveFile(
            subfolder = PosFolderStorageManager.SUBFOLDER_BACKUPS,
            fileName = "QuickPOS_Info.txt",
            mimeType = "text/plain",
            bytes = readmeBytes,
            overwriteExisting = true,
            customTreeUri = customTreeUri
        )

        return saveZipResult
    }

    fun exportBackupToUri(
        db: QuickPosDatabase,
        destinationUri: Uri
    ): Result<String> {
        return try {
            val zipBytes = buildBackupZipBytes(db).getOrElse { return Result.failure(it) }
            context.contentResolver.openOutputStream(destinationUri)?.use { outStream ->
                outStream.write(zipBytes)
                outStream.flush()
            } ?: return Result.failure(IllegalStateException("Unable to open backup destination"))

            Result.success("Backup exported successfully")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun restoreBackupFromUri(
        sourceUri: Uri,
        onBeforeSwap: () -> Unit,
        onAfterSwap: () -> Unit
    ): Result<String> {
        val tempDir = File(context.cacheDir, "restore_staging_${System.currentTimeMillis()}")
        return try {
            tempDir.mkdirs()
            val stagedImagesDir = File(tempDir, "product_images").apply { mkdirs() }
            var stagedDbFile: File? = null
            var expectedChecksum: String? = null

            context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val cleanName = entry.name
                            val destFile = File(tempDir, cleanName)
                            // Guard against Zip Slip path traversal
                            if (!destFile.canonicalPath.startsWith(tempDir.canonicalPath + File.separator)) {
                                throw SecurityException("Invalid backup archive entry: $cleanName")
                            }
                            destFile.parentFile?.mkdirs()
                            FileOutputStream(destFile).use { fos ->
                                zip.copyTo(fos)
                            }
                            when {
                                cleanName == "quickpos.db" -> stagedDbFile = destFile
                                cleanName == "manifest.txt" -> {
                                    destFile.readLines().forEach { line ->
                                        if (line.startsWith("db_sha256=")) {
                                            expectedChecksum = line.removePrefix("db_sha256=").trim()
                                        }
                                    }
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } ?: return Result.failure(IllegalStateException("Unable to read backup file"))

            val dbCandidate = stagedDbFile
                ?: return Result.failure(IllegalArgumentException("Invalid backup: quickpos.db missing"))

            if (expectedChecksum != null) {
                val actualChecksum = sha256Hex(dbCandidate.readBytes())
                if (!actualChecksum.equals(expectedChecksum, ignoreCase = true)) {
                    return Result.failure(IllegalArgumentException("Backup checksum verification failed"))
                }
            }

            // Validate SQLite schema integrity before replacing live DB
            val testDb = SQLiteDatabase.openDatabase(
                dbCandidate.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )
            testDb.use { sqlite ->
                val requiredTables = listOf("products", "customers", "transactions", "expenses", "purchases", "app_settings")
                for (table in requiredTables) {
                    sqlite.rawQuery(
                        "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
                        arrayOf(table)
                    ).use { cursor ->
                        if (!cursor.moveToFirst()) {
                            return Result.failure(IllegalArgumentException("Backup schema missing table '$table'"))
                        }
                    }
                }
            }

            val rollbackDb = File(tempDir, "rollback_${QuickPosDatabase.DB_NAME}")
            onBeforeSwap()
            try {
                val targetDb = context.getDatabasePath(QuickPosDatabase.DB_NAME)
                targetDb.parentFile?.mkdirs()
                if (targetDb.exists()) {
                    targetDb.copyTo(rollbackDb, overwrite = true)
                }
                File(targetDb.absolutePath + "-wal").delete()
                File(targetDb.absolutePath + "-shm").delete()
                try {
                    dbCandidate.copyTo(targetDb, overwrite = true)

                    val livePosImagesDir = File(context.filesDir, "POS/product_images").apply { mkdirs() }
                    livePosImagesDir.listFiles()?.forEach { it.delete() }
                    File(context.filesDir, "product_images").takeIf { it.exists() }?.listFiles()?.forEach { it.delete() }
                    stagedImagesDir.listFiles()?.forEach { img ->
                        if (img.isFile) {
                            img.copyTo(File(livePosImagesDir, img.name), overwrite = true)
                        }
                    }
                } catch (swapError: Exception) {
                    if (rollbackDb.exists()) {
                        runCatching { rollbackDb.copyTo(targetDb, overwrite = true) }
                    }
                    throw swapError
                }
            } finally {
                onAfterSwap()
            }
            Result.success("Backup restored successfully")
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    fun restoreRawDatabaseFromUri(
        dbUri: Uri,
        siblingImages: List<Pair<String, ByteArray>>,
        onBeforeSwap: () -> Unit,
        onAfterSwap: () -> Unit
    ): Result<String> {
        val tempFile = File(context.cacheDir, "restore_raw_${System.currentTimeMillis()}.db")
        return try {
            context.contentResolver.openInputStream(dbUri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: return Result.failure(IllegalStateException("Unable to read database file"))

            val testDb = SQLiteDatabase.openDatabase(
                tempFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )
            testDb.use { sqlite ->
                val requiredTables = listOf("products", "customers", "transactions", "expenses", "purchases", "app_settings")
                for (table in requiredTables) {
                    sqlite.rawQuery(
                        "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
                        arrayOf(table)
                    ).use { cursor ->
                        if (!cursor.moveToFirst()) {
                            return Result.failure(IllegalArgumentException("Database schema missing table '$table'"))
                        }
                    }
                }
            }

            val rollbackDb = File(context.cacheDir, "rollback_raw_${System.currentTimeMillis()}.db")
            onBeforeSwap()
            try {
                val targetDb = context.getDatabasePath(QuickPosDatabase.DB_NAME)
                targetDb.parentFile?.mkdirs()
                if (targetDb.exists()) {
                    targetDb.copyTo(rollbackDb, overwrite = true)
                }
                File(targetDb.absolutePath + "-wal").delete()
                File(targetDb.absolutePath + "-shm").delete()
                try {
                    tempFile.copyTo(targetDb, overwrite = true)

                    if (siblingImages.isNotEmpty()) {
                        val livePosImagesDir = File(context.filesDir, "POS/product_images").apply { mkdirs() }
                        siblingImages.forEach { (name, bytes) ->
                            File(livePosImagesDir, name).writeBytes(bytes)
                        }
                    }
                } catch (swapError: Exception) {
                    if (rollbackDb.exists()) {
                        runCatching { rollbackDb.copyTo(targetDb, overwrite = true) }
                    }
                    throw swapError
                }
            } finally {
                onAfterSwap()
                rollbackDb.delete()
            }
            Result.success("Data folder database restored successfully")
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempFile.delete()
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
