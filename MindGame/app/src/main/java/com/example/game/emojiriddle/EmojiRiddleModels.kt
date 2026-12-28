package com.example.game.emojiriddle

import com.example.data.model.AppLanguage
import com.example.data.model.GameDifficulty
import com.example.data.model.Localization

/**
 * 8 大主題題庫分類（1 個全部綜合 + 7 大專題分類）
 */
enum class EmojiRiddleCategory(
    val key: String,
    val iconEmoji: String,
    val iconSlug: String,
    val titleKey: String
) {
    ALL("ALL", "🎲", "1f3b2", "emojiriddle_cat_all"),
    IDIOM("IDIOM", "📜", "1f4dc", "emojiriddle_cat_idiom"),
    SLANG("SLANG", "💬", "1f4ac", "emojiriddle_cat_slang"),
    FOOD("FOOD", "🧋", "1f9cb", "emojiriddle_cat_food"),
    MEDIA("MEDIA", "🎬", "1f3ac", "emojiriddle_cat_media"),
    PLACE("PLACE", "🌍", "1f30d", "emojiriddle_cat_place"),
    PERSON("PERSON", "🌟", "1f31f", "emojiriddle_cat_person"),
    OBJECT("OBJECT", "🎒", "1f392", "emojiriddle_cat_object");

    fun getDisplayName(language: AppLanguage): String =
        Localization.getString(titleKey, language)

    companion object {
        fun fromKey(key: String): EmojiRiddleCategory =
            entries.firstOrNull { it.key == key } ?: ALL
    }
}

/**
 * 方案 G-A 雙模式並存：
 * - ENDLESS_STAGE: ☕ 無限闖關模式（無時間限制、開啟腦洞妙解揭曉小卡、開啟自動截圖傳 LINE 求助）
 * - TIMED_CHALLENGE: ⚡ 限時衝榜模式（3/5/10分鐘倒數計時、R1 時長分榜、局末妙解回顧、切視窗防偷看暫停）
 */
enum class EmojiRiddlePlayMode(val key: String, val titleKey: String) {
    ENDLESS_STAGE("ENDLESS_STAGE", "emojiriddle_mode_endless"),
    TIMED_CHALLENGE("TIMED_CHALLENGE", "emojiriddle_mode_timed")
}

/**
 * R1 排行榜對應之 3 大挑戰時長（3分鐘 / 5分鐘 / 10分鐘）
 * - THREE_MIN -> GameDifficulty.BEGINNER  ([3分鐘榜])
 * - FIVE_MIN  -> GameDifficulty.INTERMEDIATE ([5分鐘榜])
 * - TEN_MIN   -> GameDifficulty.ADVANCED  ([10分鐘榜])
 */
enum class EmojiRiddleDuration(
    val minutes: Int,
    val durationMillis: Long,
    val leaderboardDifficulty: GameDifficulty,
    val labelKey: String
) {
    THREE_MIN(3, 3 * 60_000L, GameDifficulty.BEGINNER, "emojiriddle_dur_3m"),
    FIVE_MIN(5, 5 * 60_000L, GameDifficulty.INTERMEDIATE, "emojiriddle_dur_5m"),
    TEN_MIN(10, 10 * 60_000L, GameDifficulty.ADVANCED, "emojiriddle_dur_10m");

    companion object {
        fun fromLeaderboardDifficulty(difficulty: GameDifficulty): EmojiRiddleDuration {
            return when (difficulty) {
                GameDifficulty.BEGINNER -> THREE_MIN
                GameDifficulty.INTERMEDIATE -> FIVE_MIN
                else -> TEN_MIN
            }
        }
    }
}

/**
 * 3 大腦洞輔助道具（每局固定免費次數，歸 0 可看獎勵廣告補充）
 */
enum class EmojiRiddleTool(val titleKey: String, val descKey: String) {
    REVEAL_CHAR("emojiriddle_tool_reveal", "emojiriddle_tool_reveal_desc"),
    CLEAR_MIST("emojiriddle_tool_mist", "emojiriddle_tool_mist_desc"),
    SKIP_RIDDLE("emojiriddle_tool_skip", "emojiriddle_tool_skip_desc")
}

enum class EmojiRiddleStatus {
    IDLE,
    LOBBY,
    PLAYING,
    PAUSED_WINDOW,
    SHOWING_EXPLANATION,
    COMPLETED
}

/**
 * 單道謎題資料結構（支援 2~8 字動態長度與預解析 3D Fluent Emoji 圖素 slug）
 */
data class EmojiRiddleItem(
    val id: Int,
    val category: EmojiRiddleCategory,
    val difficulty: GameDifficulty,
    val emojis: List<String>,
    val emojiSlugs: List<String>,
    val answer: String,
    val hintTag: String,
    val explanation: String
) {
    val basePoints: Int
        get() = when (difficulty) {
            GameDifficulty.BEGINNER -> 100
            GameDifficulty.INTERMEDIATE -> 180
            else -> 280
        }
}

/**
 * 3D 玉石選字盤單顆按鍵狀態
 */
data class KeycapTile(
    val index: Int,
    val char: Char,
    val isUsedInSlot: Boolean = false,
    val isEliminatedByMistTool: Boolean = false
)

/**
 * 答案凹槽單格狀態
 */
data class AnswerSlot(
    val slotIndex: Int,
    val char: Char? = null,
    val sourceKeycapIndex: Int? = null,
    val isLockedHint: Boolean = false
)

/**
 * 限時模式局末回顧與闖關紀錄項目
 */
data class SolvedRiddleHistoryItem(
    val riddle: EmojiRiddleItem,
    val wasSkipped: Boolean,
    val earnedPoints: Int
)

/**
 * 計算限時挑戰或階段結算之 1~3 顆星章評級
 */
fun calculateEmojiRiddleStars(
    mode: EmojiRiddlePlayMode,
    duration: EmojiRiddleDuration,
    score: Int,
    solvedCount: Int
): Int {
    if (solvedCount <= 0 || score <= 0) return 1
    return when (mode) {
        EmojiRiddlePlayMode.ENDLESS_STAGE -> {
            when {
                solvedCount >= 10 -> 3
                solvedCount >= 5 -> 2
                else -> 1
            }
        }
        EmojiRiddlePlayMode.TIMED_CHALLENGE -> {
            val scale = when (duration) {
                EmojiRiddleDuration.THREE_MIN -> 1.0f
                EmojiRiddleDuration.FIVE_MIN -> 1.55f
                EmojiRiddleDuration.TEN_MIN -> 2.8f
            }
            val threeStarTarget = (1200 * scale).toInt()
            val twoStarTarget = (600 * scale).toInt()
            when {
                score >= threeStarTarget -> 3
                score >= twoStarTarget -> 2
                else -> 1
            }
        }
    }
}
