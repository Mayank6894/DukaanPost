package com.example.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.example.model.*
import com.example.aiconnect.*
import java.io.File
import java.util.UUID

const val MAX_CAMPAIGN_PHOTOS = 6
@Serializable data class LocalVariant(val label: String, val path: String)
@Serializable data class LocalPhoto(val original: String, val edited: String = "", val variants: List<LocalVariant> = emptyList()) {
    val current get() = edited.ifBlank { original }
}
@Serializable data class LocalCampaign(
    val id: String = UUID.randomUUID().toString(),
    val brief: String = "", val offer: String = "",
    val platforms: Int = 1, val type: CampaignType = CampaignType.PRODUCT_SPOTLIGHT,
    val language: PostLanguage = PostLanguage.ENGLISH, val tone: BrandTone = BrandTone.WARM_LOCAL,
    val photos: List<LocalPhoto> = emptyList(),
    val results: List<GeneratedCampaignDraft> = emptyList(),
    val shared: List<String> = emptyList(), val confirmed: List<String> = emptyList(),
    val updated: Long = System.currentTimeMillis(),
    val wizardStep: Int = 0,
    val selectedPlatform: String = "",
    val aiGallery: List<AiGalleryPhoto> = emptyList(),
    val archivedOriginals: List<LocalPhoto> = emptyList(),
    val aiHandoff: AiHandoffState? = null,
    val aiHistory: List<AiImportRecord> = emptyList()
) {
    val resumeStep get() = if (wizardStep == 0) { if (results.isEmpty()) 1 else 5 } else wizardStep.coerceIn(1, if (results.isEmpty()) 4 else 5)
    val selectedResult get() = results.firstOrNull { it.platform.name == selectedPlatform } ?: results.firstOrNull()
    fun invalidateResults() = copy(results = emptyList(), shared = emptyList(), confirmed = emptyList(), selectedPlatform = "", wizardStep = resumeStep.coerceAtMost(4))
    /** Atomically replace the source's current selection with all six local design variants. */
    fun withAllDesigns(index: Int): LocalCampaign {
        val source = photos.getOrNull(index) ?: error("Photo is unavailable.")
        require(source.variants.isNotEmpty()) { "No designs are available." }
        val designs = source.variants.distinctBy { it.path }.map { source.copy(edited = it.path) }
        val next = (photos.take(index) + designs + photos.drop(index + 1)).distinctBy { it.current }
        require(next.size <= MAX_CAMPAIGN_PHOTOS) { "Remove other photos to make space for all designs. No photos were changed." }
        return copy(photos = next).invalidateResults()
    }
    fun selectAiPhotos(paths: List<String>): LocalCampaign {
        require(paths.isNotEmpty() && paths.size <= MAX_CAMPAIGN_PHOTOS && paths.distinct().size == paths.size) { "Select one to six different photos." }
        val originals = (archivedOriginals + photos).distinctBy { it.current }
        val available = originals.associateBy { it.current }
        val imported = aiGallery.associateBy { it.path }
        val next = paths.map { path -> available[path] ?: imported[path]?.let { LocalPhoto(it.path) } ?: error("Unknown photo; no selection changed.") }
        return copy(photos=next, archivedOriginals=originals).invalidateResults()
    }
    val name get() = results.firstOrNull()?.title ?: brief.lineSequence().firstOrNull()?.trim()?.take(60)?.ifBlank { null } ?: "Untitled campaign"
    val hasContent get() = brief.isNotBlank() || offer.isNotBlank() || photos.isNotEmpty() || results.isNotEmpty() || aiGallery.isNotEmpty() || aiHistory.isNotEmpty() || archivedOriginals.isNotEmpty()
}
@Serializable data class LocalProduct(
    val id: String = UUID.randomUUID().toString(), val name: String, val article: String = "",
    val retail: String = "", val wholesale: String = "", val description: String = "",
    val variants: String = "", val photos: List<LocalPhoto> = emptyList()
)
@Serializable data class LocalPlan(
    val id: String = UUID.randomUUID().toString(), val campaignId: String, val time: Long,
    val title: String, val platforms: List<String>
)
@Serializable data class LocalBrand(val logo: String = "", val accent: String = "Royal Indigo", val website: String = "", val social: String = "")
@Serializable data class WorkspaceData(
    val activeId: String = "", val campaigns: List<LocalCampaign> = emptyList(),
    val products: List<LocalProduct> = emptyList(), val plans: List<LocalPlan> = emptyList(),
    val brand: LocalBrand = LocalBrand()
) {
    val current get() = campaigns.firstOrNull { it.id == activeId }
    fun newDraft(seed: LocalCampaign = LocalCampaign()): WorkspaceData {
        val kept = campaigns.filter { it.hasContent || it.id != activeId }
        require(kept.size < 100) { "Delete an old draft before creating more." }
        val next = seed.copy(id = UUID.randomUUID().toString(), updated = System.currentTimeMillis(), aiHandoff = null)
        return copy(activeId = next.id, campaigns = kept + next)
    }
    fun openDraft(id: String): WorkspaceData {
        require(campaigns.any { it.id == id }) { "Draft unavailable." }
        return copy(activeId = id)
    }
}

