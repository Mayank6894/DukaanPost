package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.MarketingAiService
import com.example.data.DukaanRepository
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

class DukaanViewModel(
    private val repository: DukaanRepository,
    private val aiService: MarketingAiService,
    private val currentUserId: String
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

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _isSavingPost = MutableStateFlow(false)
    val isSavingPost: StateFlow<Boolean> = _isSavingPost.asStateFlow()

    private val _actionMessage = MutableSharedFlow<String>()
    val actionMessage: SharedFlow<String> = _actionMessage.asSharedFlow()

    fun setAttachedBitmap(bitmap: Bitmap?) {
        _attachedBitmap.value = bitmap
    }

    fun generateCampaign(
        brief: String,
        platform: MarketingPlatform,
        campaignType: CampaignType,
        language: PostLanguage,
        tone: BrandTone
    ) {
        if (brief.isBlank() && _attachedBitmap.value == null) {
            _generationState.value = AiGenState.Error("Enter an offer or attach a product photo first.")
            return
        }
        val profile = (shopProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            _generationState.value = AiGenState.Loading
            try {
                val draft = aiService.generateCampaign(
                    brief = brief,
                    shopProfile = profile,
                    platform = platform,
                    campaignType = campaignType,
                    language = language,
                    tone = tone,
                    productBitmap = _attachedBitmap.value,
                    onStreamProgress = { chars ->
                        _generationState.value = AiGenState.Streaming(chars)
                    }
                )
                _selectedDraft.value = draft
                _generationState.value = AiGenState.Success(draft)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Campaign generation timed out", e)
                _generationState.value = AiGenState.Error("Generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Campaign generation failed", e)
                _generationState.value = AiGenState.Error(e.localizedMessage ?: "Failed to generate campaign.")
            }
        }
    }

    fun sparkWeeklyIdeas() {
        val profile = (shopProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            _ideasState.value = UiState.Loading
            try {
                val ideas = aiService.generateQuickIdeas(profile)
                _ideasState.value = UiState.Success(ideas)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Ideas generation timed out", e)
                _ideasState.value = UiState.Error("Ideas request timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Ideas generation failed", e)
                _ideasState.value = UiState.Error(e.localizedMessage ?: "Could not generate ideas.")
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
        if (_generationState.value is AiGenState.Success) {
            _generationState.value = AiGenState.Success(updated)
        }
    }

    fun loadPostIntoPoster(post: MarketingPost) {
        _selectedDraft.value = GeneratedCampaignDraft(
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
    }

    fun saveDraftToLibrary(draft: GeneratedCampaignDraft) {
        val profile = (shopProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            _isSavingPost.value = true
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
            _isSavingPost.value = false
            if (result.isSuccess) {
                _actionMessage.emit("Campaign saved to your library!")
            } else {
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Failed to save campaign.")
            }
        }
    }

    fun toggleFavorite(post: MarketingPost) {
        viewModelScope.launch {
            val result = repository.toggleFavorite(post.id, !post.favorite)
            if (result.isFailure) {
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Could not update favorite.")
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            val result = repository.deletePost(postId)
            if (result.isSuccess) {
                _actionMessage.emit("Campaign deleted.")
            } else {
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Failed to delete campaign.")
            }
        }
    }

    fun saveShopProfile(profile: ShopProfile) {
        viewModelScope.launch {
            _isSavingProfile.value = true
            val result = repository.saveShopProfile(profile)
            _isSavingProfile.value = false
            if (result.isSuccess) {
                _actionMessage.emit("Shop profile updated!")
            } else {
                _actionMessage.emit(result.exceptionOrNull()?.localizedMessage ?: "Failed to save shop profile.")
            }
        }
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch {
            _actionMessage.emit(message)
        }
    }
}
