package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Memo
import com.example.data.MemoItem
import com.example.data.PaymentChannel
import com.example.data.Product
import com.example.data.ProductUnit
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
import java.util.Calendar

/**
 * Full-featured editor dialog for undelivered memos:
 * add products (catalog or manual), edit qty/unit/price, delete lines,
 * edit route/customer/payment, and save with automatic stock & due reconciliation.
 */
@Composable
fun UndeliveredMemoEditorDialog(
    memo: Memo,
    products: List<Product>,
    availableRoutes: List<String>,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    val context = LocalContext.current
    var name by remember(memo.id) { mutableStateOf(memo.customerName) }
    var phone by remember(memo.id) { mutableStateOf(memo.customerPhone) }
    var address by remember(memo.id) { mutableStateOf(memo.customerAddress) }
    var route by remember(memo.id) { mutableStateOf(memo.customerRoute) }
    var items by remember(memo.id) { mutableStateOf(memo.parsedItems()) }
    var discountInput by remember(memo.id) { mutableStateOf(memo.discount.takeIf { it > 0 }?.let { Formatters.qty(it) }.orEmpty()) }
    var paidInput by remember(memo.id) { mutableStateOf(Formatters.qty(memo.paidAmount)) }
    var channel by remember(memo.id) { mutableStateOf(PaymentChannel.fromKey(memo.paymentChannel)) }
    var dueDate by remember(memo.id) { mutableStateOf(memo.dueDateStr.orEmpty()) }
    var notes by remember(memo.id) { mutableStateOf(memo.notes.orEmpty()) }

    var showCatalogPicker by remember { mutableStateOf(false) }
    var showManualAdd by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val subtotal = items.sumOf { it.lineTotal }
    val discount = (discountInput.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val total = (subtotal - discount).coerceAtLeast(0.0)
    val prevDue = if (memo.previousDueIncluded) memo.previousDueAmount else 0.0
    val grandTotal = total + prevDue
    val paid = (paidInput.toDoubleOrNull() ?: 0.0).coerceIn(0.0, grandTotal)
    val due = (grandTotal - paid).coerceAtLeast(0.0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = NavyCard,
            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .heightIn(max = 760.dp)
                .imePadding()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "আনডেলিভারি মেমো এডিট",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = GoldLight
                        )
                        Text(
                            text = "${memo.memoNumber} • ${Formatters.displayDate(memo.dateStr)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceGrotesk),
                            color = NeonCyan
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন")
                    }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = NavyBorder)
                Spacer(Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Product items section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "পণ্য তালিকা (${items.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = NeonCyan
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { showManualAdd = true },
                                border = BorderStroke(1.dp, GoldPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp).testTag("edit_memo_add_manual")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "ম্যানুয়াল", tint = GoldLight, modifier = Modifier.size(16.dp))
                                Text("ম্যানুয়াল", color = GoldLight, style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = { showCatalogPicker = true },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp).testTag("edit_memo_add_product")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "পণ্য যোগ", modifier = Modifier.size(16.dp))
                                Text("পণ্য", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (items.isEmpty()) {
                        Text("কমপক্ষে একটি পণ্য যোগ করুন।", color = CoralDue, style = MaterialTheme.typography.bodySmall)
                    } else {
                        items.forEachIndexed { idx, item ->
                            Surface(
                                color = NavyElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingIndex = idx }
                                    .testTag("edit_memo_item_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${idx + 1}. ${item.name}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${Formatters.qty(item.qty)} ${item.unit} × ${Formatters.taka(item.price)} = ${Formatters.taka(item.lineTotal)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceGrotesk),
                                            color = GoldLight
                                        )
                                    }
                                    IconButton(onClick = { editingIndex = idx }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "আইটেম এডিট", tint = NeonCyan, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = {
                                        items = items.toMutableList().apply { removeAt(idx) }
                                    }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "আইটেম ডিলিট", tint = CoralDue, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = NavyBorder)

                    // Customer & Route fields
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("কাস্টমারের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("মোবাইল") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = route,
                            onValueChange = { route = it },
                            label = { Text("রুট / রোড") },
                            leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = "রুট", tint = NeonCyan, modifier = Modifier.size(16.dp)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (availableRoutes.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(availableRoutes) { r ->
                                FilterChip(
                                    selected = route.equals(r, ignoreCase = true),
                                    onClick = { route = if (route == r) "" else r },
                                    label = { Text(r, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NeonCyan,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("ঠিকানা") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = discountInput,
                            onValueChange = { discountInput = it },
                            label = { Text("ডিসকাউন্ট (৳)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = paidInput,
                            onValueChange = { paidInput = it },
                            label = { Text("জমা টাকা (৳)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PaymentChannel.entries) { ch ->
                            FilterChip(selected = channel == ch, onClick = { channel = ch }, label = { Text(ch.labelBn) })
                        }
                    }

                    if (due > 0) {
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance()
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d -> dueDate = "%04d-%02d-%02d".format(y, m + 1, d) },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            },
                            border = BorderStroke(1.dp, CoralDue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = "ডিউ তারিখ", tint = CoralDue, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (dueDate.isBlank()) "ডিউ তারিখ নির্বাচন (ঐচ্ছিক)" else "ডিউ তারিখ: ${Formatters.displayDate(dueDate)}", color = CoralDue)
                        }
                    }

                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("নোট (ঐচ্ছিক)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    // Live recalculation summary
                    Surface(
                        color = NavyElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            EditorSummaryRow("সাব-টোটাল", Formatters.taka(subtotal), MaterialTheme.colorScheme.onSurface)
                            if (discount > 0) EditorSummaryRow("ডিসকাউন্ট", "- ${Formatters.taka(discount)}", TextSecondary)
                            EditorSummaryRow("বর্তমান বিল", Formatters.taka(total), GoldLight, bold = true)
                            if (prevDue > 0) {
                                EditorSummaryRow("আগের বকেয়া (যুক্ত)", "+ ${Formatters.taka(prevDue)}", CoralDue)
                                EditorSummaryRow("মোট পাওনা", Formatters.taka(grandTotal), GoldLight, bold = true)
                            }
                            EditorSummaryRow("জমা", Formatters.taka(paid), EmeraldPaid)
                            EditorSummaryRow("নতুন বকেয়া", Formatters.taka(due), if (due > 0) CoralDue else EmeraldPaid, bold = true)
                        }
                    }

                    errorMsg?.let { Text(it, color = CoralDue, style = MaterialTheme.typography.bodySmall) }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("বাতিল")
                    }
                    Button(
                        onClick = {
                            if (name.isBlank()) {
                                errorMsg = "কাস্টমারের নাম লিখুন"
                                return@Button
                            }
                            if (items.isEmpty()) {
                                errorMsg = "কমপক্ষে একটি পণ্য থাকতে হবে"
                                return@Button
                            }
                            onSave(
                                name.trim(),
                                phone.trim(),
                                address.trim(),
                                route.trim(),
                                items,
                                discount,
                                paid,
                                channel,
                                dueDate.takeIf { due > 0 && it.isNotBlank() },
                                notes.takeIf { it.isNotBlank() }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = MaterialTheme.colorScheme.onSecondary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.4f).height(48.dp).testTag("edit_memo_save_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "আপডেট", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("আপডেট ও স্টক সমন্বয়", maxLines = 1)
                    }
                }
            }
        }
    }

    if (showCatalogPicker) {
        var query by remember { mutableStateOf("") }
        val filtered = remember(products, query) {
            if (query.isBlank()) products.take(40)
            else products.filter { it.name.contains(query, true) || it.subcategory.contains(query, true) }.take(40)
        }
        AlertDialog(
            onDismissRequest = { showCatalogPicker = false },
            containerColor = NavyCard,
            title = { Text("ক্যাটালগ থেকে পণ্য যোগ করুন", color = GoldLight) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("পণ্যের নাম লিখুন...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "সার্চ") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.id }) { prod ->
                            Surface(
                                color = NavyElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val existingIdx = items.indexOfFirst { !it.manual && it.productId == prod.id }
                                        items = if (existingIdx >= 0) {
                                            items.toMutableList().also { list ->
                                                val ex = list[existingIdx]
                                                val nq = ex.qty + 1.0
                                                list[existingIdx] = ex.copy(qty = nq, lineTotal = nq * ex.price)
                                            }
                                        } else {
                                            items + MemoItem(
                                                productId = prod.id,
                                                name = prod.name,
                                                unit = prod.unit,
                                                qty = 1.0,
                                                price = prod.sellingPrice,
                                                purchasePrice = prod.purchasePrice,
                                                lineTotal = prod.sellingPrice,
                                                manual = false
                                            )
                                        }
                                        showCatalogPicker = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prod.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("স্টক: ${Formatters.qty(prod.stock)} ${prod.unit}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    Text(Formatters.taka(prod.sellingPrice), style = MaterialTheme.typography.labelLarge.copy(fontFamily = SpaceGrotesk), color = GoldLight)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCatalogPicker = false }) { Text("বন্ধ করুন") } }
        )
    }

    if (showManualAdd) {
        var mName by remember { mutableStateOf("") }
        var mUnit by remember { mutableStateOf(ProductUnit.PIECE.label) }
        var mQty by remember { mutableStateOf("1") }
        var mPrice by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showManualAdd = false },
            containerColor = NavyCard,
            title = { Text("ম্যানুয়াল আইটেম যোগ করুন", color = GoldLight) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = mName, onValueChange = { mName = it }, label = { Text("পণ্যের নাম *") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ProductUnit.allLabels) { u ->
                            FilterChip(selected = mUnit == u, onClick = { mUnit = u }, label = { Text(u) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = mQty, onValueChange = { mQty = it }, label = { Text("পরিমাণ") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = mPrice, onValueChange = { mPrice = it }, label = { Text("দাম (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val q = (mQty.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.1)
                    val p = (mPrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    if (mName.isNotBlank()) {
                        items = items + MemoItem("", mName.trim(), mUnit, q, p, 0.0, q * p, manual = true)
                        showManualAdd = false
                    }
                }) { Text("যোগ করুন") }
            },
            dismissButton = { TextButton(onClick = { showManualAdd = false }) { Text("বাতিল") } }
        )
    }

    editingIndex?.let { idx ->
        val item = items.getOrNull(idx)
        if (item != null) {
            var qStr by remember(item) { mutableStateOf(Formatters.qty(item.qty)) }
            var pStr by remember(item) { mutableStateOf(Formatters.qty(item.price)) }
            var uStr by remember(item) { mutableStateOf(item.unit) }
            AlertDialog(
                onDismissRequest = { editingIndex = null },
                containerColor = NavyCard,
                title = { Text(item.name, color = GoldLight, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ProductUnit.allLabels) { u ->
                                FilterChip(selected = uStr == u, onClick = { uStr = u }, label = { Text(u) })
                            }
                        }
                        OutlinedTextField(value = qStr, onValueChange = { qStr = it }, label = { Text("পরিমাণ ($uStr)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        OutlinedTextField(value = pStr, onValueChange = { pStr = it }, label = { Text("দর (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val q = (qStr.toDoubleOrNull() ?: item.qty).coerceAtLeast(0.1)
                        val p = (pStr.toDoubleOrNull() ?: item.price).coerceAtLeast(0.0)
                        items = items.toMutableList().also { list ->
                            list[idx] = item.copy(unit = uStr, qty = q, price = p, lineTotal = q * p)
                        }
                        editingIndex = null
                    }) { Text("আপডেট") }
                },
                dismissButton = { TextButton(onClick = { editingIndex = null }) { Text("বাতিল") } }
            )
        }
    }
}

@Composable
private fun EditorSummaryRow(label: String, value: String, color: androidx.compose.ui.graphics.Color, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall,
            color = if (bold) color else TextSecondary
        )
        Text(
            value,
            style = if (bold) MaterialTheme.typography.labelLarge.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceGrotesk),
            color = color
        )
    }
}