/** Private, account-scoped workspace. Cloud saved posts remain unchanged; photos never sync implicitly. */
class LocalWorkspace(context: Context, uid: String) {
    private val app = context.applicationContext
    private val owner = java.security.MessageDigest.getInstance("SHA-256").digest(uid.toByteArray()).joinToString("") { "%02x".format(it) }
    private val prefs = app.getSharedPreferences("dukaan_workspace_$owner", Context.MODE_PRIVATE)
    private val media = File(app.filesDir, "workspace_media/$owner").apply { mkdirs() }
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(runCatching {
        json.decodeFromString<WorkspaceData>(prefs.getString("data", "").orEmpty())
    }.getOrElse { WorkspaceData() })
    val state = _state.asStateFlow()
    val active: LocalCampaign get() = _state.value.current ?: error("No active campaign")

    init { if (_state.value.current == null) newCampaign() }

    private fun persist(next: WorkspaceData) {
        prefs.edit().putString("data", json.encodeToString(WorkspaceData.serializer(), next)).apply()
        _state.value = next
    }

    fun updateActive(edit: (LocalCampaign) -> LocalCampaign) {
        val d = _state.value
        val next = edit(active).copy(updated = System.currentTimeMillis())
        persist(d.copy(campaigns = d.campaigns.map { if (it.id == next.id) next else it }))
    }
    fun newCampaign(seed: LocalCampaign = LocalCampaign()) {
        persist(_state.value.newDraft(seed))
    }
    fun open(id: String) {
        persist(_state.value.openDraft(id))
    }
    fun remove(id: String) {
        val d = _state.value
        val updated = d.copy(campaigns = d.campaigns.filterNot { it.id == id }, plans = d.plans.filterNot { it.campaignId == id })
        persist(updated)
        if (_state.value.current == null) newCampaign()
        pruneMedia()
    }
    fun duplicate(id: String) {
        val c = _state.value.campaigns.first { it.id == id }
        newCampaign(c.copy(shared = emptyList(), confirmed = emptyList()))
    }
    fun productFromCampaign(product: LocalProduct) {
        newCampaign(LocalCampaign(brief = listOf(product.name, product.description, product.variants,
            product.article.takeIf { it.isNotBlank() }?.let { "Article: $it" }.orEmpty(),
            product.retail.takeIf { it.isNotBlank() }?.let { "Retail price: $it" }.orEmpty(),
            product.wholesale.takeIf { it.isNotBlank() }?.let { "Wholesale price: $it" }.orEmpty()).filter { it.isNotBlank() }.joinToString("\n").take(1500),
            photos = product.photos.take(MAX_CAMPAIGN_PHOTOS)))
    }
    fun saveProduct(product: LocalProduct) {
        require(product.name.isNotBlank())
        val d = _state.value
        require(d.products.size < 100 || d.products.any { it.id == product.id }) { "Product library is full." }
        persist(d.copy(products = d.products.filterNot { it.id == product.id } + product))
    }
    fun deleteProduct(id: String) {
        val d = _state.value
        persist(d.copy(products = d.products.filterNot { it.id == id }))
        pruneMedia()
    }
    fun saveBrand(brand: LocalBrand) { persist(_state.value.copy(brand = brand)); pruneMedia() }
    fun savePlan(plan: LocalPlan) {
        require(plan.time > System.currentTimeMillis())
        val d = _state.value
        require(d.plans.size < 100) { "Remove an old reminder first." }
        persist(d.copy(plans = d.plans.filterNot { it.id == plan.id } + plan))
    }
    fun removePlan(id: String) { persist(_state.value.copy(plans = _state.value.plans.filterNot { it.id == id })) }
    fun saveBitmap(bitmap: Bitmap, png: Boolean = false): String {
        val id = UUID.randomUUID().toString() + if (png) ".png" else ".jpg"
        val file = File(media, id)
        try {
            file.outputStream().use { check(bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, it)) }
            return id
        } catch (e: Exception) { file.delete(); throw e }
    }
    fun mediaFile(id:String): File? = if(hasMedia(id)) File(media,id) else null
    fun hasMedia(id: String): Boolean = id.matches(Regex("[a-f0-9-]{36}\\.(jpg|png)")) && File(media,id).isFile
    fun bitmap(id: String): Bitmap? {
        if (!id.matches(Regex("[a-f0-9-]{36}\\.(jpg|png)"))) return null
        return BitmapFactory.decodeFile(File(media, id).absolutePath)
    }
    fun pruneMedia() {
        val d = _state.value
        val used = (d.campaigns.flatMap { it.photos + it.archivedOriginals } + d.products.flatMap { it.photos })
            .flatMap { listOf(it.original, it.edited) + it.variants.map { v -> v.path } }.toMutableSet()
        used.addAll(d.campaigns.flatMap { it.aiGallery }.map { it.path })
        used.add(d.brand.logo)
        media.listFiles()?.filter { it.name !in used && System.currentTimeMillis() - it.lastModified() > 60000 }?.forEach { it.delete() }
    }
    fun clear() {
        prefs.edit().clear().commit()
        check(!media.exists() || media.deleteRecursively())
        _state.value = WorkspaceData()
    }
}
