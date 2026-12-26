package com.example.game.model

import androidx.compose.ui.graphics.Color

// Logical board coordinate system (aspect ratio 1000 : 1260)
const val BOARD_WIDTH = 1000f
const val BOARD_HEIGHT = 1260f
const val DEFAULT_TRAY_CAPACITY = 3
const val MAX_HEARTS = 5
const val HEART_REGEN_INTERVAL_MS = 15L * 60L * 1000L // 15 minutes per heart
const val REWARDED_AD_HEART_BONUS = 2

enum class DifficultyTier(val label: String, val color: Color) {
    EASY("Easy", Color(0xFF56C596)),
    MEDIUM("Medium", Color(0xFFE8B44C)),
    HARD("Hard", Color(0xFFFF9248)),
    EXPERT("Expert", Color(0xFFE85D66)),
    MASTER("Master", Color(0xFFC27AFF))
}

enum class AppScreen {
    MENU,
    LEVEL_SELECT,
    GAMEPLAY,
    COLLECTION,
    ACHIEVEMENTS
}

enum class GameMode(val displayName: String, val subtitle: String) {
    CLASSIC("Classic", "100 handcrafted stages"),
    ZEN("Zen Mode", "Relaxed, no timer"),
    BRAIN_RUSH("Brain Rush", "Timed combo sprint"),
    DAILY("Daily", "Today's special puzzle"),
    CHALLENGE("Challenge", "Strict move & time rules"),
    ENDLESS("Endless", "Infinite rising puzzles")
}

enum class ChallengeRule(val label: String) {
    LIMITED_MOVES("Limited Moves"),
    NO_HINTS("No Hints"),
    STRICT_TRAY("Few Holes"),
    TIMED_TRIAL("Speed Trial")
}

enum class ScrewColor(
    val id: Int,
    val label: String,
    val base: Color,
    val highlight: Color,
    val shadow: Color,
    val badgeShape: Int // 0 = circle dot, 1 = diamond, 2 = bar, 3 = triangle, 4 = hex
) {
    GOLD(0, "Gold", Color(0xFFE5AE3E), Color(0xFFFFE599), Color(0xFF8C5E14), 0),
    COPPER(1, "Copper", Color(0xFFD96F43), Color(0xFFFFB28E), Color(0xFF7D3418), 1),
    TEAL(2, "Emerald", Color(0xFF3FA384), Color(0xFF8BE8C9), Color(0xFF1A5745), 2),
    COBALT(3, "Cobalt", Color(0xFF4B84CE), Color(0xFF9AC5FF), Color(0xFF1F4270), 3),
    CRIMSON(4, "Ruby", Color(0xFFD44C59), Color(0xFFFF9CA6), Color(0xFF7A1D26), 4);

    companion object {
        fun fromId(id: Int): ScrewColor = entries.getOrElse(id) { GOLD }
    }
}

