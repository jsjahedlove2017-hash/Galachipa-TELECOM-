package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Category
import com.example.data.Product
import com.example.ui.ShopSnapshot
import com.example.ui.components.ProductDetailDialog
import com.example.ui.components.ProductLightboxDialog
import com.example.ui.components.ProductVisualImage
import com.example.ui.components.ShopBrandHeader
import com.example.ui.theme.CoralDue
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters

@Composable
fun HomeScreen(
    snapshot: ShopSnapshot,
    adminUnlocked: Boolean,
    onNotificationClick: () -> Unit,
    onSearchTap: () -> Unit,
    onCategoryTap: (Category) -> Unit,
    onOpenMemo: () -> Unit,
    onAddToCart: (Product, Double) -> Unit,
    onOpenAdminDue: () -> Unit
) {
    val featured = snapshot.products.filter { it.featured }.ifEmpty { snapshot.products.take(8) }
    val badgeCount = if (adminUnlocked) snapshot.notificationBadgeCount
    else (snapshot.pendingSyncCount + snapshot.pendingLocalChanges)
    var detailProduct by remember { mutableStateOf<Product?>(null) }
    var lightboxIndex by remember { mutableStateOf<Int?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ShopBrandHeader(
                badgeCount = badgeCount,
                pendingSyncCount = snapshot.pendingSyncCount + snapshot.pendingLocalChanges,
                onNotificationClick = onNotificationClick
            )
        }

        // Quick Search Bar
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NavyCard,
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clickable(onClick = onSearchTap)
                    .testTag("home_search_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "পণ্য খুঁজুন", tint = NeonCyan)
                    Text(
                        text = "চার্জার, বাল্ব, ফ্যান, তার বা পণ্য খুঁজুন...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Quick Memo Action CTA (Home remains a clean public storefront without live financial KPI cards)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = GoldPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMemo)
                    .testTag("home_quick_memo_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "দ্রুত মেমো ও বিল তৈরি করুন",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondary
                        )
                        Text(
                            text = "58mm / 80mm থার্মাল ও A4 ইনভয়েস প্রিন্ট",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.8f)
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                        contentDescription = "মেমো তৈরি",
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        // Categories Horizontal Strip
        item {
            Text(
                text = "প্রধান ক্যাটাগরি",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(snapshot.categories, key = { it.id }) { cat ->
                    val res = Formatters.categoryDrawableRes(cat.imageKey)
                    val previewPainter = if (LocalInspectionMode.current) painterResource(res) else null
                    val count = snapshot.products.count { it.categoryId == cat.id }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = NavyCard,
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier
                            .width(168.dp)
                            .clickable { onCategoryTap(cat) }
                            .testTag("home_category_${cat.id}")
                    ) {
                        Column {
                            AsyncImage(
                                model = res,
                                contentDescription = cat.name,
                                placeholder = previewPainter,
                                error = painterResource(res),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                            )
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = GoldLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$count টি পণ্য",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Featured Products
        item {
            Text(
                text = "জনপ্রিয় ও ফিচার্ড পণ্য",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(featured.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { prod ->
                    val existingQty = snapshot.cartItems
                        .filter { !it.manual && it.productId == prod.id }
                        .sumOf { it.qty }
                    FeaturedProductCard(
                        product = prod,
                        cartQty = existingQty,
                        modifier = Modifier.weight(1f),
                        onCardClick = { detailProduct = prod },
                        onAddClick = { onAddToCart(prod, 1.0) }
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item { Spacer(Modifier.height(if (snapshot.cartItemCount > 0) 86.dp else 16.dp)) }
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
                val idx = featured.indexOfFirst { it.id == prod.id }.coerceAtLeast(0)
                detailProduct = null
                lightboxIndex = idx
            },
            onAddToCart = onAddToCart
        )
    }

    lightboxIndex?.let { startIdx ->
        ProductLightboxDialog(
            products = featured,
            initialIndex = startIdx,
            onDismiss = { lightboxIndex = null },
            onAddToMemo = { onAddToCart(it, 1.0) }
        )
    }
}

@Composable
private fun FeaturedProductCard(
    product: Product,
    cartQty: Double,
    modifier: Modifier = Modifier,
    onCardClick: () -> Unit,
    onAddClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NavyCard,
        border = BorderStroke(1.dp, if (cartQty > 0) GoldPrimary.copy(alpha = 0.7f) else NavyBorder),
        modifier = modifier
            .clickable(onClick = onCardClick)
            .testTag("featured_card_${product.id}")
    ) {
        Column {
            ProductVisualImage(
                product = product,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            )
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${Formatters.qty(product.stock)} ${product.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (product.lowStock) CoralDue else TextSecondary
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (product.sellingPrice > 0) Formatters.taka(product.sellingPrice) else "এডিটযোগ্য",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold
                        ),
                        color = GoldLight
                    )
                    Surface(
                        color = if (cartQty > 0) GoldPrimary.copy(alpha = 0.22f) else NeonCyan.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clickable(onClick = onAddClick)
                            .testTag("featured_add_${product.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AddShoppingCart,
                                contentDescription = "কার্টে যোগ করুন",
                                tint = if (cartQty > 0) GoldLight else NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            if (cartQty > 0) {
                                Text(
                                    text = Formatters.qty(cartQty),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = SpaceGrotesk,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = GoldLight
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
