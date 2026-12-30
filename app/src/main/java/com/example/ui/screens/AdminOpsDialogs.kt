package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.PaymentChannel
import com.example.data.StaffMember
import com.example.ui.theme.CoralDue
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.TextOnGold
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters

val EXPENSE_CATEGORY_PRESETS = listOf(
    "দোকান ভাড়া",
    "রোড খরচ",
    "বিদ্যুৎ বিল",
    "স্টাফ বিল/বেতন",
    "আপ্যায়ন",
    "কাস্টম"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, category: String, amount: Double, channel: PaymentChannel, dateStr: String, note: String?) -> Unit
) {
    var selectedPreset by remember { mutableStateOf(EXPENSE_CATEGORY_PRESETS.first()) }
    var customCategory by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(Formatters.todayStr()) }
    var channel by remember { mutableStateOf(PaymentChannel.CASH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text("দৈনিক খরচ যোগ করুন", color = GoldLight) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("খরচের ক্যাটাগরি / ট্যাগ", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EXPENSE_CATEGORY_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = { selectedPreset = preset },
                            label = { Text(preset) }
                        )
                    }
                }
                if (selectedPreset == "কাস্টম") {
                    OutlinedTextField(
                        value = customCategory,
                        onValueChange = { customCategory = it },
                        label = { Text("কাস্টম ক্যাটাগরির নাম *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("খরচের বিবরণ / শিরোনাম *") },
                    placeholder = { Text("যেমন: এপ্রিল মাসের দোকান ভাড়া") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("টাকা (৳) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expense_amount_input")
                    )
                    OutlinedTextField(
                        value = dateStr,
                        onValueChange = { dateStr = it },
                        label = { Text("তারিখ") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("অতিরিক্ত নোট (ঐচ্ছিক)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("পেমেন্ট মাধ্যম", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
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
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = amountText.toDoubleOrNull() ?: 0.0
                    val finalCat = if (selectedPreset == "কাস্টম") {
                        customCategory.trim().ifBlank { "কাস্টম" }
                    } else selectedPreset
                    val finalTitle = title.trim().ifBlank { finalCat }
                    if (v > 0.0) {
                        onSave(
                            finalTitle,
                            finalCat,
                            v,
                            channel,
                            dateStr.trim().ifBlank { Formatters.todayStr() },
                            note.trim().takeIf { it.isNotBlank() }
                        )
                    }
                },
                modifier = Modifier.testTag("expense_save_btn")
            ) { Text("সেভ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
fun StaffEditorDialog(
    existing: StaffMember?,
    onDismiss: () -> Unit,
    onSave: (name: String, role: String, phone: String, monthlySalary: Double, paidSalary: Double, memoCount: Long) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var role by remember { mutableStateOf(existing?.role ?: "সেলসম্যান") }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var salary by remember { mutableStateOf(existing?.monthlySalary?.let { Formatters.qty(it) }.orEmpty()) }
    var paid by remember { mutableStateOf(existing?.paidSalary?.let { Formatters.qty(it) } ?: "0") }
    var memoCountText by remember { mutableStateOf(existing?.memoCount?.toString() ?: "0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text(if (existing == null) "নতুন স্টাফ যোগ করুন" else "স্টাফ তথ্য এডিট করুন", color = GoldLight) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("স্টাফের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("পদবি (যেমন: সেলসম্যান, ম্যানেজার)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("মোবাইল নম্বর") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = salary,
                        onValueChange = { salary = it },
                        label = { Text("নির্ধারিত বেতন/বিল (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paid,
                        onValueChange = { paid = it },
                        label = { Text("প্রদত্ত (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = memoCountText,
                    onValueChange = { memoCountText = it.filter(Char::isDigit) },
                    label = { Text("প্রাথমিক মেমো সংখ্যা") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            name.trim(),
                            role.trim().ifBlank { "সেলসম্যান" },
                            phone.trim(),
                            salary.toDoubleOrNull() ?: 0.0,
                            paid.toDoubleOrNull() ?: 0.0,
                            memoCountText.toLongOrNull() ?: 0L
                        )
                    }
                }
            ) { Text("সেভ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
fun PayStaffBillDialog(
    member: StaffMember,
    onDismiss: () -> Unit,
    onPay: (amount: Double, channel: PaymentChannel, dateStr: String, note: String?) -> Unit
) {
    val balance = member.monthlySalary - member.paidSalary // >0 due, <0 advance
    var amountText by remember { mutableStateOf(if (balance > 0) Formatters.qty(balance) else "") }
    var note by remember { mutableStateOf(if (balance > 0) "বেতন/বিল পরিশোধ" else "অগ্রিম বিল") }
    var dateStr by remember { mutableStateOf(Formatters.todayStr()) }
    var channel by remember { mutableStateOf(PaymentChannel.CASH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text("বিল / বেতন প্রদান", color = GoldLight) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NavyBackground.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${member.name} (${member.role})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                        Text(
                            "নির্ধারিত: ${Formatters.taka(member.monthlySalary)} • প্রদত্ত: ${Formatters.taka(member.paidSalary)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceGrotesk),
                            color = TextSecondary
                        )
                        Text(
                            when {
                                balance > 0 -> "বকেয়া আছে: ${Formatters.taka(balance)}"
                                balance < 0 -> "অগ্রিম দেওয়া: ${Formatters.taka(-balance)}"
                                else -> "সম্পূর্ণ পরিশোধিত"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                balance > 0 -> CoralDue
                                balance < 0 -> GoldLight
                                else -> EmeraldPaid
                            }
                        )
                    }
                }

                if (balance > 0) {
                    AssistChip(
                        onClick = { amountText = Formatters.qty(balance) },
                        label = { Text("পুরো বকেয়া বসান (${Formatters.taka(balance)})") }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("টাকা (৳) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("staff_pay_amount_input")
                    )
                    OutlinedTextField(
                        value = dateStr,
                        onValueChange = { dateStr = it },
                        label = { Text("তারিখ") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("বিবরণ / নোট") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("কোন চ্যানেল থেকে দেওয়া হবে:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentChannel.entries) { c ->
                        FilterChip(
                            selected = channel == c,
                            onClick = { channel = c },
                            label = { Text(c.labelBn) }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NeonCyan.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = "সমন্বয় তথ্য", tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "প্রদান করলে তা অটোমেটিক দৈনিক খরচে ('স্টাফ বিল/বেতন') ও ক্যাশবক্সে সমন্বয় হবে।",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = amountText.toDoubleOrNull() ?: 0.0
                    if (v > 0.0) {
                        onPay(v, channel, dateStr.trim().ifBlank { Formatters.todayStr() }, note.trim().takeIf { it.isNotBlank() })
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = TextOnGold),
                modifier = Modifier.testTag("staff_pay_confirm_btn")
            ) { Text("পরিশোধ নিশ্চিত করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
