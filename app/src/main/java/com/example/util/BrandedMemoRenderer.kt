package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withTranslation
import com.example.R
import com.example.data.Memo
import com.example.data.PaymentChannel
import com.example.data.PrintSize
import com.example.data.SHOP_NAME_BN
import com.example.data.SHOP_NAME_EN
import com.example.data.SHOP_TAGLINE
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Renders the official "গলাচিপা টেলিকম অ্যান্ড মার্ট" branded Memo template
 * (Royal Blue, Crisp White & Golden Yellow curved wave banner, vector "G" bag logo,
 * dynamic Sl | Description | Quantity | Rate | Amount table, Taka In Words,
 * Paid/Previous Due/Current Due/Grand Total Due summary, Signatures, and Footer).
 *
 * Works 100% offline using bundled fonts and pure vector Canvas drawing at 2x/3x resolution.
 */
object BrandedMemoRenderer {

    private val ROYAL_DARK = "#042266".toColorInt()
    private val ROYAL_BLUE = "#083B9A".toColorInt()
    private val SKY_BLUE = "#0284C7".toColorInt()
    private val SKY_LIGHT = "#60C6FF".toColorInt()
    private val GOLD_BRIGHT = "#FFD400".toColorInt()
    private val GOLD_DEEP = "#F5B800".toColorInt()
    private val BORDER_BLUE = "#1648A8".toColorInt()
    private val ROW_ALT = "#F1F6FF".toColorInt()
    private val SOFT_GLOW = "#EBF4FF".toColorInt()
    private val GREEN_TEXT = "#047857".toColorInt()
    private val GREEN_BG = "#E8FBF3".toColorInt()
    private val CRIMSON_TEXT = "#BE123C".toColorInt()
    private val CRIMSON_BG = "#FFF0F3".toColorInt()
    private val AMBER_TEXT = "#92400E".toColorInt()
    private val AMBER_BG = "#FFF8E1".toColorInt()

    private const val DISPLAY_ADDRESS = "গলাচিপা কলেজপাড়া, গলাচিপা, পটুয়াখালী"
    private const val DISPLAY_PHONE = "01791-699610"
    private const val DISPLAY_CATS = "Mobile • Electrical • Stationery & More"

    @Volatile private var cachedBnRegular: Typeface? = null
    @Volatile private var cachedBnBold: Typeface? = null
    @Volatile private var cachedEnBold: Typeface? = null
    @Volatile private var cachedEnItalicBold: Typeface? = null

    fun warmUp(context: Context) {
        val appCtx = context.applicationContext
        if (cachedBnRegular == null) cachedBnRegular = loadBundledTypeface(appCtx, R.font.hind_siliguri, bold = false)
        if (cachedBnBold == null) cachedBnBold = loadBundledTypeface(appCtx, R.font.hind_siliguri, bold = true)
        if (cachedEnBold == null) cachedEnBold = loadBundledTypeface(appCtx, R.font.space_grotesk, bold = true)
        if (cachedEnItalicBold == null) cachedEnItalicBold = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
    }

    private fun loadBundledTypeface(context: Context, resId: Int, bold: Boolean = false, italic: Boolean = false): Typeface {
        val base = runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: Typeface.DEFAULT
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return Typeface.create(base, style)
    }

    /**
     * Renders the branded memo Bitmap.
     * Uses high resolution (`highRes = true` -> 1240px wide, crisp 2x/3x scale) for PNG export.
     */
    fun render(context: Context, memo: Memo, printSize: PrintSize = PrintSize.A4, highRes: Boolean = false): Bitmap {
        val width = when {
            highRes -> 1240
            printSize == PrintSize.A4 -> 920
            printSize == PrintSize.THERMAL_80 -> 760
            else -> 640
        }
        val s = width / 620f // Logical design width = 620 units -> exact 2x at 1240px!
        val pad = 18f * s
        val innerW = width - pad * 2

        warmUp(context)
        val bnRegular = cachedBnRegular ?: loadBundledTypeface(context, R.font.hind_siliguri, bold = false)
        val bnBold = cachedBnBold ?: loadBundledTypeface(context, R.font.hind_siliguri, bold = true)
        val enBold = cachedEnBold ?: loadBundledTypeface(context, R.font.space_grotesk, bold = true)
        val enItalicBold = cachedEnItalicBold ?: Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)

        val items = memo.parsedItems()

        // Column widths matching reference: Sl | Description | Quantity | Rate | Amount
        val colSlX = pad
        val colDescX = pad + innerW * 0.082f
        val colQtyX = pad + innerW * 0.56f
        val colRateX = pad + innerW * 0.705f
        val colAmtX = pad + innerW * 0.835f
        val colRightX = width - pad

