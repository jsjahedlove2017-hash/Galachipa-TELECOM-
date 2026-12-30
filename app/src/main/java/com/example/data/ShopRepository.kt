package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.util.BulkProductRow
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class ShopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        private const val TAG = "ShopRepo"

        @Volatile
        private var configuredDb: FirebaseFirestore? = null

        fun getInstance(context: Context): ShopRepository {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id)
            val firestore = configuredDb ?: synchronized(this) {
                configuredDb ?: FirebaseFirestore.getInstance(dbId).also { instance ->
                    try {
                        val settings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(
                                persistentCacheSettings {
                                    setSizeBytes(100L * 1024L * 1024L)
                                }
                            )
                            .build()
                        instance.firestoreSettings = settings
                    } catch (e: Exception) {
                        Log.w(TAG, "Firestore settings already initialized: ${e.message}")
                    }
                    configuredDb = instance
                }
            }
            return ShopRepository(firestore)
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required before accessing cloud store.")

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private fun newDocId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun <T> observeCollection(
        userId: String,
        collectionName: String,
        mapper: (DocumentSnapshot) -> T?
    ): Flow<Pair<List<T>, Int>> = flow {
        val path = "users/$userId/$collectionName"
        emitAll(
            userRoot(userId).collection(collectionName)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val items = snapshot.documents.mapNotNull(mapper)
                    val pending = snapshot.documents.count { it.metadata.hasPendingWrites() }
                    items to pending
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(userId: String): Flow<ShopSettings?> = flow {
        val path = "users/$userId/settings/shop"
        emitAll(
            userRoot(userId).collection("settings").document("shop")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(ShopSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCategories(userId: String): Flow<Pair<List<Category>, Int>> =
        observeCollection(userId, "categories") {
            it.toObject(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeProducts(userId: String): Flow<Pair<List<Product>, Int>> =
        observeCollection(userId, "products") {
            it.toObject(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeCustomers(userId: String): Flow<Pair<List<Customer>, Int>> =
        observeCollection(userId, "customers") {
            it.toObject(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeMemos(userId: String): Flow<Pair<List<Memo>, Int>> =
        observeCollection(userId, "memos") {
            it.toObject(Memo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeDuePayments(userId: String): Flow<Pair<List<DuePayment>, Int>> =
        observeCollection(userId, "due_payments") {
            it.toObject(DuePayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeCashTransactions(userId: String): Flow<Pair<List<CashTransaction>, Int>> =
        observeCollection(userId, "cash_transactions") {
            it.toObject(CashTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeExpenses(userId: String): Flow<Pair<List<Expense>, Int>> =
        observeCollection(userId, "expenses") {
            it.toObject(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeStaff(userId: String): Flow<Pair<List<StaffMember>, Int>> =
        observeCollection(userId, "staff") {
            it.toObject(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeSuppliers(userId: String): Flow<Pair<List<Supplier>, Int>> =
        observeCollection(userId, "suppliers") {
            it.toObject(Supplier::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    // ---- Public Storefront Catalog (Readable without Sign-In; ZERO cost/customer/private data) ----
    private fun publicRoot() = db.collection("public_catalog").document("main")

    fun observePublicCategories(): Flow<List<Category>> = flow {
        emitAll(
            publicRoot().collection("categories")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.documents.mapNotNull {
                        it.toObject(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Public categories listener fallback to local cache: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    fun observePublicProducts(): Flow<List<Product>> = flow {
        emitAll(
            publicRoot().collection("products")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.documents.mapNotNull {
                        it.toObject(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Public products listener fallback to local cache: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    private fun buildPublicProductMap(
        name: String,
        categoryId: String,
        categoryName: String,
        subcategory: String,
        unit: String,
        sellingPrice: Double,
        stock: Double,
        lowStockThreshold: Double,
        priceEditable: Boolean,
        imageKey: String,
        imageUrl: String?,
        featured: Boolean,
        notes: String?,
        isCreate: Boolean
    ): Map<String, Any> {
        val validKey = if (imageKey in listOf("mobile", "electrical", "fan_wire", "stationery")) imageKey else "mobile"
        val map = mutableMapOf<String, Any?>(
            "name" to name.trim().take(160),
            "categoryId" to categoryId.ifBlank { CatalogSeedData.CAT_MOBILE_ID }.take(80),
            "categoryName" to categoryName.ifBlank { CatalogSeedData.CAT_MOBILE_NAME }.take(80),
            "subcategory" to subcategory.trim().take(80),
            "unit" to ProductUnit.normalize(unit),
            "sellingPrice" to sellingPrice.coerceAtLeast(0.0),
            "stock" to stock.coerceAtLeast(0.0),
            "lowStockThreshold" to lowStockThreshold.coerceAtLeast(0.0),
            "priceEditable" to priceEditable,
            "imageKey" to validKey,
            "imageUrl" to imageUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000),
            "featured" to featured,
            "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private suspend fun ensurePublicMeta(uid: String) {
        val metaRef = publicRoot().collection("meta").document("info")
        val snap = try { metaRef.get().await() } catch (_: Exception) { null }
        if (snap == null || !snap.exists()) {
            metaRef.set(
                mapOf(
                    "ownerUid" to uid,
                    "shopName" to SHOP_NAME_BN,
                    "phone" to SHOP_PHONE,
                    "address" to SHOP_ADDRESS,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun mirrorPublicCatalog(
        uid: String,
        categories: List<Category>,
        products: List<Product>
    ): Result<Unit> = try {
        val metaRef = publicRoot().collection("meta").document("info")
        val existingMeta = try { metaRef.get().await() } catch (_: Exception) { null }
        val metaExists = existingMeta?.exists() == true
        if (metaExists && existingMeta.getString("ownerUid") != uid) {
            return Result.success(Unit)
        }
        val existingCatIds = try {
            publicRoot().collection("categories").get().await().documents.map { it.id }.toSet()
        } catch (_: Exception) { emptySet() }
        val existingProdIds = try {
            publicRoot().collection("products").get().await().documents.map { it.id }.toSet()
        } catch (_: Exception) { emptySet() }

        val firstBatch = db.batch()
        if (!metaExists) {
            firstBatch.set(
                metaRef,
                mapOf(
                    "ownerUid" to uid,
                    "shopName" to SHOP_NAME_BN,
                    "phone" to SHOP_PHONE,
                    "address" to SHOP_ADDRESS,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        categories.forEach { cat ->
            val ref = publicRoot().collection("categories").document(cat.id)
            val data = mutableMapOf<String, Any>(
                "name" to cat.name.take(80),
                "discountPercent" to cat.discountPercent.coerceIn(0.0, 100.0),
                "imageKey" to if (cat.imageKey in listOf("mobile", "electrical", "fan_wire", "stationery")) cat.imageKey else "mobile",
                "subcategories" to cat.subcategories.take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cat.id in existingCatIds) firstBatch.update(ref, data)
            else {
                data["createdAt"] = FieldValue.serverTimestamp()
                firstBatch.set(ref, data)
            }
        }
        products.take(200).forEach { prod ->
            val ref = publicRoot().collection("products").document(prod.id)
            val isCreate = prod.id !in existingProdIds
            val data = buildPublicProductMap(
                prod.name, prod.categoryId, prod.categoryName, prod.subcategory,
                prod.unit, prod.sellingPrice, prod.stock, prod.lowStockThreshold,
                prod.priceEditable, prod.imageKey, prod.imageUrl, prod.featured, prod.notes,
                isCreate = isCreate
            )
            if (isCreate) firstBatch.set(ref, data) else firstBatch.update(ref, data)
        }
        firstBatch.commit().await()

        products.drop(200).chunked(200).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { prod ->
                val ref = publicRoot().collection("products").document(prod.id)
                val isCreate = prod.id !in existingProdIds
                val data = buildPublicProductMap(
                    prod.name, prod.categoryId, prod.categoryName, prod.subcategory,
                    prod.unit, prod.sellingPrice, prod.stock, prod.lowStockThreshold,
                    prod.priceEditable, prod.imageKey, prod.imageUrl, prod.featured, prod.notes,
                    isCreate = isCreate
                )
                if (isCreate) batch.set(ref, data) else batch.update(ref, data)
            }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Public catalog mirror skipped/queued: ${e.message}")
        Result.failure(e)
    }

    suspend fun pushLocalDataToCloud(userId: String, local: LocalShopData): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val settingsRef = userRoot(uid).collection("settings").document("shop")
        val existingSettings = try { settingsRef.get().await() } catch (_: Exception) { null }
        val settingsBatch = db.batch()
        if (existingSettings == null || !existingSettings.exists()) {
            settingsBatch.set(
                settingsRef,
                mapOf(
                    "shopName" to local.settings.shopName,
                    "phone" to local.settings.phone,
                    "address" to local.settings.address,
                    "pinHash" to local.settings.pinHash,
                    "pinSalt" to local.settings.pinSalt,
                    "defaultPrintSize" to local.settings.defaultPrintSize,
                    "catalogSeeded" to true,
                    "memoCounter" to local.settings.memoCounter,
                    "lowStockThreshold" to local.settings.lowStockThreshold,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            settingsBatch.update(
                settingsRef,
                mapOf(
                    "pinHash" to local.settings.pinHash,
                    "pinSalt" to local.settings.pinSalt,
                    "defaultPrintSize" to local.settings.defaultPrintSize,
                    "catalogSeeded" to true,
                    "memoCounter" to local.settings.memoCounter,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        settingsBatch.commit().await()

        val existingCatIds = userRoot(uid).collection("categories").get().await().documents.map { it.id }.toSet()
        if (local.categories.isNotEmpty()) {
            val b = db.batch()
            local.categories.forEach { cat ->
                val ref = userRoot(uid).collection("categories").document(cat.id)
                val data = mutableMapOf<String, Any>(
                    "name" to cat.name.take(80),
                    "discountPercent" to cat.discountPercent.coerceIn(0.0, 100.0),
                    "imageKey" to if (cat.imageKey in listOf("mobile", "electrical", "fan_wire", "stationery")) cat.imageKey else "mobile",
                    "subcategories" to cat.subcategories.take(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cat.id in existingCatIds) b.update(ref, data)
                else { data["createdAt"] = FieldValue.serverTimestamp(); b.set(ref, data) }
            }
            b.commit().await()
        }

        val existingProdIds = userRoot(uid).collection("products").get().await().documents.map { it.id }.toSet()
        local.products.chunked(200).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { p ->
                val ref = userRoot(uid).collection("products").document(p.id)
                val isCreate = p.id !in existingProdIds
                val map = mutableMapOf<String, Any?>(
                    "name" to p.name.take(160),
                    "categoryId" to p.categoryId.take(80),
                    "categoryName" to p.categoryName.take(80),
                    "subcategory" to p.subcategory.take(80),
                    "unit" to ProductUnit.normalize(p.unit),
                    "purchasePrice" to p.purchasePrice.coerceAtLeast(0.0),
                    "sellingPrice" to p.sellingPrice.coerceAtLeast(0.0),
                    "stock" to p.stock.coerceAtLeast(0.0),
                    "lowStockThreshold" to p.lowStockThreshold.coerceAtLeast(0.0),
                    "priceEditable" to p.priceEditable,
                    "imageKey" to if (p.imageKey in listOf("mobile", "electrical", "fan_wire", "stationery")) p.imageKey else "mobile",
                    "imageUrl" to p.imageUrl?.take(1000),
                    "localImagePath" to p.localImagePath?.take(500),
                    "featured" to p.featured,
                    "notes" to p.notes?.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
                @Suppress("UNCHECKED_CAST")
                val clean = map.filterValues { it != null } as Map<String, Any>
                if (isCreate) b.set(ref, clean) else b.update(ref, clean)
            }
            b.commit().await()
        }

        // Push offline-created customers, memos, due payments, cash txs, expenses, staff, suppliers
        val existingCustIds = userRoot(uid).collection("customers").get().await().documents.map { it.id }.toSet()
        local.customers.chunked(200).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { c ->
                val ref = userRoot(uid).collection("customers").document(c.id)
                val isCreate = c.id !in existingCustIds
                val map = mutableMapOf<String, Any?>(
                    "name" to c.name.take(120), "phone" to c.phone.take(30), "address" to c.address.take(240),
                    "totalPurchased" to c.totalPurchased.coerceAtLeast(0.0), "totalDue" to c.totalDue.coerceAtLeast(0.0),
                    "openingDue" to c.openingDue.coerceAtLeast(0.0),
                    "routeGroup" to c.routeGroup.take(100),
                    "lastDueDate" to c.lastDueDate, "lastMemoDate" to c.lastMemoDate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
                @Suppress("UNCHECKED_CAST")
                val clean = map.filterValues { it != null } as Map<String, Any>
                if (isCreate) b.set(ref, clean) else b.update(ref, clean)
            }
            b.commit().await()
        }

        val existingMemoIds = userRoot(uid).collection("memos").get().await().documents.map { it.id }.toSet()
        local.memos.filter { it.id !in existingMemoIds }.chunked(150).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { m ->
                val ref = userRoot(uid).collection("memos").document(m.id)
                val map = mutableMapOf<String, Any?>(
                    "memoNumber" to m.memoNumber, "dateStr" to m.dateStr, "customerId" to m.customerId,
                    "customerName" to m.customerName, "customerPhone" to m.customerPhone, "customerAddress" to m.customerAddress,
                    "customerRoute" to m.customerRoute.take(100),
                    "items" to m.items, "subtotal" to m.subtotal, "discount" to m.discount,
                    "totalAmount" to m.totalAmount, "paidAmount" to m.paidAmount, "dueAmount" to m.dueAmount,
                    "previousDueIncluded" to m.previousDueIncluded,
                    "previousDueAmount" to m.previousDueAmount.coerceAtLeast(0.0),
                    "grandTotalWithDue" to m.grandTotalWithDue.coerceAtLeast(0.0),
                    "paymentChannel" to m.paymentChannel, "dueDateStr" to m.dueDateStr,
                    "delivered" to m.delivered, "deliveredAt" to m.deliveredAt?.take(40),
                    "staffName" to m.staffName, "notes" to m.notes,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
                @Suppress("UNCHECKED_CAST")
                b.set(ref, map.filterValues { it != null } as Map<String, Any>)
            }
            b.commit().await()
        }

        val existingDpIds = userRoot(uid).collection("due_payments").get().await().documents.map { it.id }.toSet()
        local.duePayments.filter { it.id !in existingDpIds }.chunked(200).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { d ->
                val map = mutableMapOf<String, Any?>(
                    "customerId" to d.customerId, "customerName" to d.customerName, "customerPhone" to d.customerPhone,
                    "memoNumber" to d.memoNumber, "amount" to d.amount, "previousDue" to d.previousDue,
                    "remainingDue" to d.remainingDue, "paymentChannel" to d.paymentChannel, "dateStr" to d.dateStr,
                    "note" to d.note, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
                @Suppress("UNCHECKED_CAST")
                b.set(userRoot(uid).collection("due_payments").document(d.id), map.filterValues { it != null } as Map<String, Any>)
            }
            b.commit().await()
        }

        val existingTxIds = userRoot(uid).collection("cash_transactions").get().await().documents.map { it.id }.toSet()
        local.cashTransactions.filter { it.id !in existingTxIds }.chunked(200).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { t ->
                val map = mutableMapOf<String, Any?>(
                    "channel" to t.channel, "txType" to t.txType, "amount" to t.amount,
                    "targetChannel" to t.targetChannel, "referenceId" to t.referenceId,
                    "note" to t.note, "dateStr" to t.dateStr,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
                @Suppress("UNCHECKED_CAST")
                b.set(userRoot(uid).collection("cash_transactions").document(t.id), map.filterValues { it != null } as Map<String, Any>)
            }
            b.commit().await()
        }

        val existingExpIds = userRoot(uid).collection("expenses").get().await().documents.map { it.id }.toSet()
        local.expenses.filter { it.id !in existingExpIds }.chunked(200).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { e ->
                val map = mutableMapOf<String, Any?>(
                    "title" to e.title, "category" to e.category, "amount" to e.amount,
                    "paymentChannel" to e.paymentChannel, "dateStr" to e.dateStr, "note" to e.note,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
                @Suppress("UNCHECKED_CAST")
                b.set(userRoot(uid).collection("expenses").document(e.id), map.filterValues { it != null } as Map<String, Any>)
            }
            b.commit().await()
        }

        val existingStaffIds = userRoot(uid).collection("staff").get().await().documents.map { it.id }.toSet()
        local.staff.chunked(200).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { s ->
                val ref = userRoot(uid).collection("staff").document(s.id)
                val isCreate = s.id !in existingStaffIds
                val map = mutableMapOf<String, Any?>(
                    "name" to s.name, "role" to s.role, "phone" to s.phone,
                    "monthlySalary" to s.monthlySalary, "paidSalary" to s.paidSalary,
                    "memoCount" to s.memoCount, "lastPaidDate" to s.lastPaidDate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
                @Suppress("UNCHECKED_CAST")
                val clean = map.filterValues { it != null } as Map<String, Any>
                if (isCreate) b.set(ref, clean) else b.update(ref, clean)
            }
            b.commit().await()
        }

        val existingSupIds = userRoot(uid).collection("suppliers").get().await().documents.map { it.id }.toSet()
        local.suppliers.chunked(200).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { s ->
                val ref = userRoot(uid).collection("suppliers").document(s.id)
                val isCreate = s.id !in existingSupIds
                val map = mutableMapOf<String, Any?>(
                    "name" to s.name, "company" to s.company, "phone" to s.phone,
                    "totalPurchased" to s.totalPurchased, "totalPaid" to s.totalPaid,
                    "dueAmount" to s.dueAmount, "lastPurchaseDate" to s.lastPurchaseDate, "note" to s.note,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
                @Suppress("UNCHECKED_CAST")
                val clean = map.filterValues { it != null } as Map<String, Any>
                if (isCreate) b.set(ref, clean) else b.update(ref, clean)
            }
            b.commit().await()
        }

        mirrorPublicCatalog(uid, local.categories, local.products)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/sync")
        Result.failure(e)
    }

    suspend fun ensureSeeded(userId: String): Result<Unit> {
        val settingsPath = "users/$userId/settings/shop"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "User mismatch" }
            val settingsRef = userRoot(uid).collection("settings").document("shop")
            val existing = settingsRef.get().await()
            val alreadySeeded = existing.exists() && (existing.getBoolean("catalogSeeded") == true)
            if (alreadySeeded) return Result.success(Unit)

            // Batch 1: settings + categories + first batch of products
            val batch1 = db.batch()
            if (!existing.exists()) {
                val (pinHash, pinSalt) = PinHasher.defaultCredentials()
                batch1.set(
                    settingsRef,
                    mapOf(
                        "shopName" to SHOP_NAME_BN,
                        "phone" to SHOP_PHONE,
                        "address" to SHOP_ADDRESS,
                        "pinHash" to pinHash,
                        "pinSalt" to pinSalt,
                        "defaultPrintSize" to PrintSize.THERMAL_58.key,
                        "catalogSeeded" to true,
                        "memoCounter" to 0L,
                        "lowStockThreshold" to 20L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch1.update(
                    settingsRef,
                    mapOf(
                        "catalogSeeded" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            CatalogSeedData.categories.forEach { cat ->
                batch1.set(
                    userRoot(uid).collection("categories").document(cat.id),
                    mapOf(
                        "name" to cat.name,
                        "discountPercent" to cat.discountPercent,
                        "imageKey" to cat.imageKey,
                        "subcategories" to cat.subcategories,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            CatalogSeedData.products.forEach { prod ->
                val map = mutableMapOf<String, Any>(
                    "name" to prod.name,
                    "categoryId" to prod.categoryId,
                    "categoryName" to prod.categoryName,
                    "subcategory" to prod.subcategory,
                    "unit" to prod.unit,
                    "purchasePrice" to prod.purchasePrice,
                    "sellingPrice" to prod.sellingPrice,
                    "stock" to prod.stock,
                    "lowStockThreshold" to 20.0,
                    "priceEditable" to prod.priceEditable,
                    "imageKey" to prod.imageKey,
                    "featured" to prod.featured,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch1.set(userRoot(uid).collection("products").document(prod.id), map)
            }
            batch1.commit().await()
            val seededCats = CatalogSeedData.categories.map {
                Category(it.id, it.name, it.discountPercent, it.imageKey, it.subcategories)
            }
            val seededProds = CatalogSeedData.products.map {
                Product(it.id, it.name, it.categoryId, it.categoryName, it.subcategory, it.unit, it.purchasePrice, it.sellingPrice, it.stock, 20.0, it.priceEditable, it.imageKey, featured = it.featured)
            }
            mirrorPublicCatalog(uid, seededCats, seededProds)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, settingsPath)
            Result.failure(e)
        }
    }

    // ---- Settings & PIN ----
    suspend fun updateAdminPin(newPin: String): Result<Unit> = runMutation("settings/shop", OperationType.UPDATE) { uid ->
        require(newPin.length in 4..8 && newPin.all { it.isDigit() }) { "PIN অবশ্যই ৪-৮ সংখ্যার হতে হবে" }
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hashPin(newPin, salt)
        userRoot(uid).collection("settings").document("shop").update(
            mapOf(
                "pinHash" to hash,
                "pinSalt" to salt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun updateDefaultPrintSize(size: PrintSize): Result<Unit> = runMutation("settings/shop", OperationType.UPDATE) { uid ->
        userRoot(uid).collection("settings").document("shop").update(
            mapOf(
                "defaultPrintSize" to size.key,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // ---- Categories ----
    suspend fun saveCategory(
        existingId: String?,
        name: String,
        discountPercent: Double,
        imageKey: String,
        subcategories: List<String>
    ): Result<Unit> = runMutation("categories", OperationType.WRITE) { uid ->
        val cleanName = name.trim().take(80)
        require(cleanName.isNotBlank()) { "ক্যাটাগরির নাম লিখুন" }
        val cleanSubs = subcategories.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(30)
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newDocId("cat")
        val ref = userRoot(uid).collection("categories").document(docId)
        if (existingId.isNullOrBlank()) {
            ref.set(
                mapOf(
                    "name" to cleanName,
                    "discountPercent" to discountPercent.coerceIn(0.0, 100.0),
                    "imageKey" to imageKey,
                    "subcategories" to cleanSubs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.update(
                mapOf(
                    "name" to cleanName,
                    "discountPercent" to discountPercent.coerceIn(0.0, 100.0),
                    "imageKey" to imageKey,
                    "subcategories" to cleanSubs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        try {
            ensurePublicMeta(uid)
            val pubRef = publicRoot().collection("categories").document(docId)
            val pubData = mutableMapOf<String, Any>(
                "name" to cleanName,
                "discountPercent" to discountPercent.coerceIn(0.0, 100.0),
                "imageKey" to if (imageKey in listOf("mobile", "electrical", "fan_wire", "stationery")) imageKey else "mobile",
                "subcategories" to cleanSubs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingId.isNullOrBlank()) {
                pubData["createdAt"] = FieldValue.serverTimestamp()
                pubRef.set(pubData).await()
            } else {
                pubRef.update(pubData).await()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Public category mirror queued: ${e.message}")
        }
    }

    suspend fun updateCategoryWithProducts(
        categoryId: String,
        newName: String,
        discountPercent: Double,
        imageKey: String,
        subcategories: List<String>,
        affectedProducts: List<Product>
    ): Result<Unit> = runMutation("categories/$categoryId", OperationType.UPDATE) { uid ->
        val cleanName = newName.trim().take(80)
        require(cleanName.isNotBlank()) { "ক্যাটাগরির নাম লিখুন" }
        val cleanImg = if (imageKey in listOf("mobile", "electrical", "fan_wire", "stationery")) imageKey else "mobile"
        val cleanSubs = subcategories.map { it.trim().take(80) }.filter { it.isNotBlank() }.distinct().take(30)

        val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
        val catRef = userRoot(uid).collection("categories").document(categoryId)
        ops += { b ->
            b.update(
                catRef,
                mapOf(
                    "name" to cleanName,
                    "discountPercent" to discountPercent.coerceIn(0.0, 100.0),
                    "imageKey" to cleanImg,
                    "subcategories" to cleanSubs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        affectedProducts.forEach { prod ->
            val pRef = userRoot(uid).collection("products").document(prod.id)
            ops += { b ->
                b.update(
                    pRef,
                    mapOf(
                        "categoryName" to cleanName,
                        "subcategory" to prod.subcategory.trim().take(80),
                        "imageKey" to cleanImg,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
        ops.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { it(batch) }
            batch.commit().await()
        }

        try {
            ensurePublicMeta(uid)
            val pubOps = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            pubOps += { b ->
                b.update(
                    publicRoot().collection("categories").document(categoryId),
                    mapOf(
                        "name" to cleanName,
                        "discountPercent" to discountPercent.coerceIn(0.0, 100.0),
                        "imageKey" to cleanImg,
                        "subcategories" to cleanSubs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            affectedProducts.forEach { prod ->
                pubOps += { b ->
                    b.update(
                        publicRoot().collection("products").document(prod.id),
                        mapOf(
                            "categoryName" to cleanName,
                            "subcategory" to prod.subcategory.trim().take(80),
                            "imageKey" to cleanImg,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            pubOps.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { it(batch) }
                batch.commit().await()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Public category rename mirror queued: ${e.message}")
        }
    }

    suspend fun deleteCategoryWithReassign(
        deleteCategoryId: String,
        targetCategory: Category?,
        reassignedProducts: List<Product>
    ): Result<Unit> = runMutation("categories/$deleteCategoryId", OperationType.DELETE) { uid ->
        val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
        if (targetCategory != null) {
            val safeImg = if (targetCategory.imageKey in listOf("mobile", "electrical", "fan_wire", "stationery")) targetCategory.imageKey else "mobile"
            reassignedProducts.forEach { prod ->
                ops += { b ->
                    b.update(
                        userRoot(uid).collection("products").document(prod.id),
                        mapOf(
                            "categoryId" to targetCategory.id,
                            "categoryName" to targetCategory.name,
                            "imageKey" to safeImg,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
        }
        ops += { b -> b.delete(userRoot(uid).collection("categories").document(deleteCategoryId)) }
        ops.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { it(batch) }
            batch.commit().await()
        }

        try {
            ensurePublicMeta(uid)
            val pubOps = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            if (targetCategory != null) {
                val safeImg = if (targetCategory.imageKey in listOf("mobile", "electrical", "fan_wire", "stationery")) targetCategory.imageKey else "mobile"
                reassignedProducts.forEach { prod ->
                    pubOps += { b ->
                        b.update(
                            publicRoot().collection("products").document(prod.id),
                            mapOf(
                                "categoryId" to targetCategory.id,
                                "categoryName" to targetCategory.name,
                                "imageKey" to safeImg,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            pubOps += { b -> b.delete(publicRoot().collection("categories").document(deleteCategoryId)) }
            pubOps.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { it(batch) }
                batch.commit().await()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Public category delete mirror queued: ${e.message}")
        }
    }

    // ---- Products ----
    suspend fun saveProduct(
        existingId: String?,
        name: String,
        categoryId: String,
        categoryName: String,
        subcategory: String,
        unit: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stock: Double,
        lowStockThreshold: Double,
        priceEditable: Boolean,
        imageKey: String,
        imageUrl: String?,
        localImagePath: String?,
        featured: Boolean,
        notes: String?
    ): Result<Unit> = runMutation("products", OperationType.WRITE) { uid ->
        val cleanName = name.trim().take(160)
        require(cleanName.isNotBlank()) { "পণ্যের নাম লিখুন" }
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newDocId("prod")
        val ref = userRoot(uid).collection("products").document(docId)
        val cleanUnit = ProductUnit.normalize(unit)
        val base = mutableMapOf<String, Any?>(
            "name" to cleanName,
            "categoryId" to categoryId.ifBlank { CatalogSeedData.CAT_MOBILE_ID },
            "categoryName" to categoryName.ifBlank { CatalogSeedData.CAT_MOBILE_NAME },
            "subcategory" to subcategory.trim().take(80),
            "unit" to cleanUnit,
            "purchasePrice" to purchasePrice.coerceAtLeast(0.0),
            "sellingPrice" to sellingPrice.coerceAtLeast(0.0),
            "stock" to stock.coerceAtLeast(0.0),
            "lowStockThreshold" to lowStockThreshold.coerceAtLeast(0.0),
            "priceEditable" to priceEditable,
            "imageKey" to if (imageKey in listOf("mobile", "electrical", "fan_wire", "stationery")) imageKey else "mobile",
            "imageUrl" to imageUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000),
            "localImagePath" to localImagePath?.trim()?.takeIf { it.isNotBlank() }?.take(500),
            "featured" to featured,
            "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existingId.isNullOrBlank()) {
            base["createdAt"] = FieldValue.serverTimestamp()
            @Suppress("UNCHECKED_CAST")
            ref.set(base.filterValues { it != null } as Map<String, Any>).await()
        } else {
            @Suppress("UNCHECKED_CAST")
            ref.update(base.filterValues { it != null } as Map<String, Any>).await()
        }
        try {
            ensurePublicMeta(uid)
            val pubRef = publicRoot().collection("products").document(docId)
            val pubData = buildPublicProductMap(
                cleanName, categoryId, categoryName, subcategory, cleanUnit,
                sellingPrice, stock, lowStockThreshold, priceEditable,
                imageKey, imageUrl, featured, notes,
                isCreate = existingId.isNullOrBlank()
            )
            if (existingId.isNullOrBlank()) pubRef.set(pubData).await() else pubRef.update(pubData).await()
        } catch (e: Exception) {
            Log.w(TAG, "Public product mirror queued: ${e.message}")
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> =
        runMutation("products/$productId", OperationType.DELETE) { uid ->
            userRoot(uid).collection("products").document(productId).delete().await()
            try { publicRoot().collection("products").document(productId).delete().await() } catch (_: Exception) {}
        }

    suspend fun importBulkProducts(
        rows: List<BulkProductRow>,
        existingCategories: List<Category>
    ): Result<Int> = try {
        val uid = requireUserId()
        var imported = 0
        rows.chunked(200).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { row ->
                val cat = existingCategories.firstOrNull {
                    it.name.equals(row.categoryName, ignoreCase = true)
                }
                val catId = cat?.id ?: when {
                    row.categoryName.contains("ইলেক") || row.categoryName.contains("elect", true) -> CatalogSeedData.CAT_ELECTRICAL_ID
                    row.categoryName.contains("মনো") || row.categoryName.contains("স্টেশ", true) -> CatalogSeedData.CAT_STATIONERY_ID
                    else -> CatalogSeedData.CAT_MOBILE_ID
                }
                val catName = cat?.name ?: row.categoryName
                val imgKey = cat?.imageKey ?: when (catId) {
                    CatalogSeedData.CAT_ELECTRICAL_ID -> if (row.subcategory.contains("তার") || row.subcategory.contains("ফ্যান")) "fan_wire" else "electrical"
                    CatalogSeedData.CAT_STATIONERY_ID -> "stationery"
                    else -> "mobile"
                }
                val docId = newDocId("prod")
                val ref = userRoot(uid).collection("products").document(docId)
                batch.set(
                    ref,
                    mapOf(
                        "name" to row.name.take(160),
                        "categoryId" to catId,
                        "categoryName" to catName.take(80),
                        "subcategory" to row.subcategory.take(80),
                        "unit" to ProductUnit.normalize(row.unit),
                        "purchasePrice" to row.purchasePrice.coerceAtLeast(0.0),
                        "sellingPrice" to row.sellingPrice.coerceAtLeast(0.0),
                        "stock" to row.stock.coerceAtLeast(0.0),
                        "lowStockThreshold" to 20.0,
                        "priceEditable" to (row.sellingPrice == 0.0),
                        "imageKey" to imgKey,
                        "featured" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                imported++
            }
            batch.commit().await()
        }
        Result.success(imported)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "products/bulk")
        Result.failure(e)
    }

    // ---- Customers CRUD ----
    suspend fun saveCustomer(
        existingId: String?,
        name: String,
        phone: String,
        address: String,
        routeGroup: String,
        openingDue: Double,
        totalDue: Double,
        totalPurchased: Double,
        lastDueDate: String?
    ): Result<Unit> = runMutation("customers", OperationType.WRITE) { uid ->
        val cleanName = name.trim().take(120)
        require(cleanName.isNotBlank()) { "কাস্টমারের নাম লিখুন" }
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newDocId("cust")
        val ref = userRoot(uid).collection("customers").document(docId)
        val map = mutableMapOf<String, Any?>(
            "name" to cleanName,
            "phone" to phone.trim().take(30),
            "address" to address.trim().take(240),
            "routeGroup" to routeGroup.trim().take(100),
            "openingDue" to openingDue.coerceAtLeast(0.0),
            "totalDue" to totalDue.coerceAtLeast(0.0),
            "totalPurchased" to totalPurchased.coerceAtLeast(0.0),
            "lastDueDate" to lastDueDate?.takeIf { it.isNotBlank() }?.take(20),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existingId.isNullOrBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            @Suppress("UNCHECKED_CAST")
            ref.set(map.filterValues { it != null } as Map<String, Any>).await()
        } else {
            @Suppress("UNCHECKED_CAST")
            ref.update(map.filterValues { it != null } as Map<String, Any>).await()
        }
    }

    suspend fun deleteCustomer(customerId: String): Result<Unit> =
        runMutation("customers/$customerId", OperationType.DELETE) { uid ->
            userRoot(uid).collection("customers").document(customerId).delete().await()
        }

    // ---- Memos (Atomic stock deduction + customer auto-save + cashbox entry) ----
    suspend fun saveNewMemo(
        dateStr: String,
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        customerRoute: String,
        existingCustomer: Customer?,
        items: List<MemoItem>,
        discount: Double,
        paidAmount: Double,
        includePreviousDue: Boolean,
        paymentChannel: PaymentChannel,
        dueDateStr: String?,
        delivered: Boolean,
        deliveredAt: String?,
        staffName: String,
        notes: String?,
        nextMemoNumber: String,
        newMemoCounter: Long,
        productsById: Map<String, Product>,
        staffMember: StaffMember?
    ): Result<Memo> = try {
        val uid = requireUserId()
        require(customerName.isNotBlank()) { "কাস্টমারের নাম লিখুন" }
        require(items.isNotEmpty()) { "কমপক্ষে একটি পণ্য যোগ করুন" }

        val subtotal = items.sumOf { it.lineTotal }
        val cleanDiscount = discount.coerceIn(0.0, subtotal)
        val total = (subtotal - cleanDiscount).coerceAtLeast(0.0)
        val prevDue = (existingCustomer?.totalDue ?: 0.0).coerceAtLeast(0.0)
        val grandTotal = if (includePreviousDue) total + prevDue else total
        val cleanPaid = paidAmount.coerceIn(0.0, grandTotal)
        val due = (grandTotal - cleanPaid).coerceAtLeast(0.0)
        val newCustomerTotalDue = if (includePreviousDue) due else (prevDue + due)

        val memoId = newDocId("memo")
        val customerId = existingCustomer?.id?.takeIf { it.isNotBlank() } ?: newDocId("cust")
        val batch = db.batch()

        // 1. Auto-save / update customer
        val custRef = userRoot(uid).collection("customers").document(customerId)
        val cleanRoute = customerRoute.trim().ifBlank { existingCustomer?.routeGroup.orEmpty() }.take(100)
        val custMap = mutableMapOf<String, Any?>(
            "name" to customerName.trim().take(120),
            "phone" to customerPhone.trim().take(30),
            "address" to customerAddress.trim().take(240),
            "routeGroup" to cleanRoute,
            "openingDue" to (existingCustomer?.openingDue ?: 0.0).coerceAtLeast(0.0),
            "totalPurchased" to ((existingCustomer?.totalPurchased ?: 0.0) + total),
            "totalDue" to newCustomerTotalDue,
            "lastMemoDate" to dateStr,
            "lastDueDate" to if (newCustomerTotalDue > 0 && !dueDateStr.isNullOrBlank()) dueDateStr else existingCustomer?.lastDueDate,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existingCustomer == null) {
            custMap["createdAt"] = FieldValue.serverTimestamp()
            @Suppress("UNCHECKED_CAST")
            batch.set(custRef, custMap.filterValues { it != null } as Map<String, Any>)
        } else {
            @Suppress("UNCHECKED_CAST")
            batch.update(custRef, custMap.filterValues { it != null } as Map<String, Any>)
        }

        // 2. Save Memo
        val serializedItems = items.map { item ->
            mapOf(
                "productId" to item.productId,
                "name" to item.name,
                "unit" to item.unit,
                "qty" to item.qty,
                "price" to item.price,
                "purchasePrice" to item.purchasePrice,
                "lineTotal" to item.lineTotal,
                "manual" to item.manual
            )
        }
        val memoMap = mutableMapOf<String, Any?>(
            "memoNumber" to nextMemoNumber,
            "dateStr" to dateStr,
            "customerId" to customerId,
            "customerName" to customerName.trim().take(120),
            "customerPhone" to customerPhone.trim().take(30),
            "customerAddress" to customerAddress.trim().take(240),
            "customerRoute" to cleanRoute,
            "items" to serializedItems,
            "subtotal" to subtotal,
            "discount" to cleanDiscount,
            "totalAmount" to total,
            "paidAmount" to cleanPaid,
            "dueAmount" to due,
            "previousDueIncluded" to includePreviousDue,
            "previousDueAmount" to prevDue,
            "grandTotalWithDue" to (total + prevDue),
            "paymentChannel" to paymentChannel.key,
            "dueDateStr" to dueDateStr?.takeIf { due > 0 && it.isNotBlank() },
            "delivered" to delivered,
            "deliveredAt" to if (delivered) deliveredAt?.take(40) else null,
            "staffName" to staffName.ifBlank { "Admin" }.take(80),
            "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(500),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        batch.set(userRoot(uid).collection("memos").document(memoId), memoMap.filterValues { it != null } as Map<String, Any>)

        // 3. Auto-deduct product stock
        items.filter { !it.manual && it.productId.isNotBlank() }.forEach { item ->
            val product = productsById[item.productId]
            if (product != null) {
                val newStock = (product.stock - item.qty).coerceAtLeast(0.0)
                batch.update(
                    userRoot(uid).collection("products").document(product.id),
                    mapOf("stock" to newStock, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
        }

        // 4. Record cashbox entry if paid > 0
        if (cleanPaid > 0.0) {
            val txId = newDocId("tx")
            batch.set(
                userRoot(uid).collection("cash_transactions").document(txId),
                mapOf(
                    "channel" to paymentChannel.key,
                    "txType" to "in",
                    "amount" to cleanPaid,
                    "referenceId" to nextMemoNumber,
                    "note" to "মেমো $nextMemoNumber (${customerName.trim()})",
                    "dateStr" to dateStr,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        // 5. Update memoCounter & staff memoCount
        batch.update(
            userRoot(uid).collection("settings").document("shop"),
            mapOf("memoCounter" to newMemoCounter, "updatedAt" to FieldValue.serverTimestamp())
        )
        if (staffMember != null) {
            batch.update(
                userRoot(uid).collection("staff").document(staffMember.id),
                mapOf("memoCount" to (staffMember.memoCount + 1L), "updatedAt" to FieldValue.serverTimestamp())
            )
        }

        batch.commit().await()

        Result.success(
            Memo(
                id = memoId,
                memoNumber = nextMemoNumber,
                dateStr = dateStr,
                customerId = customerId,
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                customerAddress = customerAddress.trim(),
                customerRoute = cleanRoute,
                items = serializedItems,
                subtotal = subtotal,
                discount = cleanDiscount,
                totalAmount = total,
                paidAmount = cleanPaid,
                dueAmount = due,
                previousDueIncluded = includePreviousDue,
                previousDueAmount = prevDue,
                grandTotalWithDue = total + prevDue,
                paymentChannel = paymentChannel.key,
                dueDateStr = if (due > 0) dueDateStr else null,
                delivered = delivered,
                deliveredAt = if (delivered) deliveredAt else null,
                staffName = staffName.ifBlank { "Admin" },
                notes = notes
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "memos")
        Result.failure(e)
    }

    suspend fun toggleMemoDelivered(memo: Memo): Result<Unit> =
        runMutation("memos/${memo.id}", OperationType.UPDATE) { uid ->
            val nowDelivered = !memo.delivered
            val payload = mutableMapOf<String, Any>(
                "delivered" to nowDelivered,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (nowDelivered) payload["deliveredAt"] = Formatters.nowDateTimeStr()
            userRoot(uid).collection("memos").document(memo.id).update(payload).await()
        }

    /**
     * Marks an undelivered memo as delivered without double-deducting stock.
     * Optionally records a cash-on-delivery payment atomically into memo, customer due, and cashbox.
     */
    suspend fun markMemoDelivered(
        memo: Memo,
        deliveredAt: String,
        customer: Customer?,
        collectedNow: Double,
        channel: PaymentChannel,
        dateStr: String,
        note: String?
    ): Result<Unit> = runMutation("memos/${memo.id}", OperationType.UPDATE) { uid ->
        val cleanCollected = collectedNow.coerceIn(0.0, memo.dueAmount.coerceAtLeast(0.0))
        val newPaid = memo.paidAmount + cleanCollected
        val newDue = (memo.dueAmount - cleanCollected).coerceAtLeast(0.0)
        val batch = db.batch()

        val memoPayload = mutableMapOf<String, Any?>(
            "delivered" to true,
            "deliveredAt" to deliveredAt.take(40),
            "paidAmount" to newPaid,
            "dueAmount" to newDue,
            "paymentChannel" to if (cleanCollected > 0) channel.key else memo.paymentChannel,
            "notes" to (note?.trim()?.takeIf { it.isNotBlank() }?.take(500) ?: memo.notes),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        batch.update(
            userRoot(uid).collection("memos").document(memo.id),
            memoPayload.filterValues { it != null } as Map<String, Any>
        )

        if (cleanCollected > 0.0) {
            if (customer != null) {
                val prevCustDue = customer.totalDue
                val remCustDue = (prevCustDue - cleanCollected).coerceAtLeast(0.0)
                batch.update(
                    userRoot(uid).collection("customers").document(customer.id),
                    mapOf("totalDue" to remCustDue, "updatedAt" to FieldValue.serverTimestamp())
                )
                val payId = newDocId("dp")
                val payMap = mutableMapOf<String, Any?>(
                    "customerId" to customer.id,
                    "customerName" to customer.name,
                    "customerPhone" to customer.phone,
                    "memoNumber" to memo.memoNumber,
                    "amount" to cleanCollected,
                    "previousDue" to prevCustDue,
                    "remainingDue" to remCustDue,
                    "paymentChannel" to channel.key,
                    "dateStr" to dateStr,
                    "note" to (note?.takeIf { it.isNotBlank() } ?: "ডেলিভারি পেমেন্ট (${memo.memoNumber})"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                @Suppress("UNCHECKED_CAST")
                batch.set(
                    userRoot(uid).collection("due_payments").document(payId),
                    payMap.filterValues { it != null } as Map<String, Any>
                )
            }
            val txId = newDocId("tx")
            batch.set(
                userRoot(uid).collection("cash_transactions").document(txId),
                mapOf(
                    "channel" to channel.key,
                    "txType" to "in",
                    "amount" to cleanCollected,
                    "referenceId" to memo.memoNumber,
                    "note" to "ডেলিভারি আদায়: ${memo.memoNumber} (${memo.customerName})",
                    "dateStr" to dateStr,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    suspend fun updateMemoDetails(
        memo: Memo,
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        discount: Double,
        paidAmount: Double,
        paymentChannel: PaymentChannel,
        dueDateStr: String?,
        delivered: Boolean,
        notes: String?
    ): Result<Unit> = runMutation("memos/${memo.id}", OperationType.UPDATE) { uid ->
        val cleanDiscount = discount.coerceIn(0.0, memo.subtotal)
        val total = (memo.subtotal - cleanDiscount).coerceAtLeast(0.0)
        val cleanPaid = paidAmount.coerceIn(0.0, total)
        val due = (total - cleanPaid).coerceAtLeast(0.0)
        val payload = mutableMapOf<String, Any?>(
            "customerName" to customerName.trim().take(120),
            "customerPhone" to customerPhone.trim().take(30),
            "customerAddress" to customerAddress.trim().take(240),
            "discount" to cleanDiscount,
            "totalAmount" to total,
            "paidAmount" to cleanPaid,
            "dueAmount" to due,
            "paymentChannel" to paymentChannel.key,
            "dueDateStr" to dueDateStr?.takeIf { due > 0 && it.isNotBlank() },
            "delivered" to delivered,
            "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        userRoot(uid).collection("memos").document(memo.id)
            .update(payload.filterValues { it != null } as Map<String, Any>).await()
    }

    suspend fun updateMemoWithItems(
        oldMemo: Memo,
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        customerRoute: String,
        newItems: List<MemoItem>,
        discount: Double,
        paidAmount: Double,
        paymentChannel: PaymentChannel,
        dueDateStr: String?,
        notes: String?,
        productsById: Map<String, Product>,
        linkedCustomer: Customer?,
        dateStr: String
    ): Result<Memo> = try {
        val uid = requireUserId()
        require(newItems.isNotEmpty()) { "কমপক্ষে একটি পণ্য থাকতে হবে" }

        val subtotal = newItems.sumOf { it.lineTotal }
        val cleanDiscount = discount.coerceIn(0.0, subtotal)
        val newTotal = (subtotal - cleanDiscount).coerceAtLeast(0.0)
        val prevDue = if (oldMemo.previousDueIncluded) oldMemo.previousDueAmount else 0.0
        val grandTotal = newTotal + prevDue
        val cleanPaid = paidAmount.coerceIn(0.0, grandTotal)
        val newDue = (grandTotal - cleanPaid).coerceAtLeast(0.0)
        val cleanRoute = customerRoute.trim().ifBlank { oldMemo.customerRoute }.take(100)
        val serializedItems = newItems.map { item ->
            mapOf(
                "productId" to item.productId,
                "name" to item.name,
                "unit" to item.unit,
                "qty" to item.qty,
                "price" to item.price,
                "purchasePrice" to item.purchasePrice,
                "lineTotal" to item.lineTotal,
                "manual" to item.manual
            )
        }

        val batch = db.batch()
        val memoPayload = mutableMapOf<String, Any?>(
            "customerName" to customerName.trim().take(120),
            "customerPhone" to customerPhone.trim().take(30),
            "customerAddress" to customerAddress.trim().take(240),
            "customerRoute" to cleanRoute,
            "items" to serializedItems,
            "subtotal" to subtotal,
            "discount" to cleanDiscount,
            "totalAmount" to newTotal,
            "paidAmount" to cleanPaid,
            "dueAmount" to newDue,
            "grandTotalWithDue" to (newTotal + oldMemo.previousDueAmount),
            "paymentChannel" to paymentChannel.key,
            "dueDateStr" to dueDateStr?.takeIf { newDue > 0 && it.isNotBlank() },
            "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        batch.update(
            userRoot(uid).collection("memos").document(oldMemo.id),
            memoPayload.filterValues { it != null } as Map<String, Any>
        )

        // Stock delta reconciliation (return old qty, deduct new qty)
        val oldQtyByProd = oldMemo.parsedItems()
            .filter { !it.manual && it.productId.isNotBlank() }
            .groupBy { it.productId }
            .mapValues { (_, list) -> list.sumOf { it.qty } }
        val newQtyByProd = newItems
            .filter { !it.manual && it.productId.isNotBlank() }
            .groupBy { it.productId }
            .mapValues { (_, list) -> list.sumOf { it.qty } }
        (oldQtyByProd.keys + newQtyByProd.keys).forEach { pid ->
            val delta = (newQtyByProd[pid] ?: 0.0) - (oldQtyByProd[pid] ?: 0.0)
            val prod = productsById[pid]
            if (delta != 0.0 && prod != null) {
                val updatedStock = (prod.stock - delta).coerceAtLeast(0.0)
                batch.update(
                    userRoot(uid).collection("products").document(pid),
                    mapOf("stock" to updatedStock, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
        }

        // Update linked customer due/purchase/profile deltas
        if (linkedCustomer != null) {
            val purchaseDelta = newTotal - oldMemo.totalAmount
            val dueDelta = newDue - oldMemo.dueAmount
            val custUpdates = mutableMapOf<String, Any?>(
                "name" to customerName.trim().ifBlank { linkedCustomer.name }.take(120),
                "phone" to customerPhone.trim().ifBlank { linkedCustomer.phone }.take(30),
                "address" to customerAddress.trim().ifBlank { linkedCustomer.address }.take(240),
                "routeGroup" to cleanRoute.ifBlank { linkedCustomer.routeGroup }.take(100),
                "totalPurchased" to (linkedCustomer.totalPurchased + purchaseDelta).coerceAtLeast(0.0),
                "totalDue" to (linkedCustomer.totalDue + dueDelta).coerceAtLeast(0.0),
                "lastDueDate" to if (newDue > 0 && !dueDateStr.isNullOrBlank()) dueDateStr else linkedCustomer.lastDueDate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            batch.update(
                userRoot(uid).collection("customers").document(linkedCustomer.id),
                custUpdates.filterValues { it != null } as Map<String, Any>
            )
        }

        // Cashbox delta transaction if paid amount changed
        val paidDelta = cleanPaid - oldMemo.paidAmount
        if (kotlin.math.abs(paidDelta) > 0.01) {
            val txId = newDocId("tx")
            batch.set(
                userRoot(uid).collection("cash_transactions").document(txId),
                mapOf(
                    "channel" to paymentChannel.key,
                    "txType" to if (paidDelta > 0) "in" else "out",
                    "amount" to kotlin.math.abs(paidDelta),
                    "referenceId" to oldMemo.memoNumber,
                    "note" to "মেমো এডিট সমন্বয়: ${oldMemo.memoNumber} (${customerName.trim()})",
                    "dateStr" to dateStr,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        batch.commit().await()
        Result.success(
            oldMemo.copy(
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                customerAddress = customerAddress.trim(),
                customerRoute = cleanRoute,
                items = serializedItems,
                subtotal = subtotal,
                discount = cleanDiscount,
                totalAmount = newTotal,
                paidAmount = cleanPaid,
                dueAmount = newDue,
                grandTotalWithDue = newTotal + oldMemo.previousDueAmount,
                paymentChannel = paymentChannel.key,
                dueDateStr = if (newDue > 0) dueDateStr else null,
                notes = notes?.trim()?.takeIf { it.isNotBlank() }
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "memos/${oldMemo.id}")
        Result.failure(e)
    }

    suspend fun mergeDuplicateCustomers(
        mergedPrimary: Customer,
        duplicateIds: List<String>,
        relinkedMemoIds: List<String>,
        relinkedPaymentIds: List<String>
    ): Result<Unit> = runMutation("customers/merge", OperationType.WRITE) { uid ->
        val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
        val primaryMap = mutableMapOf<String, Any?>(
            "name" to mergedPrimary.name.take(120),
            "phone" to mergedPrimary.phone.take(30),
            "address" to mergedPrimary.address.take(240),
            "routeGroup" to mergedPrimary.routeGroup.take(100),
            "openingDue" to mergedPrimary.openingDue.coerceAtLeast(0.0),
            "totalPurchased" to mergedPrimary.totalPurchased.coerceAtLeast(0.0),
            "totalDue" to mergedPrimary.totalDue.coerceAtLeast(0.0),
            "lastDueDate" to mergedPrimary.lastDueDate?.takeIf { it.isNotBlank() },
            "lastMemoDate" to mergedPrimary.lastMemoDate?.takeIf { it.isNotBlank() },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ops += { b ->
            @Suppress("UNCHECKED_CAST")
            b.set(
                userRoot(uid).collection("customers").document(mergedPrimary.id),
                primaryMap.filterValues { it != null } as Map<String, Any>,
                com.google.firebase.firestore.SetOptions.merge()
            )
        }
        relinkedMemoIds.forEach { mId ->
            ops += { b ->
                b.update(
                    userRoot(uid).collection("memos").document(mId),
                    mapOf("customerId" to mergedPrimary.id, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
        }
        relinkedPaymentIds.forEach { dpId ->
            ops += { b ->
                b.update(
                    userRoot(uid).collection("due_payments").document(dpId),
                    mapOf("customerId" to mergedPrimary.id, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
        }
        duplicateIds.forEach { dupId ->
            ops += { b -> b.delete(userRoot(uid).collection("customers").document(dupId)) }
        }
        ops.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { it(batch) }
            batch.commit().await()
        }
    }

    suspend fun deleteMemo(memo: Memo): Result<Unit> =
        runMutation("memos/${memo.id}", OperationType.DELETE) { uid ->
            userRoot(uid).collection("memos").document(memo.id).delete().await()
        }

    // ---- Due Payment Collection ----
    suspend fun recordDuePayment(
        customer: Customer,
        amount: Double,
        channel: PaymentChannel,
        dateStr: String,
        memoNumber: String?,
        note: String?
    ): Result<Unit> = runMutation("due_payments", OperationType.CREATE) { uid ->
        require(amount > 0.0) { "বাকি জমার পরিমাণ ০ এর বেশি হতে হবে" }
        val prevDue = customer.totalDue
        val remaining = (prevDue - amount).coerceAtLeast(0.0)
        val batch = db.batch()
        val payId = newDocId("dp")
        val payMap = mutableMapOf<String, Any?>(
            "customerId" to customer.id,
            "customerName" to customer.name,
            "customerPhone" to customer.phone,
            "memoNumber" to memoNumber?.takeIf { it.isNotBlank() },
            "amount" to amount,
            "previousDue" to prevDue,
            "remainingDue" to remaining,
            "paymentChannel" to channel.key,
            "dateStr" to dateStr,
            "note" to note?.trim()?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        batch.set(userRoot(uid).collection("due_payments").document(payId), payMap.filterValues { it != null } as Map<String, Any>)

        batch.update(
            userRoot(uid).collection("customers").document(customer.id),
            mapOf("totalDue" to remaining, "updatedAt" to FieldValue.serverTimestamp())
        )

        val txId = newDocId("tx")
        batch.set(
            userRoot(uid).collection("cash_transactions").document(txId),
            mapOf(
                "channel" to channel.key,
                "txType" to "in",
                "amount" to amount,
                "referenceId" to payId,
                "note" to "বাকি আদায়: ${customer.name}",
                "dateStr" to dateStr,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    // ---- Cashbox Transactions ----
    suspend fun addCashTransaction(
        channel: PaymentChannel,
        txType: String,
        amount: Double,
        targetChannel: PaymentChannel?,
        note: String,
        dateStr: String
    ): Result<Unit> = runMutation("cash_transactions", OperationType.CREATE) { uid ->
        require(amount > 0.0) { "পরিমাণ ০ এর বেশি হতে হবে" }
        val txId = newDocId("tx")
        val payload = mutableMapOf<String, Any?>(
            "channel" to channel.key,
            "txType" to txType,
            "amount" to amount,
            "targetChannel" to if (txType == "transfer") targetChannel?.key else null,
            "note" to note.trim().ifBlank { if (txType == "transfer") "চ্যানেল ট্রান্সফার" else "ক্যাশ এন্ট্রি" }.take(300),
            "dateStr" to dateStr,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        userRoot(uid).collection("cash_transactions").document(txId)
            .set(payload.filterValues { it != null } as Map<String, Any>).await()
    }

    // ---- Expenses ----
    suspend fun addExpense(
        title: String,
        category: String,
        amount: Double,
        channel: PaymentChannel,
        dateStr: String,
        note: String?
    ): Result<Unit> = runMutation("expenses", OperationType.CREATE) { uid ->
        require(title.isNotBlank()) { "খরচের নাম লিখুন" }
        require(amount > 0.0) { "খরচের পরিমাণ ০ এর বেশি হতে হবে" }
        val batch = db.batch()
        val expId = newDocId("exp")
        val expMap = mutableMapOf<String, Any?>(
            "title" to title.trim().take(120),
            "category" to category.trim().ifBlank { "সাধারণ" }.take(60),
            "amount" to amount,
            "paymentChannel" to channel.key,
            "dateStr" to dateStr,
            "note" to note?.trim()?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        batch.set(userRoot(uid).collection("expenses").document(expId), expMap.filterValues { it != null } as Map<String, Any>)

        val txId = newDocId("tx")
        batch.set(
            userRoot(uid).collection("cash_transactions").document(txId),
            mapOf(
                "channel" to channel.key,
                "txType" to "out",
                "amount" to amount,
                "referenceId" to expId,
                "note" to "খরচ: ${title.trim()}",
                "dateStr" to dateStr,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> =
        runMutation("expenses/$expenseId", OperationType.DELETE) { uid ->
            val batch = db.batch()
            batch.delete(userRoot(uid).collection("expenses").document(expenseId))
            runCatching {
                val linked = userRoot(uid).collection("cash_transactions")
                    .whereEqualTo("referenceId", expenseId)
                    .get()
                    .await()
                linked.documents.forEach { batch.delete(it.reference) }
            }
            batch.commit().await()
        }

    // ---- Staff ----
    suspend fun saveStaff(
        existingId: String?,
        name: String,
        role: String,
        phone: String,
        monthlySalary: Double,
        paidSalary: Double,
        memoCount: Long
    ): Result<Unit> = runMutation("staff", OperationType.WRITE) { uid ->
        require(name.isNotBlank()) { "স্টাফের নাম লিখুন" }
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newDocId("staff")
        val ref = userRoot(uid).collection("staff").document(docId)
        val map = mutableMapOf<String, Any?>(
            "name" to name.trim().take(100),
            "role" to role.trim().ifBlank { "সেলসম্যান" }.take(60),
            "phone" to phone.trim().take(30),
            "monthlySalary" to monthlySalary.coerceAtLeast(0.0),
            "paidSalary" to paidSalary.coerceAtLeast(0.0),
            "memoCount" to memoCount.coerceAtLeast(0L),
            "lastPaidDate" to if (paidSalary > 0) Formatters.todayStr() else null,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existingId.isNullOrBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            @Suppress("UNCHECKED_CAST")
            ref.set(map.filterValues { it != null } as Map<String, Any>).await()
        } else {
            @Suppress("UNCHECKED_CAST")
            ref.update(map.filterValues { it != null } as Map<String, Any>).await()
        }
    }

    suspend fun payStaffBill(
        staffId: String,
        staffName: String,
        newPaidTotal: Double,
        billAmount: Double,
        channel: PaymentChannel,
        dateStr: String,
        note: String?,
        expenseId: String,
        cashTxId: String
    ): Result<Unit> = runMutation("staff/$staffId/pay", OperationType.WRITE) { uid ->
        require(billAmount > 0.0) { "বিলের পরিমাণ ০ এর বেশি হতে হবে" }
        val batch = db.batch()
        val staffRef = userRoot(uid).collection("staff").document(staffId)
        batch.update(
            staffRef,
            mapOf(
                "paidSalary" to newPaidTotal.coerceAtLeast(0.0),
                "lastPaidDate" to dateStr,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val title = if (note.isNullOrBlank()) "স্টাফ বিল/বেতন: ${staffName.trim()}" else "স্টাফ বিল: ${staffName.trim()} (${note.trim()})"
        val expMap = mutableMapOf<String, Any?>(
            "title" to title.take(120),
            "category" to "স্টাফ বিল/বেতন",
            "amount" to billAmount,
            "paymentChannel" to channel.key,
            "dateStr" to dateStr,
            "note" to note?.trim()?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        batch.set(
            userRoot(uid).collection("expenses").document(expenseId),
            expMap.filterValues { it != null } as Map<String, Any>
        )
        batch.set(
            userRoot(uid).collection("cash_transactions").document(cashTxId),
            mapOf(
                "channel" to channel.key,
                "txType" to "out",
                "amount" to billAmount,
                "referenceId" to expenseId,
                "note" to title.take(300),
                "dateStr" to dateStr,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun deleteStaff(staffId: String): Result<Unit> =
        runMutation("staff/$staffId", OperationType.DELETE) { uid ->
            userRoot(uid).collection("staff").document(staffId).delete().await()
        }

    // ---- Suppliers ----
    suspend fun saveSupplier(
        existingId: String?,
        name: String,
        company: String,
        phone: String,
        totalPurchased: Double,
        totalPaid: Double,
        dateStr: String,
        note: String?
    ): Result<Unit> = runMutation("suppliers", OperationType.WRITE) { uid ->
        require(name.isNotBlank()) { "সাপ্লায়ারের নাম লিখুন" }
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newDocId("sup")
        val due = (totalPurchased - totalPaid).coerceAtLeast(0.0)
        val ref = userRoot(uid).collection("suppliers").document(docId)
        val map = mutableMapOf<String, Any?>(
            "name" to name.trim().take(100),
            "company" to company.trim().take(100),
            "phone" to phone.trim().take(30),
            "totalPurchased" to totalPurchased.coerceAtLeast(0.0),
            "totalPaid" to totalPaid.coerceAtLeast(0.0),
            "dueAmount" to due,
            "lastPurchaseDate" to dateStr,
            "note" to note?.trim()?.takeIf { it.isNotBlank() }?.take(400),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existingId.isNullOrBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            @Suppress("UNCHECKED_CAST")
            ref.set(map.filterValues { it != null } as Map<String, Any>).await()
        } else {
            @Suppress("UNCHECKED_CAST")
            ref.update(map.filterValues { it != null } as Map<String, Any>).await()
        }
    }

    suspend fun deleteSupplier(supplierId: String): Result<Unit> =
        runMutation("suppliers/$supplierId", OperationType.DELETE) { uid ->
            userRoot(uid).collection("suppliers").document(supplierId).delete().await()
        }

    // ---- JSON Backup & Restore ----
    fun buildBackupJson(
        categories: List<Category>,
        products: List<Product>,
        customers: List<Customer>,
        memos: List<Memo>,
        duePayments: List<DuePayment>,
        cashTxs: List<CashTransaction>,
        expenses: List<Expense>,
        staff: List<StaffMember>,
        suppliers: List<Supplier>
    ): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("shop", SHOP_NAME_EN)
        root.put("exportedAt", Formatters.todayStr())

        root.put("categories", JSONArray(categories.map { c ->
            JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("discountPercent", c.discountPercent)
                put("imageKey", c.imageKey)
                put("subcategories", JSONArray(c.subcategories))
            }
        }))
        root.put("products", JSONArray(products.map { p ->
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
        root.put("customers", JSONArray(customers.map { c ->
            JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("phone", c.phone)
                put("address", c.address)
                put("totalPurchased", c.totalPurchased)
                put("totalDue", c.totalDue)
                c.lastDueDate?.let { put("lastDueDate", it) }
                c.lastMemoDate?.let { put("lastMemoDate", it) }
            }
        }))
        root.put("expenses", JSONArray(expenses.map { e ->
            JSONObject().apply {
                put("id", e.id)
                put("title", e.title)
                put("category", e.category)
                put("amount", e.amount)
                put("paymentChannel", e.paymentChannel)
                put("dateStr", e.dateStr)
            }
        }))
        root.put("staff", JSONArray(staff.map { s ->
            JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("role", s.role)
                put("phone", s.phone)
                put("monthlySalary", s.monthlySalary)
                put("paidSalary", s.paidSalary)
                put("memoCount", s.memoCount)
            }
        }))
        root.put("suppliers", JSONArray(suppliers.map { s ->
            JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("company", s.company)
                put("phone", s.phone)
                put("totalPurchased", s.totalPurchased)
                put("totalPaid", s.totalPaid)
                put("dueAmount", s.dueAmount)
                put("lastPurchaseDate", s.lastPurchaseDate)
            }
        }))
        root.put("memosCount", memos.size)
        root.put("duePaymentsCount", duePayments.size)
        root.put("cashTxCount", cashTxs.size)
        return root.toString(2)
    }

    suspend fun restoreFromBackupJson(jsonText: String): Result<Int> = runMutation("backup/restore", OperationType.WRITE) { uid ->
        val root = JSONObject(jsonText)
        var restored = 0
        val products = root.optJSONArray("products")
        if (products != null) {
            val existingProductIds = userRoot(uid).collection("products").get().await().documents.map { it.id }.toSet()
            val batch = db.batch()
            val limit = products.length().coerceAtMost(250)
            for (i in 0 until limit) {
                val obj = products.getJSONObject(i)
                val id = obj.optString("id").takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) } ?: newDocId("prod")
                val rawKey = obj.optString("imageKey")
                val validKey = if (rawKey in listOf("mobile", "electrical", "fan_wire", "stationery")) rawKey else "mobile"
                val map = mutableMapOf<String, Any?>(
                    "name" to obj.optString("name").ifBlank { "Item" }.take(160),
                    "categoryId" to obj.optString("categoryId").ifBlank { CatalogSeedData.CAT_MOBILE_ID }.take(80),
                    "categoryName" to obj.optString("categoryName").ifBlank { CatalogSeedData.CAT_MOBILE_NAME }.take(80),
                    "subcategory" to obj.optString("subcategory").take(80),
                    "unit" to ProductUnit.normalize(obj.optString("unit")),
                    "purchasePrice" to obj.optDouble("purchasePrice", 0.0).coerceAtLeast(0.0),
                    "sellingPrice" to obj.optDouble("sellingPrice", 0.0).coerceAtLeast(0.0),
                    "stock" to obj.optDouble("stock", 1000.0).coerceAtLeast(0.0),
                    "lowStockThreshold" to obj.optDouble("lowStockThreshold", 20.0).coerceAtLeast(0.0),
                    "priceEditable" to obj.optBoolean("priceEditable", false),
                    "imageKey" to validKey,
                    "featured" to obj.optBoolean("featured", false),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val ref = userRoot(uid).collection("products").document(id)
                if (id in existingProductIds) {
                    @Suppress("UNCHECKED_CAST")
                    batch.update(ref, map.filterValues { it != null } as Map<String, Any>)
                } else {
                    map["createdAt"] = FieldValue.serverTimestamp()
                    @Suppress("UNCHECKED_CAST")
                    batch.set(ref, map.filterValues { it != null } as Map<String, Any>)
                }
                restored++
            }
            batch.commit().await()
        }
        val customers = root.optJSONArray("customers")
        if (customers != null) {
            val existingCustomerIds = userRoot(uid).collection("customers").get().await().documents.map { it.id }.toSet()
            val batch = db.batch()
            val limit = customers.length().coerceAtMost(150)
            for (i in 0 until limit) {
                val obj = customers.getJSONObject(i)
                val id = obj.optString("id").takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) } ?: newDocId("cust")
                val map = mutableMapOf<String, Any?>(
                    "name" to obj.optString("name").ifBlank { "Customer" }.take(120),
                    "phone" to obj.optString("phone").take(30),
                    "address" to obj.optString("address").take(240),
                    "totalPurchased" to obj.optDouble("totalPurchased", 0.0).coerceAtLeast(0.0),
                    "totalDue" to obj.optDouble("totalDue", 0.0).coerceAtLeast(0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val ref = userRoot(uid).collection("customers").document(id)
                if (id in existingCustomerIds) {
                    @Suppress("UNCHECKED_CAST")
                    batch.update(ref, map.filterValues { it != null } as Map<String, Any>)
                } else {
                    map["createdAt"] = FieldValue.serverTimestamp()
                    @Suppress("UNCHECKED_CAST")
                    batch.set(ref, map.filterValues { it != null } as Map<String, Any>)
                }
                restored++
            }
            batch.commit().await()
        }
        restored
    }

    private suspend fun <T> runMutation(
        subPath: String,
        op: OperationType,
        block: suspend (String) -> T
    ): Result<T> {
        val uid = auth.currentUser?.uid
        val fullPath = "users/${uid ?: "unauthenticated"}/$subPath"
        return try {
            val activeUid = requireUserId()
            Result.success(block(activeUid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, fullPath)
            Result.failure(e)
        }
    }
}
