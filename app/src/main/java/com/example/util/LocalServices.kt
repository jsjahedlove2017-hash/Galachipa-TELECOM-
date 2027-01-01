package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.Xml
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import com.example.data.Memo
import com.example.data.PaymentChannel
import com.example.data.PrintSize
import com.example.data.ProductUnit
import com.example.data.SHOP_ADDRESS
import com.example.data.SHOP_NAME_BN
import com.example.data.SHOP_NAME_EN
import com.example.data.SHOP_PHONE
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class BulkProductRow(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val categoryName: String,
    val subcategory: String,
    val unit: String,
    val purchasePrice: Double,
    val sellingPrice: Double,
    val stock: Double = 1000.0,
    val discountPercent: Double? = null,
    val purchasePriceMissing: Boolean = false
)

object LocalImageStore {
    fun saveCompressedImage(context: Context, sourceUri: Uri): Result<String> = runCatching {
        val dir = File(context.filesDir, "product_images").apply { mkdirs() }
        val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: error("ছবি পড়া যায়নি")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        var sampleSize = 1
        val maxDim = 900
        while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: error("ছবি ডিকোড করা যায়নি")

        val longest = max(decoded.width, decoded.height)
        val bitmap = if (longest > maxDim) {
            val ratio = maxDim.toFloat() / longest.toFloat()
            val scaledW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
            val scaledH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
            decoded.scale(scaledW, scaledH, filter = true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val ext = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "webp" else "jpg"
        val outFile = File(dir, "prod_${UUID.randomUUID()}.$ext")
        FileOutputStream(outFile).use { fos ->
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.JPEG
            }
            bitmap.compress(format, 82, fos)
        }
        bitmap.recycle()
        outFile.absolutePath
    }
}

object BulkSheetParser {
    fun parseFromUri(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String? = null
    ): Result<List<BulkProductRow>> = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("ফাইল খোলা যায়নি")
        val lowerName = fileName.lowercase()
        val lowerMime = mimeType?.lowercase().orEmpty()
        when {
            lowerName.endsWith(".pdf") || lowerMime.contains("pdf") || isPdfHeader(bytes) -> {
                val rows = BulkPdfParser.extractRows(context, bytes)
                if (rows.isEmpty()) error("PDF ফাইল থেকে কোনো পণ্যের টেবিল পাওয়া যায়নি")
                mapRowsToProducts(rows)
            }
            lowerName.endsWith(".xlsx") || lowerMime.contains("spreadsheetml") || isZipHeader(bytes) -> {
                parseXlsx(bytes)
            }
            else -> {
                parseCsv(bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF"))
            }
        }
    }

