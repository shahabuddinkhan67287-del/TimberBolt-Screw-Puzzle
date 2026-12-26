package com.example.game.ui

import android.app.Application
import android.os.SystemClock
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.ads.RewardedAdProvider
import com.example.game.ads.RewardedAdResult
import com.example.game.ads.TestRewardedAdProvider
import com.example.game.audio.SoundEngine
import com.example.game.data.SaveRepository
import com.example.game.engine.HeartManager
import com.example.game.engine.LevelGenerator
import com.example.game.engine.LevelSolver
import com.example.game.engine.PhysicsEngine
import com.example.game.model.ALL_ACHIEVEMENTS
import com.example.game.model.AchievementDef
import com.example.game.model.AppScreen
import com.example.game.model.BOARD_HEIGHT
import com.example.game.model.BOARD_WIDTH
import com.example.game.model.BoardScrew
import com.example.game.model.BoardSnapshot
import com.example.game.model.ChallengeRule
import com.example.game.model.EmptyHole
import com.example.game.model.FloatingText
import com.example.game.model.FlyingScrewAnim
import com.example.game.model.GameMode
import com.example.game.model.GameSettings
import com.example.game.model.GameStatus
import com.example.game.model.HoleFlash
import com.example.game.model.LevelSpec
import com.example.game.model.MAX_HEARTS
import com.example.game.model.Particle
import com.example.game.model.PowerUpType
import com.example.game.model.REWARDED_AD_HEART_BONUS
import com.example.game.model.SaveState
import com.example.game.model.ScrewSkin
import com.example.game.model.WoodPlank
import com.example.game.model.WoodTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

data class VictorySummary(
    val score: Int,
    val stars: Int,
    val movesUsed: Int,
    val coinsEarned: Int,
    val isPerfect: Boolean,
    val isNewBest: Boolean,
    val isBoss: Boolean
)

