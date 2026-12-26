package com.example.game.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.engine.HeartManager
import com.example.game.model.AppScreen
import com.example.game.model.MAX_HEARTS
import com.example.game.model.ScrewSkin
import com.example.game.model.WoodTheme
import com.example.ui.theme.WorkshopBrass
import com.example.ui.theme.WorkshopBrassBright
import com.example.ui.theme.WorkshopCardSurface
import com.example.ui.theme.WorkshopCream
import com.example.ui.theme.WorkshopCrimson
import com.example.ui.theme.WorkshopEspresso
import com.example.ui.theme.WorkshopMutedText

/**
 * Full-bleed atmospheric wooden workshop background adapting dynamically to all 8 WoodThemes.
 */
@Composable
fun WorkshopBackdrop(
    theme: WoodTheme,
    modifier: Modifier = Modifier,
    dimAlpha: Float = 0.44f,
    content: @Composable BoxScope.() -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_wood_workshop_bg)
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(theme.bgTop, theme.bgBottom)))
    ) {
        if (theme.useWorkshopPhoto) {
            AsyncImage(
                model = R.drawable.img_wood_workshop_bg,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF1F1108).copy(alpha = dimAlpha + 0.08f),
                                Color(0xFF1F1108).copy(alpha = dimAlpha * 0.65f),
                                Color(0xFF160B05).copy(alpha = dimAlpha + 0.25f)
                            )
                        )
                    )
            )
        } else {
            // Subtle organic slat lines & radial glow for non-photo themes
            Canvas(modifier = Modifier.fillMaxSize()) {
                val slats = 7
                val sw = size.width / slats
                for (i in 1 until slats) {
                    drawLine(
                        color = theme.grainLine.copy(alpha = 0.28f),
                        start = Offset(i * sw, 0f),
                        end = Offset(i * sw, size.height),
                        strokeWidth = 2f
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(theme.accentGlow.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.16f),
                        radius = size.width * 0.9f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.16f),
                    radius = size.width * 0.9f
                )
            }
        }
        content()
    }
}

@Composable
fun CoinBadge(
    coins: Int,
    modifier: Modifier = Modifier,
    accent: Color = WorkshopBrass
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = WorkshopCardSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MonetizationOn,
                contentDescription = "Coins",
                tint = WorkshopBrassBright,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = coins.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = WorkshopCream
            )
        }
    }
}

@Composable
fun HeartsBadge(
    hearts: Int,
    msUntilNextHeart: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val isOut = hearts <= 0
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("hearts_badge"),
        shape = RoundedCornerShape(50),
        color = if (isOut) WorkshopCrimson.copy(alpha = 0.25f) else WorkshopCardSurface,
        border = BorderStroke(1.dp, if (isOut) WorkshopCrimson else WorkshopCrimson.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 9.dp else 11.dp, vertical = if (compact) 5.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isOut) Icons.Rounded.FavoriteBorder else Icons.Rounded.Favorite,
                contentDescription = "Hearts: $hearts of $MAX_HEARTS",
                tint = WorkshopCrimson,
                modifier = Modifier.size(if (compact) 15.dp else 17.dp)
            )
            Text(
                text = if (compact) "$hearts" else "$hearts/$MAX_HEARTS",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = WorkshopCream
            )
            if (hearts < MAX_HEARTS && msUntilNextHeart > 0L) {
                Text(
                    text = HeartManager.formatCountdown(msUntilNextHeart),
                    style = MaterialTheme.typography.labelSmall,
                    color = WorkshopBrassBright
                )
            }
        }
    }
}

@Composable
fun StarRow(
    stars: Int,
    maxStars: Int = 3,
    starSize: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 1..maxStars) {
            val filled = i <= stars
            Icon(
                imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = null,
                tint = if (filled) WorkshopBrassBright else WorkshopMutedText.copy(alpha = 0.45f),
                modifier = Modifier.size(starSize)
            )
        }
    }
}

@Composable
fun BrassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    testTag: String = "primary_button",
    accentTop: Color = WorkshopBrassBright,
    accentBottom: Color = WorkshopBrass
) {
    Box(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(accentTop, accentBottom)))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = WorkshopEspresso,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = WorkshopEspresso
            )
        }
    }
}

@Composable
fun ScrewSkinPreviewDot(
    skin: ScrewSkin,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(Color.Black.copy(alpha = 0.35f), radius = r * 0.96f, center = center + Offset(1f, 3f))
        val brush = if (skin.isRainbow) {
            Brush.sweepGradient(
                listOf(
                    Color(0xFFFF6B8B),
                    Color(0xFFFFD86B),
                    Color(0xFF5EE89E),
                    Color(0xFF5AB8FF),
                    Color(0xFFC27AFF),
                    Color(0xFFFF6B8B)
                ),
                center = center
            )
        } else {
            Brush.radialGradient(
                listOf(skin.rimLight, skin.rimMid, skin.rimDark),
                center = center - Offset(r * 0.25f, r * 0.25f),
                radius = r * 1.4f
            )
        }
        drawCircle(brush = brush, radius = r * 0.92f, center = center)
        val arm = r * 0.45f
        val sw = r * 0.2f
        drawLine(skin.slotColor, center - Offset(arm, 0f), center + Offset(arm, 0f), sw, StrokeCap.Round)
        drawLine(skin.slotColor, center - Offset(0f, arm), center + Offset(0f, arm), sw, StrokeCap.Round)
    }
}

@Composable
fun WorkshopBottomNav(
    currentScreen: AppScreen,
    accent: Color,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xF025140B),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavPill(Icons.Rounded.Home, "Home", currentScreen == AppScreen.MENU, accent, "nav_home") {
                onNavigate(AppScreen.MENU)
            }
            NavPill(Icons.Rounded.GridView, "Levels", currentScreen == AppScreen.LEVEL_SELECT, accent, "nav_levels") {
                onNavigate(AppScreen.LEVEL_SELECT)
            }
            NavPill(Icons.Rounded.Palette, "Themes", currentScreen == AppScreen.COLLECTION, accent, "nav_themes") {
                onNavigate(AppScreen.COLLECTION)
            }
            NavPill(Icons.Rounded.EmojiEvents, "Trophies", currentScreen == AppScreen.ACHIEVEMENTS, accent, "nav_trophies") {
                onNavigate(AppScreen.ACHIEVEMENTS)
            }
        }
    }
}

@Composable
private fun NavPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) accent.copy(alpha = 0.2f) else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent else WorkshopMutedText,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) WorkshopCream else WorkshopMutedText
        )
    }
}

@Composable
fun FloatingToastBanner(
    message: String?,
    accent: Color,
    modifier: Modifier = Modifier
) {
    if (message == null) return
    Surface(
        modifier = modifier.padding(horizontal = 20.dp),
        shape = CircleShape,
        color = Color(0xF22B180D),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.7f)),
        shadowElevation = 8.dp
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = WorkshopCream,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
        )
    }
}
