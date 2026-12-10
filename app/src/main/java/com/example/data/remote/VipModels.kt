package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val DEFAULT_DEPOSIT_NUMBER = "0700931968"
const val DEFAULT_DEPOSIT_NETWORK = "Airtel Money Uganda"
const val DEFAULT_ACCOUNT_NAME = "Aviator Predictor VIP"
const val DEFAULT_SUBSCRIPTION_PRICE_UGX = 20_000L
const val DEFAULT_WEEKLY_PRICE_UGX = DEFAULT_SUBSCRIPTION_PRICE_UGX
const val DEFAULT_MONTHLY_PRICE_UGX = DEFAULT_SUBSCRIPTION_PRICE_UGX
const val ADMIN_EMAIL = "smiiro97@gmail.com"

enum class VipPlan(
    val id: String,
    val title: String,
    val durationDays: Int,
    val defaultPriceUgx: Long
) {
    VIP_MONTHLY(
        id = "VIP_MONTHLY",
        title = "VIP Subscription (30 Days)",
        durationDays = 30,
        defaultPriceUgx = DEFAULT_SUBSCRIPTION_PRICE_UGX
    ),
    VIP_WEEKLY(
        id = "VIP_WEEKLY",
        title = "VIP Pass (7 Days)",
        durationDays = 7,
        defaultPriceUgx = DEFAULT_SUBSCRIPTION_PRICE_UGX
    );

    companion object {
        fun fromId(raw: String?): VipPlan =
            entries.firstOrNull { it.id == raw } ?: VIP_MONTHLY
    }
}

@Keep
@IgnoreExtraProperties
data class PaymentConfig(
    val depositNumber: String = DEFAULT_DEPOSIT_NUMBER,
    val depositNetwork: String = DEFAULT_DEPOSIT_NETWORK,
    val accountName: String = DEFAULT_ACCOUNT_NAME,
    val weeklyPriceUgx: Long = DEFAULT_SUBSCRIPTION_PRICE_UGX,
    val monthlyPriceUgx: Long = DEFAULT_SUBSCRIPTION_PRICE_UGX,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VipEntitlement(
    val userId: String = "",
    val userEmail: String = "",
    val tier: String = "FREE",
    val planId: String = "VIP_WEEKLY",
    val status: String = "REVOKED",
    val expiresAtMillis: Long = 0L,
    val grantedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isCurrentlyVip(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return tier == "VIP" && status == "ACTIVE" && expiresAtMillis > nowMillis
    }
}

@Keep
@IgnoreExtraProperties
data class VipPaymentRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val planId: String = "VIP_WEEKLY",
    val amountUgx: Long = DEFAULT_WEEKLY_PRICE_UGX,
    val depositNumber: String = DEFAULT_DEPOSIT_NUMBER,
    val payerPhone: String = "",
    val transactionRef: String = "",
    val status: String = "PENDING",
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
