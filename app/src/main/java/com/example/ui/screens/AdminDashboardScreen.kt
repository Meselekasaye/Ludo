package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.LocalHabeshaStrings
import com.example.models.PremiumPlan
import com.example.models.PremiumRequest
import com.example.models.UserAccount
import com.example.ui.components.TibebDivider
import com.example.ui.theme.HighlandEmerald
import com.example.ui.theme.TibebGold
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminDashboardScreen(
    requestsState: UiState<List<PremiumRequest>>,
    usersState: UiState<List<UserAccount>>,
    pendingOnly: Boolean,
    hasMoreRequests: Boolean,
    hasMoreUsers: Boolean,
    isSaving: Boolean,
    onSetPendingOnly: (Boolean) -> Unit,
    onLoadMoreRequests: () -> Unit,
    onLoadMoreUsers: () -> Unit,
    onActivatePremium: (targetUid: String, plan: PremiumPlan, requestId: String?, successMsg: String) -> Unit,
    onRejectRequest: (requestId: String) -> Unit,
    onRevokePremium: (targetUid: String, successMsg: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val strings = LocalHabeshaStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var manualUid by remember { mutableStateOf("") }
    var manualPlan by remember { mutableStateOf(PremiumPlan.ONE_MONTH) }
    var searchQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("admin_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.back
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = strings.adminTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        TibebDivider(height = 6.dp)

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(strings.adminTabRequests) },
                modifier = Modifier.testTag("admin_tab_requests")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(strings.adminTabUsers) },
                modifier = Modifier.testTag("admin_tab_users")
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 680.dp)
                .fillMaxWidth()
        ) {
            when (selectedTab) {
                0 -> AdminRequestsTab(
                    requestsState = requestsState,
                    pendingOnly = pendingOnly,
                    hasMoreRequests = hasMoreRequests,
                    isSaving = isSaving,
                    onSetPendingOnly = onSetPendingOnly,
                    onLoadMore = onLoadMoreRequests,
                    onApprove = { req ->
                        val plan = PremiumPlan.fromCode(req.plan) ?: PremiumPlan.ONE_MONTH
                        onActivatePremium(req.userId, plan, req.id, strings.adminActivatedSuccess)
                    },
                    onReject = onRejectRequest
                )
                1 -> AdminUsersTab(
                    usersState = usersState,
                    hasMoreUsers = hasMoreUsers,
                    manualUid = manualUid,
                    onManualUidChange = { manualUid = it },
                    manualPlan = manualPlan,
                    onManualPlanChange = { manualPlan = it },
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    isSaving = isSaving,
                    onLoadMore = onLoadMoreUsers,
                    onActivate = { uid, plan ->
                        onActivatePremium(uid, plan, null, strings.adminActivatedSuccess)
                    },
                    onRevoke = { uid ->
                        onRevokePremium(uid, strings.adminRevokedSuccess)
                    }
                )
            }
        }
    }
}

