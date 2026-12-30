package com.example.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.Category
import com.example.data.ProductUnit
import com.example.data.SHOP_ADDRESS
import com.example.data.SHOP_NAME_BN
import com.example.data.SHOP_NAME_EN
import com.example.data.SHOP_PHONE
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import kotlin.math.roundToInt

/**
 * Default purchase discount rules requested by Galachipa Telecom & Mart:
 * Mobile Accessories 14%, Electrical 17%, Wire/Cable 10%.
 * Respects any matching custom category discount when no explicit wire rule overrides it.
 */
object BulkDiscountRules {
    fun defaultDiscountPercent(
        categoryName: String,
        subcategory: String,
        categories: List<Category>
    ): Double {
        val catLower = categoryName.lowercase()
        val subLower = subcategory.lowercase()
        val combined = "$catLower $subLower"

        // Wire / cable specific rule: 10%
        if (combined.contains("তার") || combined.contains("wire") || combined.contains("cable") || combined.contains("কেবল")) {
            return 10.0
        }

        // Check exact matching category configured in admin panel
        val matched = categories.firstOrNull { it.name.equals(categoryName.trim(), ignoreCase = true) }
        if (matched != null && matched.discountPercent > 0.0) {
            return matched.discountPercent
        }

        // Built-in defaults
        return when {
            catLower.contains("ইলেক") || catLower.contains("elect") || catLower.contains("হার্ড") -> 17.0
            catLower.contains("মোবাইল") || catLower.contains("mobile") || catLower.contains("টেলিকম") -> 14.0
            else -> 0.0
        }
    }

    fun calculatePurchasePrice(sellingPrice: Double, discountPercent: Double): Double {
        if (sellingPrice <= 0.0) return 0.0
        val clamped = discountPercent.coerceIn(0.0, 99.0)
        return ((sellingPrice * (1.0 - clamped / 100.0)) * 100.0).roundToInt() / 100.0
    }

    fun normalizeDigits(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '০'..'৯' -> sb.append(('0'.code + (ch - '০')).toChar())
                '৳', ',', ' ' -> if (ch == ',') sb.append(ch) // handled by caller
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseNumber(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val cleaned = normalizeDigits(raw)
            .replace("৳", "")
            .replace("%", "")
            .replace(",", "")
            .replace("টাকা", "")
            .replace("tk", "", ignoreCase = true)
            .replace("taka", "", ignoreCase = true)
            .replace("pcs", "", ignoreCase = true)
            .trim()
        if (cleaned.isBlank() || cleaned == "-" || cleaned.equals("auto", true) || cleaned == "অটো") {
            return null
        }
        val match = Regex("-?\\d+(?:\\.\\d+)?").find(cleaned) ?: return null
        return match.value.toDoubleOrNull()
    }
}

object SampleImportTemplateGenerator {
    const val SAMPLE_PDF_FILE_NAME = "Sample_Product_Import_Template.pdf"
    const val SAMPLE_CSV_FILE_NAME = "Sample_Product_Import_Template.csv"
    private const val MARKER_PREFIX = "%GALACHIPA_IMPORT_CSV_B64:"
    private const val MARKER_SUFFIX = "%"

    private data class TemplateRow(
        val name: String,
        val category: String,
        val subcategory: String,
        val unit: String,
        val purchasePrice: String,
        val sellingPrice: String,
        val stock: String,
        val discountPercent: String
    )

