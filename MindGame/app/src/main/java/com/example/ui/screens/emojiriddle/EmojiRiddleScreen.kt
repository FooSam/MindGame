package com.example.ui.screens.emojiriddle

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.audio.SoundManager
import com.example.data.model.AppLanguage
import com.example.data.model.GameDifficulty
import com.example.data.model.Localization
import com.example.game.emojiriddle.AnswerSlot
import com.example.game.emojiriddle.EmojiRiddleCategory
import com.example.game.emojiriddle.EmojiRiddleDuration
import com.example.game.emojiriddle.EmojiRiddleItem
import com.example.game.emojiriddle.EmojiRiddlePlayMode
import com.example.game.emojiriddle.EmojiRiddleStatus
import com.example.game.emojiriddle.EmojiRiddleTool
import com.example.game.emojiriddle.KeycapTile
import com.example.game.emojiriddle.SolvedRiddleHistoryItem
import com.example.ui.components.AppBackground
import com.example.ui.components.Fluent3DEmojiIcon
import com.example.ui.components.agslAmbientShimmer
import com.example.ui.components.drawPbrTextureBackdrop
import com.example.ui.components.rememberGameTextureBitmap
import com.example.ui.theme.AppThemeStyle
import kotlin.math.roundToInt

private val HudObsidian = Color(0xDD0F172A)
private val HudGold = Color(0xFFFFD54F)
private val HudCyan = Color(0xFF38BDF8)
private val HudEmerald = Color(0xFF10B981)
private val HudRuby = Color(0xFFEF4444)
private val LineGreen = Color(0xFF06C755)

