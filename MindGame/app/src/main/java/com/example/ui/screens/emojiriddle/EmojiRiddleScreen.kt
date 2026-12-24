package com.example.ui.screens.emojiriddle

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
    // 視窗切換生命週期保護：限時衝榜模式切出視窗時自動凍結計時並遮蔽題目；無限闖關模式完整保留狀態
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, playMode) {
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
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FloatWave"
    )

    // 答錯時答案槽 Q 彈左右搖頭動畫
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

    val isDarkThemeStyle = appTheme == AppThemeStyle.DARK || appTheme == AppThemeStyle.MECHANICAL

    AppBackground(themeStyle = appTheme) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. 頂部電競全息導航 HUD 膠囊
            TopHolographicBar(
                language = language,
                onBackClick = onBackClick,
                onOpenBriefingClick = onOpenBriefingClick,
                onLeaderboardClick = onLeaderboardClick
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 2. 方案 G-A 雙模式切換器 (☕ 無限闖關 vs ⚡ 限時衝榜) + 數據碼錶列
            ModeAndStatsControlRow(
                language = language,
                playMode = playMode,
                duration = duration,
                score = score,
                combo = combo,
                remainingTimeMs = remainingTimeMs,
                onSwitchMode = onSwitchMode,
                onSelectDuration = onSelectDuration,
                onShareLineClick = onShareLineClick,
                onFinishEndlessClick = onFinishEndlessClick
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 3. 8 大主題分類 3D 圖示橫向捲動晶片列 + 難度權重篩選
            CategoryAndDifficultyFilterStrip(
                language = language,
                selectedCategory = selectedCategory,
                questionDifficulty = questionDifficulty,
                categorySolved = categorySolvedCount,
                categoryTotal = categoryTotalCount,
                onSelectCategory = onSelectCategory,
                onSelectQuestionDifficulty = onSelectQuestionDifficulty
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 4. 中央 PBR 星光胡桃木 3D Emoji 燈箱舞台 (含 AGSL 原生 GPU 流光)
            val isHiddenByPause = status == EmojiRiddleStatus.PAUSED_WINDOW
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.95f)
                    .clip(RoundedCornerShape(24.dp))
                    .agslAmbientShimmer(timeSeconds = shimmerTime, intensity = 0.06f)
                    .border(
                        width = 1.8.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                HudGold.copy(alpha = 0.7f),
                                HudCyan.copy(alpha = 0.6f),
                                Color(0xFFA855F7).copy(alpha = 0.65f)
                            )
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                // PBR 背景材質貼圖 + 深邃燈箱漸層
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

            Spacer(modifier = Modifier.height(8.dp))

            // 5. 2~8 字智慧自適應 3D 鎏金凹槽答案列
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

            Spacer(modifier = Modifier.height(8.dp))

            // 6. 下方 3D 立體羊脂玉／曜石機械鍵帽選字盤
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.05f),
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

            Spacer(modifier = Modifier.height(6.dp))

            // 7. 底部 3 大腦洞戰術道具膠囊列（次數歸 0 自動顯示 + 🎬 琥珀金邊框喚起獎勵廣告）
            BottomTacticalToolsBar(
                language = language,
                revealCount = revealToolCount,
                mistCount = mistToolCount,
                skipCount = skipToolCount,
                onUseTool = onUseTool
            )
        }

        // 配套全系列次世代彈窗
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

