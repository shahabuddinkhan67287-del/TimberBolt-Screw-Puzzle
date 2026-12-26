package com.example.game.engine

import com.example.game.model.HEART_REGEN_INTERVAL_MS
import com.example.game.model.MAX_HEARTS
import com.example.game.model.SaveState

/**
 * Pure, deterministic Heart System logic:
 * - Players start with 5 hearts.
 * - Failing a level consumes 1 heart (guarded in ViewModel against duplicate deductions).
 * - Hearts regenerate 1 every 15 minutes until reaching MAX_HEARTS (5).
 * - Remaining regeneration progress is preserved when partial regeneration occurs.
 * - Daily free heart reward can be claimed once per calendar date.
 */
object HeartManager {

    data class RegenResult(
        val save: SaveState,
        val heartsRestored: Int,
        val msUntilNextHeart: Long
    )

    fun applyRegeneration(save: SaveState, nowMs: Long): RegenResult {
        val current = save.hearts.coerceIn(0, MAX_HEARTS)
        if (current >= MAX_HEARTS) {
            val clean = if (save.lastHeartRegenTimestampMs != 0L || save.hearts != MAX_HEARTS) {
                save.copy(hearts = MAX_HEARTS, lastHeartRegenTimestampMs = 0L)
            } else save
            return RegenResult(clean, heartsRestored = 0, msUntilNextHeart = 0L)
        }

        // Initialize anchor if missing or in the future (clock rollback safety)
        val anchor = if (save.lastHeartRegenTimestampMs <= 0L || save.lastHeartRegenTimestampMs > nowMs) {
            val fixed = save.copy(hearts = current, lastHeartRegenTimestampMs = nowMs)
            return RegenResult(fixed, heartsRestored = 0, msUntilNextHeart = HEART_REGEN_INTERVAL_MS)
        } else {
            save.lastHeartRegenTimestampMs
        }

        val elapsed = nowMs - anchor
        val gained = (elapsed / HEART_REGEN_INTERVAL_MS).toInt()
        if (gained <= 0) {
            val remaining = (HEART_REGEN_INTERVAL_MS - elapsed).coerceIn(0L, HEART_REGEN_INTERVAL_MS)
            return RegenResult(save, heartsRestored = 0, msUntilNextHeart = remaining)
        }

        val nextHearts = (current + gained).coerceAtMost(MAX_HEARTS)
        val actualRestored = nextHearts - current
        val nextAnchor = if (nextHearts >= MAX_HEARTS) {
            0L
        } else {
            anchor + gained.toLong() * HEART_REGEN_INTERVAL_MS
        }
        val remaining = if (nextHearts >= MAX_HEARTS) {
            0L
        } else {
            (HEART_REGEN_INTERVAL_MS - (nowMs - nextAnchor)).coerceIn(0L, HEART_REGEN_INTERVAL_MS)
        }

        return RegenResult(
            save = save.copy(hearts = nextHearts, lastHeartRegenTimestampMs = nextAnchor),
            heartsRestored = actualRestored,
            msUntilNextHeart = remaining
        )
    }

    fun consumeHeart(save: SaveState, nowMs: Long): SaveState {
        val synced = applyRegeneration(save, nowMs).save
        val nextHearts = (synced.hearts - 1).coerceAtLeast(0)
        val nextAnchor = when {
            nextHearts >= MAX_HEARTS -> 0L
            synced.lastHeartRegenTimestampMs > 0L -> synced.lastHeartRegenTimestampMs
            else -> nowMs
        }
        return synced.copy(hearts = nextHearts, lastHeartRegenTimestampMs = nextAnchor)
    }

    fun addHearts(save: SaveState, amount: Int, nowMs: Long): SaveState {
        if (amount <= 0) return save
        val synced = applyRegeneration(save, nowMs).save
        val nextHearts = (synced.hearts + amount).coerceIn(0, MAX_HEARTS)
        val nextAnchor = if (nextHearts >= MAX_HEARTS) 0L else synced.lastHeartRegenTimestampMs
        return synced.copy(hearts = nextHearts, lastHeartRegenTimestampMs = nextAnchor)
    }

    fun canClaimDailyFreeHeart(save: SaveState, todayKey: String): Boolean {
        return save.lastDailyFreeHeartDate != todayKey && save.hearts < MAX_HEARTS
    }

    fun claimDailyFreeHeart(save: SaveState, todayKey: String, nowMs: Long): SaveState? {
        if (!canClaimDailyFreeHeart(save, todayKey)) return null
        return addHearts(save, 1, nowMs).copy(lastDailyFreeHeartDate = todayKey)
    }

    fun formatCountdown(ms: Long): String {
        val totalSeconds = ((ms + 999L) / 1000L).coerceAtLeast(0L)
        val mins = totalSeconds / 60L
        val secs = totalSeconds % 60L
        return "%02d:%02d".format(mins, secs)
    }
}
