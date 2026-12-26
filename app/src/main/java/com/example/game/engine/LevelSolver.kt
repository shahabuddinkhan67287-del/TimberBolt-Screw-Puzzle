package com.example.game.engine

import com.example.game.model.BoardScrew
import com.example.game.model.EmptyHole
import com.example.game.model.LevelSpec
import com.example.game.model.WoodPlank
import kotlin.math.hypot

/**
 * Exact direct board-to-board screw relocation solver & deadlock detector.
 *
 * Rules modeled identically to live gameplay & [PhysicsEngine]:
 * - Moving an attached screw from its plank socket into any uncovered empty hole:
 *     1. Detaches the screw from all planks owning it.
 *     2. Occupies 1 uncovered empty hole (`openCount -= 1`).
 *     3. Turns its vacated socket into a reusable hole (initially covered if any remaining
 *        active plank still overlaps that coordinate).
 * - When a plank reaches 0 remaining attached screws, it drops and is removed from active planks,
 *   uncovering any screws or empty/vacated holes that were blocked strictly by it.
 * - Moving a key screw off its plank immediately unlocks any screw locked by it.
 *
 * Performance:
 * - Precomputes plank ownership, screw occlusion, and hole coverage arrays once per search.
 * - Because all uncovered empty holes are interchangeable destinations, DFS branches strictly
 *   on WHICH attached screw to move — giving sub-millisecond checks even on 16-screw boards.
 * - Returns [SolvabilityStatus.INCONCLUSIVE] rather than falsely failing if the node budget
 *   is ever hit.
 */
object LevelSolver {

    enum class SolvabilityStatus {
        SOLVABLE,
        DEADLOCK_NO_HOLES,
        DEADLOCK_UNSOLVABLE,
        INCONCLUSIVE
    }

    data class SolvabilityResult(
        val status: SolvabilityStatus,
        val winningPath: List<Int> = emptyList(),
        val nodesExplored: Int = 0
    ) {
        val isDefinitelyUnsolvable: Boolean
            get() = status == SolvabilityStatus.DEADLOCK_NO_HOLES || status == SolvabilityStatus.DEADLOCK_UNSOLVABLE
    }

    /**
     * Suggests the best next screw ID(s) to relocate on the live board.
     */
    fun findBestNextScrews(
        planks: List<WoodPlank>,
        screws: List<BoardScrew>,
        emptyHoles: List<EmptyHole> = emptyList(),
        maxCount: Int = 3
    ): List<Int> {
        val res = evaluateBoard(planks, screws, emptyHoles, nodeBudget = 3500)
        if (res.winningPath.isNotEmpty()) return res.winningPath.take(maxCount)

        // Fallback greedy pick when inconclusive: prefer unblocked attached screws
        // on the highest layer whose plank has fewest screws left.
        val activePlanks = planks.filter { !it.isCleared && !it.isReleased }
        val screwById = screws.associateBy { it.id }
        return activePlanks
            .sortedWith(
                compareByDescending<WoodPlank> { it.layer }
                    .thenBy { plank ->
                        plank.holes.count { h ->
                            val sid = h.screwId ?: return@count false
                            val s = screwById[sid] ?: return@count false
                            !s.isRemoved && !s.isInTray && s.isParkedInHoleId == null
                        }
                    }
            )
            .flatMap { it.holes.mapNotNull { h -> h.screwId } }
            .distinct()
            .filter { sid ->
                val s = screwById[sid]
                s != null && !s.isRemoved && !s.isInTray && s.isParkedInHoleId == null && !s.isBlocked
            }
            .take(maxCount)
    }

    /**
     * Legacy overload retained for compatibility with callers passing tray arguments.
     */
    fun findBestNextScrews(
        planks: List<WoodPlank>,
        screws: List<BoardScrew>,
        trayScrewIds: List<Int>,
        trayCapacity: Int,
        maxCount: Int = 3
    ): List<Int> {
        return findBestNextScrews(planks, screws, emptyList<EmptyHole>(), maxCount)
    }

    /**
     * Verifies whether a level spec has at least one valid winning sequence under exact
     * direct board-to-board hole relocation rules.
     */
    fun isSolvable(spec: LevelSpec, nodeBudget: Int = 6000): Boolean {
        val res = evaluateBoard(
            planks = spec.planks,
            screws = spec.screws,
            emptyHoles = spec.emptyHoles,
            nodeBudget = nodeBudget
        )
        return res.status == SolvabilityStatus.SOLVABLE || spec.planks.isEmpty()
    }

