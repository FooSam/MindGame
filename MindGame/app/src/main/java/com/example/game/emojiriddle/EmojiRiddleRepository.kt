package com.example.game.emojiriddle

import android.content.Context
import com.example.data.model.GameDifficulty
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

/**
 * 高效載入 3,600+ 題台灣繁體中文結構化題庫 (assets/emoji_riddles_bank.tsv)
 * 單例記憶體快取，解析耗時 < 15ms，並支援單元測試直接傳入 InputStream 驗證全題庫。
 */
object EmojiRiddleRepository {

    const val ASSET_FILE_NAME = "emoji_riddles_bank.tsv"

    @Volatile
    private var cachedRiddles: List<EmojiRiddleItem>? = null

    @Volatile
    private var cachedDistractorChars: List<Char>? = null

    fun loadFromContext(context: Context): List<EmojiRiddleItem> {
        cachedRiddles?.let { return it }
        synchronized(this) {
            cachedRiddles?.let { return it }
            val parsed = try {
                context.assets.open(ASSET_FILE_NAME).use { stream ->
                    parseTsvStream(stream)
                }
            } catch (_: Exception) {
                emptyList()
            }
            if (parsed.isNotEmpty()) {
                cachedRiddles = parsed
                cachedDistractorChars = buildCommonCharPool(parsed)
            }
            return parsed
        }
    }

    fun parseTsvStream(inputStream: InputStream): List<EmojiRiddleItem> {
        val result = ArrayList<EmojiRiddleItem>(4000)
        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).useLines { lines ->
            lines.forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEach
                val cols = line.split('\t')
                if (cols.size < 8) return@forEach

                val id = cols[0].toIntOrNull() ?: return@forEach
                val category = EmojiRiddleCategory.fromKey(cols[1])
                val difficulty = when (cols[2]) {
                    "BEGINNER" -> GameDifficulty.BEGINNER
                    "INTERMEDIATE" -> GameDifficulty.INTERMEDIATE
                    else -> GameDifficulty.ADVANCED
                }
                val emojis = cols[3].split(' ').filter { it.isNotBlank() }
                val slugs = cols[4].split(',').filter { it.isNotBlank() }
                val answer = cols[5].trim()
                val hint = cols[6].trim()
                val explanation = cols[7].trim()

                if (answer.length in 2..8 && emojis.size >= 2 && slugs.size == emojis.size) {
                    result.add(
                        EmojiRiddleItem(
                            id = id,
                            category = category,
                            difficulty = difficulty,
                            emojis = emojis,
                            emojiSlugs = slugs,
                            answer = answer,
                            hintTag = hint,
                            explanation = explanation
                        )
                    )
                }
            }
        }
        return result
    }

    fun getDistractorPool(allRiddles: List<EmojiRiddleItem>): List<Char> {
        cachedDistractorChars?.let { return it }
        return buildCommonCharPool(allRiddles).also { cachedDistractorChars = it }
    }

    private fun buildCommonCharPool(riddles: List<EmojiRiddleItem>): List<Char> {
        val set = LinkedHashSet<Char>(1200)
        for (r in riddles) {
            for (c in r.answer) {
                set.add(c)
            }
        }
        return set.toList()
    }
}
