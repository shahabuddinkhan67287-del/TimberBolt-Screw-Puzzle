package com.example.game.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.model.ScrewSkin
import com.example.game.model.WoodTheme
import com.example.game.ui.GameUiState
import com.example.game.ui.components.CoinBadge
import com.example.game.ui.components.ScrewSkinPreviewDot
import com.example.ui.theme.WorkshopBrassBright
import com.example.ui.theme.WorkshopCardSurface
import com.example.ui.theme.WorkshopCream
import com.example.ui.theme.WorkshopMutedText

@Composable
fun CollectionScreen(
    state: GameUiState,
    onSelectTheme: (WoodTheme) -> Unit,
    onSelectSkin: (ScrewSkin) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTheme = state.activeTheme

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 10.dp, bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Collection", style = MaterialTheme.typography.headlineLarge, color = WorkshopCream)
                    Text("Wood themes & custom screws", style = MaterialTheme.typography.bodyMedium, color = WorkshopMutedText)
                }
                CoinBadge(coins = state.save.coins, accent = activeTheme.accent)
            }

            Spacer(Modifier.height(18.dp))
            Text("Wood Themes (${state.save.unlockedThemes.size}/${WoodTheme.entries.size})", style = MaterialTheme.typography.titleMedium, color = WorkshopBrassBright)
            Spacer(Modifier.height(10.dp))

            WoodTheme.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { theme ->
                        val unlocked = theme.id in state.save.unlockedThemes
                        val equipped = theme.id == state.save.selectedThemeId
                        ThemeCard(
                            theme = theme,
                            unlocked = unlocked,
                            equipped = equipped,
                            modifier = Modifier.weight(1f)
                        ) { onSelectTheme(theme) }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Screw Skins (${state.save.unlockedSkins.size}/${ScrewSkin.entries.size})", style = MaterialTheme.typography.titleMedium, color = WorkshopBrassBright)
            Spacer(Modifier.height(10.dp))

            ScrewSkin.entries.forEach { skin ->
                val unlocked = skin.id in state.save.unlockedSkins
                val equipped = skin.id == state.save.selectedSkinId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectSkin(skin) }
                        .testTag("skin_card_${skin.id}"),
                    shape = RoundedCornerShape(18.dp),
                    color = WorkshopCardSurface,
                    border = BorderStroke(
                        if (equipped) 1.8.dp else 1.dp,
                        if (equipped) activeTheme.accent else activeTheme.accent.copy(alpha = 0.25f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ScrewSkinPreviewDot(skin = skin, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(skin.displayName, style = MaterialTheme.typography.titleMedium, color = WorkshopCream)
                            Text(
                                text = when {
                                    equipped -> "Equipped"
                                    unlocked -> "Tap to equip"
                                    else -> "Unlock for ${skin.cost} coins"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (equipped) WorkshopBrassBright else WorkshopMutedText
                            )
                        }
                        if (equipped) {
                            Icon(Icons.Rounded.CheckCircle, "Equipped", tint = WorkshopBrassBright, modifier = Modifier.size(24.dp))
                        } else if (!unlocked) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF472C1A)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Rounded.MonetizationOn, null, tint = WorkshopBrassBright, modifier = Modifier.size(14.dp))
                                    Text(skin.cost.toString(), style = MaterialTheme.typography.labelSmall, color = WorkshopCream)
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
private fun ThemeCard(
    theme: WoodTheme,
    unlocked: Boolean,
    equipped: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("theme_card_${theme.id}"),
        shape = RoundedCornerShape(20.dp),
        color = WorkshopCardSurface,
        border = BorderStroke(
            if (equipped) 2.dp else 1.dp,
            if (equipped) theme.accent else Color.White.copy(alpha = 0.16f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(theme.boardSurface, theme.plankMid, theme.plankDark))),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.verticalGradient(listOf(theme.plankLight, theme.plankDark)))
                )
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(theme.accent)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = theme.displayName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = WorkshopCream
            )
            Text(
                text = theme.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = WorkshopMutedText
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    equipped -> "EQUIPPED"
                    unlocked -> "EQUIP"
                    else -> "${theme.cost} coins"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = if (equipped) theme.accent else WorkshopBrassBright
            )
        }
    }
}
