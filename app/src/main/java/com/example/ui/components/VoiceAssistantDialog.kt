package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.Category
import com.example.data.Customer
import com.example.data.PaymentChannel
import com.example.data.Product
import com.example.ui.ShopSnapshot
import com.example.ui.theme.CoralDue
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextOnGold
import com.example.ui.theme.TextOnNeon
import com.example.ui.theme.TextSecondary
import com.example.util.VoiceAction
import com.example.util.VoiceActionParser
import com.example.util.VoiceMemoItem

@Composable
fun VoiceAssistantDialog(
    snapshot: ShopSnapshot,
    adminUnlocked: Boolean,
    activeCustomer: Customer? = null,
    onDismiss: () -> Unit,
    onConfirmMemo: (customerName: String, customerPhone: String, matched: Customer?, items: List<VoiceMemoItem>) -> Unit = { _, _, _, _ -> },
    onConfirmAddDue: (customerName: String, matched: Customer?, amount: Double, note: String) -> Unit = { _, _, _, _ -> },
    onConfirmPayment: (customer: Customer, amount: Double, channel: PaymentChannel, note: String) -> Unit = { _, _, _, _ -> },
    onConfirmUpdateStock: (product: Product, newStock: Double) -> Unit = { _, _ -> },
    onConfirmAddProduct: (name: String, category: Category?, unit: String, buyPrice: Double, sellPrice: Double, stock: Double) -> Unit = { _, _, _, _, _, _ -> },
    onConfirmRouteDue: (route: String?) -> Unit = {}
) {
    val context = LocalContext.current
    val speechAvailable = remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }

    var isListening by remember { mutableStateOf(false) }
    var liveTranscript by remember { mutableStateOf("") }
    var commandText by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var parsedAction by remember { mutableStateOf<VoiceAction?>(null) }

    fun analyzeCommand(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            statusMessage = "প্রথমে কিছু বলুন বা কমান্ড লিখুন।"
            return
        }
        statusMessage = null
        parsedAction = VoiceActionParser.parse(
            rawTranscript = trimmed,
            products = snapshot.products,
            customers = snapshot.customers,
            categories = snapshot.categories,
            routeGroups = snapshot.allRouteGroups,
            activeCustomer = activeCustomer,
            adminUnlocked = adminUnlocked
        )
    }

    val recognizer = remember(context, speechAvailable) {
        if (!speechAvailable) null else runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
    }

    DisposableEffect(recognizer) {
        if (recognizer != null) {
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    statusMessage = "শুনছি... বাংলা বা ইংরেজিতে বলুন (bn-BD)"
                }

                override fun onBeginningOfSpeech() {
                    isListening = true
                }

                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    isListening = false
                }

                override fun onError(error: Int) {
                    isListening = false
                    statusMessage = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "স্পষ্ট শোনা যায়নি। আবার চেষ্টা করুন অথবা নিচে টাইপ করুন।"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কোনো কথা শোনা যায়নি। মাইক বাটনে ট্যাপ করে আবার বলুন।"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "মাইক্রোফোন অনুমতি দেওয়া হয়নি।"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "অফলাইন মোড: নিচের ঘরে কমান্ড লিখে 'বিশ্লেষণ' চাপুন।"
                        else -> "মাইক চালু করতে সমস্যা হয়েছে। নিচের ঘরে লিখে চেষ্টা করুন।"
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (best.isNotBlank()) {
                        liveTranscript = best
                        commandText = best
                        analyzeCommand(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (partial.isNotBlank()) {
                        liveTranscript = partial
                        commandText = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }
        onDispose {
            runCatching { recognizer?.destroy() }
        }
    }

    fun startSpeech() {
        val sr = recognizer ?: run {
            statusMessage = "এই ডিভাইসে ভয়েস রেকগনিশন নেই। নিচে লিখে 'বিশ্লেষণ' চাপুন।"
            return
        }
        liveTranscript = ""
        statusMessage = "মাইক প্রস্তুত হচ্ছে..."
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        runCatching {
            sr.startListening(intent)
        }.onFailure {
            isListening = false
            statusMessage = "মাইক চালু করা যায়নি। নিচে লিখে 'বিশ্লেষণ' চাপুন।"
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeech()
        } else {
            statusMessage = "মাইক্রোফোন অনুমতি পাওয়া যায়নি। আপনি নিচে টাইপ করেও কমান্ড দিতে পারবেন।"
        }
    }

    fun toggleListening() {
        if (isListening) {
            runCatching { recognizer?.stopListening() }
            isListening = false
            if (commandText.isNotBlank()) analyzeCommand(commandText)
            return
        }
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) startSpeech()
        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val pulse = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(animation = tween(650), repeatMode = RepeatMode.Reverse),
        label = "pulseScale"
    )

    val quickExamples = remember(adminUnlocked) {
        buildList {
            add("রহিমের নামে মেমো করো, 12W চার্জার ১০ পিস")
            add("৫০০ টাকা বকেয়া লেখো")
            add("২০০ টাকা জমা নিয়েছে")
            if (adminUnlocked) {
                add("Advance Charger স্টক ৫০০ বাড়াও")
                add("কলেজপাড়া রুটের বাকি দেখাও")
            }
        }
    }

    Dialog(
        onDismissRequest = {
            runCatching { recognizer?.cancel() }
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = NavySurface,
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(NeonCyan.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = "ভয়েস অ্যাসিস্ট্যান্ট", tint = NeonCyan)
                        }
                        Column {
                            Text(
                                text = "ভয়েস অ্যাসিস্ট্যান্ট",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = GoldLight
                            )
                            Text(
                                text = if (adminUnlocked) "বাংলা ভয়েস কমান্ড • অ্যাডমিন মোড" else "বাংলা ভয়েস কমান্ড • মেমো মোড",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            runCatching { recognizer?.cancel() }
                            onDismiss()
                        },
                        modifier = Modifier.testTag("voice_dialog_close_btn")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন", tint = TextSecondary)
                    }
                }

                // Pulsing Mic Area + Live Partial Transcript
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NavyCard,
                    border = BorderStroke(1.dp, if (isListening) CoralDue else NavyBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .scale(if (isListening) pulseScale else 1f)
                                .clip(CircleShape)
                                .background(if (isListening) CoralDue else NeonCyan)
                                .clickable { toggleListening() }
                                .testTag("voice_mic_record_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (isListening) "থামান" else "কথা বলুন",
                                tint = if (isListening) Color.White else TextOnNeon,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = if (isListening) "রেকর্ডিং চলছে... থামাতে ট্যাপ করুন" else "মাইকে ট্যাপ করে বাংলায় কমান্ড বলুন",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isListening) CoralDue else GoldLight
                        )
                        AnimatedVisibility(visible = liveTranscript.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = NavyElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "যা শোনা যাচ্ছে: $liveTranscript",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonCyan,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        statusMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                // Manual Text Command Input (works 100% offline too)
                OutlinedTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    label = { Text("অথবা কমান্ড লিখে দিন (অফলাইনেও কাজ করে)") },
                    placeholder = { Text("যেমন: রহিমের নামে মেমো করো, 12W চার্জার ১০ পিস") },
                    trailingIcon = {
                        if (commandText.isNotEmpty()) {
                            IconButton(onClick = {
                                commandText = ""
                                liveTranscript = ""
                                parsedAction = null
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = "মুছুন")
                            }
                        }
                    },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("voice_command_text_input")
                )

                Button(
                    onClick = { analyzeCommand(commandText) },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = TextOnGold),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("voice_analyze_btn")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "বিশ্লেষণ", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("বিশ্লেষণ ও প্রিভিউ দেখান", fontWeight = FontWeight.Bold)
                }

                // Quick Example Chips
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("দ্রুত উদাহরণ (ট্যাপ করে চেষ্টা করুন):", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickExamples) { sample ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = NavyCard,
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier.clickable {
                                    commandText = sample
                                    liveTranscript = ""
                                    analyzeCommand(sample)
                                }
                            ) {
                                Text(
                                    text = sample,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Safety Preview Card
                parsedAction?.let { act ->
                    VoiceActionPreviewCard(
                        action = act,
                        snapshot = snapshot,
                        adminUnlocked = adminUnlocked,
                        onConfirmMemo = { name, phone, matched, items ->
                            onConfirmMemo(name, phone, matched, items)
                            onDismiss()
                        },
                        onConfirmAddDue = { name, matched, amount, note ->
                            onConfirmAddDue(name, matched, amount, note)
                            onDismiss()
                        },
                        onConfirmPayment = { customer, amount, ch, note ->
                            onConfirmPayment(customer, amount, ch, note)
                            onDismiss()
                        },
                        onConfirmUpdateStock = { product, newStock ->
                            onConfirmUpdateStock(product, newStock)
                            onDismiss()
                        },
                        onConfirmAddProduct = { name, cat, unit, buy, sell, stock ->
                            onConfirmAddProduct(name, cat, unit, buy, sell, stock)
                            onDismiss()
                        },
                        onConfirmRouteDue = { route ->
                            onConfirmRouteDue(route)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}
