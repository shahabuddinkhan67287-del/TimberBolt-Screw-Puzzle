package com.example.game.ads

import android.app.Activity

/**
 * Rewarded advertisement outcome.
 * Rewards MUST ONLY be granted on [RewardEarned].
 */
sealed class RewardedAdResult {
    data class RewardEarned(val heartBonus: Int) : RewardedAdResult()
    data object DismissedEarly : RewardedAdResult()
    data class Failed(val reason: String) : RewardedAdResult()
}

/**
 * Abstraction for mobile rewarded ad providers (e.g., Google AdMob RewardedAd on Android).
 *
 * Production AdMob integration guide:
 * 1. Add `com.google.android.gms:play-services-ads` to `app/build.gradle.kts`.
 * 2. Add `<meta-data android:name="com.google.android.gms.ads.APPLICATION_ID" .../>` to `AndroidManifest.xml`.
 * 3. Implement [RewardedAdProvider] calling `RewardedAd.load()` with your AdMob ad unit ID
 *    (test unit: `ca-app-pub-3940256099942544/5224354917`) and invoke `onResult(RewardEarned(bonus))`
 *    strictly inside `OnUserEarnedRewardListener`.
 */
interface RewardedAdProvider {
    /** True when running with the built-in clearly labeled preview/test ad player. */
    val isTestMode: Boolean

    /** Whether a rewarded ad is ready to present. */
    val isAdReady: Boolean

    /** Preloads the next ad placement. */
    fun preload()

    /**
     * Completes a rewarded ad attempt. Only a completed viewing should emit [RewardedAdResult.RewardEarned].
     */
    fun resolveAttempt(completedFullView: Boolean, heartBonus: Int): RewardedAdResult
}

/**
 * Clearly labeled test-mode rewarded ad provider used in preview environments and when no live
 * AdMob app ID is configured. Strictly verifies [completedFullView] before returning a reward.
 */
class TestRewardedAdProvider(
    override val isAdReady: Boolean = true
) : RewardedAdProvider {
    override val isTestMode: Boolean = true

    override fun preload() {
        // Test mode ad is instantly available for the interactive preview modal.
    }

    override fun resolveAttempt(completedFullView: Boolean, heartBonus: Int): RewardedAdResult {
        return if (completedFullView && heartBonus > 0) {
            RewardedAdResult.RewardEarned(heartBonus)
        } else {
            RewardedAdResult.DismissedEarly
        }
    }

    companion object {
        const val ADMOB_TEST_REWARDED_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    }
}

/**
 * Placeholder hook showing where a real Android Activity binds to Google AdMob once configured.
 */
interface RewardedAdHostBridge {
    fun showNativeRewardedAd(activity: Activity, onResult: (RewardedAdResult) -> Unit)
}
