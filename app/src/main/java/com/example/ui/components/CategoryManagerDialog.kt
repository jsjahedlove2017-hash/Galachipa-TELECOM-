package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Category
import com.example.data.Product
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

private val CATEGORY_ICON_OPTIONS = listOf(
    "mobile" to "মোবাইল",
    "electrical" to "ইলেকট্রিক",
    "fan_wire" to "ফ্যান/তার",
    "stationery" to "মনোহারি"
)

/**
 * Hierarchical Main Category -> Editable Subcategory Manager Modal.
 * Supports creating new main categories, editing/renaming main category + discount %,
 * safe deletion with product reassignment, and per-subcategory add/rename/delete chips
 * (plus comma-separated batch add) synced across local storage and Firestore.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryManagerDialog(
    categories: List<Category>,
    products: List<Product>,
    onDismiss: () -> Unit,
    onSaveCategory: (
        existingId: String?,
        name: String,
        discountPercent: Double,
        imageKey: String,
        subcategories: List<String>,
        subcategoryRenames: Map<String, String>
    ) -> Unit,
    onDeleteCategory: (toDelete: Category, reassignTarget: Category?) -> Unit
) {
    var selectedCatId by remember(categories.firstOrNull()?.id) {
        mutableStateOf(categories.firstOrNull()?.id)
    }
    var catMenuExpanded by remember { mutableStateOf(false) }

    val selectedCat = categories.firstOrNull { it.id == selectedCatId } ?: categories.firstOrNull()
    LaunchedEffect(categories) {
        if (selectedCatId != null && categories.none { it.id == selectedCatId }) {
            selectedCatId = categories.firstOrNull()?.id
        }
    }

    // Editable fields for the currently selected main category
    var editName by remember(selectedCat?.id, selectedCat?.name) { mutableStateOf(selectedCat?.name.orEmpty()) }
    var editDiscount by remember(selectedCat?.id, selectedCat?.discountPercent) {
        mutableStateOf(selectedCat?.discountPercent?.let { Formatters.qty(it) } ?: "0")
    }
    var editImgKey by remember(selectedCat?.id, selectedCat?.imageKey) { mutableStateOf(selectedCat?.imageKey ?: "mobile") }
    var editSubs by remember(selectedCat?.id, selectedCat?.subcategories) {
        mutableStateOf(selectedCat?.subcategories.orEmpty())
    }
    var subRenames by remember(selectedCat?.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var newSubInput by remember { mutableStateOf("") }
    var showBulkComma by remember { mutableStateOf(false) }
    var bulkCommaText by remember(selectedCat?.id) { mutableStateOf(selectedCat?.subcategories?.joinToString(", ").orEmpty()) }

    var showNewMainCatDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var renamingSubIndex by remember { mutableStateOf<Int?>(null) }

    fun addSubFromInput() {
        val parsed = newSubInput.split(",")
            .map { it.trim().take(80) }
            .filter { it.isNotBlank() }
        if (parsed.isEmpty()) return
        editSubs = (editSubs + parsed).distinct().take(30)
        bulkCommaText = editSubs.joinToString(", ")
        newSubInput = ""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = NavyCard,
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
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
                            text = "ক্যাটাগরি ও সাব-ক্যাটাগরি ম্যানেজার",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = GoldLight
                        )
                        Text(
                            text = "মোট ${categories.size} টি মেইন ক্যাটাগরি",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন")
                    }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = NavyBorder)
                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Main Category Dropdown + "+ নতুন মেইন ক্যাটাগরি" button
                    Text(
                        text = "মেইন ক্যাটাগরি নির্বাচন করুন",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = NeonCyan
                    )

                    ExposedDropdownMenuBox(
                        expanded = catMenuExpanded,
                        onExpandedChange = { catMenuExpanded = it },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val prodCount = selectedCat?.let { sc -> products.count { it.categoryId == sc.id } } ?: 0
                        OutlinedTextField(
                            value = selectedCat?.let { "${it.name} ($prodCount পণ্য • ${Formatters.qty(it.discountPercent)}%)" }
                                ?: "কোনো ক্যাটাগরি নেই",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("মেইন ক্যাটাগরি") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("cat_manager_main_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = catMenuExpanded,
                            onDismissRequest = { catMenuExpanded = false }
                        ) {
                            categories.forEach { cat ->
                                val cnt = products.count { it.categoryId == cat.id }
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(cat.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                "$cnt • ${Formatters.qty(cat.discountPercent)}%",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = SpaceGrotesk),
                                                color = TextSecondary
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedCatId = cat.id
                                        catMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showNewMainCatDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = MaterialTheme.colorScheme.onSecondary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("cat_manager_new_main_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "নতুন মেইন ক্যাটাগরি", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("নতুন মেইন ক্যাটাগরি", maxLines = 1)
                        }
                        if (selectedCat != null) {
                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                border = BorderStroke(1.dp, CoralDue),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("cat_manager_delete_main_btn")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "মেইন ক্যাটাগরি ডিলিট", tint = CoralDue, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ডিলিট", color = CoralDue)
                            }
                        }
                    }

                    // 2. Edit Selected Main Category Fields
                    if (selectedCat != null) {
                        Surface(
                            color = NavyElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, NavyBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "মেইন ক্যাটাগরির তথ্য (এডিটযোগ্য)",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = GoldLight
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = editName,
                                        onValueChange = { editName = it },
                                        label = { Text("ক্যাটাগরির নাম *") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1.5f)
                                            .testTag("cat_manager_edit_name")
                                    )
                                    OutlinedTextField(
                                        value = editDiscount,
                                        onValueChange = { editDiscount = it },
                                        label = { Text("ক্রয় ডিসকাউন্ট %") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("cat_manager_edit_discount")
                                    )
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(CATEGORY_ICON_OPTIONS) { (k, label) ->
                                        FilterChip(
                                            selected = editImgKey == k,
                                            onClick = { editImgKey = k },
                                            label = { Text(label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = NeonCyan,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Editable Subcategory Manager directly below selected Main Category
                        Surface(
                            color = NavyElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "সাব-ক্যাটাগরি (${editSubs.size}/30)",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = NeonCyan
                                    )
                                    TextButton(onClick = {
                                        showBulkComma = !showBulkComma
                                        if (showBulkComma) bulkCommaText = editSubs.joinToString(", ")
                                    }) {
                                        Text(
                                            if (showBulkComma) "চিপ মোড" else "কমা দিয়ে এডিট",
                                            color = GoldLight,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }

                                // "+ সাব-ক্যাটাগরি যোগ করুন" quick input
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = newSubInput,
                                        onValueChange = { newSubInput = it },
                                        placeholder = { Text("যেমন: কভার, গ্লাস, চার্জার") },
                                        label = { Text("+ সাব-ক্যাটাগরি যোগ করুন") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { addSubFromInput() }),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("cat_manager_add_sub_input")
                                    )
                                    Button(
                                        onClick = { addSubFromInput() },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .height(52.dp)
                                            .testTag("cat_manager_add_sub_btn")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "সাব-ক্যাটাগরি যোগ", modifier = Modifier.size(18.dp))
                                        Text("যোগ")
                                    }
                                }

                                if (showBulkComma) {
                                    OutlinedTextField(
                                        value = bulkCommaText,
                                        onValueChange = { text ->
                                            bulkCommaText = text
                                            editSubs = text.split(",")
                                                .map { it.trim().take(80) }
                                                .filter { it.isNotBlank() }
                                                .distinct()
                                                .take(30)
                                        },
                                        label = { Text("সাব-ক্যাটাগরি (কমা দিয়ে আলাদা)") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (editSubs.isEmpty()) {
                                    Text(
                                        text = "এখনো কোনো সাব-ক্যাটাগরি নেই। উপরের বক্সে লিখে 'যোগ' চাপুন।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                } else {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        editSubs.forEachIndexed { idx, sub ->
                                            val usedCount = products.count {
                                                it.categoryId == selectedCat.id && it.subcategory == sub
                                            }
                                            Surface(
                                                color = NavyCard,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, NavyBorder)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(start = 10.dp)
                                                ) {
                                                    Text(
                                                        text = if (usedCount > 0) "$sub ($usedCount)" else sub,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = GoldLight,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    IconButton(
                                                        onClick = { renamingSubIndex = idx }
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.Edit,
                                                            contentDescription = "$sub রিনেম",
                                                            tint = NeonCyan,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            editSubs = editSubs.toMutableList().apply { removeAt(idx) }
                                                            bulkCommaText = editSubs.joinToString(", ")
                                                        }
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.Close,
                                                            contentDescription = "$sub ডিলিট",
                                                            tint = CoralDue,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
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
                        Text("বন্ধ করুন")
                    }
                    if (selectedCat != null) {
                        Button(
                            onClick = {
                                if (editName.isNotBlank()) {
                                    onSaveCategory(
                                        selectedCat.id,
                                        editName.trim(),
                                        (editDiscount.toDoubleOrNull() ?: selectedCat.discountPercent).coerceIn(0.0, 100.0),
                                        editImgKey,
                                        editSubs,
                                        subRenames
                                    )
                                    subRenames = emptyMap()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("cat_manager_save_btn")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = "সংরক্ষণ", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("পরিবর্তন সেভ করুন", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    // Sub-dialog: Add New Main Category
    if (showNewMainCatDialog) {
        var newName by remember { mutableStateOf("") }
        var newDisc by remember { mutableStateOf("0") }
        var newSubs by remember { mutableStateOf("") }
        var newImg by remember { mutableStateOf("mobile") }
        AlertDialog(
            onDismissRequest = { showNewMainCatDialog = false },
            containerColor = NavyCard,
            title = { Text("নতুন মেইন ক্যাটাগরি যোগ করুন", color = GoldLight) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("মেইন ক্যাটাগরির নাম *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_main_cat_name")
                    )
                    OutlinedTextField(
                        value = newDisc,
                        onValueChange = { newDisc = it },
                        label = { Text("ডিফল্ট ক্রয় ডিসকাউন্ট (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newSubs,
                        onValueChange = { newSubs = it },
                        label = { Text("সাব-ক্যাটাগরি (কমা দিয়ে আলাদা, ঐচ্ছিক)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CATEGORY_ICON_OPTIONS) { (k, label) ->
                            FilterChip(selected = newImg == k, onClick = { newImg = k }, label = { Text(label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank()) {
                        val parsedSubs = newSubs.split(",").map { it.trim().take(80) }.filter { it.isNotBlank() }.distinct().take(30)
                        onSaveCategory(null, newName.trim(), newDisc.toDoubleOrNull() ?: 0.0, newImg, parsedSubs, emptyMap())
                        showNewMainCatDialog = false
                    }
                }) { Text("যোগ করুন") }
            },
            dismissButton = { TextButton(onClick = { showNewMainCatDialog = false }) { Text("বাতিল") } }
        )
    }

    // Sub-dialog: Rename Subcategory
    renamingSubIndex?.let { idx ->
        val oldSub = editSubs.getOrNull(idx)
        if (oldSub != null) {
            var updatedSub by remember(oldSub) { mutableStateOf(oldSub) }
            AlertDialog(
                onDismissRequest = { renamingSubIndex = null },
                containerColor = NavyCard,
                title = { Text("সাব-ক্যাটাগরি রিনেম করুন", color = GoldLight) },
                text = {
                    OutlinedTextField(
                        value = updatedSub,
                        onValueChange = { updatedSub = it },
                        label = { Text("নতুন নাম") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        val clean = updatedSub.trim().take(80)
                        if (clean.isNotBlank()) {
                            val list = editSubs.toMutableList()
                            list[idx] = clean
                            editSubs = list.distinct()
                            bulkCommaText = editSubs.joinToString(", ")
                            if (clean != oldSub) {
                                subRenames = subRenames + (oldSub to clean)
                            }
                            renamingSubIndex = null
                        }
                    }) { Text("আপডেট") }
                },
                dismissButton = { TextButton(onClick = { renamingSubIndex = null }) { Text("বাতিল") } }
            )
        }
    }

    // Sub-dialog: Safe Delete Confirmation with Product Reassignment
    if (showDeleteConfirm && selectedCat != null) {
        val affectedProducts = products.count { it.categoryId == selectedCat.id }
        val otherCategories = categories.filter { it.id != selectedCat.id }
        var targetCat by remember(selectedCat.id, otherCategories) { mutableStateOf(otherCategories.firstOrNull()) }
        var targetMenuExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = NavyCard,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = "সতর্কতা", tint = CoralDue)
                    Text("ক্যাটাগরি ডিলিট করুন", color = CoralDue)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "'${selectedCat.name}' ক্যাটাগরিটি ডিলিট করতে চান?",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    if (affectedProducts > 0) {
                        if (otherCategories.isEmpty()) {
                            Text(
                                text = "এই ক্যাটাগরিতে $affectedProducts টি পণ্য আছে। ডিলিট করার আগে নতুন আরেকটি মেইন ক্যাটাগরি তৈরি করুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralDue
                            )
                        } else {
                            Text(
                                text = "এই ক্যাটাগরির $affectedProducts টি পণ্য হারিয়ে যাবে না — কোন ক্যাটাগরিতে সরাবেন তা নির্বাচন করুন:",
                                style = MaterialTheme.typography.bodySmall,
                                color = GoldLight
                            )
                            ExposedDropdownMenuBox(
                                expanded = targetMenuExpanded,
                                onExpandedChange = { targetMenuExpanded = it }
                            ) {
                                OutlinedTextField(
                                    value = targetCat?.name.orEmpty(),
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("টার্গেট ক্যাটাগরি") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = targetMenuExpanded) },
                                    modifier = Modifier
                                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = targetMenuExpanded,
                                    onDismissRequest = { targetMenuExpanded = false }
                                ) {
                                    otherCategories.forEach { other ->
                                        DropdownMenuItem(
                                            text = { Text(other.name) },
                                            onClick = {
                                                targetCat = other
                                                targetMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Text("এই ক্যাটাগরিতে কোনো পণ্য নেই, নিরাপদে ডিলিট করা যাবে।", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            },
            confirmButton = {
                val canDelete = affectedProducts == 0 || targetCat != null
                Button(
                    enabled = canDelete,
                    onClick = {
                        onDeleteCategory(selectedCat, if (affectedProducts > 0) targetCat else null)
                        showDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralDue)
                ) { Text("হ্যাঁ, ডিলিট করুন") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("বাতিল") } }
        )
    }
}