enum class WoodTheme(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val cost: Int,
    val bgTop: Color,
    val bgBottom: Color,
    val boardSurface: Color,
    val boardFrame: Color,
    val boardBevel: Color,
    val accent: Color,
    val accentGlow: Color,
    val plankLight: Color,
    val plankMid: Color,
    val plankDark: Color,
    val grainLine: Color,
    val textPrimary: Color,
    val useWorkshopPhoto: Boolean = false
) {
    CLASSIC_OAK(
        id = "classic_oak",
        displayName = "Classic Oak",
        subtitle = "Sunlit artisan workshop",
        cost = 0,
        bgTop = Color(0xFF432717),
        bgBottom = Color(0xFF211209),
        boardSurface = Color(0xFF5D3A21),
        boardFrame = Color(0xFF3E2413),
        boardBevel = Color(0xFF8C5B35),
        accent = Color(0xFFE8B44C),
        accentGlow = Color(0x66FFD875),
        plankLight = Color(0xFFD9A368),
        plankMid = Color(0xFFC0834B),
        plankDark = Color(0xFF8E582C),
        grainLine = Color(0x2E532E14),
        textPrimary = Color(0xFFFAF0E1),
        useWorkshopPhoto = true
    ),
    DARK_WALNUT(
        id = "dark_walnut",
        displayName = "Dark Walnut",
        subtitle = "Smoked espresso timber",
        cost = 180,
        bgTop = Color(0xFF2B1D17),
        bgBottom = Color(0xFF120B08),
        boardSurface = Color(0xFF3A2820),
        boardFrame = Color(0xFF241712),
        boardBevel = Color(0xFF6B4C3D),
        accent = Color(0xFFF0B865),
        accentGlow = Color(0x66F0B865),
        plankLight = Color(0xFF8C6248),
        plankMid = Color(0xFF6D4834),
        plankDark = Color(0xFF472C1E),
        grainLine = Color(0x381E110A),
        textPrimary = Color(0xFFF6E9DA)
    ),
    GOLDEN_LUXURY(
        id = "golden_luxury",
        displayName = "Golden Luxury",
        subtitle = "Gilded mahogany inlay",
        cost = 320,
        bgTop = Color(0xFF3E1818),
        bgBottom = Color(0xFF1D090B),
        boardSurface = Color(0xFF562321),
        boardFrame = Color(0xFF341212),
        boardBevel = Color(0xFFD4A244),
        accent = Color(0xFFFFD66B),
        accentGlow = Color(0x80FFD66B),
        plankLight = Color(0xFFAE4B3D),
        plankMid = Color(0xFF8B332A),
        plankDark = Color(0xFF5B1B18),
        grainLine = Color(0x33FFD66B),
        textPrimary = Color(0xFFFFF4DC)
    ),
    ICE_WOOD(
        id = "ice_wood",
        displayName = "Ice Wood",
        subtitle = "Frosted Nordic birch",
        cost = 260,
        bgTop = Color(0xFF274254),
        bgBottom = Color(0xFF12212C),
        boardSurface = Color(0xFF37596F),
        boardFrame = Color(0xFF203848),
        boardBevel = Color(0xFF8AC9E6),
        accent = Color(0xFF7FE0FF),
        accentGlow = Color(0x667FE0FF),
        plankLight = Color(0xFFD7E8F2),
        plankMid = Color(0xFFA9C7DA),
        plankDark = Color(0xFF6E93AB),
        grainLine = Color(0x28345973),
        textPrimary = Color(0xFFEFF8FC)
    ),
    NEON_CYBER(
        id = "neon_cyber",
        displayName = "Neon Cyber",
        subtitle = "Carbon ash & synth glow",
        cost = 400,
        bgTop = Color(0xFF181930),
        bgBottom = Color(0xFF0A0B18),
        boardSurface = Color(0xFF232542),
        boardFrame = Color(0xFF13152A),
        boardBevel = Color(0xFF3DEEFF),
        accent = Color(0xFF3DEEFF),
        accentGlow = Color(0x733DEEFF),
        plankLight = Color(0xFF4F557D),
        plankMid = Color(0xFF373B5E),
        plankDark = Color(0xFF22243D),
        grainLine = Color(0x35FF4FC4),
        textPrimary = Color(0xFFECFAFF)
    ),
    AUTUMN_FOREST(
        id = "autumn_forest",
        displayName = "Autumn Forest",
        subtitle = "Cedar & maple warmth",
        cost = 240,
        bgTop = Color(0xFF4E2614),
        bgBottom = Color(0xFF241108),
        boardSurface = Color(0xFF6A381E),
        boardFrame = Color(0xFF3F1E0E),
        boardBevel = Color(0xFFDC7B3B),
        accent = Color(0xFFFFA94D),
        accentGlow = Color(0x66FFA94D),
        plankLight = Color(0xFFDF8C4E),
        plankMid = Color(0xFFBC642F),
        plankDark = Color(0xFF7D3A18),
        grainLine = Color(0x334A1D09),
        textPrimary = Color(0xFFFFF0DF)
    ),
    MINIMAL_JAPANESE(
        id = "minimal_japanese",
        displayName = "Hinoki Zen",
        subtitle = "Minimal Japanese cypress",
        cost = 300,
        bgTop = Color(0xFF4B453C),
        bgBottom = Color(0xFF2B2721),
        boardSurface = Color(0xFFD8CCB8),
        boardFrame = Color(0xFF8E7C64),
        boardBevel = Color(0xFFECE2D0),
        accent = Color(0xFFC85B45),
        accentGlow = Color(0x55C85B45),
        plankLight = Color(0xFFEADAC2),
        plankMid = Color(0xFFD2BC9B),
        plankDark = Color(0xFFA68B69),
        grainLine = Color(0x286B563A),
        textPrimary = Color(0xFFFAF6EE)
    ),
    COSMIC_WOOD(
        id = "cosmic_wood",
        displayName = "Cosmic Wood",
        subtitle = "Nebula-stained star oak",
        cost = 480,
        bgTop = Color(0xFF2A1945),
        bgBottom = Color(0xFF100820),
        boardSurface = Color(0xFF3B245C),
        boardFrame = Color(0xFF211238),
        boardBevel = Color(0xFFA87CFF),
        accent = Color(0xFFC79DFF),
        accentGlow = Color(0x73C79DFF),
        plankLight = Color(0xFF7D5AA6),
        plankMid = Color(0xFF5E3F85),
        plankDark = Color(0xFF3B2358),
        grainLine = Color(0x38FFD57A),
        textPrimary = Color(0xFFF6EEFF)
    );

    companion object {
        fun fromId(id: String): WoodTheme = entries.find { it.id == id } ?: CLASSIC_OAK
    }
}

