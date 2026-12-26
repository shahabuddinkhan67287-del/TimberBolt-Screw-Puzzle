package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.model.AppScreen
import com.example.game.model.GameMode
import com.example.game.ui.GameViewModel
import com.example.game.ui.components.FloatingToastBanner
import com.example.game.ui.components.WorkshopBackdrop
import com.example.game.ui.components.WorkshopBottomNav
import com.example.game.ui.screens.AchievementsScreen
import com.example.game.ui.screens.CollectionScreen
import com.example.game.ui.screens.GameplayScreen
import com.example.game.ui.screens.LevelSelectScreen
import com.example.game.ui.screens.MainMenuScreen
import com.example.game.ui.screens.OutOfHeartsDialog
import com.example.game.ui.screens.RewardedAdPreviewDialog
import com.example.game.ui.screens.SettingsDialog
import com.example.ui.theme.TimberBoltTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TimberBoltTheme {
                TimberBoltApp()
            }
        }
    }
}

@Composable
private fun TimberBoltApp(vm: GameViewModel = viewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()

    // Drive smooth 60 FPS physics loop ONLY during active gameplay (zero idle drain on Hub/Menu/Paused screens!)
    val runFrameLoop = state.currentScreen == AppScreen.GAMEPLAY && state.status != com.example.game.model.GameStatus.PAUSED
    LaunchedEffect(runFrameLoop) {
        if (!runFrameLoop) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = (frameNanos - lastNanos) / 1_000_000_000f
                    vm.onFrameTick(dt)
                }
                lastNanos = frameNanos
            }
        }
    }

    // Intercept system back cleanly across secondary screens & pause dialogs
    BackHandler(enabled = state.currentScreen != AppScreen.MENU || state.settingsOpen) {
        vm.goBack()
    }

    WorkshopBackdrop(theme = state.activeTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            Crossfade(targetState = state.currentScreen, label = "screen_crossfade") { screen ->
                when (screen) {
                    AppScreen.MENU -> MainMenuScreen(
                        state = state,
                        onPlayNext = vm::playNextCampaignLevel,
                        onStartMode = { mode ->
                            when (mode) {
                                GameMode.ZEN -> vm.startLevel(state.save.highestUnlockedLevel, GameMode.ZEN)
                                GameMode.BRAIN_RUSH -> vm.startLevel(1, GameMode.BRAIN_RUSH)
                                GameMode.DAILY -> vm.startLevel(1, GameMode.DAILY)
                                GameMode.CHALLENGE -> vm.startLevel(1, GameMode.CHALLENGE)
                                GameMode.ENDLESS -> vm.startLevel(1, GameMode.ENDLESS)
                                GameMode.CLASSIC -> vm.playNextCampaignLevel()
                            }
                        },
                        onToggleMute = { vm.updateSettings { it.copy(muted = !it.muted) } },
                        onOpenSettings = { vm.setSettingsOpen(true) },
                        onOpenHearts = vm::openHeartsDialog
                    )

                    AppScreen.LEVEL_SELECT -> LevelSelectScreen(
                        state = state,
                        onSelectLevel = { lvl -> vm.startLevel(lvl, GameMode.CLASSIC) },
                        onOpenHearts = vm::openHeartsDialog
                    )

                    AppScreen.GAMEPLAY -> GameplayScreen(
                        state = state,
                        onBoardTap = vm::onBoardTap,
                        onTraySlotTap = vm::onTraySlotTap,
                        onPowerUp = vm::activatePowerUp,
                        onPause = vm::pauseGame,
                        onResume = vm::resumeGame,
                        onRestart = vm::restartCurrentLevel,
                        onNextLevel = vm::playNextAfterWin,
                        onBackHome = { vm.navigate(AppScreen.MENU) },
                        onOpenHearts = vm::openHeartsDialog
                    )

                    AppScreen.COLLECTION -> CollectionScreen(
                        state = state,
                        onSelectTheme = vm::selectOrUnlockTheme,
                        onSelectSkin = vm::selectOrUnlockSkin
                    )

                    AppScreen.ACHIEVEMENTS -> AchievementsScreen(
                        state = state,
                        canClaimDaily = vm.canClaimDailyReward(),
                        progressFor = vm::progressForAchievement,
                        onClaimDaily = vm::claimDailyReward,
                        onClaimAchievement = vm::claimAchievement
                    )
                }
            }

            // Show floating toast outside gameplay (gameplay renders it inside board bounds)
            if (state.currentScreen != AppScreen.GAMEPLAY) {
                FloatingToastBanner(
                    message = state.toastMessage,
                    accent = state.activeTheme.accent,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp)
                )
            }

            // Persistent rounded workshop bottom navigation on hub screens
            if (state.currentScreen != AppScreen.GAMEPLAY) {
                WorkshopBottomNav(
                    currentScreen = state.currentScreen,
                    accent = state.activeTheme.accent,
                    onNavigate = vm::navigate,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            if (state.settingsOpen) {
                SettingsDialog(
                    settings = state.save.settings,
                    onUpdate = vm::updateSettings,
                    onDismiss = { vm.setSettingsOpen(false) }
                )
            }

            if (state.outOfHeartsOpen) {
                OutOfHeartsDialog(
                    hearts = state.save.hearts,
                    msUntilNextHeart = state.msUntilNextHeart,
                    canClaimDailyFreeHeart = vm.canClaimDailyFreeHeart(),
                    isAdTestMode = state.isAdTestMode,
                    onWatchAd = vm::startRewardedAdForHearts,
                    onClaimDailyFreeHeart = vm::claimDailyFreeHeart,
                    onDismiss = vm::dismissHeartsDialog
                )
            }

            if (state.rewardedAdOpen) {
                RewardedAdPreviewDialog(
                    onFinish = vm::finishRewardedAd
                )
            }
        }
    }
}
