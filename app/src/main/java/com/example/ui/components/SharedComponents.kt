package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.PhotoUtils
import com.example.localization.AppLanguage
import com.example.ui.theme.BrightGold
import com.example.ui.theme.DeepBurgundy
import com.example.ui.theme.HighlandEmerald
import com.example.ui.theme.TerracottaRose
import com.example.ui.theme.TibebGold
import kotlin.math.abs

@Composable
fun ProfilePhotoView(
    photoRef: String?,
    name: String,
    modifier: Modifier = Modifier,
    contentDescription: String = "$name profile photo"
) {
    val decodedBitmap = remember(photoRef) {
        if (!photoRef.isNullOrBlank() && photoRef.startsWith("data:image/")) {
            PhotoUtils.decodeDataUriToBitmap(photoRef)?.asImageBitmap()
        } else {
            null
        }
    }

    when {
        decodedBitmap != null -> {
            Image(
                bitmap = decodedBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        !photoRef.isNullOrBlank() && (photoRef.startsWith("https://") || photoRef.startsWith("http://")) -> {
            AsyncImage(
                model = photoRef,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        else -> {
            val palette = remember(name) {
                val palettes = listOf(
                    listOf(DeepBurgundy, TerracottaRose),
                    listOf(Color(0xFF4F2B1D), TibebGold),
                    listOf(Color(0xFF1F4737), HighlandEmerald),
                    listOf(Color(0xFF5A2538), Color(0xFFB55C48))
                )
                palettes[abs(name.hashCode()) % palettes.size]
            }
            val initials = remember(name) {
                name.trim()
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercaseChar().toString() }
                    .ifBlank { "H" }
            }
            Box(
                modifier = modifier
                    .background(Brush.linearGradient(palette))
                    .semantics { this.contentDescription = contentDescription },
                contentAlignment = Alignment.Center
            ) {
                // Subtle Ethiopian diamond watermark inside avatar fallback
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension * 0.38f
                    val path = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy)
                        lineTo(cx, cy + r)
                        lineTo(cx - r, cy)
                        close()
                    }
                    drawPath(
                        path = path,
                        color = Color.White.copy(alpha = 0.12f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                Text(
                    text = initials,
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White.copy(alpha = 0.94f),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun LanguageTogglePill(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    darkOverlay: Boolean = false
) {
    val containerColor = if (darkOverlay) {
        Color.Black.copy(alpha = 0.38f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (darkOverlay) {
        BrightGold.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppLanguage.entries.forEach { lang ->
            val selected = currentLanguage == lang
            val bgColor by animateColorAsState(
                targetValue = when {
                    selected && darkOverlay -> BrightGold
                    selected -> MaterialTheme.colorScheme.primary
                    else -> Color.Transparent
                },
                label = "langBg"
            )
            val txtColor = when {
                selected && darkOverlay -> DeepBurgundy
                selected -> MaterialTheme.colorScheme.onPrimary
                darkOverlay -> Color.White.copy(alpha = 0.9f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(bgColor)
                    .clickable { onSelectLanguage(lang) }
                    .testTag("lang_toggle_${lang.code}")
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = lang.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = txtColor
                )
            }
        }
    }
}

/**
 * Custom Canvas geometric Ethiopian woven tibeb diamond motif divider.
 */
@Composable
fun TibebDivider(
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
    primaryColor: Color = TibebGold,
    secondaryColor: Color = TerracottaRose
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val midY = size.height / 2f
        val step = 18.dp.toPx()
        val half = 4.dp.toPx()

        drawLine(
            color = primaryColor.copy(alpha = 0.25f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx()
        )

        var x = step / 2f
        var idx = 0
        while (x < size.width) {
            val diamond = Path().apply {
                moveTo(x, midY - half)
                lineTo(x + half, midY)
                lineTo(x, midY + half)
                lineTo(x - half, midY)
                close()
            }
            drawPath(
                path = diamond,
                color = if (idx % 2 == 0) primaryColor.copy(alpha = 0.72f) else secondaryColor.copy(alpha = 0.55f)
            )
            x += step
            idx++
        }
    }
}

@Composable
fun PremiumBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = TibebGold
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun EmptyStateIllustrated(
    illustrationResId: Int,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = illustrationResId),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(180.dp)
                .clip(RoundedCornerShape(28.dp))
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_state_action")
            ) {
                Text(text = actionLabel)
            }
        }
    }
}

@Composable
fun HabeshaBrandHeader(
    title: String,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            trailing?.invoke()
            LanguageTogglePill(
                currentLanguage = currentLanguage,
                onSelectLanguage = onSelectLanguage
            )
        }
    }
}