enum class ScrewSkin(
    val id: String,
    val displayName: String,
    val cost: Int,
    val rimLight: Color,
    val rimMid: Color,
    val rimDark: Color,
    val slotColor: Color,
    val isRainbow: Boolean = false
) {
    GOLD(
        "gold", "Brass Gold", 0,
        Color(0xFFFFEBA8), Color(0xFFE0A535), Color(0xFF784E0E), Color(0xFF422905)
    ),
    SILVER(
        "silver", "Brushed Silver", 120,
        Color(0xFFF8FAFC), Color(0xFFB7C2CE), Color(0xFF525E6B), Color(0xFF2A323B)
    ),
    ROSE_GOLD(
        "rose_gold", "Rose Gold", 200,
        Color(0xFFFFE0D9), Color(0xFFDE8B7C), Color(0xFF7D3D35), Color(0xFF4A1F1A)
    ),
    CRYSTAL(
        "crystal", "Crystal Quartz", 280,
        Color(0xFFE9FCFF), Color(0xFF7EDBF2), Color(0xFF287594), Color(0xFF144257)
    ),
    NEON(
        "neon", "Neon Volt", 340,
        Color(0xFFCCFFF5), Color(0xFF2EE8BE), Color(0xFF0E7868), Color(0xFF073A32)
    ),
    RAINBOW(
        "rainbow", "Prism Rainbow", 420,
        Color(0xFFFFF5B8), Color(0xFFFF75B5), Color(0xFF5B6BFF), Color(0xFF27184A),
        isRainbow = true
    ),
    BLACK_LUXURY(
        "black_luxury", "Obsidian Gold", 380,
        Color(0xFF7E756B), Color(0xFF2C2724), Color(0xFF0F0D0B), Color(0xFFE8B44C)
    );

    companion object {
        fun fromId(id: String): ScrewSkin = entries.find { it.id == id } ?: GOLD
    }
}

enum class PowerUpType(val displayName: String, val coinCost: Int) {
    HINT("Hint", 25),
    UNDO("Undo", 15),
    EXTRA_SLOT("+Hole", 45),
    REMOVER("Chisel", 50),
    SHUFFLE("Swap", 35),
    SLOW_MO("Slow-Mo", 30),
    REVEAL("Reveal", 60),
    MAGNET("Extract", 55)
}

enum class PlankShape {
    BEAM,       // Rounded horizontal/vertical plank
    DIAMOND,    // Diamond plate
    TRIANGLE,   // Rounded triangular brace
    RING,       // Hollow frame / ring segment
    HEART,      // Heart wood cutout
    STAR,       // Star wood emblem
    PETAL       // Rounded flower petal
}

data class LocalHole(
    val lx: Float,
    val ly: Float,
    val screwId: Int? = null
)