    /**
     * Exact solvability check for the live board state right after a player move.
     * Never falsely reports deadlock when [SolvabilityStatus.INCONCLUSIVE].
     */
    fun evaluateBoard(
        planks: List<WoodPlank>,
        screws: List<BoardScrew>,
        emptyHoles: List<EmptyHole>,
        nodeBudget: Int = 4500
    ): SolvabilityResult {
        val activePlanks = planks.filter { !it.isCleared && !it.isReleased }
        if (activePlanks.isEmpty()) {
            return SolvabilityResult(SolvabilityStatus.SOLVABLE)
        }

        // Attached screws are the only screws that still hold planks in place
        val attachedScrews = screws.filter { !it.isRemoved && !it.isInTray && it.isParkedInHoleId == null }
        if (attachedScrews.isEmpty()) {
            return SolvabilityResult(SolvabilityStatus.SOLVABLE)
        }

        // Fast exact deadlock check when empty holes list is provided
        val hasHoleList = emptyHoles.isNotEmpty()
        val initialOpenEmptyCount = if (hasHoleList) {
            emptyHoles.count { !it.isCovered && it.occupiedByScrewId == null }
        } else {
            // Legacy fallback when no empty hole list was supplied (assume 3 open holes)
            3
        }
        if (hasHoleList && initialOpenEmptyCount <= 0) {
            return SolvabilityResult(SolvabilityStatus.DEADLOCK_NO_HOLES)
        }

        val pCount = activePlanks.size
        val sCount = attachedScrews.size
        val screwIdToIdx = HashMap<Int, Int>(sCount)
        val screwById = screws.associateBy { it.id }
        attachedScrews.forEachIndexed { idx, s -> screwIdToIdx[s.id] = idx }

        // Precompute plank -> attached screw indices (bitmask if <= 63, else BooleanArray)
        val plankScrews = Array(pCount) { pIdx ->
            activePlanks[pIdx].holes.mapNotNull { h -> h.screwId?.let { screwIdToIdx[it] } }.distinct().toIntArray()
        }
        val screwOwners = Array(sCount) { ArrayList<Int>(2) }
        for (pIdx in 0 until pCount) {
            for (sIdx in plankScrews[pIdx]) {
                screwOwners[sIdx].add(pIdx)
            }
        }
        val screwOwnerArr = Array(sCount) { sIdx -> screwOwners[sIdx].toIntArray() }

        // Precompute which active planks block each screw (strictly higher layer non-owner)
        val screwBlockers = Array(sCount) { sIdx ->
            val sc = attachedScrews[sIdx]
            val ownerMaxLayer = screwOwnerArr[sIdx].maxOfOrNull { activePlanks[it].layer } ?: -1
            val list = ArrayList<Int>(2)
            for (pIdx in 0 until pCount) {
                val p = activePlanks[pIdx]
                if (p.layer > ownerMaxLayer && p.holes.none { it.screwId == sc.id } &&
                    PhysicsEngine.pointInsidePlank(p, sc.x, sc.y, padding = -4f)
                ) {
                    list.add(pIdx)
                }
            }
            list.toIntArray()
        }

        // Precompute key lock index (-1 if unlocked or key already detached/removed)
        val screwLockKeyIdx = IntArray(sCount) { sIdx ->
            val lockId = attachedScrews[sIdx].lockedByScrewId ?: return@IntArray -1
            val keyIdx = screwIdToIdx[lockId]
            if (keyIdx != null) keyIdx else {
                val keyScrew = screwById[lockId]
                if (keyScrew != null && !keyScrew.isRemoved && !keyScrew.isInTray && keyScrew.isParkedInHoleId == null) {
                    sIdx // self-locked safety shouldn't happen; ignore
                } else -1
            }
        }

        // Precompute reusable holes:
        // (a) Initial unoccupied empty holes that are currently covered by active planks
        // (b) Each attached screw's original socket (becomes reusable when vacated & uncovered)
        val coveredInitialHoleMask = ArrayList<IntArray>()
        if (hasHoleList) {
            for (h in emptyHoles) {
                if (h.occupiedByScrewId == null && h.isCovered) {
                    val covers = ArrayList<Int>(2)
                    for (pIdx in 0 until pCount) {
                        if (PhysicsEngine.pointInsidePlank(activePlanks[pIdx], h.x, h.y, padding = -6f)) {
                            covers.add(pIdx)
                        }
                    }
                    if (covers.isNotEmpty()) coveredInitialHoleMask.add(covers.toIntArray())
                }
            }
        }

        // Avoid double-counting a vacated socket if an unoccupied empty hole already exists at the same coord
        val screwSocketCovers = Array(sCount) { sIdx ->
            val sc = attachedScrews[sIdx]
            val duplicatesHole = hasHoleList && emptyHoles.any {
                it.occupiedByScrewId == null && hypot(it.x - sc.x, it.y - sc.y) < 28f
            }
            if (duplicatesHole) {
                null // already accounted for by initial/covered hole list
            } else {
                val covers = ArrayList<Int>(2)
                for (pIdx in 0 until pCount) {
                    if (PhysicsEngine.pointInsidePlank(activePlanks[pIdx], sc.x, sc.y, padding = -6f)) {
                        covers.add(pIdx)
                    }
                }
                covers.toIntArray()
            }
        }

        // Fast bitset-backed state using Long for up to 62 screws/planks (all levels have <= 24 screws)
        val useFastLong = pCount <= 62 && sCount <= 62
        if (!useFastLong) {
            return SolvabilityResult(SolvabilityStatus.INCONCLUSIVE)
        }

        val fullPlankMask = (1L shl pCount) - 1L
        val screwPlankMask = LongArray(sCount) { sIdx ->
            var m = 0L
            for (pIdx in screwOwnerArr[sIdx]) m = m or (1L shl pIdx)
            m
        }
        val screwBlockerMask = LongArray(sCount) { sIdx ->
            var m = 0L
            for (pIdx in screwBlockers[sIdx]) m = m or (1L shl pIdx)
            m
        }
        val plankScrewMask = LongArray(pCount) { pIdx ->
            var m = 0L
            for (sIdx in plankScrews[pIdx]) m = m or (1L shl sIdx)
            m
        }
        val coveredHoleMasks = LongArray(coveredInitialHoleMask.size) { i ->
            var m = 0L
            for (pIdx in coveredInitialHoleMask[i]) m = m or (1L shl pIdx)
            m
        }
        val socketCoverMasks = LongArray(sCount) { sIdx ->
            val arr = screwSocketCovers[sIdx] ?: return@LongArray -1L
            var m = 0L
            for (pIdx in arr) m = m or (1L shl pIdx)
            m
        }

        // Check how many screws each screw unlocks (for heuristic scoring)
        val unlocksCount = IntArray(sCount)
        for (sIdx in 0 until sCount) {
            val k = screwLockKeyIdx[sIdx]
            if (k >= 0) unlocksCount[k]++
        }

        val screwLayer = IntArray(sCount) { sIdx ->
            screwOwnerArr[sIdx].maxOfOrNull { activePlanks[it].layer } ?: 0
        }

        // Memoize dead/visited detached-screw masks!
        val visited = HashSet<Long>(512)
        var nodes = 0
        var hitBudget = false
        val path = IntArray(sCount)

        fun computeOpenCount(detachedMask: Long, activePlankMask: Long): Int {
            val detachedCount = java.lang.Long.bitCount(detachedMask)
            var uncoveredExtra = 0
            // Initial covered holes now uncovered
            for (hm in coveredHoleMasks) {
                if ((hm and activePlankMask) == 0L) uncoveredExtra++
            }
            // Vacated sockets of detached screws that are now uncovered
            var dm = detachedMask
            while (dm != 0L) {
                val bit = dm and -dm
                val sIdx = java.lang.Long.numberOfTrailingZeros(bit)
                val sm = socketCoverMasks[sIdx]
                if (sm >= 0L && (sm and activePlankMask) == 0L) {
                    uncoveredExtra++
                }
                dm = dm xor bit
            }
            return initialOpenEmptyCount + uncoveredExtra - detachedCount
        }

        fun dfs(detachedMask: Long, activePlankMask: Long, openCount: Int, depth: Int): Boolean {
            if (activePlankMask == 0L) return true
            if (openCount <= 0) return false
            if (++nodes > nodeBudget) {
                hitBudget = true
                return false
            }
            if (!visited.add(detachedMask)) return false

            // Gather tappable attached screws sorted heuristically
            val candidates = IntArray(sCount)
            val scores = IntArray(sCount)
            var candCount = 0

            for (sIdx in 0 until sCount) {
                val sBit = 1L shl sIdx
                if ((detachedMask and sBit) != 0L) continue
                // Skip if locked by an active key screw
                val lockIdx = screwLockKeyIdx[sIdx]
                if (lockIdx >= 0 && (detachedMask and (1L shl lockIdx)) == 0L) continue
                // Skip if physically blocked by an active plank above
                if ((screwBlockerMask[sIdx] and activePlankMask) != 0L) continue

                val nextDetached = detachedMask or sBit
                var dropsAny = false
                var minRemainingOnOwner = 99
                var pm = screwPlankMask[sIdx] and activePlankMask
                while (pm != 0L) {
                    val pb = pm and -pm
                    val pIdx = java.lang.Long.numberOfTrailingZeros(pb)
                    val rem = java.lang.Long.bitCount(plankScrewMask[pIdx] and nextDetached.inv())
                    if (rem == 0) dropsAny = true
                    if (rem < minRemainingOnOwner) minRemainingOnOwner = rem
                    pm = pm xor pb
                }

                val score = (if (dropsAny) 100 else 0) +
                    (unlocksCount[sIdx] * 40) +
                    (screwLayer[sIdx] * 14) +
                    (if (minRemainingOnOwner == 1) 20 else 0)

                candidates[candCount] = sIdx
                scores[candCount] = score
                candCount++
            }

            if (candCount == 0) return false

            // Tiny in-place selection sort on candidates (max ~16 items, zero allocations!)
            for (i in 0 until candCount - 1) {
                var best = i
                for (j in i + 1 until candCount) {
                    if (scores[j] > scores[best]) best = j
                }
                if (best != i) {
                    val tc = candidates[i]; candidates[i] = candidates[best]; candidates[best] = tc
                    val ts = scores[i]; scores[i] = scores[best]; scores[best] = ts
                }
            }

            for (i in 0 until candCount) {
                val sIdx = candidates[i]
                val nextDetached = detachedMask or (1L shl sIdx)
                var nextActivePlanks = activePlankMask
                var pm = screwPlankMask[sIdx] and activePlankMask
                while (pm != 0L) {
                    val pb = pm and -pm
                    val pIdx = java.lang.Long.numberOfTrailingZeros(pb)
                    if ((plankScrewMask[pIdx] and nextDetached.inv()) == 0L) {
                        nextActivePlanks = nextActivePlanks xor pb
                    }
                    pm = pm xor pb
                }

                val nextOpen = computeOpenCount(nextDetached, nextActivePlanks)
                path[depth] = attachedScrews[sIdx].id
                if (nextActivePlanks == 0L) return true
                if (nextOpen > 0 && dfs(nextDetached, nextActivePlanks, nextOpen, depth + 1)) {
                    return true
                }
                if (hitBudget) return false
            }
            return false
        }

        // Compute initial active planks mask (ignore planks that already have 0 attached screws)
        var initialActivePlankMask = 0L
        for (pIdx in 0 until pCount) {
            if (plankScrewMask[pIdx] != 0L) {
                initialActivePlankMask = initialActivePlankMask or (1L shl pIdx)
            }
        }
        if (initialActivePlankMask == 0L) {
            return SolvabilityResult(SolvabilityStatus.SOLVABLE)
        }

        val found = dfs(0L, initialActivePlankMask, initialOpenEmptyCount, 0)
        return when {
            found -> {
                val len = path.indexOfFirst { it == 0 }.let { if (it < 0) sCount else it }
                SolvabilityResult(SolvabilityStatus.SOLVABLE, path.take(len), nodes)
            }
            hitBudget -> SolvabilityResult(SolvabilityStatus.INCONCLUSIVE, emptyList(), nodes)
            else -> SolvabilityResult(SolvabilityStatus.DEADLOCK_UNSOLVABLE, emptyList(), nodes)
        }
    }
}
