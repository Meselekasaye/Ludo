package com.example.models

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PremiumPlan(
    val code: String,
    val months: Int,
    val amountEtb: Long,
    val amountUsd: Int,
    val priceDisplay: String,
    val etbDisplay: String,
    val usdDisplay: String
) {
    ONE_MONTH("1_month", 1, 200L, 2, "200 ETB / $2", "200 ETB", "$2 USD"),
    TWELVE_MONTH("12_month", 12, 1000L, 10, "1,000 ETB / $10", "1,000 ETB", "$10 USD");

    companion object {
        fun fromCode(code: String?): PremiumPlan? =
            entries.firstOrNull { it.code == code }
    }
}

enum class SwipeAction(val code: String) {
    LIKE("like"),
    PASS("pass"),
    SUPER_LIKE("super_like")
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val premium: Boolean = false,
    val premiumPlan: String = "",
    val premiumEndMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isActivePremium: Boolean
        get() = premium && (premiumEndMs == 0L || System.currentTimeMillis() < premiumEndMs)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val age: Long = 18L,
    val gender: String = "female",
    val lookingFor: String = "everyone",
    val city: String = "Addis Ababa",
    val bio: String = "",
    val photos: List<String> = emptyList(),
    val interests: List<String> = emptyList(),
    val language: String = "en",
    val premium: Boolean = false,
    val premiumPlan: String = "",
    val premiumStartMs: Long = 0L,
    val premiumEndMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isActivePremium: Boolean
        get() = premium && (premiumEndMs == 0L || System.currentTimeMillis() < premiumEndMs)

    val ageInt: Int
        get() = age.toInt().coerceIn(18, 99)
}

@Keep
@IgnoreExtraProperties
data class Swipe(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val action: String = "like",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchThread(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val userAId: String = "",
    val userAName: String = "",
    val userAPhoto: String = "",
    val userBId: String = "",
    val userBName: String = "",
    val userBPhoto: String = "",
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun partnerId(myUid: String): String =
        if (userAId == myUid) userBId else userAId

    fun partnerName(myUid: String): String =
        if (userAId == myUid) userBName else userAName

    fun partnerPhoto(myUid: String): String =
        if (userAId == myUid) userBPhoto else userAPhoto
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val matchId: String = "",
    val senderId: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PremiumRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val plan: String = "1_month",
    val amountEtb: Long = 200L,
    val telebirrRef: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object HabeshaCatalog {
    val cities = listOf(
        "Addis Ababa",
        "Dire Dawa",
        "Hawassa",
        "Bahir Dar",
        "Adama",
        "Mekelle",
        "Gondar",
        "Jimma",
        "Asmara",
        "Washington D.C.",
        "Toronto",
        "London",
        "Stockholm",
        "Dubai"
    )

    val interests = listOf(
        "Buna & Coffee",
        "Music & Eskista",
        "Travel",
        "Faith",
        "Cooking",
        "Fitness",
        "Books",
        "Movies",
        "Photography",
        "Tech",
        "Art",
        "Family"
    )

    const val ADMIN_EMAIL = "mtsige1@gmail.com"
    const val TELEGRAM_URL = "https://t.me/flibbertigibbert"
    const val WHATSAPP_URL = "https://wa.me/251929171502"
    const val TELEBIRR_NUMBER = "+251929171502"
}
