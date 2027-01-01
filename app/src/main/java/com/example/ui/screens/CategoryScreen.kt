package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Product
import com.example.ui.ShopSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProductDetailDialog
import com.example.ui.components.ProductLightboxDialog
import com.example.ui.components.ProductVisualImage
import com.example.ui.theme.CoralDue
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.TextOnGold
import com.example.ui.theme.TextOnNeon
import com.example.ui.theme.TextSecondary
import androidx.core.content.edit
import com.example.util.Formatters

private const val PREFS_UI = "galachipa_ui_prefs"
private const val KEY_CATALOG_VIEW_MODE = "catalog_view_mode"

@Composable
fun CategoryScreen(
    snapshot: ShopSnapshot,
    initialCategoryId: String?,
    onAddToCart: (Product, Double) -> Unit
) {
    val context = LocalContext.current
    val uiPrefs = remember(context) {
        context.getSharedPreferences(PREFS_UI, Context.MODE_PRIVATE)
    }
    var isGridView by remember {
        mutableStateOf(uiPrefs.getString(KEY_CATALOG_VIEW_MODE, "list") == "grid")
    }
    val setViewMode: (Boolean) -> Unit = { grid ->
        isGridView = grid
        uiPrefs.edit { putString(KEY_CATALOG_VIEW_MODE, if (grid) "grid" else "list") }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember(initialCategoryId) { mutableStateOf(initialCategoryId) }
    var selectedSubcategory by remember { mutableStateOf<String?>(null) }
    var lightboxIndex by remember { mutableStateOf<Int?>(null) }
    var detailProduct by remember { mutableStateOf<Product?>(null) }

    val activeCategory = snapshot.categories.firstOrNull { it.id == selectedCategoryId }
    val subcategories = remember(activeCategory, snapshot.products) {
        if (activeCategory == null) emptyList()
        else {
            val fromProducts = snapshot.products
                .filter { it.categoryId == activeCategory.id }
                .map { it.subcategory.trim() }
                .filter { it.isNotBlank() }
            (activeCategory.subcategories + fromProducts).distinct()
        }
    }
    if (selectedCategoryId != null && activeCategory == null) {
        selectedCategoryId = null
        selectedSubcategory = null
    } else if (selectedSubcategory != null && selectedSubcategory !in subcategories) {
        selectedSubcategory = null
    }

    val filteredProducts = remember(snapshot.products, selectedCategoryId, selectedSubcategory, searchQuery) {
        snapshot.products.filter { prod ->
            val matchCat = selectedCategoryId == null || prod.categoryId == selectedCategoryId
            val matchSub = selectedSubcategory == null || prod.subcategory == selectedSubcategory
            val q = searchQuery.trim()
            val matchQ = q.isEmpty() ||
                prod.name.contains(q, ignoreCase = true) ||
                prod.subcategory.contains(q, ignoreCase = true) ||
                prod.categoryName.contains(q, ignoreCase = true)
            matchCat && matchSub && matchQ
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search & Filter Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "ক্যাটালগ ও পণ্য তালিকা (${filteredProducts.size})",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = GoldLight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                // Grid / List View Switcher (persisted offline)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NavyCard,
                    border = BorderStroke(1.dp, NavyBorder)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(2.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isGridView) GoldPrimary else NavyCard)
                                .clickable { setViewMode(true) }
                                .testTag("catalog_view_grid_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = "গ্রিড ভিউ",
                                tint = if (isGridView) TextOnGold else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (!isGridView) GoldPrimary else NavyCard)
                                .clickable { setViewMode(false) }
                                .testTag("catalog_view_list_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ViewList,
                                contentDescription = "লিস্ট ভিউ",
                                tint = if (!isGridView) TextOnGold else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("পণ্যের নাম বা সাব-ক্যাটাগরি খুঁজুন...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "সার্চ", tint = NeonCyan) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "ক্লিয়ার")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = NavyBorder,
                    focusedContainerColor = NavyCard,
                    unfocusedContainerColor = NavyCard
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("category_search_input")
            )

            // Main Category chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null; selectedSubcategory = null },
                        label = { Text("সব (${snapshot.products.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("cat_chip_all")
                    )
                }
                items(snapshot.categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id; selectedSubcategory = null },
                        label = { Text(cat.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("cat_chip_${cat.id}")
                    )
                }
            }

            // Subcategory chips
            if (subcategories.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSubcategory == null,
                            onClick = { selectedSubcategory = null },
                            label = { Text("সব সাব") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldPrimary,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                            )
                        )
                    }
                    items(subcategories) { sub ->
                        FilterChip(
                            selected = selectedSubcategory == sub,
                            onClick = { selectedSubcategory = if (selectedSubcategory == sub) null else sub },
                            label = { Text(sub) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldPrimary,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                            )
                        )
                    }
                }
            }
        }

        if (filteredProducts.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyStateCard(
                    title = "কোনো পণ্য পাওয়া যায়নি",
                    message = "অন্য নাম লিখে সার্চ করুন অথবা ফিল্টার পরিবর্তন করুন।",
                    icon = Icons.Rounded.Inventory2
                )
            }
        } else if (isGridView) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val columns = when {
                    maxWidth >= 900.dp -> 4
                    maxWidth >= 600.dp -> 3
                    else -> 2
                }
                val chunked = remember(filteredProducts, columns) { filteredProducts.chunked(columns) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(chunked, key = { _, row -> row.joinToString("_") { it.id } }) { rowIdx, rowProducts ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowProducts.forEachIndexed { colIdx, product ->
                                val globalIdx = rowIdx * columns + colIdx
                                val existingQty = snapshot.cartItems
                                    .filter { !it.manual && it.productId == product.id }
                                    .sumOf { it.qty }
                                GridProductCard(
                                    product = product,
                                    cartQty = existingQty,
                                    modifier = Modifier.weight(1f),
                                    onCardClick = { detailProduct = product },
                                    onImageClick = { lightboxIndex = globalIdx },
                                    onAddToCart = { onAddToCart(product, 1.0) }
                                )
                            }
                            repeat(columns - rowProducts.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    item { Spacer(Modifier.height(if (snapshot.cartItemCount > 0) 86.dp else 16.dp)) }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(filteredProducts, key = { _, p -> p.id }) { index, product ->
                    val existingQty = snapshot.cartItems
                        .filter { !it.manual && it.productId == product.id }
                        .sumOf { it.qty }
                    LargeProductCard(
                        product = product,
                        cartQty = existingQty,
                        onCardClick = { detailProduct = product },
                        onImageClick = { lightboxIndex = index },
                        onAddToCart = { onAddToCart(product, 1.0) }
                    )
                }
                item { Spacer(Modifier.height(if (snapshot.cartItemCount > 0) 86.dp else 16.dp)) }
            }
        }
    }

    detailProduct?.let { prod ->
        val existingQty = snapshot.cartItems
            .filter { !it.manual && it.productId == prod.id }
            .sumOf { it.qty }
        ProductDetailDialog(
            product = prod,
            existingCartQty = existingQty,
            onDismiss = { detailProduct = null },
            onOpenZoom = {
                val idx = filteredProducts.indexOfFirst { it.id == prod.id }.coerceAtLeast(0)
                detailProduct = null
                lightboxIndex = idx
            },
            onAddToCart = onAddToCart
        )
    }

    lightboxIndex?.let { startIdx ->
        ProductLightboxDialog(
            products = filteredProducts,
            initialIndex = startIdx,
            onDismiss = { lightboxIndex = null },
            onAddToMemo = { onAddToCart(it, 1.0) }
        )
    }
}

