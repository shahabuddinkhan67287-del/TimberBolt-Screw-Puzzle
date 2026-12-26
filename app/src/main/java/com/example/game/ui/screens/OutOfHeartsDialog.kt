package com.example.game.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.game.engine.HeartManager
import com.example.game.model.MAX_HEARTS
import com.example.game.model.REWARDED_AD_HEART_BONUS
import com.example.game.ui.components.BrassPrimaryButton
import com.example.ui.theme.WorkshopBrass
import com.example.ui.theme.WorkshopBrassBright
import com.example.ui.theme.WorkshopCream
import com.example.ui.theme.WorkshopCrimson
import com.example.ui.theme.WorkshopMutedText
import com.example.ui.theme.WorkshopSage
import kotlinx.coroutines.delay

/**
 * Recovery & status sheet for the Heart System.
 * Never forces ads — players can wait for regeneration, claim a daily free heart,
 * or optionally watch a clearly labeled test-mode rewarded ad.
 */
@Composable
fun OutOfHeartsDialog(
    hearts: Int,
    msUntilNextHeart: Long,
    canClaimDailyFreeHeart: Boolean,
    isAdTestMode: Boolean,
    onWatchAd: () -> Unit,
    onClaimDailyFreeHeart: () -> Unit,
    onDismiss: () -> Unit
) {
    val isOut = hearts <= 0
    val pulse by rememberInfiniteTransition(label = "heart_pulse").animateFloat(
        initialValue = 1f,
        targetValue = if (isOut) 1.12f else 1.04f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "heart_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 390.dp)
                .testTag("hearts_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFA2B180D),
            border = BorderStroke(1.5.dp, if (isOut) WorkshopCrimson.copy(alpha = 0.8f) else WorkshopBrass.copy(alpha = 0.65f)),
            shadowElevation = 22.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = if (isOut) Icons.Rounded.FavoriteBorder else Icons.Rounded.Favorite,
                    contentDescription = "Hearts",
                    tint = WorkshopCrimson,
                    modifier = Modifier
                        .size(48.dp)
                        .scale(pulse)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (isOut) "Out of Hearts" else "Workshop Hearts",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = WorkshopCream
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 1..MAX_HEARTS) {
                        val filled = i <= hearts
                        Icon(
                            imageVector = if (filled) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = if (filled) WorkshopCrimson else WorkshopMutedText.copy(alpha = 0.45f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (hearts < MAX_HEARTS) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, WorkshopBrass.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Schedule, null, tint = WorkshopBrassBright, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Next heart in ${HeartManager.formatCountdown(msUntilNextHeart)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WorkshopBrassBright
                            )
                        }
                    }
                } else {
                    Text(
                        text = "All $MAX_HEARTS hearts are full!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WorkshopSage
                    )
                }

                Spacer(Modifier.height(18.dp))

                if (hearts < MAX_HEARTS) {
                    if (isAdTestMode) {
                        Surface(
                            shape = CircleShape,
                            color = WorkshopBrass.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, WorkshopBrass.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "TEST AD MODE · Preview Simulation",
                                style = MaterialTheme.typography.labelSmall,
                                color = WorkshopBrassBright,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    BrassPrimaryButton(
                        text = "Watch Ad (+$REWARDED_AD_HEART_BONUS Hearts)",
                        onClick = onWatchAd,
                        icon = Icons.Rounded.PlayCircle,
                        testTag = "watch_ad_hearts_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = canClaimDailyFreeHeart, onClick = onClaimDailyFreeHeart)
                            .testTag("daily_free_heart_button"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (canClaimDailyFreeHeart) WorkshopSage.copy(alpha = 0.25f) else Color(0xFF331F14),
                        border = BorderStroke(
                            1.dp,
                            if (canClaimDailyFreeHeart) WorkshopSage else WorkshopMutedText.copy(alpha = 0.25f)
                        )
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.CardGiftcard,
                                null,
                                tint = if (canClaimDailyFreeHeart) WorkshopSage else WorkshopMutedText,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (canClaimDailyFreeHeart) "Daily Free Heart (+1)" else "Daily Free Heart Claimed",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (canClaimDailyFreeHeart) WorkshopCream else WorkshopMutedText
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onDismiss)
                        .testTag("hearts_wait_close_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF422718),
                    border = BorderStroke(1.dp, WorkshopBrass.copy(alpha = 0.45f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isOut) "Wait for Regeneration" else "Close",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = WorkshopCream
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clearly labeled TEST MODE rewarded ad overlay.
 * Strictly requires the player to wait for the full 5-second countdown before awarding hearts.
 * Closing or skipping early triggers [onFinish] with `completedFullView = false` (0 hearts).
 */
@Composable
fun RewardedAdPreviewDialog(
    onFinish: (completedFullView: Boolean) -> Unit
) {
    val durationMs = 5000L
    var elapsedMs by remember { mutableStateOf(0L) }
    var progress by remember { mutableFloatStateOf(0f) }
    val completed = elapsedMs >= durationMs

    LaunchedEffect(Unit) {
        val step = 100L
        while (elapsedMs < durationMs) {
            delay(step)
            elapsedMs = (elapsedMs + step).coerceAtMost(durationMs)
            progress = elapsedMs.toFloat() / durationMs.toFloat()
        }
    }

    val secsLeft = ((durationMs - elapsedMs + 999L) / 1000L).coerceAtLeast(0L)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE0F0A06))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 390.dp)
                .testTag("rewarded_ad_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF1F1610),
            border = BorderStroke(1.5.dp, WorkshopBrassBright.copy(alpha = 0.7f)),
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = WorkshopBrass.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, WorkshopBrassBright)
                    ) {
                        Text(
                            text = "TEST AD MODE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = WorkshopBrassBright,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onFinish(completed) }
                            .testTag("ad_close_button"),
                        color = Color.Transparent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = if (completed) "Close and claim reward" else "Skip ad without reward",
                                tint = WorkshopCream,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF332014)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = if (completed) WorkshopSage else WorkshopCrimson,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (completed) "Reward Ready!" else "Simulated Rewarded Ad",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WorkshopCream
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (completed) {
                                "Tap below to claim +$REWARDED_AD_HEART_BONUS Hearts."
                            } else {
                                "No real ad network configured.\nFinish countdown (${secsLeft}s) to earn +$REWARDED_AD_HEART_BONUS Hearts."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = WorkshopMutedText,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (completed) WorkshopSage else WorkshopBrassBright,
                    trackColor = Color.Black.copy(alpha = 0.45f),
                    strokeCap = StrokeCap.Round
                )

                Spacer(Modifier.height(18.dp))

                if (completed) {
                    BrassPrimaryButton(
                        text = "Claim +$REWARDED_AD_HEART_BONUS Hearts",
                        onClick = { onFinish(true) },
                        icon = Icons.Rounded.Favorite,
                        testTag = "ad_claim_reward_button",
                        accentTop = WorkshopSage,
                        accentBottom = Color(0xFF36916A),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onFinish(false) }
                            .testTag("ad_skip_early_button"),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF422718),
                        border = BorderStroke(1.dp, WorkshopCrimson.copy(alpha = 0.55f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Close Early (No Reward)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = WorkshopCream
                            )
                        }
                    }
                }
            }
        }
    }
}
