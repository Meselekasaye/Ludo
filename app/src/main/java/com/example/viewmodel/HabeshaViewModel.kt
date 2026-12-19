package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HabeshaAiService
import com.example.data.HabeshaRepository
import com.example.localization.AppLanguage
import com.example.models.ChatMessage
import com.example.models.MatchThread
import com.example.models.PremiumPlan
import com.example.models.PremiumRequest
import com.example.models.Swipe
import com.example.models.SwipeAction
import com.example.models.UserAccount
import com.example.models.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AppEvent {
    data class Toast(val message: String) : AppEvent
    data class MatchCreated(val match: MatchThread, val partnerProfile: UserProfile) : AppEvent
}

data class DiscoveryFilter(
    val city: String = "",
    val gender: String = "everyone"
)

sealed interface AiIcebreakerState {
    data object Idle : AiIcebreakerState
    data object Loading : AiIcebreakerState
    data class Success(val suggestions: List<String>) : AiIcebreakerState
    data class Error(val message: String) : AiIcebreakerState
}

@OptIn(ExperimentalCoroutinesApi::class)
class HabeshaViewModel(
    private val repository: HabeshaRepository,
    val currentUserId: String,
    private val aiService: HabeshaAiService = HabeshaAiService()
) : ViewModel() {

    private val _events = MutableSharedFlow<AppEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AppEvent> = _events.asSharedFlow()

    private val _isAdmin = MutableStateFlow(repository.isCurrentUserAdmin())
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _filter = MutableStateFlow(DiscoveryFilter())
    val filter: StateFlow<DiscoveryFilter> = _filter.asStateFlow()

    private val _activeMatch = MutableStateFlow<MatchThread?>(null)
    val activeMatch: StateFlow<MatchThread?> = _activeMatch.asStateFlow()

    private val _activePartnerProfile = MutableStateFlow<UserProfile?>(null)
    val activePartnerProfile: StateFlow<UserProfile?> = _activePartnerProfile.asStateFlow()

    private val _isGeneratingBio = MutableStateFlow(false)
    val isGeneratingBio: StateFlow<Boolean> = _isGeneratingBio.asStateFlow()

    private val _icebreakersState = MutableStateFlow<AiIcebreakerState>(AiIcebreakerState.Idle)
    val icebreakersState: StateFlow<AiIcebreakerState> = _icebreakersState.asStateFlow()

    // Pagination window limits (grow incrementally on demand)
    private val _discoveryLimit = MutableStateFlow(DISCOVERY_PAGE_SIZE)
    private val _matchesLimit = MutableStateFlow(MATCHES_PAGE_SIZE)
    private val _messagesLimit = MutableStateFlow(MESSAGES_PAGE_SIZE)
    private val _adminUsersLimit = MutableStateFlow(ADMIN_PAGE_SIZE)
    private val _adminRequestsLimit = MutableStateFlow(ADMIN_PAGE_SIZE)

    private val _adminPendingOnly = MutableStateFlow(true)
    val adminPendingOnly: StateFlow<Boolean> = _adminPendingOnly.asStateFlow()

    private val _hasMoreProfiles = MutableStateFlow(false)
    val hasMoreProfiles: StateFlow<Boolean> = _hasMoreProfiles.asStateFlow()

    private val _hasMoreMatches = MutableStateFlow(false)
    val hasMoreMatches: StateFlow<Boolean> = _hasMoreMatches.asStateFlow()

    private val _hasMoreMessages = MutableStateFlow(false)
    val hasMoreMessages: StateFlow<Boolean> = _hasMoreMessages.asStateFlow()

    private val _hasMoreAdminUsers = MutableStateFlow(false)
    val hasMoreAdminUsers: StateFlow<Boolean> = _hasMoreAdminUsers.asStateFlow()

    private val _hasMoreAdminRequests = MutableStateFlow(false)
    val hasMoreAdminRequests: StateFlow<Boolean> = _hasMoreAdminRequests.asStateFlow()

    private var expiryCheckedForSession = false
    private var cachedPassedSwipes: List<Swipe> = emptyList()

    val myProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeMyProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { profile ->
                if (profile != null && !expiryCheckedForSession) {
                    expiryCheckedForSession = true
                    viewModelScope.launch { repository.expirePremiumIfNeeded(profile) }
                }
                UiState.Success(profile)
            }
            .catchFirestore("Failed to load profile")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UiState.Loading)

    // Single shared live listener for the user's own swipes (eliminates duplicate subscription)
    private val mySwipesSharedFlow: SharedFlow<List<Swipe>> =
        repository.observeMySwipes(currentUserId)
            .onEach { swipes ->
                cachedPassedSwipes = swipes.filter { it.action == SwipeAction.PASS.code }
            }
            .catch { error ->
                if (error is CancellationException && !hasFirestoreCause(error)) throw error
                emit(emptyList())
            }
            .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), replay = 1)

    // Filtered, ordered, and paginated discovery query — no second full-collection listener
    private val discoveryQueryFlow: Flow<HabeshaRepository.PagedProfiles> =
        combine(_filter, _discoveryLimit) { f, limit -> f to limit }
            .flatMapLatest { (f, limit) ->
                repository.observeDiscoveryProfiles(
                    uid = currentUserId,
                    city = f.city,
                    gender = f.gender,
                    limit = limit
                )
            }

    val discoveryProfilesState: StateFlow<UiState<List<UserProfile>>> =
        combine(discoveryQueryFlow, mySwipesSharedFlow, _discoveryLimit) { paged, swipes, limit ->
            val swipedIds = swipes.map { it.toUid }.toSet()
            val remaining = paged.profiles.filter { it.userId !in swipedIds }
            val hasMore = paged.rawCount >= limit && limit < MAX_DISCOVERY_LIMIT
            _hasMoreProfiles.value = hasMore
            if (hasMore && remaining.size <= 2) {
                _discoveryLimit.value = (limit + DISCOVERY_PAGE_SIZE).coerceAtMost(MAX_DISCOVERY_LIMIT)
            }
            remaining
        }
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catchFirestore("Failed to load profiles")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UiState.Loading)

    val matchesState: StateFlow<UiState<List<MatchThread>>> =
        _matchesLimit
            .flatMapLatest { limit ->
                repository.observeMatches(currentUserId, limit)
                    .map { list ->
                        _hasMoreMatches.value = list.size >= limit && limit < MAX_MATCHES_LIMIT
                        list
                    }
            }
            .map<List<MatchThread>, UiState<List<MatchThread>>> { UiState.Success(it) }
            .catchFirestore("Failed to load matches")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UiState.Loading)

    val myPremiumRequestsState: StateFlow<UiState<List<PremiumRequest>>> =
        repository.observeMyPremiumRequests(currentUserId)
            .map<List<PremiumRequest>, UiState<List<PremiumRequest>>> { UiState.Success(it) }
            .catchFirestore("Failed to load requests")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UiState.Loading)

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        combine(_activeMatch, _messagesLimit) { match, limit -> match to limit }
            .flatMapLatest { (match, limit) ->
                if (match == null || match.id.isBlank()) {
                    _hasMoreMessages.value = false
                    flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeMessages(match.id, currentUserId, limit)
                        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { messages ->
                            _hasMoreMessages.value = messages.size >= limit && limit < MAX_MESSAGES_LIMIT
                            UiState.Success(messages)
                        }
                        .catchFirestore("Failed to load messages")
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UiState.Success(emptyList()))

    val adminUsersState: StateFlow<UiState<List<UserAccount>>> =
        combine(_isAdmin, _adminUsersLimit) { admin, limit -> admin to limit }
            .flatMapLatest { (admin, limit) ->
                if (!admin) {
                    _hasMoreAdminUsers.value = false
                    flowOf<UiState<List<UserAccount>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeAllUsersForAdmin(limit)
                        .map<List<UserAccount>, UiState<List<UserAccount>>> { list ->
                            _hasMoreAdminUsers.value = list.size >= limit && limit < MAX_ADMIN_LIMIT
                            UiState.Success(list)
                        }
                        .catchFirestore("Failed to load users")
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UiState.Loading)

    val adminRequestsState: StateFlow<UiState<List<PremiumRequest>>> =
        combine(_isAdmin, _adminPendingOnly, _adminRequestsLimit) { admin, pendingOnly, limit ->
            Triple(admin, pendingOnly, limit)
        }
            .flatMapLatest { (admin, pendingOnly, limit) ->
                if (!admin) {
                    _hasMoreAdminRequests.value = false
                    flowOf<UiState<List<PremiumRequest>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeAllRequestsForAdmin(pendingOnly, limit)
                        .map<List<PremiumRequest>, UiState<List<PremiumRequest>>> { list ->
                            _hasMoreAdminRequests.value = list.size >= limit && limit < MAX_ADMIN_LIMIT
                            UiState.Success(list)
                        }
                        .catchFirestore("Failed to load requests")
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.ensureAccountDocument(currentUserId)
            val adminFlag = repository.checkIsAdminDoc(currentUserId)
            _isAdmin.value = adminFlag
        }
    }

    fun loadMoreProfiles() {
        _discoveryLimit.value = (_discoveryLimit.value + DISCOVERY_PAGE_SIZE).coerceAtMost(MAX_DISCOVERY_LIMIT)
    }

    fun loadMoreMatches() {
        _matchesLimit.value = (_matchesLimit.value + MATCHES_PAGE_SIZE).coerceAtMost(MAX_MATCHES_LIMIT)
    }

    fun loadOlderMessages() {
        _messagesLimit.value = (_messagesLimit.value + MESSAGES_PAGE_SIZE).coerceAtMost(MAX_MESSAGES_LIMIT)
    }

    fun loadMoreAdminUsers() {
        _adminUsersLimit.value = (_adminUsersLimit.value + ADMIN_PAGE_SIZE).coerceAtMost(MAX_ADMIN_LIMIT)
    }

    fun loadMoreAdminRequests() {
        _adminRequestsLimit.value = (_adminRequestsLimit.value + ADMIN_PAGE_SIZE).coerceAtMost(MAX_ADMIN_LIMIT)
    }

    fun setAdminPendingOnly(pendingOnly: Boolean) {
        if (_adminPendingOnly.value != pendingOnly) {
            _adminPendingOnly.value = pendingOnly
            _adminRequestsLimit.value = ADMIN_PAGE_SIZE
        }
    }

    fun saveNewProfile(
        name: String,
        age: Int,
        gender: String,
        lookingFor: String,
        city: String,
        bio: String,
        photos: List<String>,
        interests: List<String>,
        language: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.createProfile(
                uid = currentUserId,
                name = name,
                age = age,
                gender = gender,
                lookingFor = lookingFor,
                city = city,
                bio = bio,
                photos = photos,
                interests = interests,
                language = language
            )
            _isSaving.value = false
            res.onFailure { onError(it.localizedMessage ?: "Failed to create profile") }
        }
    }

    fun updateExistingProfile(
        name: String,
        age: Int,
        gender: String,
        lookingFor: String,
        city: String,
        bio: String,
        photos: List<String>,
        interests: List<String>,
        language: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateProfile(
                uid = currentUserId,
                name = name,
                age = age,
                gender = gender,
                lookingFor = lookingFor,
                city = city,
                bio = bio,
                photos = photos,
                interests = interests,
                language = language
            )
            _isSaving.value = false
            res.onSuccess { onSuccess() }
                .onFailure { onError(it.localizedMessage ?: "Failed to update profile") }
        }
    }

    fun syncLanguageToProfile(languageCode: String) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        if (profile.language == languageCode) return
        viewModelScope.launch {
            repository.updateLanguage(currentUserId, languageCode)
        }
    }

    fun updateFilter(city: String, gender: String) {
        _filter.value = DiscoveryFilter(city = city, gender = gender)
        _discoveryLimit.value = DISCOVERY_PAGE_SIZE
    }

    fun swipeProfile(target: UserProfile, action: SwipeAction) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val result = repository.recordSwipeAndCheckMatch(me, target, action)
            result.onSuccess { match ->
                if (match != null) {
                    _events.emit(AppEvent.MatchCreated(match, target))
                }
            }.onFailure { err ->
                _events.emit(AppEvent.Toast(err.localizedMessage ?: "Could not save swipe"))
            }
        }
    }

    fun resetPassedProfiles() {
        val toClear = cachedPassedSwipes
        if (toClear.isEmpty()) return
        viewModelScope.launch {
            repository.clearPassedSwipes(currentUserId, toClear)
                .onFailure { err ->
                    _events.emit(AppEvent.Toast(err.localizedMessage ?: "Failed to reset"))
                }
        }
    }

    fun openMatchChat(match: MatchThread?) {
        _activeMatch.value = match
        _messagesLimit.value = MESSAGES_PAGE_SIZE
        _activePartnerProfile.value = null
        _icebreakersState.value = AiIcebreakerState.Idle
        if (match != null) {
            val partnerId = match.partnerId(currentUserId)
            viewModelScope.launch {
                val fetched = repository.getProfileById(partnerId)
                if (_activeMatch.value?.id == match.id) {
                    _activePartnerProfile.value = fetched
                }
            }
        }
    }

    fun generateBioWithAi(
        name: String,
        city: String,
        interests: List<String>,
        existingBio: String,
        language: AppLanguage,
        onPartialBio: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (_isGeneratingBio.value) return
        viewModelScope.launch {
            _isGeneratingBio.value = true
            val result = aiService.streamBioSuggestion(
                name = name,
                city = city,
                interests = interests,
                existingBio = existingBio,
                language = language,
                onPartial = onPartialBio
            )
            _isGeneratingBio.value = false
            result.onFailure { err ->
                onError(err.localizedMessage ?: "Failed to generate bio.")
            }
        }
    }

    fun generateIcebreakersForActiveMatch(language: AppLanguage) {
        val match = _activeMatch.value ?: return
        val partnerName = _activePartnerProfile.value?.name ?: match.partnerName(currentUserId)
        val partnerProfile = _activePartnerProfile.value
        viewModelScope.launch {
            _icebreakersState.value = AiIcebreakerState.Loading
            val result = aiService.generateIcebreakers(
                partnerName = partnerName,
                partnerProfile = partnerProfile,
                language = language
            )
            result.onSuccess { list ->
                _icebreakersState.value = AiIcebreakerState.Success(list)
            }.onFailure { err ->
                _icebreakersState.value = AiIcebreakerState.Error(
                    err.localizedMessage ?: "Failed to craft icebreakers."
                )
            }
        }
    }

    fun dismissIcebreakers() {
        _icebreakersState.value = AiIcebreakerState.Idle
    }

    fun sendChatMessage(text: String) {
        val match = _activeMatch.value ?: return
        viewModelScope.launch {
            repository.sendMessage(match, currentUserId, text)
                .onFailure { err ->
                    _events.emit(AppEvent.Toast(err.localizedMessage ?: "Message failed to send"))
                }
        }
    }

    fun submitTelebirrRequest(
        plan: PremiumPlan,
        telebirrRef: String,
        successMsg: String,
        onDone: () -> Unit
    ) {
        val profile = (myProfileState.value as? UiState.Success)?.data
        val name = profile?.name ?: "Member"
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.submitPremiumRequest(currentUserId, name, plan, telebirrRef)
            _isSaving.value = false
            res.onSuccess {
                _events.emit(AppEvent.Toast(successMsg))
                onDone()
            }.onFailure { err ->
                _events.emit(AppEvent.Toast(err.localizedMessage ?: "Failed to submit reference"))
            }
        }
    }

    fun adminActivate(
        targetUid: String,
        plan: PremiumPlan,
        requestId: String? = null,
        successMsg: String
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.adminActivatePremium(targetUid, plan, requestId)
            _isSaving.value = false
            res.onSuccess { _events.emit(AppEvent.Toast(successMsg)) }
                .onFailure { err -> _events.emit(AppEvent.Toast(err.localizedMessage ?: "Activation failed")) }
        }
    }

    fun adminReject(requestId: String) {
        viewModelScope.launch {
            repository.adminRejectRequest(requestId)
                .onFailure { err -> _events.emit(AppEvent.Toast(err.localizedMessage ?: "Failed to reject")) }
        }
    }

    fun adminRevoke(targetUid: String, successMsg: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.adminRevokePremium(targetUid)
            _isSaving.value = false
            res.onSuccess { _events.emit(AppEvent.Toast(successMsg)) }
                .onFailure { err -> _events.emit(AppEvent.Toast(err.localizedMessage ?: "Revoke failed")) }
        }
    }

    private fun hasFirestoreCause(error: Throwable): Boolean =
        generateSequence(error) { it.cause }
            .any { it is FirebaseFirestoreException }

    private fun <T> Flow<UiState<T>>.catchFirestore(fallbackMessage: String): Flow<UiState<T>> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, fallbackMessage, rootError)
            emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
        }

    companion object {
        private const val TAG = "HabeshaVM"
        private const val STOP_MS = 5000L
        private const val DISCOVERY_PAGE_SIZE = 20
        private const val MAX_DISCOVERY_LIMIT = 200
        private const val MATCHES_PAGE_SIZE = 20
        private const val MAX_MATCHES_LIMIT = 200
        private const val MESSAGES_PAGE_SIZE = 30
        private const val MAX_MESSAGES_LIMIT = 300
        private const val ADMIN_PAGE_SIZE = 25
        private const val MAX_ADMIN_LIMIT = 250
    }
}
