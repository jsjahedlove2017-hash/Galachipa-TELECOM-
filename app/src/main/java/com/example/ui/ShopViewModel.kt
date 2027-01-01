package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CashTransaction
import com.example.data.CatalogSeedData
import com.example.data.Category
import com.example.data.Customer
import com.example.data.DuePayment
import com.example.data.Expense
import com.example.data.LocalShopData
import com.example.data.LocalShopStore
import com.example.data.Memo
import com.example.data.MemoItem
import com.example.data.PaymentChannel
import com.example.data.PinHasher
import com.example.data.PrintSize
import com.example.data.Product
import com.example.data.ProductUnit
import com.example.data.ShopRepository
import com.example.data.ShopSettings
import com.example.data.StaffMember
import com.example.data.Supplier
import com.example.util.BulkDiscountRules
import com.example.util.BulkProductRow
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

enum class CloudSyncState {
    IDLE,
    SYNCING,
    SYNCED,
    FAILED
}

data class ShopSnapshot(
    val loaded: Boolean = true,
    val error: String? = null,
    val isCloudSignedIn: Boolean = false,
    val signedInEmail: String? = null,
    val syncingCloud: Boolean = false,
    val cloudSyncState: CloudSyncState = CloudSyncState.IDLE,
    val cloudSyncError: String? = null,
    val lastSyncedAt: String? = null,
    val authError: String? = null,
    val pendingLocalChanges: Int = 0,
    val settings: ShopSettings? = null,
    val categories: List<Category> = emptyList(),
    val products: List<Product> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val memos: List<Memo> = emptyList(),
    val duePayments: List<DuePayment> = emptyList(),
    val cashTransactions: List<CashTransaction> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val cartItems: List<MemoItem> = emptyList(),
    val routeGroups: List<String> = emptyList(),
    val pendingSyncCount: Int = 0
) {
    val cartItemCount: Int get() = cartItems.size
    val cartTotalAmount: Double get() = cartItems.sumOf { it.lineTotal }
    val allRouteGroups: List<String>
        get() = (routeGroups + customers.map { it.routeGroup.trim() }.filter { it.isNotBlank() }).distinct().sorted()
    val channelBalances: Map<PaymentChannel, Double>
        get() {
            val map = PaymentChannel.entries.associateWith { 0.0 }.toMutableMap()
            cashTransactions.forEach { tx ->
                val ch = PaymentChannel.fromKey(tx.channel)
                when (tx.txType) {
                    "in" -> map[ch] = (map[ch] ?: 0.0) + tx.amount
                    "out" -> map[ch] = (map[ch] ?: 0.0) - tx.amount
                    "transfer" -> {
                        map[ch] = (map[ch] ?: 0.0) - tx.amount
                        val target = PaymentChannel.fromKey(tx.targetChannel)
                        map[target] = (map[target] ?: 0.0) + tx.amount
                    }
                }
            }
            return map
        }

    val totalCash: Double get() = channelBalances.values.sum()
    val totalDue: Double get() = customers.sumOf { it.totalDue }
    val totalStockValueCost: Double get() = products.sumOf { it.stockValueAtCost }
    val totalStockValueSale: Double get() = products.sumOf { it.stockValueAtSale }
    val lowStockProducts: List<Product> get() = products.filter { it.lowStock }

    val stockValueByCategory: Map<String, Double>
        get() = products.groupBy { it.categoryName }.mapValues { (_, list) ->
            list.sumOf { it.stockValueAtCost }
        }

    val todayStr: String get() = Formatters.todayStr()
    val todayMemos: List<Memo> get() = memos.filter { it.dateStr == todayStr }
    val todayMemoCount: Int get() = todayMemos.size
    val todaySales: Double get() = todayMemos.sumOf { it.totalAmount }
    val todayPurchaseCost: Double
        get() = todayMemos.sumOf { m -> m.parsedItems().sumOf { it.purchasePrice * it.qty } }
    val todayCashCollected: Double
        get() = todayMemos.sumOf { it.paidAmount } +
            duePayments.filter { it.dateStr == todayStr }.sumOf { it.amount }
    val todayExpenses: Double get() = expenses.filter { it.dateStr == todayStr }.sumOf { it.amount }
    val weekExpenses: Double get() = expenses.filter { it.dateStr >= Formatters.daysAgoStr(6) }.sumOf { it.amount }
    val monthExpenses: Double get() = expenses.filter { Formatters.isSameMonth(it.dateStr, todayStr) }.sumOf { it.amount }
    val totalExpensesAll: Double get() = expenses.sumOf { it.amount }
    val todayGrossProfit: Double get() = todayMemos.sumOf { it.estimatedProfit }
    val todayNetProfit: Double get() = todayGrossProfit - todayExpenses
    val todayProfit: Double get() = todayNetProfit

    fun staffMemoCount(member: StaffMember): Long {
        val dynamicCount = memos.count { it.staffName.trim().equals(member.name.trim(), ignoreCase = true) }.toLong()
        return maxOf(member.memoCount, dynamicCount)
    }

    fun expenseBreakdown(target: List<Expense> = expenses): List<Pair<String, Double>> =
        target.groupBy { it.category.trim().ifBlank { "সাধারণ" } }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .toList()
            .sortedByDescending { it.second }

    val dueTodayCustomers: List<Customer>
        get() = customers.filter { it.totalDue > 0.0 && !it.lastDueDate.isNullOrBlank() && it.lastDueDate <= todayStr }

    val notificationBadgeCount: Int
        get() = dueTodayCustomers.size + pendingSyncCount + pendingLocalChanges

    val defaultPrintSize: PrintSize
        get() = PrintSize.fromKey(settings?.defaultPrintSize)
}