    private val sampleRows = listOf(
        TemplateRow("Type-C Fast Cable 1m", "মোবাইল এক্সেসরিজ", "ক্যাবল", "পিস", "86", "100", "1000", "14"),
        TemplateRow("20W PD Charger Adapter", "মোবাইল এক্সেসরিজ", "চার্জার", "পিস", "", "250", "1000", "14"),
        TemplateRow("LED Bulb 12W Daylight", "ইলেকট্রিক্যাল ও হার্ডওয়্যার", "LED লাইট", "পিস", "124.5", "150", "1000", "17"),
        TemplateRow("BRB Twin Wire 1.5mm", "ইলেকট্রিক্যাল ও হার্ডওয়্যার", "তার ও কেবল", "গজ", "", "40", "1000", "10"),
        TemplateRow("6-Gang Multi Plug 5m", "ইলেকট্রিক্যাল ও হার্ডওয়্যার", "মাল্টিপ্লাগ", "পিস", "415", "500", "1000", "17"),
        TemplateRow("Fresh Exercise Khata 120p", "স্টেশনারি ও মনোহরি", "খাতা", "ডজন", "420", "480", "1000", "12.5")
    )

    private fun buildRawCsv(): String = buildString {
        appendLine("পণ্যের নাম,ক্যাটাগরি,সাব-ক্যাটাগরি,একক,ক্রয়মূল্য,বিক্রয়মূল্য,স্টক,ডিসকাউন্ট %")
        sampleRows.forEach { r ->
            appendLine("${r.name},${r.category},${r.subcategory},${r.unit},${r.purchasePrice},${r.sellingPrice},${r.stock},${r.discountPercent}")
        }
    }

    fun generateSampleCsvBytes(): ByteArray {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val content = buildRawCsv().toByteArray(StandardCharsets.UTF_8)
        return bom + content
    }

    fun extractEmbeddedTemplateCsv(pdfBytes: ByteArray): String? {
        val text = String(pdfBytes, StandardCharsets.ISO_8859_1)
        val startIdx = text.lastIndexOf(MARKER_PREFIX)
        if (startIdx < 0) return null
        val contentStart = startIdx + MARKER_PREFIX.length
        val endIdx = text.indexOf(MARKER_SUFFIX, contentStart)
        if (endIdx <= contentStart) return null
        val b64 = text.substring(contentStart, endIdx).trim()
        return runCatching {
            val decoded = Base64.decode(b64, Base64.NO_WRAP or Base64.DEFAULT)
            String(decoded, StandardCharsets.UTF_8)
        }.getOrNull()
    }

    fun generateSamplePdfBytes(context: Context): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 width in pt (72 dpi)
        val pageHeight = 842 // A4 height in pt
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val bnFont = runCatching {
            ResourcesCompat.getFont(context, R.font.hind_siliguri)
        }.getOrNull() ?: Typeface.DEFAULT
        val bnBold = Typeface.create(bnFont, Typeface.BOLD)

        val navy = Color.parseColor("#0A162E")
        val navySoft = Color.parseColor("#132344")
        val cyan = Color.parseColor("#0284C7")
        val gold = Color.parseColor("#D4A138")
        val goldLightBg = Color.parseColor("#FFFBEB")
        val slateDark = Color.parseColor("#0F172A")
        val slateMuted = Color.parseColor("#475569")
        val borderGray = Color.parseColor("#CBD5E1")
        val zebraBg = Color.parseColor("#F8FAFC")
        val headerBg = Color.parseColor("#EEF2F7")

        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = borderGray
            strokeWidth = 0.8f
        }

        val pad = 26f
        val innerW = pageWidth - pad * 2f

        // Background
        canvas.drawColor(Color.WHITE)

