package com.example

import com.example.game.engine.LevelGenerator
import com.example.game.engine.LevelSolver
import com.example.game.engine.PhysicsEngine
import com.example.game.model.EmptyHole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class LevelGeneratorTest {

    @Test
    fun all100LevelsHaveLimitedStrategicHolesAndValidReferences() {
        for (levelNum in 1..100) {
            val spec = LevelGenerator.generateLevel(levelNum)
            assertEquals("Level number mismatch", levelNum, spec.number)
            assertTrue("Level $levelNum must have planks", spec.planks.isNotEmpty())
            assertTrue("Level $levelNum must have screws", spec.screws.isNotEmpty())
            assertTrue("Level $levelNum must have at least 1 empty hole", spec.emptyHoles.isNotEmpty())
            assertTrue(
                "Level $levelNum should have limited strategic holes (<= 8), got ${spec.emptyHoles.size}",
                spec.emptyHoles.size <= 8
            )
            val screwIds = spec.screws.map { it.id }.toSet()
            for (plank in spec.planks) {
                assertTrue("Plank in level $levelNum must have holes", plank.holes.isNotEmpty())
                for (hole in plank.holes) {
                    assertTrue(
                        "Hole screw ${hole.screwId} missing in level $levelNum",
                        hole.screwId == null || hole.screwId in screwIds
                    )
                }
            }
        }
    }

    @Test
    fun all100LevelsAreProvablySolvable() {
        for (levelNum in 1..100) {
            val spec = LevelGenerator.generateLevel(levelNum)
            val res = LevelSolver.evaluateBoard(spec.planks, spec.screws, spec.emptyHoles, nodeBudget = 6000)
            assertEquals(
                "Level $levelNum (${spec.title}) with ${spec.emptyHoles.size} holes must be SOLVABLE (got ${res.status})",
                LevelSolver.SolvabilityStatus.SOLVABLE,
                res.status
            )
        }
    }

    @Test
    fun winningMoveSequenceNeverFalselyFailsOnHandcraftedLevels() {
        for (levelNum in listOf(1, 2, 5, 10, 15, 20)) {
            val spec = LevelGenerator.generateLevel(levelNum)
            var planks = spec.planks
            var screws = spec.screws
            var holes = spec.emptyHoles

            val initial = LevelSolver.evaluateBoard(planks, screws, holes, nodeBudget = 6000)
            assertTrue("Initial level $levelNum should be solvable", initial.status == LevelSolver.SolvabilityStatus.SOLVABLE)

            for (screwId in initial.winningPath) {
                val targetHole = holes.firstOrNull { !it.isCovered && it.occupiedByScrewId == null }
                    ?: break
                val sc = screws.first { it.id == screwId }
                val oldX = sc.x
                val oldY = sc.y

                holes = holes.map { if (it.id == targetHole.id) it.copy(occupiedByScrewId = screwId) else it }
                if (holes.none { hypot(it.x - oldX, it.y - oldY) < 28f }) {
                    val nextId = (holes.maxOfOrNull { it.id } ?: 0) + 1
                    holes = holes + EmptyHole(id = nextId, x = oldX, y = oldY)
                }
                screws = screws.map {
                    if (it.id == screwId) it.copy(x = targetHole.x, y = targetHole.y, isParkedInHoleId = targetHole.id) else it
                }
                val (cPlanks, _) = PhysicsEngine.updatePlankConstraints(planks, screws)
                val (occScrews, occHoles) = PhysicsEngine.recomputeOcclusion(cPlanks, screws, holes)
                planks = cPlanks
                screws = occScrews
                holes = occHoles

                if (planks.any { !it.isReleased && !it.isCleared }) {
                    val stepCheck = LevelSolver.evaluateBoard(planks, screws, holes, nodeBudget = 6000)
                    assertFalse(
                        "Valid move $screwId on level $levelNum falsely triggered deadlock: ${stepCheck.status}",
                        stepCheck.isDefinitelyUnsolvable
                    )
                }
            }
            assertTrue("Winning path should release all planks on level $levelNum", planks.all { it.isReleased || it.isCleared })
        }
    }

    @Test
    fun wrongMoveFillingLastOpenHoleTriggersDeadlockFailure() {
        // Find a tight level with 2 open holes where pulling 1 screw from 2 separate planks
        // fills every open hole without releasing any plank -> guaranteed deadlock!
        val spec = (1..100)
            .map { LevelGenerator.generateLevel(it) }
            .first { s -> s.emptyHoles.count { !it.isCovered } == 2 }

        val openHolesCount = spec.emptyHoles.count { !it.isCovered }
        assertEquals(2, openHolesCount)

        // Pick 2 distinct planks that each have an unblocked screw and >= 2 screws total
        val pickedScrewIds = mutableListOf<Int>()
        val usedPlankIds = mutableSetOf<Int>()
        val unblockedIds = spec.screws.filter { !it.isBlocked }.map { it.id }.toSet()
        for (p in spec.planks) {
            if (p.holes.size < 2 || p.id in usedPlankIds) continue
            val sid = p.holes.mapNotNull { it.screwId }.firstOrNull { it in unblockedIds } ?: continue
            pickedScrewIds += sid
            usedPlankIds += p.id
            if (pickedScrewIds.size == 2) break
        }
        assertEquals("Need 2 screws from separate planks for deadlock test", 2, pickedScrewIds.size)

        var planks = spec.planks
        var screws = spec.screws
        var holes = spec.emptyHoles

        for (sid in pickedScrewIds) {
            val sc = screws.first { it.id == sid }
            val hole = holes.first { !it.isCovered && it.occupiedByScrewId == null }
            val oldX = sc.x
            val oldY = sc.y
            holes = holes.map { if (it.id == hole.id) it.copy(occupiedByScrewId = sid) else it }
            if (holes.none { hypot(it.x - oldX, it.y - oldY) < 28f }) {
                holes = holes + EmptyHole(id = (holes.maxOfOrNull { it.id } ?: 0) + 1, x = oldX, y = oldY)
            }
            screws = screws.map {
                if (it.id == sid) it.copy(x = hole.x, y = hole.y, isParkedInHoleId = hole.id) else it
            }
            val (cPlanks, _) = PhysicsEngine.updatePlankConstraints(planks, screws)
            val (occScrews, occHoles) = PhysicsEngine.recomputeOcclusion(cPlanks, screws, holes)
            planks = cPlanks
            screws = occScrews
            holes = occHoles
        }

        val check = LevelSolver.evaluateBoard(planks, screws, holes, nodeBudget = 6000)
        assertTrue(
            "Level ${spec.number}: filling both holes without releasing a plank must detect DEADLOCK, got ${check.status}",
            check.isDefinitelyUnsolvable
        )
    }
}
