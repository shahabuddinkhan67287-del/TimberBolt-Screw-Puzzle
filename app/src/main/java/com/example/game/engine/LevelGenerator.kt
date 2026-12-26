package com.example.game.engine

import com.example.game.model.BOARD_HEIGHT
import com.example.game.model.BOARD_WIDTH
import com.example.game.model.BoardScrew
import com.example.game.model.ChallengeRule
import com.example.game.model.DEFAULT_TRAY_CAPACITY
import com.example.game.model.DifficultyTier
import com.example.game.model.EmptyHole
import com.example.game.model.LevelSpec
import com.example.game.model.LocalHole
import com.example.game.model.PlankShape
import com.example.game.model.ScrewColor
import com.example.game.model.WoodPlank
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates 100 distinct, handcrafted + silhouette-driven playable wooden screw puzzles,
 * plus Daily Puzzle, Endless Mode, Brain Rush, and Challenge Mode specs.
 *
 * Every plank's screw coordinates are strictly computed from the plank's center, rotation,
 * and local hole offsets so screws visually and physically pierce the exact hole centers.
 */
object LevelGenerator {

    private class Builder {
        private var nextPlankId = 1
        private var nextScrewId = 1
        private var nextHoleId = 1
        val planks = mutableListOf<WoodPlank>()
        val screws = mutableListOf<BoardScrew>()
        val emptyHoles = mutableListOf<EmptyHole>()

        fun addPlank(
            shape: PlankShape = PlankShape.BEAM,
            layer: Int,
            color: ScrewColor,
            x: Float,
            y: Float,
            width: Float,
            height: Float = 94f,
            angle: Float = 0f,
            holeOffsets: List<Pair<Float, Float>>,
            toneShift: Float = 0f,
            lockedScrewIndices: Set<Int> = emptySet(),
            keyScrewId: Int? = null
        ): List<Int> {
            val rad = Math.toRadians(angle.toDouble())
            val c = cos(rad).toFloat()
            val s = sin(rad).toFloat()
            val localHoles = mutableListOf<LocalHole>()
            val createdIds = mutableListOf<Int>()

            holeOffsets.forEachIndexed { idx, (lx, ly) ->
                val sid = nextScrewId++
                val wx = x + lx * c - ly * s
                val wy = y + lx * s + ly * c
                val lockId = if (idx in lockedScrewIndices) keyScrewId else null
                screws += BoardScrew(
                    id = sid,
                    x = wx,
                    y = wy,
                    color = color,
                    lockedByScrewId = lockId
                )
                localHoles += LocalHole(lx = lx, ly = ly, screwId = sid)
                createdIds += sid
            }

            planks += WoodPlank(
                id = nextPlankId++,
                shape = shape,
                layer = layer,
                colorGroup = color,
                width = width,
                height = height,
                x = x,
                y = y,
                angle = angle,
                holes = localHoles,
                woodToneShift = toneShift
            )
            return createdIds
        }

        fun addEmptyHole(x: Float, y: Float) {
            emptyHoles += EmptyHole(id = nextHoleId++, x = x, y = y)
        }
    }

    private fun chapterFor(level: Int): String = when {
        level <= 10 -> "Workshop Basics"
        level <= 25 -> "Artisan Joinery"
        level <= 50 -> "Clockwork Layers"
        level <= 75 -> "Geometric Mastery"
        else -> "Grandmaster Vault"
    }

    fun difficultyFor(level: Int, isBoss: Boolean = false, challengeRule: ChallengeRule? = null): DifficultyTier = when {
        challengeRule == ChallengeRule.STRICT_TRAY -> DifficultyTier.EXPERT
        level <= 10 -> if (isBoss) DifficultyTier.MEDIUM else DifficultyTier.EASY
        level <= 30 -> if (isBoss) DifficultyTier.HARD else DifficultyTier.MEDIUM
        level <= 55 -> if (isBoss) DifficultyTier.EXPERT else DifficultyTier.HARD
        level <= 80 -> if (isBoss) DifficultyTier.MASTER else DifficultyTier.EXPERT
        else -> DifficultyTier.MASTER
    }

    private val SILHOUETTES = listOf(
        "Oak Bar", "Crossed Pair", "Twin Bridge", "Timber House", "Diamond Frame",
        "Wooden Heart", "Golden Star", "Butterfly Wings", "Bloom Flower", "Clock Tower",
        "Mini Robot", "Garden Gate", "Windmill", "Sailboat", "Hourglass",
        "Paper Lantern", "Roman Arch", "Layered Crown", "Globe Frame", "Workshop Crest"
    )