data class WoodPlank(
    val id: Int,
    val shape: PlankShape,
    val layer: Int,            // 0 = back, 1 = mid, 2 = front, 3 = crown
    val colorGroup: ScrewColor,
    val width: Float,
    val height: Float,
    val x: Float,
    val y: Float,
    val angle: Float = 0f,     // degrees
    val holes: List<LocalHole>,
    val woodToneShift: Float = 0f, // -0.15..+0.15 for natural variety
    // Physics runtime fields
    val vx: Float = 0f,
    val vy: Float = 0f,
    val angularVelocity: Float = 0f,
    val pivotScrewId: Int? = null,
    val pivotLocalX: Float = 0f,
    val pivotLocalY: Float = 0f,
    val pivotWorldX: Float = 0f,
    val pivotWorldY: Float = 0f,
    val isReleased: Boolean = false,
    val isCleared: Boolean = false,
    val alpha: Float = 1f,
    val settleTime: Float = 0f,
    val bounceFlash: Float = 0f
)

data class BoardScrew(
    val id: Int,
    val x: Float,
    val y: Float,
    val color: ScrewColor,
    val lockedByScrewId: Int? = null,
    val isRemoved: Boolean = false,
    val isInTray: Boolean = false,
    val isParkedInHoleId: Int? = null,
    val spinAngle: Float = 0f,
    val targetSpinAngle: Float = 0f,
    val liftProgress: Float = 0f,  // 0 = seated, 1 = extracted
    val isBlocked: Boolean = false,
    val shakeTimer: Float = 0f,
    val glowPulse: Float = 0f
)

data class EmptyHole(
    val id: Int,
    val x: Float,
    val y: Float,
    val occupiedByScrewId: Int? = null,
    val isCovered: Boolean = false
)

data class FlyingScrewAnim(
    val screwId: Int,
    val color: ScrewColor,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val progress: Float, // 0..1
    val toHoleId: Int? = null,
    val toTrayIndex: Int? = null,
    val toBin: Boolean = false,
    val startSpin: Float = 0f,
    val endSpin: Float = 240f
)

data class HoleFlash(
    val x: Float,
    val y: Float,
    val color: Color,
    val life: Float,
    val maxLife: Float,
    val maxRadius: Float = 66f
)

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val rotation: Float,
    val vRot: Float,
    val color: Color,
    val life: Float,     // remaining seconds
    val maxLife: Float,
    val isSpark: Boolean = false
)

data class FloatingText(
    val x: Float,
    val y: Float,
    val text: String,
    val color: Color,
    val life: Float,
    val maxLife: Float
)

data class LevelSpec(
    val number: Int,
    val title: String,
    val chapter: String,
    val silhouetteName: String,
    val isBoss: Boolean,
    val isDaily: Boolean = false,
    val planks: List<WoodPlank>,
    val screws: List<BoardScrew>,
    val emptyHoles: List<EmptyHole>,
    val trayCapacity: Int = DEFAULT_TRAY_CAPACITY,
    val timeLimitSeconds: Int = 0, // 0 = no limit
    val moveLimit: Int = 0,        // 0 = no limit
    val challengeRule: ChallengeRule? = null,
    val solutionOrder: List<Int> = emptyList(),
    val difficulty: DifficultyTier = DifficultyTier.EASY
)

data class BoardSnapshot(
    val planks: List<WoodPlank>,
    val screws: List<BoardScrew>,
    val emptyHoles: List<EmptyHole>,
    val trayScrewIds: List<Int>,
    val movesUsed: Int,
    val score: Int,
    val combo: Int
)

enum class GameStatus {
    PLAYING,
    PAUSED,
    WON,
    FAILED_DEADLOCK,
    FAILED_TRAY_FULL,
    FAILED_TIMEOUT,
    FAILED_OUT_OF_MOVES
}

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val target: Int,
    val rewardCoins: Int
)

data class PlayerStats(
    val levelsCleared: Int = 0,
    val totalStars: Int = 0,
    val perfectSolves: Int = 0,
    val screwsRemoved: Int = 0,
    val planksReleased: Int = 0,
    val bestBrainRushScore: Int = 0,
    val bestEndlessLevel: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val dailyStreak: Int = 0
)