@Composable
private fun LargeProductCard(
    product: Product,
    cartQty: Double,
    onCardClick: () -> Unit,
    onImageClick: () -> Unit,
    onAddToCart: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = NavyCard,
        border = BorderStroke(
            1.dp,
            when {
                cartQty > 0 -> GoldPrimary.copy(alpha = 0.72f)
                product.lowStock -> CoralDue.copy(alpha = 0.6f)
                else -> NavyBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
            .testTag("product_card_${product.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onImageClick)
                    .testTag("product_image_${product.id}")
            ) {
                ProductVisualImage(product = product, modifier = Modifier.fillMaxSize())
                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.ZoomIn,
                        contentDescription = "জুম ভিউ",
                        tint = NeonCyan,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(16.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${product.categoryName} • ${product.subcategory}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (product.sellingPrice > 0) {
                            "${Formatters.taka(product.sellingPrice)} / ${product.unit}"
                        } else {
                            "দাম এডিটযোগ্য"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold
                        ),
                        color = GoldLight
                    )
                    if (product.lowStock) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Warning, contentDescription = "লো-স্টক", tint = CoralDue, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("লো-স্টক", style = MaterialTheme.typography.labelSmall, color = CoralDue)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "স্টক: ${Formatters.qty(product.stock)} ${product.unit}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (product.lowStock) CoralDue else NeonCyan
                    )
                    Surface(
                        color = if (cartQty > 0) GoldPrimary else NeonCyan,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clickable(onClick = onAddToCart)
                            .testTag("cat_add_cart_${product.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AddShoppingCart,
                                contentDescription = "কার্টে নিন",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (cartQty > 0) "কার্টে (${Formatters.qty(cartQty)})" else "কার্টে",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridProductCard(
    product: Product,
    cartQty: Double,
    modifier: Modifier = Modifier,
    onCardClick: () -> Unit,
    onImageClick: () -> Unit,
    onAddToCart: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NavyCard,
        border = BorderStroke(
            1.dp,
            when {
                cartQty > 0 -> GoldPrimary.copy(alpha = 0.72f)
                product.lowStock -> CoralDue.copy(alpha = 0.6f)
                else -> NavyBorder
            }
        ),
        modifier = modifier
            .clickable(onClick = onCardClick)
            .testTag("grid_product_card_${product.id}")
    ) {
        Column {
            // Sharp product image with stock badge + zoom hint
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .clickable(onClick = onImageClick)
                    .testTag("grid_product_image_${product.id}")
            ) {
                ProductVisualImage(product = product, modifier = Modifier.fillMaxSize())
                Surface(
                    color = if (product.lowStock) CoralDue.copy(alpha = 0.9f) else NavyBackground.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.8.dp, if (product.lowStock) CoralDue else NeonCyan.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "${Formatters.qty(product.stock)} ${product.unit}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (product.lowStock) MaterialTheme.colorScheme.onError else NeonCyan,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    color = NavyBackground.copy(alpha = 0.76f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.ZoomIn,
                        contentDescription = "জুম ভিউ",
                        tint = NeonCyan,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(15.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = product.subcategory.ifBlank { product.categoryName },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (product.sellingPrice > 0) {
                        "${Formatters.taka(product.sellingPrice)} / ${product.unit}"
                    } else {
                        "দাম এডিটযোগ্য"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold
                    ),
                    color = GoldLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Surface(
                    color = if (cartQty > 0) GoldPrimary else NeonCyan,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onAddToCart)
                        .testTag("grid_add_cart_${product.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.AddShoppingCart,
                            contentDescription = "কার্টে নিন",
                            tint = if (cartQty > 0) TextOnGold else TextOnNeon,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (cartQty > 0) "কার্টে (${Formatters.qty(cartQty)})" else "কার্টে",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (cartQty > 0) TextOnGold else TextOnNeon,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
