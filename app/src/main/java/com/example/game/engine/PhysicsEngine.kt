package com.example.game.engine

import androidx.compose.ui.graphics.Color
import com.example.game.model.BOARD_HEIGHT
import com.example.game.model.BOARD_WIDTH
import com.example.game.model.BoardScrew
import com.example.game.model.EmptyHole
import com.example.game.model.FloatingText
import com.example.game.model.FlyingScrewAnim
import com.example.game.model.Particle
import com.example.game.model.PlankShape
import com.example.game.model.WoodPlank
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

object PhysicsEngine {

    private const val GRAVITY = 1280f
    private const val PENDULUM_GRAVITY = 12.2f
    private const val AIR_DRAG = 0.990f
    private const val ANGULAR_DAMPING = 0.92f
    private const val MAX_SPEED = 940f
    private const val MAX_ANGULAR_SPEED = 95f
    private const val LANDING_LEDGE_Y = BOARD_HEIGHT - 135f

    /**
     * Converts a local point on a plank to board world coordinates.
     */
    fun localToWorld(plank: WoodPlank, lx: Float, ly: Float): Pair<Float, Float> {
        val rad = Math.toRadians(plank.angle.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        return (plank.x + lx * c - ly * s) to (plank.y + lx * s + ly * c)
    }

    /**
     * Converts a world coordinate into a plank's local space.
     */
    fun worldToLocal(plank: WoodPlank, wx: Float, wy: Float): Pair<Float, Float> {
        val dx = wx - plank.x
        val dy = wy - plank.y
        val rad = Math.toRadians(-plank.angle.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        return (dx * c - dy * s) to (dx * s + dy * c)
    }

    /**
     * Tests whether a world point (px, py) lies inside the given plank's solid wood body
     * (used for occlusion/blocking checks so higher-layer planks realistically cover lower screws).
     */
    fun pointInsidePlank(plank: WoodPlank, px: Float, py: Float, padding: Float = 0f): Boolean {
        if (plank.isCleared || plank.alpha < 0.35f) return false
        val (lx, ly) = worldToLocal(plank, px, py)
        val hw = plank.width / 2f + padding
        val hh = plank.height / 2f + padding
        return when (plank.shape) {
            PlankShape.BEAM, PlankShape.PETAL -> {
                val r = minOf(hh, 24f)
                abs(lx) <= hw && abs(ly) <= hh &&
                    !(abs(lx) > hw - r && abs(ly) > hh - r &&
                        hypot(abs(lx) - (hw - r), abs(ly) - (hh - r)) > r)
            }
            PlankShape.DIAMOND -> {
                (abs(lx) / hw.coerceAtLeast(1f) + abs(ly) / hh.coerceAtLeast(1f)) <= 1.05f
            }
            PlankShape.TRIANGLE -> {
                if (ly > hh || ly < -hh) return false
                val t = (ly + hh) / (2f * hh).coerceAtLeast(1f)
                abs(lx) <= hw * (0.18f + 0.85f * t)
            }
            PlankShape.RING -> {
                val dist = hypot(lx / hw.coerceAtLeast(1f), ly / hh.coerceAtLeast(1f))
                dist in 0.42f..1.02f
            }
            PlankShape.HEART, PlankShape.STAR -> {
                hypot(lx / hw.coerceAtLeast(1f), ly / hh.coerceAtLeast(1f)) <= 0.92f
            }
        }
    }

    /**
     * Updates which screws and empty holes are physically occluded by higher-layer planks
     * or locked by another active screw.
     */
    fun recomputeOcclusion(
        planks: List<WoodPlank>,
        screws: List<BoardScrew>,
        emptyHoles: List<EmptyHole>
    ): Pair<List<BoardScrew>, List<EmptyHole>> {
        val activeScrewIds = screws.filter { !it.isRemoved && !it.isInTray && it.isParkedInHoleId == null }.map { it.id }.toSet()
        val activePlanks = planks.filter { !it.isCleared && !it.isReleased }

        val updatedScrews = screws.map { screw ->
            if (screw.isRemoved || screw.isInTray) {
                screw.copy(isBlocked = false)
            } else {
                // Find highest layer among planks that actually own this screw
                val ownerMaxLayer = activePlanks
                    .filter { p -> p.holes.any { it.screwId == screw.id } }
                    .maxOfOrNull { it.layer } ?: -1

                // Any non-owner plank strictly above ownerMaxLayer covering this screw blocks it
                val coveredByUpper = activePlanks.any { p ->
                    p.layer > ownerMaxLayer &&
                        p.holes.none { it.screwId == screw.id } &&
                        pointInsidePlank(p, screw.x, screw.y, padding = -4f)
                }
                val lockedByKey = screw.lockedByScrewId != null &&
                    screw.lockedByScrewId in activeScrewIds
                screw.copy(isBlocked = coveredByUpper || lockedByKey)
            }
        }

        val updatedHoles = emptyHoles.map { hole ->
            val covered = activePlanks.any { p ->
                pointInsidePlank(p, hole.x, hole.y, padding = -6f)
            }
            hole.copy(isCovered = covered)
        }
        return updatedScrews to updatedHoles
    }

    /**
     * Re-evaluates plank attachment counts after screw removal or parking:
     * - 2+ active screws -> rigidly pinned
     * - 1 active screw -> hangs & swings realistically as a damped pendulum around that screw
     * - 0 active screws -> detaches and falls cleanly under controlled gravity!
     */
    fun updatePlankConstraints(
        planks: List<WoodPlank>,
        screws: List<BoardScrew>
    ): Pair<List<WoodPlank>, List<WoodPlank>> {
        val screwById = screws.associateBy { it.id }
        val newlyReleased = mutableListOf<WoodPlank>()

        val updated = planks.map { plank ->
            if (plank.isCleared || plank.isReleased) return@map plank

            val attached = plank.holes.mapNotNull { hole ->
                val sid = hole.screwId ?: return@mapNotNull null
                val screw = screwById[sid] ?: return@mapNotNull null
                if (!screw.isRemoved && !screw.isInTray && screw.isParkedInHoleId == null) {
                    hole to screw
                } else null
            }

            when {
                attached.size >= 2 -> {
                    plank.copy(
                        pivotScrewId = null,
                        angularVelocity = 0f,
                        vx = 0f,
                        vy = 0f
                    )
                }
                attached.size == 1 -> {
                    val (hole, screw) = attached[0]
                    // If it just transitioned to 1-screw pivot, give it a gentle weighted swing nudge
                    val nudge = if (plank.pivotScrewId != screw.id) {
                        val sign = if (hole.lx <= 0f) 1f else -1f
                        sign * 34f
                    } else plank.angularVelocity
                    plank.copy(
                        pivotScrewId = screw.id,
                        pivotLocalX = hole.lx,
                        pivotLocalY = hole.ly,
                        pivotWorldX = screw.x,
                        pivotWorldY = screw.y,
                        angularVelocity = nudge.coerceIn(-MAX_ANGULAR_SPEED, MAX_ANGULAR_SPEED)
                    )
                }
                else -> {
                    val driftSign = if (plank.id % 2 == 0) 1f else -1f
                    val released = plank.copy(
                        isReleased = true,
                        pivotScrewId = null,
                        vx = (plank.vx * 0.45f + driftSign * (14f + Random.nextFloat() * 32f)).coerceIn(-90f, 90f),
                        vy = -26f, // soft, grounded wooden release instead of bouncy pop
                        angularVelocity = (if (abs(plank.angularVelocity) > 2f) plank.angularVelocity * 0.65f else driftSign * 26f)
                            .coerceIn(-72f, 72f),
                        settleTime = 0f
                    )
                    newlyReleased += released
                    released
                }
            }
        }
        return updated to newlyReleased
    }

    data class PhysicsStepResult(
        val planks: List<WoodPlank>,
        val screws: List<BoardScrew>,
        val flyingScrews: List<FlyingScrewAnim>,
        val particles: List<Particle>,
        val floatingTexts: List<FloatingText>,
        val clearedPlanks: List<WoodPlank>,
        val completedFlyingAnims: List<FlyingScrewAnim>,
        val bouncedThisFrame: Boolean,
        val anyChanged: Boolean
    )

    fun hasActiveMotion(
        planks: List<WoodPlank>,
        screws: List<BoardScrew>,
        flyingScrews: List<FlyingScrewAnim>,
        particles: List<Particle>,
        floatingTexts: List<FloatingText>,
        heldScrewId: Int? = null
    ): Boolean {
        if (flyingScrews.isNotEmpty() || particles.isNotEmpty() || floatingTexts.isNotEmpty()) return true
        for (i in planks.indices) {
            val p = planks[i]
            if (!p.isCleared && (p.isReleased || p.bounceFlash > 0f || (p.pivotScrewId != null && abs(p.angularVelocity) >= 0.25f))) {
                return true
            }
        }
        for (i in screws.indices) {
            val s = screws[i]
            val targetLift = if (s.id == heldScrewId && !s.isRemoved) 1f else 0f
            if (s.shakeTimer > 0f ||
                abs(s.liftProgress - targetLift) > 0.005f ||
                abs(s.targetSpinAngle - s.spinAngle) > 0.4f
            ) {
                return true
            }
        }
        return false
    }

    fun step(
        dtRaw: Float,
        slowMoFactor: Float,
        planks: List<WoodPlank>,
        screws: List<BoardScrew>,
        flyingScrews: List<FlyingScrewAnim>,
        particles: List<Particle>,
        floatingTexts: List<FloatingText>,
        heldScrewId: Int? = null
    ): PhysicsStepResult {
        // Fast idle exit — zero allocations when board is completely stationary!
        if (!hasActiveMotion(planks, screws, flyingScrews, particles, floatingTexts, heldScrewId)) {
            return PhysicsStepResult(
                planks = planks,
                screws = screws,
                flyingScrews = flyingScrews,
                particles = particles,
                floatingTexts = floatingTexts,
                clearedPlanks = emptyList(),
                completedFlyingAnims = emptyList(),
                bouncedThisFrame = false,
                anyChanged = false
            )
        }

        val dt = (dtRaw * slowMoFactor).coerceIn(0f, 0.035f)
        var clearedPlanks: MutableList<WoodPlank>? = null
        var bounced = false
        var planksChanged = false

        // Copy-on-write list so stationary planks keep their exact instances with zero churn
        var nextPlanks: ArrayList<WoodPlank>? = null
        for (i in planks.indices) {
            val p = planks[i]
            if (p.isCleared) continue

            val needsFlash = p.bounceFlash > 0f
            val isMoving = p.isReleased || (p.pivotScrewId != null && abs(p.angularVelocity) >= 0.25f)
            if (!isMoving && !needsFlash) continue

            val bounceFlash = if (needsFlash) (p.bounceFlash - dt * 3f).coerceAtLeast(0f) else 0f
            val updated = when {
                p.isReleased -> {
                    var vx = p.vx * AIR_DRAG
                    var vy = (p.vy + GRAVITY * dt).coerceAtMost(MAX_SPEED)
                    var x = p.x + vx * dt
                    var y = p.y + vy * dt
                    val angle = p.angle + p.angularVelocity * dt
                    var av = p.angularVelocity * 0.985f
                    var settleTime = p.settleTime

                    var nextFlash = bounceFlash
                    val sideMargin = 68f
                    if (x < sideMargin) {
                        x = sideMargin
                        vx = abs(vx) * 0.34f
                        av *= 0.72f
                        if (abs(vx) > 48f) {
                            bounced = true
                            nextFlash = 0.45f
                        }
                    } else if (x > BOARD_WIDTH - sideMargin) {
                        x = BOARD_WIDTH - sideMargin
                        vx = -abs(vx) * 0.34f
                        av *= 0.72f
                        if (abs(vx) > 48f) {
                            bounced = true
                            nextFlash = 0.45f
                        }
                    }

                    // Gentle single landing bounce along the lower workshop rail before fading cleanly
                    if (settleTime <= 0f && y >= LANDING_LEDGE_Y && vy > 120f) {
                        y = LANDING_LEDGE_Y
                        vy = -(vy * 0.24f).coerceIn(75f, 185f)
                        vx *= 0.68f
                        av *= 0.58f
                        settleTime = 0.001f
                        nextFlash = 0.52f
                        bounced = true
                    } else if (settleTime > 0f) {
                        settleTime += dt
                    }

                    val alpha = if (settleTime > 0.16f) {
                        (1f - (settleTime - 0.16f) / 0.42f).coerceIn(0f, 1f)
                    } else if (y > BOARD_HEIGHT - 120f) {
                        (1f - (y - (BOARD_HEIGHT - 120f)) / 220f).coerceIn(0f, 1f)
                    } else 1f

                    val isCleared = y > BOARD_HEIGHT + 160f || alpha <= 0.02f
                    val u = p.copy(
                        x = x, y = y, vx = vx, vy = vy,
                        angle = angle, angularVelocity = av,
                        alpha = alpha, isCleared = isCleared,
                        settleTime = settleTime,
                        bounceFlash = nextFlash
                    )
                    if (isCleared) {
                        if (clearedPlanks == null) clearedPlanks = ArrayList(2)
                        clearedPlanks.add(u)
                    }
                    u
                }

                p.pivotScrewId != null -> {
                    val rad = Math.toRadians(p.angle.toDouble())
                    val comLx = -p.pivotLocalX
                    val comLy = -p.pivotLocalY
                    val comLen = hypot(comLx, comLy)
                    if (comLen > 8f) {
                        val c = cos(rad).toFloat()
                        val s = sin(rad).toFloat()
                        val comWx = comLx * c - comLy * s
                        val torque = (comWx / comLen) * PENDULUM_GRAVITY
                        var av = (p.angularVelocity + torque * dt * 13.5f) * ANGULAR_DAMPING
                        av = av.coerceIn(-MAX_ANGULAR_SPEED, MAX_ANGULAR_SPEED)
                        val angle = p.angle + av * dt

                        val newRad = Math.toRadians(angle.toDouble())
                        val nc = cos(newRad).toFloat()
                        val ns = sin(newRad).toFloat()
                        val pivotOffsetX = p.pivotLocalX * nc - p.pivotLocalY * ns
                        val pivotOffsetY = p.pivotLocalX * ns + p.pivotLocalY * nc

                        val nx = p.pivotWorldX - pivotOffsetX
                        val ny = p.pivotWorldY - pivotOffsetY

                        if (abs(av) < 0.7f && abs(comWx / comLen) < 0.035f) {
                            av = 0f
                        }
                        p.copy(
                            x = nx,
                            y = ny,
                            angle = angle,
                            angularVelocity = av,
                            bounceFlash = bounceFlash
                        )
                    } else {
                        p.copy(bounceFlash = bounceFlash)
                    }
                }

                else -> p.copy(bounceFlash = bounceFlash)
            }

            if (nextPlanks == null) nextPlanks = ArrayList(planks)
            nextPlanks[i] = updated
            planksChanged = true
        }

        // Copy-on-write screw shake, liftProgress & smooth spin interpolation
        var nextScrews: ArrayList<BoardScrew>? = null
        var screwsChanged = false
        val liftStep = (dtRaw * 6.8f).coerceAtMost(0.45f)
        val spinLerp = (dtRaw * 11.5f).coerceAtMost(0.55f)
        for (i in screws.indices) {
            val s = screws[i]
            val targetLift = if (s.id == heldScrewId && !s.isRemoved) 1f else 0f
            val liftDiff = targetLift - s.liftProgress
            val spinDiff = s.targetSpinAngle - s.spinAngle
            if (s.shakeTimer > 0f || abs(liftDiff) > 0.005f || abs(spinDiff) > 0.4f) {
                val shake = if (s.shakeTimer > 0f) (s.shakeTimer - dtRaw * 3.8f).coerceAtLeast(0f) else 0f
                val nextLift = when {
                    abs(liftDiff) <= liftStep -> targetLift
                    liftDiff > 0f -> (s.liftProgress + liftStep).coerceAtMost(1f)
                    else -> (s.liftProgress - liftStep * 1.15f).coerceAtLeast(0f)
                }
                val nextSpin = if (abs(spinDiff) <= 0.8f) s.targetSpinAngle else s.spinAngle + spinDiff * spinLerp
                if (nextScrews == null) nextScrews = ArrayList(screws)
                nextScrews[i] = s.copy(
                    shakeTimer = shake,
                    liftProgress = nextLift,
                    spinAngle = nextSpin
                )
                screwsChanged = true
            }
        }

        var completedAnims: MutableList<FlyingScrewAnim>? = null
        val nextFlying = if (flyingScrews.isEmpty()) flyingScrews else {
            val list = ArrayList<FlyingScrewAnim>(flyingScrews.size)
            val rate = dtRaw * 2.4f * (if (slowMoFactor < 0.9f) 0.55f else 1f)
            for (i in flyingScrews.indices) {
                val anim = flyingScrews[i]
                val p = anim.progress + rate
                if (p >= 1f) {
                    if (completedAnims == null) completedAnims = ArrayList(2)
                    completedAnims.add(anim.copy(progress = 1f))
                } else {
                    list.add(anim.copy(progress = p))
                }
            }
            list
        }

        val nextParticles = if (particles.isEmpty()) particles else {
            val list = ArrayList<Particle>(particles.size)
            for (i in particles.indices) {
                val pt = particles[i]
                val life = pt.life - dtRaw
                if (life > 0f) {
                    list.add(
                        pt.copy(
                            x = pt.x + pt.vx * dtRaw,
                            y = pt.y + pt.vy * dtRaw,
                            vy = pt.vy + (if (pt.isSpark) 420f else 900f) * dtRaw,
                            vx = pt.vx * 0.97f,
                            rotation = pt.rotation + pt.vRot * dtRaw,
                            life = life
                        )
                    )
                }
            }
            list
        }

        val nextTexts = if (floatingTexts.isEmpty()) floatingTexts else {
            val list = ArrayList<FloatingText>(floatingTexts.size)
            for (i in floatingTexts.indices) {
                val ft = floatingTexts[i]
                val life = ft.life - dtRaw
                if (life > 0f) {
                    list.add(ft.copy(y = ft.y - 68f * dtRaw, life = life))
                }
            }
            list
        }

        return PhysicsStepResult(
            planks = nextPlanks ?: planks,
            screws = nextScrews ?: screws,
            flyingScrews = nextFlying,
            particles = nextParticles,
            floatingTexts = nextTexts,
            clearedPlanks = clearedPlanks ?: emptyList(),
            completedFlyingAnims = completedAnims ?: emptyList(),
            bouncedThisFrame = bounced,
            anyChanged = planksChanged || screwsChanged || flyingScrews.isNotEmpty() || particles.isNotEmpty() || floatingTexts.isNotEmpty()
        )
    }

    // Object pool reuse array for victory colors (no per-call list allocation)
    private val CONFETTI_COLORS = arrayOf(
        Color(0xFFFFD875),
        Color(0xFFE8B44C),
        Color(0xFFD96F43),
        Color(0xFF56C596),
        Color(0xFF70B2FF),
        Color(0xFFFF8BA7)
    )

    fun capParticles(existing: List<Particle>, incoming: List<Particle>, maxParticles: Int): List<Particle> {
        if (incoming.isEmpty()) return existing
        val total = existing.size + incoming.size
        if (total <= maxParticles) return existing + incoming
        val keepExisting = (maxParticles - incoming.size).coerceAtLeast(0)
        return if (keepExisting == 0) incoming.takeLast(maxParticles)
        else existing.takeLast(keepExisting) + incoming
    }

    fun spawnScrewMicroBurst(
        x: Float,
        y: Float,
        woodDustColor: Color,
        sparkColor: Color,
        intensity: Float = 1f,
        dustCount: Int = 5,
        sparkCount: Int = 3
    ): List<Particle> {
        val dust = (dustCount * intensity).toInt().coerceIn(0, 8)
        val sparks = (sparkCount * intensity).toInt().coerceIn(0, 5)
        val total = dust + sparks
        if (total == 0) return emptyList()
        return List(total) { i ->
            val isSpark = i >= dust
            val angle = Random.nextFloat() * Math.PI.toFloat() * 2f
            val speed = if (isSpark) 95f + Random.nextFloat() * 145f else 38f + Random.nextFloat() * 88f
            Particle(
                x = x + cos(angle) * (if (isSpark) 16f else 20f),
                y = y + sin(angle) * (if (isSpark) 16f else 20f),
                vx = cos(angle) * speed,
                vy = sin(angle) * speed - (if (isSpark) 60f else 35f),
                size = if (isSpark) 5.5f + Random.nextFloat() * 4.5f else 5f + Random.nextFloat() * 5.5f,
                rotation = Random.nextFloat() * 360f,
                vRot = (Random.nextFloat() - 0.5f) * 280f,
                color = if (isSpark) sparkColor else woodDustColor,
                life = if (isSpark) 0.24f + Random.nextFloat() * 0.16f else 0.34f + Random.nextFloat() * 0.22f,
                maxLife = if (isSpark) 0.40f else 0.56f,
                isSpark = isSpark
            )
        }
    }

    fun spawnWoodBurst(
        x: Float,
        y: Float,
        woodColor: Color,
        accentColor: Color,
        intensity: Float = 1f,
        count: Int = 12
    ): List<Particle> {
        val total = (count * intensity).toInt().coerceIn(2, 20)
        return List(total) { i ->
            val angle = Random.nextFloat() * Math.PI.toFloat() * 2f
            val speed = 65f + Random.nextFloat() * 210f
            val isSpark = i % 3 == 0
            Particle(
                x = x + (Random.nextFloat() - 0.5f) * 28f,
                y = y + (Random.nextFloat() - 0.5f) * 16f,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed - 95f,
                size = if (isSpark) 5.5f + Random.nextFloat() * 5f else 7.5f + Random.nextFloat() * 8.5f,
                rotation = Random.nextFloat() * 360f,
                vRot = (Random.nextFloat() - 0.5f) * 340f,
                color = if (isSpark) accentColor else woodColor,
                life = 0.38f + Random.nextFloat() * 0.34f,
                maxLife = 0.72f,
                isSpark = isSpark
            )
        }
    }

    fun spawnVictoryConfetti(intensity: Float = 1f): List<Particle> {
        val count = (40 * intensity).toInt().coerceIn(10, 48)
        return List(count) {
            val left = it % 2 == 0
            Particle(
                x = if (left) 120f + Random.nextFloat() * 180f else BOARD_WIDTH - 120f - Random.nextFloat() * 180f,
                y = 260f + Random.nextFloat() * 240f,
                vx = (if (left) 1f else -1f) * (120f + Random.nextFloat() * 280f),
                vy = -340f - Random.nextFloat() * 340f,
                size = 10f + Random.nextFloat() * 11f,
                rotation = Random.nextFloat() * 360f,
                vRot = (Random.nextFloat() - 0.5f) * 480f,
                color = CONFETTI_COLORS[it % CONFETTI_COLORS.size],
                life = 1.1f + Random.nextFloat() * 1.0f,
                maxLife = 2.1f,
                isSpark = it % 4 == 0
            )
        }
    }
}
