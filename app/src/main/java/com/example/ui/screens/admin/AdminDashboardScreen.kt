package com.example.ui.screens.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.firestore.GoogleSignInButton
import com.example.data.firestore.ShopRepository
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.formatInr
import com.example.data.model.formatTimestamp
import com.example.data.model.safeOrderStatus
import com.example.data.model.safePaymentStatus
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.AdminSalesAnalytics
import com.example.ui.viewmodel.AdminViewModel
import com.google.firebase.firestore.FirebaseFirestore

enum class AdminSection(val title: String, val icon: ImageVector) {
    OVERVIEW("Overview", Icons.Filled.Dashboard),
    PRODUCTS("Products", Icons.Filled.Inventory2),
    CATEGORIES("Categories", Icons.Filled.Category),
    ORDERS("Orders", Icons.Filled.ReceiptLong),
    CUSTOMERS("Customers", Icons.Filled.People),
    PAYMENTS("Payments", Icons.Filled.Payments),
    SETTINGS("Store & Delivery", Icons.Filled.Settings),
    REPORTS("Reports", Icons.Filled.Analytics)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminGateScreen(
    currentUserId: String?,
    currentUserEmail: String?,
    isAdmin: Boolean,
    onSwitchAccount: () -> Unit,
    onBackToStore: () -> Unit
) {
    if (currentUserId.isNullOrBlank()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Private Admin Login (/admin)") },
                    navigationIcon = {
                        IconButton(onClick = onBackToStore) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text("Owner Admin Login", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Sign in with the verified store owner Google account to access /admin.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        GoogleSignInButton(
                            label = "Owner Sign In with Google",
                            onAuthSuccess = {},
                            onAuthError = {},
                            testTag = "admin_google_sign_in_btn"
                        )
                    }
                }
            }
        }
        return
    }

    if (!isAdmin) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Private Admin Portal (/admin)") },
                    navigationIcon = {
                        IconButton(onClick = onBackToStore) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to store")
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                        Text("Owner Authorization Required", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Signed in as ${currentUserEmail ?: "Customer"}. Only the authorized shop owner can access the private Admin Dashboard.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onSwitchAccount,
                            modifier = Modifier.fillMaxWidth().testTag("admin_switch_account_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign Out & Switch to Owner Account")
                        }
                        OutlinedButton(
                            onClick = onBackToStore,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Return to Storefront")
                        }
                    }
                }
            }
        }
        return
    }

    val context = LocalContext.current
    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val db = FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
                AdminViewModel(ShopRepository(db), currentUserId)
            }
        }
    )

    AdminWorkspace(
        viewModel = adminViewModel,
        onBackToStore = onBackToStore
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminWorkspace(
    viewModel: AdminViewModel,
    onBackToStore: () -> Unit
) {
    var selectedSection by remember { mutableStateOf(AdminSection.OVERVIEW) }
    val snackbarHostState = remember { SnackbarHostState() }

    val productsState by viewModel.allProductsState.collectAsStateWithLifecycle()
    val categoriesState by viewModel.allCategoriesState.collectAsStateWithLifecycle()
    val ordersState by viewModel.allOrdersState.collectAsStateWithLifecycle()
    val customersState by viewModel.allCustomersState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.allPaymentsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.allMessagesState.collectAsStateWithLifecycle()
    val settings by viewModel.storeSettingsState.collectAsStateWithLifecycle()
    val analytics by viewModel.analyticsState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Owner Admin • /admin") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBackToStore, modifier = Modifier.testTag("admin_exit_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Return to Storefront")
                    }
                }
            )
        }
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val useRail = maxWidth >= 720.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        AdminSection.entries.forEach { section ->
                            NavigationRailItem(
                                selected = selectedSection == section,
                                onClick = { selectedSection = section },
                                icon = { Icon(section.icon, contentDescription = section.title) },
                                label = { Text(section.title, maxLines = 1) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (!useRail) {
                        ScrollableTabRow(
                            selectedTabIndex = AdminSection.entries.indexOf(selectedSection),
                            edgePadding = 12.dp
                        ) {
                            AdminSection.entries.forEach { section ->
                                Tab(
                                    selected = selectedSection == section,
                                    onClick = { selectedSection = section },
                                    text = { Text(section.title) },
                                    icon = { Icon(section.icon, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                )
                            }
                        }
                    }

                    when (selectedSection) {
                        AdminSection.OVERVIEW -> AdminOverviewTab(
                            analytics = analytics,
                            orders = (ordersState as? UiState.Success)?.data.orEmpty().take(5),
                            onOpenOrders = { selectedSection = AdminSection.ORDERS }
                        )
                        AdminSection.PRODUCTS -> AdminProductsTab(
                            productsState = productsState,
                            categories = (categoriesState as? UiState.Success)?.data.orEmpty(),
                            isSaving = isSaving,
                            onSaveProduct = { product, done -> viewModel.saveProduct(product, done) },
                            onDeleteProduct = { id -> viewModel.deleteProduct(id) }
                        )
                        AdminSection.CATEGORIES -> AdminCategoriesTab(
                            categoriesState = categoriesState,
                            isSaving = isSaving,
                            onSaveCategory = { cat, done -> viewModel.saveCategory(cat, done) },
                            onDeleteCategory = { id -> viewModel.deleteCategory(id) }
                        )
                        AdminSection.ORDERS -> AdminOrdersTab(
                            ordersState = ordersState,
                            isSaving = isSaving,
                            onUpdateOrder = { order, oStatus, pStatus, carrier, trackId, notes, ref, done ->
                                viewModel.updateOrder(order, oStatus, pStatus, carrier, trackId, notes, ref, done)
                            }
                        )
                        AdminSection.CUSTOMERS -> AdminCustomersTab(
                            customersState = customersState,
                            orders = (ordersState as? UiState.Success)?.data.orEmpty()
                        )
                        AdminSection.PAYMENTS -> AdminPaymentsTab(
                            paymentsState = paymentsState,
                            orders = (ordersState as? UiState.Success)?.data.orEmpty(),
                            settings = settings,
                            isSaving = isSaving,
                            onSaveGatewaySettings = { updated -> viewModel.saveStoreSettings(updated) },
                            onReconcileOrder = { order, pStatus, oStatus, ref ->
                                viewModel.updateOrder(
                                    order = order,
                                    newOrderStatus = oStatus,
                                    newPaymentStatus = pStatus,
                                    trackingCarrier = order.trackingCarrier,
                                    trackingId = order.trackingId,
                                    trackingNotes = order.trackingNotes,
                                    gatewayReferenceId = ref
                                )
                            }
                        )
                        AdminSection.SETTINGS -> AdminStoreAndMessagesTab(
                            settings = settings,
                            messagesState = messagesState,
                            isSaving = isSaving,
                            onSaveSettings = { updated -> viewModel.saveStoreSettings(updated) },
                            onUpdateMessageStatus = { id, status -> viewModel.updateMessageStatus(id, status) }
                        )
                        AdminSection.REPORTS -> AdminReportsTab(
                            analytics = analytics,
                            orders = (ordersState as? UiState.Success)?.data.orEmpty()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    analytics: AdminSalesAnalytics,
    orders: List<Order>,
    onOpenOrders: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Store Overview", style = MaterialTheme.typography.headlineSmall)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Total Sales", formatInr(analytics.totalSalesInr), Modifier.weight(1f))
                KpiCard("Total Orders", analytics.totalOrders.toString(), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Customers", analytics.totalCustomers.toString(), Modifier.weight(1f))
                KpiCard("Products", analytics.totalProducts.toString(), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Pending", analytics.pendingOrders.toString(), Modifier.weight(1f))
                KpiCard("Processing", analytics.processingOrders.toString(), Modifier.weight(1f))
                KpiCard("Delivered", analytics.deliveredOrders.toString(), Modifier.weight(1f))
                KpiCard("Cancelled", analytics.cancelledOrders.toString(), Modifier.weight(1f))
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Orders", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onOpenOrders) { Text("Manage All") }
            }
        }
        if (orders.isEmpty()) {
            item {
                Text(
                    "No customer orders placed yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(orders, key = { it.id }) { order ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("#${order.id.takeLast(6).uppercase()} • ${order.customerName}", style = MaterialTheme.typography.titleSmall)
                            Text(safeOrderStatus(order.orderStatus).label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(formatInr(order.totalAmountInr), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminOrdersTab(
    ordersState: UiState<List<Order>>,
    isSaving: Boolean,
    onUpdateOrder: (Order, OrderStatus, PaymentStatus, String, String, String, String, () -> Unit) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var editingOrder by remember { mutableStateOf<Order?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search by Order ID or Customer Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_orders_search")
        )

        when (ordersState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Text(ordersState.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                val filtered = ordersState.data.filter {
                    val q = search.trim().lowercase()
                    q.isEmpty() || it.id.lowercase().contains(q) || it.customerName.lowercase().contains(q)
                }
                if (filtered.isEmpty()) {
                    Text("No matching orders found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(filtered, key = { it.id }) { order ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { editingOrder = order },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("#${order.id.takeLast(6).uppercase()} • ${order.customerName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text(formatInr(order.totalAmountInr), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text("${order.mobileNumber} • ${order.city}, ${order.pinCode}", style = MaterialTheme.typography.bodySmall)
                                    Text("Items: ${order.items.joinToString { "${it.productName}×${it.quantity}" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PaymentStatusBadge(safePaymentStatus(order.paymentStatus))
                                        StatusPill(
                                            text = safeOrderStatus(order.orderStatus).label,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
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

    if (editingOrder != null) {
        EditOrderDialog(
            order = editingOrder!!,
            isSaving = isSaving,
            onDismiss = { editingOrder = null },
            onSave = { oStatus, pStatus, carrier, trackId, notes, ref ->
                onUpdateOrder(editingOrder!!, oStatus, pStatus, carrier, trackId, notes, ref) {
                    editingOrder = null
                }
            }
        )
    }
}

@Composable
private fun EditOrderDialog(
    order: Order,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (OrderStatus, PaymentStatus, String, String, String, String) -> Unit
) {
    var orderStatus by remember(order) { mutableStateOf(safeOrderStatus(order.orderStatus)) }
    var paymentStatus by remember(order) { mutableStateOf(safePaymentStatus(order.paymentStatus)) }
    var carrier by remember(order) { mutableStateOf(order.trackingCarrier) }
    var trackingId by remember(order) { mutableStateOf(order.trackingId) }
    var notes by remember(order) { mutableStateOf(order.trackingNotes) }
    var gatewayRef by remember { mutableStateOf("") }
    var orderMenuOpen by remember { mutableStateOf(false) }
    var paymentMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage Order #${order.id.takeLast(6).uppercase()}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${order.customerName} (${order.mobileNumber})\n${order.deliveryAddress}, ${order.city}, ${order.state} - ${order.pinCode}", style = MaterialTheme.typography.bodySmall)
                HorizontalDivider()

                Box {
                    OutlinedButton(onClick = { orderMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Order Status: ${orderStatus.label}")
                    }
                    DropdownMenu(expanded = orderMenuOpen, onDismissRequest = { orderMenuOpen = false }) {
                        OrderStatus.entries.forEach { st ->
                            DropdownMenuItem(text = { Text(st.label) }, onClick = { orderStatus = st; orderMenuOpen = false })
                        }
                    }
                }

                Box {
                    OutlinedButton(onClick = { paymentMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Payment Status: ${paymentStatus.label}")
                    }
                    DropdownMenu(expanded = paymentMenuOpen, onDismissRequest = { paymentMenuOpen = false }) {
                        PaymentStatus.entries.forEach { pst ->
                            DropdownMenuItem(text = { Text(pst.label) }, onClick = { paymentStatus = pst; paymentMenuOpen = false })
                        }
                    }
                }

                OutlinedTextField(value = gatewayRef, onValueChange = { gatewayRef = it }, label = { Text("UPI UTR / Gateway Reference ID") }, singleLine = true)
                OutlinedTextField(value = carrier, onValueChange = { carrier = it }, label = { Text("Shipping Carrier") }, singleLine = true)
                OutlinedTextField(value = trackingId, onValueChange = { trackingId = it }, label = { Text("Tracking Number") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Tracking Notes") }, minLines = 2)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(orderStatus, paymentStatus, carrier, trackingId, notes, gatewayRef) },
                enabled = !isSaving
            ) { Text("Update & Notify") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun AdminCustomersTab(
    customersState: UiState<List<UserProfile>>,
    orders: List<Order>
) {
    var search by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<UserProfile?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search customers by name, email, or mobile") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        when (customersState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Text(customersState.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                val filtered = customersState.data.filter {
                    val q = search.trim().lowercase()
                    q.isEmpty() || it.name.lowercase().contains(q) || it.email.lowercase().contains(q) || it.mobileNumber.contains(q)
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.userId }) { customer ->
                        val custOrders = orders.filter { it.userId == customer.userId }
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { selectedCustomer = customer },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(customer.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text("${custOrders.size} orders", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(customer.email, style = MaterialTheme.typography.bodySmall)
                                if (customer.mobileNumber.isNotBlank() || customer.pinCode.isNotBlank()) {
                                    Text("${customer.mobileNumber} • ${customer.city} ${customer.pinCode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedCustomer != null) {
        val custOrders = orders.filter { it.userId == selectedCustomer!!.userId }
        AlertDialog(
            onDismissRequest = { selectedCustomer = null },
            title = { Text(selectedCustomer!!.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("Email: ${selectedCustomer!!.email}")
                    Text("Mobile: ${selectedCustomer!!.mobileNumber.ifBlank { "Not provided" }}")
                    Text("Address: ${selectedCustomer!!.deliveryAddress.ifBlank { "Not provided" }} ${selectedCustomer!!.city} ${selectedCustomer!!.state} ${selectedCustomer!!.pinCode}")
                    HorizontalDivider()
                    Text("Order History (${custOrders.size})", style = MaterialTheme.typography.titleSmall)
                    if (custOrders.isEmpty()) {
                        Text("No orders placed yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        custOrders.forEach { o ->
                            Text("• #${o.id.takeLast(6).uppercase()} — ${formatInr(o.totalAmountInr)} (${safeOrderStatus(o.orderStatus).label})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedCustomer = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun AdminReportsTab(
    analytics: AdminSalesAnalytics,
    orders: List<Order>
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Sales & Revenue Reports (INR)", style = MaterialTheme.typography.headlineSmall) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Daily Sales (24h)", formatInr(analytics.dailySalesInr), Modifier.weight(1f))
                KpiCard("Weekly Sales (7d)", formatInr(analytics.weeklySalesInr), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Monthly Sales (30d)", formatInr(analytics.monthlySalesInr), Modifier.weight(1f))
                KpiCard("Total Revenue", formatInr(analytics.totalSalesInr), Modifier.weight(1f))
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Order Status Breakdown", style = MaterialTheme.typography.titleMedium)
                    Text("Total Orders: ${analytics.totalOrders}")
                    Text("Pending (Order Placed): ${analytics.pendingOrders}")
                    Text("In Progress / Shipping: ${analytics.processingOrders}")
                    Text("Delivered: ${analytics.deliveredOrders}")
                    Text("Cancelled: ${analytics.cancelledOrders}")
                    Text("Confirmed UPI Payments: ${analytics.confirmedPayments} • Pending: ${analytics.pendingPayments} • Failed: ${analytics.failedPayments}")
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Top-Selling Products", style = MaterialTheme.typography.titleMedium)
                    if (analytics.topProducts.isEmpty()) {
                        Text("Sales product rankings will populate once customer orders are placed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        analytics.topProducts.forEach { (name, qty) ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(name, modifier = Modifier.weight(1f))
                                Text("$qty sold", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Recent Order Log (${orders.size})", style = MaterialTheme.typography.titleMedium)
                    orders.take(10).forEach { o ->
                        Text(
                            "#${o.id.takeLast(6).uppercase()} • ${o.customerName} • ${formatInr(o.totalAmountInr)} • ${safePaymentStatus(o.paymentStatus).label} • ${formatTimestamp(o.createdAt)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun KpiCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
        }
    }
}
