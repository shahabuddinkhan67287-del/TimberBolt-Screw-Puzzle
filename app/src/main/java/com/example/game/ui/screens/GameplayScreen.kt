package com.example.game.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.game.engine.HeartManager
import com.example.game.model.GameMode
import com.example.game.model.GameStatus
import com.example.game.model.MAX_HEARTS
import com.example.game.model.PowerUpType
import com.example.game.ui.GameUiState
import com.example.game.ui.canvas.TimberBoardCanvas
import com.example.game.ui.components.BrassPrimaryButton
import com.example.game.ui.components.FloatingToastBanner
import com.example.game.ui.components.HeartsBadge
import com.example.game.ui.components.StarRow
import com.example.ui.theme.WorkshopBrass
import com.example.ui.theme.WorkshopBrassBright
import com.example.ui.theme.WorkshopCardSurface
import com.example.ui.theme.WorkshopCopper
import com.example.ui.theme.WorkshopCream
import com.example.ui.theme.WorkshopCrimson
import com.example.ui.theme.WorkshopEspresso
import com.example.ui.theme.WorkshopMutedText

@Composable
fun GameplayScreen(
    state: GameUiState,
    onBoardTap: (Float, Float) -> Unit,
    onTraySlotTap: (Int) -> Unit,
    onPowerUp: (PowerUpType) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onNextLevel: () -> Unit,
    onBackHome: () -> Unit,
    onOpenHearts: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val theme = state.activeTheme
    val spec = state.level

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top HUD Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onPause,
                    modifier = Modifier.testTag("pause_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = WorkshopCardSurface,
                        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.45f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Pause, "Pause", tint = WorkshopCream, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (spec?.isBoss == true) {
                            Icon(
                                Icons.Rounded.WorkspacePremium,
                                null,
                                tint = WorkshopBrassBright,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        val headerText = when (state.mode) {
                            GameMode.CLASSIC -> "Level ${spec?.number ?: 1}"
                            GameMode.ZEN -> "Zen · #${spec?.number ?: 1}"
                            GameMode.BRAIN_RUSH -> "Rush · ${state.score} pts"
                            GameMode.DAILY -> "Daily Puzzle"
                            GameMode.CHALLENGE -> spec?.challengeRule?.label ?: "Challenge"
                            GameMode.ENDLESS -> "Endless #${state.endlessCounter}"
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = WorkshopCream
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { state.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = theme.accent,
                        trackColor = Color.Black.copy(alpha = 0.38f),
                        strokeCap = StrokeCap.Round
                    )
                }

                IconButton(
                    onClick = onRestart,
                    modifier = Modifier.testTag("restart_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = WorkshopCardSurface,
                        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.45f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Refresh, "Restart", tint = WorkshopCream, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // Secondary Compact Info Pills (Hearts, Difficulty, Open Holes, Timer, Moves)
            val openHoleCount = state.emptyHoles.count { !it.isCovered && it.occupiedByScrewId == null }
            Row(
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 2.dp)
                    .widthIn(max = 620.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeartsBadge(
                    hearts = state.save.hearts,
                    msUntilNextHeart = state.msUntilNextHeart,
                    onClick = onOpenHearts,
                    compact = true
                )
                spec?.difficulty?.let { diff ->
                    Surface(
                        shape = CircleShape,
                        color = diff.color.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, diff.color.copy(alpha = 0.58f))
                    ) {
                        Text(
                            text = diff.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = diff.color,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (openHoleCount <= 1) WorkshopCrimson.copy(alpha = 0.28f) else WorkshopCardSurface,
                    border = BorderStroke(
                        1.dp,
                        if (openHoleCount <= 1) WorkshopCrimson else theme.accent.copy(alpha = 0.4f)
                    )
                ) {
                    Text(
                        text = "$openHoleCount open ${if (openHoleCount == 1) "hole" else "holes"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (openHoleCount <= 1) Color(0xFFFFB2B8) else WorkshopCream,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if ((spec?.timeLimitSeconds ?: 0) > 0) {
                    val secs = state.timeRemaining.toInt()
                    Surface(
                        shape = CircleShape,
                        color = if (secs <= 10) WorkshopCrimson.copy(alpha = 0.35f) else WorkshopCardSurface,
                        border = BorderStroke(1.dp, if (secs <= 10) WorkshopCrimson else theme.accent.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Timer, null, tint = WorkshopCream, modifier = Modifier.size(13.dp))
                            Text("${secs}s", style = MaterialTheme.typography.labelSmall, color = WorkshopCream)
                        }
                    }
                }
                if ((spec?.moveLimit ?: 0) > 0) {
                    val left = ((spec?.moveLimit ?: 0) - state.movesUsed).coerceAtLeast(0)
                    Surface(
                        shape = CircleShape,
                        color = WorkshopCardSurface,
                        border = BorderStroke(1.dp, WorkshopCopper.copy(alpha = 0.6f))
                    ) {
                        Text(
                            "$left moves",
                            style = MaterialTheme.typography.labelSmall,
                            color = WorkshopBrassBright,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
                if (state.slowMoRemaining > 0f) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1D4E5F),
                        border = BorderStroke(1.dp, Color(0xFF7BE8FF))
                    ) {
                        Text(
                            "SLOW ${state.slowMoRemaining.toInt()}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
                if (state.selectedTrayScrewId != null) {
                    Surface(
                        shape = CircleShape,
                        color = WorkshopBrass.copy(alpha = 0.24f),
                        border = BorderStroke(1.dp, WorkshopBrassBright)
                    ) {
                        Text(
                            "Tap a glowing hole",
                            style = MaterialTheme.typography.labelSmall,
                            color = WorkshopBrassBright,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Friendly one-line onboarding tip on Level 1
            if (state.mode == GameMode.CLASSIC && spec?.number == 1 && state.movesUsed == 0 && state.selectedTrayScrewId == null) {
                Text(
                    text = "Tap a screw to pick up · place it in any glowing empty hole!",
                    style = MaterialTheme.typography.labelSmall,
                    color = WorkshopBrassBright,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }

            // Main Wooden Board Canvas with graceful level entrance transition
            val enterProgress = remember(state.levelTransitionSeq) { Animatable(0f) }
            LaunchedEffect(state.levelTransitionSeq) {
                enterProgress.snapTo(0f)
                enterProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .padding(vertical = 4.dp)
                    .graphicsLayer {
                        val p = enterProgress.value
                        alpha = 0.25f + 0.75f * p
                        scaleX = 0.94f + 0.06f * p
                        scaleY = 0.94f + 0.06f * p
                        translationY = (1f - p) * 32f
                    }
            ) {
                TimberBoardCanvas(
                    theme = theme,
                    skin = state.activeSkin,
                    quality = state.save.settings.graphicsQuality,
                    planks = state.planks,
                    screws = state.screws,
                    emptyHoles = state.emptyHoles,
                    flyingScrews = state.flyingScrews,
                    particles = state.particles,
                    floatingTexts = state.floatingTexts,
                    holeFlashes = state.holeFlashes,
                    hintScrewId = state.hintScrewId,
                    revealOrder = state.revealOrder,
                    selectedTrayScrewId = state.selectedTrayScrewId,
                    removerActive = state.removerActive,
                    shakeOffsetX = state.shakeOffsetX,
                    shakeOffsetY = state.shakeOffsetY,
                    cameraZoom = state.cameraZoom,
                    cameraFocusX = state.cameraFocusX,
                    cameraFocusY = state.cameraFocusY,
                    debugMode = state.save.settings.debugMode,
                    timeSeconds = state.elapsedTime,
                    onBoardTap = onBoardTap
                )

                // Animated golden combo banner for consecutive plank releases
                val comboLabel = state.comboLabel
                if (comboLabel != null && state.comboPulse > 0.02f) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xE63D220D),
                        border = BorderStroke(1.5.dp, WorkshopBrassBright),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 56.dp)
                            .graphicsLayer {
                                val pop = 0.86f + 0.22f * state.comboPulse
                                scaleX = pop
                                scaleY = pop
                                alpha = (state.comboPulse * 1.6f).coerceIn(0f, 1f)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = WorkshopBrassBright, modifier = Modifier.size(16.dp))
                            Text(
                                text = comboLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = WorkshopBrassBright
                            )
                        }
                    }
                }

                FloatingToastBanner(
                    message = state.toastMessage,
                    accent = theme.accent,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                )
            }

            // 8 Working Power-Ups Dock (horizontally scrollable, all >=48dp touch targets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PowerUpChip(PowerUpType.UNDO, Icons.AutoMirrored.Rounded.Undo, state, onPowerUp)
                PowerUpChip(PowerUpType.HINT, Icons.Rounded.Lightbulb, state, onPowerUp)
                PowerUpChip(PowerUpType.EXTRA_SLOT, Icons.Rounded.AddCircleOutline, state, onPowerUp)
                PowerUpChip(PowerUpType.REMOVER, Icons.Rounded.Build, state, onPowerUp)
                PowerUpChip(PowerUpType.MAGNET, Icons.Rounded.AutoFixHigh, state, onPowerUp)
                PowerUpChip(PowerUpType.SHUFFLE, Icons.Rounded.Shuffle, state, onPowerUp)
                PowerUpChip(PowerUpType.REVEAL, Icons.Rounded.Visibility, state, onPowerUp)
                PowerUpChip(PowerUpType.SLOW_MO, Icons.Rounded.SlowMotionVideo, state, onPowerUp)
            }
        }

        // ---- Pause Overlay ----
        AnimatedVisibility(visible = state.status == GameStatus.PAUSED, enter = fadeIn(), exit = fadeOut()) {
            ModalScrim {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Paused", style = MaterialTheme.typography.headlineLarge, color = WorkshopCream)
                    Spacer(Modifier.height(18.dp))
                    BrassPrimaryButton("Resume", onResume, icon = Icons.Rounded.PlayArrow, testTag = "resume_button", modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    SecondaryModalButton("Restart", Icons.Rounded.Refresh, onRestart, "pause_restart_button")
                    Spacer(Modifier.height(10.dp))
                    SecondaryModalButton("Home", Icons.AutoMirrored.Rounded.ArrowBack, onBackHome, "pause_home_button")
                }
            }
        }

        // ---- Victory Overlay ----
        AnimatedVisibility(
            visible = state.status == GameStatus.WON && state.victory != null,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.86f, animationSpec = spring(dampingRatio = 0.62f, stiffness = 280f)),
            exit = fadeOut(tween(180))
        ) {
            val v = state.victory
            if (v != null) {
                val starPop = remember(v.score, v.stars) { Animatable(0f) }
                LaunchedEffect(v.score, v.stars) {
                    starPop.snapTo(0f)
                    starPop.animateTo(1f, animationSpec = spring(dampingRatio = 0.52f, stiffness = 240f))
                }
                ModalScrim {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (v.isPerfect) {
                            Surface(
                                shape = CircleShape,
                                color = WorkshopBrass.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, WorkshopBrassBright)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, null, tint = WorkshopBrassBright, modifier = Modifier.size(15.dp))
                                    Text("Perfect Solve!", style = MaterialTheme.typography.labelSmall, color = WorkshopBrassBright)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(
                            text = if (v.isBoss) "Boss Cleared!" else "Crafted!",
                            style = MaterialTheme.typography.displayMedium,
                            color = WorkshopCream
                        )
                        Spacer(Modifier.height(10.dp))
                        StarRow(
                            stars = v.stars,
                            starSize = 38.dp,
                            modifier = Modifier
                                .scale(0.68f + 0.32f * starPop.value)
                                .alpha(starPop.value.coerceIn(0f, 1f))
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatPill("Score", v.score.toString())
                            StatPill("Moves", v.movesUsed.toString())
                            StatPill("Coins", "+${v.coinsEarned}")
                        }
                        Spacer(Modifier.height(20.dp))
                        BrassPrimaryButton(
                            text = if (state.mode == GameMode.DAILY) "Back Home" else "Next Level",
                            onClick = onNextLevel,
                            icon = Icons.Rounded.PlayArrow,
                            testTag = "next_level_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        SecondaryModalButton("Replay", Icons.Rounded.Refresh, onRestart, "win_replay_button")
                    }
                }
            }
        }

        // ---- Failure Recovery Overlay (Deadlock / Timeout / Out of Moves) ----
        val failed = state.status == GameStatus.FAILED_DEADLOCK ||
            state.status == GameStatus.FAILED_TIMEOUT ||
            state.status == GameStatus.FAILED_OUT_OF_MOVES
        AnimatedVisibility(
            visible = failed,
            enter = fadeIn(tween(240)) + slideInVertically(initialOffsetY = { it / 10 }, animationSpec = tween(280, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(180))
        ) {
            val heartScale = remember(state.heartLossAnimSeq) { Animatable(1.55f) }
            LaunchedEffect(state.heartLossAnimSeq) {
                heartScale.animateTo(1f, animationSpec = spring(dampingRatio = 0.45f, stiffness = 320f))
            }
            val title = when (state.status) {
                GameStatus.FAILED_DEADLOCK -> "Level Failed"
                GameStatus.FAILED_TIMEOUT -> "Time's Up"
                else -> "Out of Moves"
            }
            val msg = state.failureReason ?: when (state.status) {
                GameStatus.FAILED_DEADLOCK -> "Wrong move created an unsolvable deadlock."
                GameStatus.FAILED_TIMEOUT -> "Give it another swift run!"
                else -> "Try moving screws to open holes strategically."
            }
            ModalScrim(borderColor = WorkshopCrimson.copy(alpha = 0.72f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = WorkshopCrimson.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, WorkshopCrimson),
                        modifier = Modifier.scale(heartScale.value)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.HeartBroken, null, tint = WorkshopCrimson, modifier = Modifier.size(18.dp))
                            Text(
                                text = "-1 Heart · ${state.save.hearts}/$MAX_HEARTS left",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFFB2B8)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(title, style = MaterialTheme.typography.headlineLarge, color = WorkshopCream)
                    Spacer(Modifier.height(6.dp))
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = WorkshopMutedText, textAlign = TextAlign.Center)
                    if (state.save.hearts < MAX_HEARTS && state.msUntilNextHeart > 0L) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Next heart in ${HeartManager.formatCountdown(state.msUntilNextHeart)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WorkshopBrassBright
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    if (state.canUndo) {
                        SecondaryModalButton("Undo Last Move", Icons.AutoMirrored.Rounded.Undo, { onPowerUp(PowerUpType.UNDO) }, "recover_undo")
                        Spacer(Modifier.height(10.dp))
                    }
                    if (state.save.hearts <= 0) {
                        BrassPrimaryButton(
                            text = "Recover Hearts",
                            onClick = onOpenHearts,
                            icon = Icons.Rounded.Favorite,
                            testTag = "fail_get_hearts_button",
                            accentTop = Color(0xFFFF7A85),
                            accentBottom = WorkshopCrimson,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        BrassPrimaryButton(
                            text = "Retry Level",
                            onClick = onRestart,
                            icon = Icons.Rounded.Refresh,
                            testTag = "fail_retry_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PowerUpChip(
    type: PowerUpType,
    icon: ImageVector,
    state: GameUiState,
    onPowerUp: (PowerUpType) -> Unit
) {
    val count = state.save.powerUpCounts[type] ?: 0
    val active = (type == PowerUpType.REMOVER && state.removerActive) ||
        (type == PowerUpType.SLOW_MO && state.slowMoRemaining > 0f)
    Surface(
        modifier = Modifier
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onPowerUp(type) }
            .testTag("powerup_${type.name.lowercase()}"),
        shape = RoundedCornerShape(16.dp),
        color = if (active) WorkshopBrass else WorkshopCardSurface,
        border = BorderStroke(1.dp, if (active) WorkshopBrassBright else state.activeTheme.accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = type.displayName,
                    tint = if (active) WorkshopEspresso else WorkshopBrassBright,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (count > 0) count.toString() else "${type.coinCost}c",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) WorkshopEspresso else WorkshopCream
                )
            }
            Text(
                text = type.displayName,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (active) WorkshopEspresso else WorkshopMutedText
            )
        }
    }
}

@Composable
private fun ModalScrim(
    borderColor: Color = WorkshopBrass.copy(alpha = 0.65f),
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFA2B180D),
            border = BorderStroke(1.5.dp, borderColor),
            shadowElevation = 20.dp
        ) {
            Box(modifier = Modifier.padding(24.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SecondaryModalButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF422718),
        border = BorderStroke(1.dp, WorkshopBrass.copy(alpha = 0.45f))
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = WorkshopCream, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.titleMedium, color = WorkshopCream)
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = WorkshopBrassBright)
        Text(label, style = MaterialTheme.typography.labelSmall, color = WorkshopMutedText)
    }
}
