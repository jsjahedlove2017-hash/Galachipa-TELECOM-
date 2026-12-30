package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.PaymentChannel
import com.example.data.Product
import com.example.ui.GoogleSignInButton
import com.example.ui.ShopSnapshot
import com.example.ui.ShopViewModel
import com.example.ui.components.VoiceAssistantDialog
import com.example.ui.theme.CoralDue
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters
import com.example.util.VoiceMemoItem

enum class AdminTab(val label: String) {
    OVERVIEW("ওভারভিউ ও ক্যাশ"),
    INVENTORY("পণ্য ও স্টক"),
    CUSTOMERS("কাস্টমার"),
    DUE_MEMO("বাকি ও মেমো"),
    EXPENSE_STAFF("খরচ, স্টাফ ও সাপ্লায়ার"),
    SETTINGS("PIN ও ব্যাকআপ")
}

@Composable
fun AdminScreen(
    snapshot: ShopSnapshot,
    viewModel: ShopViewModel,
    adminUnlocked: Boolean,
    initialTab: AdminTab = AdminTab.OVERVIEW,
    initialRouteFilter: String? = null,
    initialOnlyDue: Boolean = false,
    routeFilterTrigger: Int = 0,
    onVoiceCreateMemo: (customerName: String, customerPhone: String, matched: Customer?, items: List<VoiceMemoItem>) -> Unit = { _, _, _, _ -> },
    onSignedOut: () -> Unit
) {
    if (!adminUnlocked) {
        AdminLoginGate(
            isCloudSignedIn = snapshot.isCloudSignedIn,
            signedInEmail = snapshot.signedInEmail,
            onVerifyPin = { pin -> viewModel.verifyAdminPin(pin) },
            onGoogleSignInSuccess = { viewModel.onGoogleSignInCompleted() }
        )
        return
    }

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var showVoiceAssistant by remember { mutableStateOf(false) }
    var localRouteFilter by remember { mutableStateOf(initialRouteFilter) }
    var localOnlyDue by remember { mutableStateOf(initialOnlyDue) }
    var localFilterTrigger by remember { mutableIntStateOf(routeFilterTrigger) }

    LaunchedEffect(routeFilterTrigger, initialRouteFilter, initialOnlyDue) {
        if (routeFilterTrigger > 0) {
            localRouteFilter = initialRouteFilter
            localOnlyDue = initialOnlyDue
            localFilterTrigger = routeFilterTrigger
            activeTab = AdminTab.CUSTOMERS
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Admin Top Bar
        Surface(
            color = NavyCard,
            border = BorderStroke(1.dp, NavyBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = "আনলক", tint = GoldLight, modifier = Modifier.size(20.dp))
                    Column {
                        Text(
                            text = "অ্যাডমিন প্যানেল",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = GoldLight
                        )
                        val pendingCount = snapshot.pendingLocalChanges + snapshot.pendingSyncCount
                        val statusLabel = when {
                            snapshot.syncingCloud -> "ব্যাকগ্রাউন্ডে সিঙ্ক হচ্ছে..."
                            pendingCount > 0 -> "পেন্ডিং ($pendingCount টি বাকি)"
                            snapshot.isCloudSignedIn -> "সিঙ্কড • অফলাইন রেডি"
                            else -> "লোকাল অফলাইন • সিঙ্কড"
                        }
                        val statusColor = when {
                            snapshot.syncingCloud -> NeonCyan
                            pendingCount > 0 -> GoldPrimary
                            else -> EmeraldPaid
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showVoiceAssistant = true },
                        modifier = Modifier.testTag("admin_voice_assistant_btn")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = NeonCyan.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Mic,
                                    contentDescription = "ভয়েস অ্যাসিস্ট্যান্ট",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { viewModel.lockAdmin() },
                        modifier = Modifier.testTag("admin_lock_button")
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = "লক করুন", tint = NeonCyan)
                    }
                }
            }
        }

        // Scrollable Admin Sub-tabs
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AdminTab.entries) { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text(tab.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldPrimary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Box(modifier = Modifier.weight(1f)) {
            when (activeTab) {
                AdminTab.OVERVIEW -> AdminOverviewTab(snapshot = snapshot, viewModel = viewModel)
                AdminTab.INVENTORY -> AdminInventoryTab(snapshot = snapshot, viewModel = viewModel)
                AdminTab.CUSTOMERS -> AdminCustomersTab(
                    snapshot = snapshot,
                    viewModel = viewModel,
                    initialRouteFilter = localRouteFilter,
                    initialOnlyDue = localOnlyDue,
                    routeFilterTrigger = localFilterTrigger
                )
                AdminTab.DUE_MEMO -> AdminFinanceTab(snapshot = snapshot, viewModel = viewModel)
                AdminTab.EXPENSE_STAFF -> AdminOpsTab(snapshot = snapshot, viewModel = viewModel)
                AdminTab.SETTINGS -> AdminSettingsTab(snapshot = snapshot, viewModel = viewModel, onSignedOut = onSignedOut)
            }
        }
    }

    if (showVoiceAssistant) {
        VoiceAssistantDialog(
            snapshot = snapshot,
            adminUnlocked = adminUnlocked,
            onDismiss = { showVoiceAssistant = false },
            onConfirmMemo = onVoiceCreateMemo,
            onConfirmAddDue = { custName, matched, amount, _ ->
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
            onConfirmPayment = { customer, amount, ch, note ->
                viewModel.recordDuePayment(
                    customer = customer,
                    amount = amount,
                    channel = ch,
                    dateStr = Formatters.todayStr(),
                    memoNumber = null,
                    note = note.ifBlank { "ভয়েস এন্ট্রি: জমা" }
                )
            },
            onConfirmUpdateStock = { product: Product, newStock: Double ->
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
            onConfirmAddProduct = { name, cat, unit, buy, sell, stock ->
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
            onConfirmRouteDue = { route ->
                localRouteFilter = route
                localOnlyDue = true
                localFilterTrigger += 1
                activeTab = AdminTab.CUSTOMERS
            }
        )
    }
}

@Composable
private fun AdminLoginGate(
    isCloudSignedIn: Boolean,
    signedInEmail: String?,
    onVerifyPin: (String) -> Boolean,
    onGoogleSignInSuccess: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var pinErrorMsg by remember { mutableStateOf<String?>(null) }
    var authErrorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(entered) {
        if (entered.length == 4) {
            val ok = onVerifyPin(entered)
            if (!ok) {
                pinErrorMsg = "সঠিক PIN দিন"
                entered = ""
            } else {
                pinErrorMsg = null
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = GoldPrimary.copy(alpha = 0.14f),
                shape = CircleShape,
                border = BorderStroke(1.5.dp, GoldPrimary),
                modifier = Modifier.size(62.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Security, contentDescription = "অ্যাডমিন নিরাপত্তা", tint = GoldLight, modifier = Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "অ্যাডমিন স্টোর লগইন",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = GoldLight
            )
            Text(
                text = "ব্যবসায়িক হিসাব, বাকি ও ইনভেন্টরি শুধুমাত্র অ্যাডমিনের জন্য সুরক্ষিত",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(14.dp))

            // Google Cloud Sync Account Binding Card (Optional for offline PIN unlock)
            Surface(
                color = NavyCard,
                border = BorderStroke(1.dp, if (isCloudSignedIn) EmeraldPaid.copy(alpha = 0.5f) else NavyBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isCloudSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudQueue,
                            contentDescription = "ক্লাউড সিঙ্ক",
                            tint = if (isCloudSignedIn) EmeraldPaid else NeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isCloudSignedIn) "ক্লাউড অ্যাকাউন্ট সংযুক্ত" else "ক্লাউড সিঙ্ক ও অ্যাকাউন্ট বাইন্ডিং",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isCloudSignedIn) EmeraldPaid else GoldLight
                        )
                    }
                    if (isCloudSignedIn) {
                        Text(
                            text = signedInEmail ?: "Google অ্যাকাউন্ট চালু আছে",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "সব ডিভাইসে লাইভ আপডেট পেতে Google দিয়ে যুক্ত হোন অথবা অফলাইনে সরাসরি PIN দিয়ে ঢুকুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        GoogleSignInButton(
                            onAuthSuccess = {
                                authErrorMsg = null
                                onGoogleSignInSuccess()
                            },
                            onAuthError = { msg -> authErrorMsg = msg }
                        )
                        AnimatedVisibility(visible = authErrorMsg != null) {
                            Text(
                                text = authErrorMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralDue
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = "অ্যাডমিন PIN দিন",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = NeonCyan
            )

            Spacer(Modifier.height(12.dp))

            // PIN dots
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(4) { idx ->
                    val filled = idx < entered.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) NeonCyan else NavyElevated)
                    )
                }
            }

            AnimatedVisibility(visible = pinErrorMsg != null) {
                Text(
                    text = pinErrorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = CoralDue,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            // Numeric Keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("C", "0", "DEL")
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
                    ) {
                        row.forEach { key ->
                            Surface(
                                shape = CircleShape,
                                color = NavyCard,
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        pinErrorMsg = null
                                        when (key) {
                                            "C" -> entered = ""
                                            "DEL" -> if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                            else -> if (entered.length < 4) entered += key
                                        }
                                    }
                                    .testTag("pin_key_$key")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (key == "DEL") {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = "মুছুন",
                                            tint = GoldLight
                                        )
                                    } else {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = SpaceGrotesk,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (key == "C") CoralDue else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
