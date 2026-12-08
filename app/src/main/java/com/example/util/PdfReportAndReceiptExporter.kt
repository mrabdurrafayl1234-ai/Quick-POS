package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.local.TransactionWithItems
import com.example.data.repository.AppSettings
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class ReportRow(val columns: List<String>)
data class PreparedPdf(val file: File, val pageCount: Int)

class PdfReportAndReceiptExporter(
    private val context: Context,
    private val posFolderStorage: PosFolderStorageManager = PosFolderStorageManager(context)
) {

    private fun exportsDir(): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * Multi-page safe Receipt PDF generator (wraps long names and paginates cleanly so footer/barcode are never clipped).
     */
    fun generateReceiptPdf(
        txnWithItems: TransactionWithItems,
        settings: AppSettings
    ): File = generateReceiptPdfWithPageCount(txnWithItems, settings).file

    internal fun calculateReceiptPageCount(
        txnWithItems: TransactionWithItems,
        settings: AppSettings
    ): Int {
        val pageWidth = 320
        val pageHeight = 792
        val maxContentWidth = pageWidth - 32f
        val bottomMargin = 28f
        val lineHeight = 16f

        val titlePaint = Paint().apply {
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint().apply { textSize = 9.5f }
        val bodyPaint = Paint().apply {
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }

        var pageNumber = 1
        var y = 26f
        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > pageHeight - bottomMargin) {
                pageNumber++
                y = 26f
            }
        }

        val bizLines = wrapTextToWidth(settings.businessName.uppercase(), titlePaint, maxContentWidth)
        for (@Suppress("UNUSED_VARIABLE") line in bizLines) {
            ensureSpace(16f)
            y += 15f
        }
        if (settings.address.isNotBlank()) {
            for (@Suppress("UNUSED_VARIABLE") line in wrapTextToWidth(settings.address, subPaint, maxContentWidth)) {
                ensureSpace(13f)
                y += 12f
            }
        }
        if (settings.phone.isNotBlank()) {
            ensureSpace(13f)
            y += 12f
        }
        y += 6f + 16f // divider + spacing
        y += lineHeight * 2 // receipt id + date
        for (@Suppress("UNUSED_VARIABLE") line in wrapTextToWidth("Cust:    ${txnWithItems.transaction.customerNameSnapshot}", bodyPaint, maxContentWidth)) {
            ensureSpace(lineHeight)
            y += lineHeight
        }
        y += 10f + 16f + 12f // pay + divider + ITEM/TOTAL header

        for (item in txnWithItems.items) {
            val nameLines = wrapTextToWidth(item.productNameSnapshot.ifBlank { "Item" }, bodyPaint, maxContentWidth)
            val blockHeight = (nameLines.size * 13f) + 16f
            ensureSpace(blockHeight)
            y += nameLines.size * 13f + 15f
        }

        val txn = txnWithItems.transaction
        val summaryNeeded = 42f +
            (if (txn.discountAmount > 0.0) lineHeight else 0f) +
            (if (txn.taxAmount > 0.0) lineHeight else 0f)
        ensureSpace(summaryNeeded)
        y += 16f + lineHeight +
            (if (txn.discountAmount > 0.0) lineHeight else 0f) +
            (if (txn.taxAmount > 0.0) lineHeight else 0f) +
            2f + 20f

        ensureSpace(88f)
        return pageNumber
    }

    fun generateReceiptPdfWithPageCount(
        txnWithItems: TransactionWithItems,
        settings: AppSettings
    ): PreparedPdf {
        val txn = txnWithItems.transaction
        val pageWidth = 320
        val pageHeight = 792
        val left = 16f
        val right = pageWidth - 16f
        val center = pageWidth / 2f
        val maxContentWidth = right - left
        val bottomMargin = 28f
        val lineHeight = 16f

        val pdf = PdfDocument()

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subCenterPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
        }
        val subLeftPaint = Paint(subCenterPaint).apply {
            textAlign = Paint.Align.LEFT
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val boldBodyPaint = Paint(bodyPaint).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val rightPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val boldRightPaint = Paint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val dividerPaint = Paint().apply {
            color = Color.GRAY
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 26f

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > pageHeight - bottomMargin) {
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 26f
            }
        }

        val bizLines = wrapTextToWidth(settings.businessName.uppercase(), titlePaint, maxContentWidth)
        for (line in bizLines) {
            ensureSpace(16f)
            canvas.drawText(line, center, y, titlePaint)
            y += 15f
        }
        if (settings.address.isNotBlank()) {
            for (line in wrapTextToWidth(settings.address, subCenterPaint, maxContentWidth)) {
                ensureSpace(13f)
                canvas.drawText(line, center, y, subCenterPaint)
                y += 12f
            }
        }
        if (settings.phone.isNotBlank()) {
            ensureSpace(13f)
            canvas.drawText("Tel: ${settings.phone}", center, y, subCenterPaint)
            y += 12f
        }
        y += 6f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 16f

        canvas.drawText("Receipt: ${txn.id}", left, y, boldBodyPaint)
        y += lineHeight
        canvas.drawText("Date:    ${Formatters.dateTime(txn.createdAt)}", left, y, bodyPaint)
        y += lineHeight
        for (custLine in wrapTextToWidth("Cust:    ${txn.customerNameSnapshot}", bodyPaint, maxContentWidth)) {
            ensureSpace(lineHeight)
            canvas.drawText(custLine, left, y, bodyPaint)
            y += lineHeight
        }
        canvas.drawText("Pay:     ${txn.paymentMethod}", left, y, bodyPaint)
        y += 10f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 16f

        canvas.drawText("ITEM", left, y, boldBodyPaint)
        canvas.drawText("TOTAL", right, y, boldRightPaint)
        y += 12f

        for (item in txnWithItems.items) {
            val nameLines = wrapTextToWidth(item.productNameSnapshot.ifBlank { "Item" }, bodyPaint, maxContentWidth)
            val blockHeight = (nameLines.size * 13f) + 16f
            ensureSpace(blockHeight)
            for (nameLine in nameLines) {
                canvas.drawText(nameLine, left, y, bodyPaint)
                y += 13f
            }
            val qtyStr = "${Formatters.qty(item.qty)} x ${Formatters.currency(item.unitPrice, settings.currency)}"
            canvas.drawText("  $qtyStr", left, y, subLeftPaint)
            canvas.drawText(
                Formatters.currency(item.qty * item.unitPrice, settings.currency),
                right,
                y,
                rightPaint
            )
            y += 15f
        }

        val summaryNeeded = 42f +
            (if (txn.discountAmount > 0.0) lineHeight else 0f) +
            (if (txn.taxAmount > 0.0) lineHeight else 0f)
        ensureSpace(summaryNeeded)
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 16f

        canvas.drawText("Subtotal", left, y, bodyPaint)
        canvas.drawText(Formatters.currency(txn.subtotal, settings.currency), right, y, rightPaint)
        y += lineHeight

        if (txn.discountAmount > 0.0) {
            canvas.drawText("Discount", left, y, bodyPaint)
            canvas.drawText("-${Formatters.currency(txn.discountAmount, settings.currency)}", right, y, rightPaint)
            y += lineHeight
        }
        if (txn.taxAmount > 0.0) {
            canvas.drawText("Tax", left, y, bodyPaint)
            canvas.drawText(Formatters.currency(txn.taxAmount, settings.currency), right, y, rightPaint)
            y += lineHeight
        }

        y += 2f
        canvas.drawText("TOTAL PAID", left, y, boldBodyPaint)
        canvas.drawText(Formatters.currency(txn.totalAmount, settings.currency), right, y, boldRightPaint)
        y += 20f

        ensureSpace(88f)
        // Vector barcode drawn directly into PDF canvas
        drawBarcode(canvas, txn.id, left + 16f, y, pageWidth - 64f, 44f)
        y += 56f
        canvas.drawText(txn.id, center, y, subCenterPaint)
        y += 14f
        canvas.drawText("Thank you for your business!", center, y, subCenterPaint)

        pdf.finishPage(page)

        val outFile = File(exportsDir(), "Receipt_${txn.id}.pdf")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        posFolderStorage.saveFile(
            subfolder = PosFolderStorageManager.SUBFOLDER_RECEIPTS,
            fileName = outFile.name,
            mimeType = "application/pdf",
            bytes = outFile.readBytes(),
            overwriteExisting = true,
            customTreeUri = settings.posFolderUri
        )
        return PreparedPdf(file = outFile, pageCount = pageNumber)
    }

    fun printReceiptPdf(
        txnWithItems: TransactionWithItems,
        settings: AppSettings
    ) {
        val prepared = generateReceiptPdfWithPageCount(txnWithItems, settings)
        val jobName = "${settings.businessName} Receipt ${txnWithItems.transaction.id}"
        printPreparedPdf(prepared.file, jobName, prepared.pageCount)
    }

    fun printPreparedPdf(
        pdfFile: File,
        jobName: String,
        pageCount: Int
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: throw IllegalStateException("Print service is unavailable on this device")

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pageCount.coerceAtLeast(1))
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onWriteCancelled()
                    return
                }
                val fd = destination?.fileDescriptor
                if (fd == null) {
                    callback?.onWriteFailed("Invalid print destination")
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(fd).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun generateTabularReportPdf(
        title: String,
        subtitle: String,
        businessName: String,
        summaryLines: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<ReportRow>,
        customPosFolderUri: String? = null
    ): File {
        val pageWidth = 595 // A4 width pt
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2

        val pdf = PdfDocument()
        val titlePaint = Paint().apply {
            color = Color.parseColor("#0B6E4F")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headingPaint = Paint().apply {
            color = Color.BLACK
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 10f
        }
        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#E7ECE9")
        }
        val cellPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
        }
        val cellBoldPaint = Paint(cellPaint).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 0.8f
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 42f

        canvas.drawText(businessName.uppercase(), margin, y, titlePaint)
        y += 20f
        canvas.drawText(title, margin, y, headingPaint)
        y += 14f
        canvas.drawText("$subtitle  •  Generated ${Formatters.dateTime(System.currentTimeMillis())}", margin, y, subPaint)
        y += 14f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 18f

        for ((k, v) in summaryLines) {
            canvas.drawText("$k:", margin, y, cellBoldPaint)
            canvas.drawText(v, margin + 170f, y, cellPaint)
            y += 15f
        }
        if (summaryLines.isNotEmpty()) y += 10f

        val colCount = headers.size.coerceAtLeast(1)
        val colWidth = contentWidth / colCount

        fun drawTableHeader() {
            canvas.drawRect(margin, y - 12f, pageWidth - margin, y + 6f, headerBgPaint)
            headers.forEachIndexed { i, h ->
                canvas.drawText(h.take(18), margin + i * colWidth + 4f, y, cellBoldPaint)
            }
            y += 16f
        }

        if (headers.isNotEmpty()) drawTableHeader()

        for (row in rows) {
            if (y > pageHeight - 48f) {
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 44f
                if (headers.isNotEmpty()) drawTableHeader()
            }
            row.columns.forEachIndexed { i, col ->
                if (i < colCount) {
                    canvas.drawText(col.take(22), margin + i * colWidth + 4f, y, cellPaint)
                }
            }
            y += 14f
            canvas.drawLine(margin, y - 9f, pageWidth - margin, y - 9f, linePaint)
        }

        pdf.finishPage(page)

        val safeName = title.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(exportsDir(), "${safeName}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        posFolderStorage.saveFile(
            subfolder = PosFolderStorageManager.SUBFOLDER_REPORTS,
            fileName = outFile.name,
            mimeType = "application/pdf",
            bytes = outFile.readBytes(),
            overwriteExisting = false,
            customTreeUri = customPosFolderUri
        )
        return outFile
    }

    fun sharePdfFile(file: File, chooserTitle: String): Result<Unit> {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: ActivityNotFoundException) {
            Result.failure(IllegalStateException("No app available to share or open PDF", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun wrapTextToWidth(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return emptyList()
        val lines = mutableListOf<String>()
        val words = text.trim().split(Regex("\\s+"))
        var current = StringBuilder()

        fun flushCurrent() {
            if (current.isNotEmpty()) {
                lines.add(current.toString())
                current = StringBuilder()
            }
        }

        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                if (current.isNotEmpty()) current.append(' ')
                current.append(word)
            } else {
                flushCurrent()
                if (paint.measureText(word) <= maxWidth) {
                    current.append(word)
                } else {
                    // Break very long token cleanly by width
                    var chunk = StringBuilder()
                    for (ch in word) {
                        val next = chunk.toString() + ch
                        if (paint.measureText(next) <= maxWidth || chunk.isEmpty()) {
                            chunk.append(ch)
                        } else {
                            lines.add(chunk.toString())
                            chunk = StringBuilder().append(ch)
                        }
                    }
                    if (chunk.isNotEmpty()) current.append(chunk)
                }
            }
        }
        flushCurrent()
        return if (lines.isEmpty()) listOf(text) else lines
    }

    private fun drawBarcode(
        canvas: Canvas,
        value: String,
        x: Float,
        y: Float,
        width: Float,
        height: Float
    ) {
        val modules = BarcodeGenerator.encodeCode128Modules(value)
        if (modules.isEmpty()) return
        val barWidth = width / modules.size
        val barPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }
        modules.forEachIndexed { index, isBar ->
            if (isBar) {
                val left = x + index * barWidth
                canvas.drawRect(left, y, left + barWidth + 0.25f, y + height, barPaint)
            }
        }
    }
}
