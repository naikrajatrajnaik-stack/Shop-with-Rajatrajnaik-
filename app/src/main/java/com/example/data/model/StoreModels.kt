package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Locale

const val OWNER_ADMIN_EMAIL = "naikrajatrajnaik@gmail.com"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ProductSortOption(val label: String) {
    FEATURED("Featured"),
    PRICE_LOW_TO_HIGH("Price: Low to High"),
    PRICE_HIGH_TO_LOW("Price: High to Low"),
    NEWEST("Newest Arrivals")
}

enum class OrderStatus(val label: String, val stepIndex: Int) {
    ORDER_PLACED("Order Placed", 0),
    PAYMENT_CONFIRMED("Payment Confirmed", 1),
    PROCESSING("Processing", 2),
    PACKED("Packed", 3),
    SHIPPED("Shipped", 4),
    OUT_FOR_DELIVERY("Out for Delivery", 5),
    DELIVERED("Delivered", 6),
    CANCELLED("Cancelled", -1)
}

enum class PaymentStatus(val label: String) {
    PENDING_VERIFICATION("Pending Verification"),
    CONFIRMED("Confirmed"),
    FAILED("Failed"),
    REFUNDED("Refunded")
}

fun safeOrderStatus(raw: String): OrderStatus =
    OrderStatus.entries.firstOrNull { it.name == raw } ?: OrderStatus.ORDER_PLACED

fun safePaymentStatus(raw: String): PaymentStatus =
    PaymentStatus.entries.firstOrNull { it.name == raw } ?: PaymentStatus.PENDING_VERIFICATION

private val INDIA_LOCALE: Locale = Locale.Builder().setLanguage("en").setRegion("IN").build()

fun formatInr(amount: Long): String {
    val negative = amount < 0
    val digits = kotlin.math.abs(amount).toString()
    val formatted = if (digits.length <= 3) {
        digits
    } else {
        val lastThree = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        "$groupedRest,$lastThree"
    }
    return if (negative) "-₹$formatted" else "₹$formatted"
}

fun formatTimestamp(ts: Timestamp?): String {
    if (ts == null) return "Just now"
    val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", INDIA_LOCALE)
    return sdf.format(ts.toDate())
}

fun isValidIndianMobile(mobile: String): Boolean =
    mobile.trim().matches(Regex("^[0-9]{10}$"))

fun isValidIndianPinCode(pin: String): Boolean =
    pin.trim().matches(Regex("^[1-9][0-9]{5}$"))

fun isValidUpiVpa(vpa: String): Boolean =
    vpa.trim().matches(Regex("^[a-zA-Z0-9.\\-_]{2,64}@[a-zA-Z0-9]{2,32}$"))

val DEFAULT_SHOPPING_POLICY = """
SHOPPING POLICY – SHOP WITH RAJATHRAJ NAIK

1. We provide online shopping services within India only.
2. All product prices are displayed in Indian Rupees (₹).
3. Customers must provide correct name, mobile number, and delivery address.
4. Orders are processed after successful payment confirmation.
5. Expected delivery time is approximately 5–7 or 7–10 working days, depending on the delivery location and availability. The applicable estimated delivery window is displayed clearly at checkout.
6. Delivery charges, if applicable, will be displayed before payment.
7. No exchange and no return for ordinary change-of-mind requests.
8. Defective, damaged, or incorrect products will be handled according to applicable consumer protection laws.
9. Customers should contact the shop for assistance with order-related problems.
10. The shop reserves the right to update its policies when necessary, subject to applicable laws.
""".trimIndent()

val DEFAULT_ABOUT_TEXT = """
Welcome to Shop with Rajathraj Naik — your trusted Indian online shopping destination built around quality, transparency, and reliable service across India.

Every product in our catalog is carefully curated and managed directly by our store team to bring dependable value to your doorstep. From festive selections to everyday essentials, we focus on clear INR pricing, verified UPI payments, and timely dispatch.

Customer satisfaction sits at the heart of our store. With dedicated support at naikrajatrajnaik@gmail.com and transparent order tracking from confirmation to delivery, we are committed to making every shopping experience smooth, safe, and convenient.
""".trimIndent()

val DEFAULT_PRIVACY_POLICY = """
PRIVACY POLICY – SHOP WITH RAJATHRAJ NAIK

1. Information We Collect: When you sign in with Google and place an order, we collect your name, email address, Indian mobile number, and delivery address solely to fulfill your orders and provide support.
2. Payment Security: We accept UPI payments only. We do not store card numbers, CVVs, or banking passwords.
3. Data Isolation: Your personal profile, saved addresses, cart, wishlist, and orders are strictly isolated to your authenticated account and protected by server-side access rules.
4. Contact: For privacy requests, reach out to naikrajatrajnaik@gmail.com.
""".trimIndent()

