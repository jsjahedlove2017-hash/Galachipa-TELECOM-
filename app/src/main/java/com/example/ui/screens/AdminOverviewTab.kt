package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.PaymentChannel
import com.example.ui.ShopSnapshot
import com.example.ui.ShopViewModel
import com.example.ui.components.KpiTile
import com.example.ui.theme.BankBlue
import com.example.ui.theme.BkashPink
import com.example.ui.theme.CoralDue
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NagadOrange
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters
import kotlin.math.max

@Composable
fun AdminOverviewTab(
    snapshot: ShopSnapshot,
    viewModel: ShopViewModel
) {
    var showCashTxDialog by remember { mutableStateOf(false) }
    var reportPeriod by remember { mutableStateOf("দৈনিক") }

    val balances = snapshot.channelBalances
    val today = snapshot.todayStr
    val weekStart = Formatters.daysAgoStr(6)

    val periodMemos = remember(snapshot.memos, reportPeriod, today, weekStart) {
        when (reportPeriod) {
            "দৈনিক" -> snapshot.memos.filter { it.dateStr == today }
            "সাপ্তাহিক" -> snapshot.memos.filter { it.dateStr >= weekStart }
            else -> snapshot.memos.filter { Formatters.isSameMonth(it.dateStr, today) }
        }
    }
    val periodExpenses = remember(snapshot.expenses, reportPeriod, today, weekStart) {
        when (reportPeriod) {
            "দৈনিক" -> snapshot.expenses.filter { it.dateStr == today }
            "সাপ্তাহিক" -> snapshot.expenses.filter { it.dateStr >= weekStart }
            else -> snapshot.expenses.filter { Formatters.isSameMonth(it.dateStr, today) }
        }
    }
    val periodDuePayments = remember(snapshot.duePayments, reportPeriod, today, weekStart) {
        when (reportPeriod) {
            "দৈনিক" -> snapshot.duePayments.filter { it.dateStr == today }
            "সাপ্তাহিক" -> snapshot.duePayments.filter { it.dateStr >= weekStart }
            else -> snapshot.duePayments.filter { Formatters.isSameMonth(it.dateStr, today) }
        }
    }
    val periodSales = periodMemos.sumOf { it.totalAmount }
    val periodPurchaseCost = periodMemos.sumOf { m -> m.parsedItems().sumOf { it.purchasePrice * it.qty } }
    val periodGrossProfit = periodMemos.sumOf { it.estimatedProfit }
    val periodExpenseTotal = periodExpenses.sumOf { it.amount }
    val periodNetProfit = periodGrossProfit - periodExpenseTotal
    val periodCashIncome = periodMemos.sumOf { it.paidAmount } + periodDuePayments.sumOf { it.amount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Daily Sales, Revenue, Expense & Profit Live Summary
        item {
            Text(
                "আজকের দৈনিক সেল, খরচ ও প্রফিট রিপোর্ট",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile(
                    title = "আজকের সেল সংখ্যা",
                    value = "${snapshot.todayMemoCount} টি",
                    accent = NeonCyan,
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    subtitle = "মোট মেমো: ${snapshot.memos.size} টি",
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    title = "আজকের মোট বিক্রি",
                    value = Formatters.taka(snapshot.todaySales),
                    accent = GoldLight,
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    subtitle = "ক্যাশ আয়: ${Formatters.taka(snapshot.todayCashCollected)}",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile(
                    title = "আজকের মোট খরচ",
                    value = Formatters.taka(snapshot.todayExpenses),
                    accent = CoralDue,
                    icon = Icons.Rounded.Payments,
                    subtitle = "এই মাস: ${Formatters.taka(snapshot.monthExpenses)}",
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    title = "আজকের নেট প্রফিট",
                    value = Formatters.taka(snapshot.todayNetProfit),
                    accent = if (snapshot.todayNetProfit >= 0) EmeraldPaid else CoralDue,
                    icon = Icons.Rounded.AccountBalanceWallet,
                    subtitle = "গ্রস: ${Formatters.taka(snapshot.todayGrossProfit)}",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Total Cash Hero Banner
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = NavyElevated,
                border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("টোটাল ক্যাশ (সব চ্যানেল)", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        OutlinedButton(
                            onClick = { showCashTxDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NeonCyan),
                            modifier = Modifier.testTag("cashbox_adjust_button")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = "ক্যাশ এন্ট্রি", tint = NeonCyan)
                            Spacer(Modifier.width(4.dp))
                            Text("এন্ট্রি / ট্রান্সফার", color = NeonCyan, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = Formatters.taka(snapshot.totalCash),
                        style = MaterialTheme.typography.displayLarge.copy(fontFamily = SpaceGrotesk),
                        color = GoldLight
                    )
                }
            }
        }

        // Channel-wise Live Cashbox (Cash, bKash, Nagad, Bank)
        item {
            Text("চ্যানেলভিত্তিক লাইভ ক্যাশবক্স", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile(
                    "হাতে ক্যাশ",
                    Formatters.taka(balances[PaymentChannel.CASH] ?: 0.0),
                    EmeraldPaid,
                    Icons.Rounded.AccountBalanceWallet,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    "বিকাশ",
                    Formatters.taka(balances[PaymentChannel.BKASH] ?: 0.0),
                    BkashPink,
                    Icons.Rounded.AccountBalanceWallet,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile(
                    "নগদ",
                    Formatters.taka(balances[PaymentChannel.NAGAD] ?: 0.0),
                    NagadOrange,
                    Icons.Rounded.AccountBalanceWallet,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    "ব্যাংক",
                    Formatters.taka(balances[PaymentChannel.BANK] ?: 0.0),
                    BankBlue,
                    Icons.Rounded.AccountBalance,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Stock Value & Total Due
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile(
                    "মোট স্টক মূল্য (ক্রয়)",
                    Formatters.taka(snapshot.totalStockValueCost),
                    NeonCyan,
                    Icons.Rounded.Inventory2,
                    subtitle = "বিক্রয়মূল্যে: ${Formatters.taka(snapshot.totalStockValueSale)}",
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    "কাস্টমার মোট বাকি",
                    Formatters.taka(snapshot.totalDue),
                    CoralDue,
                    Icons.Rounded.WarningAmber,
                    subtitle = "${snapshot.customers.count { it.totalDue > 0 }} জন কাস্টমার",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Stock Valuation by Category
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NavyCard,
                border = BorderStroke(1.dp, NavyBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ক্যাটাগরিভিত্তিক স্টকের টাকার হিসাব", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                    snapshot.stockValueByCategory.forEach { (catName, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(catName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                Formatters.taka(value),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                color = NeonCyan
                            )
                        }
                    }
                }
            }
        }

        // Daily / Weekly / Monthly Profit & Loss Report with Bar Chart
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.TrendingUp, contentDescription = "লাভ-খরচ রিপোর্ট", tint = EmeraldPaid)
                            Text("মোট আয়, লাভ ও খরচ রিপোর্ট", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("দৈনিক", "সাপ্তাহিক", "মাসিক").forEach { p ->
                            FilterChip(
                                selected = reportPeriod == p,
                                onClick = { reportPeriod = p },
                                label = { Text(p) }
                            )
                        }
                    }

                    // Simple Compose Canvas comparison bar chart
                    val maxVal = max(1.0, maxOf(periodSales, periodGrossProfit, periodExpenseTotal, kotlin.math.abs(periodNetProfit)))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .padding(vertical = 8.dp)
                    ) {
                        val values = listOf(
                            periodSales to NeonCyan,
                            periodGrossProfit to GoldPrimary,
                            periodExpenseTotal to CoralDue,
                            periodNetProfit.coerceAtLeast(0.0) to EmeraldPaid
                        )
                        val barWidth = size.width / (values.size * 2f)
                        values.forEachIndexed { idx, (v, color) ->
                            val ratio = (v / maxVal).toFloat().coerceIn(0.04f, 1f)
                            val bh = size.height * ratio
                            val left = (idx * 2 + 0.5f) * barWidth
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(left, size.height - bh),
                                size = Size(barWidth, bh),
                                cornerRadius = CornerRadius(8f, 8f)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        Text("বিক্রি", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                        Text("মোট লাভ", style = MaterialTheme.typography.labelSmall, color = GoldLight)
                        Text("খরচ", style = MaterialTheme.typography.labelSmall, color = CoralDue)
                        Text("নিট লাভ", style = MaterialTheme.typography.labelSmall, color = EmeraldPaid)
                    }

                    ReportRow("সেল সংখ্যা ($reportPeriod)", "${periodMemos.size} টি মেমো", NeonCyan)
                    ReportRow("মোট বিক্রি / টার্নওভার", Formatters.taka(periodSales), NeonCyan)
                    ReportRow("পণ্যের ক্রয়মূল্য", Formatters.taka(periodPurchaseCost), TextSecondary)
                    ReportRow("গ্রস প্রফিট (বিক্রি - ক্রয়)", Formatters.taka(periodGrossProfit), GoldLight)
                    ReportRow("মোট খরচ (${periodExpenses.size} টি এন্ট্রি)", Formatters.taka(periodExpenseTotal), CoralDue)
                    ReportRow("নেট প্রফিট (গ্রস - খরচ)", Formatters.taka(periodNetProfit), if (periodNetProfit >= 0) EmeraldPaid else CoralDue)
                    ReportRow("মোট ক্যাশ আয় (মেমো + বাকি)", Formatters.taka(periodCashIncome), EmeraldPaid)
                }
            }
        }

        // Low stock warning list
        if (snapshot.lowStockProducts.isNotEmpty()) {
            item {
                Text(
                    "লো-স্টক ওয়ার্নিং (${snapshot.lowStockProducts.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = CoralDue
                )
            }
            items(snapshot.lowStockProducts.take(10), key = { it.id }) { prod ->
                Surface(
                    color = CoralDue.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, CoralDue.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(prod.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("${Formatters.qty(prod.stock)} ${prod.unit}", style = MaterialTheme.typography.labelLarge, color = CoralDue)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showCashTxDialog) {
        CashboxTxDialog(
            onDismiss = { showCashTxDialog = false },
            onSubmit = { ch, type, amount, target, note ->
                viewModel.addCashTransaction(ch, type, amount, target, note, Formatters.todayStr())
                showCashTxDialog = false
            }
        )
    }
}

@Composable
private fun ReportRow(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold), color = color)
    }
}

