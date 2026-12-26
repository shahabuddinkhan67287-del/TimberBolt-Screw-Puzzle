package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.game.engine.PhysicsEngine
import com.example.game.model.BOARD_HEIGHT
import com.example.game.model.BoardScrew
import com.example.game.model.FlyingScrewAnim
import com.example.game.model.LocalHole
import com.example.game.model.PlankShape
import com.example.game.model.ScrewColor
import com.example.game.model.WoodPlank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PhysicsAndPolishTest {

    @Test
    fun releasedPlankHasBoundedVelocitySingleLandingBounceAndClears() {
        val plank = WoodPlank(
            id = 1,
            shape = PlankShape.BEAM,
            layer = 1,
            colorGroup = ScrewColor.GOLD,
            width = 240f,
            height = 68f,
            x = 500f,
            y = 400f,
            angle = 0f,
            holes = listOf(LocalHole(-80f, 0f, screwId = 1), LocalHole(80f, 0f, screwId = 2))
        )
        val removedScrews = listOf(
            BoardScrew(id = 1, x = 420f, y = 400f, color = ScrewColor.GOLD, isRemoved = true),
            BoardScrew(id = 2, x = 580f, y = 400f, color = ScrewColor.GOLD, isRemoved = true)
        )

        val (updated, newlyReleased) = PhysicsEngine.updatePlankConstraints(listOf(plank), removedScrews)
        assertEquals(1, newlyReleased.size)
        val released = newlyReleased.first()
        assertTrue("Release vy should be gentle", released.vy >= -40f && released.vy <= 0f)
        assertTrue("Release vx should be bounded", abs(released.vx) <= 95f)
        assertTrue("Release spin should be bounded", abs(released.angularVelocity) <= 75f)

        var planks = updated
        var bounceCount = 0
        var frames = 0
        while (planks.any { !it.isCleared } && frames < 400) {
            val res = PhysicsEngine.step(
                dtRaw = 1f / 60f,
                slowMoFactor = 1f,
                planks = planks,
                screws = removedScrews,
                flyingScrews = emptyList(),
                particles = emptyList(),
                floatingTexts = emptyList()
            )
            if (res.bouncedThisFrame) bounceCount++
            planks = res.planks
            frames++
            for (p in planks) {
                assertFalse("No NaN positions", p.x.isNaN() || p.y.isNaN() || p.angle.isNaN())
            }
        }

        assertEquals("Plank should perform a single gentle landing bounce", 1, bounceCount)
        assertTrue("Plank should clear smoothly", planks.all { it.isCleared })
        assertTrue("Plank y should remain valid", planks.first().y >= BOARD_HEIGHT - 200f)
    }

    @Test
    fun singleScrewPendulumSwingsSmoothlyAndSettlesWithoutJitter() {
        val plank = WoodPlank(
            id = 2,
            shape = PlankShape.BEAM,
            layer = 1,
            colorGroup = ScrewColor.COPPER,
            width = 260f,
            height = 68f,
            x = 500f,
            y = 400f,
            angle = 0f,
            holes = listOf(LocalHole(-90f, 0f, screwId = 10), LocalHole(90f, 0f, screwId = 11))
        )
        val screws = listOf(
            BoardScrew(id = 10, x = 410f, y = 400f, color = ScrewColor.COPPER, isRemoved = false),
            BoardScrew(id = 11, x = 590f, y = 400f, color = ScrewColor.COPPER, isRemoved = true)
        )

        var planks = PhysicsEngine.updatePlankConstraints(listOf(plank), screws).first
        var maxAv = 0f
        repeat(600) {
            val res = PhysicsEngine.step(
                dtRaw = 1f / 60f,
                slowMoFactor = 1f,
                planks = planks,
                screws = screws,
                flyingScrews = emptyList(),
                particles = emptyList(),
                floatingTexts = emptyList()
            )
            planks = res.planks
            val av = abs(planks.first().angularVelocity)
            if (av > maxAv) maxAv = av
            assertFalse("No NaN angle", planks.first().angle.isNaN())
        }

        assertTrue("Pendulum angular velocity should stay controlled", maxAv <= 95.1f)
        assertTrue("Pendulum should settle to rest", abs(planks.first().angularVelocity) < 0.75f)
    }

    @Test
    fun screwLiftAndSpinEaseSmoothlyBothUpAndDown() {
        var screws = listOf(
            BoardScrew(id = 1, x = 400f, y = 400f, color = ScrewColor.TEAL, spinAngle = 0f, targetSpinAngle = -160f, liftProgress = 0.08f)
        )

        // Ease up while held
        var prevLift = screws.first().liftProgress
        repeat(20) {
            val res = PhysicsEngine.step(
                dtRaw = 1f / 60f,
                slowMoFactor = 1f,
                planks = emptyList(),
                screws = screws,
                flyingScrews = emptyList(),
                particles = emptyList(),
                floatingTexts = emptyList(),
                heldScrewId = 1
            )
            screws = res.screws
            assertTrue("Lift must be monotonic up", screws.first().liftProgress >= prevLift)
            prevLift = screws.first().liftProgress
        }
        assertEquals(1f, screws.first().liftProgress, 0.01f)
        assertTrue("Screw should rotate toward targetSpinAngle", screws.first().spinAngle < -120f)

        // Ease back down when deselected
        screws = listOf(screws.first().copy(targetSpinAngle = -40f))
        prevLift = screws.first().liftProgress
        repeat(25) {
            val res = PhysicsEngine.step(
                dtRaw = 1f / 60f,
                slowMoFactor = 1f,
                planks = emptyList(),
                screws = screws,
                flyingScrews = emptyList(),
                particles = emptyList(),
                floatingTexts = emptyList(),
                heldScrewId = null
            )
            screws = res.screws
            assertTrue("Lift must be monotonic down", screws.first().liftProgress <= prevLift)
            prevLift = screws.first().liftProgress
        }
        assertEquals(0f, screws.first().liftProgress, 0.01f)
    }

    @Test
    fun controlledScrewGlideProgressesMonotonicallyAndCompletes() {
        var flying = listOf(
            FlyingScrewAnim(
                screwId = 7,
                color = ScrewColor.COBALT,
                startX = 200f,
                startY = 300f,
                endX = 680f,
                endY = 520f,
                progress = 0f,
                toHoleId = 3,
                startSpin = -160f,
                endSpin = 80f
            )
        )
        var lastProgress = -1f
        var completed = 0
        var ticks = 0
        while (flying.isNotEmpty() && ticks < 120) {
            val res = PhysicsEngine.step(
                dtRaw = 1f / 60f,
                slowMoFactor = 1f,
                planks = emptyList(),
                screws = emptyList(),
                flyingScrews = flying,
                particles = emptyList(),
                floatingTexts = emptyList()
            )
            if (res.flyingScrews.isNotEmpty()) {
                val p = res.flyingScrews.first().progress
                assertTrue("Glide must advance monotonically", p > lastProgress)
                lastProgress = p
            }
            completed += res.completedFlyingAnims.size
            flying = res.flyingScrews
            ticks++
        }
        assertEquals(1, completed)
        assertTrue("Glide should not teleport in 1 frame", ticks >= 18)
    }

    @Test
    fun microBurstRespectsCapsAndCreatesDustAndSparks() {
        val particles = PhysicsEngine.spawnScrewMicroBurst(
            x = 500f,
            y = 500f,
            woodDustColor = Color(0xFFD9A368),
            sparkColor = Color(0xFFFFE599),
            intensity = 1f,
            dustCount = 5,
            sparkCount = 3
        )
        assertEquals(8, particles.size)
        assertEquals(5, particles.count { !it.isSpark })
        assertEquals(3, particles.count { it.isSpark })

        val capped = PhysicsEngine.capParticles(List(20) { particles.first() }, particles, maxParticles = 24)
        assertEquals(24, capped.size)
    }
}
