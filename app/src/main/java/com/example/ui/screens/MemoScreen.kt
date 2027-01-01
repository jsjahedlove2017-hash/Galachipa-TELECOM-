package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Category
import com.example.data.Customer
import com.example.data.Memo
import com.example.data.MemoItem
import com.example.data.PaymentChannel
import com.example.data.Product
import com.example.data.ProductUnit
import com.example.ui.ShopSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UndeliveredMemoEditorDialog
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MemoScreen(
    snapshot: ShopSnapshot,
    adminUnlocked: Boolean,
    onAddCartProduct: (Product, Double) -> Unit,
    onAddManualCartItem: (MemoItem) -> Unit,
    onUpdateCartItem: (Int, MemoItem) -> Unit,
    onRemoveCartItem: (Int) -> Unit,
    onClearCart: () -> Unit,
    onSaveMemo: (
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
    ) -> Unit,
    onUpdateMemoWithItems: (
        oldMemo: Memo,
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        customerRoute: String,
        items: List<MemoItem>,
        discount: Double,
        paidAmount: Double,
        channel: PaymentChannel,
        dueDateStr: String?,
        notes: String?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onMarkDelivered: (Memo) -> Unit = {},
    voicePrefillCustomerName: String? = null,
    voicePrefillCustomerPhone: String? = null,
    voicePrefillMatchedCustomer: Customer? = null,
    voicePrefillTrigger: Int = 0,
    onVoiceAddDue: (customerName: String, matched: Customer?, amount: Double, note: String) -> Unit = { _, _, _, _ -> },
    onVoiceRecordPayment: (customer: Customer, amount: Double, channel: PaymentChannel, note: String) -> Unit = { _, _, _, _ -> },
    onVoiceUpdateStock: (product: Product, newStock: Double) -> Unit = { _, _ -> },
    onVoiceAddProduct: (name: String, category: Category?, unit: String, buyPrice: Double, sellPrice: Double, stock: Double) -> Unit = { _, _, _, _, _, _ -> },
    onVoiceOpenRouteDue: (route: String?) -> Unit = {}
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val suggestionBringIntoView = remember { BringIntoViewRequester() }
    val prevDueBringIntoView = remember { BringIntoViewRequester() }

    var dateStr by remember { mutableStateOf(Formatters.todayStr()) }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerAddress by remember { mutableStateOf("") }
    var customerRoute by remember { mutableStateOf("") }
    var matchedCustomer by remember { mutableStateOf<Customer?>(null) }
    var includePreviousDue by remember { mutableStateOf(false) }

    LaunchedEffect(voicePrefillTrigger) {
        if (voicePrefillTrigger > 0) {
            if (voicePrefillMatchedCustomer != null) {
                matchedCustomer = voicePrefillMatchedCustomer
                customerName = voicePrefillMatchedCustomer.name
                customerPhone = voicePrefillMatchedCustomer.phone
                customerAddress = voicePrefillMatchedCustomer.address
                customerRoute = voicePrefillMatchedCustomer.routeGroup
            } else {
                if (!voicePrefillCustomerName.isNullOrBlank()) customerName = voicePrefillCustomerName
                if (!voicePrefillCustomerPhone.isNullOrBlank()) customerPhone = voicePrefillCustomerPhone
            }
        }
    }

    val lineItems = snapshot.cartItems
    var discountInput by remember { mutableStateOf("") }
    var paidInput by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf(PaymentChannel.CASH) }
    var dueDateStr by remember { mutableStateOf("") }
    var delivered by remember { mutableStateOf(true) }
    var staffName by remember { mutableStateOf("Admin") }
    var notes by remember { mutableStateOf("") }

    var showProductPicker by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var showVoiceAssistant by remember { mutableStateOf(false) }
    var editingQtyItemIndex by remember { mutableStateOf<Int?>(null) }
    var editingUndeliveredMemo by remember { mutableStateOf<Memo?>(null) }
    var confirmDeliverMemo by remember { mutableStateOf<Memo?>(null) }
    var historyStatusFilter by remember { mutableStateOf("ALL") }
    var historyRouteFilter by remember { mutableStateOf<String?>(null) }
    var previewMemo by remember { mutableStateOf<Memo?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val normalizedPhoneQuery = remember(customerPhone) { Formatters.normalizePhone(customerPhone) }
    val canonicalPhoneQuery = remember(customerPhone) { Formatters.canonicalPhone(customerPhone) }

    // Auto-fill when canonical phone number matches an existing synced/local customer (prevents duplicates)
    LaunchedEffect(canonicalPhoneQuery, adminUnlocked, snapshot.customers) {
        if (!adminUnlocked || canonicalPhoneQuery.length < 6) return@LaunchedEffect
        val exact = snapshot.customers.firstOrNull {
            val p = Formatters.canonicalPhone(it.phone)
            p.isNotEmpty() && p == canonicalPhoneQuery
        }
        if (exact != null && matchedCustomer?.id != exact.id) {
            matchedCustomer = exact
            customerName = exact.name
            customerAddress = exact.address
            customerRoute = exact.routeGroup
            includePreviousDue = false
        }
    }

    val customerSuggestions = remember(
        snapshot.customers,
        customerName,
        customerPhone,
        normalizedPhoneQuery,
        adminUnlocked,
        matchedCustomer
    ) {
        if (!adminUnlocked || matchedCustomer != null) return@remember emptyList()
        val rawPhone = customerPhone.trim()
        val rawName = customerName.trim()
        when {
            normalizedPhoneQuery.isNotEmpty() -> {
                snapshot.customers
                    .filter { Formatters.normalizePhone(it.phone).contains(normalizedPhoneQuery) }
                    .sortedWith(
                        compareByDescending<Customer> {
                            Formatters.normalizePhone(it.phone).startsWith(normalizedPhoneQuery)
                        }.thenByDescending { it.totalDue }
                    )
                    .take(6)
            }
            rawPhone.isNotEmpty() -> {
                snapshot.customers
                    .filter {
                        it.name.contains(rawPhone, ignoreCase = true) ||
                            it.routeGroup.contains(rawPhone, ignoreCase = true) ||
                            it.address.contains(rawPhone, ignoreCase = true)
                    }
                    .take(6)
            }
            rawName.isNotEmpty() -> {
                snapshot.customers
                    .filter {
                        it.name.contains(rawName, ignoreCase = true) ||
                            it.routeGroup.contains(rawName, ignoreCase = true) ||
                            it.address.contains(rawName, ignoreCase = true)
                    }
                    .sortedByDescending { it.totalDue }
                    .take(6)
            }
            else -> emptyList()
        }
    }

    LaunchedEffect(customerSuggestions.size) {
        if (customerSuggestions.isNotEmpty()) {
            delay(80)
            suggestionBringIntoView.bringIntoView()
        }
    }

    val subtotal = lineItems.sumOf { it.lineTotal }
    val discount = (discountInput.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val total = (subtotal - discount).coerceAtLeast(0.0)
    val prevDue = if (adminUnlocked) (matchedCustomer?.totalDue ?: 0.0).coerceAtLeast(0.0) else 0.0
    val effectiveIncludePrevDue = includePreviousDue && prevDue > 0.0
    val grandTotal = if (effectiveIncludePrevDue) total + prevDue else total
    val paid = if (paidInput.isBlank()) grandTotal else (paidInput.toDoubleOrNull() ?: 0.0).coerceIn(0.0, grandTotal)
    val due = (grandTotal - paid).coerceAtLeast(0.0)

    LaunchedEffect(matchedCustomer?.id, prevDue) {
        if (matchedCustomer != null && prevDue > 0.0) {
            delay(100)
            prevDueBringIntoView.bringIntoView()
        }
    }

    fun pickDate(onPicked: (String) -> Unit) {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            context,
            { _, year, month, day ->
                onPicked("%04d-%02d-%02d".format(year, month + 1, day))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "অর্ডার ও ডিজিটাল মেমো",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = GoldLight
                    )
                    Text(
                        text = "ডিফল্ট প্রিন্ট সাইজ: ${snapshot.defaultPrintSize.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = { showVoiceAssistant = true },
                    modifier = Modifier.testTag("memo_voice_assistant_btn")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = NeonCyan.copy(alpha = 0.16f),
                        border = BorderStroke(1.2.dp, NeonCyan.copy(alpha = 0.8f)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "ভয়েস অ্যাসিস্ট্যান্ট",
                                tint = NeonCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // Customer Card (Auto-save & Auto-fill + Previous Due Warning)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NavyCard,
                border = BorderStroke(1.dp, NavyBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("কাস্টমার তথ্য", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = NeonCyan)
                        OutlinedButton(
                            onClick = { pickDate { dateStr = it } },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NavyBorder)
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = "তারিখ", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(Formatters.displayDate(dateStr), style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = {
                            customerPhone = it
                            matchedCustomer = null
                            includePreviousDue = false
                        },
                        label = { Text("মোবাইল নম্বর (লিখলে অটো-ফিল)") },
                        placeholder = { Text("যেমন: 017xxxxxxxx") },
                        trailingIcon = {
                            if (customerPhone.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        customerPhone = ""
                                        matchedCustomer = null
                                        includePreviousDue = false
                                    }
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "নম্বর মুছুন", tint = TextSecondary)
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memo_customer_phone")
                    )

                    if (!adminUnlocked && customerPhone.isNotBlank()) {
                        Surface(
                            color = NavyElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NavyBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = "সুরক্ষিত", tint = GoldLight, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "পুরাতন কাস্টমার অটো-ফিল ও বকেয়া দেখতে অ্যাডমিন আনলক করুন",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    // Live Customer Suggestion Dropdown directly under phone field
                    AnimatedVisibility(visible = adminUnlocked && customerSuggestions.isNotEmpty()) {
                        Surface(
                            color = NavyElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(suggestionBringIntoView)
                                .testTag("memo_customer_suggestions")
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "ম্যাচিং কাস্টমার (${customerSuggestions.size}) — ট্যাপ করে অটো-ফিল করুন",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = NeonCyan,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                customerSuggestions.forEach { cust ->
                                    Surface(
                                        color = NavyCard,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (cust.totalDue > 0) CoralDue.copy(alpha = 0.45f) else NavyBorder
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                matchedCustomer = cust
                                                customerName = cust.name
                                                customerPhone = cust.phone
                                                customerAddress = cust.address
                                                customerRoute = cust.routeGroup
                                                includePreviousDue = false
                                                keyboardController?.hide()
                                                coroutineScope.launch {
                                                    delay(120)
                                                    if (cust.totalDue > 0) prevDueBringIntoView.bringIntoView()
                                                }
                                            }
                                            .testTag("memo_suggestion_${cust.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        cust.name,
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = GoldLight,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (cust.routeGroup.isNotBlank()) {
                                                        Surface(
                                                            color = NeonCyan.copy(alpha = 0.14f),
                                                            shape = RoundedCornerShape(6.dp)
                                                        ) {
                                                            Text(
                                                                cust.routeGroup,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = NeonCyan,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = buildString {
                                                        append(cust.phone.ifBlank { "নম্বর নেই" })
                                                        if (cust.address.isNotBlank()) append(" • ${cust.address}")
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Surface(
                                                color = if (cust.totalDue > 0) CoralDue.copy(alpha = 0.16f) else EmeraldPaid.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = if (cust.totalDue > 0) "বাকি: ${Formatters.taka(cust.totalDue)}" else "পরিশোধিত",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                                    color = if (cust.totalDue > 0) CoralDue else EmeraldPaid,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Matched Customer Summary Badge + Previous Due Indicator
                    if (adminUnlocked) {
                        matchedCustomer?.let { cust ->
                            Surface(
                                color = if (cust.totalDue > 0) CoralDue.copy(alpha = 0.10f) else EmeraldPaid.copy(alpha = 0.10f),
                                border = BorderStroke(
                                    1.dp,
                                    if (cust.totalDue > 0) CoralDue.copy(alpha = 0.6f) else EmeraldPaid.copy(alpha = 0.55f)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("memo_matched_customer_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (cust.totalDue > 0) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                                                contentDescription = "কাস্টমার স্ট্যাটাস",
                                                tint = if (cust.totalDue > 0) CoralDue else EmeraldPaid,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "পুরাতন কাস্টমার: ${cust.name}",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (cust.totalDue > 0) GoldLight else EmeraldPaid,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = if (cust.totalDue > 0)
                                                "আগের বকেয়া: ${Formatters.taka(cust.totalDue)}" +
                                                    (cust.routeGroup.takeIf { it.isNotBlank() }?.let { " • রুট: $it" } ?: "")
                                            else
                                                "আগের বকেয়া নেই (৳0)" +
                                                    (cust.routeGroup.takeIf { it.isNotBlank() }?.let { " • রুট: $it" } ?: ""),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                            color = if (cust.totalDue > 0) CoralDue else EmeraldPaid
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            matchedCustomer = null
                                            includePreviousDue = false
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "কাস্টমার নির্বাচন বাতিল", tint = TextSecondary)
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customerName,
                        onValueChange = {
                            customerName = it
                            if (matchedCustomer != null && it != matchedCustomer?.name) {
                                matchedCustomer = null
                                includePreviousDue = false
                            }
                        },
                        label = { Text("কাস্টমারের নাম *") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memo_customer_name")
                    )

                    OutlinedTextField(
                        value = customerAddress,
                        onValueChange = { customerAddress = it },
                        label = { Text("ঠিকানা") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memo_customer_address")
                    )

                    OutlinedTextField(
                        value = customerRoute,
                        onValueChange = { customerRoute = it },
                        label = { Text("রুট / এলাকা / বাজার") },
                        leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = "রুট", tint = NeonCyan, modifier = Modifier.size(18.dp)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memo_customer_route")
                    )

                    if (adminUnlocked && snapshot.allRouteGroups.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(snapshot.allRouteGroups) { route ->
                                FilterChip(
                                    selected = customerRoute.equals(route, ignoreCase = true),
                                    onClick = { customerRoute = if (customerRoute == route) "" else route },
                                    label = { Text(route, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NeonCyan,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }

                    // Prominent Previous Due Include Toggle
                    if (adminUnlocked && matchedCustomer != null && prevDue > 0.0) {
                        Surface(
                            color = CoralDue.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CoralDue.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(prevDueBringIntoView)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = "আগের বকেয়া", tint = CoralDue, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "আগের বকেয়া: ${Formatters.taka(prevDue)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                        color = CoralDue
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "আগের বকেয়া এই মেমোতে যুক্ত করব কি না?",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (includePreviousDue)
                                                "যুক্ত হবে • মোট পাওনা: ${Formatters.taka(total + prevDue)} (ডাবল কাউন্ট হবে না)"
                                            else
                                                "আলাদা থাকবে • শুধু বর্তমান বিলের হিসাব হবে",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (includePreviousDue) GoldLight else TextSecondary
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = includePreviousDue,
                                        onCheckedChange = { includePreviousDue = it },
                                        modifier = Modifier.testTag("memo_include_prev_due_switch")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Items Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NavyCard,
                border = BorderStroke(1.dp, NavyBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("পণ্য তালিকা (${lineItems.size})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = NeonCyan)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showManualDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GoldPrimary),
                                modifier = Modifier.testTag("memo_add_manual_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "ম্যানুয়াল আইটেম", tint = GoldLight, modifier = Modifier.size(16.dp))
                                Text("ম্যানুয়াল", color = GoldLight, style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = { showProductPicker = true },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("memo_pick_product_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "পণ্য যোগ", modifier = Modifier.size(16.dp))
                                Text("পণ্য", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (lineItems.isEmpty()) {
                        Text(
                            text = "ক্যাটালগ থেকে পণ্য যোগ করুন অথবা '+' ম্যানুয়াল আইটেম লিখুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        lineItems.forEachIndexed { idx, item ->
                            Surface(
                                color = NavyElevated,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingQtyItemIndex = idx }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${Formatters.qty(item.qty)} ${item.unit} × ${Formatters.taka(item.price)}  (এডিট করতে ট্যাপ করুন)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Text(
                                        text = Formatters.taka(item.lineTotal),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                        color = GoldLight
                                    )
                                    IconButton(onClick = { onRemoveCartItem(idx) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "সরিয়ে ফেলুন", tint = CoralDue, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onClearCart) {
                                Icon(Icons.Rounded.Delete, contentDescription = "কার্ট খালি", tint = CoralDue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("সব মুছুন", color = CoralDue)
                            }
                        }
                    }
                }
            }
        }

        // Billing & Payment Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NavyCard,
                border = BorderStroke(1.dp, NavyBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = discountInput,
                            onValueChange = { discountInput = it },
                            label = { Text("ডিসকাউন্ট (৳)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("memo_discount_input")
                        )
                        OutlinedTextField(
                            value = paidInput,
                            onValueChange = { paidInput = it },
                            label = { Text("জমা টাকা (৳)") },
                            placeholder = { Text(Formatters.qty(grandTotal)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("memo_paid_input")
                        )
                    }

                    Text("পেমেন্ট চ্যানেল", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PaymentChannel.entries) { ch ->
                            FilterChip(
                                selected = channel == ch,
                                onClick = { channel = ch },
                                label = { Text(ch.labelBn) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldPrimary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier.testTag("memo_channel_${ch.key}")
                            )
                        }
                    }

                    if (due > 0) {
                        OutlinedButton(
                            onClick = { pickDate { dueDateStr = it } },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CoralDue),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = "ডিউ তারিখ", tint = CoralDue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (dueDateStr.isBlank()) "কবে টাকা দিবে? (ডিউ তারিখ নির্বাচন)" else "ডিউ তারিখ: ${Formatters.displayDate(dueDateStr)}",
                                color = CoralDue
                            )
                        }
                    }

                    Text("ডেলিভারি স্ট্যাটাস নির্বাচন করুন", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = if (delivered) EmeraldPaid.copy(alpha = 0.22f) else NavyElevated,
                            border = BorderStroke(if (delivered) 2.dp else 1.dp, if (delivered) EmeraldPaid else NavyBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .clickable { delivered = true }
                                .testTag("memo_status_delivered")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.LocalShipping,
                                    contentDescription = "ডেলিভারি",
                                    tint = if (delivered) EmeraldPaid else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "ডেলিভারি",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (delivered) EmeraldPaid else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            color = if (!delivered) GoldPrimary.copy(alpha = 0.22f) else NavyElevated,
                            border = BorderStroke(if (!delivered) 2.dp else 1.dp, if (!delivered) GoldPrimary else NavyBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .clickable { delivered = false }
                                .testTag("memo_status_undelivered")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Schedule,
                                    contentDescription = "আনডেলিভারি",
                                    tint = if (!delivered) GoldLight else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "আনডেলিভারি",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (!delivered) GoldLight else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (!delivered) {
                        Text(
                            text = "পণ্য এখনই স্টক থেকে সমন্বয় হবে। পরে অ্যাডমিন প্যানেল থেকে 'ডেলিভারি করুন' চাপলে স্টক আবার কাটা হবে না।",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldLight
                        )
                    }

                    if (adminUnlocked && snapshot.staff.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = staffName == "Admin",
                                    onClick = { staffName = "Admin" },
                                    label = { Text("Admin") }
                                )
                            }
                            items(snapshot.staff) { st ->
                                FilterChip(
                                    selected = staffName == st.name,
                                    onClick = { staffName = st.name },
                                    label = { Text(st.name) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = NavyBorder)
                    SummaryLine("সাব-টোটাল", Formatters.taka(subtotal), MaterialTheme.colorScheme.onSurface)
                    if (discount > 0) {
                        SummaryLine("ডিসকাউন্ট", "- ${Formatters.taka(discount)}", TextSecondary)
                    }
                    SummaryLine("বর্তমান বিল", Formatters.taka(total), GoldLight, bold = true)
                    if (prevDue > 0) {
                        if (effectiveIncludePrevDue) {
                            SummaryLine("আগের বকেয়া", "+ ${Formatters.taka(prevDue)}", CoralDue)
                            SummaryLine("মোট পাওনা", Formatters.taka(grandTotal), GoldLight, bold = true)
                        } else {
                            SummaryLine("আগের বকেয়া (আলাদা হিসাব)", Formatters.taka(prevDue), TextSecondary)
                        }
                    }
                    SummaryLine("জমা (${channel.labelBn})", Formatters.taka(paid), EmeraldPaid)
                    if (due > 0) {
                        SummaryLine("নতুন বকেয়া", Formatters.taka(due), CoralDue, bold = true)
                    } else {
                        SummaryLine("নতুন বকেয়া", "৳0 (পরিশোধিত)", EmeraldPaid, bold = true)
                    }

                    validationError?.let {
                        Text(it, color = CoralDue, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = {
                            if (customerName.isBlank()) {
                                validationError = "কাস্টমারের নাম লিখুন"
                                return@Button
                            }
                            if (lineItems.isEmpty()) {
                                validationError = "কমপক্ষে একটি পণ্য যোগ করুন"
                                return@Button
                            }
                            validationError = null
                            keyboardController?.hide()
                            onSaveMemo(
                                dateStr,
                                customerName,
                                customerPhone,
                                customerAddress,
                                customerRoute,
                                matchedCustomer,
                                lineItems.toList(),
                                discount,
                                paid,
                                effectiveIncludePrevDue,
                                channel,
                                dueDateStr.takeIf { it.isNotBlank() },
                                delivered,
                                staffName,
                                notes.takeIf { it.isNotBlank() }
                            ) { saved ->
                                previewMemo = saved
                                discountInput = ""
                                paidInput = ""
                                dueDateStr = ""
                                notes = ""
                                matchedCustomer = null
                                includePreviousDue = false
                                delivered = true
                                customerName = ""
                                customerPhone = ""
                                customerAddress = ""
                                customerRoute = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = MaterialTheme.colorScheme.onSecondary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_memo_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "সেভ মেমো")
                        Spacer(Modifier.width(8.dp))
                        Text("মেমো সেভ ও প্রিন্ট করুন", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }

        // Memo History Section underneath (protected inside Admin for customer privacy)
        if (!adminUnlocked) {
            item {
                Spacer(Modifier.height(6.dp))
                EmptyStateCard(
                    title = "মেমো হিস্ট্রি ও বাকির হিসাব সুরক্ষিত",
                    message = "কাস্টমারের ফোন নম্বর, ঠিকানা ও পুরাতন মেমো হিস্ট্রি শুধুমাত্র অ্যাডমিন প্যানেলে লগইন করলে দেখা যাবে।",
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong
                )
            }
        } else {
            val undeliveredTotal = snapshot.memos.count { !it.delivered }
            val deliveredTotal = snapshot.memos.count { it.delivered }
            val historyMemos = snapshot.memos.filter { memo ->
                val statusOk = when (historyStatusFilter) {
                    "UNDELIVERED" -> !memo.delivered
                    "DELIVERED" -> memo.delivered
                    else -> true
                }
                val routeOk = historyRouteFilter == null || memo.customerRoute.equals(historyRouteFilter, ignoreCase = true)
                statusOk && routeOk
            }

            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "মেমো হিস্ট্রি (${snapshot.memos.size})",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = GoldLight
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = historyStatusFilter == "ALL",
                            onClick = { historyStatusFilter = "ALL" },
                            label = { Text("সব (${snapshot.memos.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("history_filter_all")
                        )
                    }
                    item {
                        FilterChip(
                            selected = historyStatusFilter == "UNDELIVERED",
                            onClick = { historyStatusFilter = "UNDELIVERED" },
                            label = { Text("আনডেলিভারি ($undeliveredTotal)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldPrimary,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier.testTag("history_filter_undelivered")
                        )
                    }
                    item {
                        FilterChip(
                            selected = historyStatusFilter == "DELIVERED",
                            onClick = { historyStatusFilter = "DELIVERED" },
                            label = { Text("ডেলিভারি ($deliveredTotal)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldPaid,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("history_filter_delivered")
                        )
                    }
                }
            }
            if (snapshot.allRouteGroups.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = historyRouteFilter == null,
                                onClick = { historyRouteFilter = null },
                                label = { Text("সব রুট") }
                            )
                        }
                        items(snapshot.allRouteGroups) { route ->
                            FilterChip(
                                selected = historyRouteFilter == route,
                                onClick = { historyRouteFilter = if (historyRouteFilter == route) null else route },
                                label = { Text(route, maxLines = 1) }
                            )
                        }
                    }
                }
            }

            if (historyMemos.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "কোনো মেমো পাওয়া যায়নি",
                        message = if (historyStatusFilter == "UNDELIVERED") "সব মেমোর ডেলিভারি সম্পন্ন হয়েছে।" else "ফিল্টার বদলান অথবা নতুন মেমো তৈরি করুন।",
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong
                    )
                }
            } else {
                items(historyMemos, key = { it.id }) { memo ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = NavyCard,
                        border = BorderStroke(
                            1.dp,
                            if (!memo.delivered) GoldPrimary.copy(alpha = 0.6f)
                            else if (memo.dueAmount > 0) CoralDue.copy(alpha = 0.45f) else NavyBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { previewMemo = memo }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            memo.memoNumber,
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                            color = NeonCyan
                                        )
                                        Text(
                                            Formatters.displayDate(memo.dateStr),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                        Surface(
                                            color = if (memo.delivered) EmeraldPaid.copy(alpha = 0.16f) else GoldPrimary.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (memo.delivered) "ডেলিভারি" else "আনডেলিভারি",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (memo.delivered) EmeraldPaid else GoldLight,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        buildString {
                                            append("${memo.customerName} (${memo.customerPhone.ifBlank { "—" }})")
                                            if (memo.customerRoute.isNotBlank()) append(" • ${memo.customerRoute}")
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "মোট: ${Formatters.taka(memo.totalAmount)} • জমা: ${Formatters.taka(memo.paidAmount)}" +
                                            if (memo.dueAmount > 0) " • বাকি: ${Formatters.taka(memo.dueAmount)}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (memo.dueAmount > 0) CoralDue else EmeraldPaid
                                    )
                                    if (memo.delivered && !memo.deliveredAt.isNullOrBlank()) {
                                        Text(
                                            text = "ডেলিভারি সময়: ${memo.deliveredAt}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                IconButton(onClick = { previewMemo = memo }) {
                                    Icon(Icons.Rounded.Print, contentDescription = "মেমো প্রিন্ট ও শেয়ার", tint = GoldLight)
                                }
                            }
                            if (!memo.delivered) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { editingUndeliveredMemo = memo },
                                        border = BorderStroke(1.dp, NeonCyan),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("history_edit_${memo.id}")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "এডিট", tint = NeonCyan, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("এডিট (পণ্য)", color = NeonCyan, style = MaterialTheme.typography.labelMedium)
                                    }
                                    Button(
                                        onClick = { confirmDeliverMemo = memo },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("history_deliver_${memo.id}")
                                    ) {
                                        Icon(Icons.Rounded.LocalShipping, contentDescription = "ডেলিভারি করুন", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("ডেলিভারি করুন", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showProductPicker) {
        ProductPickerDialog(
            products = snapshot.products,
            onDismiss = { showProductPicker = false },
            onSelect = { prod ->
                onAddCartProduct(prod, 1.0)
                showProductPicker = false
            }
        )
    }

    if (showManualDialog) {
        ManualMemoItemDialog(
            onDismiss = { showManualDialog = false },
            onAdd = { item ->
                onAddManualCartItem(item)
                showManualDialog = false
            }
        )
    }

    editingQtyItemIndex?.let { idx ->
        val item = lineItems.getOrNull(idx)
        if (item != null) {
            EditMemoItemDialog(
                item = item,
                onDismiss = { editingQtyItemIndex = null },
                onSave = { updated ->
                    onUpdateCartItem(idx, updated)
                    editingQtyItemIndex = null
                }
            )
        }
    }

    editingUndeliveredMemo?.let { memo ->
        UndeliveredMemoEditorDialog(
            memo = memo,
            products = snapshot.products,
            availableRoutes = snapshot.allRouteGroups,
            onDismiss = { editingUndeliveredMemo = null },
            onSave = { name, phone, addr, route, items, disc, paid, ch, dueDate, note ->
                onUpdateMemoWithItems(memo, name, phone, addr, route, items, disc, paid, ch, dueDate, note)
                editingUndeliveredMemo = null
            }
        )
    }

    confirmDeliverMemo?.let { memo ->
        AlertDialog(
            onDismissRequest = { confirmDeliverMemo = null },
            containerColor = NavyCard,
            title = { Text("ডেলিভারি নিশ্চিত করুন", color = GoldLight) },
            text = {
                Text(
                    "মেমো ${memo.memoNumber} (${memo.customerName}) কি ডেলিভারি সম্পন্ন হিসেবে মার্ক করবেন? স্টক পুনরায় কাটা হবে না।",
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMarkDelivered(memo)
                        confirmDeliverMemo = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid)
                ) { Text("হ্যাঁ, ডেলিভারি সম্পন্ন") }
            },
            dismissButton = { TextButton(onClick = { confirmDeliverMemo = null }) { Text("বাতিল") } }
        )
    }

    previewMemo?.let { memo ->
        MemoPreviewDialog(
            memo = memo,
            defaultPrintSize = snapshot.defaultPrintSize,
            onDismiss = { previewMemo = null }
        )
    }

    if (showVoiceAssistant) {
        VoiceAssistantDialog(
            snapshot = snapshot,
            adminUnlocked = adminUnlocked,
            activeCustomer = matchedCustomer,
            onDismiss = { showVoiceAssistant = false },
            onConfirmMemo = { vName, vPhone, vMatched, vItems ->
                if (vMatched != null) {
                    matchedCustomer = vMatched
                    customerName = vMatched.name
                    customerPhone = vMatched.phone
                    customerAddress = vMatched.address
                    customerRoute = vMatched.routeGroup
                } else {
                    if (vName.isNotBlank()) customerName = vName
                    if (vPhone.isNotBlank()) customerPhone = vPhone
                }
                vItems.forEach { vi ->
                    val prod = vi.matchedProduct
                    if (prod != null) {
                        onAddCartProduct(prod, vi.qty)
                    } else {
                        onAddManualCartItem(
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
            },
            onConfirmAddDue = onVoiceAddDue,
            onConfirmPayment = onVoiceRecordPayment,
            onConfirmUpdateStock = onVoiceUpdateStock,
            onConfirmAddProduct = onVoiceAddProduct,
            onConfirmRouteDue = onVoiceOpenRouteDue
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: String, color: androidx.compose.ui.graphics.Color, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium,
            color = if (bold) color else TextSecondary
        )
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.bodyMedium.copy(fontFamily = SpaceGrotesk),
            color = color
        )
    }
}

@Composable
private fun ProductPickerDialog(
    products: List<Product>,
    onDismiss: () -> Unit,
    onSelect: (Product) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(products, query) {
        if (query.isBlank()) products.take(40)
        else products.filter {
            it.name.contains(query, true) || it.subcategory.contains(query, true)
        }.take(40)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text("পণ্য নির্বাচন করুন", color = GoldLight) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("নাম লিখুন...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "সার্চ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard("কিছু পাওয়া যায়নি", "ম্যানুয়াল আইটেম যোগ করুন।", Icons.Rounded.Inventory2)
                        }
                    } else {
                        items(filtered, key = { it.id }) { prod ->
                            Surface(
                                color = NavyElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(prod) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prod.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("স্টক: ${Formatters.qty(prod.stock)} ${prod.unit}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                    Text(
                                        if (prod.sellingPrice > 0) Formatters.taka(prod.sellingPrice) else "এডিট",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = SpaceGrotesk),
                                        color = GoldLight
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("বন্ধ করুন") } }
    )
}

@Composable
private fun ManualMemoItemDialog(
    onDismiss: () -> Unit,
    onAdd: (MemoItem) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf(ProductUnit.PIECE.label) }
    var qty by remember { mutableStateOf("1") }
    var price by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text("ম্যানুয়াল আইটেম যোগ করুন", color = GoldLight) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("পণ্যের নাম *") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProductUnit.allLabels.forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("পরিমাণ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("দাম (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = (qty.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.1)
                    val p = (price.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    if (name.isNotBlank()) {
                        onAdd(
                            MemoItem(
                                productId = "",
                                name = name.trim(),
                                unit = unit,
                                qty = q,
                                price = p,
                                purchasePrice = 0.0,
                                lineTotal = q * p,
                                manual = true
                            )
                        )
                    }
                }
            ) { Text("যোগ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
private fun EditMemoItemDialog(
    item: MemoItem,
    onDismiss: () -> Unit,
    onSave: (MemoItem) -> Unit
) {
    var qty by remember(item) { mutableStateOf(Formatters.qty(item.qty)) }
    var price by remember(item) { mutableStateOf(Formatters.qty(item.price)) }
    var unit by remember(item) { mutableStateOf(item.unit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text(item.name, color = GoldLight, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProductUnit.allLabels.forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                    }
                }
                OutlinedTextField(
                    value = qty,
                    onValueChange = { qty = it },
                    label = { Text("পরিমাণ ($unit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = { Text("বিক্রয়মূল্য (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = (qty.toDoubleOrNull() ?: item.qty).coerceAtLeast(0.1)
                    val p = (price.toDoubleOrNull() ?: item.price).coerceAtLeast(0.0)
                    onSave(item.copy(unit = unit, qty = q, price = p, lineTotal = q * p))
                }
            ) { Text("আপডেট") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
