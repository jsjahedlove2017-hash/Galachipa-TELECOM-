package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Memo
import com.example.data.PrintSize
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextOnGold
import com.example.ui.theme.TextOnNeon
import com.example.util.BrandedMemoRenderer
import com.example.util.Formatters
import com.example.util.MemoRenderer

@Composable
fun MemoPreviewDialog(
    memo: Memo,
    defaultPrintSize: PrintSize,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var printSize by remember(defaultPrintSize) { mutableStateOf(defaultPrintSize) }
    val bitmap = remember(memo.id, printSize) {
        MemoRenderer.renderMemoBitmap(context, memo, printSize)
    }
    DisposableEffect(bitmap) {
        onDispose { if (!bitmap.isRecycled) bitmap.recycle() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = NavyCard,
            border = BorderStroke(1.dp, NavyBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .heightIn(max = 720.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "মেমো প্রিভিউ (${memo.memoNumber})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = GoldLight
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("memo_preview_close")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন")
                    }
                }

                // Print size switcher (58mm default / 80mm / A4)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PrintSize.entries.forEach { size ->
                        FilterChip(
                            selected = printSize == size,
                            onClick = { printSize = size },
                            label = { Text(size.key) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("print_size_${size.key}")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "মেমো প্রিভিউ ${memo.memoNumber}",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Primary 1-Click High-Resolution Branded PNG Download
                Button(
                    onClick = {
                        BrandedMemoRenderer.saveHighResPngToDevice(context, memo).onSuccess { (fileName, _) ->
                            Toast.makeText(context, "হাই-রেজোলিউশন PNG সেভ হয়েছে: $fileName", Toast.LENGTH_LONG).show()
                        }.onFailure {
                            Toast.makeText(context, "PNG ডাউনলোড ব্যর্থ: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = TextOnGold),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("memo_download_png_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = "Download PNG", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Download PNG (${memo.parsedItems().size} রো)", fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            MemoRenderer.printMemo(context, memo, printSize)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = TextOnNeon),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("memo_print_button")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = "প্রিন্ট", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("প্রিন্ট", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            MemoRenderer.exportPng(context, memo, printSize).onSuccess { uri ->
                                Formatters.shareToWhatsApp(
                                    context,
                                    MemoRenderer.memoSummaryText(memo),
                                    streamUri = uri,
                                    mimeType = "image/png"
                                )
                            }.onFailure {
                                Toast.makeText(context, "PNG তৈরি ব্যর্থ: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("memo_whatsapp_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "WhatsApp শেয়ার", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            MemoRenderer.exportJpg(context, memo, printSize).onSuccess { uri ->
                                Formatters.shareToWhatsApp(context, "মেমো ${memo.memoNumber} (JPG)", uri, "image/jpeg")
                            }.onFailure {
                                Toast.makeText(context, "JPG তৈরি ব্যর্থ: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("memo_export_jpg_button")
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = "JPG ডাউনলোড", tint = GoldLight, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("JPG", color = GoldLight)
                    }
                    OutlinedButton(
                        onClick = {
                            MemoRenderer.exportPng(context, memo, printSize).onSuccess { uri ->
                                Formatters.shareToWhatsApp(context, "মেমো ${memo.memoNumber} (PNG)", uri, "image/png")
                            }.onFailure {
                                Toast.makeText(context, "PNG তৈরি ব্যর্থ: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("memo_export_png_button")
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = "PNG ডাউনলোড", tint = GoldLight, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PNG", color = GoldLight)
                    }
                    OutlinedButton(
                        onClick = {
                            MemoRenderer.exportPdf(context, memo, printSize).onSuccess { uri ->
                                Formatters.shareToWhatsApp(context, "মেমো ${memo.memoNumber} (PDF)", uri, "application/pdf")
                            }.onFailure {
                                Toast.makeText(context, "PDF তৈরি ব্যর্থ: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("memo_export_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "PDF ডাউনলোড", tint = GoldLight, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", color = GoldLight)
                    }
                }
            }
        }
    }
}
