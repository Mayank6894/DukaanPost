package com.example.data

import com.example.model.*
import kotlinx.coroutines.flow.Flow

interface CampaignRepository {
    suspend fun deleteOwnedAccountData(expectedUserId: String)
    suspend fun submitContentReport(platform: String, reason: String, text: String)
    fun observeShopProfile(userId: String): Flow<ShopProfile?>
    suspend fun saveShopProfile(profile: ShopProfile): Result<Unit>
    fun observePosts(userId: String): Flow<List<MarketingPost>>
    suspend fun savePost(post: MarketingPost): Result<String>
    suspend fun toggleFavorite(postId: String, favorite: Boolean): Result<Unit>
    suspend fun updatePost(post: MarketingPost): Result<Unit>
    suspend fun deletePost(postId: String): Result<Unit>
}