@Composable
fun EmojiRiddleScreen(
    language: AppLanguage,
    appTheme: AppThemeStyle,
    status: EmojiRiddleStatus,
    playMode: EmojiRiddlePlayMode,
    duration: EmojiRiddleDuration,
    selectedCategory: EmojiRiddleCategory,
    questionDifficulty: GameDifficulty?,
    currentRiddle: EmojiRiddleItem?,
    answerSlots: List<AnswerSlot>,
    keycaps: List<KeycapTile>,
    score: Int,
    combo: Int,
    maxCombo: Int,
    solvedInRound: Int,
    remainingTimeMs: Long,
    revealToolCount: Int,
    mistToolCount: Int,
    skipToolCount: Int,
    isWrongShake: Boolean,
    lastEarnedPoints: Int,
    categorySolvedCount: Int,
    categoryTotalCount: Int,
    history: List<SolvedRiddleHistoryItem>,
    stars: Int,
    showBriefingDialog: Boolean,
    pendingAdTool: EmojiRiddleTool?,
    onBackClick: () -> Unit,
    onStartGameClick: () -> Unit = {},
    onLeaderboardClick: () -> Unit,
    onOpenBriefingClick: () -> Unit,
    onCloseBriefingClick: () -> Unit,
    onSwitchMode: (EmojiRiddlePlayMode) -> Unit,
    onSelectDuration: (EmojiRiddleDuration) -> Unit,
    onSelectCategory: (EmojiRiddleCategory) -> Unit,
    onSelectQuestionDifficulty: (GameDifficulty?) -> Unit,
    onKeycapClick: (Int) -> Unit,
    onSlotClick: (Int) -> Unit,
    onClearSlotsClick: () -> Unit,
    onUseTool: (EmojiRiddleTool) -> Unit,
    onShareLineClick: () -> Unit,
    onFinishEndlessClick: () -> Unit,
    onNextAfterExplanation: () -> Unit,
    onWindowPaused: () -> Unit,
    onResumeFromPause: () -> Unit,
    onWatchAdForTool: () -> Unit,
    onDismissAdToolDialog: () -> Unit,
    onPlayAgainClick: () -> Unit
) {
    BackHandler {
        SoundManager.playTapBack()
        onBackClick()
    }

    // 視窗切換生命週期保護：限時衝榜模式切出視窗時自動凍結計時並遮蔽題目
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, playMode, status) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                onWindowPaused()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isDarkThemeStyle = appTheme == AppThemeStyle.DARK || appTheme == AppThemeStyle.MECHANICAL

    AppBackground(themeStyle = appTheme) {
        if (status == EmojiRiddleStatus.LOBBY || status == EmojiRiddleStatus.IDLE) {
            // =====================================================================
            // 1. 開局介紹與次選單準備大廳 (選主題、選模式與時長、按「開始遊戲」才開局)
            // =====================================================================
            EmojiRiddleLobbyView(
                language = language,
                questionDifficulty = questionDifficulty,
                playMode = playMode,
                duration = duration,
                selectedCategory = selectedCategory,
                categorySolvedCount = categorySolvedCount,
                categoryTotalCount = categoryTotalCount,
                onBackClick = onBackClick,
                onLeaderboardClick = onLeaderboardClick,
                onSelectCategory = onSelectCategory,
                onSwitchMode = onSwitchMode,
                onSelectDuration = onSelectDuration,
                onStartGameClick = onStartGameClick
            )
        } else {
            // =====================================================================
            // 2. 純淨大空間答題戰場 (移除冗餘選單，把空間還給 Emoji 舞台與 3~4 列選字盤)
            // =====================================================================
            val stageTexture = rememberGameTextureBitmap(R.drawable.tex_emoji_stage)
            val infiniteTransition = rememberInfiniteTransition(label = "EmojiStageAnim")
            val shimmerTime by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 6.283f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "ShimmerPhase"
            )
            val floatWave by infiniteTransition.animateFloat(
                initialValue = -3.5f,
                targetValue = 3.5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "FloatWave"
            )

            val shakeOffset = remember { Animatable(0f) }
            LaunchedEffect(isWrongShake) {
                if (isWrongShake) {
                    for (target in listOf(-14f, 14f, -10f, 10f, -5f, 5f, 0f)) {
                        shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 45))
                    }
                } else {
                    shakeOffset.snapTo(0f)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 精簡單排頂部全息狀態列 (返回次選單 + 主題難度 + 倒數/結算 + 連擊分數 + 說明/排行)
                CompactGameplayHudBar(
                    language = language,
                    playMode = playMode,
                    selectedCategory = selectedCategory,
                    questionDifficulty = questionDifficulty,
                    score = score,
                    combo = combo,
                    remainingTimeMs = remainingTimeMs,
                    onBackClick = onBackClick,
                    onFinishEndlessClick = onFinishEndlessClick,
                    onOpenBriefingClick = onOpenBriefingClick,
                    onLeaderboardClick = onLeaderboardClick
                )

                Spacer(modifier = Modifier.height(8.dp))

                // 放大版中央 PBR 星光 3D Emoji 燈箱舞台
                val isHiddenByPause = status == EmojiRiddleStatus.PAUSED_WINDOW
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.02f)
                        .clip(RoundedCornerShape(24.dp))
                        .agslAmbientShimmer(timeSeconds = shimmerTime, intensity = 0.06f)
                        .border(
                            width = 1.8.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    HudGold.copy(alpha = 0.72f),
                                    HudCyan.copy(alpha = 0.62f),
                                    Color(0xFFA855F7).copy(alpha = 0.65f)
                                )
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFF13112E), Color(0xFF1E1B4B), Color(0xFF0F172A))
                            )
                        )
                        drawPbrTextureBackdrop(texture = stageTexture, alpha = 0.72f)
                    }

                    if (currentRiddle != null && !isHiddenByPause) {
                        Stage3DEmojiShowcase(
                            riddle = currentRiddle,
                            language = language,
                            floatWave = floatWave,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 2~8 字自適應 3D 鎏金凹槽答案列
                if (currentRiddle != null && !isHiddenByPause) {
                    AnswerSlotsSection(
                        slots = answerSlots,
                        isWrongShake = isWrongShake,
                        shakeOffsetX = shakeOffset.value,
                        language = language,
                        onSlotClick = onSlotClick,
                        onClearSlotsClick = onClearSlotsClick
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 下方 3D 立體玉石鍵帽選字盤 (強制至少 3 個 Row：6x3 = 18 格或 6x4 = 24 格)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.18f),
                    contentAlignment = Alignment.Center
                ) {
                    if (!isHiddenByPause) {
                        Jade3DKeycapGrid(
                            keycaps = keycaps,
                            isDarkKeycap = isDarkThemeStyle,
                            onKeycapClick = onKeycapClick
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 底部雙行戰術列：LINE 求助(最左) + 3 大道具 (2 行字大小：第 1 行圖示與次數，第 2 行說明字)
                BottomTacticalToolsBar(
                    language = language,
                    showLineHelp = playMode == EmojiRiddlePlayMode.ENDLESS_STAGE,
                    revealCount = revealToolCount,
                    mistCount = mistToolCount,
                    skipCount = skipToolCount,
                    onShareLineClick = onShareLineClick,
                    onUseTool = onUseTool
                )
            }
        }

        // 配套彈窗
        if (showBriefingDialog) {
            EmojiRiddleBriefingDialog(
                language = language,
                onDismiss = onCloseBriefingClick
            )
        }

        if (status == EmojiRiddleStatus.SHOWING_EXPLANATION && currentRiddle != null) {
            EmojiRiddleExplanationDialog(
                riddle = currentRiddle,
                earnedPoints = lastEarnedPoints,
                combo = combo,
                language = language,
                onShareClick = onShareLineClick,
                onNextClick = onNextAfterExplanation
            )
        }

        if (status == EmojiRiddleStatus.PAUSED_WINDOW) {
            EmojiRiddleWindowPauseDialog(
                language = language,
                onResumeClick = onResumeFromPause
            )
        }

        if (pendingAdTool != null) {
            EmojiRiddleRewardAdDialog(
                tool = pendingAdTool,
                language = language,
                onWatchAd = onWatchAdForTool,
                onDismiss = onDismissAdToolDialog
            )
        }

        if (status == EmojiRiddleStatus.COMPLETED) {
            EmojiRiddleVictoryDialog(
                mode = playMode,
                duration = duration,
                score = score,
                stars = stars,
                solvedCount = solvedInRound,
                maxCombo = maxCombo,
                history = history,
                language = language,
                onPlayAgain = onPlayAgainClick,
                onLeaderboardClick = onLeaderboardClick,
                onBackToMenu = onBackClick
            )
        }
    }
}

/**
 * 開局準備與次選單大廳 (LOBBY)：
 * - 清楚呈現遊戲簡介與上一頁選擇的難度（不再把初/中/高級塞進遊玩畫面裡）
 * - 次選單 1：8 大主題題庫選擇
 * - 次選單 2：無限闖關 / 限時衝榜 (3/5/10 分鐘) 選擇
 * - 底部明確【開始遊戲】主按鈕
 */
@Composable
private fun EmojiRiddleLobbyView(
    language: AppLanguage,
    questionDifficulty: GameDifficulty?,
    playMode: EmojiRiddlePlayMode,
    duration: EmojiRiddleDuration,
    selectedCategory: EmojiRiddleCategory,
    categorySolvedCount: Int,
    categoryTotalCount: Int,
    onBackClick: () -> Unit,
    onLeaderboardClick: () -> Unit,
    onSelectCategory: (EmojiRiddleCategory) -> Unit,
    onSwitchMode: (EmojiRiddlePlayMode) -> Unit,
    onSelectDuration: (EmojiRiddleDuration) -> Unit,
    onStartGameClick: () -> Unit
) {
    val (diffLabel, diffBadgeColor, diffIconSlug, diffFallback) = when (questionDifficulty) {
        GameDifficulty.BEGINNER -> Quad(
            "${Localization.getString("diff_name_beginner", language)} • 100分/題",
            HudEmerald, "1f331", "🌱"
        )
        GameDifficulty.INTERMEDIATE -> Quad(
            "${Localization.getString("diff_name_intermediate", language)} • 180分/題",
            HudCyan, "1f9e9", "🧩"
        )
        GameDifficulty.ADVANCED -> Quad(
            "${Localization.getString("diff_name_advanced", language)} • 280分/題",
            Color(0xFFF59E0B), "1f525", "🔥"
        )
        else -> Quad(
            Localization.getString("emojiriddle_diff_all_mix", language),
            HudGold, "1f3b2", "🎲"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 頂部導航列
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = HudObsidian,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HudCyan.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = {
                            SoundManager.playTapBack()
                            onBackClick()
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Fluent3DEmojiIcon(slug = "1f914", fallbackEmoji = "🤔", size = 26.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = Localization.getString("game_emoji_riddle", language),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                }

                Surface(
                    onClick = {
                        SoundManager.playClick()
                        onLeaderboardClick()
                    },
                    shape = CircleShape,
                    color = HudGold.copy(alpha = 0.18f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Leaderboard",
                            tint = HudGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 中間可滾動設定區（確保小螢幕也完整顯示不裁切）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. 遊戲介紹與當前已選難度卡
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = HudObsidian,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, diffBadgeColor.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Fluent3DEmojiIcon(slug = diffIconSlug, fallbackEmoji = diffFallback, size = 22.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = diffBadgeColor.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = diffLabel,
                                    color = diffBadgeColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = String.format(
                                Localization.getString("emojiriddle_collected_fmt", language),
                                categorySolvedCount,
                                categoryTotalCount
                            ),
                            color = HudGold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = Localization.getString("emojiriddle_briefing_desc", language),
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            // 2. 次選單 1：選擇主題題庫 (8 大分類 2x4 整齊卡片)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "🎯 選擇題庫主題",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )

                val catRows = EmojiRiddleCategory.entries.chunked(2)
                catRows.forEach { rowCats ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowCats.forEach { cat ->
                            val isSel = cat == selectedCategory
                            Surface(
                                onClick = { onSelectCategory(cat) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSel) Color(0xFF312E81) else HudObsidian.copy(alpha = 0.82f),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        width = if (isSel) 1.8.dp else 1.dp,
                                        color = if (isSel) HudGold else Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Fluent3DEmojiIcon(
                                        slug = cat.iconSlug,
                                        fallbackEmoji = cat.iconEmoji,
                                        size = 22.dp
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = cat.getDisplayName(language),
                                        color = if (isSel) HudGold else Color(0xFFE2E8F0),
                                        fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. 次選單 2：選擇遊戲方式 (無限闖關 vs 限時衝榜)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "🎮 選擇遊戲方式",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isEndless = playMode == EmojiRiddlePlayMode.ENDLESS_STAGE
                    Surface(
                        onClick = { onSwitchMode(EmojiRiddlePlayMode.ENDLESS_STAGE) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isEndless) Color(0xFF064E3B) else HudObsidian.copy(alpha = 0.82f),
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = if (isEndless) 1.8.dp else 1.dp,
                                color = if (isEndless) HudEmerald else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(16.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = Localization.getString(EmojiRiddlePlayMode.ENDLESS_STAGE.titleKey, language),
                                color = if (isEndless) Color(0xFF6EE7B7) else Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "不限時間暢玩・附妙解小卡與 LINE 求助",
                                color = Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    val isTimed = playMode == EmojiRiddlePlayMode.TIMED_CHALLENGE
                    Surface(
                        onClick = { onSwitchMode(EmojiRiddlePlayMode.TIMED_CHALLENGE) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isTimed) Color(0xFF78350F) else HudObsidian.copy(alpha = 0.82f),
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = if (isTimed) 1.8.dp else 1.dp,
                                color = if (isTimed) HudGold else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(16.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = Localization.getString(EmojiRiddlePlayMode.TIMED_CHALLENGE.titleKey, language),
                                color = if (isTimed) HudGold else Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "倒數計時搶答・連擊衝分登全球排行榜",
                                color = Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                // 選擇限時衝榜時，顯示 3 / 5 / 10 分鐘時長選項
                if (playMode == EmojiRiddlePlayMode.TIMED_CHALLENGE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EmojiRiddleDuration.entries.forEach { dur ->
                            val isSel = dur == duration
                            Surface(
                                onClick = { onSelectDuration(dur) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) HudCyan else HudObsidian,
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        width = 1.2.dp,
                                        color = if (isSel) Color.White else HudCyan.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                            ) {
                                Text(
                                    text = "⏱ " + Localization.getString(dur.labelKey, language),
                                    color = if (isSel) Color(0xFF0F172A) else Color(0xFFE2E8F0),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.5.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4. 醒目底部主行動按鈕：開始遊戲
        Button(
            onClick = onStartGameClick,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (playMode == EmojiRiddlePlayMode.ENDLESS_STAGE) HudEmerald else Color(0xFFF59E0B)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = if (playMode == EmojiRiddlePlayMode.ENDLESS_STAGE) Color.White else Color(0xFF0F172A),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = Localization.getString("start_game", language),
                color = if (playMode == EmojiRiddlePlayMode.ENDLESS_STAGE) Color.White else Color(0xFF0F172A),
                fontWeight = FontWeight.Black,
                fontSize = 17.sp
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/**
 * 遊戲進行中極簡單排全息狀態列（把所有垂直空間還給 3D Emoji 舞台與 3~4 列選字盤）
 */
@Composable
private fun CompactGameplayHudBar(
    language: AppLanguage,
    playMode: EmojiRiddlePlayMode,
    selectedCategory: EmojiRiddleCategory,
    questionDifficulty: GameDifficulty?,
    score: Int,
    combo: Int,
    remainingTimeMs: Long,
    onBackClick: () -> Unit,
    onFinishEndlessClick: () -> Unit,
    onOpenBriefingClick: () -> Unit,
    onLeaderboardClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = HudObsidian,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HudCyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 左側：返回準備大廳 + 主題與難度標示
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    onClick = {
                        SoundManager.playTapBack()
                        onBackClick()
                    },
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Fluent3DEmojiIcon(
                    slug = selectedCategory.iconSlug,
                    fallbackEmoji = selectedCategory.iconEmoji,
                    size = 20.dp
                )
                Spacer(modifier = Modifier.width(5.dp))
                Column {
                    Text(
                        text = selectedCategory.getDisplayName(language),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val diffText = when (questionDifficulty) {
                        GameDifficulty.BEGINNER -> Localization.getString("diff_name_beginner", language)
                        GameDifficulty.INTERMEDIATE -> Localization.getString("diff_name_intermediate", language)
                        GameDifficulty.ADVANCED -> Localization.getString("diff_name_advanced", language)
                        else -> Localization.getString("emojiriddle_diff_all_mix", language)
                    }
                    Text(
                        text = diffText,
                        color = HudCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            // 中間／右側：倒數碼錶(限時) 或 結算鈕(無限) + 分數連擊 + 說明/排行
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (playMode == EmojiRiddlePlayMode.TIMED_CHALLENGE) {
                    val isUrgent = remainingTimeMs <= 15_000L
                    val totalSec = remainingTimeMs / 1000L
                    val timerText = String.format("⏱%02d:%02d", totalSec / 60L, totalSec % 60L)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isUrgent) Color(0xDD7F1D1D) else Color(0xFF1E293B),
                        modifier = Modifier.border(
                            1.dp,
                            if (isUrgent) HudRuby else HudCyan.copy(alpha = 0.7f),
                            RoundedCornerShape(10.dp)
                        )
                    ) {
                        Text(
                            text = timerText,
                            color = if (isUrgent) Color(0xFFFECACA) else HudCyan,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Surface(
                        onClick = onFinishEndlessClick,
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier.border(1.dp, HudCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    ) {
                        Text(
                            text = "🏁" + Localization.getString("emojiriddle_finish_stage", language),
                            color = HudCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF1E293B),
                    modifier = Modifier.border(1.dp, HudGold.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = if (combo >= 2) "🔥x$combo ★$score" else "★$score",
                        color = HudGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    onClick = onOpenBriefingClick,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "Help",
                            tint = HudCyan,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                Surface(
                    onClick = {
                        SoundManager.playClick()
                        onLeaderboardClick()
                    },
                    shape = CircleShape,
                    color = HudGold.copy(alpha = 0.16f),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Leaderboard",
                            tint = HudGold,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Stage3DEmojiShowcase(
    riddle: EmojiRiddleItem,
    language: AppLanguage,
    floatWave: Float,
    modifier: Modifier = Modifier
) {
    var tappedEmojiIdx by remember(riddle.id) { mutableIntStateOf(-1) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.12f),
                modifier = Modifier.border(0.8.dp, HudCyan.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Fluent3DEmojiIcon(
                        slug = riddle.category.iconSlug,
                        fallbackEmoji = riddle.category.iconEmoji,
                        size = 16.dp
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "${riddle.category.getDisplayName(language)} • ${String.format(Localization.getString("emojiriddle_chars_hint_fmt", language), riddle.answer.length)}",
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = HudGold.copy(alpha = 0.18f),
                modifier = Modifier.border(0.8.dp, HudGold.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = "+${riddle.basePoints}",
                    color = HudGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val count = riddle.emojiSlugs.size.coerceAtLeast(1)
            val pedestalSize: Dp = when {
                count <= 2 -> (maxWidth / 2.8f).coerceAtMost(108.dp)
                count == 3 -> (maxWidth / 3.7f).coerceAtMost(92.dp)
                count == 4 -> (maxWidth / 4.8f).coerceAtMost(76.dp)
                else -> (maxWidth / (count + 1.2f)).coerceAtMost(62.dp)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                riddle.emojiSlugs.forEachIndexed { idx, slug ->
                    val phaseSign = if (idx % 2 == 0) 1f else -1f
                    val bobOffset = (floatWave * phaseSign).roundToInt()
                    val isBouncing = tappedEmojiIdx == idx
                    val bounceScale by animateFloatAsState(
                        targetValue = if (isBouncing) 1.18f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        finishedListener = {
                            if (tappedEmojiIdx == idx) tappedEmojiIdx = -1
                        },
                        label = "EmojiBounce$idx"
                    )

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(0, bobOffset) }
                            .scale(bounceScale)
                            .size(pedestalSize)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.22f),
                                        Color(0xFF38BDF8).copy(alpha = 0.08f),
                                        Color(0xFF0F172A).copy(alpha = 0.45f)
                                    )
                                )
                            )
                            .border(
                                width = 1.4.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.7f),
                                        HudCyan.copy(alpha = 0.25f)
                                    )
                                ),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                SoundManager.playClick()
                                tappedEmojiIdx = idx
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Fluent3DEmojiIcon(
                            slug = slug,
                            fallbackEmoji = riddle.emojis.getOrElse(idx) { "❓" },
                            size = pedestalSize * 0.76f
                        )
                    }

                    if (idx < count - 1) {
                        Text(
                            text = "＋",
                            color = HudGold.copy(alpha = 0.85f),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (count <= 3) 20.sp else 15.sp,
                            modifier = Modifier.padding(horizontal = if (count <= 3) 6.dp else 2.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = "#${riddle.id}  •  ${riddle.hintTag}",
            color = Color(0xFF94A3B8),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun AnswerSlotsSection(
    slots: List<AnswerSlot>,
    isWrongShake: Boolean,
    shakeOffsetX: Float,
    language: AppLanguage,
    onSlotClick: (Int) -> Unit,
    onClearSlotsClick: () -> Unit
) {
    val rows: List<List<AnswerSlot>> = if (slots.size <= 6) {
        listOf(slots)
    } else {
        val split = (slots.size + 1) / 2
        listOf(slots.take(split), slots.drop(split))
    }

    val slotSize = when {
        slots.size <= 4 -> 52.dp
        slots.size == 5 -> 47.dp
        slots.size == 6 -> 43.dp
        else -> 44.dp
    }

    val hasRemovableChars = slots.any { it.char != null && !it.isLockedHint }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(shakeOffsetX.roundToInt(), 0) },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            rows.forEach { rowSlots ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowSlots.forEach { slot ->
                        val isFilled = slot.char != null
                        val borderColor = when {
                            isWrongShake -> HudRuby
                            slot.isLockedHint -> HudGold
                            isFilled -> HudCyan
                            else -> HudGold.copy(alpha = 0.45f)
                        }
                        val bgBrush = when {
                            isWrongShake -> Brush.verticalGradient(listOf(Color(0xFF7F1D1D), Color(0xFF450A0A)))
                            slot.isLockedHint -> Brush.verticalGradient(listOf(Color(0xFF78350F), Color(0xFF451A03)))
                            isFilled -> Brush.verticalGradient(listOf(Color(0xFF1E3A8A), Color(0xFF0F172A)))
                            else -> Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B)))
                        }

                        Box(
                            modifier = Modifier
                                .size(slotSize)
                                .clip(RoundedCornerShape(14.dp))
                                .background(brush = bgBrush)
                                .border(
                                    width = if (isFilled || isWrongShake) 2.dp else 1.3.dp,
                                    color = borderColor,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(enabled = isFilled && !slot.isLockedHint) {
                                    onSlotClick(slot.slotIndex)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (slot.char != null) {
                                Text(
                                    text = slot.char.toString(),
                                    color = if (slot.isLockedHint) HudGold else Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = (slotSize.value * 0.46f).sp
                                )
                                if (slot.isLockedHint) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = HudGold.copy(alpha = 0.8f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(10.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = "？",
                                    color = Color.White.copy(alpha = 0.22f),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        if (hasRemovableChars) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = onClearSlotsClick,
                shape = CircleShape,
                color = HudObsidian,
                modifier = Modifier
                    .size(34.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = Localization.getString("emojiriddle_clear_slots", language),
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

/**
 * 3D 立體羊脂玉／曜石機械鍵帽選字盤（固定 6 欄，18 格 = 3 Rows / 24 格 = 4 Rows）
 */
@Composable
private fun Jade3DKeycapGrid(
    keycaps: List<KeycapTile>,
    isDarkKeycap: Boolean,
    onKeycapClick: (Int) -> Unit
) {
    if (keycaps.isEmpty()) return
    val cols = 6
    val rows = keycaps.chunked(cols)

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val hGap = 6.dp
        val vGap = 7.dp
        val rowCount = rows.size.coerceAtLeast(3)
        val maxTileW = (maxWidth - hGap * (cols - 1)) / cols
        val maxTileH = (maxHeight - vGap * (rowCount - 1)) / rowCount
        val tileW = maxTileW.coerceAtMost(58.dp)
        val tileH = maxTileH.coerceAtMost(54.dp)

        Column(
            verticalArrangement = Arrangement.spacedBy(vGap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            rows.forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(hGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowItems.forEach { tile ->
                        Jade3DSingleKeycap(
                            tile = tile,
                            width = tileW,
                            height = tileH,
                            isDarkKeycap = isDarkKeycap,
                            onClick = { onKeycapClick(tile.index) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Jade3DSingleKeycap(
    tile: KeycapTile,
    width: Dp,
    height: Dp,
    isDarkKeycap: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isInteractive = !tile.isUsedInSlot && !tile.isEliminatedByMistTool

    val sideDepth = 4.dp
    val pressOffset = if (isPressed && isInteractive) 3.dp else 0.dp

    if (tile.isEliminatedByMistTool) {
        Box(
            modifier = Modifier
                .size(width, height)
                .alpha(0.18f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "•", color = Color.Gray, fontSize = 14.sp)
        }
        return
    }

    if (tile.isUsedInSlot) {
        Box(
            modifier = Modifier
                .size(width, height)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0F172A).copy(alpha = 0.42f))
                .border(1.dp, HudCyan.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
        )
        return
    }

    val sideWallColor = if (isDarkKeycap) Color(0xFF090D16) else Color(0xFF94A3B8)
    val topBrush = if (isDarkKeycap) {
        Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF1F5F9), Color(0xFFE2E8F0)))
    }
    val textColor = if (isDarkKeycap) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val topHighlight = if (isDarkKeycap) HudCyan.copy(alpha = 0.55f) else Color.White

    Box(
        modifier = Modifier
            .size(width, height)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = sideDepth)
                .clip(RoundedCornerShape(12.dp))
                .background(sideWallColor)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height - sideDepth)
                .offset(y = pressOffset)
                .clip(RoundedCornerShape(12.dp))
                .background(brush = topBrush)
                .border(
                    width = 1.3.dp,
                    brush = Brush.verticalGradient(
                        listOf(topHighlight, sideWallColor.copy(alpha = 0.35f))
                    ),
                    shape = RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tile.char.toString(),
                color = textColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (height.value * 0.42f).coerceIn(17f, 23f).sp
            )
        }
    }
}

/**
 * 底部雙行戰術列：
 * - 無限闖關模式：最左側配置 [LINE求助] + 3 大道具（共 4 鍵並排）
 * - 限時衝榜模式：3 大道具並排（隱藏 LINE 求助維持公平防弊）
 * - 每顆按鈕皆為 2 行字高度：第 1 行「圖示＋次數/標章」，第 2 行「完整說明字」
 */
@Composable
private fun BottomTacticalToolsBar(
    language: AppLanguage,
    showLineHelp: Boolean,
    revealCount: Int,
    mistCount: Int,
    skipCount: Int,
    onShareLineClick: () -> Unit,
    onUseTool: (EmojiRiddleTool) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (showLineHelp) {
            Surface(
                onClick = onShareLineClick,
                shape = RoundedCornerShape(14.dp),
                color = LineGreen,
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .border(1.2.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "LINE",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp
                        )
                    }
                    Text(
                        text = Localization.getString("emojiriddle_share_line", language),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        TacticalToolTwoLinePill(
            slug = "1f4a1",
            emoji = "💡",
            label = Localization.getString("emojiriddle_tool_reveal", language),
            count = revealCount,
            accent = HudGold,
            modifier = Modifier.weight(1f),
            onClick = { onUseTool(EmojiRiddleTool.REVEAL_CHAR) }
        )
        TacticalToolTwoLinePill(
            slug = "1f9f9",
            emoji = "🧹",
            label = Localization.getString("emojiriddle_tool_mist", language),
            count = mistCount,
            accent = HudCyan,
            modifier = Modifier.weight(1f),
            onClick = { onUseTool(EmojiRiddleTool.CLEAR_MIST) }
        )
        TacticalToolTwoLinePill(
            slug = "23ed",
            emoji = "⏭️",
            label = Localization.getString("emojiriddle_tool_skip", language),
            count = skipCount,
            accent = HudEmerald,
            modifier = Modifier.weight(1f),
            onClick = { onUseTool(EmojiRiddleTool.SKIP_RIDDLE) }
        )
    }
}

@Composable
private fun TacticalToolTwoLinePill(
    slug: String,
    emoji: String,
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isEmpty = count <= 0
    val borderColor = if (isEmpty) Color(0xFFF59E0B) else accent.copy(alpha = 0.55f)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = HudObsidian,
        modifier = modifier
            .height(58.dp)
            .border(
                width = if (isEmpty) 1.6.dp else 1.1.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            // 第 1 行：3D 圖示 ＋ 次數徽章
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Fluent3DEmojiIcon(slug = slug, fallbackEmoji = emoji, size = 18.dp)
                Spacer(modifier = Modifier.width(5.dp))
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (isEmpty) Color(0xFFF59E0B).copy(alpha = 0.25f) else accent.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = if (isEmpty) "+🎬" else "$count",
                        color = if (isEmpty) HudGold else accent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }

            // 第 2 行：完整說明字
            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