@Composable
private fun CashboxTxDialog(
    onDismiss: () -> Unit,
    onSubmit: (PaymentChannel, String, Double, PaymentChannel?, String) -> Unit
) {
    var txType by remember { mutableStateOf("in") }
    var channel by remember { mutableStateOf(PaymentChannel.CASH) }
    var targetChannel by remember { mutableStateOf(PaymentChannel.BKASH) }
    var amountInput by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text("ক্যাশবক্স এন্ট্রি / ট্রান্সফার", color = GoldLight) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("in" to "জমা (+)", "out" to "উত্তোলন (-)", "transfer" to "ট্রান্সফার").forEach { (k, l) ->
                        FilterChip(selected = txType == k, onClick = { txType = k }, label = { Text(l) })
                    }
                }
                Text("চ্যানেল:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentChannel.entries) { ch ->
                        FilterChip(selected = channel == ch, onClick = { channel = ch }, label = { Text(ch.labelBn) })
                    }
                }
                if (txType == "transfer") {
                    Text("কোন চ্যানেলে যাবে:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PaymentChannel.entries.filter { it != channel }) { ch ->
                            FilterChip(selected = targetChannel == ch, onClick = { targetChannel = ch }, label = { Text(ch.labelBn) })
                        }
                    }
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("টাকার পরিমাণ (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("বিবরণ / নোট") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountInput.toDoubleOrNull() ?: 0.0
                if (amt > 0) onSubmit(channel, txType, amt, if (txType == "transfer") targetChannel else null, note)
            }) { Text("সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
