package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Customer
import com.example.data.DuePayment
import com.example.data.Memo
import com.example.data.PaymentChannel
import com.example.data.SHOP_NAME_BN
import com.example.data.SHOP_PHONE
import com.example.ui.ShopSnapshot
import com.example.ui.ShopViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UndeliveredMemoEditorDialog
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
import java.util.Calendar

@Composable
fun AdminCustomersTab(
    snapshot: ShopSnapshot,
    viewModel: ShopViewModel,
    initialRouteFilter: String? = null,
    initialOnlyDue: Boolean = false,
    routeFilterTrigger: Int = 0
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedRoute by remember { mutableStateOf<String?>(initialRouteFilter) }
    var onlyDueFilter by remember { mutableStateOf(initialOnlyDue) }
    var showAddRouteDialog by remember { mutableStateOf(false) }
    var showMergeConfirmDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var profileCustomer by remember { mutableStateOf<Customer?>(null) }
    var editingUndeliveredMemo by remember { mutableStateOf<Memo?>(null) }
    var collectCustomer by remember { mutableStateOf<Customer?>(null) }
    var previewMemo by remember { mutableStateOf<Memo?>(null) }

    LaunchedEffect(initialRouteFilter, initialOnlyDue, routeFilterTrigger) {
        if (routeFilterTrigger > 0 || initialRouteFilter != null || initialOnlyDue) {
            selectedRoute = initialRouteFilter
            onlyDueFilter = initialOnlyDue
        }
    }

    val allRoutes = snapshot.allRouteGroups
    val duplicateCount = remember(snapshot.customers) {
        snapshot.customers
            .filter { Formatters.canonicalPhone(it.phone).length >= 6 }
            .groupBy { Formatters.canonicalPhone(it.phone) }
            .values
            .filter { it.size > 1 }
            .sumOf { it.size - 1 }
    }
    val filteredCustomers = remember(snapshot.customers, selectedRoute, searchQuery, onlyDueFilter) {
        snapshot.customers.filter { cust ->
            val matchRoute = selectedRoute == null ||
                cust.routeGroup.equals(selectedRoute, ignoreCase = true) ||
                cust.routeGroup.contains(selectedRoute.orEmpty(), ignoreCase = true) ||
                cust.address.contains(selectedRoute.orEmpty(), ignoreCase = true)
            val matchDue = !onlyDueFilter || cust.totalDue > 0.0
            val q = searchQuery.trim()
            val qPhone = Formatters.normalizePhone(q)
            val matchQ = q.isEmpty() ||
                cust.name.contains(q, ignoreCase = true) ||
                cust.phone.contains(q, ignoreCase = true) ||
                (qPhone.isNotEmpty() && Formatters.normalizePhone(cust.phone).contains(qPhone)) ||
                cust.address.contains(q, ignoreCase = true) ||
                cust.routeGroup.contains(q, ignoreCase = true)
            matchRoute && matchDue && matchQ
        }.sortedByDescending { it.totalDue }
    }

    val activeRouteDueCustomers = filteredCustomers.filter { it.totalDue > 0 }
    val activeRouteTotalDue = filteredCustomers.sumOf { it.totalDue }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header actions: Add Customer + Add Route
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showAddCustomerDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = MaterialTheme.colorScheme.onSecondary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_customer_button")
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = "কাস্টমার যোগ", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("নতুন কাস্টমার", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
                OutlinedButton(
                    onClick = { showAddRouteDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NeonCyan),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_route_button")
                ) {
                    Icon(Icons.Rounded.AddLocationAlt, contentDescription = "রুট যোগ", tint = NeonCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("রুট/এলাকা", color = NeonCyan)
                }
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("নাম, ফোন, ঠিকানা বা রুট দিয়ে খুঁজুন...") },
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
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_search_input")
            )
        }

        // Route / Area Group Chips with customer count & total due per route
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = onlyDueFilter,
                        onClick = { onlyDueFilter = !onlyDueFilter },
                        label = { Text("শুধু বাকি") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CoralDue,
                            selectedLabelColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.testTag("customer_only_due_chip")
                    )
                }
                item {
                    val allDue = snapshot.customers.sumOf { it.totalDue }
                    FilterChip(
                        selected = selectedRoute == null,
                        onClick = { selectedRoute = null },
                        label = {
                            Text("সব রুট (${snapshot.customers.size}) • ${Formatters.taka(allDue)}")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("route_chip_all")
                    )
                }
                items(allRoutes) { route ->
                    val routeCusts = snapshot.customers.filter { it.routeGroup.equals(route, ignoreCase = true) }
                    val routeDue = routeCusts.sumOf { it.totalDue }
                    FilterChip(
                        selected = selectedRoute == route,
                        onClick = { selectedRoute = if (selectedRoute == route) null else route },
                        label = {
                            Text("$route (${routeCusts.size}) • ${Formatters.taka(routeDue)}")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldPrimary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.testTag("route_chip_$route")
                    )
                }
            }
        }

        // Duplicate Customer Auto-Merge Banner
        if (duplicateCount > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GoldPrimary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, GoldPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "একই নম্বরে $duplicateCount টি ডুপ্লিকেট কাস্টমার",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoldLight
                            )
                            Text(
                                text = "সব মেমো ও বকেয়া নিরাপদে একটি কাস্টমারে একত্রিত করুন",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { showMergeConfirmDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = MaterialTheme.colorScheme.onSecondary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("merge_duplicates_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.MergeType, contentDescription = "মার্জ", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("মার্জ করুন")
                        }
                    }
                }
            }
        }

        // Active Route Summary + Group SMS Reminder
        if (activeRouteDueCustomers.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CoralDue.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CoralDue.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = (selectedRoute ?: "সব রুট") + " — বাকি: ${Formatters.taka(activeRouteTotalDue)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = CoralDue
                            )
                            Text(
                                text = "${activeRouteDueCustomers.size} জন বাকি কাস্টমার",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Button(
                            onClick = {
                                val phones = activeRouteDueCustomers.map { it.phone }.filter { it.isNotBlank() }
                                Formatters.sendSms(
                                    context,
                                    phones,
                                    "প্রিয় গ্রাহক, $SHOP_NAME_BN-এ আপনার বকেয়া পরিশোধের অনুরোধ রইলো। যোগাযোগ: $SHOP_PHONE"
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoralDue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("route_group_sms_button")
                        ) {
                            Icon(Icons.Rounded.Sms, contentDescription = "গ্রুপ SMS", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("গ্রুপ SMS")
                        }
                    }
                }
            }
        }

        if (filteredCustomers.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "কোনো কাস্টমার পাওয়া যায়নি",
                    message = "উপরের 'নতুন কাস্টমার' বাটনে ট্যাপ করে প্রথম কাস্টমার যুক্ত করুন।",
                    icon = Icons.Rounded.People
                )
            }
        } else {
            items(filteredCustomers, key = { it.id }) { cust ->
                CustomerCard(
                    customer = cust,
                    onProfileClick = { profileCustomer = cust },
                    onCall = { Formatters.dialPhone(context, cust.phone) },
                    onSms = {
                        Formatters.sendSms(
                            context,
                            listOf(cust.phone),
                            "প্রিয় ${cust.name}, $SHOP_NAME_BN-এ আপনার মোট বাকি ${Formatters.taka(cust.totalDue)}। যোগাযোগ: $SHOP_PHONE"
                        )
                    },
                    onCollect = { collectCustomer = cust },
                    onEdit = { editingCustomer = cust },
                    onDelete = { viewModel.deleteCustomer(cust.id) }
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddRouteDialog) {
        var routeName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddRouteDialog = false },
            containerColor = NavyCard,
            title = { Text("নতুন রুট / এলাকা যোগ করুন", color = GoldLight) },
            text = {
                OutlinedTextField(
                    value = routeName,
                    onValueChange = { routeName = it },
                    label = { Text("রাস্তা / বাজার / এলাকার নাম") },
                    placeholder = { Text("যেমন: কলেজপাড়া, সদর রোড, চর কাজল") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (routeName.isNotBlank()) {
                        viewModel.addRouteGroup(routeName)
                        showAddRouteDialog = false
                    }
                }) { Text("যুক্ত করুন") }
            },
            dismissButton = { TextButton(onClick = { showAddRouteDialog = false }) { Text("বাতিল") } }
        )
    }

    if (showMergeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showMergeConfirmDialog = false },
            containerColor = NavyCard,
            title = { Text("ডুপ্লিকেট কাস্টমার একত্রিত করুন", color = GoldLight) },
            text = {
                Text(
                    "একই মোবাইল নম্বরের $duplicateCount টি ডুপ্লিকেট এন্ট্রি একটিমাত্র কাস্টমারে মার্জ হবে এবং সব মেমো, বকেয়া ও পেমেন্ট হিস্ট্রি নিরাপদে সংযুক্ত থাকবে।",
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.mergeDuplicateCustomers()
                        showMergeConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = MaterialTheme.colorScheme.onSecondary)
                ) { Text("হ্যাঁ, একত্রিত করুন") }
            },
            dismissButton = { TextButton(onClick = { showMergeConfirmDialog = false }) { Text("বাতিল") } }
        )
    }

    if (showAddCustomerDialog || editingCustomer != null) {
        CustomerEditorDialog(
            existing = editingCustomer,
            allCustomers = snapshot.customers,
            availableRoutes = allRoutes,
            onDismiss = { showAddCustomerDialog = false; editingCustomer = null },
            onSave = { name, phone, addr, route, openingDue, totalDue, dueDate ->
                viewModel.saveCustomer(
                    existingId = editingCustomer?.id,
                    name = name,
                    phone = phone,
                    address = addr,
                    routeGroup = route,
                    openingDue = openingDue,
                    totalDue = totalDue,
                    lastDueDate = dueDate
                )
                showAddCustomerDialog = false
                editingCustomer = null
            }
        )
    }

    profileCustomer?.let { cust ->
        val freshCust = snapshot.customers.firstOrNull { it.id == cust.id } ?: cust
        val custCanon = Formatters.canonicalPhone(freshCust.phone)
        CustomerProfileHistoryDialog(
            customer = freshCust,
            memos = snapshot.memos.filter {
                it.customerId == freshCust.id ||
                    (custCanon.length >= 6 && Formatters.canonicalPhone(it.customerPhone) == custCanon)
            },
            duePayments = snapshot.duePayments.filter {
                it.customerId == freshCust.id ||
                    (custCanon.length >= 6 && Formatters.canonicalPhone(it.customerPhone) == custCanon)
            },
            onDismiss = { profileCustomer = null },
            onCollectDue = { profileCustomer = null; collectCustomer = freshCust },
            onPreviewMemo = { previewMemo = it },
            onEditUndeliveredMemo = { editingUndeliveredMemo = it },
            onMarkDelivered = { viewModel.markMemoDelivered(it) }
        )
    }

    editingUndeliveredMemo?.let { memo ->
        UndeliveredMemoEditorDialog(
            memo = memo,
            products = snapshot.products,
            availableRoutes = snapshot.allRouteGroups,
            onDismiss = { editingUndeliveredMemo = null },
            onSave = { name, phone, addr, route, items, disc, paid, ch, dueDate, note ->
                viewModel.updateMemoWithItems(memo, name, phone, addr, route, items, disc, paid, ch, dueDate, note)
                editingUndeliveredMemo = null
            }
        )
    }

    collectCustomer?.let { cust ->
        CustomerCollectDueDialog(
            customer = cust,
            onDismiss = { collectCustomer = null },
            onSave = { amount, ch, note ->
                viewModel.recordDuePayment(cust, amount, ch, Formatters.todayStr(), null, note)
                collectCustomer = null
            }
        )
    }

    previewMemo?.let { memo ->
        MemoPreviewDialog(memo = memo, defaultPrintSize = snapshot.defaultPrintSize, onDismiss = { previewMemo = null })
    }
}

