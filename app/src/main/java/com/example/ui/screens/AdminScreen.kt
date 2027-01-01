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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.Customer
import com.example.data.PaymentChannel
import com.example.data.Product
import com.example.ui.CloudSyncState
import com.example.ui.GoogleSignInButton
import com.example.ui.ShopSnapshot
import com.example.ui.ShopViewModel
import com.example.ui.signOutFromGoogle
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
            syncingCloud = snapshot.syncingCloud,
            cloudSyncState = snapshot.cloudSyncState,
            cloudSyncError = snapshot.cloudSyncError,
            lastSyncedAt = snapshot.lastSyncedAt,
            authError = snapshot.authError,
            onVerifyPin = { pin -> viewModel.verifyAdminPin(pin) },
            onGoogleSignInStart = { viewModel.setAuthError(null) },
            onGoogleSignInSuccess = { viewModel.onGoogleSignInCompleted() },
            onGoogleSignInError = { viewModel.setAuthError(it) },
            onSignOut = { viewModel.onSignedOut(lockAdminPanel = false) }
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
                            snapshot.syncingCloud || snapshot.cloudSyncState == CloudSyncState.SYNCING ->
                                "ব্যাকগ্রাউন্ডে সিঙ্ক হচ্ছে..."
                            snapshot.cloudSyncState == CloudSyncState.FAILED ->
                                "সিঙ্ক ব্যর্থ • অফলাইন চালু"
                            pendingCount > 0 ->
                                "পেন্ডিং ($pendingCount টি বাকি)"
                            snapshot.isCloudSignedIn ->
                                "সিঙ্ক সম্পন্ন • ${snapshot.signedInEmail ?: "Google"}"
                            else ->
                                "অফলাইন লোকাল মোড"
                        }
                        val statusColor = when {
                            snapshot.syncingCloud || snapshot.cloudSyncState == CloudSyncState.SYNCING -> NeonCyan
                            snapshot.cloudSyncState == CloudSyncState.FAILED -> CoralDue
                            pendingCount > 0 -> GoldPrimary
                            else -> EmeraldPaid
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
    syncingCloud: Boolean,
    cloudSyncState: CloudSyncState,
    cloudSyncError: String?,
    lastSyncedAt: String?,
    authError: String?,
    onVerifyPin: (String) -> Boolean,
    onGoogleSignInStart: () -> Unit,
    onGoogleSignInSuccess: () -> Unit,
    onGoogleSignInError: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var entered by remember { mutableStateOf("") }
    var pinErrorMsg by remember { mutableStateOf<String?>(null) }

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
            val gateSyncColor = when {
                !isCloudSignedIn -> NeonCyan
                syncingCloud || cloudSyncState == CloudSyncState.SYNCING -> NeonCyan
                cloudSyncState == CloudSyncState.FAILED -> CoralDue
                else -> EmeraldPaid
            }
            val gateIcon = when {
                !isCloudSignedIn -> Icons.Rounded.CloudQueue
                syncingCloud || cloudSyncState == CloudSyncState.SYNCING -> Icons.Rounded.CloudSync
                cloudSyncState == CloudSyncState.FAILED -> Icons.Rounded.CloudOff
                else -> Icons.Rounded.CloudDone
            }
            val gateSyncText = when {
                syncingCloud || cloudSyncState == CloudSyncState.SYNCING -> "সিঙ্ক হচ্ছে..."
                cloudSyncState == CloudSyncState.FAILED -> "সিঙ্ক ব্যর্থ"
                cloudSyncState == CloudSyncState.SYNCED -> "সিঙ্ক সম্পন্ন"
                else -> "সংযুক্ত"
            }

            Surface(
                color = NavyCard,
                border = BorderStroke(
                    1.dp,
                    when {
                        isCloudSignedIn && cloudSyncState == CloudSyncState.FAILED -> CoralDue.copy(alpha = 0.55f)
                        isCloudSignedIn -> EmeraldPaid.copy(alpha = 0.5f)
                        else -> NavyBorder
                    }
                ),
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
                            imageVector = gateIcon,
                            contentDescription = "ক্লাউড সিঙ্ক",
                            tint = gateSyncColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isCloudSignedIn) (signedInEmail ?: "Google অ্যাকাউন্ট") else "অফলাইন লোকাল মোড",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isCloudSignedIn) MaterialTheme.colorScheme.onSurface else GoldLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isCloudSignedIn) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = EmeraldPaid.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, EmeraldPaid.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = "লগইন হয়েছে",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldPaid,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (isCloudSignedIn) {
                        Text(
                            text = "স্ট্যাটাস: $gateSyncText • লাস্ট সিঙ্ক: ${lastSyncedAt ?: "এখনও হয়নি"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = gateSyncColor
                        )
                        cloudSyncError?.takeIf { cloudSyncState == CloudSyncState.FAILED }?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralDue
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                signOutFromGoogle(credentialManager, scope) {
                                    onSignOut()
                                }
                            },
                            border = BorderStroke(1.dp, CoralDue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gate_sign_out_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "লগ আউট",
                                tint = CoralDue,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("  লগ আউট / অ্যাকাউন্ট বদলান", color = CoralDue)
                        }
                    } else {
                        Text(
                            text = "ক্লাউড ব্যাকআপ ও অটো-সিঙ্কের জন্য Google দিয়ে যুক্ত হোন অথবা অফলাইনে সরাসরি PIN দিয়ে ঢুকুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        GoogleSignInButton(
                            onClickStart = onGoogleSignInStart,
                            onAuthSuccess = onGoogleSignInSuccess,
                            onAuthError = onGoogleSignInError
                        )
                        AnimatedVisibility(visible = !authError.isNullOrBlank()) {
                            Surface(
                                color = CoralDue.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, CoralDue.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = authError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CoralDue,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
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
