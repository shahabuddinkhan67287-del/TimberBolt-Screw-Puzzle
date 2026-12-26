package com.example.game.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.model.ALL_ACHIEVEMENTS
import com.example.game.model.AchievementDef
import com.example.game.ui.GameUiState
import com.example.game.ui.components.CoinBadge
import com.example.ui.theme.WorkshopBrass
import com.example.ui.theme.WorkshopBrassBright
import com.example.ui.theme.WorkshopCardSurface
import com.example.ui.theme.WorkshopCream
import com.example.ui.theme.WorkshopEspresso
import com.example.ui.theme.WorkshopMutedText
import com.example.ui.theme.WorkshopSage

@Composable
fun AchievementsScreen(
    state: GameUiState,
    canClaimDaily: Boolean,
    progressFor: (AchievementDef) -> Int,
    onClaimDaily: () -> Unit,
    onClaimAchievement: (AchievementDef) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = state.activeTheme
    val stats = state.save.stats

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
                    Text("Trophies", style = MaterialTheme.typography.headlineLarge, color = WorkshopCream)
                    Text("Daily rewards, stats & feats", style = MaterialTheme.typography.bodyMedium, color = WorkshopMutedText)
                }
                CoinBadge(coins = state.save.coins, accent = theme.accent)
            }

            Spacer(Modifier.height(14.dp))

            // Daily Reward Banner
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(enabled = canClaimDaily, onClick = onClaimDaily)
                    .testTag("claim_daily_reward_card"),
                shape = RoundedCornerShape(22.dp),
                color = if (canClaimDaily) Color(0xF04B2D16) else WorkshopCardSurface,
                border = BorderStroke(1.3.dp, if (canClaimDaily) WorkshopBrassBright else theme.accent.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WorkshopBrass.copy(alpha = 0.2f),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.CardGiftcard, null, tint = WorkshopBrassBright, modifier = Modifier.size(24.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (canClaimDaily) "Daily Bonus Ready!" else "Daily Bonus Claimed",
                            style = MaterialTheme.typography.titleMedium,
                            color = WorkshopCream
                        )
                        val nextDay = (state.save.dailyRewardDay % 7) + 1
                        Text(
                            text = "Day $nextDay · +${40 + nextDay * 20} coins",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WorkshopMutedText
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (canClaimDaily) WorkshopBrassBright else Color.White.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = if (canClaimDaily) "CLAIM" else "DONE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (canClaimDaily) WorkshopEspresso else WorkshopMutedText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Player Statistics Grid
            Text("Player Statistics", style = MaterialTheme.typography.titleMedium, color = WorkshopBrassBright)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard("Cleared", stats.levelsCleared.toString(), Modifier.weight(1f))
                StatCard("Stars", stats.totalStars.toString(), Modifier.weight(1f))
                StatCard("Perfect", stats.perfectSolves.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard("Screws", stats.screwsRemoved.toString(), Modifier.weight(1f))
                StatCard("Best Streak", stats.bestStreak.toString(), Modifier.weight(1f))
                StatCard("Rush Best", stats.bestBrainRushScore.toString(), Modifier.weight(1f))
            }

            Spacer(Modifier.height(18.dp))
            Text("Achievements", style = MaterialTheme.typography.titleMedium, color = WorkshopBrassBright)
            Spacer(Modifier.height(8.dp))

            ALL_ACHIEVEMENTS.forEach { def ->
                val progress = progressFor(def)
                val complete = progress >= def.target
                val claimed = def.id in state.save.claimedAchievements
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = complete && !claimed) { onClaimAchievement(def) }
                        .testTag("achievement_${def.id}"),
                    shape = RoundedCornerShape(18.dp),
                    color = WorkshopCardSurface,
                    border = BorderStroke(
                        1.dp,
                        when {
                            claimed -> WorkshopSage.copy(alpha = 0.55f)
                            complete -> WorkshopBrassBright
                            else -> Color.White.copy(alpha = 0.14f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (claimed) Icons.Rounded.CheckCircle else Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = when {
                                claimed -> WorkshopSage
                                complete -> WorkshopBrassBright
                                else -> WorkshopMutedText.copy(alpha = 0.55f)
                            },
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(def.title, style = MaterialTheme.typography.titleMedium, color = WorkshopCream)
                            Text(def.description, style = MaterialTheme.typography.bodyMedium, color = WorkshopMutedText)
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { (progress.toFloat() / def.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (claimed) WorkshopSage else WorkshopBrassBright,
                                trackColor = Color.Black.copy(alpha = 0.35f),
                                strokeCap = StrokeCap.Round
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Surface(
                            shape = CircleShape,
                            color = when {
                                claimed -> WorkshopSage.copy(alpha = 0.22f)
                                complete -> WorkshopBrassBright
                                else -> Color.Black.copy(alpha = 0.32f)
                            }
                        ) {
                            Text(
                                text = if (claimed) "✓" else "+${def.rewardCoins}c",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (complete && !claimed) WorkshopEspresso else WorkshopCream,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = WorkshopCardSurface,
        border = BorderStroke(1.dp, WorkshopBrass.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = WorkshopBrassBright)
            Text(label, style = MaterialTheme.typography.labelSmall, color = WorkshopMutedText)
        }
    }
}
