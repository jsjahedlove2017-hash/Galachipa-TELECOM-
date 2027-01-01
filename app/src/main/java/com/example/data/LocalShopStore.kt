package com.example.data

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

data class LocalShopData(
    val settings: ShopSettings,
    val categories: List<Category>,
    val products: List<Product>,
    val customers: List<Customer> = emptyList(),
    val memos: List<Memo> = emptyList(),
    val duePayments: List<DuePayment> = emptyList(),
    val cashTransactions: List<CashTransaction> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val cartItems: List<MemoItem> = emptyList(),
    val routeGroups: List<String> = emptyList(),
    val pendingLocalChanges: Int = 0,
    val lastSyncedUid: String? = null,
    val lastSyncedAt: String? = null
)

/**
 * Fast, offline-first local JSON persistence backed by app-private storage.
 * Loads the complete storefront immediately on cold start without requiring sign-in
 * and retains offline Admin changes until synced with Firebase Firestore.
 */
class LocalShopStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, STORE_FILE_NAME)
    private val lock = Any()
    private val pendingWrite = AtomicReference<LocalShopData?>(null)
    private val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "GalachipaLocalStoreIO").apply { priority = Thread.NORM_PRIORITY - 1 }
    }

    companion object {
        private const val TAG = "LocalShopStore"
        private const val STORE_FILE_NAME = "galachipa_store_v1.json"
        private const val SCHEMA_VERSION = 1

        fun defaultSeedData(): LocalShopData {
            val (pinHash, pinSalt) = PinHasher.defaultCredentials()
            val settings = ShopSettings(
                id = "shop",
                shopName = SHOP_NAME_BN,
                phone = SHOP_PHONE,
                address = SHOP_ADDRESS,
                pinHash = pinHash,
                pinSalt = pinSalt,
                defaultPrintSize = PrintSize.THERMAL_58.key,
                catalogSeeded = true,
                memoCounter = 0L,
                lowStockThreshold = 20L
            )
            val categories = CatalogSeedData.categories.map { c ->
                Category(
                    id = c.id,
                    name = c.name,
                    discountPercent = c.discountPercent,
                    imageKey = c.imageKey,
                    subcategories = c.subcategories
                )
            }
            val products = CatalogSeedData.products.map { p ->
                Product(
                    id = p.id,
                    name = p.name,
                    categoryId = p.categoryId,
                    categoryName = p.categoryName,
                    subcategory = p.subcategory,
                    unit = p.unit,
                    purchasePrice = p.purchasePrice,
                    sellingPrice = p.sellingPrice,
                    stock = p.stock,
                    lowStockThreshold = 20.0,
                    priceEditable = p.priceEditable,
                    imageKey = p.imageKey,
                    featured = p.featured
                )
            }
            return LocalShopData(
                settings = settings,
                categories = categories,
                products = products
            )
        }
    }

    fun load(): LocalShopData = synchronized(lock) {
        if (!file.exists()) {
            val seeded = defaultSeedData()
            saveLocked(seeded)
            return seeded
        }
        return try {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) {
                val seeded = defaultSeedData()
                saveLocked(seeded)
                seeded
            } else {
                decode(JSONObject(raw))
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read local store, re-seeding defaults: ${e.message}")
            val seeded = defaultSeedData()
            saveLocked(seeded)
            seeded
        }
    }

    fun save(data: LocalShopData) = synchronized(lock) {
        saveLocked(data)
    }

    /**
     * Non-blocking, coalesced background persistence for zero-loading UI interactions.
     * In-memory state updates instantly while disk writes happen atomically on an IO thread.
     */
    fun saveAsync(data: LocalShopData) {
        if (ioExecutor.isShutdown) {
            synchronized(lock) { saveLocked(data) }
            return
        }
        pendingWrite.set(data)
        ioExecutor.execute {
            val latest = pendingWrite.getAndSet(null) ?: return@execute
            synchronized(lock) {
                saveLocked(latest)
            }
        }
    }

    /**
     * Flushes any coalesced pending write and shuts down the background IO executor cleanly.
     */
    fun flushAndClose() {
        val pending = pendingWrite.getAndSet(null)
        if (pending != null) {
            synchronized(lock) { saveLocked(pending) }
        }
        ioExecutor.shutdown()
    }

    private fun saveLocked(data: LocalShopData) {
        try {
            val encoded = encode(data).toString()
            val temp = File(file.parentFile, "$STORE_FILE_NAME.tmp")
            temp.writeText(encoded, Charsets.UTF_8)
            if (!temp.renameTo(file)) {
                file.writeText(encoded, Charsets.UTF_8)
                temp.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist local store: ${e.message}", e)
        }
    }

    private fun encode(data: LocalShopData): JSONObject {
        val root = JSONObject()
        root.put("version", SCHEMA_VERSION)
        root.put("pendingLocalChanges", data.pendingLocalChanges)
        data.lastSyncedUid?.let { root.put("lastSyncedUid", it) }
        data.lastSyncedAt?.let { root.put("lastSyncedAt", it) }

        root.put("settings", JSONObject().apply {
            val s = data.settings
            put("shopName", s.shopName)
            put("phone", s.phone)
            put("address", s.address)
            put("pinHash", s.pinHash)
            put("pinSalt", s.pinSalt)
            put("defaultPrintSize", s.defaultPrintSize)
            put("catalogSeeded", s.catalogSeeded)
            put("memoCounter", s.memoCounter)
            put("lowStockThreshold", s.lowStockThreshold)
        })

        root.put("categories", JSONArray(data.categories.map { c ->
            JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("discountPercent", c.discountPercent)
                put("imageKey", c.imageKey)
                put("subcategories", JSONArray(c.subcategories))
            }
        }))

        root.put("products", JSONArray(data.products.map { p ->
            JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("categoryId", p.categoryId)
                put("categoryName", p.categoryName)
                put("subcategory", p.subcategory)
                put("unit", p.unit)
                put("purchasePrice", p.purchasePrice)
                put("sellingPrice", p.sellingPrice)
                put("stock", p.stock)
                put("lowStockThreshold", p.lowStockThreshold)
                put("priceEditable", p.priceEditable)
                put("imageKey", p.imageKey)
                p.imageUrl?.let { put("imageUrl", it) }
                p.localImagePath?.let { put("localImagePath", it) }
                put("featured", p.featured)
                p.notes?.let { put("notes", it) }
            }
        }))

        root.put("customers", JSONArray(data.customers.map { c ->
            JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("phone", c.phone)
                put("address", c.address)
                put("totalPurchased", c.totalPurchased)
                put("totalDue", c.totalDue)
                put("openingDue", c.openingDue)
                put("routeGroup", c.routeGroup)
                c.lastDueDate?.let { put("lastDueDate", it) }
                c.lastMemoDate?.let { put("lastMemoDate", it) }
            }
        }))

        root.put("memos", JSONArray(data.memos.map { m ->
            JSONObject().apply {
                put("id", m.id)
                put("memoNumber", m.memoNumber)
                put("dateStr", m.dateStr)
                put("customerId", m.customerId)
                put("customerName", m.customerName)
                put("customerPhone", m.customerPhone)
                put("customerAddress", m.customerAddress)
                put("customerRoute", m.customerRoute)
                put("subtotal", m.subtotal)
                put("discount", m.discount)
                put("totalAmount", m.totalAmount)
                put("paidAmount", m.paidAmount)
                put("dueAmount", m.dueAmount)
                put("previousDueIncluded", m.previousDueIncluded)
                put("previousDueAmount", m.previousDueAmount)
                put("grandTotalWithDue", m.grandTotalWithDue)
                put("paymentChannel", m.paymentChannel)
                m.dueDateStr?.let { put("dueDateStr", it) }
                put("delivered", m.delivered)
                m.deliveredAt?.let { put("deliveredAt", it) }
                put("staffName", m.staffName)
                m.notes?.let { put("notes", it) }
                put("items", JSONArray(m.parsedItems().map { item ->
                    JSONObject().apply {
                        put("productId", item.productId)
                        put("name", item.name)
                        put("unit", item.unit)
                        put("qty", item.qty)
                        put("price", item.price)
                        put("purchasePrice", item.purchasePrice)
                        put("lineTotal", item.lineTotal)
                        put("manual", item.manual)
                    }
                }))
            }
        }))

        root.put("duePayments", JSONArray(data.duePayments.map { d ->
            JSONObject().apply {
                put("id", d.id)
                put("customerId", d.customerId)
                put("customerName", d.customerName)
                put("customerPhone", d.customerPhone)
                d.memoNumber?.let { put("memoNumber", it) }
                put("amount", d.amount)
                put("previousDue", d.previousDue)
                put("remainingDue", d.remainingDue)
                put("paymentChannel", d.paymentChannel)
                put("dateStr", d.dateStr)
                d.note?.let { put("note", it) }
            }
        }))

        root.put("cashTransactions", JSONArray(data.cashTransactions.map { t ->
            JSONObject().apply {
                put("id", t.id)
                put("channel", t.channel)
                put("txType", t.txType)
                put("amount", t.amount)
                t.targetChannel?.let { put("targetChannel", it) }
                t.referenceId?.let { put("referenceId", it) }
                put("note", t.note)
                put("dateStr", t.dateStr)
            }
        }))

        root.put("expenses", JSONArray(data.expenses.map { e ->
            JSONObject().apply {
                put("id", e.id)
                put("title", e.title)
                put("category", e.category)
                put("amount", e.amount)
                put("paymentChannel", e.paymentChannel)
                put("dateStr", e.dateStr)
                e.note?.let { put("note", it) }
            }
        }))

        root.put("staff", JSONArray(data.staff.map { s ->
            JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("role", s.role)
                put("phone", s.phone)
                put("monthlySalary", s.monthlySalary)
                put("paidSalary", s.paidSalary)
                put("memoCount", s.memoCount)
                s.lastPaidDate?.let { put("lastPaidDate", it) }
            }
        }))

        root.put("suppliers", JSONArray(data.suppliers.map { s ->
            JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("company", s.company)
                put("phone", s.phone)
                put("totalPurchased", s.totalPurchased)
                put("totalPaid", s.totalPaid)
                put("dueAmount", s.dueAmount)
                put("lastPurchaseDate", s.lastPurchaseDate)
                s.note?.let { put("note", it) }
            }
        }))

        root.put("cartItems", JSONArray(data.cartItems.map { item ->
            JSONObject().apply {
                put("productId", item.productId)
                put("name", item.name)
                put("unit", item.unit)
                put("qty", item.qty)
                put("price", item.price)
                put("purchasePrice", item.purchasePrice)
                put("lineTotal", item.lineTotal)
                put("manual", item.manual)
            }
        }))

        root.put("routeGroups", JSONArray(data.routeGroups))
        return root
    }

    private fun decode(root: JSONObject): LocalShopData {
        val fallback = defaultSeedData()
        val sObj = root.optJSONObject("settings")
        val settings = if (sObj != null) {
            ShopSettings(
                id = "shop",
                shopName = sObj.optString("shopName", SHOP_NAME_BN),
                phone = sObj.optString("phone", SHOP_PHONE),
                address = sObj.optString("address", SHOP_ADDRESS),
                pinHash = sObj.optString("pinHash", fallback.settings.pinHash),
                pinSalt = sObj.optString("pinSalt", fallback.settings.pinSalt),
                defaultPrintSize = sObj.optString("defaultPrintSize", PrintSize.THERMAL_58.key),
                catalogSeeded = sObj.optBoolean("catalogSeeded", true),
                memoCounter = sObj.optLong("memoCounter", 0L),
                lowStockThreshold = sObj.optLong("lowStockThreshold", 20L)
            )
        } else fallback.settings

        val cats = decodeList(root.optJSONArray("categories")) { o ->
            val subsArr = o.optJSONArray("subcategories")
            val subs = mutableListOf<String>()
            if (subsArr != null) {
                for (i in 0 until subsArr.length()) subs += subsArr.optString(i)
            }
            Category(
                id = o.optString("id"),
                name = o.optString("name"),
                discountPercent = safeDouble(o, "discountPercent", 0.0),
                imageKey = o.optString("imageKey", "mobile"),
                subcategories = subs
            )
        }.ifEmpty { fallback.categories }

        val prods = decodeList(root.optJSONArray("products")) { o ->
            Product(
                id = o.optString("id"),
                name = o.optString("name"),
                categoryId = o.optString("categoryId"),
                categoryName = o.optString("categoryName"),
                subcategory = o.optString("subcategory"),
                unit = ProductUnit.normalize(o.optString("unit")),
                purchasePrice = safeDouble(o, "purchasePrice", 0.0).coerceAtLeast(0.0),
                sellingPrice = safeDouble(o, "sellingPrice", 0.0).coerceAtLeast(0.0),
                stock = safeDouble(o, "stock", 1000.0).coerceAtLeast(0.0),
                lowStockThreshold = safeDouble(o, "lowStockThreshold", 20.0).coerceAtLeast(0.0),
                priceEditable = o.optBoolean("priceEditable", false),
                imageKey = o.optString("imageKey", "mobile"),
                imageUrl = o.optString("imageUrl").takeIf { it.isNotBlank() },
                localImagePath = o.optString("localImagePath").takeIf { it.isNotBlank() },
                featured = o.optBoolean("featured", false),
                notes = o.optString("notes").takeIf { it.isNotBlank() }
            )
        }.ifEmpty { fallback.products }

        val custs = decodeList(root.optJSONArray("customers")) { o ->
            Customer(
                id = o.optString("id"),
                name = o.optString("name"),
                phone = o.optString("phone"),
                address = o.optString("address"),
                totalPurchased = o.optDouble("totalPurchased", 0.0),
                totalDue = o.optDouble("totalDue", 0.0),
                openingDue = o.optDouble("openingDue", 0.0),
                routeGroup = o.optString("routeGroup"),
                lastDueDate = o.optString("lastDueDate").takeIf { it.isNotBlank() },
                lastMemoDate = o.optString("lastMemoDate").takeIf { it.isNotBlank() }
            )
        }

        val memos = decodeList(root.optJSONArray("memos")) { o ->
            val itemsArr = o.optJSONArray("items")
            val itemMaps = mutableListOf<Map<String, Any?>>()
            if (itemsArr != null) {
                for (i in 0 until itemsArr.length()) {
                    val io = itemsArr.optJSONObject(i) ?: continue
                    itemMaps += mapOf(
                        "productId" to io.optString("productId"),
                        "name" to io.optString("name"),
                        "unit" to io.optString("unit", ProductUnit.PIECE.label),
                        "qty" to io.optDouble("qty", 1.0),
                        "price" to io.optDouble("price", 0.0),
                        "purchasePrice" to io.optDouble("purchasePrice", 0.0),
                        "lineTotal" to io.optDouble("lineTotal", 0.0),
                        "manual" to io.optBoolean("manual", false)
                    )
                }
            }
            Memo(
                id = o.optString("id"),
                memoNumber = o.optString("memoNumber"),
                dateStr = o.optString("dateStr"),
                customerId = o.optString("customerId"),
                customerName = o.optString("customerName"),
                customerPhone = o.optString("customerPhone"),
                customerAddress = o.optString("customerAddress"),
                customerRoute = o.optString("customerRoute"),
                items = itemMaps,
                subtotal = o.optDouble("subtotal", 0.0),
                discount = o.optDouble("discount", 0.0),
                totalAmount = o.optDouble("totalAmount", 0.0),
                paidAmount = o.optDouble("paidAmount", 0.0),
                dueAmount = o.optDouble("dueAmount", 0.0),
                previousDueIncluded = o.optBoolean("previousDueIncluded", false),
                previousDueAmount = o.optDouble("previousDueAmount", 0.0),
                grandTotalWithDue = o.optDouble("grandTotalWithDue", 0.0),
                paymentChannel = o.optString("paymentChannel", PaymentChannel.CASH.key),
                dueDateStr = o.optString("dueDateStr").takeIf { it.isNotBlank() },
                delivered = o.optBoolean("delivered", true),
                deliveredAt = o.optString("deliveredAt").takeIf { it.isNotBlank() },
                staffName = o.optString("staffName", "Admin"),
                notes = o.optString("notes").takeIf { it.isNotBlank() }
            )
        }

        val duePayments = decodeList(root.optJSONArray("duePayments")) { o ->
            DuePayment(
                id = o.optString("id"),
                customerId = o.optString("customerId"),
                customerName = o.optString("customerName"),
                customerPhone = o.optString("customerPhone"),
                memoNumber = o.optString("memoNumber").takeIf { it.isNotBlank() },
                amount = o.optDouble("amount", 0.0),
                previousDue = o.optDouble("previousDue", 0.0),
                remainingDue = o.optDouble("remainingDue", 0.0),
                paymentChannel = o.optString("paymentChannel", PaymentChannel.CASH.key),
                dateStr = o.optString("dateStr"),
                note = o.optString("note").takeIf { it.isNotBlank() }
            )
        }

        val cashTxs = decodeList(root.optJSONArray("cashTransactions")) { o ->
            CashTransaction(
                id = o.optString("id"),
                channel = o.optString("channel", PaymentChannel.CASH.key),
                txType = o.optString("txType", "in"),
                amount = o.optDouble("amount", 0.0),
                targetChannel = o.optString("targetChannel").takeIf { it.isNotBlank() },
                referenceId = o.optString("referenceId").takeIf { it.isNotBlank() },
                note = o.optString("note"),
                dateStr = o.optString("dateStr")
            )
        }

        val expenses = decodeList(root.optJSONArray("expenses")) { o ->
            Expense(
                id = o.optString("id"),
                title = o.optString("title"),
                category = o.optString("category", "সাধারণ"),
                amount = o.optDouble("amount", 0.0),
                paymentChannel = o.optString("paymentChannel", PaymentChannel.CASH.key),
                dateStr = o.optString("dateStr"),
                note = o.optString("note").takeIf { it.isNotBlank() }
            )
        }

        val staff = decodeList(root.optJSONArray("staff")) { o ->
            StaffMember(
                id = o.optString("id"),
                name = o.optString("name"),
                role = o.optString("role", "সেলসম্যান"),
                phone = o.optString("phone"),
                monthlySalary = o.optDouble("monthlySalary", 0.0),
                paidSalary = o.optDouble("paidSalary", 0.0),
                memoCount = o.optLong("memoCount", 0L),
                lastPaidDate = o.optString("lastPaidDate").takeIf { it.isNotBlank() }
            )
        }

        val suppliers = decodeList(root.optJSONArray("suppliers")) { o ->
            Supplier(
                id = o.optString("id"),
                name = o.optString("name"),
                company = o.optString("company"),
                phone = o.optString("phone"),
                totalPurchased = o.optDouble("totalPurchased", 0.0),
                totalPaid = o.optDouble("totalPaid", 0.0),
                dueAmount = o.optDouble("dueAmount", 0.0),
                lastPurchaseDate = o.optString("lastPurchaseDate"),
                note = o.optString("note").takeIf { it.isNotBlank() }
            )
        }

        val cartItems = decodeList(root.optJSONArray("cartItems")) { io ->
            MemoItem(
                productId = io.optString("productId"),
                name = io.optString("name"),
                unit = io.optString("unit", ProductUnit.PIECE.label),
                qty = io.optDouble("qty", 1.0),
                price = io.optDouble("price", 0.0),
                purchasePrice = io.optDouble("purchasePrice", 0.0),
                lineTotal = io.optDouble("lineTotal", 0.0),
                manual = io.optBoolean("manual", false)
            )
        }

        val routeGroupsArr = root.optJSONArray("routeGroups")
        val routeGroups = mutableListOf<String>()
        if (routeGroupsArr != null) {
            for (i in 0 until routeGroupsArr.length()) {
                val r = routeGroupsArr.optString(i).trim()
                if (r.isNotBlank()) routeGroups += r
            }
        }

        return LocalShopData(
            settings = settings,
            categories = cats,
            products = prods,
            customers = custs,
            memos = memos,
            duePayments = duePayments,
            cashTransactions = cashTxs,
            expenses = expenses,
            staff = staff,
            suppliers = suppliers,
            cartItems = cartItems,
            routeGroups = routeGroups.distinct(),
            pendingLocalChanges = root.optInt("pendingLocalChanges", 0),
            lastSyncedUid = root.optString("lastSyncedUid").takeIf { it.isNotBlank() },
            lastSyncedAt = root.optString("lastSyncedAt").takeIf { it.isNotBlank() }
        )
    }

    private fun safeDouble(obj: JSONObject, key: String, fallback: Double): Double {
        val value = obj.optDouble(key, fallback)
        return if (value.isNaN() || value.isInfinite()) fallback else value
    }

    private fun <T> decodeList(arr: JSONArray?, mapper: (JSONObject) -> T): List<T> {
        if (arr == null) return emptyList()
        val list = ArrayList<T>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            list += mapper(obj)
        }
        return list
    }
}
