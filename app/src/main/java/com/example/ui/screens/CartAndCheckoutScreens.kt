package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CartItem
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.SavedAddress
import com.example.data.model.StoreSettings
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.formatInr
import com.example.data.model.formatTimestamp
import com.example.data.model.isValidIndianMobile
import com.example.data.model.isValidIndianPinCode
import com.example.data.model.safeOrderStatus
import com.example.data.model.safePaymentStatus
import com.example.data.payment.UpiPaymentGateway
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OrderStatusStepper
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.ProductImageThumbnail
import com.example.ui.components.StatusPill
import com.example.ui.components.UpiQrCodeView
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CrimsonErrorContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer

@Composable
fun CartScreen(
    cartState: UiState<List<CartItem>>,
    settings: StoreSettings,
    onUpdateQuantity: (String, Long) -> Unit,
    onRemoveItem: (String) -> Unit,
    onContinueShopping: () -> Unit,
    onProceedToCheckout: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (cartState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(cartState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val items = cartState.data
            if (items.isEmpty()) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        title = "Your Shopping Cart is Empty",
                        subtitle = "Explore ${settings.shopName} to discover curated products with verified UPI checkout.",
                        actionLabel = "Continue Shopping",
                        onActionClick = onContinueShopping
                    )
                }
                return
            }

            val subtotal = items.sumOf { it.unitPriceInr * it.quantity }
            val deliveryCharge = if (
                settings.freeDeliveryThresholdInr > 0 &&
                subtotal >= settings.freeDeliveryThresholdInr
            ) 0L else settings.deliveryChargeInr
            val total = subtotal + deliveryCharge

            Column(modifier = modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items, key = { it.productId }) { item ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = MaterialTheme.shapes.medium,
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProductImageThumbnail(
                                    imageUrl = item.productImageUrl.takeIf { it.isNotBlank() },
                                    contentDescription = item.productName,
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = item.productName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = formatInr(item.unitPriceInr),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (item.mrpInr > item.unitPriceInr) {
                                            Text(
                                                text = formatInr(item.mrpInr),
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    textDecoration = TextDecoration.LineThrough
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { onUpdateQuantity(item.productId, item.quantity - 1) },
                                                    modifier = Modifier.size(34.dp).testTag("cart_minus_${item.productId}")
                                                ) {
                                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease", modifier = Modifier.size(16.dp))
                                                }
                                                Text(
                                                    text = item.quantity.toString(),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    modifier = Modifier.padding(horizontal = 8.dp)
                                                )
                                                IconButton(
                                                    onClick = { onUpdateQuantity(item.productId, item.quantity + 1) },
                                                    modifier = Modifier.size(34.dp).testTag("cart_plus_${item.productId}")
                                                ) {
                                                    Icon(Icons.Filled.Add, contentDescription = "Increase", modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        IconButton(
                                            onClick = { onRemoveItem(item.productId) },
                                            modifier = Modifier.testTag("cart_remove_${item.productId}")
                                        ) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Remove item",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Cart Totals & Checkout CTA
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryRow("Subtotal", formatInr(subtotal))
                        SummaryRow(
                            "Delivery Charges",
                            if (deliveryCharge == 0L) "FREE" else formatInr(deliveryCharge)
                        )
                        if (settings.freeDeliveryThresholdInr > 0 && subtotal < settings.freeDeliveryThresholdInr) {
                            Text(
                                text = "Add ${formatInr(settings.freeDeliveryThresholdInr - subtotal)} more for free delivery across India.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Payable (INR)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = formatInr(total),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onContinueShopping,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Continue Shopping", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = onProceedToCheckout,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("proceed_to_checkout_btn")
                            ) {
                                Text("Checkout (UPI)")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    cartItems: List<CartItem>,
    userProfile: UserProfile?,
    savedAddresses: List<SavedAddress>,
    settings: StoreSettings,
    isBusy: Boolean,
    onPlaceOrder: (
        name: String,
        email: String,
        mobile: String,
        address: String,
        city: String,
        state: String,
        pinCode: String
    ) -> Unit,
    onOpenShoppingPolicy: () -> Unit,
    onBack: () -> Unit
) {
    val defaultAddr = remember(savedAddresses) {
        savedAddresses.firstOrNull { it.defaultAddress } ?: savedAddresses.firstOrNull()
    }

    var name by remember(userProfile, defaultAddr) {
        mutableStateOf(defaultAddr?.fullName?.ifBlank { null } ?: userProfile?.name.orEmpty())
    }
    var email by remember(userProfile) { mutableStateOf(userProfile?.email.orEmpty()) }
    var mobile by remember(userProfile, defaultAddr) {
        mutableStateOf(defaultAddr?.mobileNumber?.ifBlank { null } ?: userProfile?.mobileNumber.orEmpty())
    }
    var address by remember(userProfile, defaultAddr) {
        mutableStateOf(defaultAddr?.addressLine?.ifBlank { null } ?: userProfile?.deliveryAddress.orEmpty())
    }
    var city by remember(userProfile, defaultAddr) {
        mutableStateOf(defaultAddr?.city?.ifBlank { null } ?: userProfile?.city.orEmpty())
    }
    var state by remember(userProfile, defaultAddr) {
        mutableStateOf(defaultAddr?.state?.ifBlank { null } ?: userProfile?.state.orEmpty())
    }
    var pinCode by remember(userProfile, defaultAddr) {
        mutableStateOf(defaultAddr?.pinCode?.ifBlank { null } ?: userProfile?.pinCode.orEmpty())
    }
    var acceptedPolicy by remember { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val subtotal = cartItems.sumOf { it.unitPriceInr * it.quantity }
    val deliveryCharge = if (
        settings.freeDeliveryThresholdInr > 0 &&
        subtotal >= settings.freeDeliveryThresholdInr
    ) 0L else settings.deliveryChargeInr
    val total = subtotal + deliveryCharge

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Secure UPI Checkout (India)") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("checkout_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (cartItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    title = "No Items to Checkout",
                    subtitle = "Your cart is currently empty.",
                    actionLabel = "Back to Store",
                    onActionClick = onBack
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // India-Only & UPI-Only Notice Banner
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Column {
                            Text(
                                text = "India Delivery Only • UPI Payment Only",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "All prices are in Indian Rupees (₹). Estimated delivery window: ${settings.estimatedDeliveryWindow}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Saved Addresses Quick Fill
                if (savedAddresses.isNotEmpty()) {
                    Text("Use a Saved Address", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(savedAddresses, key = { it.id }) { addr ->
                            FilterChip(
                                selected = address == addr.addressLine && pinCode == addr.pinCode,
                                onClick = {
                                    name = addr.fullName
                                    mobile = addr.mobileNumber
                                    address = addr.addressLine
                                    city = addr.city
                                    state = addr.state
                                    pinCode = addr.pinCode
                                },
                                label = { Text("${addr.label} (${addr.pinCode})") }
                            )
                        }
                    }
                }

                // 1. Customer & Delivery Details
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("1. Customer & Delivery Details", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Full Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("checkout_name_input")
                        )
                        OutlinedTextField(
                            value = mobile,
                            onValueChange = { if (it.length <= 10) mobile = it.filter(Char::isDigit) },
                            label = { Text("10-Digit Mobile Number (India) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("checkout_mobile_input")
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email Address") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("checkout_email_input")
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Delivery Address (House/Street/Area) *") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("checkout_address_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = city,
                                onValueChange = { city = it },
                                label = { Text("City *") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("checkout_city_input")
                            )
                            OutlinedTextField(
                                value = state,
                                onValueChange = { state = it },
                                label = { Text("State *") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("checkout_state_input")
                            )
                        }
                        OutlinedTextField(
                            value = pinCode,
                            onValueChange = { if (it.length <= 6) pinCode = it.filter(Char::isDigit) },
                            label = { Text("6-Digit PIN Code (India) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("checkout_pincode_input")
                        )
                    }
                }

                // 2. Order Summary
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("2. Order Summary (${cartItems.sumOf { it.quantity }} items)", style = MaterialTheme.typography.titleMedium)
                        cartItems.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${item.productName} × ${item.quantity}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatInr(item.unitPriceInr * item.quantity),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                        HorizontalDivider()
                        SummaryRow("Subtotal", formatInr(subtotal))
                        SummaryRow("Delivery Charges", if (deliveryCharge == 0L) "FREE" else formatInr(deliveryCharge))
                        SummaryRow("Estimated Delivery Window", settings.estimatedDeliveryWindow)
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Final Payable Amount", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = formatInr(total),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // 3. UPI ONLY Payment Method
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("3. Payment Method: UPI Only", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Pay securely using UPI Apps (Google Pay, PhonePe, Paytm, BHIM) or UPI QR Code. Credit/Debit Cards, Net Banking, and International payments are disabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (settings.upiVpa.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(
                                        text = "Merchant: ${settings.upiMerchantName.ifBlank { settings.shopName }}",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = "UPI ID: ${settings.upiVpa} • Gateway: ${settings.upiGatewayProvider}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            Surface(
                                color = CrimsonErrorContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "Store UPI Merchant ID is not configured yet. Please ask the store owner to configure UPI Gateway Settings in the Admin Dashboard.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonError,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                // 4. Shopping Policy Confirmation
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { acceptedPolicy = !acceptedPolicy }
                        ) {
                            Checkbox(
                                checked = acceptedPolicy,
                                onCheckedChange = { acceptedPolicy = it },
                                modifier = Modifier.testTag("checkout_policy_checkbox")
                            )
                            Text(
                                text = "I agree to the Shopping Policy (India only, UPI only, ${settings.estimatedDeliveryWindow} delivery, no ordinary change-of-mind returns).",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = onOpenShoppingPolicy, contentPadding = PaddingValues(0.dp)) {
                            Text("View Complete 10-Point Shopping Policy")
                        }
                    }
                }

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        when {
                            name.trim().length < 2 -> validationError = "Please enter your full name."
                            !isValidIndianMobile(mobile) -> validationError = "Please enter a valid 10-digit Indian mobile number."
                            address.trim().length < 5 -> validationError = "Please enter your full delivery address."
                            city.trim().isEmpty() -> validationError = "Please enter your city."
                            state.trim().isEmpty() -> validationError = "Please enter your state."
                            !isValidIndianPinCode(pinCode) -> validationError = "Please enter a valid 6-digit Indian PIN code."
                            !acceptedPolicy -> validationError = "Please acknowledge the Shopping Policy to continue."
                            else -> {
                                validationError = null
                                onPlaceOrder(name, email, mobile, address, city, state, pinCode)
                            }
                        }
                    },
                    enabled = !isBusy && settings.upiVpa.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("place_order_upi_btn")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Place Order & Pay ${formatInr(total)} via UPI")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailAndPaymentScreen(
    order: Order?,
    settings: StoreSettings,
    isBusy: Boolean,
    verificationFeedback: String?,
    onVerifyWithServer: (Order) -> Unit,
    onCancelOrder: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var launchMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (order != null) "Order #${order.id.takeLast(6).uppercase()}" else "Order Details"
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("order_detail_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (order == null) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val orderStatus = safeOrderStatus(order.orderStatus)
        val paymentStatus = safePaymentStatus(order.paymentStatus)
        val upiUri = remember(order.id, order.totalAmountInr, settings.upiVpa, settings.upiMerchantName) {
            if (settings.upiVpa.isNotBlank()) {
                UpiPaymentGateway.buildUpiPaymentUri(
                    upiVpa = settings.upiVpa,
                    merchantName = settings.upiMerchantName.ifBlank { settings.shopName },
                    orderId = order.id,
                    amountInr = order.totalAmountInr
                )
            } else null
        }

        LaunchedEffect(order.id, settings.upiVpa) {
            // Reset feedback on order change
            launchMessage = null
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Status Card
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = when (paymentStatus) {
                            PaymentStatus.CONFIRMED -> EmeraldSuccessContainer
                            PaymentStatus.FAILED, PaymentStatus.REFUNDED -> CrimsonErrorContainer
                            PaymentStatus.PENDING_VERIFICATION -> AmberWarningContainer
                        }
                    ),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (paymentStatus == PaymentStatus.CONFIRMED) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Filled.VerifiedUser
                                },
                                contentDescription = null,
                                tint = when (paymentStatus) {
                                    PaymentStatus.CONFIRMED -> EmeraldSuccess
                                    PaymentStatus.FAILED, PaymentStatus.REFUNDED -> CrimsonError
                                    PaymentStatus.PENDING_VERIFICATION -> AmberWarning
                                }
                            )
                            Text(
                                text = when (paymentStatus) {
                                    PaymentStatus.CONFIRMED -> "Order & UPI Payment Confirmed"
                                    PaymentStatus.FAILED -> "UPI Payment Failed"
                                    PaymentStatus.REFUNDED -> "Payment Refunded"
                                    PaymentStatus.PENDING_VERIFICATION -> "Order Placed — Complete & Verify UPI Payment"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Text(
                            text = "Order ID: ${order.id}\nPlaced: ${formatTimestamp(order.createdAt)}\nAmount: ${formatInr(order.totalAmountInr)} (UPI Only)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentStatusBadge(paymentStatus)
                            StatusPill(
                                text = orderStatus.label,
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // UPI Payment Box (when awaiting server verification & not cancelled)
                if (paymentStatus == PaymentStatus.PENDING_VERIFICATION && orderStatus != OrderStatus.CANCELLED && upiUri != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Pay ${formatInr(order.totalAmountInr)} via UPI",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Merchant UPI ID: ${settings.upiVpa}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            UpiQrCodeView(upiUri = upiUri.toString())

                            Button(
                                onClick = {
                                    UpiPaymentGateway.launchUpiAppChooser(context, upiUri)
                                        .onSuccess {
                                            launchMessage = "UPI app opened. Once completed, payment status updates automatically after server gateway webhook confirmation."
                                        }
                                        .onFailure {
                                            launchMessage = it.localizedMessage
                                        }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("launch_upi_app_btn")
                            ) {
                                Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Pay via UPI App")
                            }

                            OutlinedButton(
                                onClick = { onVerifyWithServer(order) },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("verify_payment_btn")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Check Server Payment Verification")
                                }
                            }

                            if (!launchMessage.isNullOrBlank()) {
                                Text(
                                    text = launchMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!verificationFeedback.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = verificationFeedback,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Order Tracking Timeline
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Order Tracking", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Estimated Delivery: ${order.estimatedDeliveryWindow.ifBlank { settings.estimatedDeliveryWindow }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (order.trackingId.isNotBlank() || order.trackingCarrier.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    if (order.trackingCarrier.isNotBlank()) {
                                        Text("Courier: ${order.trackingCarrier}", style = MaterialTheme.typography.labelLarge)
                                    }
                                    if (order.trackingId.isNotBlank()) {
                                        Text("Tracking ID: ${order.trackingId}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (order.trackingNotes.isNotBlank()) {
                                        Text(order.trackingNotes, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        OrderStatusStepper(currentStatus = orderStatus)
                    }
                }

                // Delivery Address & Ordered Items
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Delivery Address", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${order.customerName} (${order.mobileNumber})\n${order.deliveryAddress}\n${order.city}, ${order.state} - ${order.pinCode}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider()
                        Text("Items Purchased", style = MaterialTheme.typography.titleMedium)
                        order.items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${item.productName} × ${item.quantity}", modifier = Modifier.weight(1f))
                                Text(formatInr(item.lineTotalInr), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            }
                        }
                        HorizontalDivider()
                        SummaryRow("Subtotal", formatInr(order.subtotalInr))
                        SummaryRow("Delivery", if (order.deliveryChargeInr == 0L) "FREE" else formatInr(order.deliveryChargeInr))
                        SummaryRow("Total Paid / Payable", formatInr(order.totalAmountInr))
                    }
                }

                if (orderStatus == OrderStatus.ORDER_PLACED) {
                    OutlinedButton(
                        onClick = { onCancelOrder(order.id) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().testTag("cancel_order_btn")
                    ) {
                        Text("Cancel Order")
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
    }
}
