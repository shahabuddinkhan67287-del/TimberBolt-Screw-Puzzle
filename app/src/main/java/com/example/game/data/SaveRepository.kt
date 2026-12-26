package com.example.game.data

import android.app.ActivityManager
import android.content.Context
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.model.MAX_HEARTS
import com.example.game.model.PlayerStats
import com.example.game.model.PowerUpType
import com.example.game.model.SaveState
import com.example.game.model.ScrewSkin
import com.example.game.model.WoodTheme
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local persistent storage equivalent to LocalStorage using SharedPreferences + JSON.
 * Saves all 100-level stars, coins, unlocked themes/skins, power-ups, streaks, daily rewards,
 * achievements, player stats, and audio/debug settings automatically.
 */
class SaveRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("timberbolt_save_v1", Context.MODE_PRIVATE)
    private val key = "save_json"

    private fun detectRecommendedQuality(): GraphicsQuality {
        val cores = Runtime.getRuntime().availableProcessors()
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true
        return when {
            isLowRam || cores <= 4 -> GraphicsQuality.PERFORMANCE
            cores >= 8 -> GraphicsQuality.HIGH
            else -> GraphicsQuality.BALANCED
        }
    }

    fun load(): SaveState {
        val defaultQuality = detectRecommendedQuality()
        val raw = prefs.getString(key, null)
            ?: return SaveState(settings = GameSettings(graphicsQuality = defaultQuality))
        return try {
            val j = JSONObject(raw)
            val starsMap = mutableMapOf<Int, Int>()
            j.optJSONObject("levelStars")?.let { obj ->
                obj.keys().forEach { k ->
                    k.toIntOrNull()?.let { lvl -> starsMap[lvl] = obj.optInt(k, 1) }
                }
            }
            val perfectSet = j.optJSONArray("perfectLevels").toIntSet()
            val themesSet = j.optJSONArray("unlockedThemes").toStringSet()
                .ifEmpty { setOf(WoodTheme.CLASSIC_OAK.id) }
            val skinsSet = j.optJSONArray("unlockedSkins").toStringSet()
                .ifEmpty { setOf(ScrewSkin.GOLD.id) }
            val claimedSet = j.optJSONArray("claimedAchievements").toStringSet()

            val powerMap = mutableMapOf<PowerUpType, Int>()
            val defaults = SaveState().powerUpCounts
            val pObj = j.optJSONObject("powerUpCounts")
            PowerUpType.entries.forEach { pt ->
                powerMap[pt] = pObj?.optInt(pt.name, defaults[pt] ?: 2) ?: (defaults[pt] ?: 2)
            }

            val st = j.optJSONObject("stats")
            val stats = if (st != null) {
                PlayerStats(
                    levelsCleared = st.optInt("levelsCleared", 0),
                    totalStars = st.optInt("totalStars", 0),
                    perfectSolves = st.optInt("perfectSolves", 0),
                    screwsRemoved = st.optInt("screwsRemoved", 0),
                    planksReleased = st.optInt("planksReleased", 0),
                    bestBrainRushScore = st.optInt("bestBrainRushScore", 0),
                    bestEndlessLevel = st.optInt("bestEndlessLevel", 0),
                    currentStreak = st.optInt("currentStreak", 0),
                    bestStreak = st.optInt("bestStreak", 0),
                    dailyStreak = st.optInt("dailyStreak", 0)
                )
            } else PlayerStats()

            val se = j.optJSONObject("settings")
            val settings = if (se != null) {
                GameSettings(
                    soundVolume = se.optDouble("soundVolume", 0.8).toFloat(),
                    musicVolume = se.optDouble("musicVolume", 0.35).toFloat(),
                    muted = se.optBoolean("muted", false),
                    asmrMode = se.optBoolean("asmrMode", true),
                    vibrationEnabled = se.optBoolean("vibrationEnabled", true),
                    vfxIntensity = se.optDouble("vfxIntensity", 1.0).toFloat(),
                    graphicsQuality = if (se.has("graphicsQuality")) {
                        GraphicsQuality.fromName(se.optString("graphicsQuality", defaultQuality.name))
                    } else defaultQuality,
                    debugMode = se.optBoolean("debugMode", false)
                )
            } else GameSettings(graphicsQuality = defaultQuality)

            SaveState(
                highestUnlockedLevel = j.optInt("highestUnlockedLevel", 1).coerceIn(1, 100),
                levelStars = starsMap,
                perfectLevels = perfectSet,
                coins = j.optInt("coins", 250),
                unlockedThemes = themesSet,
                selectedThemeId = j.optString("selectedThemeId", WoodTheme.CLASSIC_OAK.id),
                unlockedSkins = skinsSet,
                selectedSkinId = j.optString("selectedSkinId", ScrewSkin.GOLD.id),
                powerUpCounts = powerMap,
                claimedAchievements = claimedSet,
                lastDailyCompletedDate = j.optString("lastDailyCompletedDate", ""),
                lastDailyRewardDate = j.optString("lastDailyRewardDate", ""),
                dailyRewardDay = j.optInt("dailyRewardDay", 0),
                hearts = j.optInt("hearts", MAX_HEARTS).coerceIn(0, MAX_HEARTS),
                lastHeartRegenTimestampMs = j.optLong("lastHeartRegenTimestampMs", 0L),
                lastDailyFreeHeartDate = j.optString("lastDailyFreeHeartDate", ""),
                stats = stats,
                settings = settings
            )
        } catch (_: Exception) {
            SaveState()
        }
    }

    fun save(state: SaveState) {
        try {
            val j = JSONObject().apply {
                put("highestUnlockedLevel", state.highestUnlockedLevel)
                put("levelStars", JSONObject().apply {
                    state.levelStars.forEach { (k, v) -> put(k.toString(), v) }
                })
                put("perfectLevels", JSONArray(state.perfectLevels.toList()))
                put("coins", state.coins)
                put("unlockedThemes", JSONArray(state.unlockedThemes.toList()))
                put("selectedThemeId", state.selectedThemeId)
                put("unlockedSkins", JSONArray(state.unlockedSkins.toList()))
                put("selectedSkinId", state.selectedSkinId)
                put("powerUpCounts", JSONObject().apply {
                    state.powerUpCounts.forEach { (k, v) -> put(k.name, v) }
                })
                put("claimedAchievements", JSONArray(state.claimedAchievements.toList()))
                put("lastDailyCompletedDate", state.lastDailyCompletedDate)
                put("lastDailyRewardDate", state.lastDailyRewardDate)
                put("dailyRewardDay", state.dailyRewardDay)
                put("hearts", state.hearts.coerceIn(0, MAX_HEARTS))
                put("lastHeartRegenTimestampMs", state.lastHeartRegenTimestampMs)
                put("lastDailyFreeHeartDate", state.lastDailyFreeHeartDate)
                put("stats", JSONObject().apply {
                    put("levelsCleared", state.stats.levelsCleared)
                    put("totalStars", state.stats.totalStars)
                    put("perfectSolves", state.stats.perfectSolves)
                    put("screwsRemoved", state.stats.screwsRemoved)
                    put("planksReleased", state.stats.planksReleased)
                    put("bestBrainRushScore", state.stats.bestBrainRushScore)
                    put("bestEndlessLevel", state.stats.bestEndlessLevel)
                    put("currentStreak", state.stats.currentStreak)
                    put("bestStreak", state.stats.bestStreak)
                    put("dailyStreak", state.stats.dailyStreak)
                })
                put("settings", JSONObject().apply {
                    put("soundVolume", state.settings.soundVolume.toDouble())
                    put("musicVolume", state.settings.musicVolume.toDouble())
                    put("muted", state.settings.muted)
                    put("asmrMode", state.settings.asmrMode)
                    put("vibrationEnabled", state.settings.vibrationEnabled)
                    put("vfxIntensity", state.settings.vfxIntensity.toDouble())
                    put("graphicsQuality", state.settings.graphicsQuality.name)
                    put("debugMode", state.settings.debugMode)
                })
            }
            prefs.edit().putString(key, j.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun JSONArray?.toIntSet(): Set<Int> {
        if (this == null) return emptySet()
        val s = mutableSetOf<Int>()
        for (i in 0 until length()) s += optInt(i)
        return s
    }

    private fun JSONArray?.toStringSet(): Set<String> {
        if (this == null) return emptySet()
        val s = mutableSetOf<String>()
        for (i in 0 until length()) {
            val v = optString(i)
            if (v.isNotEmpty()) s += v
        }
        return s
    }
}