val DEFAULT_TERMS_TEXT = """
TERMS AND CONDITIONS – SHOP WITH RAJATHRAJ NAIK

1. Service Area: Orders are accepted and shipped exclusively within India.
2. Pricing & Currency: All prices are listed in Indian Rupees (₹).
3. Payments: Only UPI payments are accepted. Orders are processed once payment is verified via our payment gateway or store reconciliation.
4. Delivery & Cancellations: Orders may be cancelled by the customer while still in "Order Placed" status prior to confirmation/processing.
5. Consumer Rights: Defective, damaged, or incorrect items are resolved in accordance with applicable Indian consumer protection laws.
""".trimIndent()

@Keep
@IgnoreExtraProperties
data class StoreSettings(
    @DocumentId val id: String = "config",
    val shopName: String = "Shop with Rajathraj Naik",
    val tagline: String = "Curated Shopping Across India • UPI Only",
    val logoUrl: String = "",
    val heroBannerTitle: String = "Curated Quality, Delivered Across India",
    val heroBannerSubtitle: String = "Discover handpicked collections with transparent INR pricing and verified UPI checkout.",
    val heroBannerImageUrl: String = "",
    val promoText: String = "Serving India • Prices in ₹ (INR) • Instant UPI Checkout",
    val contactEmail: String = OWNER_ADMIN_EMAIL,
    val contactPhone: String = "",
    val storeAddress: String = "India",
    val aboutDescription: String = DEFAULT_ABOUT_TEXT,
    val shoppingPolicyText: String = DEFAULT_SHOPPING_POLICY,
    val privacyPolicyText: String = DEFAULT_PRIVACY_POLICY,
    val termsText: String = DEFAULT_TERMS_TEXT,
    val deliveryChargeInr: Long = 49L,
    val freeDeliveryThresholdInr: Long = 999L,
    val estimatedDeliveryWindow: String = "5–7 working days",
    val upiVpa: String = "",
    val upiMerchantName: String = "Shop with Rajathraj Naik",
    val upiGatewayProvider: String = "UPI Intent & Webhook Gateway",
    val upiGatewayMerchantId: String = "",
    val upiVerificationEndpointUrl: String = "",
    val showTrendingSection: Boolean = true,
    val showNewArrivalsSection: Boolean = true,
    val showFeaturedSection: Boolean = true,
    val showBestSellersSection: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val imageUri: String = "",
    val displayOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val priceInr: Long = 0L,
    val discountPriceInr: Long = 0L,
    val offerBadge: String = "",
    val stockQuantity: Long = 0L,
    val available: Boolean = true,
    val featured: Boolean = false,
    val trending: Boolean = false,
    val newArrival: Boolean = false,
    val bestSeller: Boolean = false,
    val collectionTag: String = "",
    val imageUrls: List<String> = emptyList(),
    val salesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectivePriceInr: Long
        get() = if (discountPriceInr in 1 until priceInr) discountPriceInr else priceInr

    val hasDiscount: Boolean
        get() = discountPriceInr in 1 until priceInr

    val discountPercent: Int
        get() = if (hasDiscount && priceInr > 0) (((priceInr - discountPriceInr) * 100) / priceInr).toInt() else 0
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val deliveryAddress: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val productImageUrl: String = "",
    val unitPriceInr: Long = 0L,
    val mrpInr: Long = 0L,
    val quantity: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WishlistItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val productImageUrl: String = "",
    val priceInr: Long = 0L,
    val discountPriceInr: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedAddress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "Home",
    val fullName: String = "",
    val mobileNumber: String = "",
    val addressLine: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = "",
    val defaultAddress: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecentlyViewed(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    @ServerTimestamp val viewedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderId: String = "",
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderItem(
    val productId: String = "",
    val productName: String = "",
    val imageUrl: String = "",
    val quantity: Long = 1L,
    val unitPriceInr: Long = 0L,
    val lineTotalInr: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerEmail: String = "",
    val mobileNumber: String = "",
    val deliveryAddress: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = "",
    val items: List<OrderItem> = emptyList(),
    val subtotalInr: Long = 0L,
    val deliveryChargeInr: Long = 0L,
    val totalAmountInr: Long = 0L,
    val currency: String = "INR",
    val paymentMethod: String = "UPI_ONLY",
    val paymentStatus: String = PaymentStatus.PENDING_VERIFICATION.name,
    val orderStatus: String = OrderStatus.ORDER_PLACED.name,
    val estimatedDeliveryWindow: String = "5–7 working days",
    val trackingCarrier: String = "",
    val trackingId: String = "",
    val trackingNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentTransaction(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val userId: String = "",
    val customerName: String = "",
    val amountInr: Long = 0L,
    val upiVpa: String = "",
    val gatewayProvider: String = "",
    val gatewayReferenceId: String = "",
    val status: String = PaymentStatus.PENDING_VERIFICATION.name,
    val verificationSource: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContactMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val message: String = "",
    val status: String = "NEW",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
