package com.example.util

import com.example.data.Category
import com.example.data.Customer
import com.example.data.PaymentChannel
import com.example.data.Product
import com.example.data.ProductUnit
import java.util.UUID

data class VoiceMemoItem(
    val id: String = UUID.randomUUID().toString(),
    val matchedProduct: Product?,
    val name: String,
    val qty: Double,
    val unit: String,
    val price: Double,
    val purchasePrice: Double
) {
    val lineTotal: Double get() = qty * price
}

sealed interface VoiceAction {
    val rawText: String

    data class CreateMemo(
        override val rawText: String,
        val customerName: String,
        val customerPhone: String,
        val matchedCustomer: Customer?,
        val items: List<VoiceMemoItem>
    ) : VoiceAction

    data class AddCustomerDue(
        override val rawText: String,
        val customerName: String,
        val matchedCustomer: Customer?,
        val amount: Double,
        val note: String
    ) : VoiceAction

    data class RecordPayment(
        override val rawText: String,
        val customerName: String,
        val matchedCustomer: Customer?,
        val amount: Double,
        val channel: PaymentChannel,
        val note: String
    ) : VoiceAction

    data class UpdateStock(
        override val rawText: String,
        val productName: String,
        val matchedProduct: Product?,
        val stockDelta: Double,
        val isAbsoluteSet: Boolean,
        val requiresAdminUnlock: Boolean
    ) : VoiceAction

    data class AddProduct(
        override val rawText: String,
        val productName: String,
        val categoryName: String,
        val unit: String,
        val purchasePrice: Double,
        val sellingPrice: Double,
        val stock: Double,
        val requiresAdminUnlock: Boolean
    ) : VoiceAction

    data class FilterRouteDue(
        override val rawText: String,
        val routeQuery: String,
        val matchedRoute: String?,
        val matchingCustomers: List<Customer>,
        val totalDue: Double
    ) : VoiceAction

    data class Unrecognized(
        override val rawText: String,
        val hint: String
    ) : VoiceAction
}

/**
 * Deterministic, 100% offline-capable Bengali + English structured voice command parser.
 * Converts natural speech transcripts into editable preview actions before saving.
 */
object VoiceActionParser {
    private val wordNumbers = mapOf(
        "এক" to "1", "একটা" to "1", "একটি" to "1",
        "দুই" to "2", "দুটা" to "2", "দুটি" to "2", "দুইটা" to "2",
        "তিন" to "3", "তিনটা" to "3", "তিনটি" to "3",
        "চার" to "4", "চারটা" to "4", "চারটি" to "4",
        "পাঁচ" to "5", "পাঁচটা" to "5", "পাঁচটি" to "5", "পাচ" to "5",
        "ছয়" to "6", "ছয়" to "6", "ছয়টা" to "6", "ছয়টা" to "6",
        "সাত" to "7", "সাতটা" to "7",
        "আট" to "8", "আটটা" to "8",
        "নয়" to "9", "নয়" to "9", "নয়টা" to "9", "নয়টা" to "9",
        "দশ" to "10", "বারো" to "12", "পনেরো" to "15", "পনের" to "15",
        "বিশ" to "20", "কুড়ি" to "20", "কুড়ি" to "20",
        "পঁচিশ" to "25", "ত্রিশ" to "30", "চল্লিশ" to "40", "পঞ্চাশ" to "50",
        "ষাট" to "60", "সত্তর" to "70", "আশি" to "80", "নব্বই" to "90",
        "একশো" to "100", "একশ" to "100", "শো" to "100",
        "দুইশো" to "200", "দুশো" to "200", "দুইশ" to "200",
        "তিনশো" to "300", "তিনশ" to "300",
        "চারশো" to "400", "চারশ" to "400",
        "পাঁচশো" to "500", "পাঁচশ" to "500", "পাচশো" to "500",
        "হাজার" to "1000", "এক হাজার" to "1000"
    )

