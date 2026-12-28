package com.example

import com.example.data.model.GameDifficulty
import com.example.game.emojiriddle.EmojiRiddleCategory
import com.example.game.emojiriddle.EmojiRiddleDuration
import com.example.game.emojiriddle.EmojiRiddleGame
import com.example.game.emojiriddle.EmojiRiddleItem
import com.example.game.emojiriddle.EmojiRiddlePlayMode
import com.example.game.emojiriddle.EmojiRiddleRepository
import com.example.game.emojiriddle.EmojiRiddleStatus
import com.example.game.emojiriddle.EmojiRiddleTool
import com.example.game.emojiriddle.calculateEmojiRiddleStars
import java.io.File
import java.io.FileInputStream
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 《Emoji 腦洞大猜謎》最高層級全題庫、真 3D 圖素映射與雙模式狀態機自動化測試
 */
class EmojiRiddleLogicTest {

    private fun resolveAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets"),
            File("MindGame/app/src/main/assets")
        )
        return candidates.firstOrNull { File(it, EmojiRiddleRepository.ASSET_FILE_NAME).exists() }
            ?: error("找不到 assets 目錄，當前工作目錄：${File(".").absolutePath}")
    }

    @Test
    fun testAll3800PlusRiddlesAnd3DIconsIntegrity() {
        val assetsDir = resolveAssetsDir()
        val tsvFile = File(assetsDir, EmojiRiddleRepository.ASSET_FILE_NAME)
        val emoji3dDir = File(assetsDir, "emoji3d")
        assertTrue("TSV 題庫檔必須存在", tsvFile.exists())
        assertTrue("emoji3d 3D 圖素目錄必須存在", emoji3dDir.exists() && emoji3dDir.isDirectory)

        val riddles = FileInputStream(tsvFile).use { EmojiRiddleRepository.parseTsvStream(it) }
        assertTrue("題庫總數必須突破 3600 題以上（實際：${riddles.size}）", riddles.size >= 3600)

        val seenIds = HashSet<Int>(riddles.size)
        val seenAnswers = HashSet<String>(riddles.size)
        val seenEmojiSeqs = HashSet<String>(riddles.size)
        val lengthBuckets = HashSet<Int>()

        for (r in riddles) {
            assertTrue("題目 ID 不可重複：${r.id}", seenIds.add(r.id))
            assertTrue("題目答案不可重複：${r.answer}", seenAnswers.add(r.answer))
            assertTrue("Emoji 組合不可重複：${r.emojis.joinToString(" ")} (${r.answer})", seenEmojiSeqs.add(r.emojis.joinToString(" ")))
            assertTrue("答案字數必須介於 2..8 字：${r.answer}", r.answer.length in 2..8)
            assertTrue("答案必須為純繁體漢字：${r.answer}", r.answer.all { it in '\u4e00'..'\u9fff' })
            assertTrue("每題至少 2 個 Emoji：${r.answer}", r.emojis.size >= 2)
            assertEquals("Emoji 與 3D Slug 數量必須一致：${r.answer}", r.emojis.size, r.emojiSlugs.size)
            assertTrue("妙解說明不可空白：${r.answer}", r.explanation.isNotBlank())
            lengthBuckets.add(r.answer.length)

            // 逐一驗證每個 3D WebP 圖素實體檔案存在且非空（100% 零破圖保證）
            for (slug in r.emojiSlugs) {
                val iconFile = File(emoji3dDir, "$slug.webp")
                assertTrue("3D 圖素檔缺漏：emoji3d/$slug.webp (題目：${r.answer})", iconFile.exists() && iconFile.length() > 50L)
            }
        }

        // 驗證字數涵蓋 2~8 字多元題型（不侷限 4 字）
        assertTrue("題庫字數應涵蓋多元長度 (實際：$lengthBuckets)", lengthBuckets.containsAll(listOf(2, 3, 4, 5, 6, 7)))

        // 驗證 7 大專題分類皆有超過 300 題以上豐富題庫
        for (cat in EmojiRiddleCategory.entries.filter { it != EmojiRiddleCategory.ALL }) {
            val count = riddles.count { it.category == cat }
            assertTrue("分類 ${cat.key} 題數應至少 300 題（實際：$count）", count >= 300)
        }

        // 驗證 UI 介面專用 3D 圖素（分類、道具、難度、暫停、思考圖示）亦 100% 封裝無缺漏
        val uiRequiredSlugs = listOf(
            "1f914", "1f4a1", "1f9f9", "23ed", "23f8", "1f331", "1f9e9", "1f525",
            "1f3b2", "1f4dc", "1f4ac", "1f9cb", "1f3ac", "1f30d", "1f31f", "1f392"
        )
        for (uiSlug in uiRequiredSlugs) {
            val f = File(emoji3dDir, "$uiSlug.webp")
            assertTrue("UI 專用 3D 圖素缺漏：emoji3d/$uiSlug.webp", f.exists() && f.length() > 50L)
        }

        // 驗證「直升機」已改為諧音拆字 📏 ⬆️ 🐔，不再出現本體直出 🚁
        val heli = riddles.firstOrNull { it.answer == "直升機" }
        assertNotNull("題庫應包含直升機題目", heli)
        assertFalse("直升機不可直接放直升機本體圖 1f681", "1f681" in heli!!.emojiSlugs)
        assertEquals(listOf("1f4cf", "2b06", "1f414"), heli.emojiSlugs)
    }

    @Test
    fun testKeycapPoolAlwaysContainsCompleteAnswerCharacters() {
        val assetsDir = resolveAssetsDir()
        val riddles = FileInputStream(File(assetsDir, EmojiRiddleRepository.ASSET_FILE_NAME)).use {
            EmojiRiddleRepository.parseTsvStream(it)
        }
        val game = EmojiRiddleGame(allRiddles = riddles, random = Random(20261224))
        game.startSession(mode = EmojiRiddlePlayMode.ENDLESS_STAGE, difficultyFilter = null)

        // 連續抽驗 300 題（含重複字如「平平安安」與長字數題），驗證選字盤 100% 可拼出正確答案
        repeat(300) {
            val q = game.currentRiddle
            assertNotNull(q)
            q!!
            val expectedCount = if (q.answer.length <= 5) 18 else 24
            assertEquals("選字盤應至少 3 個 Row (18 格) 或 4 個 Row (24 格)", expectedCount, game.keycaps.size)
            assertEquals(q.answer.length, game.answerSlots.size)

            val availableCounts = game.keycaps.groupingBy { it.char }.eachCount()
            val requiredCounts = q.answer.groupingBy { it }.eachCount()
            for ((ch, req) in requiredCounts) {
                val actual = availableCounts[ch] ?: 0
                assertTrue("題目 [${q.answer}] 選字盤缺少字元 '$ch' (需 $req, 實 $actual)", actual >= req)
            }
            game.loadNextRiddle()
        }
    }

    @Test
    fun testEndlessModeExplanationAndSlotInteractions() {
        val sampleRiddles = listOf(
            EmojiRiddleItem(1, EmojiRiddleCategory.SLANG, GameDifficulty.ADVANCED, listOf("🦆", "🍐", "⛰️", "🐘"), listOf("1f986", "1f350", "26f0", "1f418"), "壓力山大", "諧音梗", "鴨梨山大＝壓力山大"),
            EmojiRiddleItem(2, EmojiRiddleCategory.FOOD, GameDifficulty.BEGINNER, listOf("🧋", "🥛"), listOf("1f9cb", "1f95b"), "珍珠奶茶", "美食", "台灣國民手搖飲")
        )
        val game = EmojiRiddleGame(allRiddles = sampleRiddles, random = Random(42))
        game.startSession(mode = EmojiRiddlePlayMode.ENDLESS_STAGE, difficultyFilter = null)

        val q = game.currentRiddle!!
        // 1. 故意先填錯答案，驗證觸發搖頭警告且不自動死鎖
        val wrongOrder = game.keycaps.filter { it.char !in q.answer.toSet() }.take(q.answer.length)
        for (tile in wrongOrder) {
            game.onKeycapTapped(tile.index)
        }
        assertTrue("填滿錯誤答案應觸發錯誤搖頭狀態", game.isWrongAnswerTriggered)
        assertEquals(0, game.combo)
        assertEquals(EmojiRiddleStatus.PLAYING, game.status)

        // 2. 一鍵清空未鎖定答案槽
        assertTrue(game.clearUnlockedSlots())
        assertFalse(game.isWrongAnswerTriggered)
        assertTrue(game.answerSlots.all { it.char == null })

        // 3. 依序點選正確字塊過關 -> 無限闖關模式應進入 SHOWING_EXPLANATION
        val usedIndices = HashSet<Int>()
        for (ch in q.answer) {
            val match = game.keycaps.first { it.char == ch && it.index !in usedIndices }
            usedIndices.add(match.index)
            game.onKeycapTapped(match.index)
        }
        assertEquals(EmojiRiddleStatus.SHOWING_EXPLANATION, game.status)
        assertEquals(1, game.solvedCountInRound)
        assertTrue(q.id in game.solvedRiddleIds)
        assertEquals(q.basePoints, game.score)

        // 4. 看完妙解點下一題 -> 應優先抽出未解過的另一題
        game.proceedAfterExplanation()
        assertEquals(EmojiRiddleStatus.PLAYING, game.status)
        assertTrue(game.currentRiddle!!.id != q.id)
    }

    @Test
    fun testTimedChallengeDifficultyWeightedScoringAndWindowPause() {
        val sampleRiddles = listOf(
            EmojiRiddleItem(10, EmojiRiddleCategory.FOOD, GameDifficulty.BEGINNER, listOf("🧋", "🥛"), listOf("1f9cb", "1f95b"), "珍奶", "飲品", "珍珠奶茶簡稱"),
            EmojiRiddleItem(11, EmojiRiddleCategory.IDIOM, GameDifficulty.INTERMEDIATE, listOf("🐮", "🎹"), listOf("1f42e", "1f3b9"), "彈琴", "音樂", "測試中級180分"),
            EmojiRiddleItem(12, EmojiRiddleCategory.SLANG, GameDifficulty.ADVANCED, listOf("🍌", "🟢"), listOf("1f34c", "1f7e2"), "焦慮", "諧音", "蕉綠＝焦慮")
        )
        val game = EmojiRiddleGame(allRiddles = sampleRiddles, random = Random(7))
        game.startSession(
            mode = EmojiRiddlePlayMode.TIMED_CHALLENGE,
            selectedDuration = EmojiRiddleDuration.FIVE_MIN,
            difficultyFilter = null
        )
        assertEquals(GameDifficulty.INTERMEDIATE, game.duration.leaderboardDifficulty)

        // 連續答對 3 題，驗證限時模式不彈出妙解卡直接秒切下一題，且連擊加分正確
        var expectedTotal = 0
        repeat(3) { step ->
            val q = game.currentRiddle!!
            val used = HashSet<Int>()
            for (ch in q.answer) {
                val tile = game.keycaps.first { it.char == ch && it.index !in used }
                used.add(tile.index)
                game.onKeycapTapped(tile.index)
            }
            expectedTotal += q.basePoints + step * 25
            assertEquals("限時模式答對後應維持 PLAYING 秒切下一題", EmojiRiddleStatus.PLAYING, game.status)
        }
        assertEquals(expectedTotal, game.score)
        assertEquals(3, game.combo)
        assertEquals(3, game.roundHistory.size)

        // 驗證切出視窗自動進入 PAUSED_WINDOW 防偷看
        assertTrue(game.pauseForWindowSwitch())
        assertEquals(EmojiRiddleStatus.PAUSED_WINDOW, game.status)
        // 暫停期間點擊鍵帽無效
        assertEquals(false to false, game.onKeycapTapped(0))
        game.resumeFromWindowPause()
        assertEquals(EmojiRiddleStatus.PLAYING, game.status)

        // 驗證結算與星級計算
        game.finishSession()
        assertEquals(EmojiRiddleStatus.COMPLETED, game.status)
        assertEquals(3, calculateEmojiRiddleStars(EmojiRiddlePlayMode.TIMED_CHALLENGE, EmojiRiddleDuration.THREE_MIN, 1300, 6))
        assertEquals(2, calculateEmojiRiddleStars(EmojiRiddlePlayMode.TIMED_CHALLENGE, EmojiRiddleDuration.THREE_MIN, 700, 4))
        assertEquals(1, calculateEmojiRiddleStars(EmojiRiddlePlayMode.TIMED_CHALLENGE, EmojiRiddleDuration.THREE_MIN, 200, 1))
    }

    @Test
    fun testAllThreeToolsAndRepeatedCharSafety() {
        val sampleRiddles = listOf(
            EmojiRiddleItem(99, EmojiRiddleCategory.SLANG, GameDifficulty.BEGINNER, listOf("🍎", "🍎", "🛡️"), listOf("1f34e", "1f34e", "1f6e1"), "平平安安", "吉祥話", "蘋果代表平平安安"),
            EmojiRiddleItem(100, EmojiRiddleCategory.OBJECT, GameDifficulty.BEGINNER, listOf("⏰", "🔔"), listOf("23f0", "1f514"), "鬧鐘", "用品", "早晨叫醒你的鬧鐘")
        )
        val game = EmojiRiddleGame(allRiddles = sampleRiddles, random = Random(1))
        game.startSession(mode = EmojiRiddlePlayMode.ENDLESS_STAGE, difficultyFilter = null)

        // 若首題抽到 2 字「鬧鐘」，先跳至 4 字重複字「平平安安」驗證掃除迷霧對重複字之保護
        if (game.currentRiddle?.answer != "平平安安") {
            assertTrue(game.useSkipTool())
        }
        val q1 = game.currentRiddle!!
        assertEquals("平平安安", q1.answer)

        // 1. 測試掃除迷霧 (CLEAR_MIST)：即使答案有重複字「平平安安」，也絕不會誤刪所需的兩顆「平」與兩顆「安」
        assertTrue(game.useClearMistTool())
        assertEquals(4, game.keycaps.count { it.isEliminatedByMistTool })
        val remainingChars = game.keycaps.filter { !it.isEliminatedByMistTool }.groupingBy { it.char }.eachCount()
        for ((ch, req) in q1.answer.groupingBy { it }.eachCount()) {
            assertTrue((remainingChars[ch] ?: 0) >= req)
        }

        // 2. 測試靈光一字 (REVEAL_CHAR) 與鎖定格防誤退保護
        val (used1, solved1) = game.useRevealCharTool()
        assertTrue(used1)
        assertFalse(solved1)
        assertTrue(game.answerSlots[0].isLockedHint)
        assertEquals(q1.answer[0], game.answerSlots[0].char)
        assertFalse("鎖定提示格不可被點擊退回", game.onAnswerSlotTapped(0))

        val (used2, solved2) = game.useRevealCharTool()
        assertTrue(used2)
        assertFalse(solved2)
        assertEquals(0, game.revealToolCount)
        assertEquals(false to false, game.useRevealCharTool())

        // 模擬觀看獎勵廣告補充 +2 次
        game.addToolCountFromAd(EmojiRiddleTool.REVEAL_CHAR, 2)
        assertEquals(2, game.revealToolCount)

        // 3. 測試換一題 (SKIP_RIDDLE) 切換到 2 字「鬧鐘」，並測試連續 2 次靈光一字直接自動通關！
        if (game.skipToolCount == 0) {
            game.addToolCountFromAd(EmojiRiddleTool.SKIP_RIDDLE, 2)
        }
        assertTrue(game.useSkipTool())
        assertEquals("鬧鐘", game.currentRiddle?.answer)
        assertEquals(EmojiRiddleStatus.PLAYING, game.status)

        val (_, autoSolvedFirst) = game.useRevealCharTool()
        assertFalse(autoSolvedFirst)
        val (usedFinal, autoSolvedSecond) = game.useRevealCharTool()
        assertTrue(usedFinal)
        assertTrue("2字題目用第2次靈光一字填滿時應自動判定過關", autoSolvedSecond)
        assertEquals(EmojiRiddleStatus.SHOWING_EXPLANATION, game.status)
        assertFalse("已過關展示妙解時不可誤耗換一題道具", game.useSkipTool())
    }

    @Test
    fun testLobbyPreGameFlowDoesNotAutoStart() {
        val sampleRiddles = listOf(
            EmojiRiddleItem(1, EmojiRiddleCategory.OBJECT, GameDifficulty.BEGINNER, listOf("📏", "⬆️", "🐔"), listOf("1f4cf", "2b06", "1f414"), "直升機", "諧音拆字", "直＋升＋雞＝直升機")
        )
        val game = EmojiRiddleGame(allRiddles = sampleRiddles, random = Random(9))
        game.enterLobby(
            mode = EmojiRiddlePlayMode.TIMED_CHALLENGE,
            selectedDuration = EmojiRiddleDuration.FIVE_MIN,
            category = EmojiRiddleCategory.OBJECT,
            difficultyFilter = GameDifficulty.BEGINNER
        )
        assertEquals("進入遊戲應停留在準備大廳 LOBBY，不應直接偷跑開局", EmojiRiddleStatus.LOBBY, game.status)
        assertEquals(null, game.currentRiddle)

        game.updateLobbyConfig(mode = EmojiRiddlePlayMode.ENDLESS_STAGE, category = EmojiRiddleCategory.ALL)
        assertEquals(EmojiRiddleStatus.LOBBY, game.status)
        assertEquals(EmojiRiddlePlayMode.ENDLESS_STAGE, game.playMode)
        assertEquals(EmojiRiddleCategory.ALL, game.selectedCategory)

        game.startSession()
        assertEquals(EmojiRiddleStatus.PLAYING, game.status)
        assertNotNull(game.currentRiddle)
        assertEquals("選字盤應為 3 個 Row 共 18 格", 18, game.keycaps.size)
    }
}