    fun generateLevel(
        levelNumber: Int,
        isDaily: Boolean = false,
        customSeed: Long? = null,
        challengeRule: ChallengeRule? = null,
        brainRush: Boolean = false
    ): LevelSpec {
        val n = levelNumber.coerceAtLeast(1)
        val isBoss = n % 10 == 0 && !isDaily
        val b = Builder()

        val palette = when {
            n <= 4 -> listOf(ScrewColor.GOLD)
            n <= 10 -> listOf(ScrewColor.GOLD, ScrewColor.COPPER)
            n <= 24 -> listOf(ScrewColor.GOLD, ScrewColor.COPPER, ScrewColor.TEAL)
            n <= 52 -> listOf(ScrewColor.GOLD, ScrewColor.COPPER, ScrewColor.TEAL, ScrewColor.COBALT)
            else -> listOf(ScrewColor.GOLD, ScrewColor.COPPER, ScrewColor.TEAL, ScrewColor.COBALT, ScrewColor.CRIMSON)
        }

        val cx = BOARD_WIDTH / 2f
        val cy = BOARD_HEIGHT * 0.48f
        val seed = customSeed ?: (n * 7919L + if (isDaily) 42197L else 1013L)
        val rng = Random(seed)

        val silhouetteName: String
        val title: String

        if (n <= 20 && customSeed == null) {
            silhouetteName = SILHOUETTES[(n - 1) % SILHOUETTES.size]
            title = if (isBoss) "Boss: $silhouetteName" else silhouetteName
            buildHandcraftedLevel(b, n, cx, cy, palette)
        } else {
            val templateIdx = ((n - 1) % 12) + (if (customSeed != null) absMod(customSeed.toInt(), 5) else 0)
            val normalizedIdx = templateIdx % 12
            val names = listOf(
                "Timber Arch", "Crossed Truss", "Star Mandala", "Lantern Stack",
                "Floating Bridge", "Pagoda Tier", "Diamond Vault", "Twin Wings",
                "Clockwork Gear", "Lotus Bloom", "Citadel Gate", "Grand Crest"
            )
            silhouetteName = names[normalizedIdx]
            title = when {
                isDaily -> "Daily: $silhouetteName"
                isBoss -> "Boss: $silhouetteName"
                else -> silhouetteName
            }
            buildProceduralSilhouette(b, normalizedIdx, n, cx, cy, palette, rng)
        }

        // Strategic limited empty holes: every hole matters!
        // Early tutorial levels get 3 forgiving holes; middle & advanced levels tighten to 2 critical holes.
        val candidateHoles = listOf(
            // Top corners & center
            cx - 290f to 165f,
            cx + 290f to 165f,
            cx to 150f,
            // Bottom corners & center
            cx - 290f to BOARD_HEIGHT - 165f,
            cx + 290f to BOARD_HEIGHT - 165f,
            cx to BOARD_HEIGHT - 150f,
            // Side strategic anchors
            145f to cy - 165f,
            BOARD_WIDTH - 145f to cy - 165f,
            145f to cy + 165f,
            BOARD_WIDTH - 145f to cy + 165f
        )
        // Only place holes clear of initial screws and NOT covered by starting planks
        val safeUncoveredHoles = candidateHoles.filter { (hx, hy) ->
            b.screws.none { sc -> kotlin.math.hypot(sc.x - hx, sc.y - hy) < 76f } &&
                b.planks.none { p -> PhysicsEngine.pointInsidePlank(p, hx, hy, padding = 10f) }
        }
        val fallbackHoles = candidateHoles.filter { (hx, hy) ->
            b.screws.none { sc -> kotlin.math.hypot(sc.x - hx, sc.y - hy) < 76f }
        }
        val orderedPool = (safeUncoveredHoles + fallbackHoles.filter { it !in safeUncoveredHoles })

        val targetHoleCount = when {
            challengeRule == ChallengeRule.STRICT_TRAY -> 2
            n <= 1 -> 3 // Friendly tutorial onboarding
            n <= 4 -> 3 // Gentle early intro
            n <= 10 -> if (isBoss) 2 else 3
            else -> 2 // Tight strategic puzzle: finishing a plank frees its sockets!
        }

        val trayCap = when (challengeRule) {
            ChallengeRule.STRICT_TRAY -> 2
            else -> DEFAULT_TRAY_CAPACITY
        }
        val timeLimit = when {
            brainRush -> (52 - (n / 10) * 2).coerceAtLeast(30)
            challengeRule == ChallengeRule.TIMED_TRIAL -> (48 + b.screws.size * 2).coerceAtMost(95)
            else -> 0
        }
        val moveLimit = when (challengeRule) {
            ChallengeRule.LIMITED_MOVES -> b.screws.size + 1
            else -> 0
        }
        val difficulty = difficultyFor(n, isBoss, challengeRule)

        // Start with targetHoleCount and only add 1 extra hole if the solver proves it strictly needs it
        var holeCount = targetHoleCount.coerceAtMost(orderedPool.size)
        var finalSpec: LevelSpec? = null
        while (holeCount <= orderedPool.size) {
            val holes = orderedPool.take(holeCount).mapIndexed { idx, (hx, hy) ->
                EmptyHole(id = idx + 1, x = hx, y = hy)
            }
            val (occScrews, occHoles) = PhysicsEngine.recomputeOcclusion(b.planks, b.screws, holes)
            val candidate = LevelSpec(
                number = n,
                title = title,
                chapter = if (isDaily) "Daily Special" else chapterFor(n),
                silhouetteName = silhouetteName,
                isBoss = isBoss,
                isDaily = isDaily,
                planks = b.planks,
                screws = occScrews,
                emptyHoles = occHoles,
                trayCapacity = trayCap,
                timeLimitSeconds = timeLimit,
                moveLimit = moveLimit,
                challengeRule = challengeRule,
                difficulty = difficulty
            )
            val res = LevelSolver.evaluateBoard(
                planks = candidate.planks,
                screws = candidate.screws,
                emptyHoles = candidate.emptyHoles,
                nodeBudget = 6000
            )
            if (res.status == LevelSolver.SolvabilityStatus.SOLVABLE) {
                finalSpec = candidate.copy(solutionOrder = res.winningPath)
                break
            }
            finalSpec = candidate
            holeCount++
        }

        // Last-resort safeguard: if locks created an edge-case deadlock, drop locks and re-verify
        var checked = finalSpec!!
        if (LevelSolver.evaluateBoard(checked.planks, checked.screws, checked.emptyHoles, 6000).status != LevelSolver.SolvabilityStatus.SOLVABLE) {
            val unlockedScrews = checked.screws.map { it.copy(lockedByScrewId = null) }
            val (reScrews, reHoles) = PhysicsEngine.recomputeOcclusion(b.planks, unlockedScrews, checked.emptyHoles)
            val res = LevelSolver.evaluateBoard(b.planks, reScrews, reHoles, 6000)
            checked = checked.copy(
                screws = reScrews,
                emptyHoles = reHoles,
                solutionOrder = res.winningPath
            )
        }
        return checked
    }

