package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.Customer
import com.example.data.LocalShopStore
import com.example.data.MemoItem
import com.example.data.Product
import com.example.data.SHOP_ADDRESS
import com.example.data.SHOP_NAME_BN
import com.example.data.SHOP_PHONE
import com.example.data.ShopRepository
import com.example.ui.ShopViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FloatingCartBar
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AdminTab
import com.example.ui.screens.CategoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MemoScreen
import com.example.ui.theme.CoralDue
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GalachipaMartTheme
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.TextSecondary
import com.example.util.BrandedMemoRenderer
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("হোম", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    CATEGORY("ক্যাটাগরি", Icons.Rounded.Category, Icons.Outlined.Category, "nav_category"),
    MEMO("মেমো", Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_memo"),
    ADMIN("অ্যাডমিন", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            GalachipaMartTheme {
                PublicFirstAppShell()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PublicFirstAppShell() {
    val context = LocalContext.current
    val viewModel: ShopViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                ShopViewModel(
                    repository = ShopRepository.getInstance(app),
                    localStore = LocalShopStore(app)
                )
            }
        }
    )

    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val adminUnlocked by viewModel.adminUnlocked.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var categoryPreselect by remember { mutableStateOf<String?>(null) }
    var adminInitialTab by remember { mutableStateOf(AdminTab.OVERVIEW) }
    var adminRouteFilter by remember { mutableStateOf<String?>(null) }
    var adminOnlyDue by remember { mutableStateOf(false) }
    var adminRouteFilterTrigger by remember { mutableIntStateOf(0) }
    var voicePrefillName by remember { mutableStateOf<String?>(null) }
    var voicePrefillPhone by remember { mutableStateOf<String?>(null) }
    var voicePrefillMatched by remember { mutableStateOf<Customer?>(null) }
    var voicePrefillTrigger by remember { mutableIntStateOf(0) }
    var showNotificationsSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            BrandedMemoRenderer.warmUp(context)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toastEvent.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    DisposableEffect(context, viewModel) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                viewModel.retryPendingCloudSync()
            }
        }
        if (cm != null) {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            runCatching { cm.registerNetworkCallback(req, callback) }
        }
        onDispose {
            if (cm != null) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }

    BackHandler(enabled = currentTab != MainTab.HOME) {
        currentTab = MainTab.HOME
    }

    val addToCart: (Product, Double) -> Unit = { prod, qty ->
        viewModel.addToCart(prod, qty)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBackground)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = NavyBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = NavySurface,
                        tonalElevation = 0.dp
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = NeonCyan,
                                    indicatorColor = NeonCyan,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = NavySurface) {
                        Spacer(Modifier.height(12.dp))
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("${tab.tag}_rail")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        MainTab.HOME -> HomeScreen(
                            snapshot = snapshot,
                            adminUnlocked = adminUnlocked,
                            onNotificationClick = { showNotificationsSheet = true },
                            onSearchTap = {
                                categoryPreselect = null
                                currentTab = MainTab.CATEGORY
                            },
                            onCategoryTap = { cat ->
                                categoryPreselect = cat.id
                                currentTab = MainTab.CATEGORY
                            },
                            onOpenMemo = { currentTab = MainTab.MEMO },
                            onAddToCart = addToCart,
                            onOpenAdminDue = {
                                adminInitialTab = AdminTab.DUE_MEMO
                                currentTab = MainTab.ADMIN
                            }
                        )
                        MainTab.CATEGORY -> CategoryScreen(
                            snapshot = snapshot,
                            initialCategoryId = categoryPreselect,
                            onAddToCart = addToCart
                        )
                        MainTab.MEMO -> MemoScreen(
                            snapshot = snapshot,
                            adminUnlocked = adminUnlocked,
                            onAddCartProduct = addToCart,
                            onAddManualCartItem = { viewModel.addManualCartItem(it) },
                            onUpdateCartItem = { idx, updated -> viewModel.updateCartItem(idx, updated) },
                            onRemoveCartItem = { idx -> viewModel.removeCartItem(idx) },
                            onClearCart = { viewModel.clearCart() },
                            onSaveMemo = { dateStr, name, phone, addr, route, cust, items, disc, paid, includePrevDue, ch, dueDate, deliv, staff, notes, onSaved ->
                                viewModel.saveMemo(
                                    dateStr, name, phone, addr, route, cust, items, disc, paid,
                                    includePrevDue, ch, dueDate, deliv, staff, notes, onSaved
                                )
                            },
                            onUpdateMemoWithItems = { oldMemo, name, phone, addr, route, items, disc, paid, ch, dueDate, notes ->
                                viewModel.updateMemoWithItems(oldMemo, name, phone, addr, route, items, disc, paid, ch, dueDate, notes)
                            },
                            onMarkDelivered = { memo ->
                                viewModel.markMemoDelivered(memo)
                            },
                            voicePrefillCustomerName = voicePrefillName,
                            voicePrefillCustomerPhone = voicePrefillPhone,
                            voicePrefillMatchedCustomer = voicePrefillMatched,
                            voicePrefillTrigger = voicePrefillTrigger,
                            onVoiceAddDue = { custName, matched, amount, _ ->
                                if (matched != null) {
                                    viewModel.saveCustomer(
                                        existingId = matched.id,
                                        name = matched.name,
                                        phone = matched.phone,
                                        address = matched.address,
                                        routeGroup = matched.routeGroup,
                                        openingDue = matched.openingDue,
                                        totalDue = matched.totalDue + amount,
                                        lastDueDate = Formatters.todayStr()
                                    )
                                } else {
                                    viewModel.saveCustomer(
                                        existingId = null,
                                        name = custName,
                                        phone = "",
                                        address = "",
                                        routeGroup = "",
                                        openingDue = amount,
                                        totalDue = amount,
                                        lastDueDate = Formatters.todayStr()
                                    )
                                }
                            },
                            onVoiceRecordPayment = { customer, amount, ch, note ->
                                viewModel.recordDuePayment(
                                    customer = customer,
                                    amount = amount,
                                    channel = ch,
                                    dateStr = Formatters.todayStr(),
                                    memoNumber = null,
                                    note = note.ifBlank { "ভয়েস এন্ট্রি: জমা" }
                                )
                            },
                            onVoiceUpdateStock = { product, newStock ->
                                viewModel.saveProduct(
                                    existingId = product.id,
                                    name = product.name,
                                    categoryId = product.categoryId,
                                    categoryName = product.categoryName,
                                    subcategory = product.subcategory,
                                    unit = product.unit,
                                    purchasePrice = product.purchasePrice,
                                    sellingPrice = product.sellingPrice,
                                    stock = newStock,
                                    lowStockThreshold = product.lowStockThreshold,
                                    priceEditable = product.priceEditable,
                                    imageKey = product.imageKey,
                                    imageUrl = product.imageUrl,
                                    localImagePath = product.localImagePath,
                                    featured = product.featured,
                                    notes = product.notes
                                )
                            },
                            onVoiceAddProduct = { name, cat, unit, buy, sell, stock ->
                                viewModel.saveProduct(
                                    existingId = null,
                                    name = name,
                                    categoryId = cat?.id.orEmpty(),
                                    categoryName = cat?.name.orEmpty(),
                                    subcategory = "",
                                    unit = unit,
                                    purchasePrice = buy,
                                    sellingPrice = sell,
                                    stock = stock,
                                    lowStockThreshold = 20.0,
                                    priceEditable = false,
                                    imageKey = cat?.imageKey ?: "mobile",
                                    imageUrl = null,
                                    localImagePath = null,
                                    featured = false,
                                    notes = "ভয়েস অ্যাসিস্ট্যান্ট থেকে যুক্ত"
                                )
                            },
                            onVoiceOpenRouteDue = { route ->
                                adminRouteFilter = route
                                adminOnlyDue = true
                                adminRouteFilterTrigger += 1
                                adminInitialTab = AdminTab.CUSTOMERS
                                currentTab = MainTab.ADMIN
                            }
                        )
                        MainTab.ADMIN -> AdminScreen(
                            snapshot = snapshot,
                            viewModel = viewModel,
                            adminUnlocked = adminUnlocked,
                            initialTab = adminInitialTab,
                            initialRouteFilter = adminRouteFilter,
                            initialOnlyDue = adminOnlyDue,
                            routeFilterTrigger = adminRouteFilterTrigger,
                            onVoiceCreateMemo = { vName, vPhone, vMatched, vItems ->
                                voicePrefillName = vName
                                voicePrefillPhone = vPhone
                                voicePrefillMatched = vMatched
                                voicePrefillTrigger += 1
                                vItems.forEach { vi ->
                                    val prod = vi.matchedProduct
                                    if (prod != null) {
                                        viewModel.addToCart(prod, vi.qty)
                                    } else {
                                        viewModel.addManualCartItem(
                                            MemoItem(
                                                productId = "",
                                                name = vi.name,
                                                unit = vi.unit,
                                                qty = vi.qty,
                                                price = vi.price,
                                                purchasePrice = vi.purchasePrice,
                                                lineTotal = vi.qty * vi.price,
                                                manual = true
                                            )
                                        )
                                    }
                                }
                                currentTab = MainTab.MEMO
                            },
                            onSignedOut = { viewModel.onSignedOut() }
                        )
                    }

                    if ((currentTab == MainTab.HOME || currentTab == MainTab.CATEGORY) && snapshot.cartItemCount > 0) {
                        FloatingCartBar(
                            itemCount = snapshot.cartItemCount,
                            totalAmount = snapshot.cartTotalAmount,
                            onOpenMemo = { currentTab = MainTab.MEMO },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        val totalPending = snapshot.pendingSyncCount + snapshot.pendingLocalChanges
        ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            containerColor = NavySurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (adminUnlocked) "নোটিফিকেশন ও ডিউ অ্যালার্ট" else "দোকানের তথ্য ও স্ট্যাটাস",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = GoldLight
                )
                if (totalPending > 0) {
                    Surface(
                        color = GoldPrimary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, GoldPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = "পেন্ডিং সিঙ্ক", tint = GoldPrimary)
                            Text(
                                "$totalPending টি অফলাইন পরিবর্তন সিঙ্ক হওয়ার অপেক্ষায় আছে",
                                style = MaterialTheme.typography.bodyMedium,
                                color = GoldLight
                            )
                        }
                    }
                }
                if (!adminUnlocked) {
                    EmptyStateCard(
                        SHOP_NAME_BN,
                        "ঠিকানা: $SHOP_ADDRESS\nমোবাইল: $SHOP_PHONE\n\nব্যক্তিগত ডিউ অ্যালার্ট শুধুমাত্র অ্যাডমিন প্যানেলে লগইন করলে দেখা যাবে।",
                        Icons.Rounded.CheckCircle
                    )
                    Button(
                        onClick = { Formatters.dialPhone(context, SHOP_PHONE) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "কল করুন")
                        Spacer(Modifier.height(0.dp))
                        Text("  দোকানে কল করুন ($SHOP_PHONE)")
                    }
                } else if (snapshot.dueTodayCustomers.isEmpty() && totalPending == 0) {
                    EmptyStateCard(
                        "কোনো জরুরি অ্যালার্ট নেই",
                        "আজকে কোনো কাস্টমারের বকেয়া পরিশোধের তারিখ নেই এবং সব ডেটা সিঙ্ক আছে।",
                        Icons.Rounded.CheckCircle
                    )
                } else if (snapshot.dueTodayCustomers.isNotEmpty()) {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(snapshot.dueTodayCustomers, key = { it.id }) { cust ->
                            Surface(
                                color = NavyCard,
                                border = BorderStroke(1.dp, CoralDue.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cust.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                        Text(
                                            "বাকি: ${Formatters.taka(cust.totalDue)} • ${Formatters.displayDate(cust.lastDueDate.orEmpty())}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceGrotesk),
                                            color = CoralDue
                                        )
                                    }
                                    IconButton(onClick = { Formatters.dialPhone(context, cust.phone) }) {
                                        Icon(Icons.Rounded.Call, contentDescription = "কল", tint = EmeraldPaid)
                                    }
                                    IconButton(onClick = {
                                        Formatters.sendSms(
                                            context,
                                            listOf(cust.phone),
                                            "প্রিয় ${cust.name}, $SHOP_NAME_BN-এ আপনার বাকি ${Formatters.taka(cust.totalDue)}। যোগাযোগ: $SHOP_PHONE"
                                        )
                                    }) {
                                        Icon(Icons.Rounded.Sms, contentDescription = "SMS", tint = NeonCyan)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}