    private val unitKeywords = listOf(
        "ডজন" to ProductUnit.DOZEN.label,
        "dozen" to ProductUnit.DOZEN.label,
        "dz" to ProductUnit.DOZEN.label,
        "গজ" to ProductUnit.YARD.label,
        "goj" to ProductUnit.YARD.label,
        "yard" to ProductUnit.YARD.label,
        "yd" to ProductUnit.YARD.label,
        "পিস" to ProductUnit.PIECE.label,
        "pcs" to ProductUnit.PIECE.label,
        "piece" to ProductUnit.PIECE.label,
        "pc" to ProductUnit.PIECE.label
    )

    fun parse(
        rawTranscript: String,
        products: List<Product>,
        customers: List<Customer>,
        categories: List<Category>,
        routeGroups: List<String>,
        activeCustomer: Customer?,
        adminUnlocked: Boolean
    ): VoiceAction {
        val raw = rawTranscript.trim()
        if (raw.isBlank()) {
            return VoiceAction.Unrecognized(raw, "কমান্ড বলুন বা নিচে লিখুন")
        }
        val normalized = normalizeBengaliText(raw)
        val lower = normalized.lowercase()

        // 1. Route / Due Filter: "কলেজপাড়া রুটের বাকি দেখাও"
        if (isRouteFilterCommand(lower)) {
            return parseRouteDue(raw, normalized, customers, routeGroups)
        }

        // 2. Add New Product (Admin only): "নতুন পণ্য যোগ করো ..."
        if (isAddProductCommand(lower)) {
            return parseAddProduct(raw, normalized, categories, adminUnlocked)
        }

        // 3. Stock Update (Admin only): "Advance Charger স্টক ৫০০ বাড়াও"
        if (isStockCommand(lower)) {
            return parseStockUpdate(raw, normalized, products, adminUnlocked)
        }

        // 4. Memo Creation: "অমুকের নামে মেমো করো, 12W চার্জার ১০ পিস, 14/76 তার ২০ গজ"
        if (isMemoCommand(lower)) {
            return parseMemo(raw, normalized, products, customers, activeCustomer)
        }

        // 5. Payment Collection: "২০০ টাকা জমা নিয়েছে" / "রহিম ৫০০ টাকা জমা দিয়েছে"
        if (isPaymentCommand(lower)) {
            return parsePayment(raw, normalized, customers, activeCustomer)
        }

        // 6. Add Customer Due: "এই কাস্টমারের ৫০০ টাকা বকেয়া লেখো"
        if (isDueCommand(lower)) {
            return parseAddDue(raw, normalized, customers, activeCustomer)
        }

        // 7. Offline fallback: if user spoke product + quantity/unit without saying "মেমো", treat as memo draft!
        val fallbackItems = parseMemoItems(normalized, products)
        if (fallbackItems.isNotEmpty()) {
            val matched = findBestCustomer(normalized, customers) ?: activeCustomer
            return VoiceAction.CreateMemo(
                rawText = raw,
                customerName = matched?.name.orEmpty(),
                customerPhone = matched?.phone.orEmpty(),
                matchedCustomer = matched,
                items = fallbackItems
            )
        }

        return VoiceAction.Unrecognized(
            rawText = raw,
            hint = "উদাহরণ: \"রহিমের নামে মেমো করো, 12W চার্জার ১০ পিস\", \"৫০০ টাকা বকেয়া লেখো\", অথবা \"কলেজপাড়া রুটের বাকি দেখাও\"।"
        )
    }

