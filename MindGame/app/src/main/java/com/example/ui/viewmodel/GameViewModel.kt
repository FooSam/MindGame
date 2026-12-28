package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ad.AdManager
import com.example.audio.SoundManager
import com.example.data.db.AppDatabase
import com.example.data.db.ScoreRecord
import com.example.data.db.ScoreRepository
import com.example.data.model.AppLanguage
import com.example.data.model.GameCategory
import com.example.data.model.GameDifficulty
import com.example.data.model.GameType
import com.example.data.model.QuestionAnswer
import com.example.data.model.Country
import com.example.data.model.GlobalLeaderboardResponse
import com.example.data.model.GlobalScoreEntry
import com.example.data.model.HotGameEntry
import com.example.data.repository.GlobalLeaderboardRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

import com.example.game.catsudoku.CatCell
import com.example.game.catsudoku.CatCellState
import com.example.game.catsudoku.CatSudokuGenerator
import com.example.game.catsudoku.CatSudokuPuzzle
import com.example.game.sudoku.SudokuConfig
import com.example.game.sudoku.SudokuGenerator
import com.example.game.sudoku.SudokuMove
import com.example.data.model.TurtleSoupPuzzle
import com.example.data.model.TurtleSoupRecord
import com.example.data.model.TurtleSoupSaveData
import com.example.game.turtlesoup.TurtleSoupRepository
import com.example.ui.screens.turtlesoup.TurtleSoupPlayState

import com.example.data.model.WheelDifficultyConfig

import com.example.game.whack.AvatarCatalog
import com.example.game.whack.AvatarExpression
import com.example.game.whack.AvatarType
import com.example.game.whack.CharacterAvatar
import com.example.game.whack.WhackDifficultyConfig
import com.example.game.whack.WhackHoleState
import com.example.game.stroop.StroopGenerator
import com.example.game.stroop.StroopOption
import com.example.game.stroop.StroopQuestion
import com.example.game.cattrap.CatBreed
import com.example.game.cattrap.CatEmotion
import com.example.game.cattrap.CatTrapGame
import com.example.game.cattrap.CatTrapGameStatus
import com.example.game.cattrap.CatTrapLevels
import com.example.game.cattrap.CatTrapMode
import com.example.game.cattrap.CatTrapTool
import com.example.game.cattrap.HexCellType
import com.example.game.cattrap.HexCoord
import com.example.game.emojiriddle.AnswerSlot
import com.example.game.emojiriddle.EmojiRiddleCategory
import com.example.game.emojiriddle.EmojiRiddleDuration
import com.example.game.emojiriddle.EmojiRiddleGame
import com.example.game.emojiriddle.EmojiRiddleItem
import com.example.game.emojiriddle.EmojiRiddlePlayMode
import com.example.game.emojiriddle.EmojiRiddleRepository
import com.example.game.emojiriddle.EmojiRiddleShareHelper
import com.example.game.emojiriddle.EmojiRiddleStatus
import com.example.game.emojiriddle.EmojiRiddleTool
import com.example.game.emojiriddle.KeycapTile
import com.example.game.emojiriddle.SolvedRiddleHistoryItem
import com.example.game.emojiriddle.calculateEmojiRiddleStars

enum class ScreenState {
    HOME,
    CATEGORY_DETAIL,
    FOCUS_GAME,
    FOCUS_TRAIN_GAME,
    SPEED_MATCH_GAME,
    SUDOKU_GAME,
    CAT_SUDOKU_GAME,
    TURTLE_SOUP_GAME,
    AVATAR_WHACK_GAME,
    STROOP_EFFECT_GAME,
    CASUAL_CATEGORY,
    BLOCK_PUZZLE_GAME,
    FRUIT_MASTER_GAME,
    GLASS_PUZZLE_CUBE_GAME,
    PINBALL_FLIPPER_GAME,
    NIGHT_MARKET_PINBALL_GAME,
    BRAIN_IN_TROUBLE_GAME,
    LASER_MAZE_GAME,
    CAT_TRAP_GAME,
    EMOJI_RIDDLE_GAME
}