@Composable
private fun AdminRequestsTab(
    requestsState: UiState<List<PremiumRequest>>,
    pendingOnly: Boolean,
    hasMoreRequests: Boolean,
    isSaving: Boolean,
    onSetPendingOnly: (Boolean) -> Unit,
    onLoadMore: () -> Unit,
    onApprove: (PremiumRequest) -> Unit,
    onReject: (String) -> Unit
) {
    val strings = LocalHabeshaStrings.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = pendingOnly,
                onClick = { onSetPendingOnly(true) },
                label = { Text(strings.adminFilterPending) },
                modifier = Modifier.testTag("admin_filter_pending")
            )
            FilterChip(
                selected = !pendingOnly,
                onClick = { onSetPendingOnly(false) },
                label = { Text(strings.adminFilterAll) },
                modifier = Modifier.testTag("admin_filter_all")
            )
        }
        when (requestsState) {
            UiState.Loading -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Text(
                    text = requestsState.message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(24.dp)
                )
            }
            is UiState.Success -> {
                val list = requestsState.data
            if (list.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = TibebGold,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = strings.adminNoRequests,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(list, key = { it.id }) { req ->
                        val isPending = req.status == "pending"
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = req.userName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val badgeColor = when (req.status) {
                                        "approved" -> HighlandEmerald
                                        "rejected" -> MaterialTheme.colorScheme.error
                                        else -> TibebGold
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = badgeColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = req.status.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${req.amountEtb} ETB • ${req.plan.replace('_', ' ')} • Ref: ${req.telebirrRef}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "UID: ${req.userId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (isPending) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = { onApprove(req) },
                                            enabled = !isSaving,
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(containerColor = HighlandEmerald),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("admin_approve_${req.id}")
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(strings.adminApprove)
                                        }
                                        OutlinedButton(
                                            onClick = { onReject(req.id) },
                                            enabled = !isSaving,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("admin_reject_${req.id}")
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.adminReject)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (hasMoreRequests) {
                        item(key = "load_more_requests") {
                            OutlinedButton(
                                onClick = onLoadMore,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_requests_load_more")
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

@Composable
private fun AdminUsersTab(
    usersState: UiState<List<UserAccount>>,
    hasMoreUsers: Boolean,
    manualUid: String,
    onManualUidChange: (String) -> Unit,
    manualPlan: PremiumPlan,
    onManualPlanChange: (PremiumPlan) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isSaving: Boolean,
    onLoadMore: () -> Unit,
    onActivate: (String, PremiumPlan) -> Unit,
    onRevoke: (String) -> Unit
) {
    val strings = LocalHabeshaStrings.current
    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val filteredUsers = remember(users, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) users
        else users.filter {
            it.displayName.lowercase().contains(q) ||
                it.email.lowercase().contains(q) ||
                it.userId.lowercase().contains(q)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Direct UID Activation Form (mirrors original AdminDashboardActivity.kt)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.adminManualActivationTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = manualUid,
                        onValueChange = onManualUidChange,
                        label = { Text(strings.adminUserIdLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_manual_uid_input")
                    )
                    Text(
                        text = strings.adminSelectPlan,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            PremiumPlan.ONE_MONTH to "${strings.planOneMonth} (200 ETB / $2)",
                            PremiumPlan.TWELVE_MONTH to "${strings.planOneYear} (1,000 ETB / $10)"
                        ).forEach { (plan, label) ->
                            FilterChip(
                                selected = manualPlan == plan,
                                onClick = { onManualPlanChange(plan) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Button(
                        onClick = { onActivate(manualUid, manualPlan) },
                        enabled = !isSaving && manualUid.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = TibebGold, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("admin_manual_activate_button")
                    ) {
                        Text(strings.adminActivatePremium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(strings.adminSearchHint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_user_search_input")
            )
        }

        when (usersState) {
            UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(usersState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                items(filteredUsers, key = { it.userId }) { user ->
                    val isVip = user.isActivePremium
                    val expiry = if (isVip && user.premiumEndMs > 0L) {
                        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(user.premiumEndMs))
                    } else ""
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.displayName.ifBlank { "Member" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = user.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isVip) TibebGold else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = if (isVip) strings.adminActiveTag else strings.adminFreeTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isVip) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (expiry.isNotBlank()) {
                                Text(
                                    text = "${user.premiumPlan.replace('_', ' ')} • Ends $expiry",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HighlandEmerald
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onActivate(user.userId, manualPlan) },
                                    enabled = !isSaving,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("${strings.adminActivatePremium} (${manualPlan.months}M)")
                                }
                                if (isVip) {
                                    OutlinedButton(
                                        onClick = { onRevoke(user.userId) },
                                        enabled = !isSaving,
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(strings.adminRevokePremium, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                if (hasMoreUsers) {
                    item(key = "load_more_users") {
                        OutlinedButton(
                            onClick = onLoadMore,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_users_load_more")
                        ) {
                            Text(strings.loadMore)
                        }
                    }
                }
            }
        }
    }
}
