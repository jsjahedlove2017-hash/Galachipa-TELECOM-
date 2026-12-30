package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.Memo
import com.example.data.PaymentChannel
import com.example.data.SHOP_NAME_BN
import com.example.data.SHOP_PHONE
import com.example.ui.ShopSnapshot
import com.example.ui.ShopViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UndeliveredMemoEditorDialog
import com.example.ui.theme.CoralDue
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters

@Composable
fun AdminFinanceTab(
    snapshot: ShopSnapshot,
    viewModel: ShopViewModel
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf("DUE") }
    var memoFilter by remember { mutableStateOf("ALL") }
    var memoRouteFilter by remember { mutableStateOf<String?>(null) }
    var collectCustomer by remember { mutableStateOf<Customer?>(null) }
    var editingMemo by remember { mutableStateOf<Memo?>(null) }
    var deliverTargetMemo by remember { mutableStateOf<Memo?>(null) }
    var previewMemo by remember { mutableStateOf<Memo?>(null) }

    val dueCustomers = snapshot.customers.filter { it.totalDue > 0.0 }
    val todayDue = snapshot.dueTodayCustomers
    val undeliveredCount = remember(snapshot.memos) { snapshot.memos.count { !it.delivered } }
    val deliveredCount = remember(snapshot.memos) { snapshot.memos.count { it.delivered } }
    val filteredMemos = remember(snapshot.memos, memoFilter, memoRouteFilter) {
        snapshot.memos.filter { memo ->
            val statusOk = when (memoFilter) {
                "UNDELIVERED" -> !memo.delivered
                "DELIVERED" -> memo.delivered
                else -> true
            }
            val routeOk = memoRouteFilter == null || memo.customerRoute.equals(memoRouteFilter, ignoreCase = true)
            statusOk && routeOk
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = mode == "DUE",
                onClick = { mode = "DUE" },
                label = { Text("বাকি ও তাগাদা (${dueCustomers.size})") },
                modifier = Modifier.testTag("finance_mode_due")
            )
            FilterChip(
                selected = mode == "MEMO",
                onClick = { mode = "MEMO" },
                label = { Text("মেমো CRUD (${snapshot.memos.size})") },
                modifier = Modifier.testTag("finance_mode_memo")
            )
        }

        if (mode == "DUE") {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Today's Due Alert Group SMS button
                if (todayDue.isNotEmpty()) {
                    item {
                        Surface(
                            color = CoralDue.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CoralDue),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "আজকে টাকা দেওয়ার কথা (${todayDue.size} জন)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CoralDue
                                )
                                Button(
                                    onClick = {
                                        val phones = todayDue.map { it.phone }.filter { it.isNotBlank() }
                                        Formatters.sendSms(
                                            context,
                                            phones,
                                            "প্রিয় গ্রাহক, $SHOP_NAME_BN-এ আপনার বকেয়া পরিশোধের বিনীত অনুরোধ রইলো। যোগাযোগ: $SHOP_PHONE"
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CoralDue),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Sms, contentDescription = "গ্রুপ SMS", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("সবাইকে গ্রুপ SMS রিমাইন্ডার পাঠান")
                                }
                            }
                        }
                    }
                }

                if (dueCustomers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            "কোনো বাকি নেই",
                            "সব কাস্টমারের হিসাব পরিষ্কার রয়েছে।",
                            Icons.Rounded.CheckCircle
                        )
                    }
                } else {
                    items(dueCustomers, key = { it.id }) { cust ->
                        val isTodayOrOverdue = !cust.lastDueDate.isNullOrBlank() && cust.lastDueDate <= snapshot.todayStr
                        Surface(
                            color = NavyCard,
                            border = BorderStroke(1.dp, if (isTodayOrOverdue) CoralDue else NavyBorder),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cust.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                                        Text("${cust.phone.ifBlank { "নম্বর নেই" }} • ${cust.address}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        if (!cust.lastDueDate.isNullOrBlank()) {
                                            Text(
                                                "পরিশোধের তারিখ: ${Formatters.displayDate(cust.lastDueDate)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isTodayOrOverdue) CoralDue else NeonCyan
                                            )
                                        }
                                    }
                                    Text(
                                        Formatters.taka(cust.totalDue),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                        color = CoralDue
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IconButton(onClick = { Formatters.dialPhone(context, cust.phone) }) {
                                        Icon(Icons.Rounded.Call, contentDescription = "কল করুন", tint = EmeraldPaid)
                                    }
                                    IconButton(onClick = {
                                        Formatters.sendSms(
                                            context,
                                            listOf(cust.phone),
                                            "প্রিয় ${cust.name}, $SHOP_NAME_BN-এ আপনার বাকি ${Formatters.taka(cust.totalDue)}। অনুগ্রহ করে পরিশোধ করুন। ($SHOP_PHONE)"
                                        )
                                    }) {
                                        Icon(Icons.Rounded.Sms, contentDescription = "SMS রিমাইন্ডার", tint = NeonCyan)
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Button(
                                        onClick = { collectCustomer = cust },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.Payments, contentDescription = "জমা নিন", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("জমা নিন")
                                    }
                                }
                            }
                        }
                    }
                }

                // Due Payment History
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("বাকি আদায়ের হিস্ট্রি (${snapshot.duePayments.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                }
                items(snapshot.duePayments, key = { it.id }) { dp ->
                    Surface(color = NavyCard, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, NavyBorder), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dp.customerName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${Formatters.displayDate(dp.dateStr)} • ${PaymentChannel.fromKey(dp.paymentChannel).labelBn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("+ ${Formatters.taka(dp.amount)}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = SpaceGrotesk), color = EmeraldPaid)
                                Text("অবশিষ্ট: ${Formatters.taka(dp.remainingDue)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = memoFilter == "ALL",
                                onClick = { memoFilter = "ALL" },
                                label = { Text("সব মেমো (${snapshot.memos.size})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("memo_filter_all")
                            )
                        }
                        item {
                            FilterChip(
                                selected = memoFilter == "UNDELIVERED",
                                onClick = { memoFilter = "UNDELIVERED" },
                                label = { Text("আনডেলিভারি ($undeliveredCount)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldPrimary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier.testTag("memo_filter_undelivered")
                            )
                        }
                        item {
                            FilterChip(
                                selected = memoFilter == "DELIVERED",
                                onClick = { memoFilter = "DELIVERED" },
                                label = { Text("ডেলিভারি ($deliveredCount)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldPaid,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("memo_filter_delivered")
                            )
                        }
                    }
                }
                if (snapshot.allRouteGroups.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = memoRouteFilter == null,
                                    onClick = { memoRouteFilter = null },
                                    label = { Text("সব রুট") },
                                    modifier = Modifier.testTag("memo_route_filter_all")
                                )
                            }
                            items(snapshot.allRouteGroups) { route ->
                                val rCount = snapshot.memos.count { it.customerRoute.equals(route, ignoreCase = true) }
                                FilterChip(
                                    selected = memoRouteFilter == route,
                                    onClick = { memoRouteFilter = if (memoRouteFilter == route) null else route },
                                    label = { Text("$route ($rCount)", maxLines = 1) }
                                )
                            }
                        }
                    }
                }
                if (filteredMemos.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = if (memoFilter == "UNDELIVERED") "কোনো আনডেলিভারি মেমো নেই" else "কোনো মেমো নেই",
                            message = if (memoFilter == "UNDELIVERED") "সব মেমোর ডেলিভারি সম্পন্ন হয়েছে।" else "মেমো ট্যাব থেকে নতুন মেমো তৈরি করুন।",
                            icon = Icons.Rounded.Print
                        )
                    }
                } else {
                    items(filteredMemos, key = { it.id }) { memo ->
                        Surface(
                            color = NavyCard,
                            border = BorderStroke(
                                1.dp,
                                if (!memo.delivered) GoldPrimary.copy(alpha = 0.6f) else NavyBorder
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${memo.memoNumber} • ${memo.customerName}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = GoldLight
                                        )
                                        Text(
                                            buildString {
                                                append(Formatters.displayDate(memo.dateStr))
                                                if (memo.customerRoute.isNotBlank()) append(" • ${memo.customerRoute}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Surface(
                                        color = if (memo.delivered) EmeraldPaid.copy(alpha = 0.16f) else GoldPrimary.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (memo.delivered) Icons.Rounded.LocalShipping else Icons.Rounded.Schedule,
                                                contentDescription = null,
                                                tint = if (memo.delivered) EmeraldPaid else GoldLight,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = if (memo.delivered) "ডেলিভারি" else "আনডেলিভারি",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (memo.delivered) EmeraldPaid else GoldLight
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "মোট: ${Formatters.taka(memo.totalAmount)} • জমা: ${Formatters.taka(memo.paidAmount)} • বাকি: ${Formatters.taka(memo.dueAmount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (memo.dueAmount > 0) CoralDue else EmeraldPaid
                                )
                                if (memo.delivered && !memo.deliveredAt.isNullOrBlank()) {
                                    Text(
                                        "ডেলিভারি সম্পন্ন: ${memo.deliveredAt}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (!memo.delivered) {
                                        Button(
                                            onClick = { deliverTargetMemo = memo },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("mark_delivered_${memo.id}")
                                        ) {
                                            Icon(Icons.Rounded.LocalShipping, contentDescription = "ডেলিভারি করুন", modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("ডেলিভারি", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                        }
                                        OutlinedButton(
                                            onClick = { editingMemo = memo },
                                            border = BorderStroke(1.dp, NeonCyan),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("edit_undelivered_${memo.id}")
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "এডিট", tint = NeonCyan, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("এডিট", color = NeonCyan, style = MaterialTheme.typography.labelLarge)
                                        }
                                    } else {
                                        TextButton(onClick = { viewModel.toggleMemoDelivered(memo) }) {
                                            Text("আনডেলিভারি করুন", color = TextSecondary)
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = { previewMemo = memo }) {
                                        Icon(Icons.Rounded.Print, contentDescription = "প্রিন্ট", tint = GoldLight)
                                    }
                                    if (memo.delivered) {
                                        IconButton(onClick = { editingMemo = memo }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "এডিট", tint = NeonCyan)
                                        }
                                    }
                                    IconButton(onClick = { viewModel.deleteMemo(memo) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "ডিলিট", tint = CoralDue)
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    collectCustomer?.let { cust ->
        CollectDueDialog(
            customer = cust,
            onDismiss = { collectCustomer = null },
            onSave = { amount, ch, note ->
                viewModel.recordDuePayment(cust, amount, ch, Formatters.todayStr(), null, note)
                collectCustomer = null
            }
        )
    }

    editingMemo?.let { memo ->
        if (!memo.delivered) {
            UndeliveredMemoEditorDialog(
                memo = memo,
                products = snapshot.products,
                availableRoutes = snapshot.allRouteGroups,
                onDismiss = { editingMemo = null },
                onSave = { name, phone, addr, route, items, disc, paid, ch, dueDate, note ->
                    viewModel.updateMemoWithItems(memo, name, phone, addr, route, items, disc, paid, ch, dueDate, note)
                    editingMemo = null
                }
            )
        } else {
            EditMemoDialog(
                memo = memo,
                onDismiss = { editingMemo = null },
                onSave = { name, phone, addr, disc, paid, ch, dueDate, deliv, notes ->
                    viewModel.updateMemoDetails(memo, name, phone, addr, disc, paid, ch, dueDate, deliv, notes)
                    editingMemo = null
                }
            )
        }
    }

    deliverTargetMemo?.let { memo ->
        ConfirmDeliveryDialog(
            memo = memo,
            onDismiss = { deliverTargetMemo = null },
            onConfirm = { collectedAmt, ch, note ->
                viewModel.markMemoDelivered(memo, collectedAmt, ch, note)
                deliverTargetMemo = null
            }
        )
    }

    previewMemo?.let { memo ->
        MemoPreviewDialog(memo = memo, defaultPrintSize = snapshot.defaultPrintSize, onDismiss = { previewMemo = null })
    }
}

@Composable
private fun CollectDueDialog(
    customer: Customer,
    onDismiss: () -> Unit,
    onSave: (Double, PaymentChannel, String?) -> Unit
) {
    var amt by remember { mutableStateOf(Formatters.qty(customer.totalDue)) }
    var ch by remember { mutableStateOf(PaymentChannel.CASH) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text("বাকি জমা: ${customer.name}", color = GoldLight) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("বর্তমান বাকি: ${Formatters.taka(customer.totalDue)}", color = CoralDue)
                OutlinedTextField(
                    value = amt,
                    onValueChange = { amt = it },
                    label = { Text("জমার পরিমাণ (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentChannel.entries) { c ->
                        FilterChip(selected = ch == c, onClick = { ch = c }, label = { Text(c.labelBn) })
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("নোট (ঐচ্ছিক)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                val value = amt.toDoubleOrNull() ?: 0.0
                if (value > 0) onSave(value, ch, note.takeIf { it.isNotBlank() })
            }) { Text("জমা সেভ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
private fun EditMemoDialog(
    memo: Memo,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, Double, PaymentChannel, String?, Boolean, String?) -> Unit
) {
    var name by remember { mutableStateOf(memo.customerName) }
    var phone by remember { mutableStateOf(memo.customerPhone) }
    var addr by remember { mutableStateOf(memo.customerAddress) }
    var disc by remember { mutableStateOf(Formatters.qty(memo.discount)) }
    var paid by remember { mutableStateOf(Formatters.qty(memo.paidAmount)) }
    var ch by remember { mutableStateOf(PaymentChannel.fromKey(memo.paymentChannel)) }
    var delivered by remember { mutableStateOf(memo.delivered) }
    var dueDate by remember { mutableStateOf(memo.dueDateStr.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text("মেমো এডিট (${memo.memoNumber})", color = GoldLight) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("কাস্টমার") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("ফোন") }, singleLine = true)
                OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("ঠিকানা") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = disc,
                        onValueChange = { disc = it },
                        label = { Text("ডিসকাউন্ট") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paid,
                        onValueChange = { paid = it },
                        label = { Text("পরিশোধ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("ডিউ তারিখ (YYYY-MM-DD)") }, singleLine = true)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentChannel.entries) { c ->
                        FilterChip(selected = ch == c, onClick = { ch = c }, label = { Text(c.labelBn) })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("ডেলিভারি সম্পন্ন")
                    Switch(checked = delivered, onCheckedChange = { delivered = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    name, phone, addr,
                    disc.toDoubleOrNull() ?: memo.discount,
                    paid.toDoubleOrNull() ?: memo.paidAmount,
                    ch,
                    dueDate.takeIf { it.isNotBlank() },
                    delivered,
                    memo.notes
                )
            }) { Text("আপডেট") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
private fun ConfirmDeliveryDialog(
    memo: Memo,
    onDismiss: () -> Unit,
    onConfirm: (Double, PaymentChannel, String?) -> Unit
) {
    var collectedInput by remember(memo.id) { mutableStateOf("") }
    var channel by remember(memo.id) { mutableStateOf(PaymentChannel.fromKey(memo.paymentChannel)) }
    var note by remember(memo.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.LocalShipping, contentDescription = "ডেলিভারি নিশ্চিত", tint = EmeraldPaid)
                Text("ডেলিভারি নিশ্চিত করুন", color = GoldLight)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${memo.memoNumber} • ${memo.customerName}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (memo.customerPhone.isNotBlank() || memo.customerRoute.isNotBlank()) {
                    Text(
                        text = listOf(memo.customerPhone, memo.customerRoute, memo.customerAddress)
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Text(
                    text = "মোট বিল: ${Formatters.taka(memo.totalAmount)} • বর্তমান বাকি: ${Formatters.taka(memo.dueAmount)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = SpaceGrotesk),
                    color = if (memo.dueAmount > 0) CoralDue else EmeraldPaid
                )
                Text(
                    text = "স্টক মেমো তৈরির সময়ই সমন্বয় হয়েছে — ডেলিভারি নিশ্চিত করলে স্টক আবার কাটা হবে না।",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
                if (memo.dueAmount > 0) {
                    OutlinedTextField(
                        value = collectedInput,
                        onValueChange = { collectedInput = it },
                        label = { Text("ডেলিভারির সময় জমা টাকা (ঐচ্ছিক)") },
                        placeholder = { Text("0 (বাকিতে ডেলিভারি)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_delivery_collected_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PaymentChannel.entries) { c ->
                            FilterChip(
                                selected = channel == c,
                                onClick = { channel = c },
                                label = { Text(c.labelBn) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ডেলিভারি নোট (ঐচ্ছিক)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = (collectedInput.toDoubleOrNull() ?: 0.0).coerceIn(0.0, memo.dueAmount.coerceAtLeast(0.0))
                    onConfirm(amt, channel, note.takeIf { it.isNotBlank() })
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                modifier = Modifier.testTag("confirm_delivery_submit_button")
            ) {
                Text("হ্যাঁ, ডেলিভারি সম্পন্ন")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