@OptIn(ExperimentalCoroutinesApi::class)
class ShopViewModel(
    private val repository: ShopRepository,
    private val localStore: LocalShopStore
) : ViewModel() {

    private val auth: FirebaseAuth = Firebase.auth
    private val _adminUnlocked = MutableStateFlow(false)
    val adminUnlocked: StateFlow<Boolean> = _adminUnlocked.asStateFlow()

    private val _toastEvent = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvent: SharedFlow<String> = _toastEvent.asSharedFlow()

    private val _lastSavedMemo = MutableStateFlow<Memo?>(null)
    val lastSavedMemo: StateFlow<Memo?> = _lastSavedMemo.asStateFlow()

    private val initialLocal = localStore.load()
    private val _snapshot = MutableStateFlow(
        initialLocal.toSnapshot(
            isSignedIn = auth.currentUser != null,
            email = auth.currentUser?.email,
            firestorePending = 0
        )
    )
    val snapshot: StateFlow<ShopSnapshot> = _snapshot.asStateFlow()

    private var currentLocal: LocalShopData = initialLocal
    private var cloudObserverJob: Job? = null
    private var publicObserverJob: Job? = null
    private var activeListenerMode: String? = null

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _snapshot.update {
            it.copy(
                isCloudSignedIn = user != null,
                signedInEmail = user?.email,
                authError = if (user != null) null else it.authError,
                cloudSyncState = if (user == null) CloudSyncState.IDLE else it.cloudSyncState,
                cloudSyncError = if (user == null) null else it.cloudSyncError
            )
        }
        if (user != null) {
            startAuthenticatedCloudSync(user.uid, user.email)
        } else {
            startPublicCatalogListener()
        }
    }

    init {
        auth.addAuthStateListener(authListener)
        // Fallback only if AuthStateListener has not already triggered synchronously on attach
        if (activeListenerMode == null) {
            val existingUser = auth.currentUser
            if (existingUser != null) {
                startAuthenticatedCloudSync(existingUser.uid, existingUser.email)
            } else {
                startPublicCatalogListener()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        auth.removeAuthStateListener(authListener)
        cloudObserverJob?.cancel()
        publicObserverJob?.cancel()
        activeListenerMode = null
        localStore.flushAndClose()
    }

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun friendlySyncError(error: Throwable?): String {
        val raw = error?.let { "${it::class.java.simpleName}: ${it.message.orEmpty()}" }.orEmpty().lowercase()
        return when {
            "permission_denied" in raw || "insufficient permissions" in raw ->
                "Firestore অনুমতি সমস্যা (SHA-1/Auth বা রুলস চেক করুন)"
            "unavailable" in raw || "network" in raw || "offline" in raw || "timeout" in raw || "unknownhost" in raw ->
                "নেটওয়ার্ক নেই — অনলাইনে এলেই অটো-সিঙ্ক হবে"
            "unauthenticated" in raw ->
                "সেশন শেষ হয়ে গেছে — আবার Google Sign-In করুন"
            error?.localizedMessage?.isNotBlank() == true ->
                error.localizedMessage.orEmpty()
            else ->
                "ক্লাউড সিঙ্ক ব্যর্থ হয়েছে (অফলাইন ডেটা সুরক্ষিত আছে)"
        }
    }

    fun setAuthError(message: String?) {
        _snapshot.update { it.copy(authError = message) }
    }

    private fun persistLocal(
        updated: LocalShopData,
        firestorePending: Int = _snapshot.value.pendingSyncCount,
        syncing: Boolean = _snapshot.value.syncingCloud,
        syncState: CloudSyncState = _snapshot.value.cloudSyncState,
        syncError: String? = _snapshot.value.cloudSyncError
    ) {
        currentLocal = updated
        val user = auth.currentUser
        _snapshot.value = updated.toSnapshot(
            isSignedIn = user != null,
            email = user?.email,
            firestorePending = firestorePending,
            syncing = syncing,
            syncState = syncState,
            syncError = syncError,
            authError = _snapshot.value.authError
        )
        localStore.saveAsync(updated)
    }

    private fun startPublicCatalogListener() {
        if (activeListenerMode == "public" && publicObserverJob?.isActive == true) return
        activeListenerMode = "public"
        cloudObserverJob?.cancel()
        cloudObserverJob = null
        publicObserverJob?.cancel()
        publicObserverJob = viewModelScope.launch {
            combine(
                repository.observePublicCategories(),
                repository.observePublicProducts()
            ) { pubCats, pubProds -> pubCats to pubProds }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w("ShopVM", "Public catalog offline fallback: ${error.message}")
                }
                .collect { (pubCats, pubProds) ->
                    // Do not overwrite unsynced offline admin edits on this device
                    if (currentLocal.pendingLocalChanges > 0) return@collect
                    if (pubCats.isEmpty() && pubProds.isEmpty()) return@collect

                    val mergedProds = if (pubProds.isNotEmpty()) {
                        val localCostById = currentLocal.products.associateBy { it.id }
                        pubProds.map { pub ->
                            val localMatch = localCostById[pub.id]
                            pub.copy(
                                purchasePrice = localMatch?.purchasePrice ?: pub.purchasePrice,
                                localImagePath = localMatch?.localImagePath
                            )
                        }
                    } else currentLocal.products

                    val updated = currentLocal.copy(
                        categories = if (pubCats.isNotEmpty()) pubCats else currentLocal.categories,
                        products = mergedProds
                    )
                    persistLocal(updated, firestorePending = 0)
                }
        }
    }

    private fun startAuthenticatedCloudSync(uid: String, email: String?) {
        val targetMode = "user:$uid"
        if (activeListenerMode == targetMode && cloudObserverJob?.isActive == true) return
        activeListenerMode = targetMode
        publicObserverJob?.cancel()
        publicObserverJob = null
        cloudObserverJob?.cancel()
        cloudObserverJob = viewModelScope.launch {
            _snapshot.update {
                it.copy(
                    syncingCloud = true,
                    cloudSyncState = CloudSyncState.SYNCING,
                    cloudSyncError = null,
                    isCloudSignedIn = true,
                    signedInEmail = email,
                    authError = null
                )
            }
            var initialSyncFailed = false
            try {
                if (currentLocal.pendingLocalChanges > 0) {
                    val pushRes = repository.pushLocalDataToCloud(uid, currentLocal)
                    if (pushRes.isSuccess) {
                        val syncedAt = Formatters.nowDateTimeStr()
                        persistLocal(
                            currentLocal.copy(
                                pendingLocalChanges = 0,
                                lastSyncedUid = uid,
                                lastSyncedAt = syncedAt
                            ),
                            syncing = false,
                            syncState = CloudSyncState.SYNCED,
                            syncError = null
                        )
                        _toastEvent.tryEmit("পেন্ডিং ডেটা ক্লাউডে অটো-সিঙ্ক সম্পন্ন হয়েছে")
                    } else {
                        initialSyncFailed = true
                        val errMsg = friendlySyncError(pushRes.exceptionOrNull())
                        _snapshot.update {
                            it.copy(
                                syncingCloud = false,
                                cloudSyncState = CloudSyncState.FAILED,
                                cloudSyncError = errMsg
                            )
                        }
                    }
                } else {
                    val seedRes = repository.ensureSeeded(uid)
                    if (seedRes.isFailure) {
                        initialSyncFailed = true
                        val errMsg = friendlySyncError(seedRes.exceptionOrNull())
                        _snapshot.update {
                            it.copy(
                                syncingCloud = false,
                                cloudSyncState = CloudSyncState.FAILED,
                                cloudSyncError = errMsg
                            )
                        }
                    } else {
                        if (currentLocal.lastSyncedUid != uid) {
                            repository.mirrorPublicCatalog(uid, currentLocal.categories, currentLocal.products)
                        }
                        val syncedAt = Formatters.nowDateTimeStr()
                        persistLocal(
                            currentLocal.copy(lastSyncedUid = uid, lastSyncedAt = syncedAt),
                            syncing = false,
                            syncState = CloudSyncState.SYNCED,
                            syncError = null
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                initialSyncFailed = true
                Log.w("ShopVM", "Initial cloud sync deferred (offline?): ${e.message}")
                _snapshot.update {
                    it.copy(
                        syncingCloud = false,
                        cloudSyncState = CloudSyncState.FAILED,
                        cloudSyncError = friendlySyncError(e)
                    )
                }
            } finally {
                if (!initialSyncFailed && _snapshot.value.syncingCloud) {
                    _snapshot.update {
                        it.copy(
                            syncingCloud = false,
                            cloudSyncState = if (it.cloudSyncState == CloudSyncState.SYNCING) CloudSyncState.SYNCED else it.cloudSyncState
                        )
                    }
                }
            }

            val streamA = combine(
                repository.observeSettings(uid),
                repository.observeCategories(uid),
                repository.observeProducts(uid),
                repository.observeCustomers(uid),
                repository.observeMemos(uid)
            ) { settings, cats, prods, custs, memos ->
                Tuple5(settings, cats, prods, custs, memos)
            }

            val streamB = combine(
                repository.observeDuePayments(uid),
                repository.observeCashTransactions(uid),
                repository.observeExpenses(uid),
                repository.observeStaff(uid),
                repository.observeSuppliers(uid)
            ) { dps, txs, exps, staff, sups ->
                Tuple5(dps, txs, exps, staff, sups)
            }

            combine(streamA, streamB) { a, b ->
                val pending = a.second.second + a.third.second + a.fourth.second + a.fifth.second +
                    b.first.second + b.second.second + b.third.second + b.fourth.second + b.fifth.second
                val syncedNow = if (pending == 0 && currentLocal.pendingLocalChanges == 0) {
                    Formatters.nowDateTimeStr()
                } else {
                    currentLocal.lastSyncedAt
                }
                val merged = currentLocal.copy(
                    settings = a.first ?: currentLocal.settings,
                    categories = a.second.first.ifEmpty { currentLocal.categories },
                    products = a.third.first.ifEmpty { currentLocal.products },
                    customers = a.fourth.first,
                    memos = a.fifth.first,
                    duePayments = b.first.first,
                    cashTransactions = b.second.first,
                    expenses = b.third.first,
                    staff = b.fourth.first,
                    suppliers = b.fifth.first,
                    lastSyncedUid = uid,
                    lastSyncedAt = syncedNow
                )
                merged to pending
            }.catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w("ShopVM", "Cloud listener keeping local offline cache: ${error.message}")
                _snapshot.update {
                    it.copy(
                        syncingCloud = false,
                        cloudSyncState = CloudSyncState.FAILED,
                        cloudSyncError = friendlySyncError(fsErr ?: error)
                    )
                }
            }.collect { (merged, pending) ->
                val nextState = when {
                    _snapshot.value.syncingCloud -> CloudSyncState.SYNCING
                    pending == 0 && merged.pendingLocalChanges == 0 -> CloudSyncState.SYNCED
                    initialSyncFailed && merged.pendingLocalChanges > 0 -> CloudSyncState.FAILED
                    else -> _snapshot.value.cloudSyncState
                }
                val nextError = if (nextState == CloudSyncState.SYNCED) null else _snapshot.value.cloudSyncError
                persistLocal(
                    merged,
                    firestorePending = pending,
                    syncState = nextState,
                    syncError = nextError
                )
            }
        }
    }

    fun onGoogleSignInCompleted() {
        val user = auth.currentUser ?: return
        _snapshot.update {
            it.copy(
                isCloudSignedIn = true,
                signedInEmail = user.email,
                authError = null,
                cloudSyncState = CloudSyncState.SYNCING,
                cloudSyncError = null,
                syncingCloud = true
            )
        }
        _toastEvent.tryEmit("লগইন সফল: ${user.email ?: "Google"} • অটো-সিঙ্ক শুরু হয়েছে")
        startAuthenticatedCloudSync(user.uid, user.email)
    }

    fun onSignedOut(lockAdminPanel: Boolean = false) {
        if (lockAdminPanel) {
            _adminUnlocked.value = false
        }
        activeListenerMode = null
        cloudObserverJob?.cancel()
        cloudObserverJob = null
        _snapshot.update {
            it.copy(
                isCloudSignedIn = false,
                signedInEmail = null,
                syncingCloud = false,
                cloudSyncState = CloudSyncState.IDLE,
                cloudSyncError = null,
                authError = null,
                pendingSyncCount = 0
            )
        }
        startPublicCatalogListener()
        _toastEvent.tryEmit("লগ আউট সম্পন্ন হয়েছে — অন্য অ্যাকাউন্টে সাইন-ইন করতে পারবেন")
    }

    fun syncNow() {
        val user = auth.currentUser
        if (user == null) {
            _toastEvent.tryEmit("ক্লাউড সিঙ্কের জন্য Google Sign-In করুন")
            return
        }
        if (_snapshot.value.syncingCloud) return
        viewModelScope.launch {
            _snapshot.update {
                it.copy(
                    syncingCloud = true,
                    cloudSyncState = CloudSyncState.SYNCING,
                    cloudSyncError = null
                )
            }
            val res = repository.pushLocalDataToCloud(user.uid, currentLocal)
            res.onSuccess {
                val syncedAt = Formatters.nowDateTimeStr()
                persistLocal(
                    currentLocal.copy(
                        pendingLocalChanges = 0,
                        lastSyncedUid = user.uid,
                        lastSyncedAt = syncedAt
                    ),
                    syncing = false,
                    syncState = CloudSyncState.SYNCED,
                    syncError = null
                )
                _toastEvent.tryEmit("সব ডেটা ও পাবলিক ক্যাটালগ ক্লাউডে সিঙ্ক সম্পন্ন হয়েছে")
            }.onFailure { err ->
                val errMsg = friendlySyncError(err)
                _snapshot.update {
                    it.copy(
                        syncingCloud = false,
                        cloudSyncState = CloudSyncState.FAILED,
                        cloudSyncError = errMsg
                    )
                }
                _toastEvent.tryEmit("সিঙ্ক ব্যর্থ: $errMsg")
            }
        }
    }

    // ---- Instant Local PIN Verification (no server wait, no error toast on success) ----
    fun verifyAdminPin(pin: String): Boolean {
        val s = currentLocal.settings
        val ok = PinHasher.verify(pin, s.pinHash, s.pinSalt)
        if (ok) {
            _adminUnlocked.value = true
        }
        return ok
    }

    fun lockAdmin() {
        _adminUnlocked.value = false
    }

    fun changeAdminPin(newPin: String) {
        if (newPin.length !in 4..8 || !newPin.all { it.isDigit() }) {
            _toastEvent.tryEmit("PIN অবশ্যই ৪-৮ সংখ্যার হতে হবে")
            return
        }
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hashPin(newPin, salt)
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                settings = currentLocal.settings.copy(pinHash = hash, pinSalt = salt),
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("অ্যাডমিন PIN সফলভাবে পরিবর্তন হয়েছে")
        if (signedIn) {
            viewModelScope.launch {
                repository.updateAdminPin(newPin)
            }
        }
    }

    fun setDefaultPrintSize(size: PrintSize) {
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                settings = currentLocal.settings.copy(defaultPrintSize = size.key),
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("ডিফল্ট প্রিন্ট সাইজ ${size.label} সেট হয়েছে")
        if (signedIn) {
            viewModelScope.launch { repository.updateDefaultPrintSize(size) }
        }
    }

    fun saveCategory(
        existingId: String?,
        name: String,
        discountPercent: Double,
        imageKey: String,
        subcategories: List<String>,
        subcategoryRenames: Map<String, String> = emptyMap()
    ) {
        val cleanName = name.trim().take(80)
        if (cleanName.isBlank()) return
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newId("cat")
        val cleanImg = if (imageKey in listOf("mobile", "electrical", "fan_wire", "stationery")) imageKey else "mobile"
        val cleanSubs = subcategories.map { it.trim().take(80) }.filter { it.isNotBlank() }.distinct().take(30)
        val cat = Category(docId, cleanName, discountPercent.coerceIn(0.0, 100.0), cleanImg, cleanSubs)
        val updatedCats = if (existingId.isNullOrBlank()) currentLocal.categories + cat
        else currentLocal.categories.map { if (it.id == docId) cat else it }

        val affectedProducts = mutableListOf<Product>()
        val updatedProds = if (!existingId.isNullOrBlank()) {
            currentLocal.products.map { p ->
                if (p.categoryId == docId) {
                    val renamedSub = subcategoryRenames[p.subcategory] ?: p.subcategory
                    val changed = p.categoryName != cleanName || p.subcategory != renamedSub || p.imageKey != cleanImg
                    if (changed) {
                        val np = p.copy(categoryName = cleanName, subcategory = renamedSub, imageKey = cleanImg)
                        affectedProducts += np
                        np
                    } else p
                } else p
            }
        } else currentLocal.products

        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                categories = updatedCats,
                products = updatedProds,
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit(if (existingId.isNullOrBlank()) "নতুন ক্যাটাগরি যোগ হয়েছে" else "ক্যাটাগরি ও সাব-ক্যাটাগরি আপডেট হয়েছে")
        if (signedIn) {
            viewModelScope.launch {
                if (existingId.isNullOrBlank()) {
                    repository.saveCategory(null, cleanName, discountPercent, cleanImg, cleanSubs)
                } else {
                    repository.updateCategoryWithProducts(docId, cleanName, discountPercent, cleanImg, cleanSubs, affectedProducts)
                }
            }
        }
    }

    fun deleteCategory(categoryToDelete: Category, reassignTarget: Category?) {
        val affectedCount = currentLocal.products.count { it.categoryId == categoryToDelete.id }
        if (affectedCount > 0 && reassignTarget == null) {
            _toastEvent.tryEmit("পণ্যগুলো স্থানান্তরের জন্য অন্য একটি ক্যাটাগরি নির্বাচন করুন")
            return
        }
        val safeImg = reassignTarget?.imageKey?.takeIf {
            it in listOf("mobile", "electrical", "fan_wire", "stationery")
        } ?: "mobile"
        val reassigned = mutableListOf<Product>()
        val updatedProds = if (reassignTarget != null) {
            currentLocal.products.map { p ->
                if (p.categoryId == categoryToDelete.id) {
                    val np = p.copy(
                        categoryId = reassignTarget.id,
                        categoryName = reassignTarget.name,
                        imageKey = safeImg
                    )
                    reassigned += np
                    np
                } else p
            }
        } else currentLocal.products

        val updatedCats = currentLocal.categories.filterNot { it.id == categoryToDelete.id }
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                categories = updatedCats,
                products = updatedProds,
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit(
            if (reassigned.isNotEmpty() && reassignTarget != null)
                "'${categoryToDelete.name}' ডিলিট হয়েছে • ${reassigned.size} টি পণ্য '${reassignTarget.name}'-এ সরানো হয়েছে"
            else
                "'${categoryToDelete.name}' ডিলিট হয়েছে"
        )
        if (signedIn) {
            viewModelScope.launch {
                repository.deleteCategoryWithReassign(categoryToDelete.id, reassignTarget, reassigned)
            }
        }
    }

    fun saveProduct(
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
    ) {
        val cleanName = name.trim().take(160)
        if (cleanName.isBlank()) return
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newId("prod")
        val cleanUnit = ProductUnit.normalize(unit)
        val prod = Product(
            id = docId,
            name = cleanName,
            categoryId = categoryId.ifBlank { CatalogSeedData.CAT_MOBILE_ID },
            categoryName = categoryName.ifBlank { CatalogSeedData.CAT_MOBILE_NAME },
            subcategory = subcategory.trim().take(80),
            unit = cleanUnit,
            purchasePrice = purchasePrice.coerceAtLeast(0.0),
            sellingPrice = sellingPrice.coerceAtLeast(0.0),
            stock = stock.coerceAtLeast(0.0),
            lowStockThreshold = lowStockThreshold.coerceAtLeast(0.0),
            priceEditable = priceEditable,
            imageKey = if (imageKey in listOf("mobile", "electrical", "fan_wire", "stationery")) imageKey else "mobile",
            imageUrl = imageUrl?.trim()?.takeIf { it.isNotBlank() },
            localImagePath = localImagePath?.trim()?.takeIf { it.isNotBlank() },
            featured = featured,
            notes = notes?.trim()?.takeIf { it.isNotBlank() }
        )
        val updatedProds = if (existingId.isNullOrBlank()) currentLocal.products + prod
        else currentLocal.products.map { if (it.id == docId) prod else it }
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                products = updatedProds,
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit(if (existingId.isNullOrBlank()) "নতুন পণ্য যুক্ত হয়েছে" else "পণ্য আপডেট হয়েছে")
        if (signedIn) {
            viewModelScope.launch {
                repository.saveProduct(
                    existingId, cleanName, categoryId, categoryName, subcategory, cleanUnit,
                    purchasePrice, sellingPrice, stock, lowStockThreshold, priceEditable,
                    imageKey, imageUrl, localImagePath, featured, notes
                )
            }
        }
    }

    fun deleteProduct(productId: String) {
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                products = currentLocal.products.filterNot { it.id == productId },
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("পণ্য ডিলিট হয়েছে")
        if (signedIn) {
            viewModelScope.launch { repository.deleteProduct(productId) }
        }
    }

    fun retryPendingCloudSync() {
        viewModelScope.launch {
            val uid = auth.currentUser?.uid ?: return@launch
            if (currentLocal.pendingLocalChanges <= 0) return@launch
            if (_snapshot.value.syncingCloud) return@launch
            _snapshot.update {
                it.copy(
                    syncingCloud = true,
                    cloudSyncState = CloudSyncState.SYNCING,
                    cloudSyncError = null
                )
            }
            try {
                val res = repository.pushLocalDataToCloud(uid, currentLocal)
                if (res.isSuccess) {
                    val syncedAt = Formatters.nowDateTimeStr()
                    persistLocal(
                        currentLocal.copy(
                            pendingLocalChanges = 0,
                            lastSyncedUid = uid,
                            lastSyncedAt = syncedAt
                        ),
                        syncing = false,
                        syncState = CloudSyncState.SYNCED,
                        syncError = null
                    )
                } else {
                    _snapshot.update {
                        it.copy(
                            syncingCloud = false,
                            cloudSyncState = CloudSyncState.FAILED,
                            cloudSyncError = friendlySyncError(res.exceptionOrNull())
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("ShopVM", "Silent background sync deferred: ${e.message}")
                _snapshot.update {
                    it.copy(
                        syncingCloud = false,
                        cloudSyncState = CloudSyncState.FAILED,
                        cloudSyncError = friendlySyncError(e)
                    )
                }
            }
        }
    }

    fun importBulkProducts(rows: List<BulkProductRow>, autoCalcMissingPurchase: Boolean = true) {
        if (rows.isEmpty()) return
        val cats = currentLocal.categories
        var autoCalculatedCount = 0
        val newProducts = rows.map { row ->
            val cat = cats.firstOrNull { it.name.equals(row.categoryName, ignoreCase = true) }
            val catId = cat?.id ?: when {
                row.categoryName.contains("ইলেক") || row.categoryName.contains("elect", true) -> CatalogSeedData.CAT_ELECTRICAL_ID
                row.categoryName.contains("মনো") || row.categoryName.contains("স্টেশ", true) -> CatalogSeedData.CAT_STATIONERY_ID
                else -> CatalogSeedData.CAT_MOBILE_ID
            }
            val imgKey = cat?.imageKey ?: when (catId) {
                CatalogSeedData.CAT_ELECTRICAL_ID -> if (row.subcategory.contains("তার") || row.subcategory.contains("ফ্যান")) "fan_wire" else "electrical"
                CatalogSeedData.CAT_STATIONERY_ID -> "stationery"
                else -> "mobile"
            }
            val selling = row.sellingPrice.coerceAtLeast(0.0)
            val shouldAutoCalc = autoCalcMissingPurchase &&
                (row.purchasePriceMissing || row.purchasePrice <= 0.0) &&
                selling > 0.0
            val purchase = if (shouldAutoCalc) {
                val disc = row.discountPercent
                    ?: BulkDiscountRules.defaultDiscountPercent(cat?.name ?: row.categoryName, row.subcategory, cats)
                autoCalculatedCount++
                BulkDiscountRules.calculatePurchasePrice(selling, disc)
            } else {
                row.purchasePrice.coerceAtLeast(0.0)
            }
            Product(
                id = newId("prod"),
                name = row.name.take(160),
                categoryId = catId,
                categoryName = (cat?.name ?: row.categoryName).take(80),
                subcategory = row.subcategory.take(80),
                unit = ProductUnit.normalize(row.unit),
                purchasePrice = purchase,
                sellingPrice = selling,
                stock = row.stock.coerceAtLeast(0.0),
                lowStockThreshold = 20.0,
                priceEditable = (selling == 0.0),
                imageKey = imgKey
            )
        }
        val uid = auth.currentUser?.uid
        val updatedLocal = currentLocal.copy(
            products = currentLocal.products + newProducts,
            pendingLocalChanges = currentLocal.pendingLocalChanges + 1
        )
        persistLocal(updatedLocal)
        val suffix = if (autoCalculatedCount > 0) " ($autoCalculatedCount টির ক্রয়মূল্য অটো-হিসাব)" else ""
        _toastEvent.tryEmit("${newProducts.size} টি পণ্য ইনভেন্টরিতে যুক্ত হয়েছে$suffix")
        if (uid != null) {
            viewModelScope.launch {
                val res = repository.pushLocalDataToCloud(uid, updatedLocal)
                if (res.isSuccess) {
                    persistLocal(currentLocal.copy(pendingLocalChanges = 0, lastSyncedUid = uid))
                }
            }
        }
    }

    // ---- Persistent Multi-Item Draft Cart (NO auto-redirect!) ----
    fun addToCart(product: Product, qty: Double = 1.0) {
        val addQty = qty.coerceAtLeast(1.0)
        val mutable = currentLocal.cartItems.toMutableList()
        val existingIdx = mutable.indexOfFirst { !it.manual && it.productId == product.id }
        if (existingIdx >= 0) {
            val cur = mutable[existingIdx]
            val nq = cur.qty + addQty
            mutable[existingIdx] = cur.copy(qty = nq, lineTotal = nq * cur.price)
        } else {
            mutable.add(
                MemoItem(
                    productId = product.id,
                    name = product.name,
                    unit = product.unit,
                    qty = addQty,
                    price = product.sellingPrice,
                    purchasePrice = product.purchasePrice,
                    lineTotal = addQty * product.sellingPrice,
                    manual = false
                )
            )
        }
        persistLocal(currentLocal.copy(cartItems = mutable))
        _toastEvent.tryEmit("${product.name} (${Formatters.qty(addQty)} ${product.unit}) কার্টে যোগ হয়েছে")
    }

    fun addManualCartItem(item: MemoItem) {
        persistLocal(currentLocal.copy(cartItems = currentLocal.cartItems + item))
    }

    fun updateCartItem(index: Int, updated: MemoItem) {
        val list = currentLocal.cartItems.toMutableList()
        if (index in list.indices) {
            list[index] = updated
            persistLocal(currentLocal.copy(cartItems = list))
        }
    }

    fun removeCartItem(index: Int) {
        val list = currentLocal.cartItems.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            persistLocal(currentLocal.copy(cartItems = list))
        }
    }

    fun clearCart() {
        persistLocal(currentLocal.copy(cartItems = emptyList()))
    }

    // ---- Customers & Route Groups Hub ----
    fun addRouteGroup(groupName: String) {
        val clean = groupName.trim().take(100)
        if (clean.isBlank()) return
        if (clean !in currentLocal.routeGroups) {
            persistLocal(currentLocal.copy(routeGroups = (currentLocal.routeGroups + clean).distinct()))
            _toastEvent.tryEmit("রুট/এলাকা '$clean' যুক্ত হয়েছে")
        }
    }

    fun findDuplicateCustomerCount(): Int {
        return currentLocal.customers
            .filter { Formatters.canonicalPhone(it.phone).length >= 6 }
            .groupBy { Formatters.canonicalPhone(it.phone) }
            .values
            .filter { it.size > 1 }
            .sumOf { it.size - 1 }
    }

    fun mergeDuplicateCustomers() {
        val groups = currentLocal.customers
            .filter { Formatters.canonicalPhone(it.phone).length >= 6 }
            .groupBy { Formatters.canonicalPhone(it.phone) }
            .values
            .filter { it.size > 1 }
        if (groups.isEmpty()) {
            _toastEvent.tryEmit("কোনো ডুপ্লিকেট কাস্টমার পাওয়া যায়নি")
            return
        }

        val updatedCustomersMap = currentLocal.customers.associateBy { it.id }.toMutableMap()
        var updatedMemos = currentLocal.memos
        var updatedPayments = currentLocal.duePayments
        val cloudMergeJobs = mutableListOf<Triple<Customer, List<String>, Pair<List<String>, List<String>>>>()
        var mergedCount = 0

        groups.forEach { group ->
            // Prefer customer with most linked memos, then highest purchase
            val memoCountById = updatedMemos.groupingBy { it.customerId }.eachCount()
            val sorted = group.sortedWith(
                compareByDescending<Customer> { memoCountById[it.id] ?: 0 }
                    .thenByDescending { it.totalPurchased }
                    .thenByDescending { it.totalDue }
            )
            val primary = sorted.first()
            val duplicates = sorted.drop(1)
            val dupIds = duplicates.map { it.id }.toSet()
            mergedCount += duplicates.size

            val canonPhone = Formatters.canonicalPhone(primary.phone)
            val merged = primary.copy(
                name = group.firstOrNull { it.name.isNotBlank() }?.name ?: primary.name,
                phone = canonPhone.ifBlank { primary.phone },
                address = group.map { it.address }.firstOrNull { it.isNotBlank() } ?: primary.address,
                routeGroup = group.map { it.routeGroup }.firstOrNull { it.isNotBlank() } ?: primary.routeGroup,
                openingDue = group.sumOf { it.openingDue.coerceAtLeast(0.0) },
                totalPurchased = group.sumOf { it.totalPurchased.coerceAtLeast(0.0) },
                totalDue = group.sumOf { it.totalDue.coerceAtLeast(0.0) },
                lastDueDate = group.mapNotNull { it.lastDueDate?.takeIf { d -> d.isNotBlank() } }.maxOrNull(),
                lastMemoDate = group.mapNotNull { it.lastMemoDate?.takeIf { d -> d.isNotBlank() } }.maxOrNull()
            )
            updatedCustomersMap[primary.id] = merged
            dupIds.forEach { updatedCustomersMap.remove(it) }

            val relinkedMemoIds = mutableListOf<String>()
            updatedMemos = updatedMemos.map { m ->
                if (m.customerId in dupIds) {
                    relinkedMemoIds += m.id
                    m.copy(
                        customerId = primary.id,
                        customerPhone = merged.phone,
                        customerRoute = m.customerRoute.ifBlank { merged.routeGroup }
                    )
                } else m
            }
            val relinkedPaymentIds = mutableListOf<String>()
            updatedPayments = updatedPayments.map { dp ->
                if (dp.customerId in dupIds) {
                    relinkedPaymentIds += dp.id
                    dp.copy(customerId = primary.id, customerPhone = merged.phone)
                } else dp
            }
            cloudMergeJobs += Triple(merged, dupIds.toList(), relinkedMemoIds to relinkedPaymentIds)
        }

        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                customers = updatedCustomersMap.values.toList(),
                memos = updatedMemos,
                duePayments = updatedPayments,
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("$mergedCount টি ডুপ্লিকেট কাস্টমার একত্রিত (মার্জ) করা হয়েছে")
        if (signedIn) {
            viewModelScope.launch {
                cloudMergeJobs.forEach { (mergedPrimary, dupIds, relinked) ->
                    repository.mergeDuplicateCustomers(mergedPrimary, dupIds, relinked.first, relinked.second)
                }
            }
        }
    }

    fun saveCustomer(
        existingId: String?,
        name: String,
        phone: String,
        address: String,
        routeGroup: String,
        openingDue: Double,
        totalDue: Double,
        lastDueDate: String?
    ) {
        val cleanName = name.trim().take(120)
        if (cleanName.isBlank()) return
        val canonPhone = Formatters.canonicalPhone(phone)
        val storedPhone = if (canonPhone.length >= 6) canonPhone.take(30) else phone.trim().take(30)

        // Prevent duplicate customer creation on the same normalized phone number
        val phoneMatch = if (canonPhone.length >= 6) {
            currentLocal.customers.firstOrNull {
                Formatters.canonicalPhone(it.phone) == canonPhone && it.id != existingId
            }
        } else null

        if (!existingId.isNullOrBlank() && phoneMatch != null) {
            _toastEvent.tryEmit("এই মোবাইল নম্বরটি আগে থেকেই '${phoneMatch.name}'-এর নামে রয়েছে!")
            return
        }

        val targetExisting = if (!existingId.isNullOrBlank()) {
            currentLocal.customers.firstOrNull { it.id == existingId }
        } else {
            phoneMatch
        }

        val docId = targetExisting?.id ?: newId("cust")
        val cleanRoute = routeGroup.trim().ifBlank { targetExisting?.routeGroup.orEmpty() }.take(100)
        val cleanAddress = address.trim().ifBlank { targetExisting?.address.orEmpty() }.take(240)
        val mergedDue = if (existingId.isNullOrBlank() && phoneMatch != null) {
            // Updating existing customer found by phone: keep higher/entered due safely
            if (totalDue > 0.0) totalDue else phoneMatch.totalDue
        } else {
            totalDue.coerceAtLeast(0.0)
        }
        val mergedOpening = if (existingId.isNullOrBlank() && phoneMatch != null) {
            if (openingDue > 0.0) openingDue else phoneMatch.openingDue
        } else {
            openingDue.coerceAtLeast(0.0)
        }

        val customer = Customer(
            id = docId,
            name = cleanName,
            phone = storedPhone,
            address = cleanAddress,
            totalPurchased = targetExisting?.totalPurchased ?: 0.0,
            totalDue = mergedDue,
            openingDue = mergedOpening,
            routeGroup = cleanRoute,
            lastDueDate = lastDueDate?.takeIf { it.isNotBlank() } ?: targetExisting?.lastDueDate,
            lastMemoDate = targetExisting?.lastMemoDate
        )
        val list = if (targetExisting == null) currentLocal.customers + customer
        else currentLocal.customers.map { if (it.id == docId) customer else it }
        val routes = if (cleanRoute.isNotBlank()) (currentLocal.routeGroups + cleanRoute).distinct() else currentLocal.routeGroups
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                customers = list,
                routeGroups = routes,
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit(
            when {
                targetExisting == null -> "নতুন কাস্টমার যুক্ত হয়েছে"
                existingId.isNullOrBlank() && phoneMatch != null -> "এই নম্বর আগে থেকেই ছিল — '${cleanName}' আপডেট হয়েছে"
                else -> "কাস্টমার তথ্য আপডেট হয়েছে"
            }
        )
        if (signedIn) {
            viewModelScope.launch {
                repository.saveCustomer(
                    targetExisting?.id, cleanName, storedPhone, cleanAddress, cleanRoute,
                    mergedOpening, mergedDue, customer.totalPurchased, customer.lastDueDate
                )
            }
        }
    }

    fun deleteCustomer(customerId: String) {
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                customers = currentLocal.customers.filterNot { it.id == customerId },
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("কাস্টমার ডিলিট হয়েছে")
        if (signedIn) viewModelScope.launch { repository.deleteCustomer(customerId) }
    }

    fun saveMemo(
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
        staffName: String,
        notes: String?,
        onSaved: (Memo) -> Unit
    ) {
        if (customerName.isBlank() || items.isEmpty()) return
        // Enforce unique customer by canonical phone number even if dropdown wasn't tapped
        val canonPhone = Formatters.canonicalPhone(customerPhone)
        val storedPhone = if (canonPhone.length >= 6) canonPhone.take(30) else customerPhone.trim().take(30)
        val resolvedCustomer = existingCustomer ?: if (canonPhone.length >= 6) {
            currentLocal.customers.firstOrNull { Formatters.canonicalPhone(it.phone) == canonPhone }
        } else null

        val signedIn = auth.currentUser != null && _adminUnlocked.value
        val nextCounter = currentLocal.settings.memoCounter + 1L
        val memoNumber = "GM-%04d".format(nextCounter)
        val subtotal = items.sumOf { it.lineTotal }
        val cleanDiscount = discount.coerceIn(0.0, subtotal)
        val total = (subtotal - cleanDiscount).coerceAtLeast(0.0)
        val prevDue = (resolvedCustomer?.totalDue ?: 0.0).coerceAtLeast(0.0)
        val grandTotal = if (includePreviousDue) total + prevDue else total
        val cleanPaid = paidAmount.coerceIn(0.0, grandTotal)
        val due = (grandTotal - cleanPaid).coerceAtLeast(0.0)
        val cleanRoute = customerRoute.trim().ifBlank { resolvedCustomer?.routeGroup.orEmpty() }.take(100)
        val cleanAddress = customerAddress.trim().ifBlank { resolvedCustomer?.address.orEmpty() }.take(240)
        val deliveredAt = if (delivered) Formatters.nowDateTimeStr() else null

        val memoId = newId("memo")
        val custId = resolvedCustomer?.id?.takeIf { it.isNotBlank() } ?: newId("cust")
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
        val memo = Memo(
            id = memoId,
            memoNumber = memoNumber,
            dateStr = dateStr,
            customerId = custId,
            customerName = customerName.trim(),
            customerPhone = storedPhone,
            customerAddress = cleanAddress,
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
            deliveredAt = deliveredAt,
            staffName = staffName.ifBlank { "Admin" },
            notes = notes
        )

        val productsById = currentLocal.products.associateBy { it.id }
        val matchedStaff = currentLocal.staff.firstOrNull { it.name.equals(staffName, ignoreCase = true) }

        if (signedIn) {
            viewModelScope.launch {
                val res = repository.saveNewMemo(
                    dateStr, customerName, storedPhone, cleanAddress, cleanRoute, resolvedCustomer,
                    items, discount, paidAmount, includePreviousDue, paymentChannel, dueDateStr,
                    delivered, deliveredAt, staffName, notes, memoNumber, nextCounter, productsById, matchedStaff
                )
                res.onSuccess { savedMemo ->
                    val routes = if (cleanRoute.isNotBlank()) (currentLocal.routeGroups + cleanRoute).distinct() else currentLocal.routeGroups
                    persistLocal(currentLocal.copy(cartItems = emptyList(), routeGroups = routes))
                    val uid = auth.currentUser?.uid
                    if (uid != null) {
                        val deducted = currentLocal.products.map { p ->
                            val sold = items.filter { !it.manual && it.productId == p.id }.sumOf { it.qty }
                            if (sold > 0) p.copy(stock = (p.stock - sold).coerceAtLeast(0.0)) else p
                        }
                        viewModelScope.launch { repository.mirrorPublicCatalog(uid, currentLocal.categories, deducted) }
                    }
                    _lastSavedMemo.value = savedMemo
                    _toastEvent.tryEmit("মেমো $memoNumber সংরক্ষণ হয়েছে")
                    onSaved(savedMemo)
                }.onFailure {
                    applyMemoLocally(memo, custId, resolvedCustomer, cleanRoute, total, cleanPaid, prevDue, due, includePreviousDue, dateStr, dueDateStr, paymentChannel, items, nextCounter, matchedStaff)
                    _lastSavedMemo.value = memo
                    _toastEvent.tryEmit("মেমো $memoNumber লোকালি সেভ হয়েছে (সিঙ্ক বাকি)")
                    onSaved(memo)
                }
            }
        } else {
            applyMemoLocally(memo, custId, resolvedCustomer, cleanRoute, total, cleanPaid, prevDue, due, includePreviousDue, dateStr, dueDateStr, paymentChannel, items, nextCounter, matchedStaff)
            _lastSavedMemo.value = memo
            _toastEvent.tryEmit(if (_adminUnlocked.value) "মেমো $memoNumber লোকালি সংরক্ষণ হয়েছে" else "অর্ডার মেমো $memoNumber তৈরি হয়েছে")
            onSaved(memo)
        }
    }

    private fun applyMemoLocally(
        memo: Memo,
        custId: String,
        existingCustomer: Customer?,
        customerRoute: String,
        total: Double,
        cleanPaid: Double,
        prevDue: Double,
        due: Double,
        includePreviousDue: Boolean,
        dateStr: String,
        dueDateStr: String?,
        paymentChannel: PaymentChannel,
        items: List<MemoItem>,
        nextCounter: Long,
        matchedStaff: StaffMember?
    ) {
        val newCustomerTotalDue = if (includePreviousDue) due else (prevDue + due)
        val cleanRoute = customerRoute.trim().ifBlank { existingCustomer?.routeGroup.orEmpty() }
        val updatedCustomer = Customer(
            id = custId,
            name = memo.customerName,
            phone = memo.customerPhone,
            address = memo.customerAddress,
            totalPurchased = (existingCustomer?.totalPurchased ?: 0.0) + total,
            totalDue = newCustomerTotalDue,
            openingDue = existingCustomer?.openingDue ?: 0.0,
            routeGroup = cleanRoute,
            lastDueDate = if (newCustomerTotalDue > 0 && !dueDateStr.isNullOrBlank()) dueDateStr else existingCustomer?.lastDueDate,
            lastMemoDate = dateStr
        )
        val updatedCustomers = if (existingCustomer == null) currentLocal.customers + updatedCustomer
        else currentLocal.customers.map { if (it.id == custId) updatedCustomer else it }
        val routes = if (cleanRoute.isNotBlank()) (currentLocal.routeGroups + cleanRoute).distinct() else currentLocal.routeGroups

        val updatedProducts = currentLocal.products.map { p ->
            val sold = items.filter { !it.manual && it.productId == p.id }.sumOf { it.qty }
            if (sold > 0) p.copy(stock = (p.stock - sold).coerceAtLeast(0.0)) else p
        }
        val updatedTxs = if (cleanPaid > 0) {
            currentLocal.cashTransactions + CashTransaction(
                id = newId("tx"),
                channel = paymentChannel.key,
                txType = "in",
                amount = cleanPaid,
                referenceId = memo.memoNumber,
                note = "মেমো ${memo.memoNumber} (${memo.customerName})",
                dateStr = dateStr
            )
        } else currentLocal.cashTransactions
        val updatedStaff = if (matchedStaff != null) {
            currentLocal.staff.map { if (it.id == matchedStaff.id) it.copy(memoCount = it.memoCount + 1L) else it }
        } else currentLocal.staff

        persistLocal(
            currentLocal.copy(
                settings = currentLocal.settings.copy(memoCounter = nextCounter),
                products = updatedProducts,
                customers = updatedCustomers,
                memos = currentLocal.memos + memo,
                cashTransactions = updatedTxs,
                staff = updatedStaff,
                cartItems = emptyList(),
                routeGroups = routes,
                pendingLocalChanges = currentLocal.pendingLocalChanges + 1
            )
        )
    }

    fun clearLastSavedMemo() {
        _lastSavedMemo.value = null
    }

    fun toggleMemoDelivered(memo: Memo) {
        val nowDelivered = !memo.delivered
        val deliveredAt = if (nowDelivered) Formatters.nowDateTimeStr() else null
        val updated = currentLocal.memos.map {
            if (it.id == memo.id) it.copy(delivered = nowDelivered, deliveredAt = deliveredAt ?: it.deliveredAt) else it
        }
        val signedIn = auth.currentUser != null
        persistLocal(currentLocal.copy(memos = updated, pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1))
        _toastEvent.tryEmit(if (memo.delivered) "আনডেলিভারি মার্ক হয়েছে" else "ডেলিভারি সম্পন্ন মার্ক হয়েছে")
        if (signedIn) viewModelScope.launch { repository.toggleMemoDelivered(memo) }
    }

    fun markMemoDelivered(
        memo: Memo,
        collectedNow: Double = 0.0,
        channel: PaymentChannel = PaymentChannel.CASH,
        note: String? = null
    ) {
        val deliveredAt = Formatters.nowDateTimeStr()
        val today = Formatters.todayStr()
        val cleanCollected = collectedNow.coerceIn(0.0, memo.dueAmount.coerceAtLeast(0.0))
        val newPaid = memo.paidAmount + cleanCollected
        val newDue = (memo.dueAmount - cleanCollected).coerceAtLeast(0.0)
        val matchedCust = currentLocal.customers.firstOrNull { it.id == memo.customerId }
            ?: currentLocal.customers.firstOrNull {
                memo.customerPhone.isNotBlank() && Formatters.normalizePhone(it.phone) == Formatters.normalizePhone(memo.customerPhone)
            }

        val updatedMemos = currentLocal.memos.map {
            if (it.id == memo.id) {
                it.copy(
                    delivered = true,
                    deliveredAt = deliveredAt,
                    paidAmount = newPaid,
                    dueAmount = newDue,
                    paymentChannel = if (cleanCollected > 0) channel.key else it.paymentChannel,
                    notes = note?.trim()?.takeIf { n -> n.isNotBlank() } ?: it.notes
                )
            } else it
        }
        val updatedCusts = if (cleanCollected > 0 && matchedCust != null) {
            currentLocal.customers.map {
                if (it.id == matchedCust.id) it.copy(totalDue = (it.totalDue - cleanCollected).coerceAtLeast(0.0)) else it
            }
        } else currentLocal.customers
        val updatedDps = if (cleanCollected > 0 && matchedCust != null) {
            currentLocal.duePayments + DuePayment(
                id = newId("dp"),
                customerId = matchedCust.id,
                customerName = matchedCust.name,
                customerPhone = matchedCust.phone,
                memoNumber = memo.memoNumber,
                amount = cleanCollected,
                previousDue = matchedCust.totalDue,
                remainingDue = (matchedCust.totalDue - cleanCollected).coerceAtLeast(0.0),
                paymentChannel = channel.key,
                dateStr = today,
                note = note?.takeIf { it.isNotBlank() } ?: "ডেলিভারি পেমেন্ট (${memo.memoNumber})"
            )
        } else currentLocal.duePayments
        val updatedTxs = if (cleanCollected > 0) {
            currentLocal.cashTransactions + CashTransaction(
                id = newId("tx"),
                channel = channel.key,
                txType = "in",
                amount = cleanCollected,
                referenceId = memo.memoNumber,
                note = "ডেলিভারি আদায়: ${memo.memoNumber} (${memo.customerName})",
                dateStr = today
            )
        } else currentLocal.cashTransactions

        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                memos = updatedMemos,
                customers = updatedCusts,
                duePayments = updatedDps,
                cashTransactions = updatedTxs,
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit(
            if (cleanCollected > 0) "মেমো ${memo.memoNumber} ডেলিভারি ও ${Formatters.taka(cleanCollected)} জমা হয়েছে"
            else "মেমো ${memo.memoNumber} ডেলিভারি সম্পন্ন ($deliveredAt)"
        )
        if (signedIn) {
            viewModelScope.launch {
                repository.markMemoDelivered(memo, deliveredAt, matchedCust, cleanCollected, channel, today, note)
            }
        }
    }

    fun updateMemoDetails(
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
    ) {
        val cleanDiscount = discount.coerceIn(0.0, memo.subtotal)
        val total = (memo.subtotal - cleanDiscount).coerceAtLeast(0.0)
        val cleanPaid = paidAmount.coerceIn(0.0, total)
        val due = (total - cleanPaid).coerceAtLeast(0.0)
        val updatedMemo = memo.copy(
            customerName = customerName.trim(),
            customerPhone = customerPhone.trim(),
            customerAddress = customerAddress.trim(),
            discount = cleanDiscount,
            totalAmount = total,
            paidAmount = cleanPaid,
            dueAmount = due,
            paymentChannel = paymentChannel.key,
            dueDateStr = if (due > 0) dueDateStr else null,
            delivered = delivered,
            notes = notes
        )
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                memos = currentLocal.memos.map { if (it.id == memo.id) updatedMemo else it },
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("মেমো আপডেট হয়েছে")
        if (signedIn) {
            viewModelScope.launch {
                repository.updateMemoDetails(memo, customerName, customerPhone, customerAddress, discount, paidAmount, paymentChannel, dueDateStr, delivered, notes)
            }
        }
    }

    /** Full edit for undelivered memos: add/edit/delete items, reconcile stock, customer due & cashbox delta. */
    fun updateMemoWithItems(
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
        notes: String?
    ) {
        if (newItems.isEmpty()) {
            _toastEvent.tryEmit("কমপক্ষে একটি পণ্য থাকতে হবে")
            return
        }
        val today = Formatters.todayStr()
        val canonPhone = Formatters.canonicalPhone(customerPhone)
        val storedPhone = if (canonPhone.length >= 6) canonPhone.take(30) else customerPhone.trim().take(30)
        val cleanRoute = customerRoute.trim().ifBlank { oldMemo.customerRoute }.take(100)
        val cleanName = customerName.trim().ifBlank { oldMemo.customerName }
        val cleanAddr = customerAddress.trim()

        val subtotal = newItems.sumOf { it.lineTotal }
        val cleanDiscount = discount.coerceIn(0.0, subtotal)
        val newTotal = (subtotal - cleanDiscount).coerceAtLeast(0.0)
        val prevDue = if (oldMemo.previousDueIncluded) oldMemo.previousDueAmount else 0.0
        val grandTotal = newTotal + prevDue
        val cleanPaid = paidAmount.coerceIn(0.0, grandTotal)
        val newDue = (grandTotal - cleanPaid).coerceAtLeast(0.0)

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
        val updatedMemo = oldMemo.copy(
            customerName = cleanName,
            customerPhone = storedPhone,
            customerAddress = cleanAddr,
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

        // Stock delta reconciliation
        val oldQtyByProd = oldMemo.parsedItems()
            .filter { !it.manual && it.productId.isNotBlank() }
            .groupBy { it.productId }
            .mapValues { (_, list) -> list.sumOf { it.qty } }
        val newQtyByProd = newItems
            .filter { !it.manual && it.productId.isNotBlank() }
            .groupBy { it.productId }
            .mapValues { (_, list) -> list.sumOf { it.qty } }
        val productsById = currentLocal.products.associateBy { it.id }
        val updatedProducts = currentLocal.products.map { p ->
            val delta = (newQtyByProd[p.id] ?: 0.0) - (oldQtyByProd[p.id] ?: 0.0)
            if (delta != 0.0) p.copy(stock = (p.stock - delta).coerceAtLeast(0.0)) else p
        }

        val linkedCustomer = currentLocal.customers.firstOrNull { it.id == oldMemo.customerId }
            ?: if (canonPhone.length >= 6) {
                currentLocal.customers.firstOrNull { Formatters.canonicalPhone(it.phone) == canonPhone }
            } else null

        val purchaseDelta = newTotal - oldMemo.totalAmount
        val dueDelta = newDue - oldMemo.dueAmount
        val updatedCustomers = if (linkedCustomer != null) {
            currentLocal.customers.map { c ->
                if (c.id == linkedCustomer.id) {
                    c.copy(
                        name = cleanName.ifBlank { c.name },
                        phone = storedPhone.ifBlank { c.phone },
                        address = cleanAddr.ifBlank { c.address },
                        routeGroup = cleanRoute.ifBlank { c.routeGroup },
                        totalPurchased = (c.totalPurchased + purchaseDelta).coerceAtLeast(0.0),
                        totalDue = (c.totalDue + dueDelta).coerceAtLeast(0.0),
                        lastDueDate = if (newDue > 0 && !dueDateStr.isNullOrBlank()) dueDateStr else c.lastDueDate
                    )
                } else c
            }
        } else currentLocal.customers

        val paidDelta = cleanPaid - oldMemo.paidAmount
        val updatedTxs = if (kotlin.math.abs(paidDelta) > 0.01) {
            currentLocal.cashTransactions + CashTransaction(
                id = newId("tx"),
                channel = paymentChannel.key,
                txType = if (paidDelta > 0) "in" else "out",
                amount = kotlin.math.abs(paidDelta),
                referenceId = oldMemo.memoNumber,
                note = "মেমো এডিট সমন্বয়: ${oldMemo.memoNumber} ($cleanName)",
                dateStr = today
            )
        } else currentLocal.cashTransactions

        val routes = if (cleanRoute.isNotBlank()) (currentLocal.routeGroups + cleanRoute).distinct() else currentLocal.routeGroups
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                products = updatedProducts,
                customers = updatedCustomers,
                memos = currentLocal.memos.map { if (it.id == oldMemo.id) updatedMemo else it },
                cashTransactions = updatedTxs,
                routeGroups = routes,
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("মেমো ${oldMemo.memoNumber} ও স্টক সফলভাবে আপডেট হয়েছে")

        if (signedIn) {
            viewModelScope.launch {
                val res = repository.updateMemoWithItems(
                    oldMemo, cleanName, storedPhone, cleanAddr, cleanRoute, newItems,
                    cleanDiscount, cleanPaid, paymentChannel, dueDateStr, notes,
                    productsById, linkedCustomer, today
                )
                res.onSuccess {
                    val uid = auth.currentUser?.uid
                    if (uid != null) {
                        viewModelScope.launch { repository.mirrorPublicCatalog(uid, currentLocal.categories, updatedProducts) }
                    }
                }
            }
        }
    }

    fun deleteMemo(memo: Memo) {
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                memos = currentLocal.memos.filterNot { it.id == memo.id },
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("মেমো ডিলিট হয়েছে")
        if (signedIn) viewModelScope.launch { repository.deleteMemo(memo) }
    }

    fun recordDuePayment(
        customer: Customer,
        amount: Double,
        channel: PaymentChannel,
        dateStr: String,
        memoNumber: String?,
        note: String?
    ) {
        if (amount <= 0.0) return
        val remaining = (customer.totalDue - amount).coerceAtLeast(0.0)
        val dp = DuePayment(
            id = newId("dp"),
            customerId = customer.id,
            customerName = customer.name,
            customerPhone = customer.phone,
            memoNumber = memoNumber,
            amount = amount,
            previousDue = customer.totalDue,
            remainingDue = remaining,
            paymentChannel = channel.key,
            dateStr = dateStr,
            note = note
        )
        val tx = CashTransaction(
            id = newId("tx"),
            channel = channel.key,
            txType = "in",
            amount = amount,
            referenceId = dp.id,
            note = "বাকি আদায়: ${customer.name}",
            dateStr = dateStr
        )
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                customers = currentLocal.customers.map { if (it.id == customer.id) it.copy(totalDue = remaining) else it },
                duePayments = currentLocal.duePayments + dp,
                cashTransactions = currentLocal.cashTransactions + tx,
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("বাকি জমা সংরক্ষিত হয়েছে")
        if (signedIn) viewModelScope.launch { repository.recordDuePayment(customer, amount, channel, dateStr, memoNumber, note) }
    }

    fun addCashTransaction(
        channel: PaymentChannel,
        txType: String,
        amount: Double,
        targetChannel: PaymentChannel?,
        note: String,
        dateStr: String
    ) {
        if (amount <= 0.0) return
        val tx = CashTransaction(
            id = newId("tx"),
            channel = channel.key,
            txType = txType,
            amount = amount,
            targetChannel = if (txType == "transfer") targetChannel?.key else null,
            note = note.trim().ifBlank { if (txType == "transfer") "চ্যানেল ট্রান্সফার" else "ক্যাশ এন্ট্রি" },
            dateStr = dateStr
        )
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                cashTransactions = currentLocal.cashTransactions + tx,
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("ক্যাশবক্স আপডেট হয়েছে")
        if (signedIn) viewModelScope.launch { repository.addCashTransaction(channel, txType, amount, targetChannel, note, dateStr) }
    }

    fun addExpense(
        title: String,
        category: String,
        amount: Double,
        channel: PaymentChannel,
        dateStr: String,
        note: String?
    ) {
        if (title.isBlank() || amount <= 0.0) return
        val exp = Expense(newId("exp"), title.trim(), category.trim().ifBlank { "সাধারণ" }, amount, channel.key, dateStr, note)
        val tx = CashTransaction(newId("tx"), channel.key, "out", amount, referenceId = exp.id, note = "খরচ: ${title.trim()}", dateStr = dateStr)
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                expenses = currentLocal.expenses + exp,
                cashTransactions = currentLocal.cashTransactions + tx,
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("খরচ যুক্ত হয়েছে")
        if (signedIn) viewModelScope.launch { repository.addExpense(title, category, amount, channel, dateStr, note) }
    }

    fun deleteExpense(id: String) {
        val signedIn = auth.currentUser != null
        persistLocal(
            currentLocal.copy(
                expenses = currentLocal.expenses.filterNot { it.id == id },
                cashTransactions = currentLocal.cashTransactions.filterNot { it.referenceId == id },
                pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
            )
        )
        _toastEvent.tryEmit("খরচ ডিলিট ও ক্যাশবক্স সমন্বয় হয়েছে")
        if (signedIn) viewModelScope.launch { repository.deleteExpense(id) }
    }

    fun saveStaff(
        existingId: String?,
        name: String,
        role: String,
        phone: String,
        monthlySalary: Double,
        paidSalary: Double,
        memoCount: Long
    ) {
        if (name.isBlank()) return
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newId("staff")
        val member = StaffMember(docId, name.trim(), role.trim().ifBlank { "সেলসম্যান" }, phone.trim(), monthlySalary, paidSalary, memoCount, if (paidSalary > 0) Formatters.todayStr() else null)
        val list = if (existingId.isNullOrBlank()) currentLocal.staff + member else currentLocal.staff.map { if (it.id == docId) member else it }
        val signedIn = auth.currentUser != null
        persistLocal(currentLocal.copy(staff = list, pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1))
        _toastEvent.tryEmit("স্টাফ তথ্য সংরক্ষিত হয়েছে")
        if (signedIn) viewModelScope.launch { repository.saveStaff(existingId, name, role, phone, monthlySalary, paidSalary, memoCount) }
    }

    fun payStaffBill(
        member: StaffMember,
        billAmount: Double,
        channel: PaymentChannel,
        dateStr: String,
        note: String?
    ) {
        if (billAmount <= 0.0) return
        val cleanNote = note?.trim()?.takeIf { it.isNotBlank() }
        val title = if (cleanNote == null) "স্টাফ বিল/বেতন: ${member.name}" else "স্টাফ বিল: ${member.name} ($cleanNote)"
        val expId = newId("exp")
        val txId = newId("tx")
        val newPaid = (member.paidSalary + billAmount).coerceAtLeast(0.0)

        val updatedMember = member.copy(paidSalary = newPaid, lastPaidDate = dateStr)
        val exp = Expense(
            id = expId,
            title = title,
            category = "স্টাফ বিল/বেতন",
            amount = billAmount,
            paymentChannel = channel.key,
            dateStr = dateStr,
            note = cleanNote
        )
        val tx = CashTransaction(
            id = txId,
            channel = channel.key,
            txType = "out",
            amount = billAmount,
            referenceId = expId,
            note = title,
            dateStr = dateStr
        )

        val uid = auth.currentUser?.uid
        val updatedLocal = currentLocal.copy(
            staff = currentLocal.staff.map { if (it.id == member.id) updatedMember else it },
            expenses = currentLocal.expenses + exp,
            cashTransactions = currentLocal.cashTransactions + tx,
            pendingLocalChanges = if (uid != null) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
        )
        persistLocal(updatedLocal)
        _toastEvent.tryEmit("${member.name}-কে ${Formatters.taka(billAmount)} বিল/বেতন প্রদান — খরচ ও ক্যাশবক্স সমন্বয় হয়েছে")

        if (uid != null) {
            viewModelScope.launch {
                val res = repository.payStaffBill(
                    staffId = member.id,
                    staffName = member.name,
                    newPaidTotal = newPaid,
                    billAmount = billAmount,
                    channel = channel,
                    dateStr = dateStr,
                    note = cleanNote,
                    expenseId = expId,
                    cashTxId = txId
                )
                if (res.isFailure) {
                    persistLocal(currentLocal.copy(pendingLocalChanges = currentLocal.pendingLocalChanges + 1))
                }
            }
        }
    }

    fun deleteStaff(id: String) {
        val signedIn = auth.currentUser != null
        persistLocal(currentLocal.copy(staff = currentLocal.staff.filterNot { it.id == id }, pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1))
        _toastEvent.tryEmit("স্টাফ ডিলিট হয়েছে")
        if (signedIn) viewModelScope.launch { repository.deleteStaff(id) }
    }

    fun saveSupplier(
        existingId: String?,
        name: String,
        company: String,
        phone: String,
        totalPurchased: Double,
        totalPaid: Double,
        dateStr: String,
        note: String?
    ) {
        if (name.isBlank()) return
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newId("sup")
        val due = (totalPurchased - totalPaid).coerceAtLeast(0.0)
        val sup = Supplier(docId, name.trim(), company.trim(), phone.trim(), totalPurchased, totalPaid, due, dateStr, note)
        val list = if (existingId.isNullOrBlank()) currentLocal.suppliers + sup else currentLocal.suppliers.map { if (it.id == docId) sup else it }
        val signedIn = auth.currentUser != null
        persistLocal(currentLocal.copy(suppliers = list, pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1))
        _toastEvent.tryEmit("সাপ্লায়ার তথ্য সংরক্ষিত হয়েছে")
        if (signedIn) viewModelScope.launch { repository.saveSupplier(existingId, name, company, phone, totalPurchased, totalPaid, dateStr, note) }
    }

    fun deleteSupplier(id: String) {
        val signedIn = auth.currentUser != null
        persistLocal(currentLocal.copy(suppliers = currentLocal.suppliers.filterNot { it.id == id }, pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1))
        _toastEvent.tryEmit("সাপ্লায়ার ডিলিট হয়েছে")
        if (signedIn) viewModelScope.launch { repository.deleteSupplier(id) }
    }

    fun createBackupJson(): String {
        val s = currentLocal
        return repository.buildBackupJson(
            s.categories, s.products, s.customers, s.memos,
            s.duePayments, s.cashTransactions, s.expenses, s.staff, s.suppliers
        )
    }

    fun restoreFromBackupJson(jsonText: String) {
        try {
            val root = JSONObject(jsonText)
            var restored = 0
            val productsArr = root.optJSONArray("products")
            val updatedProds = currentLocal.products.toMutableList()
            if (productsArr != null) {
                for (i in 0 until productsArr.length().coerceAtMost(250)) {
                    val o = productsArr.getJSONObject(i)
                    val id = o.optString("id").takeIf { it.isNotBlank() } ?: newId("prod")
                    val rawKey = o.optString("imageKey")
                    val p = Product(
                        id = id,
                        name = o.optString("name").ifBlank { "Item" },
                        categoryId = o.optString("categoryId").ifBlank { CatalogSeedData.CAT_MOBILE_ID },
                        categoryName = o.optString("categoryName").ifBlank { CatalogSeedData.CAT_MOBILE_NAME },
                        subcategory = o.optString("subcategory"),
                        unit = ProductUnit.normalize(o.optString("unit")),
                        purchasePrice = o.optDouble("purchasePrice", 0.0).coerceAtLeast(0.0),
                        sellingPrice = o.optDouble("sellingPrice", 0.0).coerceAtLeast(0.0),
                        stock = o.optDouble("stock", 1000.0).coerceAtLeast(0.0),
                        lowStockThreshold = o.optDouble("lowStockThreshold", 20.0).coerceAtLeast(0.0),
                        priceEditable = o.optBoolean("priceEditable", false),
                        imageKey = if (rawKey in listOf("mobile", "electrical", "fan_wire", "stationery")) rawKey else "mobile",
                        featured = o.optBoolean("featured", false)
                    )
                    val idx = updatedProds.indexOfFirst { it.id == id }
                    if (idx >= 0) updatedProds[idx] = p else updatedProds.add(p)
                    restored++
                }
            }
            val custArr = root.optJSONArray("customers")
            val updatedCusts = currentLocal.customers.toMutableList()
            if (custArr != null) {
                for (i in 0 until custArr.length().coerceAtMost(150)) {
                    val o = custArr.getJSONObject(i)
                    val id = o.optString("id").takeIf { it.isNotBlank() } ?: newId("cust")
                    val c = Customer(
                        id = id,
                        name = o.optString("name").ifBlank { "Customer" },
                        phone = o.optString("phone"),
                        address = o.optString("address"),
                        totalPurchased = o.optDouble("totalPurchased", 0.0).coerceAtLeast(0.0),
                        totalDue = o.optDouble("totalDue", 0.0).coerceAtLeast(0.0)
                    )
                    val idx = updatedCusts.indexOfFirst { it.id == id }
                    if (idx >= 0) updatedCusts[idx] = c else updatedCusts.add(c)
                    restored++
                }
            }
            val signedIn = auth.currentUser != null
            persistLocal(
                currentLocal.copy(
                    products = updatedProds,
                    customers = updatedCusts,
                    pendingLocalChanges = if (signedIn) currentLocal.pendingLocalChanges else currentLocal.pendingLocalChanges + 1
                )
            )
            _toastEvent.tryEmit("$restored টি রেকর্ড রিস্টোর হয়েছে")
            if (signedIn) {
                viewModelScope.launch { repository.restoreFromBackupJson(jsonText) }
            }
        } catch (e: Exception) {
            _toastEvent.tryEmit("রিস্টোর ব্যর্থ: ${e.localizedMessage}")
        }
    }

    private fun LocalShopData.toSnapshot(
        isSignedIn: Boolean,
        email: String?,
        firestorePending: Int,
        syncing: Boolean = false,
        syncState: CloudSyncState = if (isSignedIn && pendingLocalChanges == 0 && firestorePending == 0 && lastSyncedAt != null) CloudSyncState.SYNCED else CloudSyncState.IDLE,
        syncError: String? = null,
        authError: String? = null
    ) = ShopSnapshot(
        loaded = true,
        error = null,
        isCloudSignedIn = isSignedIn,
        signedInEmail = email,
        syncingCloud = syncing,
        cloudSyncState = syncState,
        cloudSyncError = syncError,
        lastSyncedAt = lastSyncedAt,
        authError = authError,
        pendingLocalChanges = pendingLocalChanges,
        settings = settings,
        categories = categories.sortedBy { it.name },
        products = products.sortedBy { it.id },
        customers = customers.sortedByDescending { it.totalDue },
        memos = memos.sortedByDescending { it.memoNumber },
        duePayments = duePayments.sortedByDescending { it.dateStr },
        cashTransactions = cashTransactions.sortedByDescending { it.dateStr },
        expenses = expenses.sortedByDescending { it.dateStr },
        staff = staff.sortedBy { it.name },
        suppliers = suppliers.sortedByDescending { it.dueAmount },
        cartItems = cartItems,
        routeGroups = routeGroups,
        pendingSyncCount = firestorePending
    )

    private data class Tuple5<A, B, C, D, E>(
        val first: A, val second: B, val third: C, val fourth: D, val fifth: E
    )
}
