package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.PaymentChannel
import com.example.data.PrintSize
import com.example.data.StaffMember
import com.example.ui.CloudSyncState
import com.example.ui.ShopSnapshot
import com.example.ui.ShopViewModel
import com.example.ui.components.KpiTile
import com.example.ui.signOutFromGoogle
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
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters

@Composable
fun AdminOpsTab(
    snapshot: ShopSnapshot,
    viewModel: ShopViewModel
) {
    var mode by remember { mutableStateOf("EXP") }
    var reportPeriod by remember { mutableStateOf("দৈনিক") }
    var expenseFilter by remember { mutableStateOf("সব") }
    var showAddExp by remember { mutableStateOf(false) }
    var showAddStaff by remember { mutableStateOf(false) }
    var editingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var payingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var showAddSup by remember { mutableStateOf(false) }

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
    val periodSales = periodMemos.sumOf { it.totalAmount }
    val periodGrossProfit = periodMemos.sumOf { it.estimatedProfit }
    val periodExpenseTotal = periodExpenses.sumOf { it.amount }
    val periodNetProfit = periodGrossProfit - periodExpenseTotal

    val filteredExpenses = remember(snapshot.expenses, expenseFilter, today) {
        when (expenseFilter) {
            "আজকের" -> snapshot.expenses.filter { it.dateStr == today }
            "এই মাস" -> snapshot.expenses.filter { Formatters.isSameMonth(it.dateStr, today) }
            else -> snapshot.expenses
        }
    }
    val breakdown = remember(filteredExpenses) { snapshot.expenseBreakdown(filteredExpenses) }
    val filteredExpenseTotal = filteredExpenses.sumOf { it.amount }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-tabs matching screenshot 112.png
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = mode == "EXP",
                onClick = { mode = "EXP" },
                label = { Text("খরচ (${snapshot.expenses.size})") },
                modifier = Modifier.testTag("ops_tab_expense")
            )
            FilterChip(
                selected = mode == "STAFF",
                onClick = { mode = "STAFF" },
                label = { Text("স্টাফ (${snapshot.staff.size})") },
                modifier = Modifier.testTag("ops_tab_staff")
            )
            FilterChip(
                selected = mode == "SUP",
                onClick = { mode = "SUP" },
                label = { Text("সাপ্লায়ার (${snapshot.suppliers.size})") },
                modifier = Modifier.testTag("ops_tab_supplier")
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Live Business Report Summary Card (Daily / Weekly / Monthly)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NavyElevated,
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.TrendingUp, contentDescription = "আয় ও প্রফিট", tint = GoldLight, modifier = Modifier.size(18.dp))
                                Text(
                                    "সেল, আয় ও প্রফিট রিপোর্ট",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = GoldLight
                                )
                            }
                            Text(
                                "${periodMemos.size} টি সেল",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                color = NeonCyan
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("দৈনিক", "সাপ্তাহিক", "মাসিক").forEach { p ->
                                FilterChip(
                                    selected = reportPeriod == p,
                                    onClick = { reportPeriod = p },
                                    label = { Text(p) }
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniStatBox("মোট বিক্রি", Formatters.taka(periodSales), NeonCyan, Modifier.weight(1f))
                            MiniStatBox("মোট খরচ", Formatters.taka(periodExpenseTotal), CoralDue, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniStatBox("গ্রস প্রফিট", Formatters.taka(periodGrossProfit), GoldLight, Modifier.weight(1f))
                            MiniStatBox(
                                "নেট প্রফিট",
                                Formatters.taka(periodNetProfit),
                                if (periodNetProfit >= 0) EmeraldPaid else CoralDue,
                                Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            when (mode) {
                "EXP" -> {
                    item {
                        Button(
                            onClick = { showAddExp = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ops_add_expense_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "খরচ যোগ")
                            Spacer(Modifier.width(6.dp))
                            Text("দৈনিক খরচ যোগ করুন")
                        }
                    }

                    // Today & Month Expense Summary Tiles
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiTile(
                                title = "আজকের খরচ",
                                value = Formatters.taka(snapshot.todayExpenses),
                                accent = CoralDue,
                                icon = Icons.Rounded.Payments,
                                subtitle = "${snapshot.expenses.count { it.dateStr == today }} টি এন্ট্রি",
                                modifier = Modifier.weight(1f)
                            )
                            KpiTile(
                                title = "চলতি মাসের খরচ",
                                value = Formatters.taka(snapshot.monthExpenses),
                                accent = GoldLight,
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                subtitle = "মোট: ${Formatters.taka(snapshot.totalExpensesAll)}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Expense Filter Chips
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("সব", "আজকের", "এই মাস").forEach { f ->
                                FilterChip(
                                    selected = expenseFilter == f,
                                    onClick = { expenseFilter = f },
                                    label = { Text(f) }
                                )
                            }
                        }
                    }

                    // Category Breakdown Card
                    if (breakdown.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NavyCard,
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        "খরচের ক্যাটাগরি ব্রেকডাউন ($expenseFilter)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = GoldLight
                                    )
                                    breakdown.forEach { (cat, sum) ->
                                        val ratio = if (filteredExpenseTotal > 0) (sum / filteredExpenseTotal).toFloat().coerceIn(0.03f, 1f) else 0f
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(cat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                                Text(
                                                    Formatters.taka(sum),
                                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                                    color = CoralDue
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { ratio },
                                                color = CoralDue,
                                                trackColor = NavyElevated,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredExpenses.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NavyCard,
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "এখনও কোনো খরচ যুক্ত করা হয়নি। উপরে 'দৈনিক খরচ যোগ করুন' বাটনে ট্যাপ করুন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredExpenses, key = { it.id }) { exp ->
                            Surface(
                                color = NavyCard,
                                border = BorderStroke(1.dp, NavyBorder),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = CoralDue.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    exp.category,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CoralDue,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                Formatters.displayDate(exp.dateStr),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        Text(
                                            exp.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            PaymentChannel.fromKey(exp.paymentChannel).labelBn +
                                                (exp.note?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        Formatters.taka(exp.amount),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                        color = CoralDue
                                    )
                                    IconButton(onClick = { viewModel.deleteExpense(exp.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "ডিলিট", tint = CoralDue)
                                    }
                                }
                            }
                        }
                    }
                }

                "STAFF" -> {
                    item {
                        Button(
                            onClick = { showAddStaff = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ops_add_staff_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "স্টাফ যোগ")
                            Spacer(Modifier.width(6.dp))
                            Text("নতুন স্টাফ যোগ করুন")
                        }
                    }

                    if (snapshot.staff.isNotEmpty()) {
                        item {
                            val totalSal = snapshot.staff.sumOf { it.monthlySalary }
                            val totalPaid = snapshot.staff.sumOf { it.paidSalary }
                            val totalBalance = totalSal - totalPaid
                            val totalStaffMemos = snapshot.staff.sumOf { snapshot.staffMemoCount(it) }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NavyCard,
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("স্টাফ বিল ও পারফরম্যান্স সারসংক্ষেপ", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MiniStatBox("নির্ধারিত বেতন", Formatters.taka(totalSal), GoldLight, Modifier.weight(1f))
                                        MiniStatBox("প্রদত্ত", Formatters.taka(totalPaid), EmeraldPaid, Modifier.weight(1f))
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MiniStatBox(
                                            if (totalBalance >= 0) "বকেয়া" else "অগ্রিম",
                                            Formatters.taka(kotlin.math.abs(totalBalance)),
                                            if (totalBalance > 0) CoralDue else GoldLight,
                                            Modifier.weight(1f)
                                        )
                                        MiniStatBox("মোট মেমো কেটেছে", "$totalStaffMemos টি", NeonCyan, Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    if (snapshot.staff.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NavyCard,
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "এখনও কোনো স্টাফ যোগ করা হয়নি। স্টাফের নাম, বেতন/বিল ও মেমো কাউন্ট ট্র্যাক করতে নতুন স্টাফ যোগ করুন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(snapshot.staff, key = { it.id }) { st ->
                            val memoCnt = snapshot.staffMemoCount(st)
                            val balance = st.monthlySalary - st.paidSalary
                            Surface(
                                color = NavyCard,
                                border = BorderStroke(1.dp, NavyBorder),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                "${st.name} (${st.role})",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = GoldLight
                                            )
                                            if (st.phone.isNotBlank()) {
                                                Text(st.phone, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                            }
                                            Text(
                                                "বেতন/বিল: ${Formatters.taka(st.monthlySalary)} • প্রদত্ত: ${Formatters.taka(st.paidSalary)}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceGrotesk),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    when {
                                                        balance > 0 -> "বকেয়া: ${Formatters.taka(balance)}"
                                                        balance < 0 -> "অগ্রিম: ${Formatters.taka(-balance)}"
                                                        else -> "পরিশোধিত"
                                                    },
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = when {
                                                        balance > 0 -> CoralDue
                                                        balance < 0 -> GoldLight
                                                        else -> EmeraldPaid
                                                    }
                                                )
                                                Text(
                                                    "• মেমো: $memoCnt টি",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = SpaceGrotesk),
                                                    color = NeonCyan
                                                )
                                            }
                                            if (!st.lastPaidDate.isNullOrBlank()) {
                                                Text(
                                                    "শেষ পরিশোধ: ${Formatters.displayDate(st.lastPaidDate)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                            }
                                        }
                                        IconButton(onClick = { editingStaff = st }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "এডিট", tint = NeonCyan)
                                        }
                                        IconButton(onClick = { viewModel.deleteStaff(st.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "ডিলিট", tint = CoralDue)
                                        }
                                    }

                                    Button(
                                        onClick = { payingStaff = st },
                                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = TextOnGold),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("staff_pay_btn_${st.id}")
                                    ) {
                                        Icon(Icons.Rounded.Payments, contentDescription = "বিল দিন", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("বিল / বেতন দিন (খরচ ও ক্যাশে অটো-সমন্বয়)")
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Button(onClick = { showAddSup = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Add, contentDescription = "সাপ্লায়ার যোগ")
                            Spacer(Modifier.width(6.dp))
                            Text("সাপ্লায়ার ও ক্রয় খাতা যোগ")
                        }
                    }
                    items(snapshot.suppliers, key = { it.id }) { sup ->
                        Surface(color = NavyCard, border = BorderStroke(1.dp, NavyBorder), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${sup.name} (${sup.company})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                                    Text("মোট ক্রয়: ${Formatters.taka(sup.totalPurchased)} • পরিশোধ: ${Formatters.taka(sup.totalPaid)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    Text("বাকি: ${Formatters.taka(sup.dueAmount)}", style = MaterialTheme.typography.labelMedium, color = if (sup.dueAmount > 0) CoralDue else EmeraldPaid)
                                }
                                IconButton(onClick = { viewModel.deleteSupplier(sup.id) }) {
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

    if (showAddExp) {
        AddExpenseDialog(
            onDismiss = { showAddExp = false },
            onSave = { title, cat, amount, channel, dateStr, note ->
                viewModel.addExpense(title, cat, amount, channel, dateStr, note)
                showAddExp = false
            }
        )
    }

    if (showAddStaff || editingStaff != null) {
        StaffEditorDialog(
            existing = editingStaff,
            onDismiss = { showAddStaff = false; editingStaff = null },
            onSave = { name, role, phone, salary, paid, memoCount ->
                viewModel.saveStaff(editingStaff?.id, name, role, phone, salary, paid, memoCount)
                showAddStaff = false
                editingStaff = null
            }
        )
    }

    payingStaff?.let { member ->
        PayStaffBillDialog(
            member = member,
            onDismiss = { payingStaff = null },
            onPay = { amount, channel, dateStr, note ->
                viewModel.payStaffBill(member, amount, channel, dateStr, note)
                payingStaff = null
            }
        )
    }

    if (showAddSup) {
        var name by remember { mutableStateOf("") }
        var company by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var purchased by remember { mutableStateOf("") }
        var paid by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSup = false },
            containerColor = NavyCard,
            title = { Text("সাপ্লায়ার ও ক্রয় খাতা", color = GoldLight) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("সাপ্লায়ারের নাম *") }, singleLine = true)
                    OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("কোম্পানি") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("ফোন") }, singleLine = true)
                    OutlinedTextField(value = purchased, onValueChange = { purchased = it }, label = { Text("মোট ক্রয় (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = paid, onValueChange = { paid = it }, label = { Text("পরিশোধ (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        viewModel.saveSupplier(null, name, company, phone, purchased.toDoubleOrNull() ?: 0.0, paid.toDoubleOrNull() ?: 0.0, Formatters.todayStr(), null)
                        showAddSup = false
                    }
                }) { Text("সেভ করুন") }
            },
            dismissButton = { TextButton(onClick = { showAddSup = false }) { Text("বাতিল") } }
        )
    }
}

@Composable
private fun MiniStatBox(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = NavyCard,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
            Text(
                value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AdminSettingsTab(
    snapshot: ShopSnapshot,
    viewModel: ShopViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val json = viewModel.createBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                Toast.makeText(context, "JSON ব্যাকআপ সেভ হয়েছে", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "ব্যাকআপ ব্যর্থ: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val restoreOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                if (!text.isNullOrBlank()) viewModel.restoreFromBackupJson(text)
            } catch (e: Exception) {
                Toast.makeText(context, "রিস্টোর ব্যর্থ: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cloud Sync Status & Google Account Binding
        item {
            val totalPending = snapshot.pendingSyncCount + snapshot.pendingLocalChanges
            val syncStateColor = when {
                !snapshot.isCloudSignedIn -> GoldPrimary
                snapshot.cloudSyncState == CloudSyncState.SYNCING || snapshot.syncingCloud -> NeonCyan
                snapshot.cloudSyncState == CloudSyncState.FAILED -> CoralDue
                totalPending > 0 -> GoldPrimary
                else -> EmeraldPaid
            }
            val syncIcon = when {
                !snapshot.isCloudSignedIn -> Icons.Rounded.CloudOff
                snapshot.cloudSyncState == CloudSyncState.SYNCING || snapshot.syncingCloud -> Icons.Rounded.CloudSync
                snapshot.cloudSyncState == CloudSyncState.FAILED -> Icons.Rounded.CloudOff
                else -> Icons.Rounded.CloudDone
            }
            val syncStatusText = when {
                snapshot.cloudSyncState == CloudSyncState.SYNCING || snapshot.syncingCloud -> "সিঙ্ক হচ্ছে..."
                snapshot.cloudSyncState == CloudSyncState.FAILED -> "সিঙ্ক ব্যর্থ"
                totalPending > 0 -> "পেন্ডিং ($totalPending টি পরিবর্তন)"
                snapshot.cloudSyncState == CloudSyncState.SYNCED -> "সিঙ্ক সম্পন্ন"
                else -> "সংযুক্ত"
            }

            Surface(
                color = NavyCard,
                border = BorderStroke(
                    1.dp,
                    when {
                        snapshot.isCloudSignedIn && snapshot.cloudSyncState == CloudSyncState.FAILED -> CoralDue.copy(alpha = 0.6f)
                        snapshot.isCloudSignedIn -> EmeraldPaid.copy(alpha = 0.5f)
                        else -> NavyBorder
                    }
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cloud_account_status_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            syncIcon,
                            contentDescription = "সিঙ্ক স্ট্যাটাস",
                            tint = syncStateColor,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (snapshot.isCloudSignedIn) {
                                        snapshot.signedInEmail ?: "Google অ্যাকাউন্ট"
                                    } else {
                                        "অফলাইন লোকাল মোড"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (snapshot.isCloudSignedIn) MaterialTheme.colorScheme.onSurface else GoldLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (snapshot.isCloudSignedIn) {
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

                            if (snapshot.isCloudSignedIn) {
                                Text(
                                    text = "স্ট্যাটাস: $syncStatusText • লাস্ট সিঙ্ক: ${snapshot.lastSyncedAt ?: "এখনও হয়নি"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = syncStateColor
                                )
                                snapshot.cloudSyncError?.takeIf { snapshot.cloudSyncState == CloudSyncState.FAILED }?.let { err ->
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CoralDue
                                    )
                                }
                            } else {
                                Text(
                                    text = "অফলাইনে সব হিসাব ও PIN 3247 চালু আছে। ক্লাউড ব্যাকআপ ও অটো-সিঙ্ক চালু করতে Google অ্যাকাউন্ট যুক্ত করুন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    if (snapshot.isCloudSignedIn) {
                        if (snapshot.cloudSyncState == CloudSyncState.SYNCING || snapshot.syncingCloud) {
                            LinearProgressIndicator(
                                color = NeonCyan,
                                trackColor = NavyElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.syncNow() },
                                enabled = !snapshot.syncingCloud,
                                border = BorderStroke(1.dp, NeonCyan),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_now_button")
                            ) {
                                Text(
                                    if (snapshot.syncingCloud) "সিঙ্ক হচ্ছে..." else "এখনই সিঙ্ক",
                                    color = NeonCyan,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    signOutFromGoogle(credentialManager, scope) {
                                        viewModel.onSignedOut(lockAdminPanel = false)
                                    }
                                },
                                border = BorderStroke(1.dp, CoralDue),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cloud_card_sign_out_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "লগ আউট",
                                    tint = CoralDue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("লগ আউট", color = CoralDue, maxLines = 1)
                            }
                        }
                    } else {
                        com.example.ui.GoogleSignInButton(
                            onClickStart = { viewModel.setAuthError(null) },
                            onAuthSuccess = {
                                viewModel.setAuthError(null)
                                viewModel.onGoogleSignInCompleted()
                            },
                            onAuthError = { viewModel.setAuthError(it) }
                        )
                        snapshot.authError?.let { err ->
                            Surface(
                                color = CoralDue.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, CoralDue.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CoralDue,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Default Print Size
        item {
            Surface(color = NavyCard, border = BorderStroke(1.dp, NavyBorder), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ডিফল্ট মেমো প্রিন্ট সাইজ", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrintSize.entries.forEach { size ->
                            FilterChip(
                                selected = snapshot.defaultPrintSize == size,
                                onClick = { viewModel.setDefaultPrintSize(size) },
                                label = { Text(size.key) }
                            )
                        }
                    }
                }
            }
        }

        // PIN Change Settings
        item {
            Surface(color = NavyCard, border = BorderStroke(1.dp, NavyBorder), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.LockReset, contentDescription = "PIN পরিবর্তন", tint = NeonCyan)
                        Text("অ্যাডমিন PIN পরিবর্তন করুন", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                    }
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("নতুন ৪ সংখ্যার PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                        label = { Text("PIN পুনরায় লিখুন") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (newPin.length == 4 && newPin == confirmPin) {
                                viewModel.changeAdminPin(newPin)
                                newPin = ""
                                confirmPin = ""
                            } else {
                                Toast.makeText(context, "দুই ঘরেই একই ৪ সংখ্যার PIN দিন", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("change_pin_button")
                    ) { Text("PIN আপডেট করুন") }
                }
            }
        }

        // Local JSON Backup & Restore
        item {
            Surface(color = NavyCard, border = BorderStroke(1.dp, NavyBorder), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("লোকাল JSON ব্যাকআপ ও রিস্টোর", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { backupCreateLauncher.launch("galachipa_backup_${Formatters.todayStr()}.json") },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = MaterialTheme.colorScheme.onSecondary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("json_backup_button")
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = "ব্যাকআপ", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ব্যাকআপ")
                        }
                        OutlinedButton(
                            onClick = { restoreOpenLauncher.launch(arrayOf("application/json", "text/plain")) },
                            border = BorderStroke(1.dp, NeonCyan),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("json_restore_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = "রিস্টোর", tint = NeonCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("রিস্টোর", color = NeonCyan)
                        }
                    }
                }
            }
        }

        // Full Sign Out & Lock Admin (only when signed in)
        if (snapshot.isCloudSignedIn) {
            item {
                OutlinedButton(
                    onClick = {
                        viewModel.lockAdmin()
                        signOutFromGoogle(credentialManager, scope) {
                            onSignedOut()
                        }
                    },
                    border = BorderStroke(1.dp, CoralDue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "লগ আউট ও অ্যাডমিন লক", tint = CoralDue)
                    Spacer(Modifier.width(8.dp))
                    Text("লগ আউট ও অ্যাডমিন লক করুন", color = CoralDue)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