@Composable
private fun CustomerCard(
    customer: Customer,
    onProfileClick: () -> Unit,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onCollect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NavyCard,
        border = BorderStroke(1.dp, if (customer.totalDue > 0) CoralDue.copy(alpha = 0.5f) else NavyBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onProfileClick)
            .testTag("customer_card_${customer.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = customer.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = GoldLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${customer.phone.ifBlank { "ফোন নেই" }} • ${customer.address.ifBlank { "ঠিকানা নেই" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        if (customer.routeGroup.isNotBlank()) {
                            Surface(
                                color = NeonCyan.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = customer.routeGroup,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (customer.openingDue > 0) {
                            Text(
                                text = "পূর্ব বকেয়া: ${Formatters.taka(customer.openingDue)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.taka(customer.totalDue),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                        color = if (customer.totalDue > 0) CoralDue else EmeraldPaid
                    )
                    Text(
                        text = if (customer.totalDue > 0) "মোট বাকি" else "পরিশোধিত",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (customer.totalDue > 0) CoralDue else EmeraldPaid
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCall) {
                    Icon(Icons.Rounded.Call, contentDescription = "কল", tint = EmeraldPaid, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onSms) {
                    Icon(Icons.Rounded.Sms, contentDescription = "SMS", tint = NeonCyan, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "এডিট", tint = GoldLight, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "ডিলিট", tint = CoralDue, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.weight(1f))
                if (customer.totalDue > 0) {
                    Button(
                        onClick = onCollect,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = "জমা নিন", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("জমা")
                    }
                } else {
                    TextButton(onClick = onProfileClick) {
                        Text("হিস্ট্রি →", color = NeonCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerEditorDialog(
    existing: Customer?,
    allCustomers: List<Customer>,
    availableRoutes: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Double, Double, String?) -> Unit
) {
    val context = LocalContext.current
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember(existing) { mutableStateOf(existing?.phone.orEmpty()) }
    var address by remember(existing) { mutableStateOf(existing?.address.orEmpty()) }
    var routeGroup by remember(existing) { mutableStateOf(existing?.routeGroup.orEmpty()) }
    var openingDue by remember(existing) { mutableStateOf(existing?.openingDue?.takeIf { it > 0 }?.let { Formatters.qty(it) }.orEmpty()) }
    var totalDue by remember(existing) { mutableStateOf(existing?.totalDue?.takeIf { it > 0 }?.let { Formatters.qty(it) }.orEmpty()) }
    var dueDate by remember(existing) { mutableStateOf(existing?.lastDueDate.orEmpty()) }

    val phoneCollision = remember(phone, allCustomers, existing) {
        val canon = Formatters.canonicalPhone(phone)
        if (canon.length < 6) null
        else allCustomers.firstOrNull {
            Formatters.canonicalPhone(it.phone) == canon && it.id != existing?.id
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text(if (existing == null) "নতুন কাস্টমার যোগ করুন" else "কাস্টমার তথ্য এডিট", color = GoldLight) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("মোবাইল নম্বর (ইউনিক আইডি)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                phoneCollision?.let { dup ->
                    Surface(
                        color = GoldPrimary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, GoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = "বিদ্যমান কাস্টমার", tint = GoldLight, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (existing == null)
                                        "এই নম্বরে '${dup.name}' আগে থেকেই আছে — সেভ করলে তার প্রোফাইল আপডেট হবে।"
                                    else
                                        "সতর্কতা: এই নম্বরটি '${dup.name}'-এর নামে সংরক্ষিত!",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldLight
                                )
                            }
                            if (existing == null) {
                                TextButton(
                                    onClick = {
                                        name = dup.name
                                        address = dup.address
                                        routeGroup = dup.routeGroup
                                        openingDue = dup.openingDue.takeIf { it > 0 }?.let { Formatters.qty(it) }.orEmpty()
                                        totalDue = dup.totalDue.takeIf { it > 0 }?.let { Formatters.qty(it) }.orEmpty()
                                        dueDate = dup.lastDueDate.orEmpty()
                                    }
                                ) {
                                    Text("বিদ্যমান তথ্য অটো-ফিল করুন", color = NeonCyan)
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("কাস্টমারের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("পূর্ণ ঠিকানা") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = routeGroup, onValueChange = { routeGroup = it }, label = { Text("রুট / রোড / এলাকা") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (availableRoutes.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableRoutes) { r ->
                            FilterChip(selected = routeGroup == r, onClick = { routeGroup = r }, label = { Text(r) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = openingDue,
                        onValueChange = {
                            openingDue = it
                            if (existing == null && phoneCollision == null) totalDue = it
                        },
                        label = { Text("পূর্ব বকেয়া (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = totalDue,
                        onValueChange = { totalDue = it },
                        label = { Text("মোট বাকি (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance()
                        DatePickerDialog(
                            context,
                            { _, y, m, d -> dueDate = "%04d-%02d-%02d".format(y, m + 1, d) },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = "ডিউ তারিখ", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (dueDate.isBlank()) "বাকি পরিশোধের তারিখ (ঐচ্ছিক)" else "তারিখ: ${Formatters.displayDate(dueDate)}")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    val openVal = openingDue.toDoubleOrNull() ?: 0.0
                    val totalVal = totalDue.toDoubleOrNull() ?: openVal
                    onSave(name, phone, address, routeGroup, openVal, totalVal, dueDate.takeIf { it.isNotBlank() })
                }
            }) { Text("সংরক্ষণ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
private fun CustomerProfileHistoryDialog(
    customer: Customer,
    memos: List<Memo>,
    duePayments: List<DuePayment>,
    onDismiss: () -> Unit,
    onCollectDue: () -> Unit,
    onPreviewMemo: (Memo) -> Unit,
    onEditUndeliveredMemo: (Memo) -> Unit,
    onMarkDelivered: (Memo) -> Unit
) {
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(customer.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                        Text(
                            "${customer.phone.ifBlank { "ফোন নেই" }} • ${customer.routeGroup.ifBlank { customer.address.ifBlank { "—" } }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন")
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Summary KPI row
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniStatBox("পূর্ব বকেয়া", Formatters.taka(customer.openingDue), GoldLight, Modifier.weight(1f))
                    MiniStatBox("মোট ক্রয়", Formatters.taka(customer.totalPurchased), NeonCyan, Modifier.weight(1f))
                    MiniStatBox("বর্তমান বাকি", Formatters.taka(customer.totalDue), if (customer.totalDue > 0) CoralDue else EmeraldPaid, Modifier.weight(1f))
                }

                if (customer.totalDue > 0) {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onCollectDue,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = "বাকি জমা নিন", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("বাকি জমা নিন (${Formatters.taka(customer.totalDue)})")
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = NavyBorder)
                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text("মেমো ও কেনাকাটার তালিকা (${memos.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = NeonCyan)
                    }
                    if (memos.isEmpty()) {
                        item { Text("এখনো কোনো মেমো নেই।", style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
                    } else {
                        items(memos, key = { it.id }) { memo ->
                            var expanded by remember(memo.id) { mutableStateOf(false) }
                            Surface(
                                color = NavyElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expanded = !expanded }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "${memo.memoNumber} • ${Formatters.displayDate(memo.dateStr)}",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
                                                    color = GoldLight
                                                )
                                                Surface(
                                                    color = if (memo.delivered) EmeraldPaid.copy(alpha = 0.16f) else GoldPrimary.copy(alpha = 0.2f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = if (memo.delivered) "ডেলিভারি" else "আনডেলিভারি",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = if (memo.delivered) EmeraldPaid else GoldLight,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (memo.delivered && !memo.deliveredAt.isNullOrBlank()) {
                                                Text(
                                                    text = "ডেলিভারি: ${memo.deliveredAt}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { onPreviewMemo(memo) }) {
                                                Icon(Icons.Rounded.Print, contentDescription = "মেমো প্রিন্ট", tint = NeonCyan, modifier = Modifier.size(18.dp))
                                            }
                                            Icon(
                                                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                contentDescription = "বিস্তারিত",
                                                tint = TextSecondary
                                            )
                                        }
                                    }
                                    Text(
                                        "বিল: ${Formatters.taka(memo.totalAmount)} • জমা: ${Formatters.taka(memo.paidAmount)} • বাকি: ${Formatters.taka(memo.dueAmount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (memo.dueAmount > 0) CoralDue else EmeraldPaid
                                    )
                                    AnimatedVisibility(visible = expanded) {
                                        Column(
                                            modifier = Modifier.padding(top = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            HorizontalDivider(color = NavyBorder)
                                            memo.parsedItems().forEachIndexed { i, item ->
                                                Text(
                                                    "${i + 1}. ${item.name} — ${Formatters.qty(item.qty)} ${item.unit} × ${Formatters.taka(item.price)} = ${Formatters.taka(item.lineTotal)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                            }
                                            if (!memo.delivered) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = { onEditUndeliveredMemo(memo) },
                                                        border = BorderStroke(1.dp, NeonCyan),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Edit, contentDescription = "এডিট", tint = NeonCyan, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("এডিট", color = NeonCyan)
                                                    }
                                                    Button(
                                                        onClick = { onMarkDelivered(memo) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.LocalShipping, contentDescription = "ডেলিভারি", modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("ডেলিভারি")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("বাকি পরিশোধের হিস্ট্রি (${duePayments.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EmeraldPaid)
                    }
                    if (duePayments.isEmpty()) {
                        item { Text("কোনো আলাদা বাকি জমার এন্ট্রি নেই।", style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
                    } else {
                        items(duePayments, key = { it.id }) { dp ->
                            Surface(color = NavyElevated, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("${Formatters.displayDate(dp.dateStr)} • ${PaymentChannel.fromKey(dp.paymentChannel).labelBn}", style = MaterialTheme.typography.labelMedium)
                                        if (!dp.note.isNullOrBlank()) Text(dp.note, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("+ ${Formatters.taka(dp.amount)}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = SpaceGrotesk), color = EmeraldPaid)
                                        Text("অবশিষ্ট: ${Formatters.taka(dp.remainingDue)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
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

@Composable
private fun MiniStatBox(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        color = NavyElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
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
private fun CustomerCollectDueDialog(
    customer: Customer,
    onDismiss: () -> Unit,
    onSave: (Double, PaymentChannel, String?) -> Unit
) {
    var amt by remember { mutableStateOf(Formatters.qty(customer.totalDue)) }
    var ch by remember { mutableStateOf(PaymentChannel.CASH) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        title = { Text("বাকি জমা: ${customer.name}", color = GoldLight) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("বর্তমান বাকি: ${Formatters.taka(customer.totalDue)}", color = CoralDue)
                OutlinedTextField(
                    value = amt,
                    onValueChange = { amt = it },
                    label = { Text("জমার পরিমাণ (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentChannel.entries) { c ->
                        FilterChip(selected = ch == c, onClick = { ch = c }, label = { Text(c.labelBn) })
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("নোট (ঐচ্ছিক)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                val value = amt.toDoubleOrNull() ?: 0.0
                if (value > 0) onSave(value, ch, note.takeIf { it.isNotBlank() })
            }) { Text("জমা সেভ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