    fun generateDailyPuzzle(): LevelSpec {
        val dateStr = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val seed = dateStr.toLongOrNull() ?: 20261225L
        val pseudoLevel = 22 + absMod(seed.toInt(), 50)
        return generateLevel(
            levelNumber = pseudoLevel,
            isDaily = true,
            customSeed = seed
        )
    }

    private fun absMod(v: Int, m: Int): Int = ((v % m) + m) % m

    private fun buildHandcraftedLevel(
        b: Builder,
        n: Int,
        cx: Float,
        cy: Float,
        p: List<ScrewColor>
    ) {
        fun c(i: Int) = p[i % p.size]
        when (n) {
            // Level 1: Iconic single oak plank tutorial + warm second plank
            1 -> {
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy - 110f, 520f, 108f, 0f, listOf(-195f to 0f, 195f to 0f), 0.06f)
                b.addPlank(PlankShape.BEAM, 0, c(0), cx, cy + 120f, 440f, 104f, -4f, listOf(-160f to 0f, 160f to 0f), -0.06f)
            }
            // Level 2: Crossed pair
            2 -> {
                b.addPlank(PlankShape.BEAM, 0, c(0), cx, cy, 620f, 96f, 0f, listOf(-245f to 0f, 245f to 0f), -0.08f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy, 520f, 96f, 90f, listOf(-200f to 0f, 200f to 0f), 0.08f)
            }
            // Level 3: Twin Bridge
            3 -> {
                b.addPlank(PlankShape.BEAM, 0, c(0), cx - 190f, cy + 20f, 440f, 92f, 90f, listOf(-165f to 0f, 165f to 0f), -0.08f)
                b.addPlank(PlankShape.BEAM, 0, c(0), cx + 190f, cy + 20f, 440f, 92f, 90f, listOf(-165f to 0f, 165f to 0f), -0.04f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy - 110f, 540f, 98f, 0f, listOf(-200f to 0f, 200f to 0f), 0.08f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy + 130f, 540f, 98f, 0f, listOf(-200f to 0f, 200f to 0f), 0.04f)
            }
            // Level 4: Timber House
            4 -> {
                b.addPlank(PlankShape.BEAM, 0, c(0), cx, cy + 185f, 460f, 92f, 0f, listOf(-170f to 0f, 170f to 0f), -0.08f)
                b.addPlank(PlankShape.BEAM, 0, c(0), cx - 165f, cy + 50f, 320f, 88f, 90f, listOf(-115f to 0f, 115f to 0f), -0.04f)
                b.addPlank(PlankShape.BEAM, 0, c(0), cx + 165f, cy + 50f, 320f, 88f, 90f, listOf(-115f to 0f, 115f to 0f), 0.02f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx - 115f, cy - 135f, 340f, 88f, -34f, listOf(-120f to 0f, 120f to 0f), 0.08f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx + 115f, cy - 135f, 340f, 88f, 34f, listOf(-120f to 0f, 120f to 0f), 0.1f)
            }
            // Level 5: Diamond Frame (first multi-color!)
            5 -> {
                b.addPlank(PlankShape.DIAMOND, 0, c(0), cx, cy, 340f, 340f, 0f, listOf(0f to -110f, 0f to 110f), -0.08f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx, cy - 115f, 420f, 86f, -32f, listOf(-155f to 0f, 155f to 0f), 0.08f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx, cy + 115f, 420f, 86f, 32f, listOf(-155f to 0f, 155f to 0f), 0.04f)
                b.addPlank(PlankShape.BEAM, 2, c(0), cx, cy, 520f, 82f, 0f, listOf(-205f to 0f, 205f to 0f), 0.1f)
            }
            // Level 6: Wooden Heart
            6 -> {
                b.addPlank(PlankShape.HEART, 0, c(1), cx, cy - 10f, 420f, 390f, 0f, listOf(-95f to -65f, 95f to -65f), 0.05f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx - 100f, cy + 40f, 360f, 84f, 42f, listOf(-125f to 0f, 125f to 0f), -0.06f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx + 100f, cy + 40f, 360f, 84f, -42f, listOf(-125f to 0f, 125f to 0f), -0.02f)
                b.addPlank(PlankShape.BEAM, 2, c(1), cx, cy - 125f, 340f, 80f, 0f, listOf(-120f to 0f, 120f to 0f), 0.1f)
            }
            // Level 7: Golden Star
            7 -> {
                b.addPlank(PlankShape.STAR, 0, c(0), cx, cy, 380f, 380f, 0f, listOf(-110f to 15f, 110f to 15f), -0.05f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx, cy, 540f, 84f, 28f, listOf(-205f to 0f, 205f to 0f), 0.06f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy, 540f, 84f, -28f, listOf(-205f to 0f, 205f to 0f), 0.02f)
                b.addPlank(PlankShape.BEAM, 2, c(1), cx, cy - 10f, 400f, 78f, 90f, listOf(-145f to 0f, 145f to 0f), 0.11f)
            }
            // Level 8: Butterfly Wings
            8 -> {
                b.addPlank(PlankShape.PETAL, 0, c(1), cx - 155f, cy - 75f, 270f, 150f, -28f, listOf(-85f to 0f, 85f to 0f), 0.04f)
                b.addPlank(PlankShape.PETAL, 0, c(1), cx + 155f, cy - 75f, 270f, 150f, 28f, listOf(-85f to 0f, 85f to 0f), 0.04f)
                b.addPlank(PlankShape.PETAL, 0, c(0), cx - 140f, cy + 95f, 250f, 136f, 24f, listOf(-75f to 0f, 75f to 0f), -0.04f)
                b.addPlank(PlankShape.PETAL, 0, c(0), cx + 140f, cy + 95f, 250f, 136f, -24f, listOf(-75f to 0f, 75f to 0f), -0.04f)
                b.addPlank(PlankShape.BEAM, 2, c(0), cx, cy + 5f, 420f, 84f, 90f, listOf(-155f to 0f, 155f to 0f), 0.1f)
            }
            // Level 9: Bloom Flower
            9 -> {
                b.addPlank(PlankShape.RING, 0, c(0), cx, cy, 340f, 340f, 0f, listOf(-120f to 0f, 120f to 0f), -0.06f)
                b.addPlank(PlankShape.PETAL, 1, c(1), cx, cy - 165f, 250f, 110f, 90f, listOf(-78f to 0f, 78f to 0f), 0.06f)
                b.addPlank(PlankShape.PETAL, 1, c(1), cx, cy + 165f, 250f, 110f, 90f, listOf(-78f to 0f, 78f to 0f), 0.06f)
                b.addPlank(PlankShape.PETAL, 1, c(0), cx - 165f, cy, 250f, 110f, 0f, listOf(-78f to 0f, 78f to 0f), 0.08f)
                b.addPlank(PlankShape.PETAL, 1, c(0), cx + 165f, cy, 250f, 110f, 0f, listOf(-78f to 0f, 78f to 0f), 0.08f)
            }
            // Level 10: BOSS Clock Tower
            10 -> {
                b.addPlank(PlankShape.RING, 0, c(0), cx, cy - 135f, 300f, 300f, 0f, listOf(-105f to 0f, 105f to 0f), -0.08f)
                b.addPlank(PlankShape.BEAM, 0, c(1), cx - 135f, cy + 145f, 360f, 84f, 90f, listOf(-135f to 0f, 135f to 0f), -0.04f)
                b.addPlank(PlankShape.BEAM, 0, c(1), cx + 135f, cy + 145f, 360f, 84f, 90f, listOf(-135f to 0f, 135f to 0f), -0.04f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy + 20f, 440f, 84f, 0f, listOf(-165f to 0f, 165f to 0f), 0.04f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx, cy + 215f, 440f, 84f, 0f, listOf(-165f to 0f, 165f to 0f), 0.06f)
                b.addPlank(PlankShape.BEAM, 2, c(0), cx, cy - 135f, 240f, 68f, -35f, listOf(-82f to 0f, 82f to 0f), 0.1f)
                b.addPlank(PlankShape.TRIANGLE, 2, c(1), cx, cy - 290f, 280f, 150f, 0f, listOf(-75f to 40f, 75f to 40f), 0.12f)
            }
            // Levels 11–20: Distinct multi-layer silhouette structures
            11 -> { // Mini Robot
                b.addPlank(PlankShape.BEAM, 0, c(2), cx, cy + 40f, 320f, 210f, 0f, listOf(-110f to -55f, 110f to -55f), -0.05f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy - 145f, 260f, 128f, 0f, listOf(-88f to 0f, 88f to 0f), 0.06f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx - 195f, cy + 35f, 240f, 72f, 90f, listOf(-82f to 0f, 82f to 0f), 0.04f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx + 195f, cy + 35f, 240f, 72f, 90f, listOf(-82f to 0f, 82f to 0f), 0.04f)
                b.addPlank(PlankShape.BEAM, 2, c(2), cx, cy + 195f, 380f, 78f, 0f, listOf(-145f to 0f, 145f to 0f), 0.1f)
            }
            12 -> { // Garden Gate
                b.addPlank(PlankShape.BEAM, 0, c(0), cx - 195f, cy, 480f, 84f, 90f, listOf(-180f to 0f, 180f to 0f), -0.08f)
                b.addPlank(PlankShape.BEAM, 0, c(0), cx + 195f, cy, 480f, 84f, 90f, listOf(-180f to 0f, 180f to 0f), -0.08f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx, cy - 170f, 520f, 84f, 0f, listOf(-205f to 0f, 205f to 0f), 0.06f)
                b.addPlank(PlankShape.BEAM, 1, c(2), cx, cy, 480f, 82f, 24f, listOf(-180f to 0f, 180f to 0f), 0.04f)
                b.addPlank(PlankShape.BEAM, 2, c(1), cx, cy + 145f, 500f, 82f, 0f, listOf(-195f to 0f, 195f to 0f), 0.1f)
            }
            13 -> { // Windmill
                b.addPlank(PlankShape.TRIANGLE, 0, c(0), cx, cy + 135f, 340f, 260f, 0f, listOf(-100f to 80f, 100f to 80f), -0.07f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx, cy - 75f, 560f, 82f, 45f, listOf(-215f to 0f, 215f to 0f), 0.06f)
                b.addPlank(PlankShape.BEAM, 2, c(2), cx, cy - 75f, 560f, 82f, -45f, listOf(-215f to 0f, 215f to 0f), 0.1f)
                b.addPlank(PlankShape.DIAMOND, 2, c(0), cx, cy - 75f, 165f, 165f, 0f, listOf(-46f to 0f, 46f to 0f), 0.12f)
            }
            14 -> { // Sailboat
                b.addPlank(PlankShape.BEAM, 0, c(1), cx, cy + 175f, 520f, 110f, 0f, listOf(-195f to 0f, 195f to 0f), -0.08f)
                b.addPlank(PlankShape.TRIANGLE, 1, c(0), cx - 65f, cy - 25f, 280f, 290f, 0f, listOf(-60f to 75f, 60f to 75f), 0.08f)
                b.addPlank(PlankShape.TRIANGLE, 1, c(2), cx + 115f, cy + 5f, 200f, 230f, 0f, listOf(-48f to 62f, 48f to 62f), 0.04f)
                b.addPlank(PlankShape.BEAM, 2, c(1), cx, cy - 15f, 400f, 72f, 90f, listOf(-150f to 0f, 150f to 0f), 0.1f)
            }
            15 -> { // Hourglass
                b.addPlank(PlankShape.BEAM, 0, c(0), cx, cy - 220f, 440f, 82f, 0f, listOf(-165f to 0f, 165f to 0f), -0.06f)
                b.addPlank(PlankShape.BEAM, 0, c(0), cx, cy + 220f, 440f, 82f, 0f, listOf(-165f to 0f, 165f to 0f), -0.06f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx, cy, 520f, 78f, 48f, listOf(-200f to 0f, 200f to 0f), 0.05f)
                b.addPlank(PlankShape.BEAM, 2, c(2), cx, cy, 520f, 78f, -48f, listOf(-200f to 0f, 200f to 0f), 0.09f)
                b.addPlank(PlankShape.DIAMOND, 2, c(1), cx, cy, 175f, 175f, 0f, listOf(0f to -54f, 0f to 54f), 0.12f)
            }
            16 -> { // Paper Lantern
                b.addPlank(PlankShape.RING, 0, c(1), cx, cy, 380f, 380f, 0f, listOf(0f to -138f, 0f to 138f), -0.06f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy - 115f, 410f, 78f, 0f, listOf(-155f to 0f, 155f to 0f), 0.05f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy + 115f, 410f, 78f, 0f, listOf(-155f to 0f, 155f to 0f), 0.05f)
                b.addPlank(PlankShape.BEAM, 2, c(2), cx, cy, 460f, 78f, 0f, listOf(-178f to 0f, 178f to 0f), 0.1f)
            }
            17 -> { // Roman Arch
                b.addPlank(PlankShape.BEAM, 0, c(2), cx - 210f, cy + 65f, 380f, 88f, 90f, listOf(-145f to 0f, 145f to 0f), -0.08f)
                b.addPlank(PlankShape.BEAM, 0, c(2), cx + 210f, cy + 65f, 380f, 88f, 90f, listOf(-145f to 0f, 145f to 0f), -0.08f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy - 165f, 540f, 88f, 0f, listOf(-215f to 0f, 215f to 0f), 0.05f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx - 105f, cy - 45f, 340f, 80f, -38f, listOf(-120f to 0f, 120f to 0f), 0.07f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx + 105f, cy - 45f, 340f, 80f, 38f, listOf(-120f to 0f, 120f to 0f), 0.07f)
                b.addPlank(PlankShape.BEAM, 2, c(0), cx, cy + 165f, 500f, 82f, 0f, listOf(-195f to 0f, 195f to 0f), 0.12f)
            }
            18 -> { // Layered Crown
                b.addPlank(PlankShape.BEAM, 0, c(0), cx, cy + 145f, 560f, 94f, 0f, listOf(-220f to 0f, 220f to 0f), -0.08f)
                b.addPlank(PlankShape.TRIANGLE, 1, c(1), cx - 165f, cy - 10f, 220f, 220f, -12f, listOf(-56f to 58f, 56f to 58f), 0.06f)
                b.addPlank(PlankShape.TRIANGLE, 1, c(1), cx + 165f, cy - 10f, 220f, 220f, 12f, listOf(-56f to 58f, 56f to 58f), 0.06f)
                b.addPlank(PlankShape.TRIANGLE, 2, c(2), cx, cy - 55f, 270f, 260f, 0f, listOf(-72f to 72f, 72f to 72f), 0.1f)
                b.addPlank(PlankShape.BEAM, 2, c(0), cx, cy + 55f, 440f, 78f, 0f, listOf(-168f to 0f, 168f to 0f), 0.12f)
            }
            19 -> { // Globe Frame
                b.addPlank(PlankShape.RING, 0, c(2), cx, cy, 410f, 410f, 0f, listOf(-145f to 0f, 145f to 0f), -0.08f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy, 480f, 78f, 0f, listOf(-188f to 0f, 188f to 0f), 0.04f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx, cy, 480f, 78f, 90f, listOf(-188f to 0f, 188f to 0f), 0.06f)
                b.addPlank(PlankShape.BEAM, 2, c(0), cx, cy - 120f, 380f, 74f, 18f, listOf(-145f to 0f, 145f to 0f), 0.1f)
                b.addPlank(PlankShape.BEAM, 2, c(1), cx, cy + 120f, 380f, 74f, -18f, listOf(-145f to 0f, 145f to 0f), 0.12f)
            }
            else -> { // Level 20: BOSS Workshop Crest
                b.addPlank(PlankShape.STAR, 0, c(0), cx, cy, 430f, 430f, 0f, listOf(-130f to 20f, 130f to 20f), -0.09f)
                b.addPlank(PlankShape.BEAM, 1, c(1), cx, cy - 150f, 520f, 80f, 0f, listOf(-205f to 0f, 205f to 0f), 0.04f)
                b.addPlank(PlankShape.BEAM, 1, c(2), cx, cy + 150f, 520f, 80f, 0f, listOf(-205f to 0f, 205f to 0f), 0.04f)
                b.addPlank(PlankShape.BEAM, 1, c(0), cx, cy, 500f, 78f, 42f, listOf(-192f to 0f, 192f to 0f), 0.07f)
                b.addPlank(PlankShape.BEAM, 2, c(1), cx, cy, 500f, 78f, -42f, listOf(-192f to 0f, 192f to 0f), 0.09f)
                b.addPlank(PlankShape.DIAMOND, 2, c(2), cx, cy, 185f, 185f, 0f, listOf(0f to -58f, 0f to 58f), 0.13f)
            }
        }
    }

    /**
     * Generates varied, symmetric, visually distinct silhouette layouts for Levels 21–100,
     * Daily Puzzles, and Endless Mode. Introduces locked screws cleanly starting Level 26+
     * where the key screw is always on a higher layer so solvability stays rock-solid.
     */
    private fun buildProceduralSilhouette(
        b: Builder,
        templateIdx: Int,
        levelNum: Int,
        cx: Float,
        cy: Float,
        palette: List<ScrewColor>,
        rng: Random
    ) {
        val plankCount = (4 + (levelNum / 14)).coerceIn(4, 8)
        val useLocks = levelNum >= 26
        val angleJitter = (rng.nextFloat() - 0.5f) * 14f

        fun col(i: Int) = palette[(i + levelNum) % palette.size]

        // Base structural layer (Layer 0)
        val baseIds = when (templateIdx % 6) {
            0 -> {
                val a = b.addPlank(PlankShape.RING, 0, col(0), cx, cy, 380f, 380f, 0f, listOf(-135f to 0f, 135f to 0f), -0.09f)
                val c = b.addPlank(PlankShape.BEAM, 0, col(1), cx, cy + 195f, 520f, 84f, 0f, listOf(-205f to 0f, 205f to 0f), -0.05f)
                a + c
            }
            1 -> {
                val a = b.addPlank(PlankShape.STAR, 0, col(0), cx, cy, 400f, 400f, angleJitter, listOf(-120f to 0f, 120f to 0f), -0.09f)
                val c = b.addPlank(PlankShape.BEAM, 0, col(2), cx, cy, 560f, 82f, 90f, listOf(-215f to 0f, 215f to 0f), -0.04f)
                a + c
            }
            2 -> {
                val a = b.addPlank(PlankShape.HEART, 0, col(1), cx, cy, 410f, 380f, 0f, listOf(-105f to -65f, 105f to -65f), -0.08f)
                val c = b.addPlank(PlankShape.BEAM, 0, col(0), cx, cy + 185f, 500f, 82f, 0f, listOf(-195f to 0f, 195f to 0f), -0.05f)
                a + c
            }
            3 -> {
                val a = b.addPlank(PlankShape.DIAMOND, 0, col(2), cx, cy, 370f, 370f, 0f, listOf(0f to -125f, 0f to 125f), -0.09f)
                val c = b.addPlank(PlankShape.BEAM, 0, col(0), cx - 195f, cy, 420f, 80f, 90f, listOf(-155f to 0f, 155f to 0f), -0.05f)
                a + c
            }
            4 -> {
                val a = b.addPlank(PlankShape.PETAL, 0, col(1), cx - 145f, cy - 85f, 280f, 130f, -24f, listOf(-92f to 0f, 92f to 0f), -0.06f)
                val c = b.addPlank(PlankShape.PETAL, 0, col(1), cx + 145f, cy - 85f, 280f, 130f, 24f, listOf(-92f to 0f, 92f to 0f), -0.06f)
                a + c
            }
            else -> {
                val a = b.addPlank(PlankShape.TRIANGLE, 0, col(0), cx, cy - 45f, 390f, 310f, 0f, listOf(-108f to 82f, 108f to 82f), -0.09f)
                val c = b.addPlank(PlankShape.BEAM, 0, col(2), cx, cy + 175f, 520f, 84f, 0f, listOf(-205f to 0f, 205f to 0f), -0.05f)
                a + c
            }
        }

        // Mid interlocking layer (Layer 1)
        val midCount = (plankCount - 3).coerceIn(1, 3)
        var lastTopKeyId: Int? = null
        val midAngles = when (templateIdx % 3) {
            0 -> listOf(-32f, 32f, 0f)
            1 -> listOf(0f, 90f, 45f)
            else -> listOf(22f, -22f, 75f)
        }
        val midOffsetsY = listOf(-115f, 110f, 0f)
        for (i in 0 until midCount) {
            val w = 410f + rng.nextFloat() * 140f
            val angle = midAngles[i % midAngles.size] + angleJitter * 0.4f
            val yOff = midOffsetsY[i % midOffsetsY.size]
            val shape = if (i == 2 && levelNum % 3 == 0) PlankShape.DIAMOND else PlankShape.BEAM
            val offsets = if (shape == PlankShape.DIAMOND) listOf(-56f to 0f, 56f to 0f)
            else listOf(-(w * 0.37f) to 0f, (w * 0.37f) to 0f)
            val ids = b.addPlank(
                shape = shape,
                layer = 1,
                color = col(i + 2),
                x = cx + (if (i % 2 == 0) -18f else 18f),
                y = cy + yOff,
                width = if (shape == PlankShape.DIAMOND) 190f else w,
                height = if (shape == PlankShape.DIAMOND) 190f else 82f,
                angle = angle,
                holeOffsets = offsets,
                toneShift = 0.04f + i * 0.02f
            )
            if (i == 0 && ids.isNotEmpty()) lastTopKeyId = ids.first()
        }

        // Crown top layer (Layer 2) — always cleanly accessible at the start!
        val crownCount = if (plankCount >= 6) 2 else 1
        for (i in 0 until crownCount) {
            val w = if (crownCount == 1) 460f else 380f
            val yOff = if (crownCount == 1) -12f else if (i == 0) -148f else 138f
            val angle = when {
                crownCount == 1 -> if (templateIdx % 2 == 0) 0f else -28f
                i == 0 -> -14f + angleJitter * 0.3f
                else -> 14f - angleJitter * 0.3f
            }
            val ids = b.addPlank(
                shape = PlankShape.BEAM,
                layer = 2,
                color = col(i + 4),
                x = cx,
                y = cy + yOff,
                width = w,
                height = 76f,
                angle = angle,
                holeOffsets = listOf(-(w * 0.37f) to 0f, (w * 0.37f) to 0f),
                toneShift = 0.11f
            )
            if (i == 0 && ids.isNotEmpty()) lastTopKeyId = ids.first()
        }

        // Optional clean padlock dependency on one base screw (unlocked by removing the crown key screw!)
        if (useLocks && lastTopKeyId != null && baseIds.isNotEmpty()) {
            val targetId = baseIds.first()
            val idx = b.screws.indexOfFirst { it.id == targetId }
            if (idx >= 0) {
                b.screws[idx] = b.screws[idx].copy(lockedByScrewId = lastTopKeyId)
            }
        }
    }
}