        // Pre-measure every row height so Bengali/English long names wrap cleanly with ZERO clipping
        val descPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 13.5f * s
            typeface = bnRegular
        }
        val descMaxW = (colQtyX - colDescX - 14f * s).roundToInt().coerceAtLeast(80)
        val rowLayouts = items.map { item ->
            val label = item.name.ifBlank { "-" }
            StaticLayout.Builder.obtain(label, 0, label.length, descPaint, descMaxW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setLineSpacing(2f * s, 1.0f)
                .build()
        }
        val baseRowH = 29f * s
        val rowHeights = rowLayouts.map { layout ->
            max(baseRowH, layout.height + 12f * s)
        }
        val emptyTableHeight = if (items.isEmpty()) baseRowH * 2 else 0f
        val tableRowsTotalH = rowHeights.sum() + emptyTableHeight

        // Measure "Taka (In Word)" text block
        val inWordsEn = NumberToWords.toTakaInWordsEnglish(memo.totalAmount)
        val inWordsBn = NumberToWords.toTakaInWordsBengali(memo.totalAmount)
        val inWordsText = "Taka (In Word): $inWordsEn ($inWordsBn)"
        val inWordsPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 11.4f * s
            typeface = bnBold
        }
        val inWordsW = (colRateX - pad - 16f * s).roundToInt().coerceAtLeast(100)
        val inWordsLayout = StaticLayout.Builder.obtain(inWordsText, 0, inWordsText.length, inWordsPaint, inWordsW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(1.5f * s, 1.0f)
            .build()
        val totalBarH = max(34f * s, inWordsLayout.height + 14f * s)

        // Determine summary rows (hide extra due rows if there is no due)
        data class SummaryItem(val label: String, val value: String, val textColor: Int, val bgColor: Int, val bold: Boolean = true)
        val hasPrevDue = memo.previousDueAmount > 0.0
        val currentMemoOwnDue = if (memo.previousDueIncluded) {
            (memo.totalAmount - memo.paidAmount).coerceAtLeast(0.0)
        } else {
            memo.dueAmount.coerceAtLeast(0.0)
        }
        val grandTotalDue = if (memo.previousDueIncluded) {
            memo.dueAmount.coerceAtLeast(0.0)
        } else {
            (memo.previousDueAmount + memo.dueAmount).coerceAtLeast(0.0)
        }
        val hasAnyDue = hasPrevDue || memo.dueAmount > 0.0

        val extraSummaryRows = buildList {
            if (memo.discount > 0.0) {
                add(SummaryItem("Discount (ডিসকাউন্ট):", "- ${Formatters.taka(memo.discount)}", AMBER_TEXT, AMBER_BG, bold = false))
            }
            if (memo.paidAmount > 0.0) {
                val chLabel = PaymentChannel.fromKey(memo.paymentChannel).labelBn
                add(SummaryItem("Paid / জমা ($chLabel):", Formatters.taka(memo.paidAmount), GREEN_TEXT, GREEN_BG))
            }
            if (hasAnyDue) {
                if (hasPrevDue) {
                    add(SummaryItem("Previous Due (আগের বকেয়া):", Formatters.taka(memo.previousDueAmount), CRIMSON_TEXT, Color.WHITE))
                }
                if (currentMemoOwnDue > 0.0) {
                    add(SummaryItem("Current Memo Due (এই মেমোর বকেয়া):", Formatters.taka(currentMemoOwnDue), CRIMSON_TEXT, CRIMSON_BG))
                }
                if (grandTotalDue > 0.0 && (hasPrevDue || currentMemoOwnDue > 0.0)) {
                    add(SummaryItem("Grand Total Due (মোট বকেয়া):", Formatters.taka(grandTotalDue), Color.WHITE, ROYAL_BLUE))
                }
            }
        }
        val summaryRowH = 26f * s
        val dueDateNoteH = if (memo.dueAmount > 0.0 && !memo.dueDateStr.isNullOrBlank()) 22f * s else 0f
        val notesH = if (!memo.notes.isNullOrBlank()) 22f * s else 0f

        // Fixed template band heights
        val topBannerH = 190f * s
        val metaSectionH = 114f * s // 4 rows + spacing
        val tableHeaderH = 33f * s
        val signatureH = 82f * s
        val footerH = 86f * s

        val totalHeight = ceil(
            topBannerH + metaSectionH + tableHeaderH + tableRowsTotalH + totalBarH +
                extraSummaryRows.size * summaryRowH + dueDateNoteH + notesH +
                signatureH + footerH + 14f * s
        ).toInt().coerceAtLeast((620 * s).roundToInt())

        val bitmap = createBitmap(width, totalHeight)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        // Subtle soft center watermark glow matching the reference PNG
        val bgGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, topBannerH, width.toFloat(), totalHeight - footerH,
                intArrayOf(Color.WHITE, SOFT_GLOW, Color.WHITE, SOFT_GLOW),
                floatArrayOf(0f, 0.35f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, topBannerH, width.toFloat(), totalHeight.toFloat(), bgGlowPaint)

        // 1. TOP ROYAL BLUE + SKY + GOLDEN WAVE BANNER
        drawTopWaveBanner(canvas, width.toFloat(), s)

        // 2. VECTOR "G" SHOPPING BAG LOGO (left side of banner)
        drawBrandBagLogo(canvas, pad + 6f * s, 26f * s, 108f * s, 96f * s, s)

        // 3. TITLE BLOCK (right of logo)
        val titleAreaLeft = pad + 126f * s
        val titleAreaRight = width - pad - 12f * s
        val titleAreaCenter = (titleAreaLeft + titleAreaRight) / 2f

        val shopBnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 31.5f * s
            typeface = bnBold
            textAlign = Paint.Align.CENTER
        }
        // Fit Bangla title safely inside available width
        val titleMaxW = titleAreaRight - titleAreaLeft
        while (shopBnPaint.measureText(SHOP_NAME_BN) > titleMaxW && shopBnPaint.textSize > 18f * s) {
            shopBnPaint.textSize -= 0.8f * s
        }
        canvas.drawText(SHOP_NAME_BN, titleAreaCenter, 58f * s, shopBnPaint)

        // Rounded Royal Blue pill for English brand name
        val pillRect = RectF(titleAreaLeft + 4f * s, 66f * s, titleAreaRight - 4f * s, 98f * s)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ROYAL_DARK }
        canvas.drawRoundRect(pillRect, 16f * s, 16f * s, pillPaint)
        val shopEnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GOLD_BRIGHT
            textSize = 18.5f * s
            typeface = enBold
            textAlign = Paint.Align.CENTER
        }
        while (shopEnPaint.measureText(SHOP_NAME_EN) > pillRect.width() - 18f * s && shopEnPaint.textSize > 12f * s) {
            shopEnPaint.textSize -= 0.5f * s
        }
        canvas.drawText(SHOP_NAME_EN, pillRect.centerX(), pillRect.centerY() + shopEnPaint.textSize * 0.35f, shopEnPaint)

        // Tagline flanked by thin royal blue lines
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 16.5f * s
            typeface = enItalicBold
            textAlign = Paint.Align.CENTER
        }
        val tagY = 122f * s
        val tagW = tagPaint.measureText(SHOP_TAGLINE)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ROYAL_BLUE; strokeWidth = 2.0f * s }
        canvas.drawLine(titleAreaLeft + 2f * s, tagY - 5f * s, titleAreaCenter - tagW / 2f - 10f * s, tagY - 5f * s, linePaint)
        canvas.drawLine(titleAreaCenter + tagW / 2f + 10f * s, tagY - 5f * s, titleAreaRight - 2f * s, tagY - 5f * s, linePaint)
        canvas.drawText(SHOP_TAGLINE, titleAreaCenter, tagY, tagPaint)

        // 4. CONTACT STRIP (Address | Phone | Categories)
        val stripY = 136f * s
        val div1X = pad + innerW * 0.37f
        val div2X = pad + innerW * 0.65f
        val vDivPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ROYAL_DARK; strokeWidth = 2f * s }
        canvas.drawLine(div1X, stripY - 2f * s, div1X, stripY + 34f * s, vDivPaint)
        canvas.drawLine(div2X, stripY - 2f * s, div2X, stripY + 34f * s, vDivPaint)

        // Pin + address (2 crisp lines matching reference image)
        drawLocationPin(canvas, pad + 14f * s, stripY + 15f * s, 11f * s, ROYAL_DARK)
        val addrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 12.2f * s
            typeface = bnBold
        }
        canvas.drawText("গলাচিপা কলেজপাড়া,", pad + 31f * s, stripY + 11f * s, addrPaint)
        canvas.drawText("গলাচিপা, পটুয়াখালী", pad + 31f * s, stripY + 28f * s, addrPaint)

        // Phone icon + number
        drawPhoneIcon(canvas, div1X + 18f * s, stripY + 16f * s, 10.5f * s, ROYAL_DARK)
        val phonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 15.5f * s
            typeface = enBold
        }
        canvas.drawText(DISPLAY_PHONE, div1X + 34f * s, stripY + 21f * s, phonePaint)

        // Cart icon + categories
        drawCartIcon(canvas, div2X + 10f * s, stripY + 4f * s, 26f * s, ROYAL_DARK)
        val catPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 10.8f * s
            typeface = enBold
        }
        canvas.drawText("Mobile • Electrical •", div2X + 42f * s, stripY + 12f * s, catPaint)
        canvas.drawText("Stationery & More", div2X + 42f * s, stripY + 27f * s, catPaint)

        // 5. "MEMO" CENTER BADGE OVER HORIZONTAL LINE
        val memoLineY = 186f * s
        val memoLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ROYAL_DARK; strokeWidth = 2.6f * s }
        canvas.drawLine(pad, memoLineY, width - pad, memoLineY, memoLinePaint)

        val memoBadgeW = 148f * s
        val memoBadgeH = 34f * s
        val memoBadgeRect = RectF(
            width / 2f - memoBadgeW / 2f,
            memoLineY - memoBadgeH / 2f,
            width / 2f + memoBadgeW / 2f,
            memoLineY + memoBadgeH / 2f
        )
        canvas.drawRoundRect(
            RectF(memoBadgeRect.left - 3f * s, memoBadgeRect.top - 3f * s, memoBadgeRect.right + 3f * s, memoBadgeRect.bottom + 3f * s),
            20f * s, 20f * s,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        canvas.drawRoundRect(memoBadgeRect, 17f * s, 17f * s, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ROYAL_DARK })
        val memoBadgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 21f * s
            typeface = enBold
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText("MEMO", memoBadgeRect.centerX(), memoBadgeRect.centerY() + 7.5f * s, memoBadgeText)

        // 6. DYNAMIC HEADER FIELDS (Memo No | Date, Name, Address, Mobile)
        var y = memoLineY + 22f * s
        val fieldH = 23f * s
        val fieldGap = 4f * s
        val labelW = 92f * s
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = BORDER_BLUE
            strokeWidth = 1.6f * s
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val fieldLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13f * s
            typeface = enBold
        }
        val fieldValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 13f * s
            typeface = bnBold
        }

        fun drawFieldBox(left: Float, top: Float, right: Float, label: String, value: String, extraBadge: Pair<String, Boolean>? = null) {
            val outer = RectF(left, top, right, top + fieldH)
            fillPaint.color = Color.WHITE
            canvas.drawRect(outer, fillPaint)
            fillPaint.color = ROYAL_DARK
            canvas.drawRect(RectF(left, top, left + labelW, top + fieldH), fillPaint)
            canvas.drawRect(outer, borderPaint)
            canvas.drawText(label, left + 8f * s, top + fieldH * 0.69f, fieldLabelPaint)

            val valueLeft = left + labelW + 8f * s
            var maxValRight = right - 8f * s
            if (extraBadge != null) {
                val (badgeTxt, isDelivered) = extraBadge
                val bPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDelivered) GREEN_TEXT else AMBER_TEXT
                    textSize = 9.5f * s
                    typeface = bnBold
                }
                val bw = bPaint.measureText(badgeTxt) + 12f * s
                val bRect = RectF(right - bw - 5f * s, top + 3.5f * s, right - 5f * s, top + fieldH - 3.5f * s)
                fillPaint.color = if (isDelivered) GREEN_BG else AMBER_BG
                canvas.drawRoundRect(bRect, 6f * s, 6f * s, fillPaint)
                canvas.drawText(badgeTxt, bRect.left + 6f * s, bRect.centerY() + 3.2f * s, bPaint)
                maxValRight = bRect.left - 6f * s
            }
            val clipped = ellipsizeText(value, fieldValuePaint, (maxValRight - valueLeft).coerceAtLeast(30f))
            canvas.drawText(clipped, valueLeft, top + fieldH * 0.69f, fieldValuePaint)
        }

        // Row 1: Memo No (63%) + Date (37%)
        val dateBoxLeft = pad + innerW * 0.635f
        val statusBadge = (if (memo.delivered) "ডেলিভারি" else "আনডেলিভারি") to memo.delivered
        drawFieldBox(pad, y, dateBoxLeft - 2f * s, "Memo No", memo.memoNumber, extraBadge = statusBadge)
        val dateLabelW = 62f * s
        val dateOuter = RectF(dateBoxLeft, y, width - pad, y + fieldH)
        fillPaint.color = Color.WHITE
        canvas.drawRect(dateOuter, fillPaint)
        fillPaint.color = ROYAL_DARK
        canvas.drawRect(RectF(dateBoxLeft, y, dateBoxLeft + dateLabelW, y + fieldH), fillPaint)
        canvas.drawRect(dateOuter, borderPaint)
        canvas.drawText("Date", dateBoxLeft + 10f * s, y + fieldH * 0.69f, fieldLabelPaint)
        canvas.drawText(Formatters.displayDate(memo.dateStr), dateBoxLeft + dateLabelW + 8f * s, y + fieldH * 0.69f, fieldValuePaint)
        y += fieldH + fieldGap

        // Row 2: Name
        drawFieldBox(pad, y, width - pad, "Name", memo.customerName.ifBlank { "-" })
        y += fieldH + fieldGap

        // Row 3: Address (+ route if present)
        val fullAddress = listOf(memo.customerAddress.trim(), memo.customerRoute.trim())
            .filter { it.isNotBlank() }
            .joinToString(" • ")
            .ifBlank { "-" }
        drawFieldBox(pad, y, width - pad, "Address", fullAddress)
        y += fieldH + fieldGap

        // Row 4: Mobile
        drawFieldBox(pad, y, width - pad, "Mobile", memo.customerPhone.ifBlank { "-" })
        y += fieldH + 10f * s

        // 7. DYNAMIC PRODUCT TABLE (Sl | Description | Quantity | Rate | Amount)
        val thRect = RectF(pad, y, width - pad, y + tableHeaderH)
        fillPaint.color = ROYAL_DARK
        canvas.drawRect(thRect, fillPaint)
        canvas.drawRect(thRect, borderPaint)

        val whiteSepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 1.6f * s }
        val thTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.8f * s
            typeface = enBold
            textAlign = Paint.Align.CENTER
        }
        val thY = y + tableHeaderH * 0.66f
        canvas.drawText("Sl", (colSlX + colDescX) / 2f, thY, thTextPaint)
        canvas.drawText("Description", (colDescX + colQtyX) / 2f, thY, thTextPaint)
        canvas.drawText("Quantity", (colQtyX + colRateX) / 2f, thY, thTextPaint)
        canvas.drawText("Rate", (colRateX + colAmtX) / 2f, thY, thTextPaint)
        canvas.drawText("Amount", (colAmtX + colRightX) / 2f, thY, thTextPaint)

        listOf(colDescX, colQtyX, colRateX, colAmtX).forEach { vx ->
            canvas.drawLine(vx, thRect.top, vx, thRect.bottom, whiteSepPaint)
        }
        y = thRect.bottom

        val numCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 13f * s
            typeface = bnBold
            textAlign = Paint.Align.CENTER
        }
        val numRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 13f * s
            typeface = enBold
            textAlign = Paint.Align.RIGHT
        }
        val qtyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 12f * s
            typeface = bnBold
            textAlign = Paint.Align.CENTER
        }

        if (items.isEmpty()) {
            val emptyRect = RectF(pad, y, width - pad, y + emptyTableHeight)
            fillPaint.color = Color.WHITE
            canvas.drawRect(emptyRect, fillPaint)
            canvas.drawRect(emptyRect, borderPaint)
            canvas.drawText(
                "কোনো পণ্য যুক্ত করা হয়নি",
                emptyRect.centerX(),
                emptyRect.centerY() + 5f * s,
                Paint(numCenterPaint).apply { color = SKY_BLUE }
            )
            y = emptyRect.bottom
        } else {
            items.forEachIndexed { idx, item ->
                val rh = rowHeights[idx]
                val rRect = RectF(pad, y, width - pad, y + rh)
                fillPaint.color = if (idx % 2 == 1) ROW_ALT else Color.WHITE
                canvas.drawRect(rRect, fillPaint)
                canvas.drawRect(rRect, borderPaint)
                listOf(colDescX, colQtyX, colRateX, colAmtX).forEach { vx ->
                    canvas.drawLine(vx, rRect.top, vx, rRect.bottom, borderPaint)
                }

                val midY = rRect.centerY() + 4.5f * s
                val slStr = "%02d".format(idx + 1)
                canvas.drawText(slStr, (colSlX + colDescX) / 2f, midY, numCenterPaint)

                // Wrapped Description drawn via StaticLayout vertically centered
                val layout = rowLayouts[idx]
                canvas.withTranslation(colDescX + 7f * s, rRect.centerY() - layout.height / 2f) {
                    layout.draw(this)
                }

                val qtyText = "${Formatters.qty(item.qty)} ${item.unit}"
                canvas.drawText(qtyText, (colQtyX + colRateX) / 2f, midY, qtyPaint)
                canvas.drawText(Formatters.qty(item.price), colAmtX - 7f * s, midY, numRightPaint)
                canvas.drawText(Formatters.qty(item.lineTotal), colRightX - 7f * s, midY, numRightPaint)
                y = rRect.bottom
            }
        }

        // 8. "Taka (In Word):" + "Total:" BAR
        val totalRect = RectF(pad, y, width - pad, y + totalBarH)
        fillPaint.color = Color.WHITE
        canvas.drawRect(totalRect, fillPaint)
        fillPaint.color = ROYAL_DARK
        canvas.drawRect(RectF(colRateX, totalRect.top, colAmtX, totalRect.bottom), fillPaint)
        canvas.drawRect(totalRect, borderPaint)
        canvas.drawLine(colAmtX, totalRect.top, colAmtX, totalRect.bottom, borderPaint)

        canvas.withTranslation(pad + 8f * s, totalRect.centerY() - inWordsLayout.height / 2f) {
            inWordsLayout.draw(this)
        }

        canvas.drawText(
            "Total:",
            (colRateX + colAmtX) / 2f,
            totalRect.centerY() + 5f * s,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 14.5f * s
                typeface = enBold
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(
            Formatters.taka(memo.totalAmount),
            colRightX - 7f * s,
            totalRect.centerY() + 5.5f * s,
            Paint(numRightPaint).apply { textSize = 14.5f * s; typeface = enBold }
        )
        y = totalRect.bottom

        // 9. CONDITIONAL SUMMARY ROWS (Discount, Paid, Previous Due, Current Memo Due, Grand Total Due)
        extraSummaryRows.forEach { row ->
            val srRect = RectF(pad, y, width - pad, y + summaryRowH)
            fillPaint.color = row.bgColor
            canvas.drawRect(srRect, fillPaint)
            canvas.drawRect(srRect, borderPaint)
            canvas.drawLine(colAmtX, srRect.top, colAmtX, srRect.bottom, borderPaint)

            val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = row.textColor
                textSize = 12.2f * s
                typeface = if (row.bold) bnBold else bnRegular
                textAlign = Paint.Align.RIGHT
            }
            val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = row.textColor
                textSize = 13f * s
                typeface = enBold
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(row.label, colAmtX - 10f * s, srRect.centerY() + 4.5f * s, lp)
            canvas.drawText(row.value, colRightX - 7f * s, srRect.centerY() + 4.5f * s, vp)
            y = srRect.bottom
        }

        if (memo.dueAmount > 0.0 && !memo.dueDateStr.isNullOrBlank()) {
            y += 16f * s
            canvas.drawText(
                "বাকি পরিশোধের তারিখ: ${Formatters.displayDate(memo.dueDateStr)}",
                width - pad - 4f * s,
                y,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = CRIMSON_TEXT
                    textSize = 11.2f * s
                    typeface = bnBold
                    textAlign = Paint.Align.RIGHT
                }
            )
            y += 6f * s
        }

        if (!memo.notes.isNullOrBlank()) {
            y += 16f * s
            canvas.drawText(
                "নোট: ${memo.notes}",
                pad + 4f * s,
                y,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ROYAL_DARK
                    textSize = 11.2f * s
                    typeface = bnRegular
                }
            )
            y += 6f * s
        }

        // 10. SIGNATURE LINES
        val sigLineY = y + 40f * s
        val sigStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ROYAL_DARK; strokeWidth = 1.8f * s }
        val sigTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 12.2f * s
            typeface = bnBold
            textAlign = Paint.Align.CENTER
        }
        val sigW = innerW * 0.27f
        val leftSigX = pad + innerW * 0.16f
        val midSigX = width / 2f
        val rightSigX = width - pad - innerW * 0.16f

        listOf(leftSigX, midSigX, rightSigX).forEach { cx ->
            canvas.drawLine(cx - sigW / 2f, sigLineY, cx + sigW / 2f, sigLineY, sigStroke)
        }
        canvas.drawText("Customer Signature", leftSigX, sigLineY + 17f * s, sigTextPaint)
        canvas.drawText("Issued by", midSigX, sigLineY + 17f * s, sigTextPaint)
        canvas.drawText("(Store Owner)", midSigX, sigLineY + 32f * s, sigTextPaint)
        canvas.drawText("For- গলাচিপা টেলিকম", rightSigX, sigLineY + 17f * s, sigTextPaint)
        canvas.drawText("অ্যান্ড মার্ট", rightSigX, sigLineY + 32f * s, sigTextPaint)

        // 11. BOTTOM WAVE FOOTER (Royal Blue + Golden Yellow)
        drawBottomWaveFooter(canvas, width.toFloat(), totalHeight.toFloat(), footerH, s, enBold, enItalicBold)

        return bitmap
    }

    private fun drawTopWaveBanner(canvas: Canvas, w: Float, s: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Left sky blue sweeping curve
        paint.shader = LinearGradient(
            0f, 0f, w * 0.36f, 110f * s,
            intArrayOf(ROYAL_BLUE, SKY_BLUE, SKY_LIGHT),
            null, Shader.TileMode.CLAMP
        )
        val leftBlue = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.27f, 0f)
            quadTo(w * 0.10f, 18f * s, 0f, 92f * s)
            close()
        }
        canvas.drawPath(leftBlue, paint)

        // Left golden accent ribbon
        paint.shader = LinearGradient(0f, 0f, w * 0.26f, 80f * s, GOLD_DEEP, GOLD_BRIGHT, Shader.TileMode.CLAMP)
        val leftGold = Path().apply {
            moveTo(0f, 68f * s)
            quadTo(w * 0.08f, 14f * s, w * 0.25f, 0f)
            lineTo(w * 0.21f, 0f)
            quadTo(w * 0.06f, 10f * s, 0f, 52f * s)
            close()
        }
        canvas.drawPath(leftGold, paint)

        // Right sweeping Royal/Sky Blue wave
        paint.shader = LinearGradient(
            w * 0.72f, 0f, w, 120f * s,
            intArrayOf(SKY_LIGHT, SKY_BLUE, ROYAL_BLUE),
            null, Shader.TileMode.CLAMP
        )
        val rightBlue = Path().apply {
            moveTo(w * 0.74f, 0f)
            lineTo(w, 0f)
            lineTo(w, 122f * s)
            cubicTo(w * 0.90f, 70f * s, w * 0.85f, 20f * s, w * 0.74f, 0f)
            close()
        }
        canvas.drawPath(rightBlue, paint)

        // Right bottom golden ribbon swoosh
        paint.shader = LinearGradient(w * 0.84f, 50f * s, w, 128f * s, GOLD_BRIGHT, GOLD_DEEP, Shader.TileMode.CLAMP)
        val rightGold = Path().apply {
            moveTo(w, 106f * s)
            quadTo(w * 0.91f, 88f * s, w * 0.84f, 60f * s)
            quadTo(w * 0.91f, 100f * s, w, 124f * s)
            close()
        }
        canvas.drawPath(rightGold, paint)
        paint.shader = null
    }

    private fun drawBrandBagLogo(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, s: Float) {
        val cx = x + w * 0.5f
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ROYAL_BLUE }
        val darkBluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ROYAL_DARK }
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GOLD_BRIGHT
            style = Paint.Style.STROKE
            strokeWidth = 7.5f * s
            strokeCap = Paint.Cap.ROUND
        }

        // Handle arch
        val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SKY_BLUE
            style = Paint.Style.STROKE
            strokeWidth = 6.5f * s
        }
        canvas.drawArc(RectF(cx - 24f * s, y + 2f * s, cx + 18f * s, y + 40f * s), 180f, 180f, false, handlePaint)

        // Secondary tilted card bag behind
        val backPath = Path().apply {
            moveTo(cx + 8f * s, y + 22f * s)
            lineTo(cx + 38f * s, y + 28f * s)
            lineTo(cx + 28f * s, y + 86f * s)
            lineTo(cx + 2f * s, y + 82f * s)
            close()
        }
        canvas.drawPath(backPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#CBD5E1".toColorInt() })

        // Main blue shopping bag trapezoid
        val bagPath = Path().apply {
            moveTo(x + 18f * s, y + 28f * s)
            lineTo(x + 76f * s, y + 22f * s)
            lineTo(x + 70f * s, y + 88f * s)
            lineTo(x + 14f * s, y + 88f * s)
            close()
        }
        canvas.drawPath(bagPath, bluePaint)
        // Subtle crisp white inner cutout for bag
        val innerBag = Path().apply {
            moveTo(x + 23f * s, y + 32f * s)
            lineTo(x + 71f * s, y + 27f * s)
            lineTo(x + 65f * s, y + 83f * s)
            lineTo(x + 19f * s, y + 83f * s)
            close()
        }
        canvas.drawPath(innerBag, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        // Bold "G" centered inside bag
        val gPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 52f * s
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("G", x + 44f * s, y + 73f * s, gPaint)

        // Golden swoosh wrapping around bag matching reference logo
        canvas.drawArc(
            RectF(x - 4f * s, y + 26f * s, x + w - 4f * s, y + h - 4f * s),
            125f, 120f, false,
            goldPaint
        )
        // Accent golden dot tip
        canvas.drawCircle(x + 72f * s, y + 22f * s, 3f * s, darkBluePaint)
    }

    private fun drawBottomWaveFooter(
        canvas: Canvas,
        w: Float,
        h: Float,
        footerH: Float,
        s: Float,
        enBold: Typeface,
        enItalicBold: Typeface
    ) {
        val topY = h - footerH
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Top yellow trim ribbon
        paint.color = GOLD_BRIGHT
        val yellowTrim = Path().apply {
            moveTo(0f, topY + 6f * s)
            quadTo(w * 0.42f, topY + 34f * s, w, topY - 4f * s)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        canvas.drawPath(yellowTrim, paint)

        // Royal blue diagonal body band
        paint.shader = LinearGradient(0f, topY, w * 0.72f, h, ROYAL_BLUE, ROYAL_DARK, Shader.TileMode.CLAMP)
        val blueBand = Path().apply {
            moveTo(0f, topY + 18f * s)
            quadTo(w * 0.42f, topY + 42f * s, w, topY + 6f * s)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        canvas.drawPath(blueBand, paint)
        paint.shader = null

        // White curve divider + right bright golden panel ("Thank You Visit Again")
        val dividerPath = Path().apply {
            moveTo(w * 0.60f, h)
            quadTo(w * 0.68f, topY + 36f * s, w, topY + 12f * s)
            lineTo(w, h)
            close()
        }
        canvas.drawPath(dividerPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        val rightGold = Path().apply {
            moveTo(w * 0.618f, h)
            quadTo(w * 0.695f, topY + 40f * s, w, topY + 18f * s)
            lineTo(w, h)
            close()
        }
        paint.shader = LinearGradient(w * 0.62f, topY + 20f * s, w, h, GOLD_BRIGHT, GOLD_DEEP, Shader.TileMode.CLAMP)
        canvas.drawPath(rightGold, paint)
        paint.shader = null

        // Left check badge + text
        val checkX = 34f * s
        val checkY = h - 29f * s
        canvas.drawCircle(checkX, checkY, 12.5f * s, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD_BRIGHT })
        val checkStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            style = Paint.Style.STROKE
            strokeWidth = 3f * s
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val ck = Path().apply {
            moveTo(checkX - 5.5f * s, checkY)
            lineTo(checkX - 1.5f * s, checkY + 4.5f * s)
            lineTo(checkX + 6f * s, checkY - 4.5f * s)
        }
        canvas.drawPath(ck, checkStroke)

        canvas.drawText(
            "Good Quality  |  Best Price  |  Trusted Service",
            checkX + 20f * s,
            checkY + 5f * s,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 13.8f * s
                typeface = enBold
            }
        )

        // Right cart icon + "Thank You Visit Again"
        drawCartIcon(canvas, w * 0.705f, h - 52f * s, 32f * s, ROYAL_DARK)
        val tyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_DARK
            textSize = 18.5f * s
            typeface = enItalicBold
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Thank You", w * 0.875f, h - 38f * s, tyPaint)
        canvas.drawText("Visit Again", w * 0.875f, h - 16f * s, tyPaint)
    }

    private fun drawLocationPin(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val pin = Path().apply {
            addCircle(cx, cy - r * 0.35f, r * 0.8f, Path.Direction.CW)
            moveTo(cx - r * 0.66f, cy - r * 0.05f)
            lineTo(cx, cy + r * 1.15f)
            lineTo(cx + r * 0.66f, cy - r * 0.05f)
            close()
        }
        canvas.drawPath(pin, p)
        canvas.drawCircle(cx, cy - r * 0.35f, r * 0.33f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE })
    }

    private fun drawPhoneIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = r * 0.42f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), 145f, 155f, false, p)
        val solid = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        canvas.drawCircle(cx - r * 0.65f, cy - r * 0.55f, r * 0.32f, solid)
        canvas.drawCircle(cx + r * 0.55f, cy + r * 0.65f, r * 0.32f, solid)
    }

    private fun drawCartIcon(canvas: Canvas, x: Float, y: Float, size: Float, color: Int) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = size * 0.1f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val body = Path().apply {
            moveTo(x, y + size * 0.12f)
            lineTo(x + size * 0.18f, y + size * 0.12f)
            lineTo(x + size * 0.32f, y + size * 0.65f)
            lineTo(x + size * 0.88f, y + size * 0.65f)
            lineTo(x + size * 0.96f, y + size * 0.25f)
            lineTo(x + size * 0.22f, y + size * 0.25f)
        }
        canvas.drawPath(body, stroke)
        // Grid lines
        stroke.strokeWidth = size * 0.055f
        canvas.drawLine(x + size * 0.28f, y + size * 0.45f, x + size * 0.91f, y + size * 0.45f, stroke)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        canvas.drawCircle(x + size * 0.38f, y + size * 0.84f, size * 0.09f, fill)
        canvas.drawCircle(x + size * 0.78f, y + size * 0.84f, size * 0.09f, fill)
    }

    private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.isNotEmpty() && paint.measureText("$trimmed..") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return if (trimmed.isEmpty()) text.take(1) else "$trimmed.."
    }

    /**
     * Generates a clean filename like `Memo_1001_Galachipa_Mart.png`.
     */
    fun fileNameFor(memo: Memo, extension: String = "png"): String {
        val safeNo = memo.memoNumber.replace(Regex("[^A-Za-z0-9_-]"), "_").trim('_').ifBlank { "memo" }
        return "Memo_${safeNo}_Galachipa_Mart.$extension"
    }

    /**
     * Saves a high-resolution (2x/3x scale) PNG directly to the device gallery/Downloads
     * using scoped MediaStore (zero storage permissions needed, 100% offline-safe).
     * Returns the saved file name and Uri.
     */
    fun saveHighResPngToDevice(context: Context, memo: Memo): Result<Pair<String, Uri>> = runCatching {
        val bitmap = render(context, memo, PrintSize.A4, highRes = true)
        val fileName = fileNameFor(memo, "png")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/GalachipaMart")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("ছবি সংরক্ষণের জায়গা পাওয়া যায়নি")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            error("PNG কম্প্রেস করা যায়নি")
                        }
                    } ?: error("ফাইল লেখা যায়নি")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    fileName to uri
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
            } else {
                // API < 29 safe fallback inside app cache + FileProvider
                val dir = File(context.cacheDir, "memos").apply { mkdirs() }
                val file = File(dir, fileName)
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                fileName to uri
            }
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    /**
     * Exports high-res PNG to app cache for instant WhatsApp / Share intent.
     */
    fun exportPngToCache(context: Context, memo: Memo, printSize: PrintSize): Result<Uri> = runCatching {
        val bitmap = render(context, memo, printSize, highRes = true)
        try {
            val dir = File(context.cacheDir, "memos").apply { mkdirs() }
            val file = File(dir, fileNameFor(memo, "png"))
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    /**
     * Exports high-res JPG to app cache for instant sharing.
     */
    fun exportJpgToCache(context: Context, memo: Memo, printSize: PrintSize): Result<Uri> = runCatching {
        val bitmap = render(context, memo, printSize, highRes = true)
        try {
            val dir = File(context.cacheDir, "memos").apply { mkdirs() }
            val file = File(dir, fileNameFor(memo, "jpg"))
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }
}
