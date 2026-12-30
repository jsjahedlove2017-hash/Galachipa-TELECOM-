package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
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
import java.io.File

/**
 * Full single-product details modal with image gallery slider, zoom trigger,
 * warranty/notes, stock badge, and quick 1 / 5 / 20 / 50+ quantity selector.
 * Adds directly to the persistent draft cart without redirecting away from browsing.
 */
@Composable
fun ProductDetailDialog(
    product: Product,
    existingCartQty: Double = 0.0,
    onDismiss: () -> Unit,
    onOpenZoom: () -> Unit,
    onAddToCart: (Product, Double) -> Unit
) {
    var qtyText by remember(product.id) { mutableStateOf("1") }
    val parsedQty = (qtyText.toDoubleOrNull() ?: 1.0).coerceAtLeast(1.0)
    val linePreview = parsedQty * product.sellingPrice

    val fallbackRes = Formatters.categoryDrawableRes(product.imageKey)
    val galleryModels: List<Any> = remember(product.id, product.localImagePath, product.imageUrl, fallbackRes) {
        val list = mutableListOf<Any>()
        product.localImagePath?.let { File(it) }?.takeIf { it.exists() }?.let { list += it }
        product.imageUrl?.takeIf { it.isNotBlank() }?.let { list += it }
        if (list.isEmpty() || !list.contains(fallbackRes)) {
            list += fallbackRes
        }
        list
    }
    val pagerState = rememberPagerState(pageCount = { galleryModels.size })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = NavyCard,
            border = BorderStroke(1.dp, NavyBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .heightIn(max = 760.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "পণ্যের বিস্তারিত",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = GoldLight
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("product_detail_close")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন", tint = TextSecondary)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Image gallery slider with tap-to-zoom lightbox
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(NavyElevated)
                            .clickable(onClick = onOpenZoom)
                            .testTag("product_detail_image_zoom")
                    ) {
                        val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null
                        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                            AsyncImage(
                                model = galleryModels[page],
                                contentDescription = product.name,
                                placeholder = previewPainter,
                                error = painterResource(fallbackRes),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.ZoomIn, contentDescription = "জুম ভিউ", tint = NeonCyan, modifier = Modifier.size(16.dp))
                                Text("জুম / লাইটবক্স", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                            }
                        }
                        if (galleryModels.size > 1) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                repeat(galleryModels.size) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .size(if (pagerState.currentPage == idx) 10.dp else 7.dp)
                                            .clip(CircleShape)
                                            .background(if (pagerState.currentPage == idx) GoldPrimary else TextSecondary.copy(alpha = 0.5f))
                                    )
                                }
                            }
                        }
                    }

                    // Category & Subcategory badges
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = NeonCyan.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = product.categoryName,
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (product.subcategory.isNotBlank()) {
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = product.subcategory,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GoldLight,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Name & Price
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (product.sellingPrice > 0) {
                                    "${Formatters.taka(product.sellingPrice)} / ${product.unit}"
                                } else {
                                    "দাম এডিটযোগ্য (${product.unit})"
                                },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = SpaceGrotesk,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldLight
                            )
                            if (existingCartQty > 0) {
                                Text(
                                    text = "ইতিমধ্যে কার্টে আছে: ${Formatters.qty(existingCartQty)} ${product.unit}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldPaid
                                )
                            }
                        }
                        Surface(
                            color = if (product.lowStock) CoralDue.copy(alpha = 0.16f) else EmeraldPaid.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, if (product.lowStock) CoralDue else EmeraldPaid),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (product.lowStock) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
                                    contentDescription = "স্টক",
                                    tint = if (product.lowStock) CoralDue else EmeraldPaid,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "স্টক: ${Formatters.qty(product.stock)} ${product.unit}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (product.lowStock) CoralDue else EmeraldPaid
                                )
                            }
                        }
                    }

                    // Warranty / Notes block
                    Surface(
                        color = NavyElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = "ওয়ারেন্টি", tint = NeonCyan, modifier = Modifier.size(20.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "বিবরণ ও ওয়ারেন্টি",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = GoldLight
                                )
                                Text(
                                    text = product.notes?.takeIf { it.isNotBlank() }
                                        ?: "অরিজিনাল কোয়ালিটি পণ্য • একক: ${product.unit} • গলাচিপা টেলিকম অ্যান্ড মার্টের নিজস্ব স্টক থেকে সরাসরি সরবরাহ।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = NavyBorder)

                    // Quick Quantity Presets (1, 5, 20, 50+)
                    Text(
                        text = "পরিমাণ নির্বাচন করুন (${product.unit})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = NeonCyan
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 5, 20, 50).forEach { preset ->
                            FilterChip(
                                selected = parsedQty.toInt() == preset && qtyText == preset.toString(),
                                onClick = { qtyText = preset.toString() },
                                label = { Text("$preset", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldPrimary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("detail_qty_preset_$preset")
                            )
                        }
                    }

                    // Custom Quantity Stepper
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = NavyElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NavyBorder),
                            modifier = Modifier
                                .size(48.dp)
                                .clickable {
                                    val next = (parsedQty - 1.0).coerceAtLeast(1.0)
                                    qtyText = Formatters.qty(next)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Remove, contentDescription = "কমান", tint = CoralDue)
                            }
                        }
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it },
                            label = { Text("কাস্টম পরিমাণ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_qty_input")
                        )
                        Surface(
                            color = NavyElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NavyBorder),
                            modifier = Modifier
                                .size(48.dp)
                                .clickable {
                                    val next = parsedQty + 1.0
                                    qtyText = Formatters.qty(next)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Add, contentDescription = "বাড়ান", tint = EmeraldPaid)
                            }
                        }
                    }

                    if (product.sellingPrice > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("আনুমানিক মূল্য", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Text(
                                Formatters.taka(linePreview),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                color = GoldLight
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                // Bottom CTA
                Surface(
                    color = NavyElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            onAddToCart(product, parsedQty)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                            .height(52.dp)
                            .testTag("detail_add_to_cart_button")
                    ) {
                        Icon(Icons.Rounded.AddShoppingCart, contentDescription = "কার্টে যোগ করুন")
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "কার্ট / ড্রাফট মেমোতে যোগ (${Formatters.qty(parsedQty)} ${product.unit})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating persistent Cart / Draft Memo summary bar shown above the bottom navigation
 * whenever items are added while browsing Home or Category (zero forced redirect!).
 */
@Composable
fun FloatingCartBar(
    itemCount: Int,
    totalAmount: Double,
    onOpenMemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (itemCount <= 0) return
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GoldPrimary,
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenMemo)
            .testTag("floating_cart_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.16f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = itemCount.toString(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSecondary
                        )
                    }
                }
                Column {
                    Text(
                        text = "$itemCount টি পণ্য কার্টে জমা আছে",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondary
                    )
                    Text(
                        text = "মোট: ${Formatters.taka(totalAmount)} • মেমোতে যেতে ট্যাপ করুন",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.85f)
                    )
                }
            }
            Text(
                text = "মেমো →",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSecondary
            )
        }
    }
}
