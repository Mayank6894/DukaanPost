package com.example.data

import android.content.Context
import com.example.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import org.json.JSONArray
import java.util.UUID

/** Same UI in the isolated preview package, with persisted local demo data and no cloud calls. */
class PreviewRepository(context: Context) : CampaignRepository {
    private val prefs = context.getSharedPreferences("preview_repo", Context.MODE_PRIVATE)
    private val shop = MutableStateFlow(runCatching {
        val j = JSONObject(prefs.getString("shop", "").orEmpty())
        ShopProfile(shopName=j.optString("name"),category=j.optString("category"),city=j.optString("city"), tagline=j.optString("tagline"), contactPhone=j.optString("phone"),preferredLanguage=j.optString("language"),brandTone=j.optString("tone"))
    }.getOrNull())
    private val posts = MutableStateFlow(runCatching {
        val a = JSONArray(prefs.getString("posts","[]"))
        (0 until a.length()).map { i ->
            val j=a.getJSONObject(i)
            val tags=j.optJSONArray("tags") ?: JSONArray()
            MarketingPost(id=j.getString("id"),title=j.optString("title"), platform=j.optString("platform"), campaignType=j.optString("type"),language=j.optString("language"), offerBadge=j.optString("offer"),caption=j.optString("caption"), callToAction=j.optString("cta"), posterTheme=j.optString("theme"),shopNameSnapshot=j.optString("shop"),favorite=j.optBoolean("fav"),hashtags=(0 until tags.length()).map { tags.getString(it) })
        }
    }.getOrDefault(emptyList()))
    private fun persistPosts(next: List<MarketingPost>) {
        prefs.edit().putString("posts", JSONArray(next.map { p -> JSONObject(mapOf("id" to p.id,"title" to p.title,"platform" to p.platform,"type" to p.campaignType,"language" to p.language,"offer" to p.offerBadge,"caption" to p.caption,"cta" to p.callToAction,"theme" to p.posterTheme,"shop" to p.shopNameSnapshot,"fav" to p.favorite,"tags" to JSONArray(p.hashtags))) }).toString()).apply()
        posts.value=next
    }
    override fun observeShopProfile(userId: String) = shop
    override fun observePosts(userId: String) = posts
    override suspend fun saveShopProfile(profile: ShopProfile): Result<Unit> = runCatching {
        require(profile.shopName.trim().length in 2..60)
        prefs.edit().putString("shop",JSONObject(mapOf("name" to profile.shopName,"category" to profile.category,"city" to profile.city,"tagline" to profile.tagline,"phone" to profile.contactPhone,"language" to profile.preferredLanguage,"tone" to profile.brandTone)).toString()).apply()
        shop.value=profile
    }
    override suspend fun savePost(post: MarketingPost): Result<String> = runCatching {
        val id=UUID.randomUUID().toString()
        persistPosts(listOf(post.copy(id=id))+posts.value)
        id
    }
    override suspend fun toggleFavorite(postId: String, favorite: Boolean): Result<Unit> = runCatching { persistPosts(posts.value.map { if(it.id==postId) it.copy(favorite=favorite) else it }) }
    override suspend fun updatePost(post: MarketingPost): Result<Unit> = runCatching { persistPosts(posts.value.map { if(it.id==post.id) post else it }) }
    override suspend fun deletePost(postId: String): Result<Unit> = runCatching { persistPosts(posts.value.filterNot { it.id==postId }) }
    override suspend fun deleteOwnedAccountData(expectedUserId: String) { prefs.edit().clear().apply(); shop.value=null; posts.value=emptyList() }
    override suspend fun submitContentReport(platform: String, reason: String, text: String) { error("Reports cannot be sent in the offline preview.") }
}