data class GameUiState(
    val currentScreen: AppScreen = AppScreen.MENU,
    val save: SaveState = SaveState(),
    val mode: GameMode = GameMode.CLASSIC,
    val level: LevelSpec? = null,
    val endlessCounter: Int = 1,
    val planks: List<WoodPlank> = emptyList(),
    val screws: List<BoardScrew> = emptyList(),
    val emptyHoles: List<EmptyHole> = emptyList(),
    val trayScrewIds: List<Int> = emptyList(),
    val trayCapacity: Int = 3,
    val flyingScrews: List<FlyingScrewAnim> = emptyList(),
    val particles: List<Particle> = emptyList(),
    val floatingTexts: List<FloatingText> = emptyList(),
    val selectedTrayScrewId: Int? = null,
    val hintScrewId: Int? = null,
    val revealOrder: List<Int> = emptyList(),
    val removerActive: Boolean = false,
    val slowMoRemaining: Float = 0f,
    val movesUsed: Int = 0,
    val usedHintThisLevel: Boolean = false,
    val usedUndoThisLevel: Boolean = false,
    val score: Int = 0,
    val combo: Int = 0,
    val timeRemaining: Float = 0f,
    val status: GameStatus = GameStatus.PLAYING,
    val canUndo: Boolean = false,
    val victory: VictorySummary? = null,
    val shakeIntensity: Float = 0f,
    val shakeOffsetX: Float = 0f,
    val shakeOffsetY: Float = 0f,
    val elapsedTime: Float = 0f,
    val toastMessage: String? = null,
    val settingsOpen: Boolean = false,
    val failureReason: String? = null,
    val msUntilNextHeart: Long = 0L,
    val heartLossAnimSeq: Int = 0,
    val outOfHeartsOpen: Boolean = false,
    val rewardedAdOpen: Boolean = false,
    val isAdTestMode: Boolean = true,
    val holeFlashes: List<HoleFlash> = emptyList(),
    val levelTransitionSeq: Int = 0,
    val cameraZoom: Float = 1f,
    val cameraFocusX: Float = BOARD_WIDTH / 2f,
    val cameraFocusY: Float = BOARD_HEIGHT / 2f,
    val comboPulse: Float = 0f,
    val comboLabel: String? = null
) {
    val activeTheme: WoodTheme get() = WoodTheme.fromId(save.selectedThemeId)
    val activeSkin: ScrewSkin get() = ScrewSkin.fromId(save.selectedSkinId)
    val totalPlanks: Int get() = planks.size
    val releasedPlanksCount: Int get() = planks.count { it.isReleased || it.isCleared }
    val progressFraction: Float
        get() = if (totalPlanks == 0) 0f else releasedPlanksCount.toFloat() / totalPlanks.toFloat()
}

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val saveRepo = SaveRepository(application)
    val soundEngine = SoundEngine(application)
    val rewardedAdProvider: RewardedAdProvider = TestRewardedAdProvider()

    private val initialRegen = HeartManager.applyRegeneration(saveRepo.load(), System.currentTimeMillis())
    private val _uiState = MutableStateFlow(
        GameUiState(
            save = initialRegen.save,
            msUntilNextHeart = initialRegen.msUntilNextHeart,
            isAdTestMode = rewardedAdProvider.isTestMode
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<BoardSnapshot>()
    private var winScheduled = false
    private var heartConsumedForAttempt = false
    private var toastClearJob: Job? = null
    private var heartTickerJob: Job? = null
    private var brainRushTotalScore = 0
    private var lastBoardTapMs = 0L
    private var lastLevelActionMs = 0L
    private var lastPowerUpMs = 0L
    private var cameraTargetZoom = 1f
    private var cameraTargetX = BOARD_WIDTH / 2f
    private var cameraTargetY = BOARD_HEIGHT / 2f
    private var cameraPulseHold = 0f

    init {
        if (initialRegen.heartsRestored > 0) {
            saveRepo.save(initialRegen.save)
        }
        rewardedAdProvider.preload()
        soundEngine.updateSettings(_uiState.value.save.settings)
        soundEngine.startMusicIfNeeded()
        startHeartRegenTicker()
    }

    private fun startHeartRegenTicker() {
        heartTickerJob?.cancel()
        heartTickerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _uiState.value.save
                if (current.hearts < MAX_HEARTS) {
                    val regen = HeartManager.applyRegeneration(current, System.currentTimeMillis())
                    if (regen.heartsRestored > 0) {
                        saveRepo.save(regen.save)
                        _uiState.update {
                            it.copy(
                                save = regen.save,
                                msUntilNextHeart = regen.msUntilNextHeart
                            )
                        }
                    } else if (regen.msUntilNextHeart != _uiState.value.msUntilNextHeart) {
                        _uiState.update { it.copy(msUntilNextHeart = regen.msUntilNextHeart) }
                    }
                } else if (_uiState.value.msUntilNextHeart != 0L) {
                    _uiState.update { it.copy(msUntilNextHeart = 0L) }
                }
            }
        }
    }

    private fun syncHeartsNow(): SaveState {
        val regen = HeartManager.applyRegeneration(_uiState.value.save, System.currentTimeMillis())
        if (regen.heartsRestored > 0) {
            saveRepo.save(regen.save)
        }
        _uiState.update {
            it.copy(
                save = regen.save,
                msUntilNextHeart = regen.msUntilNextHeart
            )
        }
        return regen.save
    }

    override fun onCleared() {
        heartTickerJob?.cancel()
        soundEngine.release()
        super.onCleared()
    }

    // ---- Navigation ----

    fun navigate(screen: AppScreen) {
        soundEngine.playButtonClick()
        _uiState.update { it.copy(currentScreen = screen, settingsOpen = false) }
    }

    fun setSettingsOpen(open: Boolean) {
        soundEngine.playButtonClick()
        _uiState.update { it.copy(settingsOpen = open) }
    }

    fun goBack(): Boolean {
        val state = _uiState.value
        if (state.rewardedAdOpen) {
            finishRewardedAd(completedFullView = false)
            return true
        }
        if (state.outOfHeartsOpen) {
            dismissHeartsDialog()
            return true
        }
        if (state.settingsOpen) {
            setSettingsOpen(false)
            return true
        }
        return when (state.currentScreen) {
            AppScreen.MENU -> false
            AppScreen.GAMEPLAY -> {
                if (state.status == GameStatus.PLAYING) {
                    pauseGame()
                } else {
                    navigate(if (state.mode == GameMode.CLASSIC) AppScreen.LEVEL_SELECT else AppScreen.MENU)
                }
                true
            }
            AppScreen.LEVEL_SELECT, AppScreen.COLLECTION, AppScreen.ACHIEVEMENTS -> {
                navigate(AppScreen.MENU)
                true
            }
        }
    }

    // ---- Hearts & Optional Rewarded Ads ----

    fun openHeartsDialog() {
        syncHeartsNow()
        soundEngine.playButtonClick()
        _uiState.update { it.copy(outOfHeartsOpen = true) }
    }

    fun dismissHeartsDialog() {
        soundEngine.playButtonClick()
        _uiState.update { it.copy(outOfHeartsOpen = false) }
    }

    fun canClaimDailyFreeHeart(): Boolean =
        HeartManager.canClaimDailyFreeHeart(_uiState.value.save, todayKey())

    fun claimDailyFreeHeart() {
        val now = System.currentTimeMillis()
        val updated = HeartManager.claimDailyFreeHeart(_uiState.value.save, todayKey(), now)
        if (updated == null) {
            soundEngine.playBlockedKnock()
            showToast(if (_uiState.value.save.hearts >= MAX_HEARTS) "Hearts are already full!" else "Daily free heart already claimed")
            return
        }
        val regen = HeartManager.applyRegeneration(updated, now)
        saveRepo.save(regen.save)
        soundEngine.playReward()
        _uiState.update {
            it.copy(
                save = regen.save,
                msUntilNextHeart = regen.msUntilNextHeart,
                outOfHeartsOpen = false
            )
        }
        showToast("+1 Daily Free Heart!")
    }

    fun startRewardedAdForHearts() {
        if (!rewardedAdProvider.isAdReady) {
            showToast("Ad not ready right now — try again shortly")
            return
        }
        soundEngine.playButtonClick()
        _uiState.update { it.copy(rewardedAdOpen = true, outOfHeartsOpen = false) }
    }

    fun finishRewardedAd(completedFullView: Boolean) {
        val result = rewardedAdProvider.resolveAttempt(completedFullView, REWARDED_AD_HEART_BONUS)
        when (result) {
            is RewardedAdResult.RewardEarned -> {
                val now = System.currentTimeMillis()
                val added = HeartManager.addHearts(_uiState.value.save, result.heartBonus, now)
                val regen = HeartManager.applyRegeneration(added, now)
                saveRepo.save(regen.save)
                soundEngine.playReward()
                _uiState.update {
                    it.copy(
                        save = regen.save,
                        msUntilNextHeart = regen.msUntilNextHeart,
                        rewardedAdOpen = false,
                        outOfHeartsOpen = false
                    )
                }
                showToast("+${result.heartBonus} Hearts earned!")
            }
            is RewardedAdResult.DismissedEarly -> {
                soundEngine.playWoodTap()
                _uiState.update {
                    it.copy(
                        rewardedAdOpen = false,
                        outOfHeartsOpen = it.save.hearts <= 0
                    )
                }
                showToast("Ad closed early — no reward earned")
            }
            is RewardedAdResult.Failed -> {
                soundEngine.playBlockedKnock()
                _uiState.update {
                    it.copy(
                        rewardedAdOpen = false,
                        outOfHeartsOpen = it.save.hearts <= 0
                    )
                }
                showToast(result.reason)
            }
        }
        rewardedAdProvider.preload()
    }

    // ---- Starting Modes & Levels ----

    fun playNextCampaignLevel() {
        val lvl = _uiState.value.save.highestUnlockedLevel.coerceIn(1, 100)
        startLevel(lvl, GameMode.CLASSIC)
    }

    fun startLevel(levelNumber: Int, mode: GameMode = GameMode.CLASSIC, challengeRule: ChallengeRule? = null) {
        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs - lastLevelActionMs < 240L) return
        lastLevelActionMs = nowMs

        val synced = syncHeartsNow()
        if (synced.hearts <= 0) {
            soundEngine.playBlockedKnock()
            _uiState.update { it.copy(outOfHeartsOpen = true) }
            showToast("Out of hearts! Recover to continue")
            return
        }
        soundEngine.playButtonClick()
        winScheduled = false
        heartConsumedForAttempt = false
        cameraTargetZoom = 1f
        cameraTargetX = BOARD_WIDTH / 2f
        cameraTargetY = BOARD_HEIGHT / 2f
        cameraPulseHold = 0f
        undoStack.clear()

        val spec = when (mode) {
            GameMode.DAILY -> LevelGenerator.generateDailyPuzzle()
            GameMode.BRAIN_RUSH -> {
                if (levelNumber <= 1) brainRushTotalScore = 0
                LevelGenerator.generateLevel(
                    levelNumber = (levelNumber * 3 + 2).coerceAtMost(95),
                    brainRush = true
                )
            }
            GameMode.CHALLENGE -> {
                val rule = challengeRule ?: ChallengeRule.entries[levelNumber % ChallengeRule.entries.size]
                LevelGenerator.generateLevel(
                    levelNumber = (levelNumber * 2 + 6).coerceAtMost(96),
                    challengeRule = rule
                )
            }
            GameMode.ENDLESS -> {
                LevelGenerator.generateLevel(
                    levelNumber = levelNumber + 12,
                    customSeed = System.currentTimeMillis() + levelNumber * 131L
                )
            }
            GameMode.ZEN -> LevelGenerator.generateLevel(levelNumber)
            GameMode.CLASSIC -> LevelGenerator.generateLevel(levelNumber.coerceIn(1, 100))
        }

        val trayCap = when (mode) {
            GameMode.ZEN -> 5
            else -> spec.trayCapacity
        }

        _uiState.update {
            it.copy(
                currentScreen = AppScreen.GAMEPLAY,
                mode = mode,
                level = spec,
                endlessCounter = if (mode == GameMode.ENDLESS) levelNumber else it.endlessCounter,
                planks = spec.planks,
                screws = spec.screws,
                emptyHoles = spec.emptyHoles,
                trayScrewIds = emptyList(),
                trayCapacity = trayCap,
                flyingScrews = emptyList(),
                particles = emptyList(),
                floatingTexts = emptyList(),
                selectedTrayScrewId = null,
                hintScrewId = null,
                revealOrder = emptyList(),
                removerActive = false,
                slowMoRemaining = 0f,
                movesUsed = 0,
                usedHintThisLevel = false,
                usedUndoThisLevel = false,
                score = if (mode == GameMode.BRAIN_RUSH) brainRushTotalScore else 0,
                combo = 0,
                timeRemaining = spec.timeLimitSeconds.toFloat(),
                status = GameStatus.PLAYING,
                failureReason = null,
                canUndo = false,
                victory = null,
                shakeIntensity = 0f,
                holeFlashes = emptyList(),
                levelTransitionSeq = it.levelTransitionSeq + 1,
                cameraZoom = 1f,
                cameraFocusX = BOARD_WIDTH / 2f,
                cameraFocusY = BOARD_HEIGHT / 2f,
                comboPulse = 0f,
                comboLabel = null
            )
        }
    }

    fun restartCurrentLevel() {
        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs - lastLevelActionMs < 240L) return
        lastLevelActionMs = nowMs

        val synced = syncHeartsNow()
        if (synced.hearts <= 0) {
            soundEngine.playBlockedKnock()
            _uiState.update { it.copy(outOfHeartsOpen = true) }
            showToast("Out of hearts! Recover to retry")
            return
        }
        val state = _uiState.value
        val spec = state.level ?: return
        soundEngine.playButtonClick()
        winScheduled = false
        heartConsumedForAttempt = false
        cameraTargetZoom = 1f
        cameraTargetX = BOARD_WIDTH / 2f
        cameraTargetY = BOARD_HEIGHT / 2f
        cameraPulseHold = 0f
        undoStack.clear()

        _uiState.update {
            it.copy(
                planks = spec.planks,
                screws = spec.screws,
                emptyHoles = spec.emptyHoles,
                trayScrewIds = emptyList(),
                trayCapacity = if (state.mode == GameMode.ZEN) 5 else spec.trayCapacity,
                flyingScrews = emptyList(),
                particles = emptyList(),
                floatingTexts = emptyList(),
                selectedTrayScrewId = null,
                hintScrewId = null,
                revealOrder = emptyList(),
                removerActive = false,
                slowMoRemaining = 0f,
                movesUsed = 0,
                usedHintThisLevel = false,
                usedUndoThisLevel = false,
                score = if (state.mode == GameMode.BRAIN_RUSH) brainRushTotalScore else 0,
                combo = 0,
                timeRemaining = spec.timeLimitSeconds.toFloat(),
                status = GameStatus.PLAYING,
                failureReason = null,
                canUndo = false,
                victory = null,
                shakeIntensity = 0f,
                holeFlashes = emptyList(),
                levelTransitionSeq = it.levelTransitionSeq + 1,
                cameraZoom = 1f,
                cameraFocusX = BOARD_WIDTH / 2f,
                cameraFocusY = BOARD_HEIGHT / 2f,
                comboPulse = 0f,
                comboLabel = null
            )
        }
    }

    fun playNextAfterWin() {
        val state = _uiState.value
        when (state.mode) {
            GameMode.CLASSIC -> {
                val next = ((state.level?.number ?: 1) + 1).coerceAtMost(100)
                startLevel(next, GameMode.CLASSIC)
            }
            GameMode.ZEN -> startLevel(((state.level?.number ?: 1) + 1).coerceAtMost(100), GameMode.ZEN)
            GameMode.BRAIN_RUSH -> startLevel(((state.level?.number ?: 1) + 1), GameMode.BRAIN_RUSH)
            GameMode.ENDLESS -> startLevel(state.endlessCounter + 1, GameMode.ENDLESS)
            GameMode.CHALLENGE -> startLevel(((state.level?.number ?: 1) + 1), GameMode.CHALLENGE)
            GameMode.DAILY -> navigate(AppScreen.MENU)
        }
    }

    fun pauseGame() {
        if (_uiState.value.status == GameStatus.PLAYING) {
            soundEngine.playButtonClick()
            _uiState.update { it.copy(status = GameStatus.PAUSED) }
        }
    }

    fun resumeGame() {
        if (_uiState.value.status == GameStatus.PAUSED) {
            soundEngine.playButtonClick()
            _uiState.update { it.copy(status = GameStatus.PLAYING) }
        }
    }

    // ---- Direct Board-to-Board Screw Relocation ----

    fun onBoardTap(bx: Float, by: Float) {
        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs - lastBoardTapMs < 95L) return
        lastBoardTapMs = nowMs

        val state = _uiState.value
        if (state.status != GameStatus.PLAYING || state.currentScreen != AppScreen.GAMEPLAY) return

        val heldScrewId = state.selectedTrayScrewId

        // 1. Check if the player tapped a screw (ignore any screw currently mid-transit!)
        val hitScrew = state.screws
            .filter { !it.isRemoved && !it.isInTray && state.flyingScrews.none { f -> f.screwId == it.id } }
            .minByOrNull { hypot(it.x - bx, it.y - by) }

        if (hitScrew != null && hypot(hitScrew.x - bx, hitScrew.y - by) <= 56f) {
            if (state.removerActive) {
                useRemoverOnScrew(hitScrew)
                return
            }
            // Tapping the currently picked-up screw lowers it back down smoothly
            if (heldScrewId == hitScrew.id) {
                soundEngine.playWoodTap()
                resetCameraFocus()
                _uiState.update {
                    it.copy(
                        selectedTrayScrewId = null,
                        screws = it.screws.map { sc ->
                            if (sc.id == hitScrew.id) sc.copy(targetSpinAngle = sc.targetSpinAngle + 120f) else sc
                        }
                    )
                }
                return
            }
            // Otherwise attempt to pick up this screw!
            tryPickUpScrew(hitScrew)
            return
        }

        // 2. If holding a screw, check if the player tapped ANY empty hole on the board
        if (heldScrewId != null) {
            val tappedHole = state.emptyHoles
                .minByOrNull { hypot(it.x - bx, it.y - by) }

            if (tappedHole != null && hypot(tappedHole.x - bx, tappedHole.y - by) <= 62f) {
                when {
                    tappedHole.occupiedByScrewId != null -> {
                        soundEngine.playBlockedKnock()
                        showToast("That hole is already occupied")
                    }
                    tappedHole.isCovered -> {
                        soundEngine.playBlockedKnock()
                        showToast("Hole is blocked by a plank above!")
                    }
                    else -> {
                        moveHeldScrewToHole(heldScrewId, tappedHole.id)
                    }
                }
                return
            }
            // Tapping empty wood lowers the held screw smoothly
            soundEngine.playWoodTap()
            resetCameraFocus()
            _uiState.update {
                it.copy(
                    selectedTrayScrewId = null,
                    screws = it.screws.map { sc ->
                        if (sc.id == heldScrewId) sc.copy(targetSpinAngle = sc.targetSpinAngle + 120f) else sc
                    }
                )
            }
            return
        }

        // 3. Otherwise gentle tactile wood tap sound
        soundEngine.playWoodTap()
    }

    private fun focusCameraOn(x: Float, y: Float, zoom: Float, holdSeconds: Float = 0f) {
        cameraTargetZoom = zoom.coerceIn(1f, 1.055f)
        // Subtle bounded focus pull so edges of the board always stay comfortably visible
        val blend = 0.28f
        cameraTargetX = (BOARD_WIDTH / 2f + (x - BOARD_WIDTH / 2f) * blend)
            .coerceIn(BOARD_WIDTH * 0.36f, BOARD_WIDTH * 0.64f)
        cameraTargetY = (BOARD_HEIGHT / 2f + (y - BOARD_HEIGHT / 2f) * blend)
            .coerceIn(BOARD_HEIGHT * 0.36f, BOARD_HEIGHT * 0.64f)
        cameraPulseHold = maxOf(cameraPulseHold, holdSeconds)
    }

    private fun resetCameraFocus() {
        cameraTargetZoom = 1f
        cameraTargetX = BOARD_WIDTH / 2f
        cameraTargetY = BOARD_HEIGHT / 2f
        cameraPulseHold = 0f
    }

    fun onTraySlotTap(index: Int) {
        // Legacy no-op kept for interface compatibility; screw tray has been removed
    }

    private fun pushSnapshot() {
        val s = _uiState.value
        undoStack.addLast(
            BoardSnapshot(
                planks = s.planks,
                screws = s.screws,
                emptyHoles = s.emptyHoles,
                trayScrewIds = s.trayScrewIds,
                movesUsed = s.movesUsed,
                score = s.score,
                combo = s.combo
            )
        )
        if (undoStack.size > 25) undoStack.removeFirst()
    }

    private fun tryPickUpScrew(screw: BoardScrew) {
        val state = _uiState.value

        if (screw.isBlocked) {
            soundEngine.playBlockedKnock()
            _uiState.update {
                it.copy(
                    screws = it.screws.map { sc -> if (sc.id == screw.id) sc.copy(shakeTimer = 1f) else sc },
                    shakeIntensity = 6f
                )
            }
            val msg = if (screw.lockedByScrewId != null) {
                "Locked! Move the golden key screw first"
            } else {
                "Blocked by a plank above!"
            }
            showToast(msg)
            return
        }

        soundEngine.playScrewUnscrew()
        val quality = state.save.settings.graphicsQuality
        val effVfx = state.save.settings.vfxIntensity * quality.particleScale
        val liftParticles = PhysicsEngine.spawnScrewMicroBurst(
            x = screw.x,
            y = screw.y,
            woodDustColor = state.activeTheme.plankLight,
            sparkColor = screw.color.highlight,
            intensity = effVfx,
            dustCount = 4,
            sparkCount = 2
        )
        focusCameraOn(screw.x, screw.y, zoom = 1.032f)
        _uiState.update {
            it.copy(
                selectedTrayScrewId = screw.id,
                screws = it.screws.map { sc ->
                    if (sc.id == screw.id) {
                        sc.copy(
                            targetSpinAngle = sc.spinAngle - 160f,
                            liftProgress = sc.liftProgress.coerceAtLeast(0.08f)
                        )
                    } else sc
                },
                particles = PhysicsEngine.capParticles(it.particles, liftParticles, quality.maxParticles)
            )
        }
        val openCount = state.emptyHoles.count { !it.isCovered && it.occupiedByScrewId == null }
        if (openCount == 0) {
            showToast("No open holes yet — use +Hole, Chisel, or Extract!")
        } else {
            showToast("Tap any glowing empty hole to move this screw")
        }
    }

    private fun moveHeldScrewToHole(screwId: Int, targetHoleId: Int) {
        val state = _uiState.value
        val screw = state.screws.firstOrNull { it.id == screwId } ?: return
        val targetHole = state.emptyHoles.firstOrNull { it.id == targetHoleId } ?: return
        if (targetHole.isCovered || targetHole.occupiedByScrewId != null) return

        pushSnapshot()
        soundEngine.playScrewToHole()

        val oldX = screw.x
        val oldY = screw.y
        val oldHoleId = screw.isParkedInHoleId

        // Free previous empty hole if it was parked; otherwise turn its vacated backboard socket into a reusable EmptyHole!
        val updatedHolesBase = if (oldHoleId != null) {
            state.emptyHoles.map { h ->
                when (h.id) {
                    oldHoleId -> h.copy(occupiedByScrewId = null)
                    targetHoleId -> h.copy(occupiedByScrewId = screwId)
                    else -> h
                }
            }
        } else {
            val mapped = state.emptyHoles.map { h ->
                if (h.id == targetHoleId) h.copy(occupiedByScrewId = screwId) else h
            }
            val alreadyHasHoleAtOld = mapped.any { hypot(it.x - oldX, it.y - oldY) < 28f }
            if (alreadyHasHoleAtOld) {
                mapped
            } else {
                val nextId = (mapped.maxOfOrNull { it.id } ?: 0) + 1
                mapped + EmptyHole(id = nextId, x = oldX, y = oldY, occupiedByScrewId = null)
            }
        }

        // Move the screw cleanly directly into the target hole coordinates!
        val startSpin = screw.spinAngle
        val endSpin = startSpin + 240f
        val nextScrews = state.screws.map { sc ->
            if (sc.id == screwId) {
                sc.copy(
                    x = targetHole.x,
                    y = targetHole.y,
                    isInTray = false,
                    isParkedInHoleId = targetHoleId,
                    spinAngle = endSpin,
                    targetSpinAngle = endSpin,
                    liftProgress = 0f
                )
            } else sc
        }

        // Immediately update plank constraints so 1-screw planks swing and 0-screw planks drop!
        val (constrainedPlanks, newlyReleased) = PhysicsEngine.updatePlankConstraints(state.planks, nextScrews)
        val (reOccScrews, reOccHoles) = PhysicsEngine.recomputeOcclusion(constrainedPlanks, nextScrews, updatedHolesBase)

        val flyAnim = FlyingScrewAnim(
            screwId = screwId,
            color = screw.color,
            startX = oldX,
            startY = oldY,
            endX = targetHole.x,
            endY = targetHole.y,
            progress = 0f,
            toHoleId = targetHoleId,
            startSpin = startSpin,
            endSpin = endSpin
        )

        val quality = state.save.settings.graphicsQuality
        val effVfx = state.save.settings.vfxIntensity * quality.particleScale
        var extraParticles = emptyList<Particle>()
        var extraFlashes = emptyList<HoleFlash>()
        var extraTexts = emptyList<FloatingText>()
        var scoreAdd = 20
        var nextCombo = state.combo
        var nextComboPulse = state.comboPulse
        var nextComboLabel = state.comboLabel

        if (newlyReleased.isNotEmpty()) {
            nextCombo += newlyReleased.size
            val lead = newlyReleased.first()
            focusCameraOn(lead.x, lead.y, zoom = if (nextCombo >= 2) 1.046f else 1.035f, holdSeconds = 0.62f)
            if (nextCombo >= 2) {
                nextComboPulse = 1f
                nextComboLabel = "COMBO x$nextCombo"
            }
            newlyReleased.forEach { p ->
                soundEngine.playPlankRelease(nextCombo)
                scoreAdd += 140 * nextCombo.coerceAtMost(4)
                extraParticles = extraParticles + PhysicsEngine.spawnWoodBurst(
                    p.x, p.y,
                    state.activeTheme.plankMid,
                    p.colorGroup.highlight,
                    effVfx,
                    count = 12
                )
                extraFlashes = extraFlashes + HoleFlash(
                    x = p.x,
                    y = p.y,
                    color = if (nextCombo >= 2) Color(0xFFFFE599) else p.colorGroup.highlight,
                    life = 0.42f,
                    maxLife = 0.42f,
                    maxRadius = if (nextCombo >= 2) 138f else 104f
                )
                extraTexts = extraTexts + FloatingText(
                    x = p.x,
                    y = p.y - 24f,
                    text = if (nextCombo >= 2) "x$nextCombo  +${140 * nextCombo}" else "+140",
                    color = Color(0xFFFFE599),
                    life = 0.95f,
                    maxLife = 0.95f
                )
            }
        } else {
            nextCombo = 0
            nextComboLabel = null
            focusCameraOn(targetHole.x, targetHole.y, zoom = 1.022f, holdSeconds = 0.34f)
        }

        val updatedSave = state.save.copy(
            stats = state.save.stats.copy(
                screwsRemoved = state.save.stats.screwsRemoved + 1,
                planksReleased = state.save.stats.planksReleased + newlyReleased.size
            )
        )
        saveAsync(updatedSave)

        val nextScore = state.score + scoreAdd
        if (state.mode == GameMode.BRAIN_RUSH) brainRushTotalScore = nextScore

        val nextReveal = state.revealOrder.filter { it != screwId }
        val nextHint = if (state.hintScrewId == screwId) null else state.hintScrewId

        _uiState.update {
            it.copy(
                save = updatedSave,
                planks = constrainedPlanks,
                screws = reOccScrews,
                emptyHoles = reOccHoles,
                trayScrewIds = emptyList(),
                flyingScrews = it.flyingScrews + flyAnim,
                particles = PhysicsEngine.capParticles(it.particles, extraParticles, quality.maxParticles),
                holeFlashes = it.holeFlashes + extraFlashes,
                floatingTexts = it.floatingTexts + extraTexts,
                selectedTrayScrewId = null,
                hintScrewId = nextHint,
                revealOrder = nextReveal,
                movesUsed = it.movesUsed + 1,
                score = nextScore,
                combo = nextCombo,
                comboPulse = nextComboPulse,
                comboLabel = nextComboLabel,
                canUndo = undoStack.isNotEmpty(),
                shakeIntensity = if (newlyReleased.isNotEmpty()) 5.5f else 0f
            )
        }

        evaluateWinOrFail()
    }

    // ---- All 8 Working Power-Ups ----

    fun activatePowerUp(type: PowerUpType) {
        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs - lastPowerUpMs < 140L) return
        lastPowerUpMs = nowMs

        val state = _uiState.value
        if (state.status != GameStatus.PLAYING && type != PowerUpType.UNDO && type != PowerUpType.EXTRA_SLOT) return

        // Challenge rule: No Hints
        if (type == PowerUpType.HINT && state.level?.challengeRule == ChallengeRule.NO_HINTS) {
            soundEngine.playBlockedKnock()
            showToast("Hints disabled in this Challenge!")
            return
        }

        val owned = state.save.powerUpCounts[type] ?: 0
        if (type == PowerUpType.UNDO && !state.canUndo) {
            showToast("Nothing to undo yet")
            return
        }

        // Allow free use if owned > 0, or instant buy with coins!
        var nextSave = state.save
        if (owned > 0) {
            val map = nextSave.powerUpCounts.toMutableMap()
            map[type] = (owned - 1).coerceAtLeast(0)
            nextSave = nextSave.copy(powerUpCounts = map)
        } else if (nextSave.coins >= type.coinCost) {
            nextSave = nextSave.copy(coins = nextSave.coins - type.coinCost)
        } else {
            soundEngine.playBlockedKnock()
            showToast("Need ${type.coinCost} coins for ${type.displayName}")
            return
        }

        when (type) {
            PowerUpType.UNDO -> {
                val snap = undoStack.removeLastOrNull() ?: return
                soundEngine.playButtonClick()
                saveRepo.save(nextSave)
                _uiState.update {
                    it.copy(
                        save = nextSave,
                        planks = snap.planks,
                        screws = snap.screws,
                        emptyHoles = snap.emptyHoles,
                        trayScrewIds = emptyList(),
                        movesUsed = snap.movesUsed,
                        score = snap.score,
                        combo = snap.combo,
                        usedUndoThisLevel = true,
                        selectedTrayScrewId = null,
                        hintScrewId = null,
                        status = GameStatus.PLAYING,
                        failureReason = null,
                        canUndo = undoStack.isNotEmpty()
                    )
                }
            }

            PowerUpType.HINT -> {
                val best = LevelSolver.findBestNextScrews(
                    planks = state.planks,
                    screws = state.screws,
                    emptyHoles = state.emptyHoles,
                    maxCount = 1
                ).firstOrNull()
                if (best == null) {
                    showToast("No valid move left — try Undo or +Hole")
                    return
                }
                soundEngine.playHint()
                saveRepo.save(nextSave)
                _uiState.update {
                    it.copy(
                        save = nextSave,
                        hintScrewId = best,
                        usedHintThisLevel = true
                    )
                }
                showToast("Tap the glowing screw, then pick an empty hole")
            }

            PowerUpType.EXTRA_SLOT -> {
                // Drill a brand-new gleaming bonus empty hole in an open spot on the board!
                val candidateSpots = listOf(
                    135f to 310f, BOARD_WIDTH - 135f to 310f,
                    135f to BOARD_HEIGHT - 310f, BOARD_WIDTH - 135f to BOARD_HEIGHT - 310f,
                    BOARD_WIDTH / 2f - 170f to 150f, BOARD_WIDTH / 2f + 170f to 150f,
                    BOARD_WIDTH / 2f - 170f to BOARD_HEIGHT - 150f, BOARD_WIDTH / 2f + 170f to BOARD_HEIGHT - 150f,
                    135f to BOARD_HEIGHT / 2f, BOARD_WIDTH - 135f to BOARD_HEIGHT / 2f
                )
                val openSpot = candidateSpots.firstOrNull { (cx, cy) ->
                    state.emptyHoles.none { hypot(it.x - cx, it.y - cy) < 65f } &&
                        state.screws.none { !it.isRemoved && hypot(it.x - cx, it.y - cy) < 65f }
                } ?: (BOARD_WIDTH / 2f + (Random.nextFloat() - 0.5f) * 320f to 155f)
                val nextId = (state.emptyHoles.maxOfOrNull { it.id } ?: 0) + 1
                val newHole = EmptyHole(id = nextId, x = openSpot.first, y = openSpot.second, occupiedByScrewId = null, isCovered = false)
                soundEngine.playReward()
                saveRepo.save(nextSave)
                _uiState.update {
                    it.copy(
                        save = nextSave,
                        emptyHoles = it.emptyHoles + newHole,
                        particles = PhysicsEngine.capParticles(
                            it.particles,
                            PhysicsEngine.spawnWoodBurst(openSpot.first, openSpot.second, it.activeTheme.accent, Color.White, 0.8f, 10),
                            it.save.settings.graphicsQuality.maxParticles
                        ),
                        status = GameStatus.PLAYING
                    )
                }
                showToast("New empty screw hole drilled!")
            }

            PowerUpType.REMOVER -> {
                soundEngine.playButtonClick()
                saveRepo.save(nextSave)
                _uiState.update {
                    it.copy(
                        save = nextSave,
                        removerActive = true
                    )
                }
                showToast("Chisel ready: tap any unlocked screw to remove")
            }

            PowerUpType.SHUFFLE -> {
                // Free up the most crowded area by clearing 1 parked screw from an empty hole!
                val parked = state.screws.firstOrNull { !it.isRemoved && it.isParkedInHoleId != null }
                if (parked == null) {
                    showToast("Move a screw into a hole first")
                    return
                }
                soundEngine.playReward()
                saveRepo.save(nextSave)
                val freedHoles = state.emptyHoles.map { h ->
                    if (h.id == parked.isParkedInHoleId) h.copy(occupiedByScrewId = null) else h
                }
                val nextScrews = state.screws.map { sc ->
                    if (sc.id == parked.id) sc.copy(isRemoved = true, isParkedInHoleId = null) else sc
                }
                val flyOut = FlyingScrewAnim(
                    screwId = parked.id,
                    color = parked.color,
                    startX = parked.x,
                    startY = parked.y,
                    endX = BOARD_WIDTH * 0.88f,
                    endY = 90f,
                    progress = 0f,
                    toBin = true
                )
                _uiState.update {
                    it.copy(
                        save = nextSave,
                        screws = nextScrews,
                        emptyHoles = freedHoles,
                        flyingScrews = it.flyingScrews + flyOut
                    )
                }
                showToast("Freed an occupied hole!")
            }

            PowerUpType.SLOW_MO -> {
                soundEngine.playHint()
                saveRepo.save(nextSave)
                _uiState.update { it.copy(save = nextSave, slowMoRemaining = 8f) }
                showToast("Slow-Motion ASMR physics active (8s)")
            }

            PowerUpType.REVEAL -> {
                val seq = LevelSolver.findBestNextScrews(
                    planks = state.planks,
                    screws = state.screws,
                    emptyHoles = state.emptyHoles,
                    maxCount = 3
                )
                if (seq.isEmpty()) {
                    showToast("No move sequence available right now")
                    return
                }
                soundEngine.playHint()
                saveRepo.save(nextSave)
                _uiState.update {
                    it.copy(
                        save = nextSave,
                        revealOrder = seq,
                        usedHintThisLevel = true
                    )
                }
                showToast("Follow screws 1 → 2 → 3")
            }

            PowerUpType.MAGNET -> {
                // Automatically extract the highest-priority unblocked screw off the board!
                val bestId = LevelSolver.findBestNextScrews(
                    planks = state.planks,
                    screws = state.screws,
                    emptyHoles = state.emptyHoles,
                    maxCount = 1
                ).firstOrNull()
                val target = state.screws.firstOrNull { it.id == bestId && !it.isRemoved }
                    ?: state.screws.firstOrNull { !it.isRemoved && !it.isBlocked && it.isParkedInHoleId == null }
                if (target == null) {
                    showToast("No removable screws left!")
                    return
                }
                saveRepo.save(nextSave)
                useRemoverOnScrew(target)
                _uiState.update { it.copy(save = nextSave) }
                showToast("Extracted screw cleanly!")
            }
        }
    }

    private fun useRemoverOnScrew(screw: BoardScrew) {
        val state = _uiState.value
        if (screw.isBlocked) {
            soundEngine.playBlockedKnock()
            showToast("Remove the blocking plank above first")
            return
        }
        pushSnapshot()
        soundEngine.playRecycleSparkle()
        val nextHoles = if (screw.isParkedInHoleId != null) {
            state.emptyHoles.map { h -> if (h.id == screw.isParkedInHoleId) h.copy(occupiedByScrewId = null) else h }
        } else {
            val alreadyHas = state.emptyHoles.any { hypot(it.x - screw.x, it.y - screw.y) < 28f }
            if (alreadyHas) state.emptyHoles
            else {
                val nextId = (state.emptyHoles.maxOfOrNull { it.id } ?: 0) + 1
                state.emptyHoles + EmptyHole(id = nextId, x = screw.x, y = screw.y, occupiedByScrewId = null)
            }
        }
        val nextScrews = state.screws.map { sc ->
            if (sc.id == screw.id) sc.copy(isRemoved = true, isInTray = false, isParkedInHoleId = null) else sc
        }
        val (constrained, newlyReleased) = PhysicsEngine.updatePlankConstraints(state.planks, nextScrews)
        val (reOccScrews, reOccHoles) = PhysicsEngine.recomputeOcclusion(constrained, nextScrews, nextHoles)
        val flyOut = FlyingScrewAnim(
            screwId = screw.id,
            color = screw.color,
            startX = screw.x,
            startY = screw.y,
            endX = BOARD_WIDTH * 0.88f,
            endY = 90f,
            progress = 0f,
            toBin = true
        )
        _uiState.update {
            it.copy(
                planks = constrained,
                screws = reOccScrews,
                emptyHoles = reOccHoles,
                flyingScrews = it.flyingScrews + flyOut,
                removerActive = false,
                movesUsed = it.movesUsed + 1,
                score = it.score + 80 + newlyReleased.size * 120,
                particles = it.particles + PhysicsEngine.spawnWoodBurst(
                    screw.x, screw.y, it.activeTheme.accent, screw.color.highlight, 1f, 14
                ),
                canUndo = undoStack.isNotEmpty()
            )
        }
        evaluateWinOrFail()
    }

    // ---- Frame Tick (called by Compose withFrameNanos loop) ----

    private var saveJob: Job? = null

    private fun saveAsync(saveState: SaveState) {
        saveJob?.cancel()
        saveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(180)
            saveRepo.save(saveState)
        }
    }

    fun onFrameTick(dtSeconds: Float) {
        val state = _uiState.value
        val dt = dtSeconds.coerceIn(0f, 0.05f)

        if (state.currentScreen != AppScreen.GAMEPLAY || state.status == GameStatus.PAUSED) {
            return
        }

        val slowFactor = if (state.slowMoRemaining > 0f) 0.35f else 1f
        val stepRes = PhysicsEngine.step(
            dtRaw = dt,
            slowMoFactor = slowFactor,
            planks = state.planks,
            screws = state.screws,
            flyingScrews = state.flyingScrews,
            particles = state.particles,
            floatingTexts = state.floatingTexts,
            heldScrewId = state.selectedTrayScrewId
        )

        if (stepRes.bouncedThisFrame) {
            soundEngine.playPlankBounce()
        }

        // Play crisp wood-seat + micro dust/spark + subtle hole flash exactly when a gliding screw lands!
        val quality = state.save.settings.graphicsQuality
        val effVfx = state.save.settings.vfxIntensity * quality.particleScale
        var nextParticles = stepRes.particles
        var nextFlashes = if (state.holeFlashes.isEmpty()) state.holeFlashes else {
            state.holeFlashes.mapNotNull { fl ->
                val life = fl.life - dt
                if (life > 0f) fl.copy(life = life) else null
            }
        }
        var landedFlashAdded = false
        var seatedShake = 0f
        if (stepRes.completedFlyingAnims.isNotEmpty()) {
            for (anim in stepRes.completedFlyingAnims) {
                if (anim.toHoleId != null) {
                    soundEngine.playScrewSeat()
                    seatedShake = 1.6f
                    val micro = PhysicsEngine.spawnScrewMicroBurst(
                        x = anim.endX,
                        y = anim.endY,
                        woodDustColor = state.activeTheme.plankLight,
                        sparkColor = anim.color.highlight,
                        intensity = effVfx,
                        dustCount = 5,
                        sparkCount = 3
                    )
                    nextParticles = PhysicsEngine.capParticles(nextParticles, micro, quality.maxParticles)
                    nextFlashes = nextFlashes + HoleFlash(
                        x = anim.endX,
                        y = anim.endY,
                        color = anim.color.highlight,
                        life = 0.28f,
                        maxLife = 0.28f,
                        maxRadius = 62f
                    )
                    landedFlashAdded = true
                }
            }
        }

        val hadSlowMo = state.slowMoRemaining > 0f
        val nextSlowMo = if (hadSlowMo) (state.slowMoRemaining - dt).coerceAtLeast(0f) else 0f

        val hadShake = state.shakeIntensity > 0.05f || seatedShake > 0f
        val baseShake = maxOf(state.shakeIntensity, seatedShake)
        val nextShake = if (hadShake) (baseShake - dt * 26f).coerceAtLeast(0f) else 0f
        val sx = if (nextShake > 0.2f) (Random.nextFloat() - 0.5f) * nextShake * 1.6f else 0f
        val sy = if (nextShake > 0.2f) (Random.nextFloat() - 0.5f) * nextShake * 1.6f else 0f

        // Smooth camera zoom & gentle focus easing (returns to idle completely once settled!)
        if (cameraPulseHold > 0f) {
            cameraPulseHold = (cameraPulseHold - dt).coerceAtLeast(0f)
            if (cameraPulseHold <= 0f && state.selectedTrayScrewId == null) {
                cameraTargetZoom = 1f
                cameraTargetX = BOARD_WIDTH / 2f
                cameraTargetY = BOARD_HEIGHT / 2f
            }
        }
        val camLerp = (dt * 6.5f).coerceAtMost(0.32f)
        val camZoomDiff = cameraTargetZoom - state.cameraZoom
        val camXDiff = cameraTargetX - state.cameraFocusX
        val camYDiff = cameraTargetY - state.cameraFocusY
        val cameraMoving = abs(camZoomDiff) > 0.0005f || abs(camXDiff) > 0.3f || abs(camYDiff) > 0.3f
        val nextCamZoom = if (abs(camZoomDiff) <= 0.0005f) cameraTargetZoom else state.cameraZoom + camZoomDiff * camLerp
        val nextCamX = if (abs(camXDiff) <= 0.3f) cameraTargetX else state.cameraFocusX + camXDiff * camLerp
        val nextCamY = if (abs(camYDiff) <= 0.3f) cameraTargetY else state.cameraFocusY + camYDiff * camLerp

        val hadComboPulse = state.comboPulse > 0.005f
        val nextComboPulse = if (hadComboPulse) (state.comboPulse - dt * 0.9f).coerceAtLeast(0f) else 0f
        val nextComboLabel = if (nextComboPulse <= 0f) null else state.comboLabel

        val flashesActive = state.holeFlashes.isNotEmpty() || landedFlashAdded

        val timerActive = state.status == GameStatus.PLAYING && (state.level?.timeLimitSeconds ?: 0) > 0
        var nextTimeRem = state.timeRemaining
        var timeoutTriggered = false
        if (timerActive) {
            nextTimeRem = (state.timeRemaining - dt).coerceAtLeast(0f)
            if (nextTimeRem <= 0f) {
                timeoutTriggered = true
            }
        }

        val needsPulse = state.save.settings.graphicsQuality.fullGlowPulses &&
            (state.hintScrewId != null || state.selectedTrayScrewId != null || state.removerActive)

        // Skip StateFlow emit completely when board is idle — eliminates 60x/sec recomposition!
        if (!stepRes.anyChanged && !hadSlowMo && !hadShake && !cameraMoving && !hadComboPulse && !flashesActive && !timerActive && !needsPulse && !timeoutTriggered) {
            return
        }

        _uiState.update {
            it.copy(
                planks = stepRes.planks,
                screws = stepRes.screws,
                flyingScrews = stepRes.flyingScrews,
                particles = nextParticles,
                holeFlashes = nextFlashes,
                floatingTexts = stepRes.floatingTexts,
                slowMoRemaining = nextSlowMo,
                shakeIntensity = nextShake,
                shakeOffsetX = sx,
                shakeOffsetY = sy,
                cameraZoom = nextCamZoom,
                cameraFocusX = nextCamX,
                cameraFocusY = nextCamY,
                comboPulse = nextComboPulse,
                comboLabel = nextComboLabel,
                timeRemaining = nextTimeRem,
                elapsedTime = if (needsPulse) it.elapsedTime + dt else it.elapsedTime
            )
        }
        if (timeoutTriggered) {
            triggerFailure(GameStatus.FAILED_TIMEOUT, "Time ran out before the last plank dropped.")
        }
    }

    private fun triggerFailure(status: GameStatus, reason: String) {
        val current = _uiState.value
        if (current.status != GameStatus.PLAYING) return

        // Guarantee EXACTLY 1 heart deducted per failed attempt (never multiple!)
        val now = System.currentTimeMillis()
        var nextSave = current.save
        var nextCountdown = current.msUntilNextHeart
        var flashSeq = current.heartLossAnimSeq

        if (!heartConsumedForAttempt) {
            heartConsumedForAttempt = true
            nextSave = HeartManager.consumeHeart(current.save, now)
            nextCountdown = HeartManager.applyRegeneration(nextSave, now).msUntilNextHeart
            saveRepo.save(nextSave)
            flashSeq += 1
        }

        soundEngine.playFailure()
        _uiState.update {
            it.copy(
                save = nextSave,
                status = status,
                failureReason = reason,
                msUntilNextHeart = nextCountdown,
                heartLossAnimSeq = flashSeq,
                shakeIntensity = 12f,
                selectedTrayScrewId = null
            )
        }
    }

    private fun evaluateWinOrFail() {
        val state = _uiState.value
        val allReleased = state.planks.all { it.isReleased || it.isCleared }

        if (allReleased && !winScheduled) {
            winScheduled = true
            viewModelScope.launch {
                delay(780)
                completeLevel()
            }
            return
        }

        if (state.status != GameStatus.PLAYING) return

        // 1. Check move limit failure (Challenge Mode)
        val moveLimit = state.level?.moveLimit ?: 0
        if (moveLimit > 0 && state.movesUsed >= moveLimit && !allReleased) {
            triggerFailure(
                GameStatus.FAILED_OUT_OF_MOVES,
                "Move limit reached — try releasing top-layer planks sooner."
            )
            return
        }

        // 2. Strict wrong-move deadlock detection using exact board-to-board solver!
        val check = LevelSolver.evaluateBoard(
            planks = state.planks,
            screws = state.screws,
            emptyHoles = state.emptyHoles,
            nodeBudget = 5000
        )
        when (check.status) {
            LevelSolver.SolvabilityStatus.DEADLOCK_NO_HOLES -> {
                triggerFailure(
                    GameStatus.FAILED_DEADLOCK,
                    "All empty holes filled — no plank can drop!"
                )
            }
            LevelSolver.SolvabilityStatus.DEADLOCK_UNSOLVABLE -> {
                triggerFailure(
                    GameStatus.FAILED_DEADLOCK,
                    "Wrong move! That created an unsolvable deadlock."
                )
            }
            LevelSolver.SolvabilityStatus.SOLVABLE,
            LevelSolver.SolvabilityStatus.INCONCLUSIVE -> {
                // Keep playing cleanly — never falsely fail a valid or inconclusive board!
            }
        }
    }

    private fun completeLevel() {
        val state = _uiState.value
        val spec = state.level ?: return
        soundEngine.playVictory()

        val isPerfect = !state.usedHintThisLevel && !state.usedUndoThisLevel
        val stars = when {
            isPerfect -> 3
            !state.usedHintThisLevel -> 2
            else -> 1
        }
        val baseCoins = if (spec.isBoss) 90 else if (spec.isDaily) 85 else 35
        val perfectBonus = if (isPerfect) 25 else 0
        val coinsEarned = baseCoins + perfectBonus + (stars * 10)
        val finalScore = state.score + (stars * 150) + (if (isPerfect) 200 else 0)

        var save = state.save
        val nextStarsMap = save.levelStars.toMutableMap()
        val prevBest = nextStarsMap[spec.number] ?: 0
        if (state.mode == GameMode.CLASSIC && stars > prevBest) {
            nextStarsMap[spec.number] = stars
        }
        val nextPerfect = if (isPerfect && state.mode == GameMode.CLASSIC) {
            save.perfectLevels + spec.number
        } else save.perfectLevels

        val nextUnlocked = if (state.mode == GameMode.CLASSIC) {
            maxOf(save.highestUnlockedLevel, (spec.number + 1).coerceAtMost(100))
        } else save.highestUnlockedLevel

        val nextStreak = if (!state.usedHintThisLevel) save.stats.currentStreak + 1 else 0
        val today = todayKey()
        val nextDailyStreak = if (state.mode == GameMode.DAILY && save.lastDailyCompletedDate != today) {
            save.stats.dailyStreak + 1
        } else save.stats.dailyStreak

        val isNewRushBest = state.mode == GameMode.BRAIN_RUSH && finalScore > save.stats.bestBrainRushScore
        val nextRushBest = if (isNewRushBest) finalScore else save.stats.bestBrainRushScore
        val nextEndlessBest = if (state.mode == GameMode.ENDLESS) maxOf(save.stats.bestEndlessLevel, state.endlessCounter)
        else save.stats.bestEndlessLevel

        save = save.copy(
            highestUnlockedLevel = nextUnlocked,
            levelStars = nextStarsMap,
            perfectLevels = nextPerfect,
            coins = save.coins + coinsEarned,
            lastDailyCompletedDate = if (state.mode == GameMode.DAILY) today else save.lastDailyCompletedDate,
            stats = save.stats.copy(
                levelsCleared = nextStarsMap.size.coerceAtLeast(save.stats.levelsCleared + 1),
                totalStars = nextStarsMap.values.sum(),
                perfectSolves = nextPerfect.size,
                bestBrainRushScore = nextRushBest,
                bestEndlessLevel = nextEndlessBest,
                currentStreak = nextStreak,
                bestStreak = maxOf(save.stats.bestStreak, nextStreak),
                dailyStreak = nextDailyStreak
            )
        )
        saveRepo.save(save)

        _uiState.update {
            it.copy(
                save = save,
                score = finalScore,
                status = GameStatus.WON,
                particles = PhysicsEngine.capParticles(
                    it.particles,
                    PhysicsEngine.spawnVictoryConfetti(it.save.settings.vfxIntensity * it.save.settings.graphicsQuality.particleScale),
                    it.save.settings.graphicsQuality.maxParticles
                ),
                victory = VictorySummary(
                    score = finalScore,
                    stars = stars,
                    movesUsed = it.movesUsed,
                    coinsEarned = coinsEarned,
                    isPerfect = isPerfect,
                    isNewBest = isNewRushBest || (stars > prevBest),
                    isBoss = spec.isBoss
                )
            )
        }
    }

    // ---- Collection: Themes & Screw Skins ----

    fun selectOrUnlockTheme(theme: WoodTheme) {
        val save = _uiState.value.save
        if (theme.id in save.unlockedThemes) {
            soundEngine.playButtonClick()
            val updated = save.copy(selectedThemeId = theme.id)
            saveRepo.save(updated)
            _uiState.update { it.copy(save = updated) }
            showToast("${theme.displayName} equipped")
        } else if (save.coins >= theme.cost) {
            soundEngine.playReward()
            val updated = save.copy(
                coins = save.coins - theme.cost,
                unlockedThemes = save.unlockedThemes + theme.id,
                selectedThemeId = theme.id
            )
            saveRepo.save(updated)
            _uiState.update { it.copy(save = updated) }
            showToast("Unlocked ${theme.displayName}!")
        } else {
            soundEngine.playBlockedKnock()
            showToast("Need ${theme.cost - save.coins} more coins")
        }
    }

    fun selectOrUnlockSkin(skin: ScrewSkin) {
        val save = _uiState.value.save
        if (skin.id in save.unlockedSkins) {
            soundEngine.playButtonClick()
            val updated = save.copy(selectedSkinId = skin.id)
            saveRepo.save(updated)
            _uiState.update { it.copy(save = updated) }
            showToast("${skin.displayName} equipped")
        } else if (save.coins >= skin.cost) {
            soundEngine.playReward()
            val updated = save.copy(
                coins = save.coins - skin.cost,
                unlockedSkins = save.unlockedSkins + skin.id,
                selectedSkinId = skin.id
            )
            saveRepo.save(updated)
            _uiState.update { it.copy(save = updated) }
            showToast("Unlocked ${skin.displayName}!")
        } else {
            soundEngine.playBlockedKnock()
            showToast("Need ${skin.cost - save.coins} more coins")
        }
    }

    // ---- Daily Rewards & Achievements ----

    fun canClaimDailyReward(): Boolean = _uiState.value.save.lastDailyRewardDate != todayKey()

    fun claimDailyReward() {
        if (!canClaimDailyReward()) return
        soundEngine.playReward()
        val save = _uiState.value.save
        val day = (save.dailyRewardDay % 7) + 1
        val reward = 40 + day * 20
        val updated = save.copy(
            coins = save.coins + reward,
            dailyRewardDay = day,
            lastDailyRewardDate = todayKey()
        )
        saveRepo.save(updated)
        _uiState.update { it.copy(save = updated) }
        showToast("Day $day reward: +$reward coins!")
    }

    fun progressForAchievement(def: AchievementDef): Int {
        val save = _uiState.value.save
        return when (def.id) {
            "first_timber", "level_10", "level_25", "level_50", "level_100" -> save.stats.levelsCleared
            "perfect_5", "perfect_20" -> save.stats.perfectSolves
            "screws_100", "screws_500" -> save.stats.screwsRemoved
            "streak_5" -> save.stats.bestStreak
            "rush_1000" -> save.stats.bestBrainRushScore
            "collector_3" -> save.unlockedThemes.size
            else -> 0
        }.coerceAtMost(def.target)
    }

    fun claimAchievement(def: AchievementDef) {
        val save = _uiState.value.save
        if (def.id in save.claimedAchievements) return
        if (progressForAchievement(def) < def.target) return
        soundEngine.playReward()
        val updated = save.copy(
            coins = save.coins + def.rewardCoins,
            claimedAchievements = save.claimedAchievements + def.id
        )
        saveRepo.save(updated)
        _uiState.update { it.copy(save = updated) }
        showToast("+${def.rewardCoins} coins claimed!")
    }

    // ---- Settings ----

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val save = _uiState.value.save
        val next = transform(save.settings)
        val updated = save.copy(settings = next)
        saveRepo.save(updated)
        soundEngine.updateSettings(next)
        _uiState.update { it.copy(save = updated) }
    }

    private fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
        toastClearJob?.cancel()
        toastClearJob = viewModelScope.launch {
            delay(2100)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
