package com.example

import com.example.game.ads.RewardedAdResult
import com.example.game.ads.TestRewardedAdProvider
import com.example.game.engine.HeartManager
import com.example.game.model.HEART_REGEN_INTERVAL_MS
import com.example.game.model.MAX_HEARTS
import com.example.game.model.REWARDED_AD_HEART_BONUS
import com.example.game.model.SaveState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeartAndAdsTest {

    @Test
    fun playerStartsWithFiveHeartsAndSingleFailureConsumesOne() {
        val t0 = 1_000_000L
        val initial = SaveState()
        assertEquals(MAX_HEARTS, initial.hearts)

        val afterFail = HeartManager.consumeHeart(initial, t0)
        assertEquals(4, afterFail.hearts)
        assertEquals(t0, afterFail.lastHeartRegenTimestampMs)
    }

    @Test
    fun heartsNeverDropBelowZeroAndRegeneratePreservingRemainder() {
        val t0 = 1_000_000L
        var save = SaveState(hearts = 1, lastHeartRegenTimestampMs = t0)
        save = HeartManager.consumeHeart(save, t0)
        assertEquals(0, save.hearts)

        // Consuming again stays at 0
        val stillZero = HeartManager.consumeHeart(save, t0 + 1000L)
        assertEquals(0, stillZero.hearts)

        // Advance 1.4 intervals -> restores exactly 1 heart, preserves 0.4 progress
        val t1 = t0 + HEART_REGEN_INTERVAL_MS + (HEART_REGEN_INTERVAL_MS * 4 / 10)
        val regen = HeartManager.applyRegeneration(stillZero, t1)
        assertEquals(1, regen.heartsRestored)
        assertEquals(1, regen.save.hearts)
        assertEquals(t0 + HEART_REGEN_INTERVAL_MS, regen.save.lastHeartRegenTimestampMs)
        assertTrue(regen.msUntilNextHeart in 1L until HEART_REGEN_INTERVAL_MS)

        // Advance far in the future -> caps strictly at MAX_HEARTS (5) and clears timer anchor
        val full = HeartManager.applyRegeneration(regen.save, t1 + HEART_REGEN_INTERVAL_MS * 10)
        assertEquals(MAX_HEARTS, full.save.hearts)
        assertEquals(0L, full.save.lastHeartRegenTimestampMs)
        assertEquals(0L, full.msUntilNextHeart)
    }

    @Test
    fun dailyFreeHeartClaimsOnlyOncePerDayAndNotWhenFull() {
        val t0 = 1_000_000L
        val full = SaveState(hearts = MAX_HEARTS)
        assertFalse(HeartManager.canClaimDailyFreeHeart(full, "2026-12-25"))
        assertNull(HeartManager.claimDailyFreeHeart(full, "2026-12-25", t0))

        val low = SaveState(hearts = 0, lastHeartRegenTimestampMs = t0)
        assertTrue(HeartManager.canClaimDailyFreeHeart(low, "2026-12-25"))

        val claimed = HeartManager.claimDailyFreeHeart(low, "2026-12-25", t0)
        assertNotNull(claimed)
        assertEquals(1, claimed!!.hearts)
        assertEquals("2026-12-25", claimed.lastDailyFreeHeartDate)

        // Second claim on same date rejected
        assertFalse(HeartManager.canClaimDailyFreeHeart(claimed, "2026-12-25"))
        assertNull(HeartManager.claimDailyFreeHeart(claimed, "2026-12-25", t0 + 5000L))

        // Claiming on next day succeeds
        assertTrue(HeartManager.canClaimDailyFreeHeart(claimed, "2026-12-26"))
        val nextDay = HeartManager.claimDailyFreeHeart(claimed, "2026-12-26", t0 + 86_400_000L)
        assertNotNull(nextDay)
        assertTrue(nextDay!!.hearts >= 2)
    }

    @Test
    fun rewardedAdOnlyGrantsRewardAfterFullCompletion() {
        val provider = TestRewardedAdProvider()
        assertTrue(provider.isTestMode)

        // Early close / skip grants NO reward
        val early = provider.resolveAttempt(completedFullView = false, heartBonus = REWARDED_AD_HEART_BONUS)
        assertTrue("Early dismiss must NOT reward player", early is RewardedAdResult.DismissedEarly)

        // Full view grants exact bonus hearts
        val earned = provider.resolveAttempt(completedFullView = true, heartBonus = REWARDED_AD_HEART_BONUS)
        assertTrue(earned is RewardedAdResult.RewardEarned)
        assertEquals(REWARDED_AD_HEART_BONUS, (earned as RewardedAdResult.RewardEarned).heartBonus)

        // Applying reward caps at MAX_HEARTS
        val capped = HeartManager.addHearts(SaveState(hearts = 4), earned.heartBonus, 1_000_000L)
        assertEquals(MAX_HEARTS, capped.hearts)
    }

    @Test
    fun countdownFormatsMinutesAndSecondsCleanly() {
        assertEquals("15:00", HeartManager.formatCountdown(HEART_REGEN_INTERVAL_MS))
        assertEquals("01:05", HeartManager.formatCountdown(65_000L))
        assertEquals("00:00", HeartManager.formatCountdown(0L))
    }
}