        // Branded Header Banner
        val bannerH = 92f
        fill.color = navy
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), bannerH, fill)
        fill.color = gold
        canvas.drawRect(0f, bannerH, pageWidth.toFloat(), bannerH + 3.5f, fill)

        val logoSize = 52f
        val logoTop = (bannerH - logoSize) / 2f
        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.galachipa_logo)
        }.getOrNull()
        if (logoBmp != null) {
            val dest = RectF(pad, logoTop, pad + logoSize, logoTop + logoSize)
            val clip = Path().apply { addRoundRect(dest, 8f, 8f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawBitmap(logoBmp, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            logoBmp.recycle()
        }

        val titleX = pad + logoSize + 14f
        canvas.drawText(
            SHOP_NAME_BN,
            titleX,
            34f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FDE68A")
                textSize = 18f
                typeface = bnBold
            }
        )
        canvas.drawText(
            "$SHOP_NAME_EN  |  $SHOP_PHONE  |  $SHOP_ADDRESS",
            titleX,
            52f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                textSize = 9.5f
                typeface = bnFont
            }
        )
        canvas.drawText(
            "পণ্য বাল্ক ইমপোর্ট স্যাম্পল টেমপ্লেট (Sample Product Import Template)",
            titleX,
            71f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7DD3FC")
                textSize = 11f
                typeface = bnBold
            }
        )

        var y = bannerH + 22f

        // Template Rules Box
        val rules = listOf(
            "• কলাম ১ — পণ্যের নাম (বাধ্যতামূলক): ইংরেজি বা বাংলায় স্পষ্ট নাম লিখুন। যেমন: Type-C Fast Cable 1m",
            "• কলাম ২ — ক্যাটাগরি: মোবাইল এক্সেসরিজ / ইলেকট্রিক্যাল ও হার্ডওয়্যার / স্টেশনারি ও মনোহরি",
            "• কলাম ৩ — সাব-ক্যাটাগরি: যেমন চার্জার, ক্যাবল, LED লাইট, তার ও কেবল, খাতা",
            "• কলাম ৪ — একক: পিস / ডজন / গজ (খালি থাকলে ডিফল্ট 'পিস' ধরা হবে)",
            "• কলাম ৫ — ক্রয়মূল্য (৳): খালি রাখলে ডিসকাউন্ট % অনুযায়ী অটো-ক্যালকুলেট অপশন দিয়ে হিসাব হবে",
            "• কলাম ৬ — বিক্রয়মূল্য (৳): ক্রেতার বিক্রয়মূল্য লিখুন (সংখ্যায়)",
            "• কলাম ৭ — স্টক: প্রাথমিক স্টক সংখ্যা (খালি থাকলে ডিফল্ট 1000 ধরা হবে)",
            "• কলাম ৮ — ডিসকাউন্ট %: খালি থাকলে ক্যাটাগরি ডিফল্ট (মোবাইল ১৪%, ইলেকট্রিক্যাল ১৭%, তার ১০%)"
        )
        val rulesBoxH = 26f + rules.size * 16.5f + 10f
        val rulesRect = RectF(pad, y, pageWidth - pad, y + rulesBoxH)
        fill.color = goldLightBg
        canvas.drawRoundRect(rulesRect, 8f, 8f, fill)
        stroke.color = gold
        canvas.drawRoundRect(rulesRect, 8f, 8f, stroke)
        stroke.color = borderGray

        canvas.drawText(
            "ফাইল প্রস্তুতের নিয়মাবলী (Import Rules)",
            pad + 12f,
            y + 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navy
                textSize = 11.5f
                typeface = bnBold
            }
        )
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 9.0f
            typeface = bnFont
        }
        var ry = y + 36f
        rules.forEach { line ->
            canvas.drawText(line, pad + 12f, ry, rulePaint)
            ry += 16.5f
        }

        y = rulesRect.bottom + 20f

        // Section Heading
        canvas.drawText(
            "উদাহরণ টেবিল (Sample Table — এই ফরম্যাটে PDF / Excel / CSV তৈরি করুন)",
            pad,
            y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navySoft
                textSize = 11.5f
                typeface = bnBold
            }
        )
        y += 10f

        // 8-column widths summing to innerW (543pt)
        val weights = floatArrayOf(0.24f, 0.19f, 0.12f, 0.07f, 0.095f, 0.095f, 0.085f, 0.105f)
        val colLefts = FloatArray(weights.size)
        val colWidths = FloatArray(weights.size)
        var accX = pad
        for (i in weights.indices) {
            colLefts[i] = accX
            colWidths[i] = innerW * weights[i]
            accX += colWidths[i]
        }

        val headers = listOf(
            "পণ্যের নাম" to "Product Name",
            "ক্যাটাগরি" to "Category",
            "সাব-ক্যাটাগরি" to "Subcategory",
            "একক" to "Unit",
            "ক্রয় (৳)" to "Buy Price",
            "বিক্রয় (৳)" to "Sell Price",
            "স্টক" to "Stock",
            "ডিসকাউন্ট %" to "Disc %"
        )

        val headerH = 34f
        fill.color = navy
        canvas.drawRect(pad, y, pageWidth - pad, y + headerH, fill)
        stroke.color = navy
        canvas.drawRect(pad, y, pageWidth - pad, y + headerH, stroke)

        val hBnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.4f
            typeface = bnBold
        }
        val hEnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#93C5FD")
            textSize = 6.9f
            typeface = bnFont
        }
        val vertWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            strokeWidth = 0.6f
        }
        headers.forEachIndexed { idx, (bn, en) ->
            val cx = colLefts[idx] + 4f
            canvas.drawText(bn, cx, y + 14f, hBnPaint)
            canvas.drawText(en, cx, y + 26f, hEnPaint)
            if (idx > 0) canvas.drawLine(colLefts[idx], y, colLefts[idx], y + headerH, vertWhite)
        }
        y += headerH
        stroke.color = borderGray

        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 7.9f
            typeface = bnFont
        }
        val numPaint = Paint(cellPaint).apply {
            textAlign = Paint.Align.RIGHT
        }
        val autoPaint = Paint(cellPaint).apply {
            color = cyan
            textAlign = Paint.Align.RIGHT
            typeface = bnBold
        }

        fun fitText(text: String, maxW: Float, paint: Paint): String {
            if (paint.measureText(text) <= maxW) return text
            var cut = text
            while (cut.length > 2 && paint.measureText("$cut..") > maxW) {
                cut = cut.dropLast(1)
            }
            return "$cut.."
        }

        val rowH = 27f
        sampleRows.forEachIndexed { rowIdx, r ->
            val rowRect = RectF(pad, y, pageWidth - pad, y + rowH)
            if (rowIdx % 2 == 1) {
                fill.color = zebraBg
                canvas.drawRect(rowRect, fill)
            }
            canvas.drawRect(rowRect, stroke)
            val ty = y + 17f
            val vals = listOf(r.name, r.category, r.subcategory, r.unit, r.purchasePrice, r.sellingPrice, r.stock, r.discountPercent)
            vals.forEachIndexed { idx, rawVal ->
                if (idx > 0) canvas.drawLine(colLefts[idx], y, colLefts[idx], y + rowH, stroke)
                when (idx) {
                    0, 1, 2 -> canvas.drawText(
                        fitText(rawVal, colWidths[idx] - 7f, cellPaint),
                        colLefts[idx] + 4f,
                        ty,
                        cellPaint
                    )
                    3 -> {
                        val cp = Paint(cellPaint).apply { textAlign = Paint.Align.CENTER }
                        canvas.drawText(rawVal, colLefts[idx] + colWidths[idx] / 2f, ty, cp)
                    }
                    4 -> {
                        if (rawVal.isBlank()) {
                            canvas.drawText("অটো*", colLefts[idx] + colWidths[idx] - 5f, ty, autoPaint)
                        } else {
                            canvas.drawText(rawVal, colLefts[idx] + colWidths[idx] - 5f, ty, numPaint)
                        }
                    }
                    7 -> canvas.drawText("$rawVal%", colLefts[idx] + colWidths[idx] - 5f, ty, numPaint)
                    else -> canvas.drawText(rawVal, colLefts[idx] + colWidths[idx] - 5f, ty, numPaint)
                }
            }
            y += rowH
        }

        // Note under table
        y += 14f
        fill.color = headerBg
        val noteRect = RectF(pad, y, pageWidth - pad, y + 48f)
        canvas.drawRoundRect(noteRect, 6f, 6f, fill)
        canvas.drawRoundRect(noteRect, 6f, 6f, stroke)
        canvas.drawText(
            "* নোট: যে রো-তে ক্রয়মূল্য খালি আছে (অটো*), সেখানে ইমপোর্টের সময় ক্যাটাগরি ডিসকাউন্ট অনুযায়ী স্বয়ংক্রিয়ভাবে ক্রয়মূল্য হিসাব করা যাবে।",
            pad + 10f,
            y + 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy; textSize = 8.4f; typeface = bnBold }
        )
        canvas.drawText(
            "এই টেমপ্লেট PDF-টি সরাসরি অ্যাপে আপলোড করেও প্রিভিউ ও বাল্ক ইমপোর্ট টেস্ট করতে পারবেন। এছাড়া Excel/Google Sheets থেকে .xlsx, .csv বা .pdf আপলোড করুন।",
            pad + 10f,
            y + 34f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateMuted; textSize = 8.0f; typeface = bnFont }
        )

        y = noteRect.bottom + 24f

        // Default Discount Quick Summary Cards
        val cardGap = 10f
        val cardW = (innerW - cardGap * 2f) / 3f
        val cards = listOf(
            Triple("মোবাইল এক্সেসরিজ", "১৪%", "ক্যাবল, চার্জার, গ্লাস, কভার"),
            Triple("ইলেকট্রিক্যাল", "১৭%", "বাল্ব, সুইচ, সকেট, মাল্টিপ্লাগ"),
            Triple("তার ও কেবল", "১০%", "BRB, Paradise ও অন্যান্য তার")
        )
        cards.forEachIndexed { i, (title, pct, hint) ->
            val cx = pad + i * (cardW + cardGap)
            val rect = RectF(cx, y, cx + cardW, y + 58f)
            fill.color = Color.parseColor("#F0F9FF")
            canvas.drawRoundRect(rect, 8f, 8f, fill)
            stroke.color = Color.parseColor("#BAE6FD")
            canvas.drawRoundRect(rect, 8f, 8f, stroke)
            canvas.drawText(title, cx + 10f, y + 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy; textSize = 9.0f; typeface = bnBold })
            canvas.drawText("ডিফল্ট ডিসকাউন্ট: $pct", cx + 10f, y + 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cyan; textSize = 9.5f; typeface = bnBold })
            canvas.drawText(hint, cx + 10f, y + 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateMuted; textSize = 7.4f; typeface = bnFont })
        }
        stroke.color = borderGray

        // Footer
        val footerY = pageHeight - 36f
        canvas.drawLine(pad, footerY - 12f, pageWidth - pad, footerY - 12f, Paint().apply { color = gold; strokeWidth = 1.2f })
        canvas.drawText(
            "$SHOP_NAME_BN  •  ফোন: $SHOP_PHONE  •  $SHOP_ADDRESS",
            pageWidth / 2f,
            footerY + 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navy
                textSize = 8.5f
                typeface = bnBold
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(
            "Smart Shopping • Better Life  |  অফলাইন ও ফায়ারবেস অটো-সিঙ্ক ইনভেন্টরি টেমপ্লেট",
            pageWidth / 2f,
            footerY + 15f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = slateMuted
                textSize = 7.6f
                typeface = bnFont
                textAlign = Paint.Align.CENTER
            }
        )

        doc.finishPage(page)

        val baos = ByteArrayOutputStream()
        doc.writeTo(baos)
        doc.close()

        // Append harmless ISO-32000 PDF comment holding exact UTF-8 CSV for lossless round-trip preview
        val b64 = Base64.encodeToString(buildRawCsv().toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        val comment = "\n$MARKER_PREFIX$b64$MARKER_SUFFIX\n".toByteArray(StandardCharsets.ISO_8859_1)
        return baos.toByteArray() + comment
    }

    fun writeTempSharePdf(context: Context): Result<android.net.Uri> = runCatching {
        val dir = File(context.cacheDir, "memos").apply { mkdirs() }
        val file = File(dir, SAMPLE_PDF_FILE_NAME)
        val bytes = generateSamplePdfBytes(context)
        FileOutputStream(file).use { it.write(bytes) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}

object BulkPdfParser {
    private val ignorePrefixes = listOf(
        "•", "নোট:", "* নোট", "নিয়মাবলী", "ফাইল প্রস্তুতের", "উদাহরণ টেবিল",
        "স্মার্ট", "smart shopping", "page ", "পৃষ্ঠা", "গলাচিপা টেলিকম", "galachipa telecom",
        "ডিফল্ট ডিসকাউন্ট", "পণ্য বাল্ক ইমপোর্ট"
    )

    fun extractRows(context: Context, bytes: ByteArray): List<List<String>> {
        // 1. Exact lossless check for our own generated sample PDF template
        SampleImportTemplateGenerator.extractEmbeddedTemplateCsv(bytes)?.let { embeddedCsv ->
            val rows = embeddedCsv.lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { BulkSheetParser.splitDelimitedLine(it) }
            if (rows.isNotEmpty()) return rows
        }

        // 2. Real PDF text extraction via PDFBox-Android (like pdfjs-dist on web)
        PDFBoxResourceLoader.init(context.applicationContext)
        val extractedText = PDDocument.load(ByteArrayInputStream(bytes)).use { document ->
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
            }
            stripper.getText(document)
        }

        val lines = extractedText.lines()
            .map { it.replace('\u00A0', ' ').trim() }
            .filter { it.length >= 2 }
            .filterNot { line ->
                val low = line.lowercase()
                ignorePrefixes.any { low.startsWith(it.lowercase()) }
            }

        val rows = mutableListOf<List<String>>()
        for (line in lines) {
            val cols = tokenizeTableLine(line)
            if (cols.size >= 2) {
                rows += cols
            }
        }
        return rows
    }

    private fun tokenizeTableLine(line: String): List<String> {
        // Pipe-delimited table
        if (line.count { it == '|' } >= 2) {
            return line.split('|').map { it.trim() }.filterIndexed { idx, s ->
                s.isNotEmpty() || (idx > 0 && idx < line.count { it == '|' })
            }
        }
        // Tab-delimited table
        if (line.count { it == '\t' } >= 2) {
            return line.split('\t').map { it.trim() }
        }
        // Comma-delimited (CSV pasted inside PDF)
        if (line.count { it == ',' } >= 2) {
            return BulkSheetParser.splitDelimitedLine(line, ',')
        }
        // Semicolon-delimited
        if (line.count { it == ';' } >= 2) {
            return BulkSheetParser.splitDelimitedLine(line, ';')
        }
        // Multi-space aligned PDF table columns
        val multiSpace = line.split(Regex("\\s{2,}")).map { it.trim() }.filter { it.isNotEmpty() }
        if (multiSpace.size >= 3) {
            return multiSpace
        }
        // Fallback: single-space row ending with trailing numeric columns (e.g. "Name Cat Unit 100 120 1000")
        val tokens = line.split(Regex("\\s+")).filter { it.isNotBlank() }
        val unitIdx = tokens.indexOfFirst {
            it in listOf("পিস", "ডজন", "গজ") ||
                it.lowercase() in listOf("pcs", "piece", "dz", "dozen", "yd", "yard")
        }
        if (unitIdx >= 1) {
            val namePart = tokens.subList(0, unitIdx).joinToString(" ")
            val unitPart = tokens[unitIdx]
            val trailing = tokens.subList(unitIdx + 1, tokens.size)
            val cols = mutableListOf(namePart, "", "", unitPart)
            cols.addAll(trailing)
            return cols
        }
        return if (multiSpace.size >= 2) multiSpace else emptyList()
    }
}
