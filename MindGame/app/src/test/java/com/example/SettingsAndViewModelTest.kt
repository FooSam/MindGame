package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppLanguage
import com.example.ui.theme.AppThemeStyle
import com.example.ui.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsAndViewModelTest {

    @Test
    fun testFullScreenToggleAndPersistence() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        // 預設全螢幕為 true
        assertTrue(viewModel.isFullScreenEnabled.value)

        // 切換為 false
        viewModel.toggleFullScreen(false)
        assertFalse(viewModel.isFullScreenEnabled.value)

        // 新建 ViewModel 實例驗證持久化
        val viewModel2 = GameViewModel(app)
        assertFalse("重啟後應讀取儲存的 false 設定", viewModel2.isFullScreenEnabled.value)

        // 再次切換為 true
        viewModel2.toggleFullScreen(true)
        assertTrue(viewModel2.isFullScreenEnabled.value)
    }

    @Test
    fun testLanguageAndThemePersistence() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        viewModel.setLanguage(AppLanguage.ENGLISH)
        viewModel.setThemeStyle(AppThemeStyle.DARK)

        assertEquals(AppLanguage.ENGLISH, viewModel.language.value)
        assertEquals(AppThemeStyle.DARK, viewModel.appTheme.value)

        // 驗證重啟後恢復
        val viewModel2 = GameViewModel(app)
        assertEquals(AppLanguage.ENGLISH, viewModel2.language.value)
        assertEquals(AppThemeStyle.DARK, viewModel2.appTheme.value)

        // 測試日文與韓文切換及持久化
        viewModel2.setLanguage(AppLanguage.JAPANESE)
        assertEquals(AppLanguage.JAPANESE, viewModel2.language.value)
        val viewModel3 = GameViewModel(app)
        assertEquals(AppLanguage.JAPANESE, viewModel3.language.value)

        viewModel3.setLanguage(AppLanguage.KOREAN)
        assertEquals(AppLanguage.KOREAN, viewModel3.language.value)
        val viewModel4 = GameViewModel(app)
        assertEquals(AppLanguage.KOREAN, viewModel4.language.value)
    }

    @Test
    fun testNewGameDiscoveryAndDismissal() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        // 清理可能殘留的 SharedPreferences
        app.getSharedPreferences("mindgame_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .remove("pref_viewed_game_keys")
            .commit()

        val viewModel = GameViewModel(app)

        // 初始狀態：Emoji 腦洞大猜謎與六面合體為新遊戲，大腦分類應有新遊戲標籤
        assertTrue("Emoji 腦洞大猜謎預設為未探索新遊戲", viewModel.isGameNew(com.example.data.model.GameType.EMOJI_RIDDLE))
        assertTrue("六面合體魔方預設為未探索新遊戲", viewModel.isGameNew(com.example.data.model.GameType.GLASS_PUZZLE_CUBE))
        assertTrue("智力分類應顯示有新遊戲", viewModel.isCategoryHasNew(com.example.data.model.GameCategory.BRAIN))

        // 標記六面合體已查看，此時還有 Emoji 腦洞大猜謎未看，智力分類仍應顯示 NEW
        viewModel.markGameAsViewed(com.example.data.model.GameType.GLASS_PUZZLE_CUBE)
        assertFalse("標記已看過後 isGameNew 應為 false", viewModel.isGameNew(com.example.data.model.GameType.GLASS_PUZZLE_CUBE))
        assertTrue("尚有 Emoji 腦洞大猜謎未查看時，智力分類仍應顯示 NEW", viewModel.isCategoryHasNew(com.example.data.model.GameCategory.BRAIN))

        // 再標記 Emoji 腦洞大猜謎與喵影圍捕已查看
        viewModel.markGameAsViewed(com.example.data.model.GameType.EMOJI_RIDDLE)
        assertFalse("標記已看過後 Emoji 腦洞大猜謎 isGameNew 應為 false", viewModel.isGameNew(com.example.data.model.GameType.EMOJI_RIDDLE))
        assertFalse("智力分類在所有新遊戲看過後應無新遊戲提示", viewModel.isCategoryHasNew(com.example.data.model.GameCategory.BRAIN))

        // 驗證重啟持久化
        val viewModel2 = GameViewModel(app)
        assertFalse("重啟後六面合體仍應為已探索狀態", viewModel2.isGameNew(com.example.data.model.GameType.GLASS_PUZZLE_CUBE))
    }

    @Test
    fun testOpenFeaturedGameDirectly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        // 點擊跑馬燈直達六面合體
        viewModel.openFeaturedGameDirectly(com.example.data.model.GameType.GLASS_PUZZLE_CUBE)

        assertEquals(com.example.ui.viewmodel.ScreenState.CATEGORY_DETAIL, viewModel.currentScreen.value)
        assertEquals(com.example.data.model.GameCategory.BRAIN, viewModel.selectedCategory.value)
        assertEquals(com.example.data.model.GameType.GLASS_PUZZLE_CUBE, viewModel.selectedGameType.value)
        assertEquals("跑馬燈直達時應原地展開該焦點遊戲", com.example.data.model.GameType.GLASS_PUZZLE_CUBE, viewModel.expandedGameType.value)
        assertFalse("直達後六面合體應被自動標記為已讀", viewModel.isGameNew(com.example.data.model.GameType.GLASS_PUZZLE_CUBE))

        // 點擊跑馬燈直達雷射迷宮，驗證分類必須為 DEDUCTION
        viewModel.openFeaturedGameDirectly(com.example.data.model.GameType.LASER_MAZE)
        assertEquals(com.example.data.model.GameCategory.DEDUCTION, viewModel.selectedCategory.value)
        assertEquals(com.example.data.model.GameType.LASER_MAZE, viewModel.selectedGameType.value)
        assertEquals(com.example.data.model.GameType.LASER_MAZE, viewModel.expandedGameType.value)
    }

    @Test
    fun testSubmenuDefaultCollapsedAndToggle() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        // 1. 從首頁點進智力分類次選單
        viewModel.selectCategory(com.example.data.model.GameCategory.BRAIN)
        assertEquals(com.example.ui.viewmodel.ScreenState.CATEGORY_DETAIL, viewModel.currentScreen.value)
        assertNull("進入次選單時應預設不展開任何遊戲卡片", viewModel.expandedGameType.value)

        // 2. 點擊六面合體魔方展開
        viewModel.toggleGameTypeExpanded(com.example.data.model.GameType.GLASS_PUZZLE_CUBE)
        assertEquals("點擊後應展開六面合體魔方", com.example.data.model.GameType.GLASS_PUZZLE_CUBE, viewModel.expandedGameType.value)
        assertEquals(com.example.data.model.GameType.GLASS_PUZZLE_CUBE, viewModel.selectedGameType.value)

        // 3. 再次點擊同一個卡片收合
        viewModel.toggleGameTypeExpanded(com.example.data.model.GameType.GLASS_PUZZLE_CUBE)
        assertNull("再次點擊同卡片應收合為 null", viewModel.expandedGameType.value)

        // 4. 點擊另一款遊戲（經典數獨）展開
        viewModel.toggleGameTypeExpanded(com.example.data.model.GameType.SUDOKU)
        assertEquals("點擊後應展開數獨", com.example.data.model.GameType.SUDOKU, viewModel.expandedGameType.value)
        assertEquals(com.example.data.model.GameType.SUDOKU, viewModel.selectedGameType.value)

        // 5. 切換回首頁再進專注分類次選單，仍應預設全部收合
        viewModel.navigateTo(com.example.ui.viewmodel.ScreenState.HOME)
        viewModel.selectCategory(com.example.data.model.GameCategory.TEST)
        assertNull("重新進入專注分類次選單時亦應預設不展開任何卡片", viewModel.expandedGameType.value)
    }

    @Test
    fun testOpenLeaderboardDialogWithHotGames() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        viewModel.openLeaderboardDialog(initialMainTab = com.example.ui.components.LeaderboardMainTab.HOT_GAMES)
        assertTrue("排行榜對話框應開啟", viewModel.showLeaderboardDialog.value)
        assertEquals("初始分頁應為熱門風雲榜", com.example.ui.components.LeaderboardMainTab.HOT_GAMES, viewModel.leaderboardInitialTab.value)
    }

    @Test
    fun testSetLeaderboardGame() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        viewModel.setLeaderboardGame(com.example.data.model.GameType.GLASS_PUZZLE_CUBE)
        assertEquals(com.example.data.model.GameType.GLASS_PUZZLE_CUBE, viewModel.selectedGameType.value)
        assertEquals(com.example.data.model.GameCategory.BRAIN, viewModel.selectedCategory.value)

        viewModel.setLeaderboardGame(com.example.data.model.GameType.FRUIT_MASTER)
        assertEquals(com.example.data.model.GameType.FRUIT_MASTER, viewModel.selectedGameType.value)
        assertEquals(com.example.data.model.GameCategory.CASUAL, viewModel.selectedCategory.value)
        assertTrue(
            "水果切切樂僅支援前三種難度",
            viewModel.leaderboardDifficulty.value in listOf(
                com.example.data.model.GameDifficulty.BEGINNER,
                com.example.data.model.GameDifficulty.INTERMEDIATE,
                com.example.data.model.GameDifficulty.ADVANCED
            )
        )
    }

    @Test
    fun testStopAllActiveGamesOnNavigation() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        // 啟動斯特魯普遊戲
        viewModel.startStroopGame()
        assertEquals(com.example.ui.viewmodel.GameStatus.PLAYING, viewModel.stroopStatus.value)

        // 切換回次選單，應自動調用 stopAllActiveGames
        viewModel.navigateTo(com.example.ui.viewmodel.ScreenState.CATEGORY_DETAIL)
        assertEquals("返回次選單後斯特魯普狀態應被立即重設為 IDLE", com.example.ui.viewmodel.GameStatus.IDLE, viewModel.stroopStatus.value)

        // 啟動極速配對
        viewModel.startSpeedMatchGame()
        assertEquals(com.example.ui.viewmodel.GameStatus.PLAYING, viewModel.speedMatchStatus.value)
        viewModel.navigateTo(com.example.ui.viewmodel.ScreenState.HOME)
        assertEquals("返回首頁後極速配對狀態應被立即重設為 IDLE", com.example.ui.viewmodel.GameStatus.IDLE, viewModel.speedMatchStatus.value)
    }

    @Test
    fun testStartNightMarketPinballGame() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        viewModel.startNightMarketPinballGame()
        assertEquals(com.example.ui.viewmodel.ScreenState.NIGHT_MARKET_PINBALL_GAME, viewModel.currentScreen.value)
        assertEquals(com.example.data.model.GameCategory.CASUAL, viewModel.selectedCategory.value)
        assertEquals(com.example.data.model.GameType.NIGHT_MARKET_PINBALL, viewModel.selectedGameType.value)
    }

    @Test
    fun testCatTrapNavigationAndDifficultyMapping() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        // 模擬玩家在次選單點擊 CAT_TRAP
        viewModel.selectCategory(com.example.data.model.GameCategory.BRAIN)
        viewModel.selectGameType(com.example.data.model.GameType.CAT_TRAP)

        // 1. 初級 (BEGINNER) -> 第 1 關 (1~20 關)
        viewModel.selectDifficultyAndStart(com.example.data.model.GameDifficulty.BEGINNER)
        assertEquals(com.example.ui.viewmodel.ScreenState.CAT_TRAP_GAME, viewModel.currentScreen.value)
        val modeBeginner = viewModel.catTrapMode.value as com.example.game.cattrap.CatTrapMode.LevelMode
        assertEquals(1, modeBeginner.levelId)

        // 2. 中級 (INTERMEDIATE) -> 第 21 關 (21~40 關)
        viewModel.selectDifficultyAndStart(com.example.data.model.GameDifficulty.INTERMEDIATE)
        assertEquals(com.example.ui.viewmodel.ScreenState.CAT_TRAP_GAME, viewModel.currentScreen.value)
        val modeInter = viewModel.catTrapMode.value as com.example.game.cattrap.CatTrapMode.LevelMode
        assertEquals(21, modeInter.levelId)

        // 3. 高級 (ADVANCED) -> 第 41 關 (41~60 關)
        viewModel.selectDifficultyAndStart(com.example.data.model.GameDifficulty.ADVANCED)
        assertEquals(com.example.ui.viewmodel.ScreenState.CAT_TRAP_GAME, viewModel.currentScreen.value)
        val modeAdv = viewModel.catTrapMode.value as com.example.game.cattrap.CatTrapMode.LevelMode
        assertEquals(41, modeAdv.levelId)

        // 4. 史詩 (EPIC) -> 自由隨機對局 (無盡隨機模式)
        viewModel.selectDifficultyAndStart(com.example.data.model.GameDifficulty.EPIC)
        assertEquals(com.example.ui.viewmodel.ScreenState.CAT_TRAP_GAME, viewModel.currentScreen.value)
        assertTrue(viewModel.catTrapMode.value is com.example.game.cattrap.CatTrapMode.RandomMode)
    }

    @Test
    fun testOpenFeaturedGameDirectlyCatTrap() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        viewModel.openFeaturedGameDirectly(com.example.data.model.GameType.CAT_TRAP)
        assertEquals(com.example.ui.viewmodel.ScreenState.CATEGORY_DETAIL, viewModel.currentScreen.value)
        assertEquals(com.example.data.model.GameCategory.BRAIN, viewModel.selectedCategory.value)
        assertEquals(com.example.data.model.GameType.CAT_TRAP, viewModel.selectedGameType.value)
        assertEquals(com.example.data.model.GameType.CAT_TRAP, viewModel.expandedGameType.value)
    }

    @Test
    fun testEmojiRiddleNavigationDualModesAndR1Leaderboard() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = GameViewModel(app)

        // 1. 首頁焦點跑馬燈一鍵直通《Emoji 腦洞大猜謎》
        viewModel.openFeaturedGameDirectly(com.example.data.model.GameType.EMOJI_RIDDLE)
        assertEquals(com.example.ui.viewmodel.ScreenState.CATEGORY_DETAIL, viewModel.currentScreen.value)
        assertEquals(com.example.data.model.GameCategory.BRAIN, viewModel.selectedCategory.value)
        assertEquals(com.example.data.model.GameType.EMOJI_RIDDLE, viewModel.selectedGameType.value)
        assertEquals(com.example.data.model.GameType.EMOJI_RIDDLE, viewModel.expandedGameType.value)

        // 2. 點擊 3 大橫條難度進入開局次選單大廳 (LOBBY)，不突襲直接開局
        for (diff in listOf(
            com.example.data.model.GameDifficulty.BEGINNER,
            com.example.data.model.GameDifficulty.INTERMEDIATE,
            com.example.data.model.GameDifficulty.ADVANCED
        )) {
            viewModel.selectDifficultyAndStart(diff)
            assertEquals(com.example.ui.viewmodel.ScreenState.EMOJI_RIDDLE_GAME, viewModel.currentScreen.value)
            assertEquals(com.example.game.emojiriddle.EmojiRiddleStatus.LOBBY, viewModel.emojiRiddleStatus.value)
            assertEquals(diff, viewModel.emojiRiddleQuestionDifficulty.value)
        }

        // 3. 在次選單大廳切換至限時衝榜模式（5分鐘）並點擊「開始遊戲」正式開局，驗證視窗切換防偷看暫停保護
        viewModel.switchEmojiRiddlePlayMode(com.example.game.emojiriddle.EmojiRiddlePlayMode.TIMED_CHALLENGE)
        assertEquals(com.example.game.emojiriddle.EmojiRiddlePlayMode.TIMED_CHALLENGE, viewModel.emojiRiddleMode.value)
        viewModel.selectEmojiRiddleDuration(com.example.game.emojiriddle.EmojiRiddleDuration.FIVE_MIN)
        assertEquals(com.example.data.model.GameDifficulty.INTERMEDIATE, viewModel.leaderboardDifficulty.value)
        assertEquals(com.example.game.emojiriddle.EmojiRiddleStatus.LOBBY, viewModel.emojiRiddleStatus.value)

        viewModel.launchEmojiRiddleFromLobby()
        assertEquals(com.example.game.emojiriddle.EmojiRiddleStatus.PLAYING, viewModel.emojiRiddleStatus.value)

        viewModel.onEmojiRiddleWindowPaused()
        assertEquals(com.example.game.emojiriddle.EmojiRiddleStatus.PAUSED_WINDOW, viewModel.emojiRiddleStatus.value)
        viewModel.resumeEmojiRiddleFromPause()
        assertEquals(com.example.game.emojiriddle.EmojiRiddleStatus.PLAYING, viewModel.emojiRiddleStatus.value)

        // 驗證可從遊玩畫面平滑退回次選單大廳
        viewModel.returnToEmojiRiddleLobby()
        assertEquals(com.example.game.emojiriddle.EmojiRiddleStatus.LOBBY, viewModel.emojiRiddleStatus.value)

        // 4. R1 排行榜 3 分頁保護（即便先前選過 EPIC 難度，切到 EMOJI_RIDDLE 亦自動收斂至 BEGINNER=3分鐘榜）
        viewModel.setLeaderboardDifficultyFilter(com.example.data.model.GameDifficulty.EPIC)
        viewModel.setLeaderboardGame(com.example.data.model.GameType.EMOJI_RIDDLE)
        assertEquals(com.example.data.model.GameDifficulty.BEGINNER, viewModel.leaderboardDifficulty.value)
    }
}
