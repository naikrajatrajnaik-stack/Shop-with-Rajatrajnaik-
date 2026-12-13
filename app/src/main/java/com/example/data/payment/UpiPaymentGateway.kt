package com.example.data.payment

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface GatewayVerificationResult {
    data class Verified(val referenceId: String, val message: String) : GatewayVerificationResult
    data class Pending(val message: String) : GatewayVerificationResult
    data class Failed(val message: String) : GatewayVerificationResult
    data class EndpointUnconfigured(val message: String) : GatewayVerificationResult
}

object UpiPaymentGateway {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun buildUpiPaymentUri(
        upiVpa: String,
        merchantName: String,
        orderId: String,
        amountInr: Long
    ): Uri {
        val cleanName = merchantName.ifBlank { "Shop with Rajathraj Naik" }
        return Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", upiVpa.trim())
            .appendQueryParameter("pn", cleanName)
            .appendQueryParameter("tr", orderId)
            .appendQueryParameter("tn", "Order $orderId - $cleanName")
            .appendQueryParameter("am", "$amountInr.00")
            .appendQueryParameter("cu", "INR")
            .build()
    }

    fun launchUpiAppChooser(
        context: Context,
        upiUri: Uri
    ): Result<Unit> {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, upiUri)
            val chooser = Intent.createChooser(intent, "Pay via UPI App")
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(chooser)
                Result.success(Unit)
            } else {
                Result.failure(
                    IllegalStateException(
                        "No UPI app detected on this device. Please scan the UPI QR code using Google Pay, PhonePe, Paytm, or BHIM."
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Queries the configured server-side UPI gateway verification endpoint.
     * Never returns Verified unless the server endpoint explicitly confirms payment.
     */
    suspend fun verifyWithServerEndpoint(
        endpointUrl: String,
        orderId: String,
        userId: String,
        amountInr: Long,
        merchantId: String,
        gatewayProvider: String
    ): GatewayVerificationResult = withContext(Dispatchers.IO) {
        val trimmedUrl = endpointUrl.trim()
        if (trimmedUrl.isEmpty()) {
            return@withContext GatewayVerificationResult.EndpointUnconfigured(
                "Awaiting server-side webhook or store owner gateway confirmation."
            )
        }
        val parsed = runCatching { Uri.parse(trimmedUrl) }.getOrNull()
        if (parsed == null || parsed.scheme?.lowercase() != "https") {
            return@withContext GatewayVerificationResult.Failed(
                "Verification endpoint must use a valid HTTPS URL."
            )
        }

        try {
            val payload = JSONObject().apply {
                put("orderId", orderId)
                put("userId", userId)
                put("amountInr", amountInr)
                put("currency", "INR")
                put("merchantId", merchantId)
                put("gatewayProvider", gatewayProvider)
            }
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(trimmedUrl)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext GatewayVerificationResult.Failed(
                        "Gateway verification returned HTTP ${response.code}."
                    )
                }
                val json = JSONObject(rawBody)
                val status = json.optString("status", "").uppercase()
                val verified = json.optBoolean("verified", false)
                val refId = json.optString("referenceId", "")
                val msg = json.optString("message", "")
                when {
                    verified || status == "CONFIRMED" || status == "PAID" || status == "SUCCESS" ->
                        GatewayVerificationResult.Verified(
                            referenceId = refId,
                            message = msg.ifBlank { "Payment confirmed by server gateway." }
                        )
                    status == "FAILED" ->
                        GatewayVerificationResult.Failed(
                            msg.ifBlank { "Payment failed at UPI gateway." }
                        )
                    else ->
                        GatewayVerificationResult.Pending(
                            msg.ifBlank { "Payment is still pending confirmation from gateway." }
                        )
                }
            }
        } catch (e: Exception) {
            GatewayVerificationResult.Pending(
                "Could not reach verification server (${e.localizedMessage ?: "network error"}). Order remains pending verification."
            )
        }
    }
}
