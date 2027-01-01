package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Category
import com.example.data.Customer
import com.example.data.PaymentChannel
import com.example.data.Product
import com.example.data.ProductUnit
import com.example.ui.ShopSnapshot
import com.example.ui.theme.CoralDue
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.TextOnGold
import com.example.ui.theme.TextOnNeon
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters
import com.example.util.VoiceAction
import com.example.util.VoiceMemoItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceActionPreviewCard(
    action: VoiceAction,
    snapshot: ShopSnapshot,
    adminUnlocked: Boolean,
    onConfirmMemo: (customerName: String, customerPhone: String, matched: Customer?, items: List<VoiceMemoItem>) -> Unit,
    onConfirmAddDue: (customerName: String, matched: Customer?, amount: Double, note: String) -> Unit,
    onConfirmPayment: (customer: Customer, amount: Double, channel: PaymentChannel, note: String) -> Unit,
    onConfirmUpdateStock: (product: Product, newStock: Double) -> Unit,
    onConfirmAddProduct: (name: String, category: Category?, unit: String, buyPrice: Double, sellPrice: Double, stock: Double) -> Unit,
    onConfirmRouteDue: (route: String?) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NavyElevated,
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_action_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "প্রিভিউ", tint = NeonCyan, modifier = Modifier.size(18.dp))
                Text(
                    text = "ভয়েস অ্যাকশন প্রিভিউ কার্ড",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = NeonCyan
                )
            }
            Text(
                text = "নিশ্চিত করার আগে নিচের তথ্য যাচাই ও সম্পাদনা করে নিন।",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )

            when (action) {
                is VoiceAction.CreateMemo -> MemoPreviewBody(
                    action = action,
                    adminUnlocked = adminUnlocked,
                    onConfirmMemo = onConfirmMemo
                )

                is VoiceAction.AddCustomerDue -> AddDuePreviewBody(
                    action = action,
                    customers = snapshot.customers,
                    adminUnlocked = adminUnlocked,
                    onConfirmAddDue = onConfirmAddDue
                )

                is VoiceAction.RecordPayment -> PaymentPreviewBody(
                    action = action,
                    customers = snapshot.customers,
                    adminUnlocked = adminUnlocked,
                    onConfirmPayment = onConfirmPayment
                )

                is VoiceAction.UpdateStock -> StockPreviewBody(
                    action = action,
                    products = snapshot.products,
                    adminUnlocked = adminUnlocked,
                    onConfirmUpdateStock = onConfirmUpdateStock
                )

                is VoiceAction.AddProduct -> AddProductPreviewBody(
                    action = action,
                    categories = snapshot.categories,
                    adminUnlocked = adminUnlocked,
                    onConfirmAddProduct = onConfirmAddProduct
                )

                is VoiceAction.FilterRouteDue -> RouteDuePreviewBody(
                    action = action,
                    adminUnlocked = adminUnlocked,
                    onConfirmRouteDue = onConfirmRouteDue
                )

                is VoiceAction.Unrecognized -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = "বোঝা যায়নি", tint = GoldPrimary, modifier = Modifier.size(20.dp))
                        Text(
                            text = action.hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = GoldLight
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminLockedNotice(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CoralDue.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, CoralDue.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = "অ্যাডমিন লক", tint = CoralDue, modifier = Modifier.size(18.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = Color.White)
        }
    }
}