enum class GraphicsQuality(
    val displayName: String,
    val description: String,
    val particleScale: Float,
    val maxParticles: Int,
    val grainLinesBeam: Int,
    val fullGlowPulses: Boolean,
    val boardCacheScale: Float
) {
    HIGH(
        displayName = "High Quality",
        description = "Maximum wood detail & shadows",
        particleScale = 1.0f,
        maxParticles = 64,
        grainLinesBeam = 5,
        fullGlowPulses = true,
        boardCacheScale = 1.0f
    ),
    BALANCED(
        displayName = "Balanced",
        description = "Smooth 60 FPS with rich visuals",
        particleScale = 0.7f,
        maxParticles = 42,
        grainLinesBeam = 3,
        fullGlowPulses = true,
        boardCacheScale = 0.85f
    ),
    PERFORMANCE(
        displayName = "Performance",
        description = "Tuned for low-end Android phones",
        particleScale = 0.42f,
        maxParticles = 24,
        grainLinesBeam = 2,
        fullGlowPulses = false,
        boardCacheScale = 0.65f
    );

    companion object {
        fun fromName(name: String): GraphicsQuality =
            entries.find { it.name == name } ?: BALANCED
    }
}

data class GameSettings(
    val soundVolume: Float = 0.8f,
    val musicVolume: Float = 0.35f,
    val muted: Boolean = false,
    val asmrMode: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val vfxIntensity: Float = 1.0f,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.BALANCED,
    val debugMode: Boolean = false
)

data class SaveState(
    val highestUnlockedLevel: Int = 1,
    val levelStars: Map<Int, Int> = emptyMap(),
    val perfectLevels: Set<Int> = emptySet(),
    val coins: Int = 250,
    val unlockedThemes: Set<String> = setOf(WoodTheme.CLASSIC_OAK.id),
    val selectedThemeId: String = WoodTheme.CLASSIC_OAK.id,
    val unlockedSkins: Set<String> = setOf(ScrewSkin.GOLD.id),
    val selectedSkinId: String = ScrewSkin.GOLD.id,
    val powerUpCounts: Map<PowerUpType, Int> = mapOf(
        PowerUpType.HINT to 3,
        PowerUpType.UNDO to 5,
        PowerUpType.EXTRA_SLOT to 2,
        PowerUpType.REMOVER to 2,
        PowerUpType.SHUFFLE to 2,
        PowerUpType.SLOW_MO to 2,
        PowerUpType.REVEAL to 2,
        PowerUpType.MAGNET to 2
    ),
    val claimedAchievements: Set<String> = emptySet(),
    val lastDailyCompletedDate: String = "",
    val lastDailyRewardDate: String = "",
    val dailyRewardDay: Int = 0,
    val hearts: Int = MAX_HEARTS,
    val lastHeartRegenTimestampMs: Long = 0L,
    val lastDailyFreeHeartDate: String = "",
    val stats: PlayerStats = PlayerStats(),
    val settings: GameSettings = GameSettings()
)

val ALL_ACHIEVEMENTS = listOf(
    AchievementDef("first_timber", "First Timber", "Clear your first wooden level", 1, 50),
    AchievementDef("level_10", "Workshop Apprentice", "Reach level 10", 10, 120),
    AchievementDef("level_25", "Skilled Joiner", "Reach level 25", 25, 220),
    AchievementDef("level_50", "Master Carpenter", "Reach level 50", 50, 380),
    AchievementDef("level_100", "Grand Timberwright", "Clear all 100 levels", 100, 800),
    AchievementDef("perfect_5", "Clean Cut", "Earn 5 Perfect Solves", 5, 140),
    AchievementDef("perfect_20", "Surgical Precision", "Earn 20 Perfect Solves", 20, 320),
    AchievementDef("screws_100", "Iron Wrist", "Remove 100 screws", 100, 100),
    AchievementDef("screws_500", "Bolt Virtuoso", "Remove 500 screws", 500, 260),
    AchievementDef("streak_5", "Hot Streak", "Solve 5 levels in a row without hints", 5, 160),
    AchievementDef("rush_1000", "Rush Sprinter", "Score 1,000+ in Brain Rush", 1000, 200),
    AchievementDef("collector_3", "Theme Curator", "Unlock 3 wood themes", 3, 180)
)
