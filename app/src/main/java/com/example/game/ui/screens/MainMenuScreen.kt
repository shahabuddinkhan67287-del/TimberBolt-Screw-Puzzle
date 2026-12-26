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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.model.GameMode
import com.example.game.ui.GameUiState
import com.example.game.ui.components.BrassPrimaryButton
import com.example.game.ui.components.CoinBadge
import com.example.game.ui.components.HeartsBadge
import com.example.ui.theme.WorkshopBrass
import com.example.ui.theme.WorkshopBrassBright
import com.example.ui.theme.WorkshopCardSurface
import com.example.ui.theme.WorkshopCopper
import com.example.ui.theme.WorkshopCream
import com.example.ui.theme.WorkshopMutedText
import com.example.ui.theme.WorkshopSage

@Composable
fun MainMenuScreen(
    state: GameUiState,
    onPlayNext: () -> Unit,
    onStartMode: (GameMode) -> Unit,
    onToggleMute: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHearts: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val theme = state.activeTheme
    val previewHero = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_timberbolt_hero)
    } else null

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 108.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            // Top bar: Coins, Streak, Mute, Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CoinBadge(coins = state.save.coins, accent = theme.accent)
                    HeartsBadge(
                        hearts = state.save.hearts,
                        msUntilNextHeart = state.msUntilNextHeart,
                        onClick = onOpenHearts
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = WorkshopCardSurface,
                        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Stars",
                                tint = WorkshopBrassBright,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = state.save.stats.totalStars.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = WorkshopCream
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.testTag("menu_mute_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = WorkshopCardSurface,
                            border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.35f)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (state.save.settings.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                    contentDescription = "Toggle audio",
                                    tint = WorkshopCream,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("menu_settings_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = WorkshopCardSurface,
                            border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.35f)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = WorkshopCream,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Hero Artwork Card with crisp Fraunces Title Overlay
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.5.dp, theme.accent.copy(alpha = 0.55f)),
                shadowElevation = 14.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9.2f)
                ) {
                    AsyncImage(
                        model = R.drawable.img_timberbolt_hero,
                        contentDescription = "TimberBolt wooden puzzle workshop",
                        placeholder = previewHero,
                        error = previewHero,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0x331B0E06),
                                        Color(0xAA211208),
                                        Color(0xE81C0E06)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "TimberBolt",
                            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = WorkshopCream
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "100 wooden puzzles · ${theme.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WorkshopBrassBright
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Primary Play CTA
            BrassPrimaryButton(
                text = "Play Level ${state.save.highestUnlockedLevel}",
                icon = Icons.Rounded.PlayArrow,
                onClick = onPlayNext,
                testTag = "play_button",
                accentTop = WorkshopBrassBright,
                accentBottom = theme.accent,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            // Daily Puzzle Banner Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onStartMode(GameMode.DAILY) }
                    .testTag("daily_puzzle_card"),
                shape = RoundedCornerShape(20.dp),
                color = WorkshopCardSurface,
                border = BorderStroke(1.dp, WorkshopBrass.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WorkshopBrass.copy(alpha = 0.2f),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = WorkshopBrassBright,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily Puzzle",
                            style = MaterialTheme.typography.titleMedium,
                            color = WorkshopCream
                        )
                        Text(
                            text = "Streak: ${state.save.stats.dailyStreak} days · +85 coins",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WorkshopMutedText
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Start daily puzzle",
                        tint = WorkshopBrassBright,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 2026 Game Modes Grid (2x2)
            Text(
                text = "Game Modes",
                style = MaterialTheme.typography.titleMedium,
                color = WorkshopCream,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModeTile(
                    title = "Zen Mode",
                    subtitle = "No timer · Relaxed",
                    icon = Icons.Rounded.SelfImprovement,
                    tint = WorkshopSage,
                    tag = "mode_zen",
                    modifier = Modifier.weight(1f)
                ) { onStartMode(GameMode.ZEN) }

                ModeTile(
                    title = "Brain Rush",
                    subtitle = "Best: ${state.save.stats.bestBrainRushScore}",
                    icon = Icons.Rounded.Bolt,
                    tint = WorkshopBrassBright,
                    tag = "mode_rush",
                    modifier = Modifier.weight(1f)
                ) { onStartMode(GameMode.BRAIN_RUSH) }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModeTile(
                    title = "Challenge",
                    subtitle = "Strict rules",
                    icon = Icons.Rounded.LocalFireDepartment,
                    tint = WorkshopCopper,
                    tag = "mode_challenge",
                    modifier = Modifier.weight(1f)
                ) { onStartMode(GameMode.CHALLENGE) }

                ModeTile(
                    title = "Endless",
                    subtitle = "Best: #${state.save.stats.bestEndlessLevel}",
                    icon = Icons.Rounded.AllInclusive,
                    tint = Color(0xFF7BC8E8),
                    tag = "mode_endless",
                    modifier = Modifier.weight(1f)
                ) { onStartMode(GameMode.ENDLESS) }
            }
        }
    }
}

@Composable
private fun ModeTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(20.dp),
        color = WorkshopCardSurface,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tint.copy(alpha = 0.18f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = tint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = WorkshopCream
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = WorkshopMutedText
            )
        }
    }
}