    private fun isZipHeader(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

    private fun isPdfHeader(bytes: ByteArray): Boolean =
        bytes.size >= 5 &&
            bytes[0] == '%'.code.toByte() &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[4] == '-'.code.toByte()

    private fun parseCsv(text: String): List<BulkProductRow> {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val rows = lines.map { splitDelimitedLine(it) }
        return mapRowsToProducts(rows)
    }

    fun splitDelimitedLine(line: String, forcedDelimiter: Char? = null): List<String> {
        val delimiter = forcedDelimiter ?: when {
            line.count { it == '\t' } > line.count { it == ',' } -> '\t'
            line.count { it == ';' } > line.count { it == ',' } -> ';'
            else -> ','
        }
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    result += cur.toString().trim()
                    cur.clear()
                }
                else -> cur.append(ch)
            }
        }
        result += cur.toString().trim()
        return result
    }

    private fun parseXlsx(bytes: ByteArray): List<BulkProductRow> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "xl/sharedStrings.xml" || entry.name == "xl/worksheets/sheet1.xml") {
                    entries[entry.name] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetXml = entries["xl/worksheets/sheet1.xml"] ?: error("XLSX ফাইলে sheet1 পাওয়া যায়নি")
        val rows = parseWorksheet(sheetXml, sharedStrings)
        return mapRowsToProducts(rows)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inSi = false
        var inT = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> { inSi = true; sb.clear() }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inSi && inT) sb.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inT = false
                    "si" -> { inSi = false; list += sb.toString() }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheet(xmlBytes: ByteArray, shared: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var curRow = mutableListOf<String>()
        var cellType = ""
        var cellRef = ""
        var inValue = false
        val valBuf = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> curRow = mutableListOf()
                    "c" -> {
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        cellRef = parser.getAttributeValue(null, "r").orEmpty()
                        valBuf.clear()
                    }
                    "v", "t" -> inValue = true
                }
                XmlPullParser.TEXT -> if (inValue) valBuf.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v", "t" -> inValue = false
                    "c" -> {
                        val raw = valBuf.toString().trim()
                        val resolved = if (cellType == "s") {
                            raw.toIntOrNull()?.let { idx -> shared.getOrNull(idx) }.orEmpty()
                        } else raw
                        val colIdx = columnIndexFromRef(cellRef)
                        if (colIdx >= 0) {
                            while (curRow.size < colIdx) curRow += ""
                            if (colIdx == curRow.size) curRow += resolved else curRow[colIdx] = resolved
                        } else {
                            curRow += resolved
                        }
                    }
                    "row" -> if (curRow.any { it.isNotBlank() }) rows += curRow
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromRef(cellRef: String): Int {
        val letters = cellRef.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return -1
        var idx = 0
        for (ch in letters) {
            idx = idx * 26 + (ch - 'A' + 1)
        }
        return idx - 1
    }

    private data class ColumnMap(
        val name: Int = 0,
        val category: Int = 1,
        val subcategory: Int = 2,
        val unit: Int = 3,
        val purchase: Int = 4,
        val selling: Int = 5,
        val stock: Int = 6,
        val discount: Int = 7
    )

    private fun isHeaderRow(cols: List<String>): Boolean {
        val joined = cols.joinToString(" ").lowercase()
        val hits = listOf(
            "name", "নাম", "product", "পণ্য",
            "category", "ক্যাটা", "subcategory", "সাব",
            "unit", "একক", "purchase", "ক্রয়", "buy",
            "sell", "বিক্র", "price", "দাম", "stock", "স্টক",
            "discount", "ডিসকাউন্ট"
        ).count { joined.contains(it) }
        return hits >= 2
    }

    private fun detectColumnMap(header: List<String>): ColumnMap {
        fun findCol(vararg keys: String): Int? = header.indexOfFirst { cell ->
            val low = cell.trim().lowercase()
            keys.any { low.contains(it) }
        }.takeIf { it >= 0 }

        val subCol = findCol("সাব", "sub")
        val catCol = header.indexOfFirst { cell ->
            val low = cell.trim().lowercase()
            (low.contains("ক্যাটা") || low.contains("cat")) && !(low.contains("সাব") || low.contains("sub"))
        }.takeIf { it >= 0 }

        return ColumnMap(
            name = findCol("পণ্যের নাম", "product name", "name", "নাম", "product", "item") ?: 0,
            category = catCol ?: 1,
            subcategory = subCol ?: 2,
            unit = findCol("একক", "unit") ?: 3,
            purchase = findCol("ক্রয়", "purchase", "buy", "cost") ?: 4,
            selling = findCol("বিক্র", "sell", "sale", "mrp", "price", "দাম") ?: 5,
            stock = findCol("স্টক", "stock", "qty", "পরিমাণ") ?: 6,
            discount = findCol("ডিসকাউন্ট", "discount", "disc", "%") ?: 7
        )
    }

    private fun mapRowsToProducts(rows: List<List<String>>): List<BulkProductRow> {
        if (rows.isEmpty()) return emptyList()
        val headerIdx = rows.indexOfFirst { isHeaderRow(it) }.takeIf { it >= 0 && it <= 3 }
        val colMap = if (headerIdx != null) detectColumnMap(rows[headerIdx]) else ColumnMap()
        val dataRows = if (headerIdx != null) rows.drop(headerIdx + 1) else rows

        return dataRows.mapNotNull { cols ->
            if (isHeaderRow(cols)) return@mapNotNull null
            val name = cols.getOrNull(colMap.name)?.trim().orEmpty()
            if (name.isBlank() || name.length < 2) return@mapNotNull null
            if (name.startsWith("•") || name.startsWith("*") || name.startsWith("নোট")) return@mapNotNull null

            val category = cols.getOrNull(colMap.category)?.trim().orEmpty().ifBlank { "মোবাইল এক্সেসরিজ" }
            val sub = cols.getOrNull(colMap.subcategory)?.trim().orEmpty().ifBlank { "সাধারণ" }
            val unit = ProductUnit.normalize(cols.getOrNull(colMap.unit))
            val parsedBuy = BulkDiscountRules.parseNumber(cols.getOrNull(colMap.purchase))
            val parsedSell = BulkDiscountRules.parseNumber(cols.getOrNull(colMap.selling))
            val parsedStock = BulkDiscountRules.parseNumber(cols.getOrNull(colMap.stock))
            val parsedDisc = BulkDiscountRules.parseNumber(cols.getOrNull(colMap.discount))
                ?.coerceIn(0.0, 99.0)

            val buyVal = (parsedBuy ?: 0.0).coerceAtLeast(0.0)
            val sellVal = (parsedSell ?: 0.0).coerceAtLeast(0.0)
            val stockVal = (parsedStock ?: 1000.0).coerceAtLeast(0.0)
            val missingBuy = parsedBuy == null || buyVal <= 0.0

            BulkProductRow(
                name = name,
                categoryName = category,
                subcategory = sub,
                unit = unit,
                purchasePrice = buyVal,
                sellingPrice = sellVal,
                stock = stockVal,
                discountPercent = parsedDisc,
                purchasePriceMissing = missingBuy
            )
        }
    }
}

