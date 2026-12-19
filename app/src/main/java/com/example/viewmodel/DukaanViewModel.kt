package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.MarketingAiService
import com.example.aiconnect.*
import com.example.local.*
import com.example.util.CampaignPhotoTools
import android.net.Uri
import com.example.data.CampaignRepository
import com.example.model.AiGenState
import com.example.model.BrandTone
import com.example.model.CampaignIdea
import com.example.model.CampaignType
import com.example.model.GeneratedCampaignDraft
import com.example.model.MarketingPlatform
import com.example.model.MarketingPost
import com.example.model.PostLanguage
import com.example.model.PosterTheme
import com.example.model.ShopProfile
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "DukaanViewModel"
private const val STOP_TIMEOUT_MILLIS = 5000L
data class BriefSuggestion(val campaignId: String, val original: String, val improved: String, val fromAi: Boolean)

class DukaanViewModel(
    private val repository: CampaignRepository,
    private val aiService: MarketingAiService?,
    val currentUserId: String,
    private val appContext: Context
) : ViewModel() {

    val shopProfileState: StateFlow<UiState<ShopProfile?>> = repository.observeShopProfile(currentUserId)
        .map<ShopProfile?, UiState<ShopProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing shop profile", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load shop profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val postsState: StateFlow<UiState<List<MarketingPost>>> = repository.observePosts(currentUserId)
        .map<List<MarketingPost>, UiState<List<MarketingPost>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing saved posts", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load saved campaigns"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _generationState = MutableStateFlow<AiGenState>(AiGenState.Idle)
    val generationState: StateFlow<AiGenState> = _generationState.asStateFlow()

    private val _ideasState = MutableStateFlow<UiState<List<CampaignIdea>>>(UiState.Success(emptyList()))
    val ideasState: StateFlow<UiState<List<CampaignIdea>>> = _ideasState.asStateFlow()

    private val _selectedDraft = MutableStateFlow<GeneratedCampaignDraft?>(null)
    val selectedDraft: StateFlow<GeneratedCampaignDraft?> = _selectedDraft.asStateFlow()

    private val _attachedBitmap = MutableStateFlow<Bitmap?>(null)
    val attachedBitmap: StateFlow<Bitmap?> = _attachedBitmap.asStateFlow()

    private val _drafts = MutableStateFlow<List<GeneratedCampaignDraft>>(emptyList())
    val drafts: StateFlow<List<GeneratedCampaignDraft>> = _drafts.asStateFlow()
    private val _draftBitmap = MutableStateFlow<Bitmap?>(null)
    val draftBitmap: StateFlow<Bitmap?> = _draftBitmap.asStateFlow()
    private val _generationNote = MutableStateFlow("")
    val generationNote: StateFlow<String> = _generationNote.asStateFlow()

    private var loadedSavedPostId: String? = null
    private val savedDetailsStore by lazy {
        SavedPostDetailsStore(File(appContext.filesDir, "campaign_photos/$currentUserId/details"))
    }
    private val _savedDetailsRevision = MutableStateFlow(0)
    val savedDetailsRevision = _savedDetailsRevision.asStateFlow()

    suspend fun readSavedPostDetails(postId: String): SavedPostDetails? =
        withContext(Dispatchers.IO) { savedDetailsStore.read(postId) }

    private fun localPhoto(postId: String): File {
        require(postId.matches(Regex("[A-Za-z0-9_-]+")))
        val dir = File(appContext.filesDir, "campaign_photos/${currentUserId}").apply { mkdirs() }
        return File(dir, "$postId.jpg")
    }

    fun selectGeneratedDraft(platform: MarketingPlatform) {
        val draft = _drafts.value.firstOrNull { it.platform == platform } ?: return
        editingGenerated = true
        _selectedDraft.value = draft
        _draftBitmap.value = generatedPhoto
        _generationState.value = AiGenState.Success(draft)
        if (workspace.active.results.any { it.platform == platform } && workspace.active.selectedPlatform != platform.name) {
            workspace.updateActive { it.copy(selectedPlatform = platform.name) }
        }
    }

    private var generatedPhoto: Bitmap? = null
    private var editingGenerated = false

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _isSavingPost = MutableStateFlow(false)
    val isSavingPost: StateFlow<Boolean> = _isSavingPost.asStateFlow()

    private val _actionMessage = MutableSharedFlow<String>()
    val actionMessage: SharedFlow<String> = _actionMessage.asSharedFlow()

    val workspace = LocalWorkspace(appContext, currentUserId)
    val workspaceState = workspace.state
    private val _photoState = MutableStateFlow<List<Bitmap>>(emptyList())
    val photoState = _photoState.asStateFlow()
    private val _photoByPath = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val photoByPath = _photoByPath.asStateFlow()
    private val _photoBusy = MutableStateFlow(false)
    val photoBusy = _photoBusy.asStateFlow()
    private val _assistantBusy = MutableStateFlow(false)
    val assistantBusy = _assistantBusy.asStateFlow()
    private val _briefSuggestion = MutableStateFlow<BriefSuggestion?>(null)
    val briefSuggestion = _briefSuggestion.asStateFlow()
    private val _briefError = MutableStateFlow("")
    val briefError = _briefError.asStateFlow()

    private val _aiConfig = MutableStateFlow(AiConnectConfig())
    val aiConfig = _aiConfig.asStateFlow()
    init {
        restoreWorkspace()
        viewModelScope.launch { runCatching { AiConnectConfig.fetch() }.onSuccess { _aiConfig.value = it } }
    }

    fun rememberAiHandoff(kind:String, prompt:String, field:ContentField?=null, target:MarketingPlatform?=null): Boolean {
        if (!_aiConfig.value.enabled || prompt.isBlank() || _photoBusy.value || _assistantBusy.value || _generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) return false
        val c=workspace.active
        val entry=AiHandoffState(kind,prompt,field?.name.orEmpty(),target?.name.orEmpty(),c.brief,c.offer,c.platforms,c.language.name,c.tone.name,c.type.name)
        workspace.updateActive { it.copy(aiHandoff=entry) }
        return true
    }

    /** Save raw input explicitly; review and apply are separate operations. */
    fun rememberAiImport(expectedId:String, raw:String, kind:String="content"): Boolean {
        if (workspace.active.id != expectedId || !_aiConfig.value.enabled || raw.isBlank() || raw.length>MAX_AI_IMPORT) return false
        workspace.updateActive { c -> c.copy(aiHistory=(listOf(AiImportRecord(raw,kind=kind))+c.aiHistory.filterNot { it.raw==raw && it.kind==kind }).take(5)) }
        return true
    }

    fun applyExternalBrief(expectedId:String, expectedBrief:String, value:String): Boolean {
        if (workspace.active.id!=expectedId || workspace.active.brief!=expectedBrief || !_aiConfig.value.enabled || value.isBlank() || value.length>1500 || _photoBusy.value || _assistantBusy.value) { notifyMessage("Brief changed or is invalid. Reopen and review."); return false }
        editForm { it.copy(brief=value.trim(),aiHandoff=null) }
        notifyMessage("Imported brief applied. Verify product facts and offers."); return true
    }

    fun applyExternalContent(expected:LocalCampaign, drafts:List<GeneratedCampaignDraft>):Boolean {
        val current=workspace.active
        if (!_aiConfig.value.enabled || current.id!=expected.id || current.brief!=expected.brief || current.offer!=expected.offer || current.platforms!=expected.platforms || current.type!=expected.type || current.language!=expected.language || current.tone!=expected.tone || current.results!=expected.results || _photoBusy.value || _assistantBusy.value || _generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) {
            notifyMessage("Campaign changed. Reopen AI Connect and review again."); return false
        }
        if (drafts.isEmpty() || drafts.distinctBy { it.platform }.size!=drafts.size || drafts.any { !AiConnect.valid(it) || it.platform !in AiConnect.platforms(current) }) { notifyMessage("Complete a valid headline and caption for each imported platform."); return false }
        val revised=drafts.map { it.copy(offerBadge=current.offer.take(30),language=current.language,campaignType=current.type,posterTheme=PosterTheme.entries.firstOrNull { theme -> theme.label==workspace.state.value.brand.accent } ?: it.posterTheme,externalSource="AI Connect") }
        val merged=(current.results.filterNot { old -> revised.any { it.platform==old.platform } } + revised).filter { it.platform in AiConnect.platforms(current) }.sortedBy { it.platform.ordinal }
        workspace.updateActive { it.copy(results=merged,shared=emptyList(),confirmed=emptyList(),wizardStep=5,selectedPlatform=revised.first().platform.name,aiHandoff=null) }
        restoreWorkspace(); notifyMessage("${revised.size} imported campaign(s) ready. Review before sharing."); return true
    }

    /** Import to separate gallery; no automatic replacement or external uploads. */
    fun importAiPhotos(uris:List<Uri>, expectedId:String=workspace.active.id) {
        if (!_aiConfig.value.enabled || _photoBusy.value || workspace.active.id!=expectedId || _generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) { notifyMessage("Wait or open the correct campaign first."); return }
        val initial=workspace.active.aiGallery
        val remaining=MAX_AI_GALLERY-initial.size
        if(remaining<=0) { notifyMessage("AI gallery is full (36 photos). Use or remove imported photos first."); return }
        _photoBusy.value=true
        viewModelScope.launch {
            try {
                val added=withContext(Dispatchers.IO) {
                    val known=initial.map { it.hash }.toMutableSet()
                    uris.take(remaining).mapNotNull { uri ->
                        if (uri.scheme!="content") return@mapNotNull null
                        val bitmap=CampaignPhotoTools.read(appContext,uri) ?: return@mapNotNull null
                        try {
                            // Hash a normalized pixel representation, not a public URI or file name.
                            val digest=java.security.MessageDigest.getInstance("SHA-256")
                            val row=IntArray(bitmap.width)
                            digest.update("${bitmap.width}x${bitmap.height}".toByteArray())
                            val bytes=java.nio.ByteBuffer.allocate(bitmap.width*4)
                            for(y in 0 until bitmap.height) { bitmap.getPixels(row,0,bitmap.width,0,y,bitmap.width,1); bytes.clear(); row.forEach { bytes.putInt(it) }; digest.update(bytes.array()) }
                            val hash=digest.digest().joinToString("") { "%02x".format(it) }
                            if(!known.add(hash)) null else AiGalleryPhoto(workspace.saveBitmap(bitmap,png=true),hash)
                        } finally { bitmap.recycle() }
                    }
                }
                if(workspace.active.id==expectedId && added.isNotEmpty()) workspace.updateActive { it.copy(aiGallery=(it.aiGallery+added).take(MAX_AI_GALLERY),wizardStep=2) }
                notifyMessage(if(added.isEmpty()) "No new valid photos imported (duplicates or unreadable files)." else "${added.size} photo(s) imported. Originals unchanged; select photos in AI Gallery.")
            } catch(e:CancellationException) { throw e } catch(_:Exception) { notifyMessage("Could not import images. Check storage and try again.") } finally { _photoBusy.value=false }
        }
    }
    fun applyAiPhotos(expectedId:String, paths:List<String>):Boolean {
        if (!_aiConfig.value.enabled || workspace.active.id!=expectedId || _photoBusy.value || _generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) return false
        return runCatching {
            require(paths.all { workspace.hasMedia(it) }) { "A photo is unavailable. No selection changed." }
            val next=workspace.active.selectAiPhotos(paths)
            editForm { next.copy(wizardStep=2) }; refreshPhotos(); notifyMessage("${paths.size} photos selected. Original and unused photos are preserved."); true
        }.getOrElse { notifyMessage(it.message ?: "Select up to six photos."); false }
    }
    fun removeAiGalleryPhoto(expectedId:String,path:String) {
        if(workspace.active.id!=expectedId || _photoBusy.value || !_aiConfig.value.enabled) return
        if(workspace.active.photos.any { it.current==path }) { notifyMessage("Remove or replace the selected campaign photo first."); return }
        workspace.updateActive { it.copy(aiGallery=it.aiGallery.filterNot { photo -> photo.path==path }) }
        workspace.pruneMedia(); notifyMessage("Imported photo removed from gallery.")
    }


    private fun refreshPhotos() {
        val refs = workspace.active.photos
        val decoded = refs.map { it.current }.distinct().mapNotNull { path ->
            (_photoByPath.value[path] ?: workspace.bitmap(path))?.let { path to it }
        }.toMap()
        _photoByPath.value = decoded
        val list = refs.mapNotNull { decoded[it.current] }
        _photoState.value = list
        _attachedBitmap.value = CampaignPhotoTools.collage(list)
        if (editingGenerated) {
            generatedPhoto = _attachedBitmap.value
            _draftBitmap.value = generatedPhoto
        }
    }

    fun restoreWorkspace() {
        _briefSuggestion.value = null
        _briefError.value = ""
        val local = workspace.active
        _drafts.value = local.results
        editingGenerated = true
        refreshPhotos()
        _selectedDraft.value = local.selectedResult
        _generationState.value = local.selectedResult?.let { AiGenState.Success(it) } ?: AiGenState.Idle
        _generationNote.value = ""
    }

    fun setWizardStep(step: Int) {
        val active = workspace.active
        val valid = step.coerceIn(1, if (active.results.isEmpty()) 4 else 5)
        if (active.wizardStep != valid) workspace.updateActive { it.copy(wizardStep = valid) }
    }

    fun editForm(edit: (LocalCampaign) -> LocalCampaign) {
        if (_generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) return
        val old = workspace.active
        val next = edit(old)
        if (next == old) return
        workspace.updateActive { next.invalidateResults() }
        _drafts.value = emptyList()
        _selectedDraft.value = null
        _generationState.value = AiGenState.Idle
        _generationNote.value = ""
    }

    suspend fun prepareProductPhoto(bitmap: Bitmap): LocalPhoto = withContext(Dispatchers.IO) {
        val original = workspace.saveBitmap(bitmap)
        val cutout = if (com.example.BuildConfig.OFFLINE_PREVIEW) null else try {
            kotlinx.coroutines.withTimeoutOrNull(8000) { CampaignPhotoTools.removeBackground(bitmap) }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        val subject = cutout ?: bitmap
        val options = listOf(
            Triple("Enhanced original", 0, 0),
            Triple(if(cutout != null) "AI white studio" else "White frame", 0xfffafafa.toInt(), 800),
            Triple(if(cutout != null) "AI warm studio" else "Warm frame", 0xfff2e4d2.toInt(), 800),
            Triple(if(cutout != null) "AI indigo studio" else "Indigo frame", 0xff202952.toInt(), 800),
            Triple("Portrait story", 0xffe8eaf6.toInt(), 1000),
            Triple("Landscape banner", 0xffe0f2f1.toInt(), 520)
        )
        try {
            val variants=options.map { (label,color,height) ->
                val image = if(height==0) CampaignPhotoTools.enhance(bitmap, 6f, 1.06f)
                            else CampaignPhotoTools.framed(subject,color,800,height)
                try { LocalVariant(label,workspace.saveBitmap(image)) } finally { image.recycle() }
            }
            LocalPhoto(original, variants=variants)
        } finally { if(cutout != null && cutout !== bitmap) cutout.recycle() }
    }

    fun useVariant(index: Int, variant: LocalVariant): Boolean {
        if (_photoBusy.value || index !in workspace.active.photos.indices || variant !in workspace.active.photos[index].variants || !workspace.hasMedia(variant.path)) { notifyMessage("Design unavailable. Retry or select a different design."); return false }
        editForm { c -> c.copy(photos=c.photos.mapIndexed { i,p -> if(i==index) p.copy(edited=variant.path) else p },shared=emptyList(),confirmed=emptyList()) }
        refreshPhotos(); notifyMessage("Photo design selected."); return true
    }

    fun addVariantToCampaign(index: Int, variant: LocalVariant) {
        val source=workspace.active.photos.getOrNull(index) ?: return
        if (_photoBusy.value || variant !in source.variants) return
        if(workspace.active.photos.size>=MAX_CAMPAIGN_PHOTOS){notifyMessage("Campaign has six photos. Remove one first.");return}
        if(workspace.active.photos.any { it.current==variant.path }){notifyMessage("This design is already selected.");return}
        editForm { c->c.copy(photos=c.photos+source.copy(edited=variant.path),shared=emptyList(),confirmed=emptyList()) }
        refreshPhotos();notifyMessage("Design added to campaign.")
    }

    fun useAllDesigns(index: Int): Boolean {
        if (_photoBusy.value || _generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) {
            notifyMessage("Wait for the current task."); return false
        }
        return runCatching {
            val next = workspace.active.withAllDesigns(index)
            require(next.photos.all { workspace.hasMedia(it.current) }) { "A design file is missing; no photos were changed." }
            editForm { next }
            refreshPhotos(); notifyMessage("All designs selected. Your original photo is preserved.")
            true
        }.getOrElse { notifyMessage(it.message ?: "Could not select designs."); false }
    }
    fun addPhotos(uris: List<Uri>) {
        if (_photoBusy.value) return
        val campaignId = workspace.active.id
        val remaining = MAX_CAMPAIGN_PHOTOS - workspace.active.photos.size
        if (remaining <= 0) { notifyMessage("You can add up to six photos."); return }
        _photoBusy.value = true
        viewModelScope.launch {
            try {
                val added = withContext(Dispatchers.IO) {
                    uris.take(remaining).mapNotNull { uri ->
                        CampaignPhotoTools.read(appContext, uri)?.let { photo ->
                            try { prepareProductPhoto(photo) } finally { photo.recycle() }
                        }
                    }
                }
                if (workspace.active.id == campaignId && added.isNotEmpty()) {
                    editForm { it.copy(photos = (it.photos + added).take(MAX_CAMPAIGN_PHOTOS), shared = emptyList(), confirmed = emptyList()) }
                    refreshPhotos()
                }
                notifyMessage(if (added.size == uris.size) "${added.size} photo(s) added — six design options each." else "${added.size} photo(s) added; remaining images could not be loaded or exceeded the limit.")
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { notifyMessage("Could not add photos. Check available storage.") }
            finally { _photoBusy.value = false }
        }
    }
    fun addCameraPhoto(bitmap: Bitmap) {
        if (_photoBusy.value || workspace.active.photos.size >= MAX_CAMPAIGN_PHOTOS) { notifyMessage("Photo limit reached."); return }
        _photoBusy.value = true
        val id = workspace.active.id
        viewModelScope.launch {
            try {
                val photo = withContext(Dispatchers.IO) { prepareProductPhoto(bitmap) }
                if (workspace.active.id == id) {
                    editForm { it.copy(photos = it.photos + photo, shared = emptyList(), confirmed = emptyList()) }
                    refreshPhotos()
                    notifyMessage("Camera photo added — six design options ready.")
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { notifyMessage("Could not save camera photo.") }
            finally { _photoBusy.value = false }
        }
    }
    fun removePhoto(index: Int) {
        if (_photoBusy.value || index !in workspace.active.photos.indices) return
        editForm { c -> c.copy(photos = c.photos.filterIndexed { i, _ -> i != index }, shared = emptyList(), confirmed = emptyList()) }
        refreshPhotos(); workspace.pruneMedia(); notifyMessage("Photo removed.")
    }
    fun makeCover(index: Int) {
        if (index !in workspace.active.photos.indices) return
        editForm { c -> c.copy(photos = listOf(c.photos[index]) + c.photos.filterIndexed { i, _ -> i != index }, shared = emptyList(), confirmed = emptyList()) }
        refreshPhotos(); notifyMessage("Cover photo updated.")
    }
    fun applyPhoto(index: Int, edited: Bitmap?, onComplete: (Boolean) -> Unit = {}) {
        if (_photoBusy.value || index !in workspace.active.photos.indices) { onComplete(false); return }
        val campaignId = workspace.active.id
        val previous = workspace.active.photos[index]
        _photoBusy.value = true
        viewModelScope.launch {
            var saved = false
            try {
                val path = if (edited == null) "" else withContext(Dispatchers.IO) { workspace.saveBitmap(edited, png = true) }
                if (workspace.active.id == campaignId && workspace.active.photos.getOrNull(index) == previous) {
                    editForm { c -> c.copy(photos = c.photos.mapIndexed { i, photo -> if (i == index) photo.copy(edited = path) else photo }, shared = emptyList(), confirmed = emptyList()) }
                    refreshPhotos(); workspace.pruneMedia(); notifyMessage(if (edited == null) "Original restored." else "Photo updated.")
                    saved = true
                } else notifyMessage("Photo changed; reopen the editor and retry.")
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { notifyMessage("Could not save edited photo.") }
            finally { _photoBusy.value = false; onComplete(saved) }
        }
    }
    fun newLocalCampaign(): Boolean {
        if (_photoBusy.value || _assistantBusy.value || _generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) { notifyMessage("Wait for the current task."); return false }
        return runCatching {
            val profile = (shopProfileState.value as? UiState.Success)?.data
            workspace.newCampaign(LocalCampaign(language = PostLanguage.fromLabel(profile?.preferredLanguage), tone = BrandTone.fromLabel(profile?.brandTone)))
            restoreWorkspace()
            notifyMessage("New campaign ready.")
            true
        }.getOrElse { notifyMessage(it.message ?: "Cannot create a draft."); false }
    }
    fun openLocalCampaign(id: String): Boolean {
        if (_photoBusy.value || _assistantBusy.value || _generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) { notifyMessage("Wait for the current task."); return false }
        return runCatching { workspace.open(id); restoreWorkspace(); notifyMessage("Draft resumed."); true }.getOrElse { notifyMessage("Draft unavailable."); false }
    }
    fun useLocalProduct(product: LocalProduct): Boolean {
        if (_photoBusy.value || _assistantBusy.value || _generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) { notifyMessage("Wait for the current task."); return false }
        return runCatching { workspace.productFromCampaign(product); restoreWorkspace(); true }.getOrElse { notifyMessage("Could not use product."); false }
    }
    fun selectedExportPhotos(): List<Bitmap> = if (editingGenerated) _photoState.value else listOfNotNull(_draftBitmap.value)
    fun saveLocalDraft() {
        if (!workspace.active.hasContent) { notifyMessage("Add product information or photos first."); return }
        workspace.updateActive { it }; notifyMessage("Draft saved on this device.")
    }
    fun formatBriefLocally(brief: String) {
        if (_assistantBusy.value || brief.isBlank()) return
        val lines = brief.trim().lineSequence().filter { it.isNotBlank() }.map { it.trim() }.toList()
        val formatted = lines.joinToString("\n") { if (it.startsWith("• ")) it else "• $it" }
        _briefSuggestion.value = BriefSuggestion(workspace.active.id, brief, if (formatted.length <= 1500) formatted else brief, false)
        _briefError.value = ""
    }

    fun dismissBriefSuggestion() { _briefSuggestion.value = null }
    fun acceptBriefSuggestion() {
        val suggestion = _briefSuggestion.value ?: return
        if (workspace.active.id == suggestion.campaignId && workspace.active.brief == suggestion.original) {
            editForm { it.copy(brief = suggestion.improved) }
            notifyMessage(if (suggestion.fromAi) "AI suggestion applied. Check facts and offers." else "Local formatting applied.")
        } else notifyMessage("Brief changed. Try again.")
        dismissBriefSuggestion()
    }

    fun improveBrief(brief: String) {
        if (_assistantBusy.value || brief.isBlank()) return
        val service = aiService ?: run { formatBriefLocally(brief); return }
        val id = workspace.active.id
        _briefError.value = ""
        _assistantBusy.value = true
        viewModelScope.launch {
            try {
                val result = service.organizeBrief(brief)
                if (workspace.active.id == id && workspace.active.brief == brief) {
                    _briefSuggestion.value = BriefSuggestion(id, brief, result, true)
                }
            } catch (e: TimeoutCancellationException) {
                _briefError.value = "AI request timed out. Retry or use local formatting."
            } catch (e: CancellationException) { throw e }
              catch (e: Exception) {
                val msg = e.message.orEmpty().lowercase()
                _briefError.value = when {
                    e is com.google.firebase.ai.type.QuotaExceededException -> "AI usage limit reached. Retry later or format locally."
                    e is com.google.firebase.ai.type.RequestTimeoutException -> "AI request timed out. Retry or format locally."
                    "app check" in msg || "403" in msg || "401" in msg || "permission" in msg -> "AI access could not be verified. Owner: check AI connection in Plans. You can format locally."
                    e is IllegalArgumentException -> "AI response could not be verified against your original details. Nothing changed. Retry or format locally."
                    else -> "AI connection unavailable. Check internet and retry, or format locally."
                }
            }
            finally { _assistantBusy.value = false }
        }
    }
    fun setAttachedBitmap(bitmap: Bitmap?) {
        _attachedBitmap.value = bitmap
    }

    fun generateCampaign(
        brief: String,
        confirmedOffer: String,
        platforms: List<MarketingPlatform>,
        campaignType: CampaignType,
        language: PostLanguage,
        tone: BrandTone
    ) {
        if (_generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) return
        if (platforms.isEmpty()) {
            _generationState.value = AiGenState.Error("Select at least one platform.")
            return
        }
        if (brief.length > 1500) {
            _generationState.value = AiGenState.Error("Keep product details to 1,500 characters.")
            return
        }
        if (brief.isBlank() && confirmedOffer.isBlank() && _attachedBitmap.value == null) {
            _generationState.value = AiGenState.Error("Enter an offer or attach a product photo first.")
            return
        }
        val profile = (shopProfileState.value as? UiState.Success)?.data
        val photo = _attachedBitmap.value
        _generationState.value = AiGenState.Loading
        _generationNote.value = ""
        _drafts.value = emptyList()
        _selectedDraft.value = null
        _draftBitmap.value = null
        generatedPhoto = photo
        val localId = workspace.active.id
        editingGenerated = true
        viewModelScope.launch {
            _generationNote.value = "Creating ${platforms.distinct().size} selected campaign drafts together…"
            try {
                val result = aiService?.generateCampaigns(
                    brief = listOf(brief, confirmedOffer.takeIf { it.isNotBlank() }?.let { "Confirmed offer (use exactly): $it" }.orEmpty()).filter { it.isNotBlank() }.joinToString("\n"),
                    shopProfile = profile, platforms = platforms,
                    campaignType = campaignType, language = language, tone = tone, productBitmap = photo,
                    onStreamProgress = { chars -> _generationState.value = AiGenState.Streaming(chars) }
                ) ?: platforms.distinct().map { platform -> GeneratedCampaignDraft(
                    title = brief.lineSequence().firstOrNull { it.isNotBlank() }?.take(80) ?: "Product spotlight",
                    offerBadge = confirmedOffer, caption = listOf(brief, confirmedOffer).filter { it.isNotBlank() }.joinToString("\n"),
                    callToAction = "Contact the shop for details.", hashtags = emptyList(), marketingTip = "Offline preview template — not Gemini-generated.",
                    platform = platform, campaignType = campaignType, language = language) }
                _drafts.value = result.map { it.copy(offerBadge = confirmedOffer.trim().take(30), posterTheme = PosterTheme.entries.firstOrNull { theme -> theme.label == workspace.state.value.brand.accent } ?: it.posterTheme) }
                if (workspace.active.id == localId) workspace.updateActive { it.copy(results = _drafts.value, shared = emptyList(), confirmed = emptyList(), wizardStep = if (_drafts.value.isEmpty()) 4 else 5, selectedPlatform = _drafts.value.firstOrNull()?.platform?.name.orEmpty()) }
                val first = _drafts.value.firstOrNull()
                if (first == null) {
                    _generationState.value = AiGenState.Error("No suitable campaign was returned. Try a clear, lawful product brief.")
                    _generationNote.value = ""
                } else {
                    selectGeneratedDraft(first.platform)
                    val missing = platforms.distinct().filter { platform -> result.none { it.platform == platform } }
                    _generationNote.value = if (missing.isEmpty()) "" else "Not generated: ${missing.joinToString { it.label }}. Other drafts are ready."
                }
            } catch (e: TimeoutCancellationException) {
                _generationState.value = AiGenState.Error("Generation timed out. Try fewer platforms or retry.")
                _generationNote.value = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Campaign batch failed: ${e.javaClass.simpleName}")
                _generationState.value = AiGenState.Error("Could not generate campaigns. Check your connection and try again.")
                _generationNote.value = ""
            }
        }
    }

    fun sparkWeeklyIdeas() {
        viewModelScope.launch {
            _ideasState.value = UiState.Loading
            try {
                val ideas = aiService?.generateQuickIdeas() ?: listOf(CampaignIdea("New arrival spotlight", CampaignType.PRODUCT_SPOTLIGHT, MarketingPlatform.WHATSAPP, "Show a new product and its verified offer."))
                _ideasState.value = UiState.Success(ideas)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Ideas generation timed out", e)
                _ideasState.value = UiState.Error("Ideas request timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Ideas generation failed: ${e.javaClass.simpleName}")
                _ideasState.value = UiState.Error("Could not generate ideas. Check connection or AI setup and try again.")
            }
        }
    }

    fun updateCurrentDraft(
        title: String = _selectedDraft.value?.title.orEmpty(),
        offerBadge: String = _selectedDraft.value?.offerBadge.orEmpty(),
        caption: String = _selectedDraft.value?.caption.orEmpty(),
        callToAction: String = _selectedDraft.value?.callToAction.orEmpty(),
        posterTheme: PosterTheme = _selectedDraft.value?.posterTheme ?: PosterTheme.TERRACOTTA
    ) {
        val current = _selectedDraft.value ?: return
        val updated = current.copy(
            title = title,
            offerBadge = offerBadge,
            caption = caption,
            callToAction = callToAction,
            posterTheme = posterTheme
        )
        _selectedDraft.value = updated
        if (editingGenerated) {
            _drafts.value = _drafts.value.map { if (it.platform == updated.platform) updated else it }
            workspace.updateActive { it.copy(results = _drafts.value, shared = emptyList(), confirmed = emptyList()) }
            if (_generationState.value is AiGenState.Success) _generationState.value = AiGenState.Success(updated)
        }
    }

    fun loadPostIntoPoster(post: MarketingPost) {
        if (_generationState.value is AiGenState.Loading || _generationState.value is AiGenState.Streaming) return
        editingGenerated = false
        loadedSavedPostId = post.id
        _draftBitmap.value = null
        val photo = runCatching { BitmapFactory.decodeFile(localPhoto(post.id).absolutePath) }.getOrNull()
        _draftBitmap.value = photo
        val loaded = GeneratedCampaignDraft(
            title = post.title,
            offerBadge = post.offerBadge,
            caption = post.caption,
            callToAction = post.callToAction,
            hashtags = post.hashtags,
            marketingTip = "Loaded from saved library.",
            platform = MarketingPlatform.fromRaw(post.platform),
            campaignType = CampaignType.fromRaw(post.campaignType),
            language = PostLanguage.fromLabel(post.language),
            posterTheme = PosterTheme.fromRaw(post.posterTheme)
        )
        _selectedDraft.value = loaded
        viewModelScope.launch {
            val details = readSavedPostDetails(post.id)
            if (!editingGenerated && loadedSavedPostId == post.id && _selectedDraft.value == loaded && details != null) {
                _selectedDraft.value = details.applyTo(loaded)
            }
        }
    }

    fun saveDraftToLibrary(draft: GeneratedCampaignDraft) {
        if (_isSavingPost.value) return
        val profile = (shopProfileState.value as? UiState.Success)?.data
        val photo = if (editingGenerated) generatedPhoto else _draftBitmap.value
        _isSavingPost.value = true
        viewModelScope.launch {
            val post = MarketingPost(
                userId = currentUserId,
                title = draft.title,
                platform = draft.platform.name,
                campaignType = draft.campaignType.name,
                language = draft.language.label,
                offerBadge = draft.offerBadge,
                caption = draft.caption,
                callToAction = draft.callToAction,
                hashtags = draft.hashtags,
                posterTheme = draft.posterTheme.name,
                shopNameSnapshot = profile?.shopName.orEmpty(),
                favorite = false
            )
            val result = repository.savePost(post)
            if (result.isSuccess) {
                val (photoSaved, detailsSaved) = withContext(Dispatchers.IO) {
                    val id = result.getOrThrow()
                    val saved = photo == null || runCatching {
                        localPhoto(id).outputStream().use {
                            check(photo.compress(Bitmap.CompressFormat.JPEG, 94, it))
                        }
                    }.isSuccess
                    val details = runCatching { savedDetailsStore.save(id, SavedPostDetails.from(draft)) }.isSuccess
                    saved to details
                }
                _savedDetailsRevision.value++
                _isSavingPost.value = false
                _actionMessage.emit(when {
                    !photoSaved && !detailsSaved -> "Campaign text saved, but local photo and extra AI content could not be saved. Your draft remains."
                    !detailsSaved -> "Campaign saved, but extra AI content could not be saved locally. Your draft remains."
                    !photoSaved -> "Text saved, but photo could not be saved on this device."
                    else -> "Campaign saved. Photos and extra AI content stay on this device."
                })
            } else {
                _isSavingPost.value = false
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Failed to save campaign.")
            }
        }
    }

    fun toggleFavorite(post: MarketingPost) {
        viewModelScope.launch {
            val result = repository.toggleFavorite(post.id, !post.favorite)
            if (result.isFailure) {
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Could not update favorite.")
            } else { _actionMessage.emit(if (post.favorite) "Removed from favourites." else "Added to favourites.") }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            val result = repository.deletePost(postId)
            if (result.isSuccess) {
                val localDeleted = withContext(Dispatchers.IO) {
                    runCatching {
                        val photo = localPhoto(postId)
                        check(!photo.exists() || photo.delete())
                        savedDetailsStore.delete(postId)
                    }.isSuccess
                }
                _savedDetailsRevision.value++
                _actionMessage.emit(if (localDeleted) "Campaign deleted." else "Cloud campaign deleted, but local files could not all be removed.")
            } else {
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Failed to delete campaign.")
            }
        }
    }

    fun saveShopProfile(profile: ShopProfile, onSaved: () -> Unit = {}) {
        if (_isSavingProfile.value) return
        _isSavingProfile.value = true
        viewModelScope.launch {
            val result = repository.saveShopProfile(profile)
            _isSavingProfile.value = false
            if (result.isSuccess) {
                onSaved()
                _actionMessage.emit("Shop profile saved successfully!")
            } else {
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Failed to save shop profile.")
            }
        }
    }

    suspend fun deleteOwnedAccountData() {
        check(!_isSavingPost.value && !_isSavingProfile.value && !_photoBusy.value && !_assistantBusy.value && _generationState.value !is AiGenState.Loading && _generationState.value !is AiGenState.Streaming) { "Wait for your current task to finish." }
        repository.deleteOwnedAccountData(currentUserId)
        withContext(Dispatchers.IO) {
            val directory = File(appContext.filesDir, "campaign_photos/$currentUserId")
            check(!directory.exists() || directory.deleteRecursively()) { "Could not remove local saved photos." }
            com.example.local.PostReminder.cancelAll(appContext, currentUserId)
            workspace.clear()
        }
        _drafts.value = emptyList()
        _selectedDraft.value = null
        _draftBitmap.value = null
        _attachedBitmap.value = null
        generatedPhoto = null
        _generationState.value = AiGenState.Idle
    }

    suspend fun reportAiContent(draft: GeneratedCampaignDraft, reason: String): Boolean =
        submitReport(draft.platform.name, reason, listOf(draft.title, draft.caption, draft.callToAction).joinToString("\n"))

    suspend fun reportIdea(idea: CampaignIdea, reason: String): Boolean =
        submitReport(idea.platform.name, reason, idea.title + "\n" + idea.promptSummary)

    private suspend fun submitReport(platform: String, reason: String, text: String): Boolean {
        return try {
            repository.submitContentReport(platform, reason, text)
            _actionMessage.emit("Report sent for review. Thank you.")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _actionMessage.emit("Report could not be sent. Please try again.")
            false
        }
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch {
            _actionMessage.emit(message)
        }
    }
}

