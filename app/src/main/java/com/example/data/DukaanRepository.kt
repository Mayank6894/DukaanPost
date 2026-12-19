package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.BrandTone
import com.example.model.CampaignType
import com.example.model.MarketingPlatform
import com.example.model.MarketingPost
import com.example.model.PostLanguage
import com.example.model.PosterTheme
import com.example.model.ShopProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val PRIMARY_SHOP_ID = "primary"

class DukaanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : CampaignRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    /** Delete only the current user's known cloud data. Server reads avoid stale offline snapshots. */
    override suspend fun deleteOwnedAccountData(expectedUserId: String) {
        val uid = requireUserId()
        check(uid == expectedUserId) { "Signed-in user mismatch" }
        val owner = db.collection("users").document(uid)
        for (collection in listOf("posts", "shops", "reports", "social")) {
            while (true) {
                check(requireUserId() == uid)
                val page = owner.collection(collection).limit(200).get(com.google.firebase.firestore.Source.SERVER).await()
                if (page.isEmpty) break
                val batch = db.batch()
                page.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
        owner.collection("billing").document("entitlement").delete().await()
    }

    // The operator reviews reports through restricted Firebase console access; no photo is uploaded.
    override suspend fun submitContentReport(platform: String, reason: String, text: String) {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("reports").document().set(mapOf(
            "userId" to uid, "platform" to platform, "reason" to reason,
            "generatedText" to text.trim().take(2500), "createdAt" to FieldValue.serverTimestamp()
        )).await()
    }

    override fun observeShopProfile(userId: String): Flow<ShopProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(uid)
            .collection("shops").document(PRIMARY_SHOP_ID)
        val path = docRef.path

        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            ShopProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun saveShopProfile(profile: ShopProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shops/$PRIMARY_SHOP_ID"
        return try {
            val uid = requireUserId()
            val trimmedName = profile.shopName.trim()
            val trimmedCategory = profile.category.trim()
            require(trimmedName.length in 2..60) { "Shop name must be between 2 and 60 characters." }
            require(trimmedCategory.length in 2..40) { "Category must be between 2 and 40 characters." }

            val city = profile.city.trim().take(60)
            val tagline = profile.tagline.trim().take(120)
            val phone = profile.contactPhone.trim().take(30)
            val language = PostLanguage.fromLabel(profile.preferredLanguage).label
            val tone = BrandTone.fromLabel(profile.brandTone).label

            val docRef = db.collection("users").document(uid)
                .collection("shops").document(PRIMARY_SHOP_ID)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "shopName" to trimmedName,
                        "category" to trimmedCategory,
                        "city" to city,
                        "tagline" to tagline,
                        "contactPhone" to phone,
                        "preferredLanguage" to language,
                        "brandTone" to tone,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "shopName" to trimmedName,
                    "category" to trimmedCategory,
                    "city" to city,
                    "tagline" to tagline,
                    "contactPhone" to phone,
                    "preferredLanguage" to language,
                    "brandTone" to tone,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override fun observePosts(userId: String): Flow<List<MarketingPost>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = db.collection("users").document(uid).collection("posts")
        val path = colRef.path

        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MarketingPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun savePost(post: MarketingPost): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/posts"
        return try {
            val uid = requireUserId()
            val title = post.title.trim().take(100)
            val caption = post.caption.trim().take(2000)
            require(title.isNotEmpty()) { "Campaign headline cannot be empty." }
            require(caption.isNotEmpty()) { "Campaign caption cannot be empty." }

            val platform = MarketingPlatform.fromRaw(post.platform).name
            val campaignType = CampaignType.fromRaw(post.campaignType).name
            val posterTheme = PosterTheme.fromRaw(post.posterTheme).name
            val language = post.language.trim().ifEmpty { PostLanguage.ENGLISH.label }.take(30)
            val offerBadge = post.offerBadge.trim().take(30)
            val cta = post.callToAction.trim().take(160)
            val shopSnapshot = post.shopNameSnapshot.trim().take(60)
            val hashtags = post.hashtags
                .map { it.trim().take(100) }
                .filter { it.isNotEmpty() }
                .take(10)

            val docRef = db.collection("users").document(uid).collection("posts").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to title,
                "platform" to platform,
                "campaignType" to campaignType,
                "language" to language,
                "offerBadge" to offerBadge,
                "caption" to caption,
                "callToAction" to cta,
                "hashtags" to hashtags,
                "posterTheme" to posterTheme,
                "shopNameSnapshot" to shopSnapshot,
                "favorite" to post.favorite,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun toggleFavorite(postId: String, favorite: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank()) { "Post ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("posts").document(postId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updatePost(post: MarketingPost): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/posts/${post.id}"
        return try {
            val uid = requireUserId()
            require(post.id.isNotBlank()) { "Post ID cannot be blank." }
            val title = post.title.trim().take(100)
            val caption = post.caption.trim().take(2000)
            require(title.isNotEmpty()) { "Headline cannot be empty." }
            require(caption.isNotEmpty()) { "Caption cannot be empty." }

            val docRef = db.collection("users").document(uid).collection("posts").document(post.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to title,
                    "platform" to MarketingPlatform.fromRaw(post.platform).name,
                    "campaignType" to CampaignType.fromRaw(post.campaignType).name,
                    "language" to post.language.trim().ifEmpty { PostLanguage.ENGLISH.label }.take(30),
                    "offerBadge" to post.offerBadge.trim().take(30),
                    "caption" to caption,
                    "callToAction" to post.callToAction.trim().take(160),
                    "hashtags" to post.hashtags.map { it.trim().take(100) }.filter { it.isNotEmpty() }.take(10),
                    "posterTheme" to PosterTheme.fromRaw(post.posterTheme).name,
                    "shopNameSnapshot" to post.shopNameSnapshot.trim().take(60),
                    "favorite" to post.favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deletePost(postId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank()) { "Post ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("posts").document(postId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

