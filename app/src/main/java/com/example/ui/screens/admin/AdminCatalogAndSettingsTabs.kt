package com.example.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.firestore.ImageEncoder
import com.example.data.model.Category
import com.example.data.model.ContactMessage
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentTransaction
import com.example.data.model.Product
import com.example.data.model.StoreSettings
import com.example.data.model.UiState
import com.example.data.model.formatInr
import com.example.data.model.formatTimestamp
import com.example.data.model.safePaymentStatus
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.ProductImageThumbnail
import com.example.ui.components.StatusPill
import kotlinx.coroutines.launch

@Composable
fun AdminProductsTab(
    productsState: UiState<List<Product>>,
    categories: List<Category>,
    isSaving: Boolean,
    onSaveProduct: (Product, () -> Unit) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Product Catalog", style = MaterialTheme.typography.headlineSmall)
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("admin_add_product_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Product")
            }
        }

        when (productsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Text(productsState.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                val list = productsState.data
                if (list.isEmpty()) {
                    Text(
                        "No products added yet. Tap 'Add Product' (create a category first if none exist) to publish products to your storefront.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(list, key = { it.id }) { prod ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ProductImageThumbnail(
                                        imageUrl = prod.imageUrls.firstOrNull(),
                                        contentDescription = prod.name,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prod.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text(
                                            "${formatInr(prod.effectivePriceInr)} • Stock: ${prod.stockQuantity} • ${if (prod.available) "Available" else "Hidden"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { editingProduct = prod }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit product")
                                    }
                                    IconButton(onClick = { onDeleteProduct(prod.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete product", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingProduct != null) {
        ProductEditorDialog(
            initial = editingProduct ?: Product(),
            categories = categories,
            isSaving = isSaving,
            onDismiss = {
                showCreateDialog = false
                editingProduct = null
            },
            onSave = { updated ->
                onSaveProduct(updated) {
                    showCreateDialog = false
                    editingProduct = null
                }
            }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    initial: Product,
    categories: List<Category>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(initial.name) }
    var description by remember { mutableStateOf(initial.description) }
    var selectedCategory by remember {
        mutableStateOf(
            categories.firstOrNull { it.id == initial.categoryId } ?: categories.firstOrNull()
        )
    }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var priceStr by remember { mutableStateOf(if (initial.priceInr > 0) initial.priceInr.toString() else "") }
    var discountStr by remember { mutableStateOf(if (initial.discountPriceInr > 0) initial.discountPriceInr.toString() else "") }
    var offerBadge by remember { mutableStateOf(initial.offerBadge) }
    var stockStr by remember { mutableStateOf(initial.stockQuantity.toString()) }
    var collectionTag by remember { mutableStateOf(initial.collectionTag) }
    var available by remember { mutableStateOf(initial.available) }
    var featured by remember { mutableStateOf(initial.featured) }
    var trending by remember { mutableStateOf(initial.trending) }
    var newArrival by remember { mutableStateOf(initial.newArrival) }
    var bestSeller by remember { mutableStateOf(initial.bestSeller) }

    val imageList = remember { mutableStateListOf<String>().apply { addAll(initial.imageUrls) } }
    var imageUrlInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        scope.launch {
            for (uri in uris) {
                if (imageList.size >= 6) break
                ImageEncoder.encodePickerUriToDataUri(context, uri).onSuccess { encoded ->
                    imageList.add(encoded)
                }.onFailure {
                    errorText = it.localizedMessage
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add New Product" else "Edit Product") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name *") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2)

                Box {
                    OutlinedButton(onClick = { categoryMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedCategory?.name ?: "Select Category *")
                    }
                    DropdownMenu(expanded = categoryMenuOpen, onDismissRequest = { categoryMenuOpen = false }) {
                        if (categories.isEmpty()) {
                            DropdownMenuItem(text = { Text("Create a category first") }, onClick = { categoryMenuOpen = false })
                        } else {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = { selectedCategory = cat; categoryMenuOpen = false }
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceStr,
                        onValueChange = { priceStr = it.filter(Char::isDigit) },
                        label = { Text("MRP (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = discountStr,
                        onValueChange = { discountStr = it.filter(Char::isDigit) },
                        label = { Text("Sale Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockStr,
                        onValueChange = { stockStr = it.filter(Char::isDigit) },
                        label = { Text("Stock Qty *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = offerBadge,
                        onValueChange = { offerBadge = it },
                        label = { Text("Offer Badge") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(value = collectionTag, onValueChange = { collectionTag = it }, label = { Text("Collection Tag (e.g. Festive)") }, singleLine = true)

                // Product Photographs (Android Photo Picker + URL)
                Text("Product Photos (${imageList.size}/6)", style = MaterialTheme.typography.titleSmall)
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Photos from Device")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = imageUrlInput,
                        onValueChange = { imageUrlInput = it },
                        label = { Text("Or paste Image URL") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            if (imageUrlInput.isNotBlank() && imageList.size < 6) {
                                imageList.add(imageUrlInput.trim())
                                imageUrlInput = ""
                            }
                        }
                    ) { Text("Add") }
                }

                if (imageList.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(imageList.indices.toList()) { idx ->
                            Box {
                                ProductImageThumbnail(
                                    imageUrl = imageList[idx],
                                    contentDescription = "Photo ${idx + 1}",
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp))
                                )
                                IconButton(
                                    onClick = { imageList.removeAt(idx) },
                                    modifier = Modifier.align(Alignment.TopEnd).size(24.dp)
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove photo", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = available, onCheckedChange = { available = it }); Spacer(Modifier.width(8.dp)); Text("Available in Store") }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = featured, onCheckedChange = { featured = it }); Text("Featured") }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = trending, onCheckedChange = { trending = it }); Text("Trending") }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = newArrival, onCheckedChange = { newArrival = it }); Text("New Arrival") }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = bestSeller, onCheckedChange = { bestSeller = it }); Text("Best Seller") }

                if (!errorText.isNullOrBlank()) {
                    Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceStr.toLongOrNull() ?: 0L
                    val discount = discountStr.toLongOrNull() ?: 0L
                    val stock = stockStr.toLongOrNull() ?: 0L
                    val cat = selectedCategory
                    when {
                        name.trim().isEmpty() -> errorText = "Enter product name."
                        cat == null -> errorText = "Please select or create a category first."
                        price < 1L -> errorText = "Price must be at least ₹1."
                        discount > price -> errorText = "Sale price cannot exceed MRP."
                        else -> {
                            errorText = null
                            onSave(
                                initial.copy(
                                    name = name,
                                    description = description,
                                    categoryId = cat.id,
                                    categoryName = cat.name,
                                    priceInr = price,
                                    discountPriceInr = discount,
                                    offerBadge = offerBadge,
                                    stockQuantity = stock,
                                    available = available,
                                    featured = featured,
                                    trending = trending,
                                    newArrival = newArrival,
                                    bestSeller = bestSeller,
                                    collectionTag = collectionTag,
                                    imageUrls = imageList.toList()
                                )
                            )
                        }
                    }
                },
                enabled = !isSaving
            ) { Text("Save Product") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AdminCategoriesTab(
    categoriesState: UiState<List<Category>>,
    isSaving: Boolean,
    onSaveCategory: (Category, () -> Unit) -> Unit,
    onDeleteCategory: (String) -> Unit
) {
    var editingCat by remember { mutableStateOf<Category?>(null) }
    var showCreate by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Categories", style = MaterialTheme.typography.headlineSmall)
            Button(onClick = { showCreate = true }, modifier = Modifier.testTag("admin_add_category_btn")) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Category")
            }
        }

        when (categoriesState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Text(categoriesState.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                val list = categoriesState.data
                if (list.isEmpty()) {
                    Text("No categories created yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(list, key = { it.id }) { cat ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ProductImageThumbnail(
                                        imageUrl = cat.imageUri.takeIf { it.isNotBlank() },
                                        contentDescription = cat.name,
                                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cat.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text(if (cat.active) "Active" else "Hidden", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { editingCat = cat }) { Icon(Icons.Filled.Edit, contentDescription = "Edit category") }
                                    IconButton(onClick = { onDeleteCategory(cat.id) }) { Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate || editingCat != null) {
        val initial = editingCat ?: Category()
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var name by remember(initial) { mutableStateOf(initial.name) }
        var desc by remember(initial) { mutableStateOf(initial.description) }
        var imageUri by remember(initial) { mutableStateOf(initial.imageUri) }
        var active by remember(initial) { mutableStateOf(initial.active) }
        var orderStr by remember(initial) { mutableStateOf(initial.displayOrder.toString()) }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    ImageEncoder.encodePickerUriToDataUri(context, uri).onSuccess { imageUri = it }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showCreate = false; editingCat = null },
            title = { Text(if (initial.id.isBlank()) "Add Category" else "Edit Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category Name *") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                    OutlinedTextField(
                        value = orderStr,
                        onValueChange = { orderStr = it.filter(Char::isDigit) },
                        label = { Text("Display Order") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Category Photo")
                    }
                    OutlinedTextField(value = imageUri, onValueChange = { imageUri = it }, label = { Text("Or Category Image URL") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = active, onCheckedChange = { active = it }); Spacer(Modifier.width(8.dp)); Text("Active") }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCategory(
                            initial.copy(
                                name = name,
                                description = desc,
                                imageUri = imageUri,
                                displayOrder = orderStr.toLongOrNull() ?: 0L,
                                active = active
                            )
                        ) { showCreate = false; editingCat = null }
                    },
                    enabled = !isSaving && name.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false; editingCat = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AdminPaymentsTab(
    paymentsState: UiState<List<PaymentTransaction>>,
    orders: List<Order>,
    settings: StoreSettings,
    isSaving: Boolean,
    onSaveGatewaySettings: (StoreSettings) -> Unit,
    onReconcileOrder: (Order, PaymentStatus, OrderStatus, String) -> Unit
) {
    var upiVpa by remember(settings) { mutableStateOf(settings.upiVpa) }
    var merchantName by remember(settings) { mutableStateOf(settings.upiMerchantName) }
    var gatewayProvider by remember(settings) { mutableStateOf(settings.upiGatewayProvider) }
    var merchantId by remember(settings) { mutableStateOf(settings.upiGatewayMerchantId) }
    var verificationUrl by remember(settings) { mutableStateOf(settings.upiVerificationEndpointUrl) }

    val ordersById = remember(orders) { orders.associateBy { it.id } }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("UPI Payment Gateway Configuration", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Configure your India UPI merchant VPA and server verification webhook/API endpoint. Only UPI is enabled at checkout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(value = upiVpa, onValueChange = { upiVpa = it }, label = { Text("Merchant UPI ID (e.g. name@okaxis) *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("admin_upi_vpa_input"))
                    OutlinedTextField(value = merchantName, onValueChange = { merchantName = it }, label = { Text("Merchant Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = gatewayProvider, onValueChange = { gatewayProvider = it }, label = { Text("UPI Gateway Provider (Razorpay / Cashfree / PhonePe)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = merchantId, onValueChange = { merchantId = it }, label = { Text("Gateway Merchant ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = verificationUrl, onValueChange = { verificationUrl = it }, label = { Text("Server Verification Endpoint (HTTPS)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onSaveGatewaySettings(
                                settings.copy(
                                    upiVpa = upiVpa,
                                    upiMerchantName = merchantName,
                                    upiGatewayProvider = gatewayProvider,
                                    upiGatewayMerchantId = merchantId,
                                    upiVerificationEndpointUrl = verificationUrl
                                )
                            )
                        },
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth().testTag("admin_save_upi_btn")
                    ) { Text("Save UPI Gateway Settings") }
                }
            }
        }

        item { Text("UPI Payment Transactions", style = MaterialTheme.typography.titleLarge) }

        when (paymentsState) {
            is UiState.Loading -> item { CircularProgressIndicator() }
            is UiState.Error -> item { Text(paymentsState.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                val txs = paymentsState.data
                if (txs.isEmpty()) {
                    item { Text("No UPI payment transactions yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    items(txs, key = { it.id }) { tx ->
                        val linkedOrder = ordersById[tx.orderId]
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Order #${tx.orderId.takeLast(6).uppercase()} • ${tx.customerName}", style = MaterialTheme.typography.titleSmall)
                                    Text(formatInr(tx.amountInr), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text("UPI: ${tx.upiVpa} • ${tx.gatewayProvider}", style = MaterialTheme.typography.bodySmall)
                                if (tx.gatewayReferenceId.isNotBlank()) {
                                    Text("UTR / Ref: ${tx.gatewayReferenceId}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(formatTimestamp(tx.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                PaymentStatusBadge(safePaymentStatus(tx.status))

                                if (linkedOrder != null && safePaymentStatus(tx.status) == PaymentStatus.PENDING_VERIFICATION) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                onReconcileOrder(linkedOrder, PaymentStatus.CONFIRMED, OrderStatus.PAYMENT_CONFIRMED, tx.gatewayReferenceId)
                                            },
                                            enabled = !isSaving
                                        ) { Text("Confirm Gateway Payment") }
                                        OutlinedButton(
                                            onClick = {
                                                onReconcileOrder(linkedOrder, PaymentStatus.FAILED, OrderStatus.ORDER_PLACED, tx.gatewayReferenceId)
                                            },
                                            enabled = !isSaving
                                        ) { Text("Mark Failed") }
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
fun AdminStoreAndMessagesTab(
    settings: StoreSettings,
    messagesState: UiState<List<ContactMessage>>,
    isSaving: Boolean,
    onSaveSettings: (StoreSettings) -> Unit,
    onUpdateMessageStatus: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var shopName by remember(settings) { mutableStateOf(settings.shopName) }
    var tagline by remember(settings) { mutableStateOf(settings.tagline) }
    var logoUrl by remember(settings) { mutableStateOf(settings.logoUrl) }
    var bannerTitle by remember(settings) { mutableStateOf(settings.heroBannerTitle) }
    var bannerSub by remember(settings) { mutableStateOf(settings.heroBannerSubtitle) }
    var bannerImg by remember(settings) { mutableStateOf(settings.heroBannerImageUrl) }
    var promoText by remember(settings) { mutableStateOf(settings.promoText) }
    var contactEmail by remember(settings) { mutableStateOf(settings.contactEmail) }
    var contactPhone by remember(settings) { mutableStateOf(settings.contactPhone) }
    var storeAddress by remember(settings) { mutableStateOf(settings.storeAddress) }
    var deliveryFee by remember(settings) { mutableStateOf(settings.deliveryChargeInr.toString()) }
    var freeThreshold by remember(settings) { mutableStateOf(settings.freeDeliveryThresholdInr.toString()) }
    var deliveryWindow by remember(settings) { mutableStateOf(settings.estimatedDeliveryWindow) }
    var aboutText by remember(settings) { mutableStateOf(settings.aboutDescription) }
    var policyText by remember(settings) { mutableStateOf(settings.shoppingPolicyText) }
    var showTrending by remember(settings) { mutableStateOf(settings.showTrendingSection) }
    var showNew by remember(settings) { mutableStateOf(settings.showNewArrivalsSection) }
    var showFeatured by remember(settings) { mutableStateOf(settings.showFeaturedSection) }
    var showBest by remember(settings) { mutableStateOf(settings.showBestSellersSection) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { ImageEncoder.encodePickerUriToDataUri(context, uri).onSuccess { logoUrl = it } }
    }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { ImageEncoder.encodePickerUriToDataUri(context, uri).onSuccess { bannerImg = it } }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Website, Branding & Delivery Settings", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Shop Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Upload Custom Logo") }
                    OutlinedTextField(value = logoUrl, onValueChange = { logoUrl = it }, label = { Text("Logo URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = promoText, onValueChange = { promoText = it }, label = { Text("Top Promotional Strip") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bannerTitle, onValueChange = { bannerTitle = it }, label = { Text("Hero Banner Headline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bannerSub, onValueChange = { bannerSub = it }, label = { Text("Hero Banner Subtitle") }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Upload Custom Banner Image") }

                    HorizontalDivider()
                    Text("Delivery Configuration (India)", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = deliveryFee, onValueChange = { deliveryFee = it.filter(Char::isDigit) }, label = { Text("Delivery Fee (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = freeThreshold, onValueChange = { freeThreshold = it.filter(Char::isDigit) }, label = { Text("Free Above (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = deliveryWindow, onValueChange = { deliveryWindow = it }, label = { Text("Estimated Delivery Window (e.g. 5–7 working days)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    HorizontalDivider()
                    Text("Contact & Policies", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = contactEmail, onValueChange = { contactEmail = it }, label = { Text("Support Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = contactPhone, onValueChange = { contactPhone = it }, label = { Text("Contact Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = storeAddress, onValueChange = { storeAddress = it }, label = { Text("Store Address") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = aboutText, onValueChange = { aboutText = it }, label = { Text("About Us Content") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = policyText, onValueChange = { policyText = it }, label = { Text("Shopping Policy") }, minLines = 4, modifier = Modifier.fillMaxWidth())

                    Text("Homepage Sections", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = showFeatured, onCheckedChange = { showFeatured = it }); Spacer(Modifier.width(8.dp)); Text("Featured Products") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = showTrending, onCheckedChange = { showTrending = it }); Spacer(Modifier.width(8.dp)); Text("Trending Products") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = showNew, onCheckedChange = { showNew = it }); Spacer(Modifier.width(8.dp)); Text("New Arrivals") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = showBest, onCheckedChange = { showBest = it }); Spacer(Modifier.width(8.dp)); Text("Best Sellers") }

                    Button(
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    shopName = shopName,
                                    tagline = tagline,
                                    logoUrl = logoUrl,
                                    heroBannerTitle = bannerTitle,
                                    heroBannerSubtitle = bannerSub,
                                    heroBannerImageUrl = bannerImg,
                                    promoText = promoText,
                                    contactEmail = contactEmail,
                                    contactPhone = contactPhone,
                                    storeAddress = storeAddress,
                                    deliveryChargeInr = deliveryFee.toLongOrNull() ?: 0L,
                                    freeDeliveryThresholdInr = freeThreshold.toLongOrNull() ?: 0L,
                                    estimatedDeliveryWindow = deliveryWindow,
                                    aboutDescription = aboutText,
                                    shoppingPolicyText = policyText,
                                    showTrendingSection = showTrending,
                                    showNewArrivalsSection = showNew,
                                    showFeaturedSection = showFeatured,
                                    showBestSellersSection = showBest
                                )
                            )
                        },
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth().testTag("admin_save_store_settings_btn")
                    ) { Text("Save Store & Delivery Settings") }
                }
            }
        }

        item { Text("Customer Contact Messages", style = MaterialTheme.typography.titleLarge) }

        when (messagesState) {
            is UiState.Loading -> item { CircularProgressIndicator() }
            is UiState.Error -> item { Text(messagesState.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                val msgs = messagesState.data
                if (msgs.isEmpty()) {
                    item { Text("No customer messages submitted yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    items(msgs, key = { it.id }) { msg ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${msg.customerName} (${msg.mobileNumber})", style = MaterialTheme.typography.titleSmall)
                                    StatusPill(msg.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Text(msg.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                Text(msg.message, style = MaterialTheme.typography.bodyMedium)
                                Text(formatTimestamp(msg.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onUpdateMessageStatus(msg.id, "REPLIED") }) { Text("Mark Replied") }
                                    Button(onClick = { onUpdateMessageStatus(msg.id, "RESOLVED") }) { Text("Resolve") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