enum class GameStatus {
    IDLE,
    PLAYING,
    COMPLETED
}

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs: SharedPreferences = application.getSharedPreferences("mindgame_prefs", Context.MODE_PRIVATE)
    private val settingsStore: com.example.data.repository.PlayerSettingsStore =
        com.example.data.repository.PlayerSettingsStore(prefs)

    private val repository: ScoreRepository = ScoreRepository(
        AppDatabase.getDatabase(application).scoreDao()
    )

    // Global Settings
    private val _language = MutableStateFlow(settingsStore.loadLanguage())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _appTheme = MutableStateFlow(settingsStore.loadTheme())
    val appTheme: StateFlow<com.example.ui.theme.AppThemeStyle> = _appTheme.asStateFlow()

    private val _playerName = MutableStateFlow(settingsStore.loadPlayerName())
    val playerName: StateFlow<String> = _playerName.asStateFlow()

    private val _playerId = MutableStateFlow(settingsStore.loadOrCreatePlayerId())
    val playerId: StateFlow<String> = _playerId.asStateFlow()

    private val _selectedCountry = MutableStateFlow(settingsStore.loadCountry())
    val selectedCountry: StateFlow<Country> = _selectedCountry.asStateFlow()

    private val _isFullScreenEnabled = MutableStateFlow(settingsStore.loadFullScreen())
    val isFullScreenEnabled: StateFlow<Boolean> = _isFullScreenEnabled.asStateFlow()

    // Navigation
    private val _currentScreen = MutableStateFlow(ScreenState.HOME)
    val currentScreen: StateFlow<ScreenState> = _currentScreen.asStateFlow()

    private val _selectedCategory = MutableStateFlow(GameCategory.TEST)
    val selectedCategory: StateFlow<GameCategory> = _selectedCategory.asStateFlow()

    private val _selectedGameType = MutableStateFlow(GameType.FOCUS_TEST)
    val selectedGameType: StateFlow<GameType> = _selectedGameType.asStateFlow()

    private val _expandedGameType = MutableStateFlow<GameType?>(null)
    val expandedGameType: StateFlow<GameType?> = _expandedGameType.asStateFlow()

    private val _selectedDifficulty = MutableStateFlow(GameDifficulty.BEGINNER)
    val selectedDifficulty: StateFlow<GameDifficulty> = _selectedDifficulty.asStateFlow()

    private val _leaderboardDifficulty = MutableStateFlow(GameDifficulty.BEGINNER)
    val leaderboardDifficulty: StateFlow<GameDifficulty> = _leaderboardDifficulty.asStateFlow()

    // 新遊戲探索與 NEW 角標狀態管理
    val newGameTypes: Set<GameType> = setOf(
        GameType.EMOJI_RIDDLE,
        GameType.GLASS_PUZZLE_CUBE,
        GameType.STROOP_EFFECT,
        GameType.AVATAR_WHACK
    )

    private val _viewedGames = MutableStateFlow<Set<String>>(
        prefs.getStringSet("pref_viewed_game_keys", emptySet())?.toSet() ?: emptySet()
    )
    val viewedGames: StateFlow<Set<String>> = _viewedGames.asStateFlow()

    // Focus Game State (Schulte Grid)
    private val _gameStatus = MutableStateFlow(GameStatus.IDLE)
    val gameStatus: StateFlow<GameStatus> = _gameStatus.asStateFlow()

    private val _gridNumbers = MutableStateFlow<List<Int>>(emptyList())
    val gridNumbers: StateFlow<List<Int>> = _gridNumbers.asStateFlow()

    private val _currentTarget = MutableStateFlow(1)
    val currentTarget: StateFlow<Int> = _currentTarget.asStateFlow()

    private val _clearedIndices = MutableStateFlow<Set<Int>>(emptySet())
    val clearedIndices: StateFlow<Set<Int>> = _clearedIndices.asStateFlow()

    private val _elapsedTimeMillis = MutableStateFlow(0L)
    val elapsedTimeMillis: StateFlow<Long> = _elapsedTimeMillis.asStateFlow()

    private val _wrongTapIndex = MutableStateFlow<Int?>(null)
    val wrongTapIndex: StateFlow<Int?> = _wrongTapIndex.asStateFlow()

    private val _lastCompletedTimeMillis = MutableStateFlow<Long?>(null)
    val lastCompletedTimeMillis: StateFlow<Long?> = _lastCompletedTimeMillis.asStateFlow()

    // Focus Train (Dynamic Schulte Wheel) State
    private val _focusTrainStatus = MutableStateFlow(GameStatus.IDLE)
    val focusTrainStatus: StateFlow<GameStatus> = _focusTrainStatus.asStateFlow()

    private val _focusTrainConfig = MutableStateFlow(WheelDifficultyConfig.getConfig(GameDifficulty.BEGINNER))
    val focusTrainConfig: StateFlow<WheelDifficultyConfig> = _focusTrainConfig.asStateFlow()

    private val _focusTrainNumbers = MutableStateFlow<List<Int>>(emptyList())
    val focusTrainNumbers: StateFlow<List<Int>> = _focusTrainNumbers.asStateFlow()

    private val _focusTrainTarget = MutableStateFlow(1)
    val focusTrainTarget: StateFlow<Int> = _focusTrainTarget.asStateFlow()

    private val _focusTrainClearedIndices = MutableStateFlow<Set<Int>>(emptySet())
    val focusTrainClearedIndices: StateFlow<Set<Int>> = _focusTrainClearedIndices.asStateFlow()

    private val _focusTrainElapsedTimeMillis = MutableStateFlow(0L)
    val focusTrainElapsedTimeMillis: StateFlow<Long> = _focusTrainElapsedTimeMillis.asStateFlow()

    private val _focusTrainWrongTapIndex = MutableStateFlow<Int?>(null)
    val focusTrainWrongTapIndex: StateFlow<Int?> = _focusTrainWrongTapIndex.asStateFlow()

    private val _focusTrainWrongCount = MutableStateFlow(0)
    val focusTrainWrongCount: StateFlow<Int> = _focusTrainWrongCount.asStateFlow()

    private val _focusTrainLastCompletedTimeMillis = MutableStateFlow<Long?>(null)
    val focusTrainLastCompletedTimeMillis: StateFlow<Long?> = _focusTrainLastCompletedTimeMillis.asStateFlow()

    // Speed Match Game State
    private val _speedMatchStatus = MutableStateFlow(GameStatus.IDLE)
    val speedMatchStatus: StateFlow<GameStatus> = _speedMatchStatus.asStateFlow()

    private val _speedMatchGrid = MutableStateFlow<List<Int>>(emptyList())
    val speedMatchGrid: StateFlow<List<Int>> = _speedMatchGrid.asStateFlow()

    private val _selectedMatchCellIndex = MutableStateFlow<Int?>(null)
    val selectedMatchCellIndex: StateFlow<Int?> = _selectedMatchCellIndex.asStateFlow()

    private val _correctRounds = MutableStateFlow(0)
    val correctRounds: StateFlow<Int> = _correctRounds.asStateFlow()

    private val _wrongTaps = MutableStateFlow(0)
    val wrongTaps: StateFlow<Int> = _wrongTaps.asStateFlow()

    private val _speedMatchRemainingMs = MutableStateFlow(60_000L)
    val speedMatchRemainingMs: StateFlow<Long> = _speedMatchRemainingMs.asStateFlow()

    private val _isWrongFlash = MutableStateFlow(false)
    val isWrongFlash: StateFlow<Boolean> = _isWrongFlash.asStateFlow()

    // Sudoku Game State
    private val _sudokuStatus = MutableStateFlow(GameStatus.IDLE)
    val sudokuStatus: StateFlow<GameStatus> = _sudokuStatus.asStateFlow()

    private val _sudokuInitialBoard = MutableStateFlow<List<String>>(emptyList())
    val sudokuInitialBoard: StateFlow<List<String>> = _sudokuInitialBoard.asStateFlow()

    private val _sudokuSolutionBoard = MutableStateFlow<List<String>>(emptyList())
    val sudokuSolutionBoard: StateFlow<List<String>> = _sudokuSolutionBoard.asStateFlow()

    private val _sudokuPlayerBoard = MutableStateFlow<List<String>>(emptyList())
    val sudokuPlayerBoard: StateFlow<List<String>> = _sudokuPlayerBoard.asStateFlow()

    private val _sudokuNotesBoard = MutableStateFlow<Map<Int, Set<String>>>(emptyMap())
    val sudokuNotesBoard: StateFlow<Map<Int, Set<String>>> = _sudokuNotesBoard.asStateFlow()

    private val _sudokuConfig = MutableStateFlow<SudokuConfig?>(null)
    val sudokuConfig: StateFlow<SudokuConfig?> = _sudokuConfig.asStateFlow()

    private val _selectedSudokuCellIndex = MutableStateFlow<Int?>(null)
    val selectedSudokuCellIndex: StateFlow<Int?> = _selectedSudokuCellIndex.asStateFlow()

    private val _isPencilMode = MutableStateFlow(false)
    val isPencilMode: StateFlow<Boolean> = _isPencilMode.asStateFlow()

    private val _sudokuFreeHintsRemaining = MutableStateFlow(1)
    val sudokuFreeHintsRemaining: StateFlow<Int> = _sudokuFreeHintsRemaining.asStateFlow()

    private val _sudokuShowAdHintDialog = MutableStateFlow(false)
    val sudokuShowAdHintDialog: StateFlow<Boolean> = _sudokuShowAdHintDialog.asStateFlow()

    private val _sudokuWrongCount = MutableStateFlow(0)
    val sudokuWrongCount: StateFlow<Int> = _sudokuWrongCount.asStateFlow()

    private val _sudokuElapsedTimeMillis = MutableStateFlow(0L)
    val sudokuElapsedTimeMillis: StateFlow<Long> = _sudokuElapsedTimeMillis.asStateFlow()

    private val _sudokuMoveHistory = MutableStateFlow<List<SudokuMove>>(emptyList())

    // Cat Sudoku Game State
    private val _catSudokuStatus = MutableStateFlow(GameStatus.IDLE)
    val catSudokuStatus: StateFlow<GameStatus> = _catSudokuStatus.asStateFlow()

    private val _catSudokuSize = MutableStateFlow(4)
    val catSudokuSize: StateFlow<Int> = _catSudokuSize.asStateFlow()

    private val _catSudokuGrid = MutableStateFlow<List<CatCell>>(emptyList())
    val catSudokuGrid: StateFlow<List<CatCell>> = _catSudokuGrid.asStateFlow()

    private val _catSudokuElapsedTimeMillis = MutableStateFlow(0L)
    val catSudokuElapsedTimeMillis: StateFlow<Long> = _catSudokuElapsedTimeMillis.asStateFlow()

    private val _catSudokuWrongCount = MutableStateFlow(0)
    val catSudokuWrongCount: StateFlow<Int> = _catSudokuWrongCount.asStateFlow()

    private val _catSudokuHistory = MutableStateFlow<List<List<CatCell>>>(emptyList())
    private val _catSudokuCurrentPuzzle = MutableStateFlow<CatSudokuPuzzle?>(null)

    private val _catSudokuFreeHintsRemaining = MutableStateFlow(1)
    val catSudokuFreeHintsRemaining: StateFlow<Int> = _catSudokuFreeHintsRemaining.asStateFlow()

    private val _catSudokuShowAdHintDialog = MutableStateFlow(false)
    val catSudokuShowAdHintDialog: StateFlow<Boolean> = _catSudokuShowAdHintDialog.asStateFlow()

    // Turtle Soup Game State
    private val _turtleSoupPuzzles = MutableStateFlow<List<TurtleSoupPuzzle>>(emptyList())
    val turtleSoupPuzzles: StateFlow<List<TurtleSoupPuzzle>> = _turtleSoupPuzzles.asStateFlow()

    private val _turtleSoupCurrentPuzzle = MutableStateFlow<TurtleSoupPuzzle?>(null)
    val turtleSoupCurrentPuzzle: StateFlow<TurtleSoupPuzzle?> = _turtleSoupCurrentPuzzle.asStateFlow()

    private val _turtleSoupPlayState = MutableStateFlow(TurtleSoupPlayState.PUZZLE_SELECT)
    val turtleSoupPlayState: StateFlow<TurtleSoupPlayState> = _turtleSoupPlayState.asStateFlow()

    private val _turtleSoupUnlockedQuestions = MutableStateFlow<Set<Int>>(emptySet())
    val turtleSoupUnlockedQuestions: StateFlow<Set<Int>> = _turtleSoupUnlockedQuestions.asStateFlow()

    private val _turtleSoupQueryLogs = MutableStateFlow<List<com.example.data.model.InvestigationQueryLog>>(emptyList())
    val turtleSoupQueryLogs: StateFlow<List<com.example.data.model.InvestigationQueryLog>> = _turtleSoupQueryLogs.asStateFlow()

    private val _turtleSoupSelectedDimensions = MutableStateFlow<Map<String, String>>(emptyMap())
    val turtleSoupSelectedDimensions: StateFlow<Map<String, String>> = _turtleSoupSelectedDimensions.asStateFlow()

    private val _turtleSoupDiscoveredCoreCount = MutableStateFlow(0)
    val turtleSoupDiscoveredCoreCount: StateFlow<Int> = _turtleSoupDiscoveredCoreCount.asStateFlow()

    private val _turtleSoupShowAdDialog = MutableStateFlow(false)
    val turtleSoupShowAdDialog: StateFlow<Boolean> = _turtleSoupShowAdDialog.asStateFlow()

    private val _turtleSoupSelectedSlots = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val turtleSoupSelectedSlots: StateFlow<Map<Int, Int>> = _turtleSoupSelectedSlots.asStateFlow()

    private val _turtleSoupRemainingChances = MutableStateFlow(4)
    val turtleSoupRemainingChances: StateFlow<Int> = _turtleSoupRemainingChances.asStateFlow()

    private val _turtleSoupUsedChances = MutableStateFlow(0)
    val turtleSoupUsedChances: StateFlow<Int> = _turtleSoupUsedChances.asStateFlow()

    private val _turtleSoupElapsedSeconds = MutableStateFlow(0L)
    val turtleSoupElapsedSeconds: StateFlow<Long> = _turtleSoupElapsedSeconds.asStateFlow()

    private val _turtleSoupIsDeductionError = MutableStateFlow(false)
    val turtleSoupIsDeductionError: StateFlow<Boolean> = _turtleSoupIsDeductionError.asStateFlow()

    private val _turtleSoupFinalScore = MutableStateFlow(0)
    val turtleSoupFinalScore: StateFlow<Int> = _turtleSoupFinalScore.asStateFlow()

    private val _turtleSoupFinalStars = MutableStateFlow(0)
    val turtleSoupFinalStars: StateFlow<Int> = _turtleSoupFinalStars.asStateFlow()

    private val _turtleSoupUsedAdReward = MutableStateFlow(false)
    val turtleSoupUsedAdReward: StateFlow<Boolean> = _turtleSoupUsedAdReward.asStateFlow()

    private val _turtleSoupSaveData = MutableStateFlow(TurtleSoupSaveData())
    val turtleSoupSaveData: StateFlow<TurtleSoupSaveData> = _turtleSoupSaveData.asStateFlow()

    // Avatar Whack Game State
    private val _whackStatus = MutableStateFlow(GameStatus.IDLE)
    val whackStatus: StateFlow<GameStatus> = _whackStatus.asStateFlow()

    private val _whackConfig = MutableStateFlow(WhackDifficultyConfig.getConfig(GameDifficulty.BEGINNER))
    val whackConfig: StateFlow<WhackDifficultyConfig> = _whackConfig.asStateFlow()

    private val _whackHoles = MutableStateFlow<List<WhackHoleState>>(emptyList())
    val whackHoles: StateFlow<List<WhackHoleState>> = _whackHoles.asStateFlow()

    private val _whackScore = MutableStateFlow(0)
    val whackScore: StateFlow<Int> = _whackScore.asStateFlow()

    private val _whackCombo = MutableStateFlow(0)
    val whackCombo: StateFlow<Int> = _whackCombo.asStateFlow()

    private val _whackMaxCombo = MutableStateFlow(0)
    val whackMaxCombo: StateFlow<Int> = _whackMaxCombo.asStateFlow()

    private val _whackHits = MutableStateFlow(0)
    val whackHits: StateFlow<Int> = _whackHits.asStateFlow()

    private val _whackMisses = MutableStateFlow(0)
    val whackMisses: StateFlow<Int> = _whackMisses.asStateFlow()

    private val _whackBombHits = MutableStateFlow(0)
    val whackBombHits: StateFlow<Int> = _whackBombHits.asStateFlow()

    private val _whackRemainingMs = MutableStateFlow(45_000L)
    val whackRemainingMs: StateFlow<Long> = _whackRemainingMs.asStateFlow()

    private val _whackLastCompletedScore = MutableStateFlow<Int?>(null)
    val whackLastCompletedScore: StateFlow<Int?> = _whackLastCompletedScore.asStateFlow()

    // Stroop Effect Game State
    private val _stroopStatus = MutableStateFlow(GameStatus.IDLE)
    val stroopStatus: StateFlow<GameStatus> = _stroopStatus.asStateFlow()

    private val _stroopRoundInstruction = MutableStateFlow<com.example.game.stroop.StroopInstruction?>(null)
    val stroopRoundInstruction: StateFlow<com.example.game.stroop.StroopInstruction?> = _stroopRoundInstruction.asStateFlow()

    private val _stroopCurrentQuestion = MutableStateFlow<StroopQuestion?>(null)
    val stroopCurrentQuestion: StateFlow<StroopQuestion?> = _stroopCurrentQuestion.asStateFlow()

    private val _stroopScore = MutableStateFlow(0)
    val stroopScore: StateFlow<Int> = _stroopScore.asStateFlow()

    private val _stroopCombo = MutableStateFlow(0)
    val stroopCombo: StateFlow<Int> = _stroopCombo.asStateFlow()

    private val _stroopMaxCombo = MutableStateFlow(0)
    val stroopMaxCombo: StateFlow<Int> = _stroopMaxCombo.asStateFlow()

    private val _stroopCorrectCount = MutableStateFlow(0)
    val stroopCorrectCount: StateFlow<Int> = _stroopCorrectCount.asStateFlow()

    private val _stroopWrongCount = MutableStateFlow(0)
    val stroopWrongCount: StateFlow<Int> = _stroopWrongCount.asStateFlow()

    private val _stroopRemainingGameTimeMs = MutableStateFlow(45_000L)
    val stroopRemainingGameTimeMs: StateFlow<Long> = _stroopRemainingGameTimeMs.asStateFlow()

    private val _stroopQuestionRemainingMs = MutableStateFlow(3_000L)
    val stroopQuestionRemainingMs: StateFlow<Long> = _stroopQuestionRemainingMs.asStateFlow()

    private val _stroopQuestionTimeProgress = MutableStateFlow(1f)
    val stroopQuestionTimeProgress: StateFlow<Float> = _stroopQuestionTimeProgress.asStateFlow()

    private val _stroopIsWrongFlash = MutableStateFlow(false)
    val stroopIsWrongFlash: StateFlow<Boolean> = _stroopIsWrongFlash.asStateFlow()

    private val _stroopLastCompletedScore = MutableStateFlow<Int?>(null)
    val stroopLastCompletedScore: StateFlow<Int?> = _stroopLastCompletedScore.asStateFlow()

    private val globalRepository = GlobalLeaderboardRepository()

    private val _leaderboardList = MutableStateFlow<List<ScoreRecord>>(emptyList())
    val leaderboardList: StateFlow<List<ScoreRecord>> = _leaderboardList.asStateFlow()

    private val _globalLeaderboardList = MutableStateFlow<List<GlobalScoreEntry>>(emptyList())
    val globalLeaderboardList: StateFlow<List<GlobalScoreEntry>> = _globalLeaderboardList.asStateFlow()

    private val _myGlobalRankEntry = MutableStateFlow<GlobalScoreEntry?>(null)
    val myGlobalRankEntry: StateFlow<GlobalScoreEntry?> = _myGlobalRankEntry.asStateFlow()

    private val _isFetchingGlobalLeaderboard = MutableStateFlow(false)
    val isFetchingGlobalLeaderboard: StateFlow<Boolean> = _isFetchingGlobalLeaderboard.asStateFlow()

    private val _isUploadingGlobalScore = MutableStateFlow(false)
    val isUploadingGlobalScore: StateFlow<Boolean> = _isUploadingGlobalScore.asStateFlow()

    private val _isSyncingAllGlobalScores = MutableStateFlow(false)
    val isSyncingAllGlobalScores: StateFlow<Boolean> = _isSyncingAllGlobalScores.asStateFlow()

    private val _globalSyncProgress = MutableStateFlow<String?>(null)
    val globalSyncProgress: StateFlow<String?> = _globalSyncProgress.asStateFlow()

    private val _globalUploadMessage = MutableStateFlow<String?>(null)
    val globalUploadMessage: StateFlow<String?> = _globalUploadMessage.asStateFlow()

    private val _showLeaderboardDialog = MutableStateFlow(false)
    val showLeaderboardDialog: StateFlow<Boolean> = _showLeaderboardDialog.asStateFlow()

    private val _leaderboardInitialTab = MutableStateFlow(com.example.ui.components.LeaderboardMainTab.RECORDS)
    val leaderboardInitialTab: StateFlow<com.example.ui.components.LeaderboardMainTab> = _leaderboardInitialTab.asStateFlow()

    private val _showNameDialog = MutableStateFlow(false)
    val showNameDialog: StateFlow<Boolean> = _showNameDialog.asStateFlow()

    private val _showSettingsDialog = MutableStateFlow(false)
    val showSettingsDialog: StateFlow<Boolean> = _showSettingsDialog.asStateFlow()

    private val _isSfxEnabled = MutableStateFlow(prefs.getBoolean("pref_sfx", true))
    val isSfxEnabled: StateFlow<Boolean> = _isSfxEnabled.asStateFlow()

    private val _isBgmEnabled = MutableStateFlow(prefs.getBoolean("pref_bgm", false))
    val isBgmEnabled: StateFlow<Boolean> = _isBgmEnabled.asStateFlow()

    fun getCurrentMonth(): String {
        return SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
    }

    private val _userFavorites = MutableStateFlow<List<GameType>>(
        prefs.getString("pref_user_favorite_games", "")?.split(",")?.filter { it.isNotBlank() }?.map { GameType.fromKey(it) } ?: emptyList()
    )
    val userFavorites: StateFlow<List<GameType>> = _userFavorites.asStateFlow()

    private val _lastVotedMonth = MutableStateFlow<String?>(
        prefs.getString("pref_last_voted_month", null)
    )
    val lastVotedMonth: StateFlow<String?> = _lastVotedMonth.asStateFlow()

    private val _hasVotedThisMonth = MutableStateFlow(
        prefs.getString("pref_last_voted_month", null) == getCurrentMonth() && _userFavorites.value.size == 3
    )
    val hasVotedThisMonth: StateFlow<Boolean> = _hasVotedThisMonth.asStateFlow()

    private val _hotGamesList = MutableStateFlow<List<HotGameEntry>>(emptyList())
    val hotGamesList: StateFlow<List<HotGameEntry>> = _hotGamesList.asStateFlow()

    private val _totalVotersCount = MutableStateFlow(0)
    val totalVotersCount: StateFlow<Int> = _totalVotersCount.asStateFlow()

    private val _isFetchingHotGames = MutableStateFlow(false)
    val isFetchingHotGames: StateFlow<Boolean> = _isFetchingHotGames.asStateFlow()

    private val _isSubmittingVotes = MutableStateFlow(false)
    val isSubmittingVotes: StateFlow<Boolean> = _isSubmittingVotes.asStateFlow()

    private val _showFavoriteVoteDialog = MutableStateFlow(false)
    val showFavoriteVoteDialog: StateFlow<Boolean> = _showFavoriteVoteDialog.asStateFlow()

    private var timerJob: Job? = null
    private var focusTrainTimerJob: Job? = null
    private var speedMatchTimerJob: Job? = null
    private var sudokuTimerJob: Job? = null
    private var catSudokuTimerJob: Job? = null
    private var turtleSoupTimerJob: Job? = null
    private var whackTimerJob: Job? = null
    private var whackLoopJob: Job? = null
    private var stroopGameTimerJob: Job? = null
    private var stroopQuestionTimerJob: Job? = null
    private var emojiRiddleTimerJob: Job? = null
    private var leaderboardJob: Job? = null

    init {
        SoundManager.isSfxEnabled = _isSfxEnabled.value
        SoundManager.setBgmState(_isBgmEnabled.value)
        setupInitialGrid(GameDifficulty.BEGINNER)
        setupFocusTrainGame(GameDifficulty.BEGINNER)
        setupSpeedMatchInitialGrid(GameDifficulty.BEGINNER)
        setupAvatarWhackGame(GameDifficulty.BEGINNER)
        setupStroopGame(GameDifficulty.BEGINNER)
        loadTurtleSoupPuzzles()
        loadTurtleSoupSaveData()
        loadLeaderboard(_selectedCategory.value.key, _selectedGameType.value.key, GameDifficulty.BEGINNER.key)
        loadHotGames(getCurrentMonth())
    }

    fun setLanguage(lang: AppLanguage) {
        _language.value = lang
        settingsStore.saveLanguage(lang)
    }

    fun setThemeStyle(style: com.example.ui.theme.AppThemeStyle) {
        _appTheme.value = style
        settingsStore.saveTheme(style)
    }

    fun toggleFullScreen(enabled: Boolean) {
        _isFullScreenEnabled.value = enabled
        settingsStore.saveFullScreen(enabled)
    }

    fun toggleSfx(enabled: Boolean) {
        _isSfxEnabled.value = enabled
        SoundManager.isSfxEnabled = enabled
        settingsStore.saveSfxEnabled(enabled)
    }

    fun toggleBgm(enabled: Boolean) {
        _isBgmEnabled.value = enabled
        SoundManager.setBgmState(enabled)
        settingsStore.saveBgmEnabled(enabled)
    }

    fun openSettingsDialog() {
        _showSettingsDialog.value = true
    }

    fun closeSettingsDialog() {
        _showSettingsDialog.value = false
    }

    fun setPlayerName(name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            _playerName.value = trimmed
            settingsStore.savePlayerName(trimmed)
        }
    }

    fun stopAllActiveGames() {
        // 1. 舒爾特專注方格
        timerJob?.cancel()
        timerJob = null
        if (_gameStatus.value == GameStatus.PLAYING) {
            _gameStatus.value = GameStatus.IDLE
        }
        // 2. 專注力訓練
        focusTrainTimerJob?.cancel()
        focusTrainTimerJob = null
        if (_focusTrainStatus.value == GameStatus.PLAYING) {
            _focusTrainStatus.value = GameStatus.IDLE
        }
        // 3. 極速配對
        speedMatchTimerJob?.cancel()
        speedMatchTimerJob = null
        if (_speedMatchStatus.value == GameStatus.PLAYING) {
            _speedMatchStatus.value = GameStatus.IDLE
        }
        // 4. 數獨
        sudokuTimerJob?.cancel()
        sudokuTimerJob = null
        if (_sudokuStatus.value == GameStatus.PLAYING) {
            _sudokuStatus.value = GameStatus.IDLE
        }
        // 5. 貓咪數獨
        catSudokuTimerJob?.cancel()
        catSudokuTimerJob = null
        if (_catSudokuStatus.value == GameStatus.PLAYING) {
            _catSudokuStatus.value = GameStatus.IDLE
        }
        // 6. 海龜湯
        turtleSoupTimerJob?.cancel()
        turtleSoupTimerJob = null
        // 7. 萌寵打地鼠
        whackTimerJob?.cancel()
        whackTimerJob = null
        whackLoopJob?.cancel()
        whackLoopJob = null
        if (_whackStatus.value == GameStatus.PLAYING) {
            _whackStatus.value = GameStatus.IDLE
        }
        // 8. 斯特魯普效應
        stroopGameTimerJob?.cancel()
        stroopGameTimerJob = null
        stroopQuestionTimerJob?.cancel()
        stroopQuestionTimerJob = null
        if (_stroopStatus.value == GameStatus.PLAYING) {
            _stroopStatus.value = GameStatus.IDLE
        }
        // 9. Emoji 腦洞大猜謎
        emojiRiddleTimerJob?.cancel()
        emojiRiddleTimerJob = null
    }

    fun startNightMarketPinballGame() {
        markGameAsViewed(GameType.NIGHT_MARKET_PINBALL)
        SoundManager.onGameSwitched()
        _selectedCategory.value = GameCategory.CASUAL
        _selectedGameType.value = GameType.NIGHT_MARKET_PINBALL
        _selectedDifficulty.value = GameDifficulty.BEGINNER
        loadLeaderboard(GameCategory.CASUAL.key, GameType.NIGHT_MARKET_PINBALL.key, GameDifficulty.BEGINNER.key)
        _currentScreen.value = ScreenState.NIGHT_MARKET_PINBALL_GAME
    }

    fun navigateTo(screen: ScreenState) {
        if (screen in listOf(ScreenState.HOME, ScreenState.CATEGORY_DETAIL, ScreenState.CASUAL_CATEGORY)) {
            stopAllActiveGames()
        }
        _currentScreen.value = screen
    }

    fun selectCategory(category: GameCategory) {
        stopAllActiveGames()
        _selectedCategory.value = category
        _expandedGameType.value = null
        when (category) {
            GameCategory.DEDUCTION -> {
                _selectedGameType.value = GameType.TURTLE_SOUP
            }
            GameCategory.BRAIN -> {
                if (_selectedGameType.value != GameType.EMOJI_RIDDLE &&
                    _selectedGameType.value != GameType.CAT_TRAP &&
                    _selectedGameType.value != GameType.SUDOKU &&
                    _selectedGameType.value != GameType.CAT_SUDOKU &&
                    _selectedGameType.value != GameType.GLASS_PUZZLE_CUBE) {
                    _selectedGameType.value = GameType.EMOJI_RIDDLE
                }
            }
            GameCategory.TEST -> {
                if (_selectedGameType.value != GameType.FOCUS_TEST && 
                    _selectedGameType.value != GameType.FOCUS_TRAIN && 
                    _selectedGameType.value != GameType.SPEED_MATCH &&
                    _selectedGameType.value != GameType.AVATAR_WHACK &&
                    _selectedGameType.value != GameType.STROOP_EFFECT &&
                    _selectedGameType.value != GameType.PINBALL_FLIPPER &&
                    _selectedGameType.value != GameType.BRAIN_IN_TROUBLE) {
                    _selectedGameType.value = GameType.FOCUS_TEST
                }
            }
            GameCategory.CASUAL -> {
                _selectedGameType.value = GameType.NIGHT_MARKET_PINBALL
                _selectedDifficulty.value = GameDifficulty.BEGINNER
                loadLeaderboard(category.key, GameType.NIGHT_MARKET_PINBALL.key, GameDifficulty.BEGINNER.key)
                _currentScreen.value = ScreenState.CASUAL_CATEGORY
                return
            }
        }
        loadLeaderboard(category.key, _selectedGameType.value.key, _selectedDifficulty.value.key)
        _currentScreen.value = ScreenState.CATEGORY_DETAIL
    }

    private val _blockPuzzleBestScore = MutableStateFlow(prefs.getInt("pref_block_puzzle_best", 0))
    val blockPuzzleBestScore: StateFlow<Int> = _blockPuzzleBestScore.asStateFlow()

    fun startBlockPuzzleGame() {
        SoundManager.onGameSwitched()
        _currentScreen.value = ScreenState.BLOCK_PUZZLE_GAME
    }

    fun saveBlockPuzzleScore(score: Int) {
        if (score > _blockPuzzleBestScore.value) {
            _blockPuzzleBestScore.value = score
            prefs.edit().putInt("pref_block_puzzle_best", score).apply()
        }
        viewModelScope.launch {
            val record = com.example.data.db.ScoreRecord(
                playerName = _playerName.value,
                categoryKey = GameCategory.CASUAL.key,
                gameTypeKey = GameType.BLOCK_PUZZLE.key,
                difficultyKey = GameDifficulty.BEGINNER.key,
                score = score,
                timestamp = System.currentTimeMillis()
            )
            repository.insertScore(record)
            loadLeaderboard(GameCategory.CASUAL.key, GameType.BLOCK_PUZZLE.key, GameDifficulty.BEGINNER.key)
        }
    }

    // 水果切切樂三大模式最佳成績
    private val _fruitHeartbeatBestScore = MutableStateFlow(prefs.getInt("pref_fruit_heartbeat_best", 0))
    val fruitHeartbeatBestScore: StateFlow<Int> = _fruitHeartbeatBestScore.asStateFlow()

    private val _fruitBladeBombBestScore = MutableStateFlow(prefs.getInt("pref_fruit_blade_bomb_best", 0))
    val fruitBladeBombBestScore: StateFlow<Int> = _fruitBladeBombBestScore.asStateFlow()

    private val _fruitWorkshopBestScore = MutableStateFlow(prefs.getInt("pref_fruit_workshop_best", 0))
    val fruitWorkshopBestScore: StateFlow<Int> = _fruitWorkshopBestScore.asStateFlow()

    fun startFruitMasterGame() {
        SoundManager.onGameSwitched()
        _selectedCategory.value = GameCategory.CASUAL
        _selectedGameType.value = GameType.FRUIT_MASTER
        _currentScreen.value = ScreenState.FRUIT_MASTER_GAME
    }

    fun saveFruitMasterScore(mode: com.example.game.fruit.FruitGameMode, score: Int) {
        when (mode) {
            com.example.game.fruit.FruitGameMode.HEARTBEAT_SLICER -> {
                if (score > _fruitHeartbeatBestScore.value) {
                    _fruitHeartbeatBestScore.value = score
                    prefs.edit().putInt("pref_fruit_heartbeat_best", score).apply()
                }
            }
            com.example.game.fruit.FruitGameMode.BLADE_AND_BOMB -> {
                if (score > _fruitBladeBombBestScore.value) {
                    _fruitBladeBombBestScore.value = score
                    prefs.edit().putInt("pref_fruit_blade_bomb_best", score).apply()
                }
            }
            com.example.game.fruit.FruitGameMode.WORKSHOP -> {
                if (score > _fruitWorkshopBestScore.value) {
                    _fruitWorkshopBestScore.value = score
                    prefs.edit().putInt("pref_fruit_workshop_best", score).apply()
                }
            }
        }
        val diffKey = when (mode) {
            com.example.game.fruit.FruitGameMode.HEARTBEAT_SLICER -> GameDifficulty.BEGINNER.key
            com.example.game.fruit.FruitGameMode.BLADE_AND_BOMB -> GameDifficulty.INTERMEDIATE.key
            com.example.game.fruit.FruitGameMode.WORKSHOP -> GameDifficulty.ADVANCED.key
        }
        viewModelScope.launch {
            val record = com.example.data.db.ScoreRecord(
                playerName = _playerName.value,
                categoryKey = GameCategory.CASUAL.key,
                gameTypeKey = GameType.FRUIT_MASTER.key,
                difficultyKey = diffKey,
                score = score,
                timestamp = System.currentTimeMillis()
            )
            repository.insertScore(record)
            loadLeaderboard(GameCategory.CASUAL.key, GameType.FRUIT_MASTER.key, diffKey)
        }
    }

    fun isGameNew(gameType: GameType): Boolean {
        return newGameTypes.contains(gameType) && !_viewedGames.value.contains(gameType.key)
    }

    fun isCategoryHasNew(category: GameCategory): Boolean {
        return when (category) {
            GameCategory.BRAIN -> isGameNew(GameType.EMOJI_RIDDLE) || isGameNew(GameType.GLASS_PUZZLE_CUBE)
            GameCategory.TEST -> isGameNew(GameType.STROOP_EFFECT) || isGameNew(GameType.AVATAR_WHACK)
            else -> false
        }
    }

    fun markGameAsViewed(gameType: GameType) {
        if (newGameTypes.contains(gameType) && !_viewedGames.value.contains(gameType.key)) {
            val updated = _viewedGames.value + gameType.key
            _viewedGames.value = updated
            prefs.edit().putStringSet("pref_viewed_game_keys", updated).apply()
        }
    }

    fun openFeaturedGameDirectly(gameType: GameType = GameType.GLASS_PUZZLE_CUBE) {
        markGameAsViewed(gameType)
        SoundManager.onGameSwitched()
        _expandedGameType.value = gameType
        val cat = gameType.category
        _selectedCategory.value = cat
        _selectedGameType.value = gameType
        loadLeaderboard(cat.key, gameType.key, _selectedDifficulty.value.key)
        _currentScreen.value = ScreenState.CATEGORY_DETAIL
    }


    fun toggleGameTypeExpanded(gameType: GameType) {
        if (_expandedGameType.value == gameType) {
            _expandedGameType.value = null
        } else {
            selectGameType(gameType)
        }
    }

    fun selectGameType(gameType: GameType) {
        markGameAsViewed(gameType)
        _selectedGameType.value = gameType
        _expandedGameType.value = gameType
        loadLeaderboard(_selectedCategory.value.key, gameType.key, _selectedDifficulty.value.key)
    }

    fun selectDifficultyAndStart(difficulty: GameDifficulty) {
        _selectedDifficulty.value = difficulty
        loadLeaderboard(_selectedCategory.value.key, _selectedGameType.value.key, difficulty.key)
        SoundManager.onGameSwitched()

        if (_selectedGameType.value == GameType.TURTLE_SOUP) {
            setupTurtleSoupGame(difficulty)
            _currentScreen.value = ScreenState.TURTLE_SOUP_GAME
        } else if (_selectedGameType.value == GameType.SPEED_MATCH) {
            setupSpeedMatchInitialGrid(difficulty)
            _currentScreen.value = ScreenState.SPEED_MATCH_GAME
        } else if (_selectedGameType.value == GameType.FOCUS_TRAIN) {
            setupFocusTrainGame(difficulty)
            _currentScreen.value = ScreenState.FOCUS_TRAIN_GAME
        } else if (_selectedGameType.value == GameType.SUDOKU) {
            setupSudokuGame(difficulty)
            _currentScreen.value = ScreenState.SUDOKU_GAME
        } else if (_selectedGameType.value == GameType.CAT_SUDOKU) {
            setupCatSudokuGame(difficulty)
            _currentScreen.value = ScreenState.CAT_SUDOKU_GAME
        } else if (_selectedGameType.value == GameType.AVATAR_WHACK) {
            setupAvatarWhackGame(difficulty)
            _currentScreen.value = ScreenState.AVATAR_WHACK_GAME
        } else if (_selectedGameType.value == GameType.STROOP_EFFECT) {
            setupStroopGame(difficulty)
            _currentScreen.value = ScreenState.STROOP_EFFECT_GAME
        } else if (_selectedGameType.value == GameType.GLASS_PUZZLE_CUBE) {
            startGlassPuzzleCubeGame(difficulty)
        } else if (_selectedGameType.value == GameType.PINBALL_FLIPPER) {
            _currentScreen.value = ScreenState.PINBALL_FLIPPER_GAME
        } else if (_selectedGameType.value == GameType.NIGHT_MARKET_PINBALL) {
            _currentScreen.value = ScreenState.NIGHT_MARKET_PINBALL_GAME
        } else if (_selectedGameType.value == GameType.BRAIN_IN_TROUBLE) {
            _currentScreen.value = ScreenState.BRAIN_IN_TROUBLE_GAME
        } else if (_selectedGameType.value == GameType.LASER_MAZE) {
            _currentScreen.value = ScreenState.LASER_MAZE_GAME
        } else if (_selectedGameType.value == GameType.CAT_TRAP) {
            val mode = when (difficulty) {
                GameDifficulty.BEGINNER -> CatTrapMode.LevelMode(1)
                GameDifficulty.INTERMEDIATE -> CatTrapMode.LevelMode(21)
                GameDifficulty.ADVANCED -> CatTrapMode.LevelMode(41)
                else -> CatTrapMode.RandomMode(pondCount = 10)
            }
            startCatTrapGame(mode)
        } else if (_selectedGameType.value == GameType.EMOJI_RIDDLE) {
            startEmojiRiddleGame(initialQuestionDifficulty = difficulty)
        } else {
            setupInitialGrid(difficulty)
            _currentScreen.value = ScreenState.FOCUS_GAME
        }
    }

    fun saveLaserMazeScore(timeMillis: Long) {
        viewModelScope.launch {
            val record = ScoreRecord(
                playerName = _playerName.value,
                categoryKey = GameCategory.DEDUCTION.key,
                gameTypeKey = GameType.LASER_MAZE.key,
                difficultyKey = _selectedDifficulty.value.key,
                timeMillis = timeMillis,
                score = 0,
                wrongCount = 0
            )
            repository.insertScore(record)
            loadLeaderboard(GameCategory.DEDUCTION.key, GameType.LASER_MAZE.key, _selectedDifficulty.value.key)
        }
    }

    fun startGlassPuzzleCubeGame(difficulty: GameDifficulty = _selectedDifficulty.value) {
        SoundManager.onGameSwitched()
        _selectedCategory.value = GameCategory.BRAIN
        _selectedGameType.value = GameType.GLASS_PUZZLE_CUBE
        _selectedDifficulty.value = difficulty
        loadLeaderboard(GameCategory.BRAIN.key, GameType.GLASS_PUZZLE_CUBE.key, difficulty.key)
        _currentScreen.value = ScreenState.GLASS_PUZZLE_CUBE_GAME
    }

    fun saveGlassPuzzleCubeScore(difficulty: GameDifficulty, timeMillis: Long) {
        viewModelScope.launch {
            val record = com.example.data.db.ScoreRecord(
                playerName = _playerName.value,
                categoryKey = GameCategory.BRAIN.key,
                gameTypeKey = GameType.GLASS_PUZZLE_CUBE.key,
                difficultyKey = difficulty.key,
                timeMillis = timeMillis,
                wrongCount = 0,
                timestamp = System.currentTimeMillis()
            )
            repository.insertScore(record)
            loadLeaderboard(GameCategory.BRAIN.key, GameType.GLASS_PUZZLE_CUBE.key, difficulty.key)
        }
    }

    fun recordPinballScore(gameType: GameType, scoreVal: Int, timeMs: Long) {
        val cat = gameType.category
        val record = com.example.data.db.ScoreRecord(
            playerName = _playerName.value,
            categoryKey = cat.key,
            gameTypeKey = gameType.key,
            difficultyKey = _selectedDifficulty.value.key,
            timeMillis = timeMs,
            score = scoreVal,
            wrongCount = 0,
            timestamp = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.insertScore(record)
            loadLeaderboard(cat.key, gameType.key, _selectedDifficulty.value.key)
        }
    }

    fun recordBrainInTroubleScore(scoreVal: Int, timeMs: Long) {
        val record = com.example.data.db.ScoreRecord(
            playerName = _playerName.value,
            categoryKey = GameCategory.TEST.key,
            gameTypeKey = GameType.BRAIN_IN_TROUBLE.key,
            difficultyKey = _selectedDifficulty.value.key,
            timeMillis = timeMs,
            score = scoreVal,
            wrongCount = 0,
            timestamp = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.insertScore(record)
            loadLeaderboard(GameCategory.TEST.key, GameType.BRAIN_IN_TROUBLE.key, _selectedDifficulty.value.key)
        }
    }

    fun setSelectedCountry(country: Country) {
        _selectedCountry.value = country
        prefs.edit().putString("pref_country_code", country.code).apply()
    }

    fun setLeaderboardDifficultyFilter(difficulty: GameDifficulty) {
        _leaderboardDifficulty.value = difficulty
        _selectedDifficulty.value = difficulty
        loadLeaderboard(_selectedCategory.value.key, _selectedGameType.value.key, difficulty.key)
        loadGlobalLeaderboard(_selectedGameType.value.key, difficulty.key)
    }

    private fun loadLeaderboard(categoryKey: String, gameTypeKey: String, difficultyKey: String) {
        leaderboardJob?.cancel()
        leaderboardJob = viewModelScope.launch {
            repository.getTopScores(categoryKey, gameTypeKey, difficultyKey, 10).collectLatest { scores ->
                _leaderboardList.value = scores
            }
        }
        loadGlobalLeaderboard(gameTypeKey, difficultyKey)
    }

    fun loadGlobalLeaderboard(gameTypeKey: String? = null, difficultyKey: String? = null) {
        val gKey = gameTypeKey ?: _selectedGameType.value.key
        val dKey = difficultyKey ?: _selectedDifficulty.value.key
        _isFetchingGlobalLeaderboard.value = true
        viewModelScope.launch {
            val result = globalRepository.fetchGlobalLeaderboard(gKey, dKey, _playerId.value)
            _isFetchingGlobalLeaderboard.value = false
            result.onSuccess { resp ->
                _globalLeaderboardList.value = resp.topScores
                _myGlobalRankEntry.value = resp.myRankEntry
            }.onFailure {
                // Keep current state on error
            }
        }
    }

    fun uploadBestScoreToGlobal(onComplete: ((Boolean, String) -> Unit)? = null) {
        val currentScores = _leaderboardList.value
        if (currentScores.isEmpty()) {
            _globalUploadMessage.value = "upload_no_best_record"
            onComplete?.invoke(false, "upload_no_best_record")
            return
        }
        val best = currentScores.first()
        val entry = GlobalScoreEntry(
            playerId = _playerId.value,
            playerName = _playerName.value,
            countryCode = _selectedCountry.value.code,
            categoryKey = best.categoryKey,
            gameTypeKey = best.gameTypeKey,
            difficultyKey = best.difficultyKey,
            score = best.score,
            timeMillis = best.timeMillis,
            wrongCount = best.wrongCount,
            timestamp = best.timestamp
        )

        _isUploadingGlobalScore.value = true
        viewModelScope.launch {
            val result = globalRepository.uploadScore(entry)
            _isUploadingGlobalScore.value = false
            result.onSuccess {
                _globalUploadMessage.value = "upload_success"
                loadGlobalLeaderboard(best.gameTypeKey, best.difficultyKey)
                onComplete?.invoke(true, "upload_success")
            }.onFailure {
                _globalUploadMessage.value = "network_error"
                onComplete?.invoke(false, "network_error")
            }
        }
    }

    fun uploadAllBestScoresToGlobal(onComplete: ((Int, Int) -> Unit)? = null) {
        if (_isSyncingAllGlobalScores.value || _isUploadingGlobalScore.value) return
        _isSyncingAllGlobalScores.value = true
        _globalSyncProgress.value = null
        viewModelScope.launch {
            try {
                val allBestRecords = repository.getAllBestScoresPerGameAndDifficulty()
                if (allBestRecords.isEmpty()) {
                    _isSyncingAllGlobalScores.value = false
                    _globalSyncProgress.value = null
                    _globalUploadMessage.value = "sync_all_no_records"
                    onComplete?.invoke(0, 0)
                    return@launch
                }

                var successCount = 0
                val totalCount = allBestRecords.size
                allBestRecords.forEachIndexed { index, best ->
                    _globalSyncProgress.value = "${index + 1}/$totalCount"
                    val entry = GlobalScoreEntry(
                        playerId = _playerId.value,
                        playerName = _playerName.value,
                        countryCode = _selectedCountry.value.code,
                        categoryKey = best.categoryKey,
                        gameTypeKey = best.gameTypeKey,
                        difficultyKey = best.difficultyKey,
                        score = best.score,
                        timeMillis = best.timeMillis,
                        wrongCount = best.wrongCount,
                        timestamp = best.timestamp
                    )
                    val result = globalRepository.uploadScore(entry)
                    if (result.isSuccess) {
                        successCount++
                    }
                }

                _isSyncingAllGlobalScores.value = false
                _globalSyncProgress.value = null

                when {
                    successCount == totalCount -> {
                        _globalUploadMessage.value = "sync_all_success:$successCount"
                        loadGlobalLeaderboard()
                    }
                    successCount > 0 -> {
                        _globalUploadMessage.value = "sync_all_partial:$successCount/$totalCount"
                        loadGlobalLeaderboard()
                    }
                    else -> {
                        _globalUploadMessage.value = "network_error"
                    }
                }
                onComplete?.invoke(successCount, totalCount)
            } catch (_: Exception) {
                _isSyncingAllGlobalScores.value = false
                _globalSyncProgress.value = null
                _globalUploadMessage.value = "network_error"
                onComplete?.invoke(0, 0)
            }
        }
    }

    fun clearGlobalUploadMessage() {
        _globalUploadMessage.value = null
    }

    fun triggerVibration(durationMs: Long = 120L) {
        try {
            val app = getApplication<Application>()
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vibratorManager = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                vibratorManager?.defaultVibrator?.vibrate(
                    android.os.VibrationEffect.createOneShot(durationMs, android.os.VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = app.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    vibrator?.vibrate(
                        android.os.VibrationEffect.createOneShot(durationMs, android.os.VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(durationMs)
                }
            }
        } catch (e: Exception) {
            // Ignore hardware vibration exceptions
        }
    }

    // --- Focus Game Logic ---
    private fun setupInitialGrid(difficulty: GameDifficulty) {
        timerJob?.cancel()
        _gameStatus.value = GameStatus.IDLE
        _elapsedTimeMillis.value = 0L
        _currentTarget.value = 1
        _clearedIndices.value = emptySet()
        _wrongTapIndex.value = null
        _lastCompletedTimeMillis.value = null
        _gridNumbers.value = (1..difficulty.totalCells).toList()
    }

    fun startGame() {
        timerJob?.cancel()
        val diff = _selectedDifficulty.value
        _gridNumbers.value = (1..diff.totalCells).shuffled()
        _clearedIndices.value = emptySet()
        _currentTarget.value = 1
        _wrongTapIndex.value = null
        _elapsedTimeMillis.value = 0L
        _lastCompletedTimeMillis.value = null
        _gameStatus.value = GameStatus.PLAYING

        val startTimeNano = System.nanoTime()
        timerJob = viewModelScope.launch {
            while (isActive && _gameStatus.value == GameStatus.PLAYING) {
                val nowNano = System.nanoTime()
                _elapsedTimeMillis.value = (nowNano - startTimeNano) / 1_000_000L
                delay(10)
            }
        }
    }

    fun resetGame() {
        setupInitialGrid(_selectedDifficulty.value)
    }

    fun onCellTapped(index: Int) {
        if (_gameStatus.value != GameStatus.PLAYING) return
        val number = _gridNumbers.value.getOrNull(index) ?: return
        if (_clearedIndices.value.contains(index)) return

        if (number == _currentTarget.value) {
            val newCleared = _clearedIndices.value + index
            _clearedIndices.value = newCleared

            val total = _selectedDifficulty.value.totalCells
            if (_currentTarget.value == total) {
                timerJob?.cancel()
                _gameStatus.value = GameStatus.COMPLETED
                val finalTime = _elapsedTimeMillis.value
                _lastCompletedTimeMillis.value = finalTime
                SoundManager.playWin()

                viewModelScope.launch {
                    val record = ScoreRecord(
                        playerName = _playerName.value,
                        categoryKey = _selectedCategory.value.key,
                        gameTypeKey = GameType.FOCUS_TEST.key,
                        difficultyKey = _selectedDifficulty.value.key,
                        timeMillis = finalTime,
                        timestamp = System.currentTimeMillis()
                    )
                    repository.insertScore(record)
                }
            } else {
                SoundManager.playSuccess()
                _currentTarget.value = _currentTarget.value + 1
            }
        } else {
            SoundManager.playError()
            _wrongTapIndex.value = index
            viewModelScope.launch {
                delay(300)
                if (_wrongTapIndex.value == index) {
                    _wrongTapIndex.value = null
                }
            }
        }
    }

    // --- Focus Train (Dynamic Schulte Wheel) Logic ---
    private fun setupFocusTrainGame(difficulty: GameDifficulty) {
        focusTrainTimerJob?.cancel()
        val config = WheelDifficultyConfig.getConfig(difficulty)
        _focusTrainConfig.value = config
        _focusTrainStatus.value = GameStatus.IDLE
        _focusTrainElapsedTimeMillis.value = 0L
        _focusTrainTarget.value = 1
        _focusTrainClearedIndices.value = emptySet()
        _focusTrainWrongTapIndex.value = null
        _focusTrainWrongCount.value = 0
        _focusTrainLastCompletedTimeMillis.value = null
        _focusTrainNumbers.value = (1..config.totalNumbers).toList()
    }

    fun startFocusTrainGame() {
        focusTrainTimerJob?.cancel()
        val diff = _selectedDifficulty.value
        val config = WheelDifficultyConfig.getConfig(diff)
        _focusTrainConfig.value = config
        _focusTrainNumbers.value = (1..config.totalNumbers).shuffled()
        _focusTrainClearedIndices.value = emptySet()
        _focusTrainTarget.value = 1
        _focusTrainWrongTapIndex.value = null
        _focusTrainWrongCount.value = 0
        _focusTrainElapsedTimeMillis.value = 0L
        _focusTrainLastCompletedTimeMillis.value = null
        _focusTrainStatus.value = GameStatus.PLAYING

        val startTimeNano = System.nanoTime()
        focusTrainTimerJob = viewModelScope.launch {
            while (isActive && _focusTrainStatus.value == GameStatus.PLAYING) {
                val nowNano = System.nanoTime()
                _focusTrainElapsedTimeMillis.value = (nowNano - startTimeNano) / 1_000_000L
                delay(10)
            }
        }
    }

    fun resetFocusTrainGame() {
        setupFocusTrainGame(_selectedDifficulty.value)
    }

    fun onFocusTrainCellTapped(index: Int) {
        if (_focusTrainStatus.value != GameStatus.PLAYING) return
        val number = _focusTrainNumbers.value.getOrNull(index) ?: return
        if (_focusTrainClearedIndices.value.contains(index)) return

        if (number == _focusTrainTarget.value) {
            val newCleared = _focusTrainClearedIndices.value + index
            _focusTrainClearedIndices.value = newCleared

            val total = _focusTrainConfig.value.totalNumbers
            if (_focusTrainTarget.value == total) {
                focusTrainTimerJob?.cancel()
                _focusTrainStatus.value = GameStatus.COMPLETED
                val finalTime = _focusTrainElapsedTimeMillis.value
                _focusTrainLastCompletedTimeMillis.value = finalTime
                SoundManager.playWin()

                viewModelScope.launch {
                    val record = ScoreRecord(
                        playerName = _playerName.value,
                        categoryKey = _selectedCategory.value.key,
                        gameTypeKey = GameType.FOCUS_TRAIN.key,
                        difficultyKey = _selectedDifficulty.value.key,
                        timeMillis = finalTime,
                        wrongCount = _focusTrainWrongCount.value,
                        timestamp = System.currentTimeMillis()
                    )
                    repository.insertScore(record)
                }
            } else {
                SoundManager.playSuccess()
                _focusTrainTarget.value = _focusTrainTarget.value + 1
            }
        } else {
            SoundManager.playError()
            _focusTrainWrongCount.value = _focusTrainWrongCount.value + 1
            _focusTrainWrongTapIndex.value = index
            viewModelScope.launch {
                delay(300)
                if (_focusTrainWrongTapIndex.value == index) {
                    _focusTrainWrongTapIndex.value = null
                }
            }
        }
    }

    // --- Speed Match Game Logic ---
    private fun setupSpeedMatchInitialGrid(difficulty: GameDifficulty) {
        speedMatchTimerJob?.cancel()
        _speedMatchStatus.value = GameStatus.IDLE
        _speedMatchRemainingMs.value = 60_000L
        _correctRounds.value = 0
        _wrongTaps.value = 0
        _selectedMatchCellIndex.value = null
        _isWrongFlash.value = false
        _speedMatchGrid.value = generateSpeedMatchRoundGrid(difficulty)
    }

    fun startSpeedMatchGame() {
        speedMatchTimerJob?.cancel()
        val diff = _selectedDifficulty.value
        _correctRounds.value = 0
        _wrongTaps.value = 0
        _selectedMatchCellIndex.value = null
        _isWrongFlash.value = false
        _speedMatchGrid.value = generateSpeedMatchRoundGrid(diff)
        _speedMatchRemainingMs.value = 60_000L
        _speedMatchStatus.value = GameStatus.PLAYING

        val duration = 60_000L
        val startTime = System.currentTimeMillis()

        speedMatchTimerJob = viewModelScope.launch {
            while (isActive && _speedMatchStatus.value == GameStatus.PLAYING) {
                val elapsed = System.currentTimeMillis() - startTime
                val remaining = (duration - elapsed).coerceAtLeast(0L)
                _speedMatchRemainingMs.value = remaining

                if (remaining <= 0L) {
                    _speedMatchStatus.value = GameStatus.COMPLETED
                    // Save Speed Match Record
                    val record = ScoreRecord(
                        playerName = _playerName.value,
                        categoryKey = _selectedCategory.value.key,
                        gameTypeKey = GameType.SPEED_MATCH.key,
                        difficultyKey = _selectedDifficulty.value.key,
                        timeMillis = 60_000L,
                        score = _correctRounds.value,
                        wrongCount = _wrongTaps.value,
                        timestamp = System.currentTimeMillis()
                    )
                    repository.insertScore(record)
                    break
                }
                delay(50)
            }
        }
    }

    fun resetSpeedMatchGame() {
        setupSpeedMatchInitialGrid(_selectedDifficulty.value)
    }

    fun generateSpeedMatchRoundGrid(difficulty: GameDifficulty): List<Int> {
        val maxNumber = when (difficulty) {
            GameDifficulty.BEGINNER, GameDifficulty.INTERMEDIATE -> 9
            GameDifficulty.ADVANCED -> 12
            GameDifficulty.HARD -> 16
            GameDifficulty.HELL -> 20
            GameDifficulty.EPIC -> 25
        }
        val totalCells = difficulty.speedMatchCells
        val range = (1..maxNumber).toList()
        val pairValue = range.random()
        val remainingCount = (totalCells - 2).coerceAtLeast(0)
        val otherCandidates = range.filter { it != pairValue }.shuffled()
        val otherValues = List(remainingCount) { i -> otherCandidates[i % otherCandidates.size] }.shuffled()
        val grid = (listOf(pairValue, pairValue) + otherValues).shuffled()
        // 強制校驗：確保絕對至少有一組重複的數字與圖騰
        require(grid.size == totalCells && grid.groupBy { it }.any { it.value.size >= 2 }) {
            "SpeedMatch grid generation defect: must contain at least 1 pair and match totalCells"
        }
        return grid
    }

    fun skipSpeedMatchRound() {
        if (_speedMatchStatus.value != GameStatus.PLAYING) return
        _selectedMatchCellIndex.value = null
        _speedMatchGrid.value = generateSpeedMatchRoundGrid(_selectedDifficulty.value)
        SoundManager.playClick()
    }

    fun onSpeedMatchCellTapped(index: Int) {
        if (_speedMatchStatus.value != GameStatus.PLAYING) return
        val currentGrid = _speedMatchGrid.value
        if (index !in currentGrid.indices) return

        val firstSelected = _selectedMatchCellIndex.value
        if (firstSelected == null) {
            // First cell selected
            _selectedMatchCellIndex.value = index
        } else if (firstSelected == index) {
            // Deselect same cell
            _selectedMatchCellIndex.value = null
        } else {
            // Second cell selected: check matching numbers
            val num1 = currentGrid.getOrNull(firstSelected)
            val num2 = currentGrid.getOrNull(index)

            if (num1 != null && num1 == num2) {
                // Correct Match!
                SoundManager.playSuccess()
                _correctRounds.value = _correctRounds.value + 1
                _selectedMatchCellIndex.value = null
                _speedMatchGrid.value = generateSpeedMatchRoundGrid(_selectedDifficulty.value)
            } else {
                // Wrong Match!
                SoundManager.playError()
                _wrongTaps.value = _wrongTaps.value + 1
                _selectedMatchCellIndex.value = null
                // Trigger warning flash & audio/vibration
                _isWrongFlash.value = true
                viewModelScope.launch {
                    delay(250)
                    _isWrongFlash.value = false
                }
            }
        }
    }

    // --- Sudoku Game Logic ---
    fun setupSudokuGame(difficulty: GameDifficulty) {
        sudokuTimerJob?.cancel()
        _sudokuStatus.value = GameStatus.IDLE
        _sudokuElapsedTimeMillis.value = 0L
        _sudokuWrongCount.value = 0
        _selectedSudokuCellIndex.value = null
        _isPencilMode.value = false
        _sudokuFreeHintsRemaining.value = 1
        _sudokuShowAdHintDialog.value = false
        _sudokuMoveHistory.value = emptyList()
        _sudokuNotesBoard.value = emptyMap()

        val (initial, solution, config) = SudokuGenerator.generatePuzzle(difficulty)
        _sudokuInitialBoard.value = initial
        _sudokuSolutionBoard.value = solution
        _sudokuPlayerBoard.value = initial.toList()
        _sudokuConfig.value = config

        startSudokuGame()
    }

    fun startSudokuGame() {
        sudokuTimerJob?.cancel()
        _sudokuStatus.value = GameStatus.PLAYING

        val startTimeNano = System.nanoTime() - (_sudokuElapsedTimeMillis.value * 1_000_000L)
        sudokuTimerJob = viewModelScope.launch {
            while (isActive && _sudokuStatus.value == GameStatus.PLAYING) {
                val nowNano = System.nanoTime()
                _sudokuElapsedTimeMillis.value = (nowNano - startTimeNano) / 1_000_000L
                delay(10)
            }
        }
    }

    fun resetSudokuGame() {
        setupSudokuGame(_selectedDifficulty.value)
    }

    fun selectSudokuCell(index: Int) {
        if (_sudokuStatus.value != GameStatus.PLAYING) return
        _selectedSudokuCellIndex.value = index
    }

    fun togglePencilMode() {
        _isPencilMode.value = !_isPencilMode.value
    }

    fun inputSudokuSymbol(symbol: String) {
        if (_sudokuStatus.value != GameStatus.PLAYING) return
        val index = _selectedSudokuCellIndex.value ?: return
        val initialBoard = _sudokuInitialBoard.value
        if (index !in initialBoard.indices) return
        if (initialBoard[index].isNotEmpty()) return // Fixed clue cell

        val currentNotesMap = _sudokuNotesBoard.value
        val currentCellNotes = currentNotesMap[index] ?: emptySet()
        val currentVal = _sudokuPlayerBoard.value.getOrNull(index) ?: ""

        if (_isPencilMode.value) {
            // Pencil mode: toggle note
            val newNotes = if (currentCellNotes.contains(symbol)) {
                currentCellNotes - symbol
            } else {
                currentCellNotes + symbol
            }
            val newNotesMap = currentNotesMap.toMutableMap()
            if (newNotes.isEmpty()) {
                newNotesMap.remove(index)
            } else {
                newNotesMap[index] = newNotes
            }
            _sudokuNotesBoard.value = newNotesMap

            _sudokuMoveHistory.value = _sudokuMoveHistory.value + SudokuMove(
                index = index,
                previousValue = currentVal,
                newValue = currentVal,
                previousNotes = currentCellNotes,
                newNotes = newNotes
            )
        } else {
            // Answer mode: fill value
            if (currentVal == symbol) return

            val solutionVal = _sudokuSolutionBoard.value.getOrNull(index) ?: ""
            if (symbol.isNotEmpty() && symbol != solutionVal) {
                SoundManager.playError()
                _sudokuWrongCount.value = _sudokuWrongCount.value + 1
            } else {
                SoundManager.playClick()
            }

            val newBoard = _sudokuPlayerBoard.value.toMutableList()
            newBoard[index] = symbol
            _sudokuPlayerBoard.value = newBoard

            // Clear notes for this cell
            val newNotesMap = currentNotesMap.toMutableMap()
            newNotesMap.remove(index)
            _sudokuNotesBoard.value = newNotesMap

            _sudokuMoveHistory.value = _sudokuMoveHistory.value + SudokuMove(
                index = index,
                previousValue = currentVal,
                newValue = symbol,
                previousNotes = currentCellNotes,
                newNotes = emptySet()
            )

            checkSudokuCompletion()
        }
    }

    fun eraseSudokuCell() {
        if (_sudokuStatus.value != GameStatus.PLAYING) return
        val index = _selectedSudokuCellIndex.value ?: return
        val initialBoard = _sudokuInitialBoard.value
        if (index !in initialBoard.indices || initialBoard[index].isNotEmpty()) return

        val currentVal = _sudokuPlayerBoard.value.getOrNull(index) ?: ""
        val currentNotesMap = _sudokuNotesBoard.value
        val currentCellNotes = currentNotesMap[index] ?: emptySet()

        if (currentVal.isEmpty() && currentCellNotes.isEmpty()) return

        val newBoard = _sudokuPlayerBoard.value.toMutableList()
        newBoard[index] = ""
        _sudokuPlayerBoard.value = newBoard

        val newNotesMap = currentNotesMap.toMutableMap()
        newNotesMap.remove(index)
        _sudokuNotesBoard.value = newNotesMap

        _sudokuMoveHistory.value = _sudokuMoveHistory.value + SudokuMove(
            index = index,
            previousValue = currentVal,
            newValue = "",
            previousNotes = currentCellNotes,
            newNotes = emptySet()
        )
    }

    fun undoSudokuMove() {
        if (_sudokuStatus.value != GameStatus.PLAYING) return
        val history = _sudokuMoveHistory.value
        if (history.isEmpty()) return

        val lastMove = history.last()
        _sudokuMoveHistory.value = history.dropLast(1)

        val newBoard = _sudokuPlayerBoard.value.toMutableList()
        newBoard[lastMove.index] = lastMove.previousValue
        _sudokuPlayerBoard.value = newBoard

        val newNotesMap = _sudokuNotesBoard.value.toMutableMap()
        if (lastMove.previousNotes.isEmpty()) {
            newNotesMap.remove(lastMove.index)
        } else {
            newNotesMap[lastMove.index] = lastMove.previousNotes
        }
        _sudokuNotesBoard.value = newNotesMap
    }

    fun requestSudokuHint(activity: Activity? = null) {
        if (_sudokuStatus.value != GameStatus.PLAYING) return
        if (_sudokuFreeHintsRemaining.value > 0) {
            _sudokuFreeHintsRemaining.value = 0
            applySudokuHint()
        } else {
            _sudokuShowAdHintDialog.value = true
        }
    }

    fun closeSudokuHintDialog() {
        _sudokuShowAdHintDialog.value = false
    }

    fun watchAdForSudokuHint(activity: Activity? = null) {
        closeSudokuHintDialog()
        AdManager.showRewardedAd(activity) {
            applySudokuHint()
        }
    }

    fun applySudokuHint(): Boolean {
        if (_sudokuStatus.value != GameStatus.PLAYING) return false
        val initialBoard = _sudokuInitialBoard.value
        val playerBoard = _sudokuPlayerBoard.value.toMutableList()
        val solutionBoard = _sudokuSolutionBoard.value
        if (playerBoard.size != solutionBoard.size || solutionBoard.isEmpty()) return false

        // 優先找目前選中、且不是題目固定格、且尚未填對的格子
        val selectedIdx = _selectedSudokuCellIndex.value
        val targetIdx = if (selectedIdx != null && selectedIdx in playerBoard.indices &&
            initialBoard.getOrNull(selectedIdx).isNullOrEmpty() &&
            playerBoard[selectedIdx] != solutionBoard[selectedIdx]
        ) {
            selectedIdx
        } else {
            // 自動搜尋尚未填對的格子（優先挑空白格，其次挑填錯格）
            val emptyIndices = playerBoard.indices.filter { idx ->
                initialBoard.getOrNull(idx).isNullOrEmpty() && playerBoard[idx].isEmpty()
            }
            if (emptyIndices.isNotEmpty()) {
                emptyIndices.first()
            } else {
                playerBoard.indices.firstOrNull { idx ->
                    initialBoard.getOrNull(idx).isNullOrEmpty() && playerBoard[idx] != solutionBoard[idx]
                }
            }
        }

        if (targetIdx != null) {
            val correctVal = solutionBoard[targetIdx]
            val prevVal = playerBoard[targetIdx]
            val currentNotes = _sudokuNotesBoard.value[targetIdx] ?: emptySet()

            playerBoard[targetIdx] = correctVal
            _sudokuPlayerBoard.value = playerBoard
            _selectedSudokuCellIndex.value = targetIdx

            // 清除該格筆記
            val newNotesMap = _sudokuNotesBoard.value.toMutableMap()
            newNotesMap.remove(targetIdx)
            _sudokuNotesBoard.value = newNotesMap

            // 記錄至操作歷程
            _sudokuMoveHistory.value = _sudokuMoveHistory.value + SudokuMove(
                index = targetIdx,
                previousValue = prevVal,
                newValue = correctVal,
                previousNotes = currentNotes,
                newNotes = emptySet()
            )

            SoundManager.playSuccess()
            checkSudokuCompletion()
            return true
        }
        return false
    }

    private fun checkSudokuCompletion() {
        val playerBoard = _sudokuPlayerBoard.value
        val solutionBoard = _sudokuSolutionBoard.value
        if (playerBoard.size == solutionBoard.size && playerBoard.isNotEmpty() && playerBoard == solutionBoard) {
            sudokuTimerJob?.cancel()
            _sudokuStatus.value = GameStatus.COMPLETED
            SoundManager.playWin()

            val record = ScoreRecord(
                playerName = _playerName.value,
                categoryKey = _selectedCategory.value.key,
                gameTypeKey = GameType.SUDOKU.key,
                difficultyKey = _selectedDifficulty.value.key,
                timeMillis = _sudokuElapsedTimeMillis.value,
                score = 0,
                wrongCount = _sudokuWrongCount.value,
                timestamp = System.currentTimeMillis()
            )
            viewModelScope.launch {
                repository.insertScore(record)
            }
        }
    }

    // --- Cat Sudoku Game Logic ---
    fun setupCatSudokuGame(difficulty: GameDifficulty) {
        catSudokuTimerJob?.cancel()
        _catSudokuStatus.value = GameStatus.IDLE
        _catSudokuElapsedTimeMillis.value = 0L
        _catSudokuWrongCount.value = 0
        _catSudokuHistory.value = emptyList()

        val puzzle = CatSudokuGenerator.generatePuzzle(difficulty)
        _catSudokuCurrentPuzzle.value = puzzle
        _catSudokuFreeHintsRemaining.value = 1
        _catSudokuShowAdHintDialog.value = false
        _catSudokuSize.value = puzzle.size
        _catSudokuGrid.value = puzzle.grid

        startCatSudokuGame()
    }

    fun startCatSudokuGame() {
        catSudokuTimerJob?.cancel()
        _catSudokuStatus.value = GameStatus.PLAYING

        val startTimeNano = System.nanoTime() - (_catSudokuElapsedTimeMillis.value * 1_000_000L)
        catSudokuTimerJob = viewModelScope.launch {
            while (isActive && _catSudokuStatus.value == GameStatus.PLAYING) {
                val nowNano = System.nanoTime()
                _catSudokuElapsedTimeMillis.value = (nowNano - startTimeNano) / 1_000_000L
                delay(10)
            }
        }
    }

    fun resetCatSudokuGame() {
        setupCatSudokuGame(_selectedDifficulty.value)
    }

    fun clearCatSudokuBoard() {
        if (_catSudokuStatus.value != GameStatus.PLAYING) return
        val currentGrid = _catSudokuGrid.value
        _catSudokuHistory.value = _catSudokuHistory.value + listOf(currentGrid)
        _catSudokuGrid.value = currentGrid.map { it.copy(state = CatCellState.EMPTY, isConflict = false) }
    }

    fun undoCatSudokuMove() {
        if (_catSudokuStatus.value != GameStatus.PLAYING) return
        val history = _catSudokuHistory.value
        if (history.isEmpty()) return

        val previous = history.last()
        _catSudokuHistory.value = history.dropLast(1)
        _catSudokuGrid.value = previous
    }

    fun onCatSudokuCellTapped(index: Int) {
        if (_catSudokuStatus.value != GameStatus.PLAYING) return
        val currentGrid = _catSudokuGrid.value
        if (index !in currentGrid.indices) return

        val cell = currentGrid[index]
        // 循環切換：EMPTY -> CROSS -> CAT -> EMPTY
        val nextState = when (cell.state) {
            CatCellState.EMPTY -> {
                SoundManager.playClick()
                CatCellState.CROSS
            }
            CatCellState.CROSS -> {
                SoundManager.playCatMeow()
                CatCellState.CAT
            }
            CatCellState.CAT -> {
                SoundManager.playClick()
                CatCellState.EMPTY
            }
        }

        _catSudokuHistory.value = _catSudokuHistory.value + listOf(currentGrid)

        val updatedGrid = currentGrid.toMutableList()
        updatedGrid[index] = cell.copy(state = nextState)

        val previousHadConflict = cell.isConflict
        val evaluatedGrid = evaluateConflicts(updatedGrid, _catSudokuSize.value)
        _catSudokuGrid.value = evaluatedGrid

        // 若放貓造成新的衝突，累加錯誤次數
        if (nextState == CatCellState.CAT && evaluatedGrid[index].isConflict && !previousHadConflict) {
            SoundManager.playError()
            _catSudokuWrongCount.value = _catSudokuWrongCount.value + 1
        }

        checkCatSudokuCompletion(evaluatedGrid)
    }

    private fun evaluateConflicts(grid: List<CatCell>, size: Int): List<CatCell> {
        val conflictIndices = mutableSetOf<Int>()
        val catIndices = grid.indices.filter { grid[it].state == CatCellState.CAT }

        // 1. 同行衝突
        for (r in 0 until size) {
            val rowCats = catIndices.filter { grid[it].row == r }
            if (rowCats.size > 1) {
                conflictIndices.addAll(rowCats)
            }
        }

        // 2. 同列衝突
        for (c in 0 until size) {
            val colCats = catIndices.filter { grid[it].col == c }
            if (colCats.size > 1) {
                conflictIndices.addAll(colCats)
            }
        }

        // 3. 同色區塊衝突
        for (regId in 0 until size) {
            val regCats = catIndices.filter { grid[it].regionId == regId }
            if (regCats.size > 1) {
                conflictIndices.addAll(regCats)
            }
        }

        // 4. 周圍 8 格相鄰衝突
        for (i in 0 until catIndices.size) {
            for (j in i + 1 until catIndices.size) {
                val idx1 = catIndices[i]
                val idx2 = catIndices[j]
                val c1 = grid[idx1]
                val c2 = grid[idx2]
                if (kotlin.math.abs(c1.row - c2.row) <= 1 && kotlin.math.abs(c1.col - c2.col) <= 1) {
                    conflictIndices.add(idx1)
                    conflictIndices.add(idx2)
                }
            }
        }

        return grid.mapIndexed { idx, cell ->
            cell.copy(isConflict = conflictIndices.contains(idx))
        }
    }

    private fun checkCatSudokuCompletion(grid: List<CatCell>) {
        val size = _catSudokuSize.value
        val catCells = grid.filter { it.state == CatCellState.CAT }

        if (catCells.size != size) return
        if (grid.any { it.isConflict }) return

        // 驗證是否每行、每列、每個色塊各恰好 1 隻
        val rows = catCells.map { it.row }.toSet()
        val cols = catCells.map { it.col }.toSet()
        val regions = catCells.map { it.regionId }.toSet()

        if (rows.size == size && cols.size == size && regions.size == size) {
            catSudokuTimerJob?.cancel()
            _catSudokuStatus.value = GameStatus.COMPLETED
            SoundManager.playWin()

            val record = ScoreRecord(
                playerName = _playerName.value,
                categoryKey = _selectedCategory.value.key,
                gameTypeKey = GameType.CAT_SUDOKU.key,
                difficultyKey = _selectedDifficulty.value.key,
                timeMillis = _catSudokuElapsedTimeMillis.value,
                score = 0,
                wrongCount = _catSudokuWrongCount.value,
                timestamp = System.currentTimeMillis()
            )
            viewModelScope.launch {
                repository.insertScore(record)
            }
        }
    }

    fun requestCatSudokuHint(activity: Activity? = null) {
        if (_catSudokuStatus.value != GameStatus.PLAYING) return
        if (_catSudokuFreeHintsRemaining.value > 0) {
            _catSudokuFreeHintsRemaining.value = 0
            applyCatSudokuHint()
        } else {
            _catSudokuShowAdHintDialog.value = true
        }
    }

    fun closeCatSudokuHintDialog() {
        _catSudokuShowAdHintDialog.value = false
    }

    fun watchAdForCatSudokuHint(activity: Activity? = null) {
        closeCatSudokuHintDialog()
        AdManager.showRewardedAd(activity) {
            applyCatSudokuHint()
        }
    }

    fun applyCatSudokuHint(): Boolean {
        if (_catSudokuStatus.value != GameStatus.PLAYING) return false
        val puzzle = _catSudokuCurrentPuzzle.value ?: return false
        val currentGrid = _catSudokuGrid.value.toMutableList()
        val size = _catSudokuSize.value
        val solutionQueens = puzzle.solutionQueens

        // 找出尚未放置正確貓咪的正解格
        val missingQueens = solutionQueens.filter { (r, c) ->
            val idx = r * size + c
            idx in currentGrid.indices && currentGrid[idx].state != CatCellState.CAT
        }

        val targetQueen = missingQueens.firstOrNull() ?: solutionQueens.firstOrNull { (r, c) ->
            val idx = r * size + c
            idx in currentGrid.indices && currentGrid[idx].isConflict
        }

        if (targetQueen != null) {
            val (targetRow, targetCol) = targetQueen
            val targetIdx = targetRow * size + targetCol

            _catSudokuHistory.value = _catSudokuHistory.value + listOf(_catSudokuGrid.value)

            // 先清除同行、同列、同區域中放錯的貓咪（非正解皇后），避免直接衝突
            val targetRegion = currentGrid[targetIdx].regionId
            for (i in currentGrid.indices) {
                val cell = currentGrid[i]
                if (cell.state == CatCellState.CAT && i != targetIdx) {
                    if (cell.row == targetRow || cell.col == targetCol || cell.regionId == targetRegion) {
                        if (Pair(cell.row, cell.col) !in solutionQueens) {
                            currentGrid[i] = cell.copy(state = CatCellState.EMPTY)
                        }
                    }
                }
            }

            // 在目標位置放置貓咪
            currentGrid[targetIdx] = currentGrid[targetIdx].copy(state = CatCellState.CAT)

            val evaluatedGrid = evaluateConflicts(currentGrid, size)
            _catSudokuGrid.value = evaluatedGrid

            SoundManager.playCatMeow()
            checkCatSudokuCompletion(evaluatedGrid)
            return true
        }
        return false
    }

    // --- Dialogs ---
    fun openLeaderboardDialog(
        difficulty: GameDifficulty? = null,
        gameType: GameType? = null,
        initialMainTab: com.example.ui.components.LeaderboardMainTab = com.example.ui.components.LeaderboardMainTab.RECORDS
    ) {
        _leaderboardInitialTab.value = initialMainTab
        if (gameType != null) {
            _selectedGameType.value = gameType
            val cat = gameType.category
            _selectedCategory.value = cat
        }
        val targetDiff = difficulty ?: _selectedDifficulty.value
        val isThreeTab = _selectedGameType.value == GameType.FRUIT_MASTER || _selectedGameType.value == GameType.EMOJI_RIDDLE
        val validDiff = if (isThreeTab && targetDiff !in listOf(GameDifficulty.BEGINNER, GameDifficulty.INTERMEDIATE, GameDifficulty.ADVANCED)) {
            GameDifficulty.BEGINNER
        } else {
            targetDiff
        }
        _selectedDifficulty.value = validDiff
        _leaderboardDifficulty.value = validDiff
        loadLeaderboard(_selectedCategory.value.key, _selectedGameType.value.key, validDiff.key)
        loadGlobalLeaderboard()
        if (initialMainTab == com.example.ui.components.LeaderboardMainTab.HOT_GAMES) {
            loadHotGames()
        }
        _showLeaderboardDialog.value = true
    }

    fun setLeaderboardGame(gameType: GameType) {
        _selectedGameType.value = gameType
        val cat = gameType.category
        _selectedCategory.value = cat
        val targetDiff = _leaderboardDifficulty.value
        val isThreeTab = gameType == GameType.FRUIT_MASTER || gameType == GameType.EMOJI_RIDDLE
        val validDiff = if (isThreeTab && targetDiff !in listOf(GameDifficulty.BEGINNER, GameDifficulty.INTERMEDIATE, GameDifficulty.ADVANCED)) {
            GameDifficulty.BEGINNER
        } else {
            targetDiff
        }
        _leaderboardDifficulty.value = validDiff
        _selectedDifficulty.value = validDiff
        loadLeaderboard(cat.key, gameType.key, validDiff.key)
        loadGlobalLeaderboard()
    }

    fun closeLeaderboardDialog() {
        _showLeaderboardDialog.value = false
    }

    fun openNameDialog() {
        _showNameDialog.value = true
    }

    fun closeNameDialog() {
        _showNameDialog.value = false
    }

    fun openFavoriteVoteDialog() {
        _showFavoriteVoteDialog.value = true
    }

    fun closeFavoriteVoteDialog() {
        _showFavoriteVoteDialog.value = false
    }

    fun loadHotGames(month: String = getCurrentMonth()) {
        viewModelScope.launch {
            _isFetchingHotGames.value = true
            val result = globalRepository.fetchHotGames(month)
            result.onSuccess { resp ->
                _hotGamesList.value = resp.hotGames
                _totalVotersCount.value = resp.totalVoters
            }
            _isFetchingHotGames.value = false
        }
    }

    fun submitFavoriteVotes(favorites: List<GameType>) {
        if (favorites.size != 3) return
        val currentMonth = getCurrentMonth()
        _isSubmittingVotes.value = true
        viewModelScope.launch {
            globalRepository.voteFavorites(
                playerId = _playerId.value,
                playerName = _playerName.value,
                countryCode = _selectedCountry.value.code,
                favorites = favorites,
                month = currentMonth
            )

            val joined = favorites.joinToString(",") { it.key }
            prefs.edit()
                .putString("pref_user_favorite_games", joined)
                .putString("pref_last_voted_month", currentMonth)
                .apply()

            _userFavorites.value = favorites
            _lastVotedMonth.value = currentMonth
            _hasVotedThisMonth.value = true
            _isSubmittingVotes.value = false
            _showFavoriteVoteDialog.value = false

            loadHotGames(currentMonth)
        }
    }

    fun clearScoresForCurrentLevel() {
        viewModelScope.launch {
            repository.clearCategoryScores(
                selectedCategory.value.key,
                selectedGameType.value.key,
                selectedDifficulty.value.key
            )
        }
    }

    // --- Turtle Soup Game Logic ---
    private fun loadTurtleSoupPuzzles() {
        val app = getApplication<Application>()
        val list = TurtleSoupRepository.loadPuzzles(app)
        _turtleSoupPuzzles.value = list
    }

    private fun loadTurtleSoupSaveData() {
        val app = getApplication<Application>()
        val data = TurtleSoupRepository.loadSaveData(app)
        _turtleSoupSaveData.value = data
    }

    fun setupTurtleSoupGame(difficulty: GameDifficulty, puzzle: TurtleSoupPuzzle? = null) {
        turtleSoupTimerJob?.cancel()
        _turtleSoupElapsedSeconds.value = 0L
        _turtleSoupUnlockedQuestions.value = emptySet()
        _turtleSoupQueryLogs.value = emptyList()
        _turtleSoupSelectedDimensions.value = emptyMap()
        _turtleSoupDiscoveredCoreCount.value = 0
        _turtleSoupShowAdDialog.value = false
        _turtleSoupSelectedSlots.value = emptyMap()
        _turtleSoupIsDeductionError.value = false
        _turtleSoupFinalScore.value = 0
        _turtleSoupFinalStars.value = 0
        _turtleSoupUsedAdReward.value = false

        if (puzzle != null) {
            selectTurtleSoupPuzzle(puzzle)
        } else {
            _turtleSoupCurrentPuzzle.value = null
            _turtleSoupPlayState.value = TurtleSoupPlayState.PUZZLE_SELECT
        }
    }

    fun selectTurtleSoupPuzzle(puzzle: TurtleSoupPuzzle) {
        turtleSoupTimerJob?.cancel()
        _turtleSoupCurrentPuzzle.value = puzzle
        val initial = TurtleSoupRepository.getInitialChances(puzzle.difficulty)
        _turtleSoupRemainingChances.value = initial
        _turtleSoupUsedChances.value = 0
        _turtleSoupElapsedSeconds.value = 0L
        _turtleSoupUnlockedQuestions.value = emptySet()
        _turtleSoupQueryLogs.value = emptyList()
        _turtleSoupDiscoveredCoreCount.value = 0
        _turtleSoupShowAdDialog.value = false
        _turtleSoupSelectedSlots.value = emptyMap()
        _turtleSoupIsDeductionError.value = false
        _turtleSoupFinalScore.value = 0
        _turtleSoupFinalStars.value = 0
        _turtleSoupUsedAdReward.value = false

        // 預設選取各維度的第 1 個選項
        val dims = TurtleSoupRepository.getEffectiveDimensions(puzzle, _language.value)
        val defaultSelections = mutableMapOf<String, String>()
        dims.forEach { dim ->
            val opts = dim.options.get(_language.value)
            if (opts.isNotEmpty()) {
                defaultSelections[dim.id] = opts[0]
            }
        }
        _turtleSoupSelectedDimensions.value = defaultSelections

        _turtleSoupPlayState.value = TurtleSoupPlayState.INVESTIGATING
        startTurtleSoupTimer()
    }

    fun selectTurtleSoupDimensionOption(dimensionId: String, option: String) {
        val current = _turtleSoupSelectedDimensions.value.toMutableMap()
        current[dimensionId] = option
        _turtleSoupSelectedDimensions.value = current
        SoundManager.playClick()
    }

    fun submitTurtleSoupInquiry(activity: Activity? = null) {
        val puzzle = _turtleSoupCurrentPuzzle.value ?: return
        if (_turtleSoupPlayState.value != TurtleSoupPlayState.INVESTIGATING) return

        if (_turtleSoupRemainingChances.value <= 0) {
            _turtleSoupShowAdDialog.value = true
            return
        }

        val selections = _turtleSoupSelectedDimensions.value
        if (selections.isEmpty()) return

        // 扣除 1 次機會
        _turtleSoupRemainingChances.value = _turtleSoupRemainingChances.value - 1
        _turtleSoupUsedChances.value = _turtleSoupUsedChances.value + 1

        val log = TurtleSoupRepository.evaluateQuery(puzzle, selections, _language.value)

        // 判斷是否點亮核心線索
        if (log.isCore) {
            val isAlreadyDiscovered = _turtleSoupQueryLogs.value.any { it.isCore && it.detail == log.detail }
            if (!isAlreadyDiscovered) {
                _turtleSoupDiscoveredCoreCount.value = _turtleSoupDiscoveredCoreCount.value + 1
            }
            SoundManager.playSuccess()
        } else if (log.answer == QuestionAnswer.YES) {
            SoundManager.playClick()
        } else if (log.answer == QuestionAnswer.NO) {
            SoundManager.playError()
        } else {
            SoundManager.playClick()
        }

        _turtleSoupQueryLogs.value = _turtleSoupQueryLogs.value + log
    }

    fun closeTurtleSoupAdDialog() {
        _turtleSoupShowAdDialog.value = false
    }

    fun watchAdForTurtleSoupInquiry(activity: Activity?) {
        closeTurtleSoupAdDialog()
        AdManager.showRewardedAd(activity) {
            val rewardCount = 1 // 依指示：觀看廣告 1 次 = 加次數 1 次
            _turtleSoupRemainingChances.value = _turtleSoupRemainingChances.value + rewardCount
            _turtleSoupUsedAdReward.value = true
            SoundManager.playSuccess()
            // 獲得次數後自動送出當前詢問
            submitTurtleSoupInquiry(activity)
        }
    }

    private fun startTurtleSoupTimer() {
        turtleSoupTimerJob?.cancel()
        val startTimeNano = System.nanoTime() - (_turtleSoupElapsedSeconds.value * 1_000_000_000L)
        turtleSoupTimerJob = viewModelScope.launch {
            while (isActive && _turtleSoupPlayState.value != TurtleSoupPlayState.SUCCESS) {
                val nowNano = System.nanoTime()
                _turtleSoupElapsedSeconds.value = (nowNano - startTimeNano) / 1_000_000_000L
                delay(500)
            }
        }
    }

    fun unlockTurtleSoupQuestion(questionIndex: Int) {
        if (_turtleSoupPlayState.value != TurtleSoupPlayState.INVESTIGATING) return
        if (_turtleSoupUnlockedQuestions.value.contains(questionIndex)) return
        if (_turtleSoupRemainingChances.value <= 0) return

        SoundManager.playClick()
        _turtleSoupRemainingChances.value = _turtleSoupRemainingChances.value - 1
        _turtleSoupUsedChances.value = _turtleSoupUsedChances.value + 1
        _turtleSoupUnlockedQuestions.value = _turtleSoupUnlockedQuestions.value + questionIndex

        val currentPuzzle = _turtleSoupCurrentPuzzle.value
        if (currentPuzzle != null && currentPuzzle.questions.getOrNull(questionIndex)?.isCore == true) {
            SoundManager.playSuccess()
        }
    }

    fun selectTurtleSoupSlotOption(slotIndex: Int, optionIndex: Int) {
        val current = _turtleSoupSelectedSlots.value.toMutableMap()
        current[slotIndex] = optionIndex
        _turtleSoupSelectedSlots.value = current
        SoundManager.playClick()
    }

    fun startTurtleSoupSolving() {
        if (_turtleSoupPlayState.value != TurtleSoupPlayState.INVESTIGATING) return
        SoundManager.playClick()
        _turtleSoupPlayState.value = TurtleSoupPlayState.SOLVING
    }

    fun backToTurtleSoupInvestigate() {
        if (_turtleSoupPlayState.value != TurtleSoupPlayState.SOLVING) return
        SoundManager.playClick()
        _turtleSoupPlayState.value = TurtleSoupPlayState.INVESTIGATING
    }

    fun submitTurtleSoupDeduction() {
        val puzzle = _turtleSoupCurrentPuzzle.value ?: return
        val slots = puzzle.slotDeduction.slots
        val selected = _turtleSoupSelectedSlots.value

        // 驗證是否全部正確
        val isAllCorrect = slots.indices.all { idx ->
            selected[idx] == slots[idx].correctIndex
        }

        if (isAllCorrect) {
            // 通關成功
            turtleSoupTimerJob?.cancel()
            val (score, stars) = TurtleSoupRepository.calculateScoreAndStars(
                difficulty = puzzle.difficulty,
                usedChances = _turtleSoupUsedChances.value,
                remainingChances = _turtleSoupRemainingChances.value,
                elapsedSeconds = _turtleSoupElapsedSeconds.value,
                usedAdReward = _turtleSoupUsedAdReward.value
            )

            _turtleSoupFinalScore.value = score
            _turtleSoupFinalStars.value = stars
            _turtleSoupPlayState.value = TurtleSoupPlayState.SUCCESS
            SoundManager.playWin()

            // 儲存至本機存檔
            val app = getApplication<Application>()
            val updatedSave = TurtleSoupRepository.savePuzzleCleared(
                context = app,
                puzzleId = puzzle.id,
                difficulty = puzzle.difficulty,
                stars = stars,
                usedChances = _turtleSoupUsedChances.value,
                score = score
            )
            _turtleSoupSaveData.value = updatedSave

            // 寫入 Room 排行榜
            viewModelScope.launch {
                val record = ScoreRecord(
                    playerName = _playerName.value,
                    categoryKey = _selectedCategory.value.key,
                    gameTypeKey = GameType.TURTLE_SOUP.key,
                    difficultyKey = _selectedDifficulty.value.key,
                    timeMillis = _turtleSoupElapsedSeconds.value * 1000L,
                    score = score,
                    wrongCount = _turtleSoupUsedChances.value,
                    timestamp = System.currentTimeMillis()
                )
                repository.insertScore(record)
            }
        } else {
            // 答錯：扣除 2 次機會，退回 INVESTIGATING 並提示錯誤
            SoundManager.playError()
            _turtleSoupRemainingChances.value = (_turtleSoupRemainingChances.value - 2).coerceAtLeast(0)
            _turtleSoupUsedChances.value = _turtleSoupUsedChances.value + 2
            _turtleSoupIsDeductionError.value = true

            viewModelScope.launch {
                delay(600)
                _turtleSoupIsDeductionError.value = false
                _turtleSoupPlayState.value = TurtleSoupPlayState.INVESTIGATING
            }
        }
    }

    fun watchAdForTurtleSoupChances(activity: Activity?) {
        AdManager.showRewardedAd(activity) {
            val rewardCount = 1 // 依指示：觀看廣告 1 次 = 加次數 1 次
            _turtleSoupRemainingChances.value = _turtleSoupRemainingChances.value + rewardCount
            _turtleSoupUsedAdReward.value = true
            SoundManager.playSuccess()
        }
    }

    fun giveUpTurtleSoupGame(activity: Activity? = null) {
        val wasActive = (_turtleSoupPlayState.value == TurtleSoupPlayState.INVESTIGATING || _turtleSoupPlayState.value == TurtleSoupPlayState.SOLVING)
        turtleSoupTimerJob?.cancel()
        _turtleSoupPlayState.value = TurtleSoupPlayState.PUZZLE_SELECT
        if (wasActive) {
            AdManager.recordGameInterrupted(activity)
        }
    }

    fun restartTurtleSoupPuzzle(activity: Activity? = null) {
        val wasActive = (_turtleSoupPlayState.value == TurtleSoupPlayState.INVESTIGATING || _turtleSoupPlayState.value == TurtleSoupPlayState.SOLVING)
        turtleSoupTimerJob?.cancel()
        _turtleSoupPlayState.value = TurtleSoupPlayState.PUZZLE_SELECT
        if (wasActive) {
            AdManager.recordGameInterrupted(activity)
        }
    }

    // ==========================================
    // --- Avatar Whack (打那個誰反應戰) Logic ---
    // ==========================================
    fun setupAvatarWhackGame(difficulty: GameDifficulty) {
        whackTimerJob?.cancel()
        whackLoopJob?.cancel()
        val config = WhackDifficultyConfig.getConfig(difficulty)
        _whackConfig.value = config
        _whackStatus.value = GameStatus.IDLE
        _whackScore.value = 0
        _whackCombo.value = 0
        _whackMaxCombo.value = 0
        _whackHits.value = 0
        _whackMisses.value = 0
        _whackBombHits.value = 0
        _whackRemainingMs.value = config.gameDurationMs
        _whackLastCompletedScore.value = null
        _whackHoles.value = List(config.totalHoles) { idx ->
            WhackHoleState(holeIndex = idx)
        }
    }

    fun startAvatarWhackGame() {
        whackTimerJob?.cancel()
        whackLoopJob?.cancel()
        val diff = _selectedDifficulty.value
        val config = WhackDifficultyConfig.getConfig(diff)
        _whackConfig.value = config
        _whackScore.value = 0
        _whackCombo.value = 0
        _whackMaxCombo.value = 0
        _whackHits.value = 0
        _whackMisses.value = 0
        _whackBombHits.value = 0
        _whackRemainingMs.value = config.gameDurationMs
        _whackLastCompletedScore.value = null
        _whackHoles.value = List(config.totalHoles) { idx ->
            WhackHoleState(holeIndex = idx)
        }
        _whackStatus.value = GameStatus.PLAYING

        val startTime = System.currentTimeMillis()
        val duration = config.gameDurationMs

        // 1. 全局遊戲倒數計時器
        whackTimerJob = viewModelScope.launch {
            while (isActive && _whackStatus.value == GameStatus.PLAYING) {
                val elapsed = System.currentTimeMillis() - startTime
                val remaining = (duration - elapsed).coerceAtLeast(0L)
                _whackRemainingMs.value = remaining

                if (remaining <= 0L) {
                    finishAvatarWhackGame()
                    break
                }
                delay(50)
            }
        }

        // 2. 出擊與縮回排程循環
        whackLoopJob = viewModelScope.launch {
            while (isActive && _whackStatus.value == GameStatus.PLAYING) {
                spawnAvatarsRound()
                delay(config.spawnIntervalMs)
            }
        }
    }

    private fun spawnAvatarsRound() {
        val config = _whackConfig.value
        val currentHoles = _whackHoles.value
        val availableHoles = currentHoles.filter { !it.isPopping && !it.isHit }
        if (availableHoles.isEmpty()) return

        val spawnCount = config.simultaneousTargets.coerceAtMost(availableHoles.size)
        val selectedHoles = availableHoles.shuffled().take(spawnCount)
        val staggerDelay = config.staggerDelayMs

        viewModelScope.launch {
            for ((index, hole) in selectedHoles.withIndex()) {
                if (!isActive || _whackStatus.value != GameStatus.PLAYING) break

                // 若非第一個目標，則短暫交錯延遲後依序冒出，避免同一瞬間全部出現
                if (index > 0 && staggerDelay > 0L) {
                    delay(staggerDelay)
                    if (!isActive || _whackStatus.value != GameStatus.PLAYING) break
                }

                // 確認該洞口目前未被佔用
                val latestHoles = _whackHoles.value
                val targetHole = latestHoles.getOrNull(hole.holeIndex) ?: continue
                if (targetHole.isPopping || targetHole.isHit) continue

                val now = System.currentTimeMillis()
                val rand = Math.random().toFloat()
                val isBomb = rand < config.bombProb
                val isBonus = !isBomb && rand < (config.bombProb + config.bonusProb)
                val isFakeOut = !isBomb && !isBonus && (Math.random().toFloat() < config.fakeOutProb)

                val type = when {
                    isBomb -> AvatarType.BOMB
                    isBonus -> AvatarType.BONUS
                    else -> AvatarType.NORMAL
                }

                val expression = if (isFakeOut) AvatarExpression.FAKE_OUT else AvatarExpression.NORMAL
                val avatarIdx = AvatarCatalog.getRandomAvatarIndex()
                val stayMs = config.calculateStayDuration(isFakeOut)

                val newHoleState = WhackHoleState(
                    holeIndex = hole.holeIndex,
                    avatar = CharacterAvatar(
                        id = "avatar_${hole.holeIndex}_$now",
                        avatarIndex = avatarIdx,
                        type = type,
                        expression = expression
                    ),
                    isPopping = true,
                    isHit = false,
                    isFakeOut = isFakeOut,
                    spawnTimeMs = now,
                    stayDurationMs = stayMs
                )
                val updatedList = latestHoles.toMutableList()
                updatedList[hole.holeIndex] = newHoleState
                _whackHoles.value = updatedList

                // 啟動單個洞口超時自動縮回（依各自的 stayMs，因此會依序縮回）
                launch {
                    delay(stayMs)
                    val current = _whackHoles.value.getOrNull(hole.holeIndex)
                    if (current != null && current.isPopping && !current.isHit) {
                        // 若是正常/黃金目標且玩家沒打到，判定為漏打 (Miss)，重置 Combo
                        if (current.avatar?.type == AvatarType.NORMAL || current.avatar?.type == AvatarType.BONUS) {
                            if (!current.isFakeOut) {
                                _whackCombo.value = 0
                                _whackMisses.value = _whackMisses.value + 1
                            }
                        }
                        // 縮回洞中
                        val resetHole = WhackHoleState(holeIndex = hole.holeIndex)
                        val list = _whackHoles.value.toMutableList()
                        list[hole.holeIndex] = resetHole
                        _whackHoles.value = list
                    }
                }
            }
        }
    }

    fun onWhackHoleTapped(holeIndex: Int) {
        if (_whackStatus.value != GameStatus.PLAYING) return
        val currentHoles = _whackHoles.value
        val hole = currentHoles.getOrNull(holeIndex) ?: return
        if (!hole.isPopping || hole.isHit) return

        val avatar = hole.avatar ?: return
        val list = currentHoles.toMutableList()

        when (avatar.type) {
            AvatarType.BOMB -> {
                // 誤擊炸彈：扣分、中斷 Combo、震動
                SoundManager.playError()
                triggerVibration(150L)
                _whackScore.value = (_whackScore.value - 200).coerceAtLeast(0)
                _whackCombo.value = 0
                _whackBombHits.value = _whackBombHits.value + 1
                list[holeIndex] = hole.copy(isHit = true)
                _whackHoles.value = list
            }
            AvatarType.BONUS -> {
                // 擊中幸運黃金星：高額加分 + Combo
                SoundManager.playWin()
                val currentCombo = _whackCombo.value + 1
                _whackCombo.value = currentCombo
                if (currentCombo > _whackMaxCombo.value) {
                    _whackMaxCombo.value = currentCombo
                }
                val gain = 250 + (currentCombo * 30)
                _whackScore.value = _whackScore.value + gain
                _whackHits.value = _whackHits.value + 1
                list[holeIndex] = hole.copy(isHit = true, avatar = avatar.copy(expression = AvatarExpression.HIT))
                _whackHoles.value = list
            }
            AvatarType.NORMAL -> {
                if (hole.isFakeOut) {
                    // 誤擊假動作：判定為打錯，不扣分、中斷 Combo、計入 1 次失誤、播放錯誤音效與震動
                    SoundManager.playError()
                    triggerVibration(120L)
                    _whackCombo.value = 0
                    _whackMisses.value = _whackMisses.value + 1
                    list[holeIndex] = hole.copy(isHit = true, avatar = avatar.copy(expression = AvatarExpression.HIT))
                    _whackHoles.value = list
                } else {
                    // 正常目標命中
                    SoundManager.playSuccess()
                    val currentCombo = _whackCombo.value + 1
                    _whackCombo.value = currentCombo
                    if (currentCombo > _whackMaxCombo.value) {
                        _whackMaxCombo.value = currentCombo
                    }
                    val base = 100
                    val comboBonus = currentCombo * 20
                    _whackScore.value = _whackScore.value + base + comboBonus
                    _whackHits.value = _whackHits.value + 1
                    list[holeIndex] = hole.copy(isHit = true, avatar = avatar.copy(expression = AvatarExpression.HIT))
                    _whackHoles.value = list
                }
            }
        }

        // 擊中後短暫停頓 400ms 後縮回
        viewModelScope.launch {
            delay(400)
            val updated = _whackHoles.value.toMutableList()
            if (updated.indices.contains(holeIndex) && updated[holeIndex].isHit) {
                updated[holeIndex] = WhackHoleState(holeIndex = holeIndex)
                _whackHoles.value = updated
            }
        }
    }

    private fun finishAvatarWhackGame() {
        whackTimerJob?.cancel()
        whackLoopJob?.cancel()
        _whackStatus.value = GameStatus.COMPLETED
        val finalScore = _whackScore.value
        _whackLastCompletedScore.value = finalScore
        SoundManager.playWin()

        viewModelScope.launch {
            val record = ScoreRecord(
                playerName = _playerName.value,
                categoryKey = _selectedCategory.value.key,
                gameTypeKey = GameType.AVATAR_WHACK.key,
                difficultyKey = _selectedDifficulty.value.key,
                timeMillis = _whackConfig.value.gameDurationMs,
                score = finalScore,
                wrongCount = _whackMisses.value + _whackBombHits.value,
                timestamp = System.currentTimeMillis()
            )
            repository.insertScore(record)
        }
    }

    fun resetAvatarWhackGame() {
        setupAvatarWhackGame(_selectedDifficulty.value)
    }

    // ==========================================
    // --- Stroop Effect (斯特魯普效應) Logic ---
    // ==========================================
    fun setupStroopGame(difficulty: GameDifficulty) {
        stroopGameTimerJob?.cancel()
        stroopQuestionTimerJob?.cancel()
        val inst = StroopGenerator.pickRoundInstruction(difficulty)
        _stroopRoundInstruction.value = inst
        _stroopStatus.value = GameStatus.IDLE
        _stroopScore.value = 0
        _stroopCombo.value = 0
        _stroopMaxCombo.value = 0
        _stroopCorrectCount.value = 0
        _stroopWrongCount.value = 0
        _stroopRemainingGameTimeMs.value = 45_000L
        _stroopQuestionTimeProgress.value = 1f
        _stroopIsWrongFlash.value = false
        _stroopLastCompletedScore.value = null
        _stroopCurrentQuestion.value = StroopGenerator.generateQuestion(difficulty, inst)
    }

    fun startStroopGame() {
        stroopGameTimerJob?.cancel()
        stroopQuestionTimerJob?.cancel()
        val diff = _selectedDifficulty.value
        val inst = _stroopRoundInstruction.value ?: StroopGenerator.pickRoundInstruction(diff)
        _stroopRoundInstruction.value = inst
        _stroopScore.value = 0
        _stroopCombo.value = 0
        _stroopMaxCombo.value = 0
        _stroopCorrectCount.value = 0
        _stroopWrongCount.value = 0
        _stroopRemainingGameTimeMs.value = 45_000L
        _stroopIsWrongFlash.value = false
        _stroopLastCompletedScore.value = null
        _stroopStatus.value = GameStatus.PLAYING

        nextStroopQuestion()

        val startTime = System.currentTimeMillis()
        val duration = 45_000L

        // 1. 全局 45 秒倒數
        stroopGameTimerJob = viewModelScope.launch {
            while (isActive && _stroopStatus.value == GameStatus.PLAYING) {
                val elapsed = System.currentTimeMillis() - startTime
                val remaining = (duration - elapsed).coerceAtLeast(0L)
                _stroopRemainingGameTimeMs.value = remaining

                if (remaining <= 0L) {
                    finishStroopGame()
                    break
                }
                delay(50)
            }
        }
    }

    private fun nextStroopQuestion() {
        stroopQuestionTimerJob?.cancel()
        if (_stroopStatus.value != GameStatus.PLAYING) return

        val diff = _selectedDifficulty.value
        val inst = _stroopRoundInstruction.value ?: StroopGenerator.pickRoundInstruction(diff)
        val q = StroopGenerator.generateQuestion(diff, inst)
        _stroopCurrentQuestion.value = q
        _stroopQuestionRemainingMs.value = q.timeLimitMs
        _stroopQuestionTimeProgress.value = 1f

        val qStartTime = System.currentTimeMillis()
        val qDuration = q.timeLimitMs

        stroopQuestionTimerJob = viewModelScope.launch {
            while (isActive && _stroopStatus.value == GameStatus.PLAYING) {
                val elapsed = System.currentTimeMillis() - qStartTime
                val remaining = (qDuration - elapsed).coerceAtLeast(0L)
                _stroopQuestionRemainingMs.value = remaining
                _stroopQuestionTimeProgress.value = (remaining.toFloat() / qDuration.toFloat()).coerceIn(0f, 1f)

                if (remaining <= 0L) {
                    // 本題超時：視為答錯，扣分並進入下一題
                    SoundManager.playError()
                    _stroopCombo.value = 0
                    _stroopWrongCount.value = _stroopWrongCount.value + 1
                    _stroopScore.value = (_stroopScore.value - 50).coerceAtLeast(0)
                    nextStroopQuestion()
                    break
                }
                delay(30)
            }
        }
    }

    fun onStroopOptionSelected(option: StroopOption) {
        if (_stroopStatus.value != GameStatus.PLAYING) return
        val currentQ = _stroopCurrentQuestion.value ?: return

        if (option.isCorrect) {
            // 答對！
            SoundManager.playSuccess()
            val currentCombo = _stroopCombo.value + 1
            _stroopCombo.value = currentCombo
            if (currentCombo > _stroopMaxCombo.value) {
                _stroopMaxCombo.value = currentCombo
            }
            val speedBonus = (_stroopQuestionTimeProgress.value * 50).toInt()
            val comboBonus = currentCombo * 15
            _stroopScore.value = _stroopScore.value + 100 + speedBonus + comboBonus
            _stroopCorrectCount.value = _stroopCorrectCount.value + 1
            nextStroopQuestion()
        } else {
            // 答錯！
            SoundManager.playError()
            _stroopCombo.value = 0
            _stroopWrongCount.value = _stroopWrongCount.value + 1
            _stroopScore.value = (_stroopScore.value - 50).coerceAtLeast(0)
            _stroopIsWrongFlash.value = true

            viewModelScope.launch {
                delay(350)
                _stroopIsWrongFlash.value = false
                nextStroopQuestion()
            }
        }
    }

    private fun finishStroopGame() {
        stroopGameTimerJob?.cancel()
        stroopQuestionTimerJob?.cancel()
        _stroopStatus.value = GameStatus.COMPLETED
        val finalScore = _stroopScore.value
        _stroopLastCompletedScore.value = finalScore
        SoundManager.playWin()

        viewModelScope.launch {
            val record = ScoreRecord(
                playerName = _playerName.value,
                categoryKey = _selectedCategory.value.key,
                gameTypeKey = GameType.STROOP_EFFECT.key,
                difficultyKey = _selectedDifficulty.value.key,
                timeMillis = 45_000L,
                score = finalScore,
                wrongCount = _stroopWrongCount.value,
                timestamp = System.currentTimeMillis()
            )
            repository.insertScore(record)
        }
    }

    fun resetStroopGame() {
        setupStroopGame(_selectedDifficulty.value)
    }

    // ==========================================
    // Cat Trap (喵影圍捕：別想逃！) 狀態管理
    // ==========================================

    private val _catTrapInstance = MutableStateFlow(CatTrapGame())

    private val _catTrapStatus = MutableStateFlow(CatTrapGameStatus.IDLE)
    val catTrapStatus: StateFlow<CatTrapGameStatus> = _catTrapStatus.asStateFlow()

    private val _catTrapCatPos = MutableStateFlow(HexCoord(5, 5))
    val catTrapCatPos: StateFlow<HexCoord> = _catTrapCatPos.asStateFlow()

    private val _catTrapCatEmotion = MutableStateFlow(CatEmotion.IDLE)
    val catTrapCatEmotion: StateFlow<CatEmotion> = _catTrapCatEmotion.asStateFlow()

    private val _catTrapGrid = MutableStateFlow<Map<HexCoord, HexCellType>>(emptyMap())
    val catTrapGrid: StateFlow<Map<HexCoord, HexCellType>> = _catTrapGrid.asStateFlow()

    private val _catTrapSteps = MutableStateFlow(0)
    val catTrapSteps: StateFlow<Int> = _catTrapSteps.asStateFlow()

    private val _catTrapMode = MutableStateFlow<CatTrapMode>(CatTrapMode.LevelMode(1))
    val catTrapMode: StateFlow<CatTrapMode> = _catTrapMode.asStateFlow()

    private val _catTrapSelectedBreed = MutableStateFlow(CatBreed.ORANGE_TABBY)
    val catTrapSelectedBreed: StateFlow<CatBreed> = _catTrapSelectedBreed.asStateFlow()

    private val _catTrapFreezeCount = MutableStateFlow(2)
    val catTrapFreezeCount: StateFlow<Int> = _catTrapFreezeCount.asStateFlow()

    private val _catTrapDoubleBlockCount = MutableStateFlow(2)
    val catTrapDoubleBlockCount: StateFlow<Int> = _catTrapDoubleBlockCount.asStateFlow()

    private val _catTrapRadarCount = MutableStateFlow(3)
    val catTrapRadarCount: StateFlow<Int> = _catTrapRadarCount.asStateFlow()

    private val _catTrapIsFreezeActive = MutableStateFlow(false)
    val catTrapIsFreezeActive: StateFlow<Boolean> = _catTrapIsFreezeActive.asStateFlow()

    private val _catTrapDoubleBlockRemaining = MutableStateFlow(0)
    val catTrapDoubleBlockRemaining: StateFlow<Int> = _catTrapDoubleBlockRemaining.asStateFlow()

    private val _catTrapIsRadarHighlit = MutableStateFlow(false)
    val catTrapIsRadarHighlit: StateFlow<Boolean> = _catTrapIsRadarHighlit.asStateFlow()

    private val _catTrapEscapePath = MutableStateFlow<List<HexCoord>>(emptyList())
    val catTrapEscapePath: StateFlow<List<HexCoord>> = _catTrapEscapePath.asStateFlow()

    private val _catTrapStars = MutableStateFlow(0)
    val catTrapStars: StateFlow<Int> = _catTrapStars.asStateFlow()

    private val _catTrapScore = MutableStateFlow(0)
    val catTrapScore: StateFlow<Int> = _catTrapScore.asStateFlow()

    private val _catTrapShowBriefingDialog = MutableStateFlow(false)
    val catTrapShowBriefingDialog: StateFlow<Boolean> = _catTrapShowBriefingDialog.asStateFlow()

    private val _catTrapShowRewardAdDialog = MutableStateFlow(false)
    val catTrapShowRewardAdDialog: StateFlow<Boolean> = _catTrapShowRewardAdDialog.asStateFlow()

    private val _catTrapPendingRewardTool = MutableStateFlow<CatTrapTool?>(null)
    val catTrapPendingRewardTool: StateFlow<CatTrapTool?> = _catTrapPendingRewardTool.asStateFlow()

    fun startCatTrapGame(mode: CatTrapMode = CatTrapMode.LevelMode(1)) {
        SoundManager.onGameSwitched()
        _selectedCategory.value = GameCategory.BRAIN
        _selectedGameType.value = GameType.CAT_TRAP
        _catTrapMode.value = mode
        val game = CatTrapGame(mode = mode, selectedBreed = _catTrapSelectedBreed.value)
        _catTrapInstance.value = game
        syncCatTrapStateFromGame(game)
        loadLeaderboard(GameCategory.BRAIN.key, GameType.CAT_TRAP.key, _selectedDifficulty.value.key)
        _currentScreen.value = ScreenState.CAT_TRAP_GAME
    }

    private fun syncCatTrapStateFromGame(game: CatTrapGame) {
        _catTrapStatus.value = game.status
        _catTrapCatPos.value = game.catPos
        _catTrapCatEmotion.value = game.catEmotion
        _catTrapGrid.value = game.grid.toMap()
        _catTrapSteps.value = game.stepsTaken
        _catTrapFreezeCount.value = game.freezeToolCount
        _catTrapDoubleBlockCount.value = game.doubleBlockToolCount
        _catTrapRadarCount.value = game.radarToolCount
        _catTrapIsFreezeActive.value = game.isFreezeActive
        _catTrapDoubleBlockRemaining.value = game.doubleBlockRemaining
        _catTrapIsRadarHighlit.value = game.isRadarHighlit
        _catTrapEscapePath.value = game.currentEscapePath
        _catTrapStars.value = game.calculateStars()
        _catTrapScore.value = game.calculateScore()
    }

    fun onCatTrapCellClicked(coord: HexCoord) {
        val game = _catTrapInstance.value
        val success = game.onCellClicked(coord)
        if (success) {
            SoundManager.playClick()
            syncCatTrapStateFromGame(game)

            // 若達成勝利，寫入排行榜資料庫
            if (game.status == CatTrapGameStatus.VICTORY) {
                SoundManager.playSuccess()
                val finalScore = game.calculateScore()
                viewModelScope.launch {
                    val record = ScoreRecord(
                        playerName = _playerName.value,
                        categoryKey = GameCategory.BRAIN.key,
                        gameTypeKey = GameType.CAT_TRAP.key,
                        difficultyKey = _selectedDifficulty.value.key,
                        timeMillis = 0L,
                        score = finalScore,
                        wrongCount = game.stepsTaken,
                        timestamp = System.currentTimeMillis()
                    )
                    repository.insertScore(record)
                    loadLeaderboard(GameCategory.BRAIN.key, GameType.CAT_TRAP.key, _selectedDifficulty.value.key)
                }
            } else if (game.status == CatTrapGameStatus.DEFEAT) {
                SoundManager.playError()
            }
        }
    }

    fun useCatTrapTool(tool: CatTrapTool) {
        val game = _catTrapInstance.value
        val success = when (tool) {
            CatTrapTool.FREEZE -> game.useFreezeTool()
            CatTrapTool.DOUBLE_BLOCK -> game.useDoubleBlockTool()
            CatTrapTool.RADAR -> game.useRadarTool()
        }
        if (success) {
            SoundManager.playClick()
            syncCatTrapStateFromGame(game)
        } else {
            val count = when (tool) {
                CatTrapTool.FREEZE -> game.freezeToolCount
                CatTrapTool.DOUBLE_BLOCK -> game.doubleBlockToolCount
                CatTrapTool.RADAR -> game.radarToolCount
            }
            if (count <= 0) {
                _catTrapPendingRewardTool.value = tool
                _catTrapShowRewardAdDialog.value = true
            }
        }
    }

    fun undoCatTrap() {
        val game = _catTrapInstance.value
        if (game.undo()) {
            SoundManager.playClick()
            syncCatTrapStateFromGame(game)
        }
    }

    fun selectCatTrapBreed(breed: CatBreed) {
        _catTrapSelectedBreed.value = breed
        _catTrapInstance.value.selectedBreed = breed
        _catTrapCatPos.value = _catTrapInstance.value.catPos
    }

    fun restartCurrentCatTrapLevel() {
        val game = _catTrapInstance.value
        game.startNewGame()
        syncCatTrapStateFromGame(game)
    }

    fun nextCatTrapLevel() {
        val currentMode = _catTrapMode.value
        if (currentMode is CatTrapMode.LevelMode) {
            val nextLvlId = if (currentMode.levelId < CatTrapLevels.TOTAL_LEVELS) currentMode.levelId + 1 else 1
            startCatTrapGame(CatTrapMode.LevelMode(nextLvlId))
        } else {
            restartCurrentCatTrapLevel()
        }
    }

    fun openCatTrapBriefingDialog() {
        _catTrapShowBriefingDialog.value = true
    }

    fun closeCatTrapBriefingDialog() {
        _catTrapShowBriefingDialog.value = false
    }

    fun dismissCatTrapRewardDialog() {
        _catTrapShowRewardAdDialog.value = false
        _catTrapPendingRewardTool.value = null
    }

    fun watchAdForCatTrapTool(activity: Activity) {
        val tool = _catTrapPendingRewardTool.value ?: return
        dismissCatTrapRewardDialog()
        AdManager.showRewardedAd(activity) {
            val game = _catTrapInstance.value
            game.addToolCount(tool, 1)
            syncCatTrapStateFromGame(game)
            SoundManager.playSuccess()
        }
    }

    // ==========================================
    // Emoji Riddle (《Emoji 腦洞大猜謎》) 狀態管理 (方案 G-A + R1)
    // ==========================================

    private var emojiRiddleEngine: EmojiRiddleGame? = null

    private val _emojiRiddleStatus = MutableStateFlow(EmojiRiddleStatus.IDLE)
    val emojiRiddleStatus: StateFlow<EmojiRiddleStatus> = _emojiRiddleStatus.asStateFlow()

    private val _emojiRiddleMode = MutableStateFlow(EmojiRiddlePlayMode.ENDLESS_STAGE)
    val emojiRiddleMode: StateFlow<EmojiRiddlePlayMode> = _emojiRiddleMode.asStateFlow()

    private val _emojiRiddleDuration = MutableStateFlow(EmojiRiddleDuration.THREE_MIN)
    val emojiRiddleDuration: StateFlow<EmojiRiddleDuration> = _emojiRiddleDuration.asStateFlow()

    private val _emojiRiddleCategory = MutableStateFlow(EmojiRiddleCategory.ALL)
    val emojiRiddleCategory: StateFlow<EmojiRiddleCategory> = _emojiRiddleCategory.asStateFlow()

    private val _emojiRiddleQuestionDifficulty = MutableStateFlow<GameDifficulty?>(GameDifficulty.BEGINNER)
    val emojiRiddleQuestionDifficulty: StateFlow<GameDifficulty?> = _emojiRiddleQuestionDifficulty.asStateFlow()

    private val _emojiRiddleCurrent = MutableStateFlow<EmojiRiddleItem?>(null)
    val emojiRiddleCurrent: StateFlow<EmojiRiddleItem?> = _emojiRiddleCurrent.asStateFlow()

    private val _emojiRiddleSlots = MutableStateFlow<List<AnswerSlot>>(emptyList())
    val emojiRiddleSlots: StateFlow<List<AnswerSlot>> = _emojiRiddleSlots.asStateFlow()

    private val _emojiRiddleKeycaps = MutableStateFlow<List<KeycapTile>>(emptyList())
    val emojiRiddleKeycaps: StateFlow<List<KeycapTile>> = _emojiRiddleKeycaps.asStateFlow()

    private val _emojiRiddleScore = MutableStateFlow(0)
    val emojiRiddleScore: StateFlow<Int> = _emojiRiddleScore.asStateFlow()

    private val _emojiRiddleCombo = MutableStateFlow(0)
    val emojiRiddleCombo: StateFlow<Int> = _emojiRiddleCombo.asStateFlow()

    private val _emojiRiddleMaxCombo = MutableStateFlow(0)
    val emojiRiddleMaxCombo: StateFlow<Int> = _emojiRiddleMaxCombo.asStateFlow()

    private val _emojiRiddleSolvedInRound = MutableStateFlow(0)
    val emojiRiddleSolvedInRound: StateFlow<Int> = _emojiRiddleSolvedInRound.asStateFlow()

    private val _emojiRiddleRemainingMs = MutableStateFlow(EmojiRiddleDuration.THREE_MIN.durationMillis)
    val emojiRiddleRemainingMs: StateFlow<Long> = _emojiRiddleRemainingMs.asStateFlow()

    private val _emojiRiddleRevealCount = MutableStateFlow(EmojiRiddleGame.INITIAL_FREE_REVEAL_COUNT)
    val emojiRiddleRevealCount: StateFlow<Int> = _emojiRiddleRevealCount.asStateFlow()

    private val _emojiRiddleMistCount = MutableStateFlow(EmojiRiddleGame.INITIAL_FREE_MIST_COUNT)
    val emojiRiddleMistCount: StateFlow<Int> = _emojiRiddleMistCount.asStateFlow()

    private val _emojiRiddleSkipCount = MutableStateFlow(EmojiRiddleGame.INITIAL_FREE_SKIP_COUNT)
    val emojiRiddleSkipCount: StateFlow<Int> = _emojiRiddleSkipCount.asStateFlow()

    private val _emojiRiddleWrongShake = MutableStateFlow(false)
    val emojiRiddleWrongShake: StateFlow<Boolean> = _emojiRiddleWrongShake.asStateFlow()

    private val _emojiRiddleLastEarnedPoints = MutableStateFlow(0)
    val emojiRiddleLastEarnedPoints: StateFlow<Int> = _emojiRiddleLastEarnedPoints.asStateFlow()

    private val _emojiRiddleCategorySolvedCount = MutableStateFlow(0)
    val emojiRiddleCategorySolvedCount: StateFlow<Int> = _emojiRiddleCategorySolvedCount.asStateFlow()

    private val _emojiRiddleCategoryTotalCount = MutableStateFlow(0)
    val emojiRiddleCategoryTotalCount: StateFlow<Int> = _emojiRiddleCategoryTotalCount.asStateFlow()

    private val _emojiRiddleHistory = MutableStateFlow<List<SolvedRiddleHistoryItem>>(emptyList())
    val emojiRiddleHistory: StateFlow<List<SolvedRiddleHistoryItem>> = _emojiRiddleHistory.asStateFlow()

    private val _emojiRiddleStars = MutableStateFlow(1)
    val emojiRiddleStars: StateFlow<Int> = _emojiRiddleStars.asStateFlow()

    private val _emojiRiddleShowBriefing = MutableStateFlow(false)
    val emojiRiddleShowBriefing: StateFlow<Boolean> = _emojiRiddleShowBriefing.asStateFlow()

    private val _emojiRiddlePendingAdTool = MutableStateFlow<EmojiRiddleTool?>(null)
    val emojiRiddlePendingAdTool: StateFlow<EmojiRiddleTool?> = _emojiRiddlePendingAdTool.asStateFlow()

    private fun getOrCreateEmojiRiddleEngine(): EmojiRiddleGame {
        emojiRiddleEngine?.let { return it }
        val riddles = EmojiRiddleRepository.loadFromContext(getApplication())
        val savedIds = settingsStore.loadEmojiRiddleSolvedIds()
        return EmojiRiddleGame(allRiddles = riddles, initialSolvedIds = savedIds).also {
            emojiRiddleEngine = it
        }
    }

    fun startEmojiRiddleGame(
        initialQuestionDifficulty: GameDifficulty? = _selectedDifficulty.value,
        mode: EmojiRiddlePlayMode = _emojiRiddleMode.value,
        duration: EmojiRiddleDuration = _emojiRiddleDuration.value,
        category: EmojiRiddleCategory = _emojiRiddleCategory.value
    ) {
        markGameAsViewed(GameType.EMOJI_RIDDLE)
        SoundManager.onGameSwitched()
        emojiRiddleTimerJob?.cancel()
        _selectedCategory.value = GameCategory.BRAIN
        _selectedGameType.value = GameType.EMOJI_RIDDLE
        val engine = getOrCreateEmojiRiddleEngine()
        // 改為先進入開局介紹與次選單大廳 (LOBBY)，等玩家選好主題／模式並按下「開始遊戲」才開局！
        engine.enterLobby(
            mode = mode,
            selectedDuration = duration,
            category = category,
            difficultyFilter = initialQuestionDifficulty
        )
        syncEmojiRiddleState(engine)
        _emojiRiddleRemainingMs.value = duration.durationMillis

        val lbDiff = duration.leaderboardDifficulty
        _leaderboardDifficulty.value = lbDiff
        loadLeaderboard(GameCategory.BRAIN.key, GameType.EMOJI_RIDDLE.key, lbDiff.key)
        _currentScreen.value = ScreenState.EMOJI_RIDDLE_GAME
    }

    /**
     * 從開局次選單大廳點擊「開始遊戲」正式開局
     */
    fun launchEmojiRiddleFromLobby() {
        SoundManager.playTapConfirm()
        val engine = getOrCreateEmojiRiddleEngine()
        engine.startSession(
            mode = _emojiRiddleMode.value,
            selectedDuration = _emojiRiddleDuration.value,
            category = _emojiRiddleCategory.value,
            difficultyFilter = _emojiRiddleQuestionDifficulty.value
        )
        syncEmojiRiddleState(engine)
        val lbDiff = _emojiRiddleDuration.value.leaderboardDifficulty
        _leaderboardDifficulty.value = lbDiff
        loadLeaderboard(GameCategory.BRAIN.key, GameType.EMOJI_RIDDLE.key, lbDiff.key)
        restartEmojiRiddleTimerIfNeeded()
    }

    /**
     * 從遊玩畫面返回次選單大廳
     */
    fun returnToEmojiRiddleLobby() {
        emojiRiddleTimerJob?.cancel()
        val engine = getOrCreateEmojiRiddleEngine()
        engine.enterLobby(
            mode = _emojiRiddleMode.value,
            selectedDuration = _emojiRiddleDuration.value,
            category = _emojiRiddleCategory.value,
            difficultyFilter = _emojiRiddleQuestionDifficulty.value
        )
        syncEmojiRiddleState(engine)
        _emojiRiddleRemainingMs.value = _emojiRiddleDuration.value.durationMillis
    }

    private fun restartEmojiRiddleTimerIfNeeded() {
        emojiRiddleTimerJob?.cancel()
        val engine = emojiRiddleEngine ?: return
        if (engine.playMode != EmojiRiddlePlayMode.TIMED_CHALLENGE) {
            _emojiRiddleRemainingMs.value = engine.duration.durationMillis
            return
        }
        _emojiRiddleRemainingMs.value = engine.duration.durationMillis
        emojiRiddleTimerJob = viewModelScope.launch {
            var lastTick = System.nanoTime()
            while (isActive) {
                delay(80)
                val now = System.nanoTime()
                val deltaMs = (now - lastTick) / 1_000_000L
                lastTick = now

                val currentStatus = _emojiRiddleStatus.value
                if (currentStatus == EmojiRiddleStatus.PLAYING && !_emojiRiddleShowBriefing.value) {
                    val nextRem = (_emojiRiddleRemainingMs.value - deltaMs).coerceAtLeast(0L)
                    _emojiRiddleRemainingMs.value = nextRem
                    if (nextRem <= 0L) {
                        completeEmojiRiddleSession(saveToLeaderboard = true)
                        break
                    }
                }
            }
        }
    }

    private fun syncEmojiRiddleState(engine: EmojiRiddleGame) {
        _emojiRiddleStatus.value = engine.status
        _emojiRiddleMode.value = engine.playMode
        _emojiRiddleDuration.value = engine.duration
        _emojiRiddleCategory.value = engine.selectedCategory
        _emojiRiddleQuestionDifficulty.value = engine.questionDifficultyFilter
        _emojiRiddleCurrent.value = engine.currentRiddle
        _emojiRiddleSlots.value = engine.answerSlots
        _emojiRiddleKeycaps.value = engine.keycaps
        _emojiRiddleScore.value = engine.score
        _emojiRiddleCombo.value = engine.combo
        _emojiRiddleMaxCombo.value = engine.maxCombo
        _emojiRiddleSolvedInRound.value = engine.solvedCountInRound
        _emojiRiddleRevealCount.value = engine.revealToolCount
        _emojiRiddleMistCount.value = engine.mistToolCount
        _emojiRiddleSkipCount.value = engine.skipToolCount
        _emojiRiddleWrongShake.value = engine.isWrongAnswerTriggered
        _emojiRiddleLastEarnedPoints.value = engine.lastEarnedPoints
        _emojiRiddleCategorySolvedCount.value = engine.getCategorySolvedCount(engine.selectedCategory)
        _emojiRiddleCategoryTotalCount.value = engine.getCategoryTotalCount(engine.selectedCategory)
        _emojiRiddleHistory.value = engine.roundHistory.toList()
        _emojiRiddleStars.value = calculateEmojiRiddleStars(
            mode = engine.playMode,
            duration = engine.duration,
            score = engine.score,
            solvedCount = engine.solvedCountInRound
        )
    }

    fun switchEmojiRiddlePlayMode(newMode: EmojiRiddlePlayMode) {
        if (_emojiRiddleMode.value == newMode && _emojiRiddleStatus.value != EmojiRiddleStatus.COMPLETED) return
        SoundManager.playToggle()
        val engine = getOrCreateEmojiRiddleEngine()
        if (engine.status == EmojiRiddleStatus.LOBBY || engine.status == EmojiRiddleStatus.IDLE) {
            engine.updateLobbyConfig(mode = newMode)
            syncEmojiRiddleState(engine)
        } else {
            engine.startSession(
                mode = newMode,
                selectedDuration = _emojiRiddleDuration.value,
                category = _emojiRiddleCategory.value,
                difficultyFilter = _emojiRiddleQuestionDifficulty.value
            )
            syncEmojiRiddleState(engine)
            restartEmojiRiddleTimerIfNeeded()
        }
    }

    fun selectEmojiRiddleDuration(newDuration: EmojiRiddleDuration) {
        SoundManager.playClick()
        val engine = getOrCreateEmojiRiddleEngine()
        val lbDiff = newDuration.leaderboardDifficulty
        _leaderboardDifficulty.value = lbDiff
        loadLeaderboard(GameCategory.BRAIN.key, GameType.EMOJI_RIDDLE.key, lbDiff.key)

        if (engine.status == EmojiRiddleStatus.LOBBY || engine.status == EmojiRiddleStatus.IDLE) {
            engine.updateLobbyConfig(mode = EmojiRiddlePlayMode.TIMED_CHALLENGE, selectedDuration = newDuration)
            syncEmojiRiddleState(engine)
            _emojiRiddleRemainingMs.value = newDuration.durationMillis
        } else {
            engine.startSession(
                mode = EmojiRiddlePlayMode.TIMED_CHALLENGE,
                selectedDuration = newDuration,
                category = _emojiRiddleCategory.value,
                difficultyFilter = _emojiRiddleQuestionDifficulty.value
            )
            syncEmojiRiddleState(engine)
            restartEmojiRiddleTimerIfNeeded()
        }
    }

    fun selectEmojiRiddleCategory(newCategory: EmojiRiddleCategory) {
        if (_emojiRiddleCategory.value == newCategory) return
        SoundManager.playClick()
        val engine = getOrCreateEmojiRiddleEngine()
        if (engine.status == EmojiRiddleStatus.LOBBY || engine.status == EmojiRiddleStatus.IDLE) {
            engine.updateLobbyConfig(category = newCategory)
            syncEmojiRiddleState(engine)
        } else if (engine.playMode == EmojiRiddlePlayMode.ENDLESS_STAGE) {
            engine.changeCategoryInEndless(newCategory)
            syncEmojiRiddleState(engine)
        } else {
            engine.startSession(
                mode = engine.playMode,
                selectedDuration = engine.duration,
                category = newCategory,
                difficultyFilter = engine.questionDifficultyFilter
            )
            syncEmojiRiddleState(engine)
            restartEmojiRiddleTimerIfNeeded()
        }
    }

    fun selectEmojiRiddleQuestionDifficulty(newDiff: GameDifficulty?) {
        if (_emojiRiddleQuestionDifficulty.value == newDiff) return
        SoundManager.playClick()
        val engine = getOrCreateEmojiRiddleEngine()
        engine.changeDifficultyFilter(newDiff)
        syncEmojiRiddleState(engine)
    }

    fun onEmojiRiddleKeycapClicked(keycapIndex: Int) {
        val engine = emojiRiddleEngine ?: return
        val (placed, justSolved) = engine.onKeycapTapped(keycapIndex)
        if (!placed) return

        syncEmojiRiddleState(engine)
        when {
            justSolved -> {
                SoundManager.playComboChime(engine.combo.coerceAtLeast(1))
                settingsStore.saveEmojiRiddleSolvedIds(engine.solvedRiddleIds)
            }
            engine.isWrongAnswerTriggered -> {
                SoundManager.playError()
            }
            else -> {
                SoundManager.playJadeKeycapTap()
            }
        }
    }

    fun onEmojiRiddleSlotClicked(slotIndex: Int) {
        val engine = emojiRiddleEngine ?: return
        if (engine.onAnswerSlotTapped(slotIndex)) {
            SoundManager.playTapBack()
            syncEmojiRiddleState(engine)
        }
    }

    fun clearEmojiRiddleUnlockedSlots() {
        val engine = emojiRiddleEngine ?: return
        if (engine.clearUnlockedSlots()) {
            SoundManager.playTapBack()
            syncEmojiRiddleState(engine)
        }
    }

    fun proceedEmojiRiddleNextQuestion() {
        val engine = emojiRiddleEngine ?: return
        SoundManager.playTapConfirm()
        engine.proceedAfterExplanation()
        syncEmojiRiddleState(engine)
    }

    fun useEmojiRiddleTool(tool: EmojiRiddleTool) {
        val engine = emojiRiddleEngine ?: return
        if (engine.status != EmojiRiddleStatus.PLAYING) return
        val count = when (tool) {
            EmojiRiddleTool.REVEAL_CHAR -> engine.revealToolCount
            EmojiRiddleTool.CLEAR_MIST -> engine.mistToolCount
            EmojiRiddleTool.SKIP_RIDDLE -> engine.skipToolCount
        }
        if (count <= 0) {
            SoundManager.playModalOpen()
            _emojiRiddlePendingAdTool.value = tool
            return
        }

        when (tool) {
            EmojiRiddleTool.REVEAL_CHAR -> {
                val (used, justSolved) = engine.useRevealCharTool()
                if (used) {
                    if (justSolved) {
                        SoundManager.playComboChime(engine.combo.coerceAtLeast(1))
                        settingsStore.saveEmojiRiddleSolvedIds(engine.solvedRiddleIds)
                    } else {
                        SoundManager.playRiddleHintChime()
                    }
                    syncEmojiRiddleState(engine)
                }
            }
            EmojiRiddleTool.CLEAR_MIST -> {
                if (engine.useClearMistTool()) {
                    SoundManager.playMistEliminatePop()
                    syncEmojiRiddleState(engine)
                }
            }
            EmojiRiddleTool.SKIP_RIDDLE -> {
                if (engine.useSkipTool()) {
                    SoundManager.playSwitchSnap()
                    syncEmojiRiddleState(engine)
                }
            }
        }
    }

    fun dismissEmojiRiddleAdToolDialog() {
        _emojiRiddlePendingAdTool.value = null
    }

    fun watchAdForEmojiRiddleTool(activity: Activity?) {
        val tool = _emojiRiddlePendingAdTool.value ?: return
        _emojiRiddlePendingAdTool.value = null
        if (activity == null) return
        AdManager.showRewardedAd(activity) {
            val engine = emojiRiddleEngine ?: return@showRewardedAd
            engine.addToolCountFromAd(tool, EmojiRiddleGame.AD_REWARD_TOOL_BONUS)
            syncEmojiRiddleState(engine)
            SoundManager.playSuccess()
        }
    }

    fun onEmojiRiddleWindowPaused() {
        val engine = emojiRiddleEngine ?: return
        if (engine.pauseForWindowSwitch()) {
            syncEmojiRiddleState(engine)
        }
    }

    fun resumeEmojiRiddleFromPause() {
        val engine = emojiRiddleEngine ?: return
        SoundManager.playTapConfirm()
        engine.resumeFromWindowPause()
        syncEmojiRiddleState(engine)
    }

    fun shareCurrentEmojiRiddleToLine(context: Context) {
        val engine = emojiRiddleEngine ?: return
        if (engine.playMode != EmojiRiddlePlayMode.ENDLESS_STAGE) return
        val riddle = engine.currentRiddle ?: return
        SoundManager.playTapConfirm()
        EmojiRiddleShareHelper.shareCurrentRiddleToFriends(
            context = context,
            riddle = riddle,
            slots = engine.answerSlots,
            keycaps = engine.keycaps,
            language = _language.value
        )
    }

    fun finishEmojiRiddleEndlessStage() {
        completeEmojiRiddleSession(saveToLeaderboard = false)
    }

    private fun completeEmojiRiddleSession(saveToLeaderboard: Boolean) {
        emojiRiddleTimerJob?.cancel()
        val engine = emojiRiddleEngine ?: return
        engine.finishSession()
        syncEmojiRiddleState(engine)
        SoundManager.playWin()

        if (saveToLeaderboard && engine.playMode == EmojiRiddlePlayMode.TIMED_CHALLENGE && engine.score > 0) {
            val lbDiff = engine.duration.leaderboardDifficulty
            _selectedDifficulty.value = lbDiff
            _leaderboardDifficulty.value = lbDiff
            val finalScore = engine.score
            val durationMs = engine.duration.durationMillis
            val wrongs = engine.wrongAttemptsInRound
            viewModelScope.launch {
                val record = ScoreRecord(
                    playerName = _playerName.value,
                    categoryKey = GameCategory.BRAIN.key,
                    gameTypeKey = GameType.EMOJI_RIDDLE.key,
                    difficultyKey = lbDiff.key,
                    timeMillis = durationMs,
                    score = finalScore,
                    wrongCount = wrongs,
                    timestamp = System.currentTimeMillis()
                )
                repository.insertScore(record)
                loadLeaderboard(GameCategory.BRAIN.key, GameType.EMOJI_RIDDLE.key, lbDiff.key)
            }
        }
    }

    fun restartEmojiRiddleSession() {
        val engine = getOrCreateEmojiRiddleEngine()
        SoundManager.playTapConfirm()
        engine.startSession(
            mode = _emojiRiddleMode.value,
            selectedDuration = _emojiRiddleDuration.value,
            category = _emojiRiddleCategory.value,
            difficultyFilter = _emojiRiddleQuestionDifficulty.value
        )
        syncEmojiRiddleState(engine)
        restartEmojiRiddleTimerIfNeeded()
    }

    fun openEmojiRiddleBriefing() {
        SoundManager.playModalOpen()
        _emojiRiddleShowBriefing.value = true
    }

    fun closeEmojiRiddleBriefing() {
        SoundManager.playModalClose()
        _emojiRiddleShowBriefing.value = false
    }
}