object MemoRenderer {
    fun renderMemoBitmap(context: Context, memo: Memo, printSize: PrintSize): Bitmap =
        BrandedMemoRenderer.render(context, memo, printSize, highRes = false)

    fun exportPng(context: Context, memo: Memo, printSize: PrintSize): Result<Uri> =
        BrandedMemoRenderer.exportPngToCache(context, memo, printSize)

    fun exportJpg(context: Context, memo: Memo, printSize: PrintSize): Result<Uri> =
        BrandedMemoRenderer.exportJpgToCache(context, memo, printSize)

    fun exportPdf(context: Context, memo: Memo, printSize: PrintSize): Result<Uri> = runCatching {
        val bitmap = renderMemoBitmap(context, memo, printSize)
        val doc = PdfDocument()
        val pageWidth = when (printSize) {
            PrintSize.THERMAL_58 -> 164
            PrintSize.THERMAL_80 -> 226
            PrintSize.A4 -> 595
        }
        val pageHeight = ((bitmap.height.toFloat() / bitmap.width) * pageWidth).roundToInt().coerceAtLeast(240)
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val dest = android.graphics.Rect(0, 0, pageWidth, pageHeight)
        page.canvas.drawBitmap(bitmap, null, dest, null)
        doc.finishPage(page)

        val dir = File(context.cacheDir, "memos").apply { mkdirs() }
        val file = File(dir, "memo_${memo.memoNumber}_${printSize.key}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        bitmap.recycle()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun printMemo(context: Context, memo: Memo, printSize: PrintSize) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val pdfFile = exportPdf(context, memo, printSize).getOrNull()?.let {
            File(File(context.cacheDir, "memos"), "memo_${memo.memoNumber}_${printSize.key}.pdf")
        } ?: return

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("Memo_${memo.memoNumber}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    pdfFile.inputStream().use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print("Memo_${memo.memoNumber}", adapter, null)
    }

    fun memoSummaryText(memo: Memo): String = buildString {
        appendLine(SHOP_NAME_BN)
        appendLine("মোবাইল: $SHOP_PHONE | $SHOP_ADDRESS")
        appendLine("মেমো নং: ${memo.memoNumber} | তারিখ: ${Formatters.displayDate(memo.dateStr)}")
        val statusTxt = if (memo.delivered) {
            "ডেলিভারি সম্পন্ন" + (memo.deliveredAt?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
        } else "আনডেলিভারি"
        appendLine("স্ট্যাটাস: $statusTxt")
        appendLine("কাস্টমার: ${memo.customerName} (${memo.customerPhone})")
        if (memo.customerRoute.isNotBlank()) appendLine("রুট/এলাকা: ${memo.customerRoute}")
        appendLine("----------------------------")
        memo.parsedItems().forEachIndexed { idx, it ->
            appendLine("${idx + 1}. ${it.name} (${Formatters.qty(it.qty)} ${it.unit}) = ${Formatters.taka(it.lineTotal)}")
        }
        appendLine("----------------------------")
        appendLine("বর্তমান বিল: ${Formatters.taka(memo.totalAmount)}")
        if (memo.previousDueAmount > 0) {
            if (memo.previousDueIncluded) {
                appendLine("আগের বকেয়া: ${Formatters.taka(memo.previousDueAmount)}")
                appendLine("মোট পাওনা: ${Formatters.taka(memo.totalAmount + memo.previousDueAmount)}")
            } else {
                appendLine("আগের বকেয়া (আলাদা): ${Formatters.taka(memo.previousDueAmount)}")
            }
        }
        appendLine("জমা: ${Formatters.taka(memo.paidAmount)}")
        if (memo.dueAmount > 0) appendLine("নতুন বকেয়া: ${Formatters.taka(memo.dueAmount)}")
    }
}
