package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Category
import com.example.data.ProductUnit
import com.example.ui.theme.CoralDue
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.TextOnGold
import com.example.ui.theme.TextOnNeon
import com.example.ui.theme.TextSecondary
import com.example.util.BulkDiscountRules
import com.example.util.BulkProductRow
import com.example.util.BulkSheetParser
import com.example.util.Formatters
import com.example.util.SampleImportTemplateGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkImportDialog(
    categories: List<Category>,
    isCloudSignedIn: Boolean,
    onDismiss: () -> Unit,
    onConfirmImport: (rows: List<BulkProductRow>, autoCalcMissingPurchase: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var previewRows by remember { mutableStateOf<List<BulkProductRow>>(emptyList()) }
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var isParsing by remember { mutableStateOf(false) }
    var isSavingTemplate by remember { mutableStateOf(false) }
    var parseError by remember { mutableStateOf<String?>(null) }
    var autoCalcPurchase by remember { mutableStateOf(true) }
    var showRules by remember { mutableStateOf(true) }
    var editingRow by remember { mutableStateOf<BulkProductRow?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri: Uri? ->
        if (destUri != null) {
            scope.launch {
                isSavingTemplate = true
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = SampleImportTemplateGenerator.generateSamplePdfBytes(context)
                        context.contentResolver.openOutputStream(destUri)?.use { it.write(bytes) }
                            ?: error("ফাইল সংরক্ষণ করা যায়নি")
                    }
                }
                isSavingTemplate = false
                res.onSuccess {
                    Toast.makeText(
                        context,
                        "${SampleImportTemplateGenerator.SAMPLE_PDF_FILE_NAME} ডাউনলোড হয়েছে",
                        Toast.LENGTH_LONG
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(context, "PDF ডাউনলোড ব্যর্থ: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { destUri: Uri? ->
        if (destUri != null) {
            scope.launch {
                isSavingTemplate = true
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = SampleImportTemplateGenerator.generateSampleCsvBytes()
                        context.contentResolver.openOutputStream(destUri)?.use { it.write(bytes) }
                            ?: error("ফাইল সংরক্ষণ করা যায়নি")
                    }
                }
                isSavingTemplate = false
                res.onSuccess {
                    Toast.makeText(
                        context,
                        "${SampleImportTemplateGenerator.SAMPLE_CSV_FILE_NAME} ডাউনলোড হয়েছে",
                        Toast.LENGTH_LONG
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(context, "CSV ডাউনলোড ব্যর্থ: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isParsing = true
                parseError = null
                val displayName = resolveDisplayName(context, uri)
                val mimeType = context.contentResolver.getType(uri)
                val res = withContext(Dispatchers.IO) {
                    BulkSheetParser.parseFromUri(context, uri, displayName, mimeType)
                }
                isParsing = false
                res.onSuccess { rows ->
                    selectedFileName = displayName
                    if (rows.isEmpty()) {
                        previewRows = emptyList()
                        parseError = "ফাইলে কোনো বৈধ পণ্যের রো পাওয়া যায়নি। স্যাম্পল টেমপ্লেট অনুসরণ করে আবার চেষ্টা করুন।"
                    } else {
                        previewRows = rows
                        showRules = false
                        Toast.makeText(context, "${rows.size} টি পণ্য প্রিভিউতে লোড হয়েছে", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure { err ->
                    selectedFileName = displayName
                    previewRows = emptyList()
                    parseError = "ফাইল পড়া যায়নি: ${err.localizedMessage ?: "অজানা ত্রুটি"}"
                }
            }
        }
    }

    val autoCalcCount = remember(previewRows, autoCalcPurchase) {
        if (!autoCalcPurchase) 0
        else previewRows.count { (it.purchasePriceMissing || it.purchasePrice <= 0.0) && it.sellingPrice > 0.0 }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 600.dp)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(20.dp),
            color = NavyCard,
            border = BorderStroke(1.dp, NavyBorder)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.UploadFile,
                        contentDescription = "বাল্ক ইমপোর্ট",
                        tint = GoldLight,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "বাল্ক পণ্য ইমপোর্ট",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = GoldLight
                        )
                        Text(
                            "Excel (.xlsx), CSV ও PDF থেকে এক ক্লিকে ইনভেন্টরি আপলোড",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("bulk_import_close_btn")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন", tint = TextSecondary)
                    }
                }
                HorizontalDivider(color = NavyBorder)

                // Scrollable Body
                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Sample Template Download Buttons
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = NavyElevated,
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.Download, contentDescription = "ডাউনলোড", tint = GoldLight, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "স্যাম্পল টেমপ্লেট ডাউনলোড",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = GoldLight
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                val res = withContext(Dispatchers.IO) {
                                                    SampleImportTemplateGenerator.writeTempSharePdf(context)
                                                }
                                                res.onSuccess { uri ->
                                                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                                        setDataAndType(uri, "application/pdf")
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    runCatching { context.startActivity(viewIntent) }
                                                        .onFailure {
                                                            Formatters.shareToWhatsApp(
                                                                context,
                                                                SampleImportTemplateGenerator.SAMPLE_PDF_FILE_NAME,
                                                                uri,
                                                                "application/pdf"
                                                            )
                                                        }
                                                }.onFailure {
                                                    Toast.makeText(context, "PDF খোলা যায়নি: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("bulk_preview_sample_pdf_btn")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "স্যাম্পল PDF দেখুন",
                                            tint = NeonCyan,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            savePdfLauncher.launch(SampleImportTemplateGenerator.SAMPLE_PDF_FILE_NAME)
                                        },
                                        enabled = !isSavingTemplate,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = GoldPrimary,
                                            contentColor = TextOnGold
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1.25f)
                                            .testTag("bulk_download_sample_pdf_btn")
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "স্যাম্পল PDF", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "স্যাম্পল PDF ডাউনলোড",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            saveCsvLauncher.launch(SampleImportTemplateGenerator.SAMPLE_CSV_FILE_NAME)
                                        },
                                        enabled = !isSavingTemplate,
                                        border = BorderStroke(1.dp, NeonCyan),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(0.75f)
                                            .testTag("bulk_download_sample_csv_btn")
                                    ) {
                                        Icon(Icons.Rounded.Description, contentDescription = "স্যাম্পল CSV", tint = NeonCyan, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("স্যাম্পল CSV", color = NeonCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                // Collapsible Rules Box
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = NavyBackground.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showRules = !showRules }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.Info, contentDescription = "রুলস", tint = NeonCyan, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    "কলামের নিয়মাবলী (৮টি কলাম)",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = NeonCyan
                                                )
                                            }
                                            Icon(
                                                if (showRules) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                contentDescription = if (showRules) "লুকান" else "দেখুন",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        AnimatedVisibility(visible = showRules) {
                                            Column(
                                                modifier = Modifier.padding(top = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    "১. পণ্যের নাম   ২. ক্যাটাগরি   ৩. সাব-ক্যাটাগরি   ৪. একক (পিস/ডজন/গজ)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                                Text(
                                                    "৫. ক্রয়মূল্য (৳)   ৬. বিক্রয়মূল্য (৳)   ৭. স্টক (ডিফল্ট 1000)   ৮. ডিসকাউন্ট %",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                                Text(
                                                    "• ক্রয়মূল্য খালি থাকলে ক্যাটাগরি ডিসকাউন্ট অনুযায়ী অটো-হিসাব করা যাবে।",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = GoldLight
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Upload Dropzone (.xlsx, .csv, .pdf)
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = NavyElevated,
                            border = BorderStroke(
                                1.2.dp,
                                if (previewRows.isNotEmpty()) EmeraldPaid.copy(alpha = 0.7f) else NeonCyan.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isParsing) {
                                    openFileLauncher.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "text/csv",
                                            "text/comma-separated-values",
                                            "text/tab-separated-values",
                                            "text/plain",
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "application/vnd.ms-excel",
                                            "application/octet-stream"
                                        )
                                    )
                                }
                                .testTag("bulk_upload_file_zone")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isParsing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = NeonCyan,
                                        strokeWidth = 2.5.dp
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.UploadFile,
                                        contentDescription = "ফাইল আপলোড",
                                        tint = if (previewRows.isNotEmpty()) EmeraldPaid else NeonCyan,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        when {
                                            isParsing -> "ফাইল থেকে পণ্যের টেবিল পড়া হচ্ছে..."
                                            selectedFileName != null && previewRows.isNotEmpty() -> "${previewRows.size} টি পণ্য লোড হয়েছে"
                                            else -> "ফাইল নির্বাচন করুন (.xlsx, .csv, .pdf)"
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (previewRows.isNotEmpty()) EmeraldPaid else NeonCyan
                                    )
                                    Text(
                                        selectedFileName ?: "Excel, CSV অথবা PDF টেবিল আপলোড করুন",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (previewRows.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            previewRows = emptyList()
                                            selectedFileName = null
                                            parseError = null
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "ফাইল মুছুন", tint = TextSecondary)
                                    }
                                }
                            }
                        }

                        if (!parseError.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                parseError.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralDue
                            )
                        }
                    }

                    // 3. Auto-calc Purchase Price Option
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NavyElevated,
                            border = BorderStroke(1.dp, NavyBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = "অটো-হিসাব", tint = GoldLight, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "ক্রয়মূল্য না থাকলে অটো-ক্যালকুলেট",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        "মোবাইল ১৪% • ইলেকট্রিক্যাল ১৭% • তার ১০%" +
                                            if (autoCalcCount > 0) "  ($autoCalcCount টি রো)" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldLight
                                    )
                                }
                                Switch(
                                    checked = autoCalcPurchase,
                                    onCheckedChange = { autoCalcPurchase = it },
                                    modifier = Modifier.testTag("bulk_auto_calc_switch")
                                )
                            }
                        }
                    }

                    // Sync Info Banner
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CloudDone,
                                contentDescription = "সিঙ্ক",
                                tint = if (isCloudSignedIn) EmeraldPaid else GoldLight,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (isCloudSignedIn) {
                                    "লোকালে সেভ হয়ে Firebase ক্লাউডে অটো-সিঙ্ক হবে"
                                } else {
                                    "লোকালে সেভ হবে; ইন্টারনেট/লগইন এলে Firebase-এ অটো-সিঙ্ক হবে"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    // 4. Preview Rows Header
                    if (previewRows.isNotEmpty()) {
                        item {
                            Text(
                                "প্রিভিউ ও এডিট (${previewRows.size} টি পণ্য)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoldLight,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        itemsIndexed(previewRows, key = { _, row -> row.id }) { idx, row ->
                            val isAuto = autoCalcPurchase &&
                                (row.purchasePriceMissing || row.purchasePrice <= 0.0) &&
                                row.sellingPrice > 0.0
                            val effDiscount = row.discountPercent
                                ?: BulkDiscountRules.defaultDiscountPercent(row.categoryName, row.subcategory, categories)
                            val effBuy = if (isAuto) {
                                BulkDiscountRules.calculatePurchasePrice(row.sellingPrice, effDiscount)
                            } else {
                                row.purchasePrice
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = NavyElevated,
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        row.sellingPrice <= 0.0 -> CoralDue.copy(alpha = 0.6f)
                                        isAuto -> NeonCyan.copy(alpha = 0.5f)
                                        else -> NavyBorder
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            "${idx + 1}. ${row.name}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                "${row.categoryName} • ${row.subcategory}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                            if (isAuto) {
                                                Surface(
                                                    color = NeonCyan.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        "অটো ${Formatters.qty(effDiscount)}%",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = SpaceGrotesk),
                                                        color = NeonCyan,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            if (row.sellingPrice <= 0.0) {
                                                Surface(
                                                    color = CoralDue.copy(alpha = 0.18f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        "বিক্রয়মূল্য নেই",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = CoralDue,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            "ক্রয়: ${Formatters.taka(effBuy)} | বিক্রয়: ${Formatters.taka(row.sellingPrice)} | স্টক: ${Formatters.qty(row.stock)} ${row.unit}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = SpaceGrotesk),
                                            color = GoldLight
                                        )
                                    }
                                    IconButton(onClick = { editingRow = row }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "রো এডিট", tint = NeonCyan, modifier = Modifier.size(19.dp))
                                    }
                                    IconButton(onClick = {
                                        previewRows = previewRows.filterNot { it.id == row.id }
                                    }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "রো বাদ দিন", tint = CoralDue, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer Buttons
                HorizontalDivider(color = NavyBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(0.6f)
                    ) {
                        Text("বাতিল", color = TextSecondary)
                    }
                    Button(
                        onClick = {
                            onConfirmImport(previewRows, autoCalcPurchase)
                            onDismiss()
                        },
                        enabled = previewRows.isNotEmpty() && !isParsing,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = TextOnNeon),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("bulk_import_confirm_btn")
                    ) {
                        Text(
                            if (previewRows.isEmpty()) "সব যুক্ত করুন" else "সব যুক্ত করুন (${previewRows.size})",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    editingRow?.let { target ->
        BulkRowEditDialog(
            row = target,
            categories = categories,
            onDismiss = { editingRow = null },
            onSave = { updated ->
                previewRows = previewRows.map { if (it.id == updated.id) updated else it }
                editingRow = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BulkRowEditDialog(
    row: BulkProductRow,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (BulkProductRow) -> Unit
) {
    var name by remember { mutableStateOf(row.name) }
    var categoryName by remember { mutableStateOf(row.categoryName) }
    var catExpanded by remember { mutableStateOf(false) }
    var subcategory by remember { mutableStateOf(row.subcategory) }
    var unit by remember { mutableStateOf(row.unit) }
    var buyText by remember { mutableStateOf(if (row.purchasePrice > 0.0 && !row.purchasePriceMissing) Formatters.qty(row.purchasePrice) else "") }
    var sellText by remember { mutableStateOf(if (row.sellingPrice > 0.0) Formatters.qty(row.sellingPrice) else "") }
    var stockText by remember { mutableStateOf(Formatters.qty(row.stock)) }
    var discountText by remember {
        mutableStateOf(
            row.discountPercent?.let { Formatters.qty(it) }
                ?: Formatters.qty(BulkDiscountRules.defaultDiscountPercent(row.categoryName, row.subcategory, categories))
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text("প্রিভিউ রো এডিট করুন", color = GoldLight) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("পণ্যের নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = catExpanded,
                    onExpandedChange = { catExpanded = it },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = categoryName,
                        onValueChange = { categoryName = it },
                        label = { Text("ক্যাটাগরি") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        singleLine = true,
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = catExpanded,
                        onDismissRequest = { catExpanded = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    categoryName = cat.name
                                    catExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = subcategory,
                    onValueChange = { subcategory = it },
                    label = { Text("সাব-ক্যাটাগরি") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("একক", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProductUnit.allLabels.forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = buyText,
                        onValueChange = { buyText = it },
                        label = { Text("ক্রয় (৳)") },
                        placeholder = { Text("অটো") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sellText,
                        onValueChange = { sellText = it },
                        label = { Text("বিক্রয় (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it },
                        label = { Text("স্টক") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it },
                        label = { Text("ডিসকাউন্ট %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isBlank()) return@Button
                    val parsedBuy = BulkDiscountRules.parseNumber(buyText)
                    val parsedSell = BulkDiscountRules.parseNumber(sellText) ?: 0.0
                    val parsedStock = BulkDiscountRules.parseNumber(stockText) ?: 1000.0
                    val parsedDisc = BulkDiscountRules.parseNumber(discountText)?.coerceIn(0.0, 99.0)
                    onSave(
                        row.copy(
                            name = cleanName,
                            categoryName = categoryName.trim().ifBlank { "মোবাইল এক্সেসরিজ" },
                            subcategory = subcategory.trim().ifBlank { "সাধারণ" },
                            unit = unit,
                            purchasePrice = (parsedBuy ?: 0.0).coerceAtLeast(0.0),
                            sellingPrice = parsedSell.coerceAtLeast(0.0),
                            stock = parsedStock.coerceAtLeast(0.0),
                            discountPercent = parsedDisc,
                            purchasePriceMissing = parsedBuy == null || parsedBuy <= 0.0
                        )
                    )
                }
            ) { Text("আপডেট") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

private fun resolveDisplayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = c.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "import_file" }
}
