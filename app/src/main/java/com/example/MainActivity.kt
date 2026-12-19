package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.HabeshaRepository
import com.example.data.configureAppCheck
import com.example.data.performSignOut
import com.example.localization.AppLanguage
import com.example.localization.LanguagePreferences
import com.example.localization.LocalHabeshaStrings
import com.example.localization.stringsFor
import com.example.models.MatchThread
import com.example.models.UserProfile
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CreateProfileScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.MatchCelebrationDialog
import com.example.ui.screens.MatchesScreen
import com.example.ui.screens.PremiumScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.HabeshaLoveTheme
import com.example.viewmodel.AppEvent
import com.example.viewmodel.HabeshaViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            HabeshaLoveAppRoot()
        }
    }
}

private enum class MainTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    DISCOVER(Icons.Rounded.Favorite, Icons.Outlined.FavoriteBorder, "tab_discover"),
    MATCHES(Icons.Rounded.Forum, Icons.Outlined.Forum, "tab_matches"),
    PREMIUM(Icons.Rounded.WorkspacePremium, Icons.Outlined.WorkspacePremium, "tab_premium"),
    PROFILE(Icons.Rounded.Person, Icons.Outlined.Person, "tab_profile")
}

@Composable
fun HabeshaLoveAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val languagePrefs = remember(context) { LanguagePreferences(context.applicationContext) }
    val language by languagePrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val strings = remember(language) { stringsFor(language) }

    val onSelectLanguage: (AppLanguage) -> Unit = { newLang ->
        scope.launch { languagePrefs.setLanguage(newLang) }
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    HabeshaLoveTheme(isAmharic = language == AppLanguage.AMHARIC) {
        CompositionLocalProvider(LocalHabeshaStrings provides strings) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        currentLanguage = language,
                        onSelectLanguage = onSelectLanguage,
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                    )
                } else {
                    val uid = user.uid
                    key(uid) {
                        AuthenticatedHabeshaApp(
                            currentUserId = uid,
                            userEmail = user.email ?: "",
                            defaultDisplayName = user.displayName ?: "",
                            currentLanguage = language,
                            onSelectLanguage = onSelectLanguage,
                            onSignedOut = { currentUser = null }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedHabeshaApp(
    currentUserId: String,
    userEmail: String,
    defaultDisplayName: String,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSignedOut: () -> Unit
) {
    val strings = LocalHabeshaStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: HabeshaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                HabeshaViewModel(HabeshaRepository(db), currentUserId)
            }
        }
    )

    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val discoveryState by viewModel.discoveryProfilesState.collectAsStateWithLifecycle()
    val hasMoreProfiles by viewModel.hasMoreProfiles.collectAsStateWithLifecycle()
    val matchesState by viewModel.matchesState.collectAsStateWithLifecycle()
    val hasMoreMatches by viewModel.hasMoreMatches.collectAsStateWithLifecycle()
    val myRequestsState by viewModel.myPremiumRequestsState.collectAsStateWithLifecycle()
    val activeMatch by viewModel.activeMatch.collectAsStateWithLifecycle()
    val activePartnerProfile by viewModel.activePartnerProfile.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val hasMoreMessages by viewModel.hasMoreMessages.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
    val hasMoreAdminUsers by viewModel.hasMoreAdminUsers.collectAsStateWithLifecycle()
    val adminRequestsState by viewModel.adminRequestsState.collectAsStateWithLifecycle()
    val hasMoreAdminRequests by viewModel.hasMoreAdminRequests.collectAsStateWithLifecycle()
    val adminPendingOnly by viewModel.adminPendingOnly.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val isGeneratingBio by viewModel.isGeneratingBio.collectAsStateWithLifecycle()
    val icebreakersState by viewModel.icebreakersState.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.DISCOVER) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showAdminDashboard by remember { mutableStateOf(false) }
    var matchDialogData by remember { mutableStateOf<Pair<MatchThread, UserProfile>?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    val handleLanguageChange: (AppLanguage) -> Unit = { lang ->
        onSelectLanguage(lang)
        viewModel.syncLanguageToProfile(lang.code)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AppEvent.Toast -> snackbarHostState.showSnackbar(event.message)
                is AppEvent.MatchCreated -> matchDialogData = event.match to event.partnerProfile
            }
        }
    }

    when (val pState = myProfileState) {
        UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = pState.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        is UiState.Success -> {
            val myProfile = pState.data
            when {
                myProfile == null -> {
                    CreateProfileScreen(
                        existingProfile = null,
                        defaultDisplayName = defaultDisplayName,
                        currentLanguage = currentLanguage,
                        onSelectLanguage = handleLanguageChange,
                        isSaving = isSaving,
                        isGeneratingBio = isGeneratingBio,
                        onGenerateBio = { name, city, interests, existingBio, onPartial, onErr ->
                            viewModel.generateBioWithAi(
                                name, city, interests, existingBio, currentLanguage, onPartial, onErr
                            )
                        },
                        onSave = { name, age, gender, lookingFor, city, bio, photos, interests, onErr ->
                            viewModel.saveNewProfile(
                                name, age, gender, lookingFor, city, bio, photos, interests,
                                currentLanguage.code, onErr
                            )
                        }
                    )
                }
                showEditProfile -> {
                    CreateProfileScreen(
                        existingProfile = myProfile,
                        defaultDisplayName = myProfile.name,
                        currentLanguage = currentLanguage,
                        onSelectLanguage = handleLanguageChange,
                        isSaving = isSaving,
                        isGeneratingBio = isGeneratingBio,
                        onGenerateBio = { name, city, interests, existingBio, onPartial, onErr ->
                            viewModel.generateBioWithAi(
                                name, city, interests, existingBio, currentLanguage, onPartial, onErr
                            )
                        },
                        onSave = { name, age, gender, lookingFor, city, bio, photos, interests, onErr ->
                            viewModel.updateExistingProfile(
                                name, age, gender, lookingFor, city, bio, photos, interests,
                                currentLanguage.code,
                                onSuccess = { showEditProfile = false },
                                onError = onErr
                            )
                        },
                        onCancel = { showEditProfile = false }
                    )
                }
                showAdminDashboard && isAdmin -> {
                    AdminDashboardScreen(
                        requestsState = adminRequestsState,
                        usersState = adminUsersState,
                        pendingOnly = adminPendingOnly,
                        hasMoreRequests = hasMoreAdminRequests,
                        hasMoreUsers = hasMoreAdminUsers,
                        isSaving = isSaving,
                        onSetPendingOnly = { viewModel.setAdminPendingOnly(it) },
                        onLoadMoreRequests = { viewModel.loadMoreAdminRequests() },
                        onLoadMoreUsers = { viewModel.loadMoreAdminUsers() },
                        onActivatePremium = { targetUid, plan, reqId, msg ->
                            viewModel.adminActivate(targetUid, plan, reqId, msg)
                        },
                        onRejectRequest = { reqId -> viewModel.adminReject(reqId) },
                        onRevokePremium = { uid, msg -> viewModel.adminRevoke(uid, msg) },
                        onBack = { showAdminDashboard = false }
                    )
                }
                activeMatch != null -> {
                    val match = activeMatch!!
                    ChatScreen(
                        myUid = currentUserId,
                        match = match,
                        partnerProfile = activePartnerProfile,
                        messagesState = activeMessagesState,
                        icebreakersState = icebreakersState,
                        hasMoreMessages = hasMoreMessages,
                        onLoadOlderMessages = { viewModel.loadOlderMessages() },
                        onGenerateIcebreakers = { viewModel.generateIcebreakersForActiveMatch(currentLanguage) },
                        onDismissIcebreakers = { viewModel.dismissIcebreakers() },
                        onSendMessage = { text -> viewModel.sendChatMessage(text) },
                        onBack = { viewModel.openMatchChat(null) }
                    )
                }
                else -> {
                    val labelFor: (MainTab) -> String = { tab ->
                        when (tab) {
                            MainTab.DISCOVER -> strings.navDiscover
                            MainTab.MATCHES -> strings.navMatches
                            MainTab.PREMIUM -> strings.navPremium
                            MainTab.PROFILE -> strings.navProfile
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 840.dp

                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        MainTab.entries.forEach { tab ->
                                            val selected = currentTab == tab
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { currentTab = tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = labelFor(tab)
                                                    )
                                                },
                                                label = { Text(labelFor(tab)) },
                                                modifier = Modifier.testTag(tab.tag)
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .windowInsetsPadding(WindowInsets.statusBars)
                            ) {
                                if (useRail) {
                                    NavigationRail(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.fillMaxHeight()
                                    ) {
                                        MainTab.entries.forEach { tab ->
                                            val selected = currentTab == tab
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { currentTab = tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = labelFor(tab)
                                                    )
                                                },
                                                label = { Text(labelFor(tab)) },
                                                modifier = Modifier.testTag(tab.tag)
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    when (currentTab) {
                                        MainTab.DISCOVER -> DiscoverScreen(
                                            profilesState = discoveryState,
                                            hasMoreProfiles = hasMoreProfiles,
                                            currentFilter = filter,
                                            currentLanguage = currentLanguage,
                                            onSelectLanguage = handleLanguageChange,
                                            onUpdateFilter = { c, g -> viewModel.updateFilter(c, g) },
                                            onSwipe = { target, action -> viewModel.swipeProfile(target, action) },
                                            onLoadMoreProfiles = { viewModel.loadMoreProfiles() },
                                            onResetPassed = { viewModel.resetPassedProfiles() }
                                        )
                                        MainTab.MATCHES -> MatchesScreen(
                                            myUid = currentUserId,
                                            matchesState = matchesState,
                                            hasMoreMatches = hasMoreMatches,
                                            currentLanguage = currentLanguage,
                                            onSelectLanguage = handleLanguageChange,
                                            onOpenChat = { match -> viewModel.openMatchChat(match) },
                                            onLoadMoreMatches = { viewModel.loadMoreMatches() },
                                            onGoToDiscover = { currentTab = MainTab.DISCOVER }
                                        )
                                        MainTab.PREMIUM -> PremiumScreen(
                                            myProfile = myProfile,
                                            requestsState = myRequestsState,
                                            currentLanguage = currentLanguage,
                                            onSelectLanguage = handleLanguageChange,
                                            isSaving = isSaving,
                                            onSubmitRequest = { plan, ref, msg, done ->
                                                viewModel.submitTelebirrRequest(plan, ref, msg, done)
                                            },
                                            onShowMessage = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )
                                        MainTab.PROFILE -> ProfileScreen(
                                            profile = myProfile,
                                            userEmail = userEmail,
                                            isAdmin = isAdmin,
                                            currentLanguage = currentLanguage,
                                            onSelectLanguage = handleLanguageChange,
                                            onEditProfile = { showEditProfile = true },
                                            onOpenPremium = { currentTab = MainTab.PREMIUM },
                                            onOpenAdmin = { showAdminDashboard = true },
                                            onSignOut = {
                                                performSignOut(
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    onSignOutComplete = onSignedOut
                                                )
                                            },
                                            onShowMessage = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    matchDialogData?.let { (match, partner) ->
        MatchCelebrationDialog(
            partnerProfile = partner,
            onSendMessage = {
                matchDialogData = null
                currentTab = MainTab.MATCHES
                viewModel.openMatchChat(match)
            },
            onDismiss = { matchDialogData = null }
        )
    }
}