@Composable
private fun MemoPreviewBody(
    action: VoiceAction.CreateMemo,
    adminUnlocked: Boolean,
    onConfirmMemo: (String, String, Customer?, List<VoiceMemoItem>) -> Unit
) {
    var custName by remember(action) { mutableStateOf(action.customerName) }
    var custPhone by remember(action) { mutableStateOf(action.customerPhone) }
    val items = remember(action) { mutableStateListOf(*action.items.toTypedArray()) }
    val estTotal = items.sumOf { it.lineTotal }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = "মেমো", tint = GoldLight, modifier = Modifier.size(18.dp))
        Text("মেমো ড্রাফট", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = GoldLight)
        if (adminUnlocked && action.matchedCustomer != null) {
            Text(
                text = "• কাস্টমার মিলেছে",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldPaid
            )
        }
    }

    OutlinedTextField(
        value = custName,
        onValueChange = { custName = it },
        label = { Text("কাস্টমারের নাম") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("voice_memo_customer_name")
    )
    OutlinedTextField(
        value = custPhone,
        onValueChange = { custPhone = it },
        label = { Text("মোবাইল নম্বর (ঐচ্ছিক)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier.fillMaxWidth().testTag("voice_memo_customer_phone")
    )

    if (items.isEmpty()) {
        Text("কোনো পণ্য পাওয়া যায়নি। কমান্ডে পণ্যের নাম ও সংখ্যা বলুন।", style = MaterialTheme.typography.bodySmall, color = CoralDue)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEachIndexed { idx, item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NavyCard,
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                Text(
                                    text = if (item.matchedProduct != null) "স্টক মিলেছে • ${item.unit}" else "ম্যানুয়াল আইটেম • ${item.unit}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.matchedProduct != null) EmeraldPaid else GoldLight
                                )
                            }
                            IconButton(onClick = { items.removeAt(idx) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "বাদ দিন", tint = CoralDue)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = Formatters.qty(item.qty),
                                onValueChange = { txt ->
                                    val q = txt.toDoubleOrNull() ?: 0.0
                                    items[idx] = item.copy(qty = q.coerceAtLeast(0.0))
                                },
                                label = { Text("পরিমাণ (${item.unit})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = if (item.price > 0) Formatters.qty(item.price) else "",
                                onValueChange = { txt ->
                                    val p = txt.toDoubleOrNull() ?: 0.0
                                    items[idx] = item.copy(price = p.coerceAtLeast(0.0))
                                },
                                label = { Text("দর (৳)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = NavyBorder)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("আনুমানিক মোট", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Text(
                text = Formatters.taka(estTotal),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                color = GoldLight
            )
        }
    }

    Button(
        onClick = {
            val validItems = items.filter { it.qty > 0.0 && it.name.isNotBlank() }
            onConfirmMemo(custName.trim(), custPhone.trim(), action.matchedCustomer, validItems)
        },
        enabled = items.any { it.qty > 0.0 } || custName.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = TextOnNeon),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("voice_confirm_save_btn")
    ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = "নিশ্চিত", modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("মেমো ফর্মে বসান ও নিশ্চিত করুন", fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDuePreviewBody(
    action: VoiceAction.AddCustomerDue,
    customers: List<Customer>,
    adminUnlocked: Boolean,
    onConfirmAddDue: (String, Customer?, Double, String) -> Unit
) {
    if (!adminUnlocked) {
        AdminLockedNotice("বকেয়া এন্ট্রি সেভ করতে অ্যাডমিন প্যানেলে আনলক করুন।")
        return
    }
    var selectedCustomer by remember(action) { mutableStateOf(action.matchedCustomer) }
    var custName by remember(action) { mutableStateOf(action.customerName) }
    var amountText by remember(action) { mutableStateOf(if (action.amount > 0) Formatters.qty(action.amount) else "") }
    var noteText by remember(action) { mutableStateOf(action.note) }
    var expanded by remember { mutableStateOf(false) }

    Text("বকেয়া (Due) এন্ট্রি", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = CoralDue)

    if (customers.isNotEmpty()) {
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
                value = selectedCustomer?.let { "${it.name} (বাকি: ${Formatters.taka(it.totalDue)})" } ?: "নতুন কাস্টমার / বাছাই করুন",
                onValueChange = {},
                readOnly = true,
                label = { Text("কাস্টমার নির্বাচন") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                customers.take(20).forEach { c ->
                    DropdownMenuItem(
                        text = { Text("${c.name} • ${c.phone} (বাকি ${Formatters.taka(c.totalDue)})") },
                        onClick = {
                            selectedCustomer = c
                            custName = c.name
                            expanded = false
                        }
                    )
                }
            }
        }
    }

    OutlinedTextField(
        value = custName,
        onValueChange = {
            custName = it
            if (selectedCustomer?.name != it) selectedCustomer = null
        },
        label = { Text("কাস্টমারের নাম") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = amountText,
        onValueChange = { amountText = it },
        label = { Text("বকেয়ার পরিমাণ (৳)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = noteText,
        onValueChange = { noteText = it },
        label = { Text("নোট") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    val amt = amountText.toDoubleOrNull() ?: 0.0
    selectedCustomer?.let { c ->
        Text(
            text = "আগের বাকি: ${Formatters.taka(c.totalDue)} → নতুন বাকি: ${Formatters.taka(c.totalDue + amt)}",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceGrotesk),
            color = GoldLight
        )
    }
    Button(
        onClick = { onConfirmAddDue(custName.trim(), selectedCustomer, amt, noteText.trim()) },
        enabled = amt > 0.0 && custName.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = TextOnGold),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("voice_confirm_save_btn")
    ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = "নিশ্চিত", modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("নিশ্চিত ও সেভ করুন", fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentPreviewBody(
    action: VoiceAction.RecordPayment,
    customers: List<Customer>,
    adminUnlocked: Boolean,
    onConfirmPayment: (Customer, Double, PaymentChannel, String) -> Unit
) {
    if (!adminUnlocked) {
        AdminLockedNotice("টাকা জমার হিসাব সেভ করতে অ্যাডমিন প্যানেলে আনলক করুন।")
        return
    }
    var selectedCustomer by remember(action) { mutableStateOf(action.matchedCustomer) }
    var amountText by remember(action) { mutableStateOf(if (action.amount > 0) Formatters.qty(action.amount) else "") }
    var channel by remember(action) { mutableStateOf(action.channel) }
    var noteText by remember(action) { mutableStateOf(action.note) }
    var expanded by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Rounded.Payments, contentDescription = "জমা", tint = EmeraldPaid, modifier = Modifier.size(18.dp))
        Text("জমা / পেমেন্ট গ্রহণ", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = EmeraldPaid)
    }

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = selectedCustomer?.let { "${it.name} (বাকি: ${Formatters.taka(it.totalDue)})" } ?: "কাস্টমার নির্বাচন করুন",
            onValueChange = {},
            readOnly = true,
            label = { Text("কাস্টমার") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            customers.sortedByDescending { it.totalDue }.take(25).forEach { c ->
                DropdownMenuItem(
                    text = { Text("${c.name} • বাকি ${Formatters.taka(c.totalDue)}") },
                    onClick = {
                        selectedCustomer = c
                        expanded = false
                    }
                )
            }
        }
    }

    OutlinedTextField(
        value = amountText,
        onValueChange = { amountText = it },
        label = { Text("জমার পরিমাণ (৳)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(PaymentChannel.entries) { ch ->
            FilterChip(
                selected = channel == ch,
                onClick = { channel = ch },
                label = { Text(ch.labelBn) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonCyan,
                    selectedLabelColor = TextOnNeon
                )
            )
        }
    }
    OutlinedTextField(
        value = noteText,
        onValueChange = { noteText = it },
        label = { Text("নোট") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    val amt = amountText.toDoubleOrNull() ?: 0.0
    selectedCustomer?.let { c ->
        val rem = (c.totalDue - amt).coerceAtLeast(0.0)
        Text(
            text = "আগের বাকি: ${Formatters.taka(c.totalDue)} → অবশিষ্ট বাকি: ${Formatters.taka(rem)}",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceGrotesk),
            color = EmeraldPaid
        )
    }
    Button(
        onClick = { selectedCustomer?.let { onConfirmPayment(it, amt, channel, noteText.trim()) } },
        enabled = selectedCustomer != null && amt > 0.0,
        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid, contentColor = TextOnNeon),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("voice_confirm_save_btn")
    ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = "নিশ্চিত", modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("নিশ্চিত ও সেভ করুন", fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StockPreviewBody(
    action: VoiceAction.UpdateStock,
    products: List<Product>,
    adminUnlocked: Boolean,
    onConfirmUpdateStock: (Product, Double) -> Unit
) {
    if (!adminUnlocked || action.requiresAdminUnlock) {
        AdminLockedNotice("স্টক পরিবর্তন করতে অ্যাডমিন প্যানেল আনলক থাকা বাধ্যতামূলক।")
        return
    }
    var selectedProduct by remember(action) { mutableStateOf(action.matchedProduct) }
    var deltaText by remember(action) { mutableStateOf(Formatters.qty(action.stockDelta)) }
    var isSet by remember(action) { mutableStateOf(action.isAbsoluteSet) }
    var expanded by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Rounded.Inventory2, contentDescription = "স্টক", tint = GoldLight, modifier = Modifier.size(18.dp))
        Text("স্টক আপডেট", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = GoldLight)
    }

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = selectedProduct?.let { "${it.name} (বর্তমান: ${Formatters.qty(it.stock)} ${it.unit})" } ?: "পণ্য নির্বাচন করুন",
            onValueChange = {},
            readOnly = true,
            label = { Text("পণ্য") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            products.take(30).forEach { p ->
                DropdownMenuItem(
                    text = { Text("${p.name} (${Formatters.qty(p.stock)} ${p.unit})") },
                    onClick = {
                        selectedProduct = p
                        expanded = false
                    }
                )
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = !isSet,
            onClick = { isSet = false },
            label = { Text("যোগ / বিয়োগ (+/-)") }
        )
        FilterChip(
            selected = isSet,
            onClick = { isSet = true },
            label = { Text("নতুন স্টক সেট") }
        )
    }

    OutlinedTextField(
        value = deltaText,
        onValueChange = { deltaText = it },
        label = { Text(if (isSet) "নতুন স্টক সংখ্যা" else "কত যোগ/কমাতে চান (যেমন: 500 বা -10)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )

    val valueNum = deltaText.toDoubleOrNull() ?: 0.0
    val newStock = selectedProduct?.let { p ->
        if (isSet) valueNum.coerceAtLeast(0.0) else (p.stock + valueNum).coerceAtLeast(0.0)
    } ?: 0.0

    selectedProduct?.let { p ->
        Text(
            text = "স্টক: ${Formatters.qty(p.stock)} → ${Formatters.qty(newStock)} ${p.unit}",
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
            color = NeonCyan
        )
    }

    Button(
        onClick = { selectedProduct?.let { onConfirmUpdateStock(it, newStock) } },
        enabled = selectedProduct != null,
        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = TextOnGold),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("voice_confirm_save_btn")
    ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = "নিশ্চিত", modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("নিশ্চিত ও সেভ করুন", fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddProductPreviewBody(
    action: VoiceAction.AddProduct,
    categories: List<Category>,
    adminUnlocked: Boolean,
    onConfirmAddProduct: (String, Category?, String, Double, Double, Double) -> Unit
) {
    if (!adminUnlocked || action.requiresAdminUnlock) {
        AdminLockedNotice("নতুন পণ্য যোগ করতে অ্যাডমিন প্যানেল আনলক থাকা বাধ্যতামূলক।")
        return
    }
    var name by remember(action) { mutableStateOf(action.productName) }
    var selectedCategory by remember(action) {
        mutableStateOf(categories.firstOrNull { it.name == action.categoryName } ?: categories.firstOrNull())
    }
    var unit by remember(action) { mutableStateOf(action.unit) }
    var buyText by remember(action) { mutableStateOf(if (action.purchasePrice > 0) Formatters.qty(action.purchasePrice) else "") }
    var sellText by remember(action) { mutableStateOf(if (action.sellingPrice > 0) Formatters.qty(action.sellingPrice) else "") }
    var stockText by remember(action) { mutableStateOf(Formatters.qty(action.stock.ifNaN { 1000.0 })) }
    var expanded by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Rounded.AddCircleOutline, contentDescription = "নতুন পণ্য", tint = EmeraldPaid, modifier = Modifier.size(18.dp))
        Text("নতুন পণ্য সংযোজন", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = EmeraldPaid)
    }

    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("পণ্যের নাম") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    if (categories.isNotEmpty()) {
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
                value = selectedCategory?.name ?: "ক্যাটাগরি নির্বাচন করুন",
                onValueChange = {},
                readOnly = true,
                label = { Text("ক্যাটাগরি") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                categories.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(cat.name) },
                        onClick = {
                            selectedCategory = cat
                            expanded = false
                        }
                    )
                }
            }
        }
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ProductUnit.allLabels) { u ->
            FilterChip(
                selected = unit == u,
                onClick = { unit = u },
                label = { Text(u) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonCyan,
                    selectedLabelColor = TextOnNeon
                )
            )
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = buyText,
            onValueChange = { buyText = it },
            label = { Text("ক্রয়মূল্য (৳)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = sellText,
            onValueChange = { sellText = it },
            label = { Text("বিক্রয়মূল্য (৳)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f)
        )
    }
    OutlinedTextField(
        value = stockText,
        onValueChange = { stockText = it },
        label = { Text("প্রারম্ভিক স্টক") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )

    Button(
        onClick = {
            onConfirmAddProduct(
                name.trim(),
                selectedCategory,
                unit,
                buyText.toDoubleOrNull() ?: 0.0,
                sellText.toDoubleOrNull() ?: 0.0,
                stockText.toDoubleOrNull() ?: 1000.0
            )
        },
        enabled = name.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = TextOnGold),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("voice_confirm_save_btn")
    ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = "নিশ্চিত", modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("নিশ্চিত ও সেভ করুন", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RouteDuePreviewBody(
    action: VoiceAction.FilterRouteDue,
    adminUnlocked: Boolean,
    onConfirmRouteDue: (String?) -> Unit
) {
    if (!adminUnlocked) {
        AdminLockedNotice("রুটের বাকি তালিকা দেখতে অ্যাডমিন প্যানেলে আনলক করুন।")
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Rounded.PersonSearch, contentDescription = "রুট বাকি", tint = NeonCyan, modifier = Modifier.size(18.dp))
        Text(
            text = "রুট: ${action.matchedRoute ?: action.routeQuery}",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = GoldLight
        )
    }
    Text(
        text = "${action.matchingCustomers.size} জন বাকি কাস্টমার • মোট বকেয়া ${Formatters.taka(action.totalDue)}",
        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
        color = CoralDue
    )
    action.matchingCustomers.take(3).forEach { c ->
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = NavyCard,
            border = BorderStroke(1.dp, NavyBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(c.name, style = MaterialTheme.typography.bodySmall, color = Color.White)
                Text(
                    text = Formatters.taka(c.totalDue),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                    color = CoralDue
                )
            }
        }
    }
    Spacer(Modifier.height(2.dp))
    Button(
        onClick = { onConfirmRouteDue(action.matchedRoute ?: action.routeQuery.takeIf { it != "সব রুট" }) },
        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = TextOnNeon),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("voice_confirm_save_btn")
    ) {
        Icon(Icons.Rounded.PersonSearch, contentDescription = "খুলুন", modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("ফিল্টার করা বাকি তালিকা খুলুন", fontWeight = FontWeight.Bold)
    }
}

private fun Double.ifNaN(defaultValue: () -> Double): Double = if (this.isNaN()) defaultValue() else this
