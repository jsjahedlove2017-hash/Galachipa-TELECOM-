package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Category
import com.example.data.Product
import com.example.data.ProductUnit
import com.example.ui.ShopSnapshot
import com.example.ui.ShopViewModel
import com.example.ui.components.BulkImportDialog
import com.example.ui.components.CategoryManagerDialog
import com.example.ui.components.ProductVisualImage
import com.example.ui.theme.CoralDue
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters
import com.example.util.LocalImageStore

@Composable
fun AdminInventoryTab(
    snapshot: ShopSnapshot,
    viewModel: ShopViewModel
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showAddProduct by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showBulkImportDialog by remember { mutableStateOf(false) }

    val filtered = remember(snapshot.products, search) {
        val q = search.trim()
        if (q.isEmpty()) snapshot.products
        else snapshot.products.filter {
            it.name.contains(q, true) || it.categoryName.contains(q, true) || it.subcategory.contains(q, true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showAddProduct = true },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_add_product_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "নতুন পণ্য", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("নতুন পণ্য")
                }
                OutlinedButton(
                    onClick = { showBulkImportDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GoldPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_bulk_upload_btn")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = "এক্সেল/CSV/PDF", tint = GoldLight, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Excel / CSV", color = GoldLight)
                }
            }
            OutlinedButton(
                onClick = { showCategoryDialog = true },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NavyBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_manage_categories_btn")
            ) {
                Icon(Icons.Rounded.Category, contentDescription = "ক্যাটাগরি", tint = NeonCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("ক্যাটাগরি ও সাব-ক্যাটাগরি ম্যানেজ করুন (${snapshot.categories.size})")
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("ইনভেন্টরিতে পণ্য খুঁজুন (${filtered.size})") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "সার্চ") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.id }) { prod ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NavyCard,
                    border = BorderStroke(1.dp, if (prod.lowStock) CoralDue.copy(alpha = 0.6f) else NavyBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProductVisualImage(
                            product = prod,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                prod.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${prod.categoryName} • ${prod.subcategory}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1
                            )
                            Text(
                                "ক্রয়: ${Formatters.taka(prod.purchasePrice)} | বিক্রয়: ${Formatters.taka(prod.sellingPrice)} | স্টক: ${Formatters.qty(prod.stock)} ${prod.unit}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = SpaceGrotesk),
                                color = if (prod.lowStock) CoralDue else GoldLight
                            )
                        }
                        IconButton(onClick = { editingProduct = prod }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "এডিট", tint = NeonCyan)
                        }
                        IconButton(onClick = { viewModel.deleteProduct(prod.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "ডিলিট", tint = CoralDue)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showAddProduct || editingProduct != null) {
        ProductEditorDialog(
            existing = editingProduct,
            categories = snapshot.categories,
            onDismiss = { showAddProduct = false; editingProduct = null },
            onSave = { name, cat, sub, unit, buy, sell, stock, threshold, editable, imgUrl, localPath, featured ->
                viewModel.saveProduct(
                    existingId = editingProduct?.id,
                    name = name,
                    categoryId = cat.id,
                    categoryName = cat.name,
                    subcategory = sub,
                    unit = unit,
                    purchasePrice = buy,
                    sellingPrice = sell,
                    stock = stock,
                    lowStockThreshold = threshold,
                    priceEditable = editable,
                    imageKey = cat.imageKey,
                    imageUrl = imgUrl,
                    localImagePath = localPath,
                    featured = featured,
                    notes = editingProduct?.notes
                )
                showAddProduct = false
                editingProduct = null
            }
        )
    }

    if (showCategoryDialog) {
        CategoryManagerDialog(
            categories = snapshot.categories,
            products = snapshot.products,
            onDismiss = { showCategoryDialog = false },
            onSaveCategory = { existingId, name, disc, imgKey, subs, renames ->
                viewModel.saveCategory(existingId, name, disc, imgKey, subs, renames)
            },
            onDeleteCategory = { toDelete, target ->
                viewModel.deleteCategory(toDelete, target)
            }
        )
    }

    if (showBulkImportDialog) {
        BulkImportDialog(
            categories = snapshot.categories,
            isCloudSignedIn = snapshot.isCloudSignedIn,
            onDismiss = { showBulkImportDialog = false },
            onConfirmImport = { rows, autoCalcMissingPurchase ->
                viewModel.importBulkProducts(rows, autoCalcMissingPurchase)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorDialog(
    existing: Product?,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, Category, String, String, Double, Double, Double, Double, Boolean, String?, String?, Boolean) -> Unit
) {
    val context = LocalContext.current
    val defaultCat = categories.firstOrNull { it.id == existing?.categoryId } ?: categories.firstOrNull()
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var selectedCat by remember { mutableStateOf(defaultCat) }
    var catMenuExpanded by remember { mutableStateOf(false) }
    var subMenuExpanded by remember { mutableStateOf(false) }
    var subcategory by remember { mutableStateOf(existing?.subcategory.orEmpty()) }
    var unit by remember { mutableStateOf(existing?.unit ?: ProductUnit.PIECE.label) }
    var buyPrice by remember { mutableStateOf(existing?.purchasePrice?.let { Formatters.qty(it) }.orEmpty()) }
    var sellPrice by remember { mutableStateOf(existing?.sellingPrice?.let { Formatters.qty(it) }.orEmpty()) }
    var stock by remember { mutableStateOf(existing?.stock?.let { Formatters.qty(it) } ?: "1000") }
    var lowThreshold by remember { mutableStateOf(existing?.lowStockThreshold?.let { Formatters.qty(it) } ?: "20") }
    var editablePrice by remember { mutableStateOf(existing?.priceEditable ?: false) }
    var featured by remember { mutableStateOf(existing?.featured ?: false) }
    var imageUrl by remember { mutableStateOf(existing?.imageUrl.orEmpty()) }
    var localImagePath by remember { mutableStateOf(existing?.localImagePath) }

    val availableSubs = selectedCat?.subcategories.orEmpty()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            LocalImageStore.saveCompressedImage(context, uri)
                .onSuccess { path ->
                    localImagePath = path
                    Toast.makeText(context, "ছবি কম্প্রেস করে ডিভাইসে সেভ হয়েছে", Toast.LENGTH_SHORT).show()
                }
                .onFailure {
                    Toast.makeText(context, "ছবি সেভ ব্যর্থ: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text(if (existing == null) "নতুন পণ্য যোগ করুন" else "পণ্য এডিট করুন", color = GoldLight) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("পণ্যের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                // Synced Main Category Dropdown
                ExposedDropdownMenuBox(
                    expanded = catMenuExpanded,
                    onExpandedChange = { catMenuExpanded = it },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedCat?.name.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("মেইন ক্যাটাগরি *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catMenuExpanded) },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("product_editor_cat_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = catMenuExpanded,
                        onDismissRequest = { catMenuExpanded = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    if (selectedCat?.id != cat.id) {
                                        selectedCat = cat
                                        if (subcategory !in cat.subcategories) subcategory = ""
                                    }
                                    catMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                // Synced Subcategory Dropdown (editable + quick pick from selected main category)
                ExposedDropdownMenuBox(
                    expanded = subMenuExpanded && availableSubs.isNotEmpty(),
                    onExpandedChange = { subMenuExpanded = it },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = subcategory,
                        onValueChange = { subcategory = it },
                        label = { Text("সাব-ক্যাটাগরি") },
                        placeholder = { Text(if (availableSubs.isNotEmpty()) "নির্বাচন করুন বা লিখুন" else "লিখুন") },
                        trailingIcon = {
                            if (availableSubs.isNotEmpty()) {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = subMenuExpanded)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                            .fillMaxWidth()
                            .testTag("product_editor_sub_dropdown")
                    )
                    if (availableSubs.isNotEmpty()) {
                        ExposedDropdownMenu(
                            expanded = subMenuExpanded,
                            onDismissRequest = { subMenuExpanded = false }
                        ) {
                            availableSubs.forEach { sub ->
                                DropdownMenuItem(
                                    text = { Text(sub) },
                                    onClick = {
                                        subcategory = sub
                                        subMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                Text("বিক্রির একক", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProductUnit.allLabels.forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = buyPrice,
                        onValueChange = { buyPrice = it },
                        label = { Text("ক্রয় (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sellPrice,
                        onValueChange = { sellPrice = it },
                        label = { Text("বিক্রয় (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stock,
                        onValueChange = { stock = it },
                        label = { Text("স্টক ($unit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lowThreshold,
                        onValueChange = { lowThreshold = it },
                        label = { Text("লো-স্টক") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Local Photo Picker (Compressed WebP/JPEG) + Image URL
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "গ্যালারি ছবি", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (localImagePath != null) "লোকাল ছবি সেট আছে (পরিবর্তন)" else "গ্যালারি থেকে ছবি আপলোড")
                }
                OutlinedTextField(value = imageUrl, onValueChange = { imageUrl = it }, label = { Text("অথবা ইমেজ URL (ঐচ্ছিক)") }, singleLine = true)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("দাম এডিটযোগ্য")
                    Switch(checked = editablePrice, onCheckedChange = { editablePrice = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("হোমে ফিচার্ড দেখান")
                    Switch(checked = featured, onCheckedChange = { featured = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val cat = selectedCat ?: return@Button
                if (name.isNotBlank()) {
                    onSave(
                        name, cat, subcategory, unit,
                        buyPrice.toDoubleOrNull() ?: 0.0,
                        sellPrice.toDoubleOrNull() ?: 0.0,
                        stock.toDoubleOrNull() ?: 1000.0,
                        lowThreshold.toDoubleOrNull() ?: 20.0,
                        editablePrice,
                        imageUrl.takeIf { it.isNotBlank() },
                        localImagePath,
                        featured
                    )
                }
            }) { Text("সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
