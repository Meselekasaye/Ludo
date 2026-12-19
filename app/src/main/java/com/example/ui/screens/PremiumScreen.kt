package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.AppLanguage
import com.example.localization.LocalHabeshaStrings
import com.example.models.HabeshaCatalog
import com.example.models.PremiumPlan
import com.example.models.PremiumRequest
import com.example.models.UserProfile
import com.example.ui.components.HabeshaBrandHeader
import com.example.ui.components.TibebDivider
import com.example.ui.theme.BrightGold
import com.example.ui.theme.DeepBurgundy
import com.example.ui.theme.HighlandEmerald
import com.example.ui.theme.TibebGold
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PremiumScreen(
    myProfile: UserProfile?,
    requestsState: UiState<List<PremiumRequest>>,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    isSaving: Boolean,
    onSubmitRequest: (PremiumPlan, String, String, () -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalHabeshaStrings.current
    val context = LocalContext.current
    var selectedPlan by remember { mutableStateOf(PremiumPlan.ONE_MONTH) }
    var telebirrRef by remember { mutableStateOf("") }

    val isVip = myProfile?.isActivePremium == true
    val expiryStr = remember(myProfile?.premiumEndMs) {
        val ms = myProfile?.premiumEndMs ?: 0L
        if (ms > 0L) SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms))
        else ""
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HabeshaBrandHeader(
            title = strings.premiumTitle,
            currentLanguage = currentLanguage,
            onSelectLanguage = onSelectLanguage
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero woven tibeb banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_premium_banner_1797634457197),
                        contentDescription = strings.premiumHeroTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color(0xFF1F1210).copy(alpha = 0.92f),
                                    0.65f to Color(0xFF1F1210).copy(alpha = 0.65f),
                                    1.0f to Color.Transparent
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                            .fillMaxWidth(0.75f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isVip) HighlandEmerald else BrightGold
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isVip) Icons.Rounded.Verified else Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = if (isVip) Color.White else DeepBurgundy,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isVip) strings.premiumActiveLabel else strings.premiumFreeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isVip) Color.White else DeepBurgundy,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = strings.premiumHeroTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isVip && expiryStr.isNotBlank()) {
                                String.format(strings.premiumExpiresOn, expiryStr)
                            } else {
                                strings.premiumHeroSubtitle
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                // Plan Cards (Monthly: 200 ETB / $2 USD, Annual: 1,000 ETB / $10 USD)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PlanOptionCard(
                        title = strings.planOneMonth,
                        price = PremiumPlan.ONE_MONTH.etbDisplay,
                        usdPrice = PremiumPlan.ONE_MONTH.usdDisplay,
                        badge = null,
                        selected = selectedPlan == PremiumPlan.ONE_MONTH,
                        onClick = { selectedPlan = PremiumPlan.ONE_MONTH },
                        testTag = "plan_1_month",
                        modifier = Modifier.weight(1f)
                    )
                    PlanOptionCard(
                        title = strings.planOneYear,
                        price = PremiumPlan.TWELVE_MONTH.etbDisplay,
                        usdPrice = PremiumPlan.TWELVE_MONTH.usdDisplay,
                        badge = strings.bestValueTag,
                        selected = selectedPlan == PremiumPlan.TWELVE_MONTH,
                        onClick = { selectedPlan = PremiumPlan.TWELVE_MONTH },
                        testTag = "plan_12_month",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Benefits Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            strings.benefitUnlimitedLikes,
                            strings.benefitGoldBadge,
                            strings.benefitPriorityDiscovery,
                            strings.benefitDirectChat
                        ).forEach { benefit ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = TibebGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = benefit,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                TibebDivider()

                // Telebirr Instructions Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.telebirrInstructionsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(text = "1. ${strings.telebirrStep1}", style = MaterialTheme.typography.bodyMedium)
                        Text(text = "2. ${strings.telebirrStep2}", style = MaterialTheme.typography.bodyMedium)
                        Text(text = "3. ${strings.telebirrStep3}", style = MaterialTheme.typography.bodyMedium)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Telebirr: ${HabeshaCatalog.TELEBIRR_NUMBER}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                IconButton(
                                    onClick = {
                                        copyToClipboard(context, "Telebirr", HabeshaCatalog.TELEBIRR_NUMBER)
                                        onShowMessage(strings.copiedMessage)
                                    },
                                    modifier = Modifier.testTag("copy_telebirr_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = strings.copyAction,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        // Support Contact Buttons (Telegram / WhatsApp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    openExternalUrl(context, HabeshaCatalog.TELEGRAM_URL) {
                                        onShowMessage(strings.openLinkFailed)
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("contact_telegram_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.contactTelegram)
                            }
                            OutlinedButton(
                                onClick = {
                                    openExternalUrl(context, HabeshaCatalog.WHATSAPP_URL) {
                                        onShowMessage(strings.openLinkFailed)
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("contact_whatsapp_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SupportAgent,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.contactWhatsApp)
                            }
                        }
                    }
                }

                // Submit Telebirr Reference Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = strings.submitRefTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = telebirrRef,
                            onValueChange = { if (it.length <= 40) telebirrRef = it },
                            label = { Text(strings.telebirrRefLabel) },
                            placeholder = { Text(strings.telebirrRefHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telebirr_ref_input")
                        )
                        Button(
                            onClick = {
                                onSubmitRequest(selectedPlan, telebirrRef, strings.requestSubmitted) {
                                    telebirrRef = ""
                                }
                            },
                            enabled = !isSaving && telebirrRef.trim().length >= 4,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TibebGold,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("submit_telebirr_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "${strings.submitPaymentRef} (${selectedPlan.priceDisplay})",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // User's past/pending requests
                val myRequests = (requestsState as? UiState.Success)?.data ?: emptyList()
                if (myRequests.isNotEmpty()) {
                    Text(
                        text = strings.myRequestsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    myRequests.forEach { req ->
                        val statusColor = when (req.status) {
                            "approved" -> HighlandEmerald
                            "rejected" -> MaterialTheme.colorScheme.error
                            else -> TibebGold
                        }
                        val statusLabel = when (req.status) {
                            "approved" -> strings.statusApproved
                            "rejected" -> strings.statusRejected
                            else -> strings.statusPending
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${req.amountEtb} ETB • ${req.plan.replace('_', ' ')}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Ref: ${req.telebirrRef}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = statusColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PlanOptionCard(
    title: String,
    price: String,
    usdPrice: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) TibebGold else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (badge != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = TibebGold
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(20.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = price,
                style = MaterialTheme.typography.titleLarge,
                color = if (selected) DeepBurgundy else MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = usdPrice,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun openExternalUrl(context: Context, url: String, onError: () -> Unit) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (_: Exception) {
        onError()
    }
}