@Composable
private fun TopHolographicBar(
    language: AppLanguage,
    onBackClick: () -> Unit,
    onOpenBriefingClick: () -> Unit,
    onLeaderboardClick: () -> Unit
) {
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
                .padding(horizontal = 8.dp, vertical = 6.dp),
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
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Fluent3DEmojiIcon(slug = "1f914", fallbackEmoji = "🤔", size = 24.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = Localization.getString("game_emoji_riddle", language),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (language != AppLanguage.TRADITIONAL_CHINESE) {
                        Text(
                            text = Localization.getString("emojiriddle_chinese_badge", language),
                            color = HudGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = onOpenBriefingClick,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "Help",
                            tint = HudCyan,
                            modifier = Modifier.size(19.dp)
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
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Leaderboard",
                            tint = HudGold,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeAndStatsControlRow(
    language: AppLanguage,
    playMode: EmojiRiddlePlayMode,
    duration: EmojiRiddleDuration,
    score: Int,
    combo: Int,
    remainingTimeMs: Long,
    onSwitchMode: (EmojiRiddlePlayMode) -> Unit,
    onSelectDuration: (EmojiRiddleDuration) -> Unit,
    onShareLineClick: () -> Unit,
    onFinishEndlessClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // 第一排：雙模式切換膠囊 + 即時總分與連擊徽章
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = HudObsidian,
                modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(14.dp))
            ) {
                Row(modifier = Modifier.padding(3.dp)) {
                    EmojiRiddlePlayMode.entries.forEach { m ->
                        val selected = m == playMode
                        val bg = if (selected) {
                            if (m == EmojiRiddlePlayMode.ENDLESS_STAGE) HudEmerald else Color(0xFFD97706)
                        } else {
                            Color.Transparent
                        }
                        Surface(
                            onClick = { onSwitchMode(m) },
                            shape = RoundedCornerShape(11.dp),
                            color = bg
                        ) {
                            Text(
                                text = Localization.getString(m.titleKey, language),
                                color = if (selected) Color.White else Color(0xFFCBD5E1),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (combo >= 2) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xCC9A3412),
                        modifier = Modifier.border(1.dp, HudGold, RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = "🔥x$combo",
                            color = HudGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HudObsidian,
                    modifier = Modifier.border(1.dp, HudGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = "★ $score",
                        color = HudGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // 第二排：依模式呈現「LINE 求助 & 階段結算」或「3/5/10 分鐘時長選擇 & 倒數碼錶」
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (playMode == EmojiRiddlePlayMode.ENDLESS_STAGE) {
                // 無限闖關模式：一鍵自動截圖傳 LINE 求助 + 階段結算
                Surface(
                    onClick = onShareLineClick,
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF06C755), // LINE 經典亮綠識別色
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "📸 " + Localization.getString("emojiriddle_share_line", language),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.5.sp
                        )
                    }
                }

                Surface(
                    onClick = onFinishEndlessClick,
                    shape = RoundedCornerShape(12.dp),
                    color = HudObsidian,
                    modifier = Modifier.border(1.dp, HudCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = "🏁 " + Localization.getString("emojiriddle_finish_stage", language),
                        color = HudCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            } else {
                // 限時衝榜模式：3分鐘 / 5分鐘 / 10分鐘 切換 + 高精數位倒數碼錶
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    EmojiRiddleDuration.entries.forEach { dur ->
                        val isSel = dur == duration
                        Surface(
                            onClick = { onSelectDuration(dur) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) HudCyan else HudObsidian,
                            modifier = Modifier.border(
                                width = 1.dp,
                                color = if (isSel) Color.White else HudCyan.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(10.dp)
                            )
                        ) {
                            Text(
                                text = Localization.getString(dur.labelKey, language),
                                color = if (isSel) Color(0xFF0F172A) else Color(0xFFE2E8F0),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                val isUrgent = remainingTimeMs <= 15_000L
                val totalSec = remainingTimeMs / 1000L
                val mins = totalSec / 60L
                val secs = totalSec % 60L
                val tenths = (remainingTimeMs % 1000L) / 100L
                val timerText = String.format("⏱ %02d:%02d.%d", mins, secs, tenths)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isUrgent) Color(0xDD7F1D1D) else HudObsidian,
                    modifier = Modifier.border(
                        width = 1.2.dp,
                        color = if (isUrgent) HudRuby else HudCyan,
                        shape = RoundedCornerShape(12.dp)
                    )
                ) {
                    Text(
                        text = timerText,
                        color = if (isUrgent) Color(0xFFFECACA) else HudCyan,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryAndDifficultyFilterStrip(
    language: AppLanguage,
    selectedCategory: EmojiRiddleCategory,
    questionDifficulty: GameDifficulty?,
    categorySolved: Int,
    categoryTotal: Int,
    onSelectCategory: (EmojiRiddleCategory) -> Unit,
    onSelectQuestionDifficulty: (GameDifficulty?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(EmojiRiddleCategory.entries) { cat ->
                val selected = cat == selectedCategory
                Surface(
                    onClick = { onSelectCategory(cat) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) Color(0xFF312E81) else HudObsidian.copy(alpha = 0.78f),
                    modifier = Modifier.border(
                        width = if (selected) 1.5.dp else 0.8.dp,
                        color = if (selected) HudGold else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Fluent3DEmojiIcon(
                            slug = cat.iconSlug,
                            fallbackEmoji = cat.iconEmoji,
                            size = 17.dp
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = cat.getDisplayName(language),
                            color = if (selected) HudGold else Color(0xFFE2E8F0),
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }

        // 難度權重晶片 + 收集圖鑑進度
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val diffOptions: List<Pair<GameDifficulty?, String>> = listOf(
                    null to Localization.getString("emojiriddle_diff_all_mix", language),
                    GameDifficulty.BEGINNER to "${Localization.getString("diff_name_beginner", language)}100",
                    GameDifficulty.INTERMEDIATE to "${Localization.getString("diff_name_intermediate", language)}180",
                    GameDifficulty.ADVANCED to "${Localization.getString("diff_name_advanced", language)}280"
                )
                diffOptions.forEach { (diffOpt, label) ->
                    val isSel = questionDifficulty == diffOpt
                    Surface(
                        onClick = { onSelectQuestionDifficulty(diffOpt) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSel) HudGold.copy(alpha = 0.22f) else HudObsidian.copy(alpha = 0.65f),
                        modifier = Modifier.border(
                            width = 0.8.dp,
                            color = if (isSel) HudGold else Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        )
                    ) {
                        Text(
                            text = label,
                            color = if (isSel) HudGold else Color(0xFFCBD5E1),
                            fontSize = 10.sp,
                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(
                text = String.format(
                    Localization.getString("emojiriddle_collected_fmt", language),
                    categorySolved,
                    categoryTotal
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )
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
        // 舞台頂部：題目分類線索 + 字數提示 + 單題分數徽章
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
                        fontSize = 11.5.sp,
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
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // 舞台中央：3D 水晶懸浮台座 + 真 3D Fluent Emoji 立體圖素（點擊具備 Q 彈果凍縮放回彈！）
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val count = riddle.emojiSlugs.size.coerceAtLeast(1)
            val pedestalSize: Dp = when {
                count <= 2 -> (maxWidth / 3.2f).coerceAtMost(96.dp)
                count == 3 -> (maxWidth / 4.0f).coerceAtMost(82.dp)
                count == 4 -> (maxWidth / 5.1f).coerceAtMost(68.dp)
                else -> (maxWidth / (count + 1.3f)).coerceAtMost(56.dp)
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

                    // 3D 琉璃水晶懸浮台座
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
                            size = pedestalSize * 0.74f
                        )
                    }

                    if (idx < count - 1) {
                        Text(
                            text = "＋",
                            color = HudGold.copy(alpha = 0.85f),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (count <= 3) 18.sp else 14.sp,
                            modifier = Modifier.padding(horizontal = if (count <= 3) 6.dp else 2.dp)
                        )
                    }
                }
            }
        }

        // 舞台底部編號浮水印
        Text(
            text = "#${riddle.id}  •  ${riddle.hintTag}",
            color = Color(0xFF94A3B8),
            fontSize = 11.sp,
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
        slots.size <= 4 -> 50.dp
        slots.size == 5 -> 45.dp
        slots.size == 6 -> 41.dp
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
 * 3D 立體羊脂玉／曜石機械鍵帽選字盤（具備 4dp 實體側面厚度與真實物理按壓下沉位移！）
 */
@Composable
private fun Jade3DKeycapGrid(
    keycaps: List<KeycapTile>,
    isDarkKeycap: Boolean,
    onKeycapClick: (Int) -> Unit
) {
    if (keycaps.isEmpty()) return
    val cols = when {
        keycaps.size <= 12 -> 6
        keycaps.size <= 15 -> 5
        else -> 6
    }
    val rows = keycaps.chunked(cols)

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val hGap = 7.dp
        val vGap = 9.dp
        val rowCount = rows.size.coerceAtLeast(1)
        val maxTileW = (maxWidth - hGap * (cols - 1)) / cols
        val maxTileH = (maxHeight - vGap * (rowCount - 1)) / rowCount
        val tileW = maxTileW.coerceAtMost(62.dp)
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
        // 已被「掃除迷霧」炸除之殘影凹槽
        Box(
            modifier = Modifier
                .size(width, height)
                .alpha(0.18f)
                .clip(RoundedCornerShape(13.dp))
                .background(Color.Black.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "•", color = Color.Gray, fontSize = 14.sp)
        }
        return
    }

    if (tile.isUsedInSlot) {
        // 已填入上方答案槽之空底座凹槽
        Box(
            modifier = Modifier
                .size(width, height)
                .clip(RoundedCornerShape(13.dp))
                .background(Color(0xFF0F172A).copy(alpha = 0.42f))
                .border(1.dp, HudCyan.copy(alpha = 0.22f), RoundedCornerShape(13.dp))
        )
        return
    }

    val sideWallColor = if (isDarkKeycap) Color(0xFF090D16) else Color(0xFF94A3B8)
    val topBrush = if (isDarkKeycap) {
        Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
    } else {
        // 溫潤立體羊脂白玉漸層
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
        // 底層 3D 實體側面厚度座
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = sideDepth)
                .clip(RoundedCornerShape(13.dp))
                .background(sideWallColor)
        )

        // 頂層受光玉石鍵帽面（按壓時真實 Z 軸向下位移）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height - sideDepth)
                .offset(y = pressOffset)
                .clip(RoundedCornerShape(13.dp))
                .background(brush = topBrush)
                .border(
                    width = 1.3.dp,
                    brush = Brush.verticalGradient(
                        listOf(topHighlight, sideWallColor.copy(alpha = 0.35f))
                    ),
                    shape = RoundedCornerShape(13.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tile.char.toString(),
                color = textColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (height.value * 0.42f).coerceIn(18f, 24f).sp
            )
        }
    }
}

@Composable
private fun BottomTacticalToolsBar(
    language: AppLanguage,
    revealCount: Int,
    mistCount: Int,
    skipCount: Int,
    onUseTool: (EmojiRiddleTool) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TacticalToolPill(
            slug = "1f4a1",
            emoji = "💡",
            label = Localization.getString("emojiriddle_tool_reveal", language),
            count = revealCount,
            accent = HudGold,
            modifier = Modifier.weight(1f),
            onClick = { onUseTool(EmojiRiddleTool.REVEAL_CHAR) }
        )
        TacticalToolPill(
            slug = "1f9f9",
            emoji = "🧹",
            label = Localization.getString("emojiriddle_tool_mist", language),
            count = mistCount,
            accent = HudCyan,
            modifier = Modifier.weight(1f),
            onClick = { onUseTool(EmojiRiddleTool.CLEAR_MIST) }
        )
        TacticalToolPill(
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
private fun TacticalToolPill(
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
        shape = RoundedCornerShape(16.dp),
        color = HudObsidian,
        modifier = modifier
            .height(48.dp)
            .border(
                width = if (isEmpty) 1.6.dp else 1.1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Fluent3DEmojiIcon(slug = slug, fallbackEmoji = emoji, size = 20.dp)
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = label,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isEmpty) Color(0xFFF59E0B).copy(alpha = 0.25f) else accent.copy(alpha = 0.2f)
            ) {
                Text(
                    text = if (isEmpty) "+🎬" else "$count",
                    color = if (isEmpty) HudGold else accent,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
