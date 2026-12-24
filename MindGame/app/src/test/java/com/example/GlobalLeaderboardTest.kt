package com.example

import com.example.data.model.AppLanguage
import com.example.data.model.Country
import com.example.data.model.GameDifficulty
import com.example.data.model.GameType
import com.example.data.model.GlobalScoreEntry
import com.example.data.repository.GlobalLeaderboardRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalLeaderboardTest {

    @Test
    fun testCountryCatalogAndLocalization() {
        assertTrue(Country.ALL_COUNTRIES.isNotEmpty())
        assertTrue(Country.ALL_COUNTRIES.any { it.code == "TW" })
        assertTrue(Country.ALL_COUNTRIES.any { it.code == "JP" })
        assertTrue(Country.ALL_COUNTRIES.any { it.code == "US" })

        val tw = Country.fromCode("tw")
        assertEquals("TW", tw.code)
        assertEquals("台灣", tw.getDisplayName(AppLanguage.TRADITIONAL_CHINESE))
        assertEquals("Taiwan", tw.getDisplayName(AppLanguage.ENGLISH))
        assertEquals("台湾", tw.getDisplayName(AppLanguage.JAPANESE))
        assertEquals("대만", tw.getDisplayName(AppLanguage.KOREAN))
        assertEquals("🇹🇼", tw.flagEmoji)

        val jp = Country.fromCode("JP")
        assertEquals("日本", jp.getDisplayName(AppLanguage.JAPANESE))
        assertEquals("일본", jp.getDisplayName(AppLanguage.KOREAN))

        val kr = Country.fromCode("KR")
        assertEquals("韓国", kr.getDisplayName(AppLanguage.JAPANESE))
        assertEquals("한국", kr.getDisplayName(AppLanguage.KOREAN))

        val fallback = Country.fromCode("XYZ_UNKNOWN")
        assertEquals("OTHER", fallback.code)
        assertEquals("🌐", fallback.flagEmoji)
    }

    @Test
    fun testGlobalLeaderboardFetchAndRanking() = runBlocking {
        val repo = GlobalLeaderboardRepository(customServerUrl = "")
        val result = repo.fetchGlobalLeaderboard(
            gameTypeKey = GameType.AVATAR_WHACK.key,
            difficultyKey = GameDifficulty.BEGINNER.key,
            playerId = "bot_player_0"
        )

        assertTrue(result.isSuccess)
        val response = result.getOrThrow()
        assertTrue("Top scores should not be empty", response.topScores.isNotEmpty())
        assertTrue("Top scores should not exceed 100", response.topScores.size <= 100)

        // 打那個誰為分數型，驗證第一名分數大於等於第二名
        if (response.topScores.size >= 2) {
            assertTrue(response.topScores[0].score >= response.topScores[1].score)
        }

        // 驗證自己排名檢索
        assertNotNull(response.myRankEntry)
        assertEquals("bot_player_0", response.myRankEntry?.playerId)
    }

    @Test
    fun testGlobalScoreUploadAndBestScoreRetention() = runBlocking {
        val repo = GlobalLeaderboardRepository(customServerUrl = "")
        val myId = "test_player_unique_id"
        val gameKey = GameType.SPEED_MATCH.key
        val diffKey = GameDifficulty.HARD.key

        // 首次上傳 500 分
        val entry1 = GlobalScoreEntry(
            playerId = myId,
            playerName = "Hero",
            countryCode = "TW",
            categoryKey = "TEST",
            gameTypeKey = gameKey,
            difficultyKey = diffKey,
            score = 500,
            timeMillis = 45000L,
            wrongCount = 1
        )
        val upload1 = repo.uploadScore(entry1)
        assertTrue(upload1.isSuccess)

        val res1 = repo.fetchGlobalLeaderboard(gameKey, diffKey, myId).getOrThrow()
        assertEquals(500, res1.myRankEntry?.score)

        // 上傳較差的 300 分，應保留 500 分
        val entry2 = entry1.copy(score = 300)
        repo.uploadScore(entry2)
        val res2 = repo.fetchGlobalLeaderboard(gameKey, diffKey, myId).getOrThrow()
        assertEquals("較低的分數不應覆蓋最佳紀錄", 500, res2.myRankEntry?.score)

        // 上傳更佳的 800 分，應成功更新
        val entry3 = entry1.copy(score = 800)
        repo.uploadScore(entry3)
        val res3 = repo.fetchGlobalLeaderboard(gameKey, diffKey, myId).getOrThrow()
        assertEquals("更高的分數應成功更新最佳紀錄", 800, res3.myRankEntry?.score)
    }

    @Test
    fun testTimeBasedRankingOrder() = runBlocking {
        val repo = GlobalLeaderboardRepository(customServerUrl = "")
        val res = repo.fetchGlobalLeaderboard(
            gameTypeKey = GameType.FOCUS_TEST.key,
            difficultyKey = GameDifficulty.BEGINNER.key,
            playerId = "nobody"
        ).getOrThrow()

        // 專注力為時間型，時間越短排名越前
        if (res.topScores.size >= 2) {
            assertTrue(res.topScores[0].timeMillis <= res.topScores[1].timeMillis)
        }
    }

    @Test
    fun testGetAllBestScoresPerGameAndDifficultyForSyncAll() = runBlocking {
        val fakeDao = object : com.example.data.db.ScoreDao {
            private val items = mutableListOf(
                // 分數型遊戲：應選最高分 900（同分選早 timestamp）
                com.example.data.db.ScoreRecord(id = 1, playerName = "P1", categoryKey = "C", gameTypeKey = GameType.SPEED_MATCH.key, difficultyKey = GameDifficulty.BEGINNER.key, score = 600, timeMillis = 30000L, timestamp = 100L),
                com.example.data.db.ScoreRecord(id = 2, playerName = "P1", categoryKey = "C", gameTypeKey = GameType.SPEED_MATCH.key, difficultyKey = GameDifficulty.BEGINNER.key, score = 900, timeMillis = 28000L, timestamp = 200L),
                com.example.data.db.ScoreRecord(id = 3, playerName = "P1", categoryKey = "C", gameTypeKey = GameType.SPEED_MATCH.key, difficultyKey = GameDifficulty.BEGINNER.key, score = 900, timeMillis = 25000L, timestamp = 150L),
                // 時間型遊戲：應選最短時間 8000ms
                com.example.data.db.ScoreRecord(id = 4, playerName = "P1", categoryKey = "C", gameTypeKey = GameType.FOCUS_TEST.key, difficultyKey = GameDifficulty.HARD.key, score = 0, timeMillis = 12000L, timestamp = 100L),
                com.example.data.db.ScoreRecord(id = 5, playerName = "P1", categoryKey = "C", gameTypeKey = GameType.FOCUS_TEST.key, difficultyKey = GameDifficulty.HARD.key, score = 0, timeMillis = 8000L, timestamp = 300L),
                // 數獨型遊戲：應先選錯誤數少 (0)，再選時間短
                com.example.data.db.ScoreRecord(id = 6, playerName = "P1", categoryKey = "C", gameTypeKey = GameType.SUDOKU.key, difficultyKey = GameDifficulty.BEGINNER.key, score = 0, timeMillis = 20000L, wrongCount = 2, timestamp = 100L),
                com.example.data.db.ScoreRecord(id = 7, playerName = "P1", categoryKey = "C", gameTypeKey = GameType.SUDOKU.key, difficultyKey = GameDifficulty.BEGINNER.key, score = 0, timeMillis = 35000L, wrongCount = 0, timestamp = 200L)
            )
            override fun getTopScoresByTime(categoryKey: String, gameTypeKey: String, difficultyKey: String, limit: Int) = kotlinx.coroutines.flow.flowOf(emptyList<com.example.data.db.ScoreRecord>())
            override fun getTopScoresBySudoku(categoryKey: String, gameTypeKey: String, difficultyKey: String, limit: Int) = kotlinx.coroutines.flow.flowOf(emptyList<com.example.data.db.ScoreRecord>())
            override fun getTopScoresByScore(categoryKey: String, gameTypeKey: String, difficultyKey: String, limit: Int) = kotlinx.coroutines.flow.flowOf(emptyList<com.example.data.db.ScoreRecord>())
            override suspend fun getAllScoresOnce(): List<com.example.data.db.ScoreRecord> = items.toList()
            override suspend fun insertScore(score: com.example.data.db.ScoreRecord) { items.add(score) }
            override suspend fun clearGameScores(categoryKey: String, gameTypeKey: String, difficultyKey: String) {}
        }

        val repo = com.example.data.db.ScoreRepository(fakeDao)
        val bestList = repo.getAllBestScoresPerGameAndDifficulty()
        assertEquals(3, bestList.size)

        val bestSpeed = bestList.first { it.gameTypeKey == GameType.SPEED_MATCH.key }
        assertEquals("同分應優先選擇紀錄時間較早者", 3L, bestSpeed.id)

        val bestFocus = bestList.first { it.gameTypeKey == GameType.FOCUS_TEST.key }
        assertEquals("時間型應選擇最短時間", 5L, bestFocus.id)

        val bestSudoku = bestList.first { it.gameTypeKey == GameType.SUDOKU.key }
        assertEquals("數獨應優先選擇錯誤次數最少者", 7L, bestSudoku.id)
    }

    @Test
    fun testSameScoreRetainsScoreButUpdatesPlayerNameAndCountry() = runBlocking {
        val repo = GlobalLeaderboardRepository(customServerUrl = "")
        val myId = "player_rename_test_id"
        val gameKey = GameType.AVATAR_WHACK.key
        val diffKey = GameDifficulty.BEGINNER.key

        // 1. 首次以 "玩家1" 名稱上傳 600 分
        val initialEntry = GlobalScoreEntry(
            playerId = myId,
            playerName = "玩家1",
            countryCode = "TW",
            categoryKey = "SPEED",
            gameTypeKey = gameKey,
            difficultyKey = diffKey,
            score = 600,
            timeMillis = 40000L,
            wrongCount = 0,
            timestamp = 1000L
        )
        val upload1 = repo.uploadScore(initialEntry)
        assertTrue(upload1.isSuccess)

        val res1 = repo.fetchGlobalLeaderboard(gameKey, diffKey, myId).getOrThrow()
        assertEquals(600, res1.myRankEntry?.score)
        assertEquals("玩家1", res1.myRankEntry?.playerName)
        assertEquals("TW", res1.myRankEntry?.countryCode)

        // 2. 玩家修改名稱為 "玩家2"、國家改為 "JP"，分數完全相同 (600 分)，再次上傳
        val updatedEntry = initialEntry.copy(
            playerName = "玩家2",
            countryCode = "JP",
            timestamp = 2000L
        )
        val upload2 = repo.uploadScore(updatedEntry)
        assertTrue(upload2.isSuccess)

        // 3. 驗證分數維持 600 分，但玩家名稱與國家即時更新為最新值
        val res2 = repo.fetchGlobalLeaderboard(gameKey, diffKey, myId).getOrThrow()
        assertEquals("成績應維持原最佳成績 600 分", 600, res2.myRankEntry?.score)
        assertEquals("玩家名稱應成功更新為最新名稱", "玩家2", res2.myRankEntry?.playerName)
        assertEquals("國家代碼應成功更新為最新國家", "JP", res2.myRankEntry?.countryCode)
        assertEquals("時間戳記應更新為最新", 2000L, res2.myRankEntry?.timestamp)
    }

    @Test
    fun testFruitMasterAndBlockPuzzleScoreRanking() = runBlocking {
        val repo = GlobalLeaderboardRepository(customServerUrl = "")

        // 驗證 FRUIT_MASTER 排行榜依照分數降序排序，最高分為第 1 名
        val fruitRes = repo.fetchGlobalLeaderboard(
            gameTypeKey = GameType.FRUIT_MASTER.key,
            difficultyKey = GameDifficulty.BEGINNER.key,
            playerId = "nobody"
        ).getOrThrow()

        assertTrue("Fruit master top scores should not be empty", fruitRes.topScores.isNotEmpty())
        if (fruitRes.topScores.size >= 2) {
            assertTrue("第一名分數應大於等於第二名分數", fruitRes.topScores[0].score >= fruitRes.topScores[1].score)
        }

        // 驗證 BLOCK_PUZZLE 排行榜依照分數降序排序，最高分為第 1 名
        val blockRes = repo.fetchGlobalLeaderboard(
            gameTypeKey = GameType.BLOCK_PUZZLE.key,
            difficultyKey = GameDifficulty.BEGINNER.key,
            playerId = "nobody"
        ).getOrThrow()

        assertTrue("Block puzzle top scores should not be empty", blockRes.topScores.isNotEmpty())
        if (blockRes.topScores.size >= 2) {
            assertTrue("第一名分數應大於等於第二名分數", blockRes.topScores[0].score >= blockRes.topScores[1].score)
        }
    }
}
