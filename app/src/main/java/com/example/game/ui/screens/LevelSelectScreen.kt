package com.example.game.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.engine.LevelGenerator
import com.example.game.ui.GameUiState
import com.example.game.ui.components.CoinBadge
import com.example.game.ui.components.HeartsBadge
import com.example.game.ui.components.StarRow
import com.example.ui.theme.WorkshopBrassBright
import com.example.ui.theme.WorkshopCardSurface
import com.example.ui.theme.WorkshopCopper
import com.example.ui.theme.WorkshopCream
import com.example.ui.theme.WorkshopMutedText

private data class ChapterBand(val name: String, val range: IntRange)

private val CHAPTERS = listOf(
    ChapterBand("Workshop Basics", 1..10),
    ChapterBand("Artisan Joinery", 11..25),
    ChapterBand("Clockwork Layers", 26..50),
    ChapterBand("Geometric Mastery", 51..75),
    ChapterBand("Grandmaster Vault", 76..100)
)

@Composable
fun LevelSelectScreen(
    state: GameUiState,
    onSelectLevel: (Int) -> Unit,
    onOpenHearts: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val theme = state.activeTheme

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .fillMaxSize()
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "100 Levels",
                        style = MaterialTheme.typography.headlineLarge,
                        color = WorkshopCream
                    )
                    Text(
                        text = "${state.save.levelStars.size}/100 cleared · ${state.save.stats.totalStars} stars",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WorkshopMutedText
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeartsBadge(
                        hearts = state.save.hearts,
                        msUntilNextHeart = state.msUntilNextHeart,
                        onClick = onOpenHearts,
                        compact = true
                    )
                    CoinBadge(coins = state.save.coins, accent = theme.accent)
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                contentPadding = PaddingValues(bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                CHAPTERS.forEach { chapter ->
                    val diff = LevelGenerator.difficultyFor(chapter.range.first)
                    item(span = { GridItemSpan(5) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 2.dp, start = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = chapter.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = WorkshopBrassBright
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = diff.color.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, diff.color.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = diff.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = diff.color,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    items(chapter.range.toList(), key = { it }) { lvl ->
                        val unlocked = lvl <= state.save.highestUnlockedLevel
                        val stars = state.save.levelStars[lvl] ?: 0
                        val isBoss = lvl % 10 == 0
                        val isPerfect = lvl in state.save.perfectLevels
                        LevelTile(
                            level = lvl,
                            unlocked = unlocked,
                            stars = stars,
                            isBoss = isBoss,
                            isPerfect = isPerfect,
                            accent = theme.accent
                        ) {
                            if (unlocked) onSelectLevel(lvl)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelTile(
    level: Int,
    unlocked: Boolean,
    stars: Int,
    isBoss: Boolean,
    isPerfect: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val border = when {
        isBoss && unlocked -> WorkshopCopper
        isPerfect -> WorkshopBrassBright
        unlocked -> accent.copy(alpha = 0.5f)
        else -> Color.White.copy(alpha = 0.12f)
    }

    Surface(
        modifier = Modifier
            .aspectRatio(0.92f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = unlocked, onClick = onClick)
            .testTag("level_tile_$level"),
        shape = RoundedCornerShape(14.dp),
        color = if (unlocked) {
            if (isBoss) Color(0xE84B2118) else WorkshopCardSurface
        } else Color(0x991C110B),
        border = BorderStroke(if (isBoss && unlocked) 1.5.dp else 1.dp, border)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (!unlocked) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Locked level $level",
                    tint = WorkshopMutedText.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp)
                )
            } else {
                if (isBoss) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = "Boss level",
                        tint = WorkshopBrassBright,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(13.dp)
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = level.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (isBoss) WorkshopBrassBright else WorkshopCream
                    )
                    Spacer(Modifier.height(2.dp))
                    StarRow(stars = stars, starSize = 11.dp)
                }
            }
        }
    }
}
