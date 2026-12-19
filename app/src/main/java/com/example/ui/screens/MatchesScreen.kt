package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.AppLanguage
import com.example.localization.LocalHabeshaStrings
import androidx.compose.material3.OutlinedButton
import com.example.models.MatchThread
import com.example.ui.components.EmptyStateIllustrated
import com.example.ui.components.HabeshaBrandHeader
import com.example.ui.components.ProfilePhotoView
import com.example.ui.components.TibebDivider
import com.example.ui.theme.TibebGold
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun MatchesScreen(
    myUid: String,
    matchesState: UiState<List<MatchThread>>,
    hasMoreMatches: Boolean,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenChat: (MatchThread) -> Unit,
    onLoadMoreMatches: () -> Unit,
    onGoToDiscover: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalHabeshaStrings.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HabeshaBrandHeader(
            title = strings.matchesTitle,
            currentLanguage = currentLanguage,
            onSelectLanguage = onSelectLanguage
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
        ) {
            when (matchesState) {
                UiState.Loading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is UiState.Error -> {
                    EmptyStateIllustrated(
                        illustrationResId = R.drawable.img_empty_matches_1797634458162,
                        title = strings.genericError,
                        body = matchesState.message,
                        actionLabel = strings.startDiscovering,
                        onAction = onGoToDiscover
                    )
                }
                is UiState.Success -> {
                    val matches = matchesState.data
                    if (matches.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center
                        ) {
                            EmptyStateIllustrated(
                                illustrationResId = R.drawable.img_empty_matches_1797634458162,
                                title = strings.noMatchesTitle,
                                body = strings.noMatchesBody,
                                actionLabel = strings.startDiscovering,
                                onAction = onGoToDiscover
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                Text(
                                    text = strings.newMatches,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(matches, key = { "avatar_${it.id}" }) { match ->
                                        val displayName = match.partnerName(myUid)
                                        val photoRef = match.partnerPhoto(myUid).takeIf { it.isNotBlank() }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(72.dp)
                                                .clickable { onOpenChat(match) }
                                                .testTag("match_avatar_${match.id}")
                                        ) {
                                            ProfilePhotoView(
                                                photoRef = photoRef,
                                                name = displayName,
                                                modifier = Modifier
                                                    .size(66.dp)
                                                    .clip(CircleShape)
                                                    .border(
                                                        width = 2.dp,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        shape = CircleShape
                                                    )
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = displayName.substringBefore(" "),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                TibebDivider(modifier = Modifier.padding(horizontal = 20.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = strings.messagesLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                                )
                            }

                            items(matches, key = { it.id }) { match ->
                                val displayName = match.partnerName(myUid)
                                val photoRef = match.partnerPhoto(myUid).takeIf { it.isNotBlank() }
                                val timeText = match.lastMessageAt?.toDate()?.let {
                                    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(it)
                                } ?: ""

                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .clickable { onOpenChat(match) }
                                        .testTag("match_thread_${match.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ProfilePhotoView(
                                            photoRef = photoRef,
                                            name = displayName,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = displayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (timeText.isNotEmpty()) {
                                                    Text(
                                                        text = timeText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = match.lastMessage.ifBlank { strings.saySelam },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (match.lastMessage.isBlank()) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            if (hasMoreMatches) {
                                item(key = "load_more_matches") {
                                    OutlinedButton(
                                        onClick = onLoadMoreMatches,
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 8.dp)
                                            .height(48.dp)
                                            .testTag("matches_load_more_button")
                                    ) {
                                        Text(strings.loadMore)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
