package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@kotlinx.serialization.Serializable
enum class MarketingPlatform(val label: String, val shortHint: String) {
    WHATSAPP("WhatsApp", "Broadcast & Status"),
    INSTAGRAM("Instagram", "Caption & Reel Script"),
    YOUTUBE("YouTube Shorts", "Title, description & short script"),
    FACEBOOK("Facebook", "Local Community Post"),
    GOOGLE_BUSINESS("Google Profile", "Shop Update & Offer"),
    SMS_FLYER("SMS / Flyer", "Crisp Print & Text");

    companion object {
        fun fromRaw(raw: String?): MarketingPlatform =
            entries.firstOrNull { it.name == raw } ?: WHATSAPP
    }
}

@kotlinx.serialization.Serializable
enum class CampaignType(val label: String, val promptHint: String) {
    FLASH_SALE("Flash Sale", "Urgent limited-time discount or bundle deal"),
    NEW_ARRIVAL("New Arrival", "Fresh stock or new menu item launch"),
    FESTIVAL("Festival Offer", "Festive celebration greetings with special deal"),
    LOYALTY("Customer Love", "Thank-you, referral, or repeat buyer reward"),
    DAILY_SPECIAL("Today's Special", "Fresh daily pick or featured bestseller"),
    PRODUCT_SPOTLIGHT("Product Spotlight", "Detailed benefits & storytelling for one item");

    companion object {
        fun fromRaw(raw: String?): CampaignType =
            entries.firstOrNull { it.name == raw } ?: FLASH_SALE
    }
}

@kotlinx.serialization.Serializable
enum class PosterTheme(val label: String) {
    TERRACOTTA("Bazaar Terracotta"),
    SAFFRON("Festive Saffron"),
    INDIGO("Royal Indigo"),
    EMERALD("Fresh Emerald");

    companion object {
        fun fromRaw(raw: String?): PosterTheme =
            entries.firstOrNull { it.name == raw } ?: TERRACOTTA
    }
}

@kotlinx.serialization.Serializable
enum class PostLanguage(val label: String) {
    ENGLISH("English"),
    HINGLISH("Hinglish"),
    HINDI("Hindi");

    companion object {
        fun fromLabel(raw: String?): PostLanguage =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: ENGLISH
    }
}

@kotlinx.serialization.Serializable
enum class BrandTone(val label: String) {
    WARM_LOCAL("Warm & Local"),
    FESTIVE_VIBRANT("Festive & Vibrant"),
    PREMIUM_MINIMAL("Premium & Minimal"),
    URGENT_DEAL("Urgent Deal");

    companion object {
        fun fromLabel(raw: String?): BrandTone =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: WARM_LOCAL
    }
}

@Keep
@IgnoreExtraProperties
data class ShopProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shopName: String = "",
    val category: String = "",
    val city: String = "",
    val tagline: String = "",
    val contactPhone: String = "",
    val preferredLanguage: String = PostLanguage.ENGLISH.label,
    val brandTone: String = BrandTone.WARM_LOCAL.label,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MarketingPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val platform: String = MarketingPlatform.WHATSAPP.name,
    val campaignType: String = CampaignType.FLASH_SALE.name,
    val language: String = PostLanguage.ENGLISH.label,
    val offerBadge: String = "",
    val caption: String = "",
    val callToAction: String = "",
    val hashtags: List<String> = emptyList(),
    val posterTheme: String = PosterTheme.TERRACOTTA.name,
    val shopNameSnapshot: String = "",
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@kotlinx.serialization.Serializable
data class GeneratedCampaignDraft(
    val title: String,
    val offerBadge: String,
    val caption: String,
    val callToAction: String,
    val hashtags: List<String>,
    val marketingTip: String,
    val platform: MarketingPlatform,
    val campaignType: CampaignType,
    val language: PostLanguage,
    val posterTheme: PosterTheme = PosterTheme.TERRACOTTA,
    val description: String = "",
    val seoKeywords: List<String> = emptyList(),
    val posterCopy: String = "",
    val videoScript: String = "",
    val externalSource: String = ""
)

data class CampaignIdea(
    val title: String,
    val campaignType: CampaignType,
    val platform: MarketingPlatform,
    val promptSummary: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiGenState {
    data object Idle : AiGenState
    data object Loading : AiGenState
    data class Streaming(val charsGenerated: Int) : AiGenState
    data class Success(val draft: GeneratedCampaignDraft) : AiGenState
    data class Error(val message: String) : AiGenState
}