    private fun normalizeBengaliText(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '০'..'৯') sb.append(('0'.code + (ch - '০')).toChar())
            else sb.append(ch)
        }
        var text = sb.toString()
            .replace("৳", " টাকা ")
            .replace("।", ", ")
            .replace(";", ",")
            .replace(Regex("\\s+"), " ")
            .trim()

        // Replace longer spoken number phrases first
        wordNumbers.entries.sortedByDescending { it.key.length }.forEach { (word, digit) ->
            text = text.replace(Regex("(?<![\\p{L}\\p{N}])${Regex.escape(word)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE), digit)
        }
        return text.replace(Regex("\\s+"), " ").trim()
    }

    private fun isRouteFilterCommand(lower: String): Boolean =
        (lower.contains("রুট") || lower.contains("route") || lower.contains("এলাকা")) &&
            (lower.contains("বাকি") || lower.contains("বকেয়া") || lower.contains("ডিউ") || lower.contains("due") || lower.contains("দেখাও") || lower.contains("খুঁজ") || lower.contains("লিস্ট")) ||
            ((lower.contains("বাকি দেখাও") || lower.contains("বকেয়া দেখাও") || lower.contains("ডিউ দেখাও") || lower.contains("show due")))

    private fun isAddProductCommand(lower: String): Boolean =
        lower.contains("নতুন পণ্য") || lower.contains("পণ্য যোগ") || lower.contains("add product") || lower.contains("new product")

    private fun isStockCommand(lower: String): Boolean =
        lower.contains("স্টক") || lower.contains("stock")

    private fun isMemoCommand(lower: String): Boolean =
        lower.contains("মেমো") || lower.contains("memo") || lower.contains("বিল") && lower.contains("কর") ||
            lower.contains("অর্ডার") || lower.contains("order")

    private fun isPaymentCommand(lower: String): Boolean =
        lower.contains("জমা") || lower.contains("পরিশোধ") || lower.contains("আদায়") || lower.contains("আদায়") ||
            lower.contains("পেমেন্ট") || lower.contains("paid") || lower.contains("received") || lower.contains("collect")

    private fun isDueCommand(lower: String): Boolean =
        (lower.contains("বকেয়া") || lower.contains("বকেয়া") || lower.contains("বাকি") || lower.contains("due")) &&
            !lower.contains("দেখাও") && !lower.contains("show")

    private fun parseRouteDue(
        raw: String,
        normalized: String,
        customers: List<Customer>,
        routeGroups: List<String>
    ): VoiceAction.FilterRouteDue {
        val cleaned = normalized
            .replace(Regex("(রুটের|রুট|এলাকার|এলাকা|বাকি|বকেয়া|বকেয়া|ডিউ|দেখাও|লিস্ট|খুঁজো|খোজ|খুঁজে|দাও|route|due|show|list)", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val allRoutes = (routeGroups + customers.map { it.routeGroup.trim() }.filter { it.isNotBlank() }).distinct()
        val matchedRoute = allRoutes.firstOrNull { route ->
            route.equals(cleaned, ignoreCase = true) ||
                normalized.contains(route, ignoreCase = true) ||
                (cleaned.length >= 2 && route.contains(cleaned, ignoreCase = true))
        }
        val query = matchedRoute ?: cleaned
        val dueMatches = customers.filter { c ->
            c.totalDue > 0.0 && (
                query.isBlank() ||
                    c.routeGroup.contains(query, ignoreCase = true) ||
                    c.address.contains(query, ignoreCase = true)
                )
        }.sortedByDescending { it.totalDue }
        return VoiceAction.FilterRouteDue(
            rawText = raw,
            routeQuery = query.ifBlank { "সব রুট" },
            matchedRoute = matchedRoute,
            matchingCustomers = dueMatches,
            totalDue = dueMatches.sumOf { it.totalDue }
        )
    }

    private fun parseAddProduct(
        raw: String,
        normalized: String,
        categories: List<Category>,
        adminUnlocked: Boolean
    ): VoiceAction.AddProduct {
        val stripped = normalized
            .replace(Regex("(নতুন পণ্য যোগ করো|নতুন পণ্য|পণ্য যোগ করো|পণ্য যোগ|add product|new product)", RegexOption.IGNORE_CASE), " ")
            .trim()
        val unit = detectUnit(stripped)
        val prices = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:টাকা|taka|tk)?", RegexOption.IGNORE_CASE)
            .findAll(stripped)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .toList()
        val buyPrice = if (stripped.contains("ক্রয়") || stripped.contains("ক্রয়")) {
            Regex("(?:ক্রয়|ক্রয়)\\D{0,10}(\\d+(?:\\.\\d+)?)").find(stripped)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        } else 0.0
        val sellPrice = if (stripped.contains("বিক্রয়") || stripped.contains("বিক্রয়") || stripped.contains("দাম")) {
            Regex("(?:বিক্রয়|বিক্রয়|দাম|price)\\D{0,10}(\\d+(?:\\.\\d+)?)").find(stripped)?.groupValues?.get(1)?.toDoubleOrNull()
                ?: prices.firstOrNull() ?: 0.0
        } else prices.firstOrNull() ?: 0.0
        val stock = if (stripped.contains("স্টক")) {
            Regex("(?:স্টক|stock)\\D{0,8}(\\d+(?:\\.\\d+)?)").find(stripped)?.groupValues?.get(1)?.toDoubleOrNull() ?: 1000.0
        } else 1000.0
        val matchedCat = categories.firstOrNull { stripped.contains(it.name, ignoreCase = true) }
            ?: when {
                stripped.contains("ইলেক") || stripped.contains("বাল্ব") || stripped.contains("তার") -> categories.firstOrNull { it.name.contains("ইলেক") }
                stripped.contains("খাতা") || stripped.contains("কলম") || stripped.contains("মনো") -> categories.firstOrNull { it.name.contains("স্টেশ") || it.name.contains("মনো") }
                else -> categories.firstOrNull()
            }
        val cleanName = stripped
            .replace(Regex("(?:ক্রয়|ক্রয়|বিক্রয়|বিক্রয়|দাম|স্টক|price|stock)\\D{0,10}\\d+(?:\\.\\d+)?"), " ")
            .replace(Regex("(?:টাকা|পিস|ডজন|গজ|tk|taka|pcs|dozen|yard)", RegexOption.IGNORE_CASE), " ")
            .replace(",", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "নতুন পণ্য" }

        return VoiceAction.AddProduct(
            rawText = raw,
            productName = cleanName,
            categoryName = matchedCat?.name ?: "মোবাইল এক্সেসরিজ",
            unit = unit,
            purchasePrice = buyPrice,
            sellingPrice = sellPrice,
            stock = stock,
            requiresAdminUnlock = !adminUnlocked
        )
    }

    private fun parseStockUpdate(
        raw: String,
        normalized: String,
        products: List<Product>,
        adminUnlocked: Boolean
    ): VoiceAction.UpdateStock {
        val lower = normalized.lowercase()
        val isDecrease = lower.contains("কমা") || lower.contains("বাদ") || lower.contains("reduce") || lower.contains("decrease") || lower.contains("minus")
        val isSet = lower.contains("সেট") || lower.contains("বসাও") || lower.contains("set")
        val qtyMatch = Regex("(\\d+(?:\\.\\d+)?)").findAll(normalized).lastOrNull()?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val delta = if (isDecrease) -qtyMatch else qtyMatch

        val productText = normalized
            .replace(Regex("(স্টক|stock|বাড়াও|বাড়াও|বাড়িয়ে|যোগ করো|যোগ|কমাও|কমিয়ে|বাদ|সেট|বসাও|দাও|করো|পিস|ডজন|গজ|add|increase|decrease|reduce|set)", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\d+(?:\\.\\d+)?"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val matched = findBestProduct(productText, products) ?: findBestProduct(normalized, products)
        return VoiceAction.UpdateStock(
            rawText = raw,
            productName = matched?.name ?: productText.ifBlank { "পণ্য" },
            matchedProduct = matched,
            stockDelta = delta,
            isAbsoluteSet = isSet,
            requiresAdminUnlock = !adminUnlocked
        )
    }

    private fun parseMemo(
        raw: String,
        normalized: String,
        products: List<Product>,
        customers: List<Customer>,
        activeCustomer: Customer?
    ): VoiceAction.CreateMemo {
        // Split around memo keyword or comma
        val parts = normalized.split(',').map { it.trim() }.filter { it.isNotBlank() }
        val headPart = parts.firstOrNull().orEmpty()
        var customerHint = headPart
            .replace(Regex("(এর নামে|নামে|এর|কে|মেমো করো|মেমো বানাও|মেমো তৈরি করো|মেমো|বিল করো|বিল|অর্ডার করো|অর্ডার|memo|bill|order|create)", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val matchedCustomer = findBestCustomer(normalized, customers)
            ?: findBestCustomer(customerHint, customers)
            ?: if (customerHint.contains("এই কাস্টমার") || customerHint.isBlank()) activeCustomer else null

        val itemsPart = if (parts.size > 1) parts.drop(1).joinToString(", ") else {
            // Single-sentence memo: extract substring after "মেমো করো" / "মেমো"
            val afterMemo = Regex("(?:মেমো করো|মেমো বানাও|মেমো|বিল করো|বিল|অর্ডার করো|অর্ডার|memo|bill|order)(.*)", RegexOption.IGNORE_CASE)
                .find(normalized)?.groupValues?.get(1)?.trim().orEmpty()
            afterMemo.ifBlank { normalized }
        }
        val items = parseMemoItems(itemsPart, products)
        if (customerHint.equals("এই কাস্টমার", ignoreCase = true) || customerHint.equals("এই", ignoreCase = true)) {
            customerHint = activeCustomer?.name.orEmpty()
        }
        val phoneInText = Regex("01[3-9]\\d{8}").find(normalized)?.value.orEmpty()

        return VoiceAction.CreateMemo(
            rawText = raw,
            customerName = matchedCustomer?.name ?: customerHint,
            customerPhone = matchedCustomer?.phone ?: phoneInText,
            matchedCustomer = matchedCustomer,
            items = items
        )
    }

    private fun parseMemoItems(itemsText: String, products: List<Product>): List<VoiceMemoItem> {
        val segments = itemsText
            .split(Regex(",|\\s+এবং\\s+|\\s+ও\\s+|\\s+আর\\s+|\\s+and\\s+", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        return segments.mapNotNull { seg ->
            val unit = detectUnit(seg)
            // Find quantity attached to unit (e.g. "10 পিস", "20 গজ", "12W চার্জার 10 পিস")
            val qtyWithUnit = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:পিস|ডজন|গজ|pcs|piece|pc|dz|dozen|yd|yard|goj)", RegexOption.IGNORE_CASE)
                .find(seg)?.groupValues?.get(1)?.toDoubleOrNull()
            val qty = qtyWithUnit ?: Regex("(\\d+(?:\\.\\d+)?)\\s*$").find(seg)?.groupValues?.get(1)?.toDoubleOrNull() ?: 1.0

            val cleanedProductText = seg
                .replace(Regex("(\\d+(?:\\.\\d+)?)\\s*(?:পিস|ডজন|গজ|pcs|piece|pc|dz|dozen|yd|yard|goj)", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("(?:পিস|ডজন|গজ|pcs|piece|pc|dz|dozen|yd|yard|goj|দাও|দিন|লাগবে|অ্যাড|যোগ)", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (cleanedProductText.isBlank()) return@mapNotNull null

            val matched = findBestProduct(cleanedProductText, products)
            if (matched == null && qtyWithUnit == null) return@mapNotNull null

            VoiceMemoItem(
                matchedProduct = matched,
                name = matched?.name ?: cleanedProductText,
                qty = qty.coerceAtLeast(1.0),
                unit = matched?.unit ?: unit,
                price = matched?.sellingPrice ?: 0.0,
                purchasePrice = matched?.purchasePrice ?: 0.0
            )
        }
    }

    private fun parsePayment(
        raw: String,
        normalized: String,
        customers: List<Customer>,
        activeCustomer: Customer?
    ): VoiceAction.RecordPayment {
        val amount = Regex("(\\d+(?:\\.\\d+)?)").find(normalized)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val lower = normalized.lowercase()
        val channel = when {
            lower.contains("বিকাশ") || lower.contains("bkash") -> PaymentChannel.BKASH
            lower.contains("নগদ") || lower.contains("nagad") -> PaymentChannel.NAGAD
            lower.contains("ব্যাংক") || lower.contains("bank") -> PaymentChannel.BANK
            else -> PaymentChannel.CASH
        }
        val matched = findBestCustomer(normalized, customers) ?: activeCustomer
        val fallbackName = extractCustomerHint(normalized)
        return VoiceAction.RecordPayment(
            rawText = raw,
            customerName = matched?.name ?: fallbackName,
            matchedCustomer = matched,
            amount = amount,
            channel = channel,
            note = "ভয়েস এন্ট্রি: জমা"
        )
    }

    private fun parseAddDue(
        raw: String,
        normalized: String,
        customers: List<Customer>,
        activeCustomer: Customer?
    ): VoiceAction.AddCustomerDue {
        val amount = Regex("(\\d+(?:\\.\\d+)?)").find(normalized)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val matched = findBestCustomer(normalized, customers) ?: activeCustomer
        val fallbackName = extractCustomerHint(normalized)
        return VoiceAction.AddCustomerDue(
            rawText = raw,
            customerName = matched?.name ?: fallbackName,
            matchedCustomer = matched,
            amount = amount,
            note = "ভয়েস এন্ট্রি: বকেয়া"
        )
    }

    private fun extractCustomerHint(normalized: String): String {
        val cleaned = normalized
            .replace(Regex("(এই কাস্টমারের|কাস্টমারের|কাস্টমার|এর নামে|নামে|এর|টাকা|বকেয়া|বকেয়া|বাকি|জমা|পরিশোধ|আদায়|আদায়|লেখো|লিখো|লিখুন|যোগ করো|যোগ|নিয়েছে|নিয়েছে|দিয়েছে|দিয়েছে|দাও|করো|বিকাশ|নগদ|ব্যাংক|ক্যাশ|taka|tk|due|paid)", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\d+(?:\\.\\d+)?"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned
    }

    private fun detectUnit(text: String): String {
        val lower = text.lowercase()
        for ((key, unitLabel) in unitKeywords) {
            if (lower.contains(key)) return unitLabel
        }
        return ProductUnit.PIECE.label
    }

    private fun findBestCustomer(text: String, customers: List<Customer>): Customer? {
        if (customers.isEmpty()) return null
        val phone = Regex("01[3-9]\\d{8}").find(text)?.value
        if (phone != null) {
            val canon = Formatters.canonicalPhone(phone)
            customers.firstOrNull { Formatters.canonicalPhone(it.phone) == canon }?.let { return it }
        }
        val lower = text.lowercase()
        return customers
            .map { cust ->
                var score = 0
                val nameLow = cust.name.trim().lowercase()
                if (nameLow.length >= 2 && lower.contains(nameLow)) score += 10
                val nameTokens = nameLow.split(Regex("\\s+")).filter { it.length >= 2 }
                score += nameTokens.count { lower.contains(it) } * 3
                cust to score
            }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
    }

    private fun findBestProduct(query: String, products: List<Product>): Product? {
        if (products.isEmpty() || query.isBlank()) return null
        val qLower = query.trim().lowercase()
        val qTokens = qLower.split(Regex("[\\s,]+")).filter { it.length >= 2 }
        if (qTokens.isEmpty()) return null

        return products
            .map { p ->
                var score = 0
                val nameLow = p.name.lowercase()
                val subLow = p.subcategory.lowercase()
                val catLow = p.categoryName.lowercase()
                val combined = "$nameLow $subLow $catLow"

                if (nameLow == qLower) score += 30
                else if (nameLow.contains(qLower) || qLower.contains(nameLow)) score += 16

                for (tok in qTokens) {
                    when {
                        nameLow.contains(tok) -> score += if (tok.any(Char::isDigit)) 8 else 5
                        subLow.contains(tok) -> score += 4
                        catLow.contains(tok) -> score += 2
                        combined.contains(tok) -> score += 1
                    }
                    // Common Bengali -> English hardware keyword boosts
                    if ((tok == "চার্জার" && nameLow.contains("charger")) ||
                        (tok == "ক্যাবল" && nameLow.contains("cable")) ||
                        (tok == "তার" && (nameLow.contains("wire") || nameLow.contains("cable") || subLow.contains("তার"))) ||
                        (tok == "বাল্ব" && nameLow.contains("bulb")) ||
                        (tok == "লাইট" && nameLow.contains("light")) ||
                        (tok == "ফ্যান" && nameLow.contains("fan")) ||
                        (tok == "সুইচ" && nameLow.contains("switch")) ||
                        (tok == "সকেট" && nameLow.contains("socket")) ||
                        (tok == "ব্যাটারি" && nameLow.contains("battery")) ||
                        (tok == "হেডফোন" && (nameLow.contains("headphone") || nameLow.contains("earphone"))) ||
                        (tok == "খাতা" && (nameLow.contains("khata") || nameLow.contains("notebook") || subLow.contains("খাতা"))) ||
                        (tok == "কলম" && (nameLow.contains("pen") || subLow.contains("কলম")))
                    ) {
                        score += 6
                    }
                }
                p to score
            }
            .filter { it.second >= 5 }
            .maxByOrNull { it.second }
            ?.first
    }
}
