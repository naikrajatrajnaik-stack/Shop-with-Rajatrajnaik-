package com.example

import com.example.data.model.DEFAULT_SHOPPING_POLICY
import com.example.data.model.OWNER_ADMIN_EMAIL
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.StoreSettings
import com.example.data.model.formatInr
import com.example.data.model.isValidIndianMobile
import com.example.data.model.isValidIndianPinCode
import com.example.data.model.isValidUpiVpa
import com.example.data.model.safeOrderStatus
import com.example.data.model.safePaymentStatus
import com.example.data.payment.GatewayVerificationResult
import com.example.data.payment.QrCodeGenerator
import com.example.data.payment.UpiPaymentGateway
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopDomainUnitTest {

    @Test
    fun `indian currency formatting formats lakh and thousand groupings in inr`() {
        assertEquals("₹0", formatInr(0))
        assertEquals("₹999", formatInr(999))
        assertEquals("₹1,499", formatInr(1499))
        assertEquals("₹1,25,000", formatInr(125000))
    }

    @Test
    fun `indian mobile pin code and upi vpa validators enforce strict formats`() {
        assertTrue(isValidIndianMobile("9876543210"))
        assertFalse(isValidIndianMobile("98765"))
        assertFalse(isValidIndianMobile("987654321a"))
        assertFalse(isValidIndianMobile("+919876543210"))

        assertTrue(isValidIndianPinCode("560001"))
        assertTrue(isValidIndianPinCode("110001"))
        assertFalse(isValidIndianPinCode("060001"))
        assertFalse(isValidIndianPinCode("56001"))
        assertFalse(isValidIndianPinCode("56000A"))

        assertTrue(isValidUpiVpa("rajathraj@okicici"))
        assertTrue(isValidUpiVpa("shop.naik-1@ybl"))
        assertFalse(isValidUpiVpa("invalid-upi"))
        assertFalse(isValidUpiVpa("@upi"))
    }

    @Test
    fun `order and payment status enums cover all 8 workflow stages and safe fallbacks`() {
        val expectedOrderStages = listOf(
            OrderStatus.ORDER_PLACED,
            OrderStatus.PAYMENT_CONFIRMED,
            OrderStatus.PROCESSING,
            OrderStatus.PACKED,
            OrderStatus.SHIPPED,
            OrderStatus.OUT_FOR_DELIVERY,
            OrderStatus.DELIVERED,
            OrderStatus.CANCELLED
        )
        assertEquals(expectedOrderStages, OrderStatus.entries)
        assertEquals(OrderStatus.ORDER_PLACED, safeOrderStatus("NON_EXISTENT"))
        assertEquals(OrderStatus.DELIVERED, safeOrderStatus("DELIVERED"))

        assertEquals(PaymentStatus.PENDING_VERIFICATION, safePaymentStatus("UNKNOWN"))
        assertEquals(PaymentStatus.CONFIRMED, safePaymentStatus("CONFIRMED"))
    }

    @Test
    fun `product pricing computes effective price discount flag and percentage accurately`() {
        val discounted = Product(id = "p1", name = "Handloom Kurta", priceInr = 2000L, discountPriceInr = 1500L)
        assertTrue(discounted.hasDiscount)
        assertEquals(1500L, discounted.effectivePriceInr)
        assertEquals(25, discounted.discountPercent)

        val fullPrice = Product(id = "p2", name = "Brass Diya", priceInr = 500L, discountPriceInr = 0L)
        assertFalse(fullPrice.hasDiscount)
        assertEquals(500L, fullPrice.effectivePriceInr)
        assertEquals(0, fullPrice.discountPercent)

        val invalidDiscount = Product(id = "p3", name = "Lamp", priceInr = 500L, discountPriceInr = 600L)
        assertFalse(invalidDiscount.hasDiscount)
        assertEquals(500L, invalidDiscount.effectivePriceInr)
    }

    @Test
    fun `qr code generator builds valid matrices with finder and timing patterns for short and long upi payloads`() {
        val shortUpi = "upi://pay?pa=shop@upi&pn=Shop&am=499.00&cu=INR"
        val shortMatrix = QrCodeGenerator.encode(shortUpi)
        assertTrue(shortMatrix.size >= 21)
        assertEquals(shortMatrix.size * shortMatrix.size, shortMatrix.modules.size)
        // Top-left 7x7 finder outer ring
        assertTrue(shortMatrix.get(0, 0))
        assertTrue(shortMatrix.get(6, 0))
        assertTrue(shortMatrix.get(0, 6))
        assertTrue(shortMatrix.get(3, 3))
        // White separator around finder
        assertFalse(shortMatrix.get(7, 0))
        assertFalse(shortMatrix.get(0, 7))
        // Dark module at (8, size - 8)
        assertTrue(shortMatrix.get(8, shortMatrix.size - 8))

        val longUpi = "upi://pay?pa=rajathrajnaikmerchant@okaxis&pn=Shop%20with%20Rajathraj%20Naik&tr=ORDER_2026_1234567890&tn=Order%20Payment%20India&am=12500.00&cu=INR"
        val longMatrix = QrCodeGenerator.encode(longUpi)
        assertTrue(longMatrix.size >= 29)
        assertEquals(longMatrix.size * longMatrix.size, longMatrix.modules.size)
        assertTrue(longMatrix.get(longMatrix.size - 1, 0)) // top-right finder outer corner
        assertTrue(longMatrix.get(0, longMatrix.size - 1)) // bottom-left finder outer corner
    }

    @Test
    fun `server verification endpoint rejects unconfigured and non-https urls securely`() = runBlocking {
        val unconfigured = UpiPaymentGateway.verifyWithServerEndpoint(
            endpointUrl = "",
            orderId = "ORD1",
            userId = "u1",
            amountInr = 999L,
            merchantId = "M1",
            gatewayProvider = "UPI"
        )
        assertTrue(unconfigured is GatewayVerificationResult.EndpointUnconfigured)

        val insecureHttp = UpiPaymentGateway.verifyWithServerEndpoint(
            endpointUrl = "http://insecure.example.com/verify",
            orderId = "ORD1",
            userId = "u1",
            amountInr = 999L,
            merchantId = "M1",
            gatewayProvider = "UPI"
        )
        assertTrue(insecureHttp is GatewayVerificationResult.Failed)
    }

    @Test
    fun `store defaults include exact 10 point indian shopping policy and owner email`() {
        val defaults = StoreSettings()
        assertEquals("Shop with Rajathraj Naik", defaults.shopName)
        assertEquals(OWNER_ADMIN_EMAIL, defaults.contactEmail)
        assertEquals("naikrajatrajnaik@gmail.com", OWNER_ADMIN_EMAIL)
        for (i in 1..10) {
            assertTrue(
                "Missing policy point $i",
                DEFAULT_SHOPPING_POLICY.contains("$i.")
            )
        }
        assertTrue(DEFAULT_SHOPPING_POLICY.contains("India only"))
        assertTrue(DEFAULT_SHOPPING_POLICY.contains("Indian Rupees (₹)"))
    }
}
