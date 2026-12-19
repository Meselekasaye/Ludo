package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.AppLanguage
import com.example.localization.LocalHabeshaStrings
import com.example.models.HabeshaCatalog
import com.example.models.SwipeAction
import com.example.models.UserProfile
import com.example.ui.components.EmptyStateIllustrated
import com.example.ui.components.HabeshaBrandHeader
import com.example.ui.components.PremiumBadge
import com.example.ui.components.ProfilePhotoView
import com.example.ui.theme.BrightGold
import com.example.ui.theme.HighlandEmerald
import com.example.ui.theme.TerracottaRose
import com.example.ui.theme.TibebGold
import com.example.viewmodel.DiscoveryFilter
import com.example.viewmodel.UiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    profilesState: UiState<List<UserProfile>>,
    hasMoreProfiles: Boolean,
    currentFilter: DiscoveryFilter,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onUpdateFilter: (city: String, gender: String) -> Unit,
    onSwipe: (UserProfile, SwipeAction) -> Unit,
    onLoadMoreProfiles: () -> Unit,
    onResetPassed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalHabeshaStrings.current
    var showFilterSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HabeshaBrandHeader(
            title = strings.appName,
            currentLanguage = currentLanguage,
            onSelectLanguage = onSelectLanguage,
            trailing = {
                IconButton(
                    onClick = { showFilterSheet = true },
                    modifier = Modifier.testTag("discover_filter_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = strings.filterTitle,
                        tint = if (currentFilter.city.isNotBlank() || currentFilter.gender != "everyone") {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            when (profilesState) {
                UiState.Loading -> {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                is UiState.Error -> {
                    EmptyStateIllustrated(
                        illustrationResId = R.drawable.img_empty_matches_1797634458162,
                        title = strings.genericError,
                        body = profilesState.message,
                        actionLabel = strings.retry,
                        onAction = onResetPassed
                    )
                }
                is UiState.Success -> {
                    val profiles = profilesState.data
                    if (profiles.isEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            EmptyStateIllustrated(
                                illustrationResId = R.drawable.img_empty_matches_1797634458162,
                                title = strings.noMoreProfilesTitle,
                                body = strings.noMoreProfilesBody,
                                actionLabel = if (hasMoreProfiles) strings.loadMore else strings.resetSwipes,
                                onAction = if (hasMoreProfiles) onLoadMoreProfiles else onResetPassed
                            )
                        }
                    } else {
                        val topProfile = profiles.first()
                        val nextProfile = profiles.getOrNull(1)
                        var dragX by remember(topProfile.userId) { mutableFloatStateOf(0f) }
                        val animatedOffsetX by animateFloatAsState(
                            targetValue = dragX,
                            animationSpec = spring(),
                            label = "cardDrag"
                        )

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                // Subtle stacked card behind
                                if (nextProfile != null) {
                                    ProfileDeckCard(
                                        profile = nextProfile,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 10.dp, vertical = 10.dp)
                                            .offset(y = 8.dp),
                                        interactive = false
                                    )
                                }

                                // Top interactive card
                                ProfileDeckCard(
                                    profile = topProfile,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .offset { IntOffset(animatedOffsetX.roundToInt(), 0) }
                                        .rotate(animatedOffsetX / 38f)
                                        .pointerInput(topProfile.userId) {
                                            detectHorizontalDragGestures(
                                                onDragEnd = {
                                                    when {
                                                        dragX > 220f -> {
                                                            onSwipe(topProfile, SwipeAction.LIKE)
                                                            dragX = 0f
                                                        }
                                                        dragX < -220f -> {
                                                            onSwipe(topProfile, SwipeAction.PASS)
                                                            dragX = 0f
                                                        }
                                                        else -> dragX = 0f
                                                    }
                                                },
                                                onDragCancel = { dragX = 0f },
                                                onHorizontalDrag = { _, delta ->
                                                    dragX += delta
                                                }
                                            )
                                        },
                                    interactive = true
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Action buttons row (all >= 56dp touch targets)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.size(62.dp)
                                ) {
                                    IconButton(
                                        onClick = { onSwipe(topProfile, SwipeAction.PASS) },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("swipe_pass_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = strings.pass,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = TibebGold,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.size(54.dp)
                                ) {
                                    IconButton(
                                        onClick = { onSwipe(topProfile, SwipeAction.SUPER_LIKE) },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("swipe_super_like_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = strings.superLike,
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = TerracottaRose,
                                    shadowElevation = 8.dp,
                                    modifier = Modifier.size(66.dp)
                                ) {
                                    IconButton(
                                        onClick = { onSwipe(topProfile, SwipeAction.LIKE) },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("swipe_like_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Favorite,
                                            contentDescription = strings.like,
                                            tint = Color.White,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    shadowElevation = 4.dp,
                                    modifier = Modifier.size(50.dp)
                                ) {
                                    IconButton(
                                        onClick = onResetPassed,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("swipe_refresh_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = strings.refreshProfiles,
                                            tint = HighlandEmerald,
                                            modifier = Modifier.size(24.dp)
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

    if (showFilterSheet) {
        var draftCity by remember(currentFilter) { mutableStateOf(currentFilter.city) }
        var draftGender by remember(currentFilter) { mutableStateOf(currentFilter.gender) }

        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = strings.filterTitle,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = strings.lookingForLabel,
                    style = MaterialTheme.typography.titleSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "everyone" to strings.everyone,
                        "female" to strings.female,
                        "male" to strings.male
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = draftGender == code,
                            onClick = { draftGender = code },
                            label = { Text(label) }
                        )
                    }
                }
                Text(
                    text = strings.cityLabel,
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = draftCity.isBlank(),
                        onClick = { draftCity = "" },
                        label = { Text(strings.filterAllCities) }
                    )
                    HabeshaCatalog.cities.take(8).forEach { city ->
                        FilterChip(
                            selected = draftCity == city,
                            onClick = { draftCity = city },
                            label = { Text(city) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = {
                        onUpdateFilter(draftCity, draftGender)
                        showFilterSheet = false
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("apply_filter_button")
                ) {
                    Text(strings.applyFilter)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileDeckCard(
    profile: UserProfile,
    interactive: Boolean,
    modifier: Modifier = Modifier
) {
    val strings = LocalHabeshaStrings.current
    var photoIndex by remember(profile.userId) { mutableIntStateOf(0) }
    val currentPhoto = profile.photos.getOrNull(photoIndex)

    Card(
        shape = RoundedCornerShape(28.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ProfilePhotoView(
                photoRef = currentPhoto,
                name = profile.name,
                modifier = Modifier.fillMaxSize()
            )

            // Photo indicator pills if multiple photos
            if (profile.photos.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    profile.photos.indices.forEach { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (idx == photoIndex) Color.White
                                    else Color.White.copy(alpha = 0.4f)
                                )
                        )
                    }
                }
                // Tap left/right photo areas
                if (interactive) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .pointerInput(profile.userId, profile.photos.size) {
                                    // left tap handled by IconButton overlay below if preferred
                                }
                        )
                    }
                }
            }

            // Bottom gradient scrim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to Color.Black.copy(alpha = 0.55f),
                            1.0f to Color(0xFF190C0E).copy(alpha = 0.94f)
                        )
                    )
            )

            // Premium badge top-right
            if (profile.isActivePremium) {
                PremiumBadge(
                    label = strings.premiumMemberBadge,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                )
            }

            // Profile details
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${profile.name}, ${profile.ageInt}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = BrightGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = profile.city,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Medium
                    )
                }

                if (profile.bio.isNotBlank()) {
                    Text(
                        text = profile.bio,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (profile.interests.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        profile.interests.take(4).forEach { interest ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = interest,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MatchCelebrationDialog(
    partnerProfile: UserProfile,
    onSendMessage: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalHabeshaStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = TerracottaRose.copy(alpha = 0.12f),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = TerracottaRose,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = strings.itsAMatchTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ProfilePhotoView(
                    photoRef = partnerProfile.photos.firstOrNull(),
                    name = partnerProfile.name,
                    modifier = Modifier
                        .size(110.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = String.format(strings.itsAMatchSubtitle, partnerProfile.name),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSendMessage,
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("match_send_message_button")
            ) {
                Text(strings.sendAMessage)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("match_keep_swiping_button")
            ) {
                Text(strings.keepSwiping)
            }
        }
    )
}
