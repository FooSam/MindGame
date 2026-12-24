package com.example.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.audio.SoundManager
import com.example.data.model.AppLanguage
import com.example.data.model.GameDifficulty
import com.example.data.model.Localization
import com.example.game.fruit.FruitGameMode
import com.example.game.fruit.FruitItem
import com.example.game.fruit.FruitSlicerEngine
import com.example.game.fruit.FruitType
import com.example.game.fruit.JuiceParticle
import com.example.game.fruit.JuiceResult
import com.example.game.fruit.SlicingWorkshopEngine
import com.example.game.fruit.SpecialFruitType
import com.example.game.fruit.WorkshopItemType
import com.example.game.fruit.WorkshopState
import com.example.R
import com.example.ui.components.AppBackground
import com.example.ui.components.agslAmbientShimmer
import com.example.ui.components.drawPbrTextureBackdrop
import com.example.ui.components.rememberGameTextureBitmap
import com.example.ui.theme.AppThemeStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 水果切切樂主畫面
 * 1. 模式選單頁：包含三大模式獨立 3D 檜木精雕卡片、玩法介紹、最高分與開玩按鈕
 * 2. 遊戲進行頁：日式檜木案板全螢幕沉浸遊玩，徹底移除行政分頁標籤
 */
@Composable
fun FruitMasterScreen(
    language: AppLanguage,
    appTheme: AppThemeStyle,
    heartbeatBestScore: Int,
    bladeBombBestScore: Int,
    workshopBestScore: Int,
    onBackClick: () -> Unit,
    onSaveScore: (mode: FruitGameMode, score: Int) -> Unit,
    onLeaderboardClick: (GameDifficulty?) -> Unit = {},
    onGameOver: () -> Unit = {},
    onGameInterrupted: () -> Unit = {}
) {
    // 當前正在遊玩的模式，null 表示處於「模式選單頁」
    var activePlayingMode by remember { mutableStateOf<FruitGameMode?>(null) }

    BackHandler {
        if (activePlayingMode != null) {
            onGameInterrupted()
            activePlayingMode = null
        } else {
            onBackClick()
        }
    }

    AppBackground(themeStyle = appTheme) {
        if (activePlayingMode == null) {
            // 水果切切樂獨立模式選單頁面
            FruitMasterModeSelectMenu(
                language = language,
                heartbeatBestScore = heartbeatBestScore,
                bladeBombBestScore = bladeBombBestScore,
                workshopBestScore = workshopBestScore,
                onBackClick = onBackClick,
                onSelectMode = { mode ->
                    SoundManager.playClick()
                    activePlayingMode = mode
                },
                onLeaderboardClick = { onLeaderboardClick(null) }
            )
        } else {
            // 全螢幕沉浸遊戲遊玩區（日式檜木案板道場）
            when (val mode = activePlayingMode) {
                FruitGameMode.HEARTBEAT_SLICER, FruitGameMode.BLADE_AND_BOMB -> {
                    FruitSlicerPlayArea(
                        mode = mode,
                        language = language,
                        appTheme = appTheme,
                        bestScore = if (mode == FruitGameMode.HEARTBEAT_SLICER) heartbeatBestScore else bladeBombBestScore,
                        onBackToMenu = { activePlayingMode = null },
                        onSaveScore = { score -> onSaveScore(mode, score) },
                        onOpenLeaderboard = {
                            onLeaderboardClick(if (mode == FruitGameMode.HEARTBEAT_SLICER) GameDifficulty.BEGINNER else GameDifficulty.INTERMEDIATE)
                        },
                        onGameOver = onGameOver,
                        onGameInterrupted = onGameInterrupted
                    )
                }
                FruitGameMode.WORKSHOP -> {
                    SlicingWorkshopPlayArea(
                        language = language,
                        appTheme = appTheme,
                        bestScore = workshopBestScore,
                        onBackToMenu = { activePlayingMode = null },
                        onSaveScore = { score -> onSaveScore(FruitGameMode.WORKSHOP, score) },
                        onOpenLeaderboard = { onLeaderboardClick(GameDifficulty.ADVANCED) },
                        onGameOver = onGameOver,
                        onGameInterrupted = onGameInterrupted
                    )
                }
                null -> Unit
            }
        }
    }
}

/**
 * 水果切切樂 - 獨立三大模式選擇選單（3D 檜木精雕卡片風格）
 */
@Composable
private fun FruitMasterModeSelectMenu(
    language: AppLanguage,
    heartbeatBestScore: Int,
    bladeBombBestScore: Int,
    workshopBestScore: Int,
    onBackClick: () -> Unit,
    onSelectMode: (FruitGameMode) -> Unit,
    onLeaderboardClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // 頂部導航列（日式檜木飾板風）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    SoundManager.playClick()
                    onBackClick()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = Localization.getString("game_fruit_master", language),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                )
            }

            // 排行榜按鈕（金屬徽章質感）
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.clickable {
                    SoundManager.playClick()
                    onLeaderboardClick()
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Leaderboard,
                        contentDescription = "Leaderboard",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = Localization.getString("leaderboard_title", language),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 標題提示（檜木金邊飾卷）
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFD54F).copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "⚔️ " + Localization.getString("mode_select_title", language) + " - 體驗三大舒壓極致切削",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 三大模式獨立 3D 檜木精雕卡片清單
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 模式 1：心跳果刃戰
            item {
                ModeCard(
                    title = Localization.getString("mode_heartbeat_slicer", language),
                    tag = "⏱️ 限時 60 秒極限衝刺",
                    desc = "緊張刺激的限時衝刺！無限連斬累積狂熱雙倍得分，最後 15 秒進入心臟脈衝危機警示與動態 ECG 心跳儀！",
                    bestScore = heartbeatBestScore,
                    primaryColor = Color(0xFFFF5722),
                    iconEmoji = "💓",
                    language = language,
                    onPlay = { onSelectMode(FruitGameMode.HEARTBEAT_SLICER) }
                )
            }

            // 模式 2：避雷狂刀客
            item {
                ModeCard(
                    title = Localization.getString("mode_blade_and_bomb", language),
                    tag = "❤️ 經典 3 命考驗",
                    desc = "眼疾手快的考驗！任何一顆水果都不可漏切落下，更要精準閃避黑炸彈噴墨遮罩與即時引爆！",
                    bestScore = bladeBombBestScore,
                    primaryColor = Color(0xFFE53935),
                    iconEmoji = "💣",
                    language = language,
                    onPlay = { onSelectMode(FruitGameMode.BLADE_AND_BOMB) }
                )
            }

            // 模式 3：切片工坊 ASMR
            item {
                ModeCard(
                    title = Localization.getString("mode_workshop", language),
                    tag = "🍹 節奏勻速切片舒壓",
                    desc = "極致解壓傳送帶切削體驗！按壓菜刀均勻切片，靈巧避開堅硬金屬障礙，收集新鮮果汁特調彩虹成果！",
                    bestScore = workshopBestScore,
                    primaryColor = Color(0xFF00897B),
                    iconEmoji = "🔪",
                    language = language,
                    onPlay = { onSelectMode(FruitGameMode.WORKSHOP) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

/**
 * 模式獨立卡片元件（次世代 3D 檜木精雕微倒角質感）
 */
@Composable
private fun ModeCard(
    title: String,
    tag: String,
    desc: String,
    bestScore: Int,
    primaryColor: Color,
    iconEmoji: String,
    language: AppLanguage,
    onPlay: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { onPlay() },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = 5.dp,
            pressedElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            primaryColor.copy(alpha = 0.5f),
                            Color(0xFFFFD54F).copy(alpha = 0.25f),
                            Color.Transparent
                        )
                    ),
                    shape = RoundedCornerShape(22.dp)
                )
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 3D 浮雕圓盤圖標座
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = primaryColor.copy(alpha = 0.16f),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, primaryColor.copy(alpha = 0.4f)),
                        modifier = Modifier.size(50.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = iconEmoji, fontSize = 26.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = primaryColor,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                // 歷史最佳得分金屬膠囊
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFFD54F).copy(alpha = 0.14f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFD54F).copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🏆 $bestScore",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFFB300)
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 19.sp
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 3D 水晶開玩大按鈕
            Button(
                onClick = onPlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = Localization.getString("start_game", language),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )
                    )
                }
            }
        }
    }
}

// 飄落花瓣與竹葉微粒數據
internal data class DojoFloatingParticle(
    var x: Float,
    var y: Float,
    var speedY: Float,
    var speedX: Float,
    var rotation: Float,
    var rotationSpeed: Float,
    var size: Float,
    var alpha: Float,
    val isLeaf: Boolean
)

// 刀尖撕裂火花星芒微粒數據
internal data class BladeSparkParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var color: Color,
    var size: Float,
    var life: Float
)

/**
 * 模式一（心跳果刃戰）與 模式二（避雷狂刀客）全螢幕次世代沉浸道場遊玩區域
 */
@Composable
private fun FruitSlicerPlayArea(
    mode: FruitGameMode,
    language: AppLanguage,
    appTheme: AppThemeStyle,
    bestScore: Int,
    onBackToMenu: () -> Unit,
    onSaveScore: (Int) -> Unit,
    onOpenLeaderboard: () -> Unit,
    onGameOver: () -> Unit = {},
    onGameInterrupted: () -> Unit = {}
) {
    val context = LocalContext.current
    var showResultDialog by remember { mutableStateOf(false) }
    var gameSessionId by remember { mutableIntStateOf(0) }
    val engine = remember(mode) { FruitSlicerEngine(mode = mode) }

    // 每幀更新觸發器
    var frameTicker by remember { mutableLongStateOf(0L) }

    // 連擊徽章顯示計時 (劃出 >= 3 連擊時展示 1.2 秒)
    var displayedCombo by remember { mutableIntStateOf(0) }
    LaunchedEffect(displayedCombo) {
        if (displayedCombo > 0) {
            delay(1200L)
            displayedCombo = 0
        }
    }

    // 手勢軌跡快照
    val trailPoints = remember { mutableStateListOf<Offset>() }

    // 刀光撕裂火花星芒系統
    val bladeSparks = remember { mutableStateListOf<BladeSparkParticle>() }

    // 道場飄落櫻花瓣與竹葉微粒 (18顆)
    val floatingParticles = remember {
        mutableStateListOf<DojoFloatingParticle>().apply {
            for (i in 0 until 18) {
                add(
                    DojoFloatingParticle(
                        x = (0..1080).random().toFloat(),
                        y = (0..1920).random().toFloat(),
                        speedY = (35..85).random().toFloat(),
                        speedX = (-25..25).random().toFloat(),
                        rotation = (0..360).random().toFloat(),
                        rotationSpeed = (-80..80).random().toFloat(),
                        size = (10..22).random().toFloat(),
                        alpha = Random.nextFloat() * (0.65f - 0.28f) + 0.28f,
                        isLeaf = i % 2 == 0
                    )
                )
            }
        }
    }

    // 主題刀刃光芒色彩（概念圖為深邃電光紫藍色系）
    val (bladeCoreColor, bladeGlowColor) = remember(appTheme) {
        when (appTheme) {
            AppThemeStyle.SNOW_WHITE -> Pair(Color.White, Color(0xFF00E5FF))
            AppThemeStyle.DARK -> Pair(Color.White, Color(0xFF7C4DFF)) // 概念圖標誌電光武士紫藍
            AppThemeStyle.MECHANICAL -> Pair(Color.White, Color(0xFF00E5FF))
            AppThemeStyle.CUTE -> Pair(Color(0xFFFFF9C4), Color(0xFFFF4081))
            AppThemeStyle.SUNNY -> Pair(Color.White, Color(0xFFFF9100))
            AppThemeStyle.CORPORATE -> Pair(Color.White, Color(0xFF2979FF))
            AppThemeStyle.CASUAL -> Pair(Color.White, Color(0xFF00E676))
        }
    }

    // 心跳儀 ECG 動態脈衝偏移
    val infiniteTransition = rememberInfiniteTransition(label = "ecg")
    val ecgPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (engine.isCriticalHeartbeat) (1000 / engine.heartbeatSpeedMultiplier).toInt() else 1000,
                easing = LinearEasing
            )
        ),
        label = "ecgPhase"
    )

    // 連擊徽章呼吸浮雕動畫
    val comboPulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "comboPulse"
    )

    // 最後 15 秒背景呼吸紅光
    val criticalRedAlpha by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (engine.isCriticalHeartbeat) (600 / engine.heartbeatSpeedMultiplier).toInt() else 600,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "criticalRed"
    )

    // 心臟搏動脈衝音效觸發 (最後 15 秒每秒跳動)
    LaunchedEffect(engine.isCriticalHeartbeat, (engine.remainingSeconds).toInt()) {
        if (engine.isCriticalHeartbeat && !engine.isGameOver) {
            SoundManager.playHeartbeatPulse(engine.heartbeatSpeedMultiplier)
        }
    }

    // 主遊戲循環（每幀持續更新物理、粒子與驅動 Canvas 重繪）
    LaunchedEffect(engine, gameSessionId) {
        var lastTimeNanos = 0L
        while (isActive && !engine.isGameOver) {
            withFrameNanos { timeNanos ->
                if (lastTimeNanos != 0L) {
                    val dt = ((timeNanos - lastTimeNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    engine.update(dt)

                    // 1. 更新飄落花瓣/竹葉
                    val screenW = if (engine.screenWidth > 0f) engine.screenWidth else 1080f
                    val screenH = if (engine.screenHeight > 0f) engine.screenHeight else 1920f
                    for (p in floatingParticles) {
                        p.y += p.speedY * dt
                        p.x += p.speedX * dt
                        p.rotation += p.rotationSpeed * dt
                        if (p.y > screenH + 40f) {
                            p.y = -40f
                            p.x = Random.nextFloat() * screenW
                        }
                    }

                    // 2. 更新刀光撕裂火花星芒
                    val it = bladeSparks.iterator()
                    while (it.hasNext()) {
                        val sp = it.next()
                        sp.x += sp.vx * dt
                        sp.y += sp.vy * dt
                        sp.life -= dt * 2.8f
                        if (sp.life <= 0f) {
                            it.remove()
                        }
                    }

                    frameTicker = timeNanos // 驅動每一幀 100% 重繪！
                    if (engine.isGameOver) {
                        onSaveScore(engine.score)
                        showResultDialog = true
                        onGameOver()
                    }
                }
                lastTimeNanos = timeNanos
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        engine.screenWidth = constraints.maxWidth.toFloat()
        engine.screenHeight = constraints.maxHeight.toFloat()
        val dojoWoodTexture = rememberGameTextureBitmap(R.drawable.tex_fruit_dojo_wood)
        val shaderTimeSec = remember { mutableStateOf(0f) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(50L)
                shaderTimeSec.value = (shaderTimeSec.value + 0.05f) % 62.8f
            }
        }

        // 0. 離線預製日式道場木紋 PBR 材質層 + Android 13+ AGSL GPU 動態流光著色器
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .agslAmbientShimmer(timeSeconds = shaderTimeSec.value, intensity = 0.07f)
        ) {
            drawPbrTextureBackdrop(texture = dojoWoodTexture, alpha = 0.42f)
        }

        // 1. 最後 15 秒背景呼吸紅光警示
        if (engine.isCriticalHeartbeat) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Red.copy(alpha = criticalRedAlpha))
            )
        }

        // 2. 主物理、道場案板、水果與刀痕 Canvas 繪製層（每幀平滑重繪）
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(engine) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            trailPoints.clear()
                            trailPoints.add(offset)
                            engine.onPointerDown()
                            SoundManager.playFruitSliceSwish()
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val newPoint = change.position
                            if (trailPoints.isNotEmpty()) {
                                val lastPoint = trailPoints.last()
                                val res = engine.processSlice(lastPoint, newPoint)

                                // 在滑動軌跡上噴濺撕裂火花星芒粒子
                                val sparkCount = if (res.hitFruits.isNotEmpty()) 6 else 2
                                for (k in 0 until sparkCount) {
                                    bladeSparks.add(
                                        BladeSparkParticle(
                                            x = newPoint.x + Random.nextInt(-12, 13).toFloat(),
                                            y = newPoint.y + Random.nextInt(-12, 13).toFloat(),
                                            vx = Random.nextInt(-160, 161).toFloat(),
                                            vy = Random.nextInt(-160, 161).toFloat(),
                                            color = if (res.hitFruits.isNotEmpty()) Color(0xFFFFD54F) else bladeGlowColor,
                                            size = Random.nextInt(3, 8).toFloat(),
                                            life = 1.0f
                                        )
                                    )
                                }

                                if (res.comboCount >= 3) {
                                    displayedCombo = maxOf(displayedCombo, res.comboCount)
                                }
                                if (res.hitFruits.isNotEmpty()) {
                                    SoundManager.playFruitJuiceSplash()
                                    triggerVibration(context, 40)
                                }
                                if (res.hitBomb) {
                                    SoundManager.playBombExplosion()
                                    triggerVibration(context, 150)
                                }
                                if (res.triggeredFreeze) {
                                    SoundManager.playFreezeEffect()
                                }
                                if (res.triggeredRainbow) {
                                    SoundManager.playRainbowExplosion()
                                }
                            }
                            trailPoints.add(newPoint)
                            if (trailPoints.size > 16) {
                                trailPoints.removeAt(0)
                            }
                        },
                        onDragEnd = {
                            val combo = engine.onPointerUp()
                            if (combo >= 3) {
                                SoundManager.playComboChime(combo)
                                displayedCombo = maxOf(displayedCombo, combo)
                            }
                            trailPoints.clear()
                        },
                        onDragCancel = {
                            engine.onPointerUp()
                            trailPoints.clear()
                        }
                    )
                }
        ) {
            // 讀取 frameTicker 確保每一幀 100% 刷新重繪
            val _tick = frameTicker

            // 1. 繪製日式道場檜木案板底盤與沉浸竹林陽光漫射 (Japanese Dojo Hinoki Board)
            drawDojoHinokiBoard(appTheme, floatingParticles)

            // 背景心臟浮點立體跳動 (最後 15 秒，佔螢幕 60% 以上，柔和半透明羽化)
            if (engine.isCriticalHeartbeat) {
                drawHeartbeatPulsingArt(
                    center = Offset(size.width / 2f, size.height * 0.46f),
                    scale = 1.0f + (ecgPhase * 0.12f),
                    alpha = criticalRedAlpha * 0.45f
                )
            }

            // 2. 繪製所有超寫實立體熱帶水果
            for (fruit in engine.fruits) {
                drawFruitItem(fruit)
            }

            // 3. 繪製次世代晶瑩有機水滴爆汁粒子 (Juice Splash Droplets)
            drawHyperJuicyParticles(engine.particles)

            // 4. 繪製電光疾風斬痕刀光與撕裂星芒粒子 (Electric Plasma Blade Trail & Sparks)
            drawElectricPlasmaBladeTrail(
                trailPoints = trailPoints,
                sparks = bladeSparks,
                bladeCoreColor = bladeCoreColor,
                bladeGlowColor = bladeGlowColor,
                isFever = engine.isFeverActive
            )

            // 冰凍全螢幕霜凍濾鏡
            if (engine.isFrozen) {
                drawRect(
                    color = Color(0x3380D8FF),
                    size = size
                )
            }

            // 搞怪炸彈墨水覆蓋遮罩 (墨水噗滋遮蔽視野 2 秒)
            if (engine.inkAlpha > 0f) {
                drawInkSplatterMask(size = size, alpha = engine.inkAlpha)
            }
        }

        // 3. 浮動加分文字
        for (t in engine.floatingTexts) {
            Text(
                text = t.text,
                color = t.color.copy(alpha = t.alpha.coerceIn(0f, 1f)),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                modifier = Modifier
                    .offset(x = (t.x - 50f).dp, y = (t.y - 20f).dp)
                    .scale(t.scale)
            )
        }

        // 4. 概念圖「⚡ COMBO X {combo}! ⚡」神威金紫漸層流光徽章 (連擊 >= 3 觸發)
        val effectiveCombo = maxOf(engine.currentCombo, displayedCombo)
        if (effectiveCombo >= 3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                ComboBadgeOverlay(
                    combo = effectiveCombo,
                    pulseScale = comboPulseScale
                )
            }
        }

        // 5. 頂部日式檜木浮雕招牌 HUD（心跳儀 / 愛心 / 分數 / 返回模式選單按鈕）
        TopGameStatusOverlay(
            engine = engine,
            mode = mode,
            bestScore = bestScore,
            ecgPhase = ecgPhase,
            language = language,
            onBackToMenu = {
                if (!engine.isGameOver && (engine.score > 0 || engine.totalSliced > 0)) {
                    onGameInterrupted()
                }
                onBackToMenu()
            },
            onOpenLeaderboard = onOpenLeaderboard
        )

        // 6. 底部概念圖電光武士刀鞘能量槽裝飾 (Katana Sheath Energy Gauge)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            KatanaSheathEnergyGauge(
                progress = if (engine.isFeverActive) (engine.feverTimer / 5.0f).coerceIn(0f, 1f) else engine.feverGauge,
                isFever = engine.isFeverActive
            )
        }
    }

    // 結算彈窗（升級為手遊 3 星成就榮譽面板）
    if (showResultDialog) {
        FruitResultDialog(
            score = engine.score,
            bestScore = bestScore,
            totalSliced = engine.totalSliced,
            maxCombo = engine.maxCombo,
            language = language,
            onRestart = {
                showResultDialog = false
                engine.reset()
                gameSessionId++
            },
            onLeaderboard = {
                showResultDialog = false
                onOpenLeaderboard()
            },
            onBackToMenu = {
                showResultDialog = false
                onBackToMenu()
            }
        )
    }
}

/**
 * 頂部日式檜木浮雕招牌 HUD 儀表板
 */
@Composable
private fun TopGameStatusOverlay(
    engine: FruitSlicerEngine,
    mode: FruitGameMode,
    bestScore: Int,
    ecgPhase: Float,
    language: AppLanguage,
    onBackToMenu: () -> Unit,
    onOpenLeaderboard: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 左側：返回模式選單木牌按鈕 + 心跳/生命槽
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF2E1C11).copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFFFD54F).copy(alpha = 0.4f)),
                    modifier = Modifier.clickable {
                        SoundManager.playClick()
                        onBackToMenu()
                    }
                ) {
                    Box(modifier = Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to menu",
                            tint = Color(0xFFFFD54F),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (mode == FruitGameMode.HEARTBEAT_SLICER) {
                    // 電光管 ECG 心跳儀面板
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1E120B).copy(alpha = 0.9f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (engine.isCriticalHeartbeat) Color(0xFFFF1744) else Color(0xFFFFD54F).copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Canvas(modifier = Modifier.size(width = 44.dp, height = 22.dp)) {
                                drawEcgWave(phase = ecgPhase, isCritical = engine.isCriticalHeartbeat)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${engine.remainingSeconds.toInt()}s",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                color = if (engine.isCriticalHeartbeat) Color(0xFFFF1744) else Color(0xFFFFD54F)
                            )
                        }
                    }
                } else {
                    // 避雷狂刀客：3 顆晶亮立體心心
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1E120B).copy(alpha = 0.85f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFD54F).copy(alpha = 0.35f)),
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 1..engine.maxHearts) {
                                Icon(
                                    imageVector = if (i <= engine.hearts) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (i <= engine.hearts) Color(0xFFFF2A48) else Color.Gray.copy(alpha = 0.45f),
                                    modifier = Modifier.size(24.dp)
                                )
                                if (i < engine.maxHearts) Spacer(modifier = Modifier.width(3.dp))
                            }
                        }
                    }
                }
            }

            // 右側：檜木浮雕金色招牌「得分: 148,750」+ 獎盃排行榜按鈕
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF2E1C11).copy(alpha = 0.9f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFFFD54F).copy(alpha = 0.5f))
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "得分: ${engine.score}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFFD54F),
                                letterSpacing = 0.5.sp
                            )
                        )
                        Text(
                            text = "最佳: $bestScore",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFFFFE082).copy(alpha = 0.8f),
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF2E1C11).copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFFFD54F).copy(alpha = 0.4f)),
                    modifier = Modifier.clickable {
                        SoundManager.playClick()
                        onOpenLeaderboard()
                    }
                ) {
                    Box(modifier = Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Leaderboard,
                            contentDescription = "Leaderboard",
                            tint = Color(0xFFFFD54F),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 概念圖中驚艷絕倫的「⚡ COMBO X {combo}! ⚡」神威金紫漸層流光徽章
 */
@Composable
private fun ComboBadgeOverlay(
    combo: Int,
    pulseScale: Float
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF1A0B2E).copy(alpha = 0.88f),
        border = androidx.compose.foundation.BorderStroke(
            width = 2.dp,
            brush = Brush.horizontalGradient(
                listOf(Color(0xFFFFD54F), Color(0xFFD500F9), Color(0xFF00E5FF), Color(0xFFFFD54F))
            )
        ),
        shadowElevation = 8.dp,
        modifier = Modifier.scale(pulseScale)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "⚡ COMBO X $combo! ⚡",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Black,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    letterSpacing = 1.2.sp
                ),
                color = Color(0xFFFFD700)
            )
        }
    }
}

/**
 * 底部概念圖電光武士刀鞘能量槽 (Katana Sheath Energy Gauge)
 */
@Composable
private fun KatanaSheathEnergyGauge(
    progress: Float,
    isFever: Boolean
) {
    Canvas(modifier = Modifier.size(width = 300.dp, height = 38.dp)) {
        val w = size.width
        val h = size.height

        // 1. 刀鞘金屬外廓與底盤 (黑鐵鍍銀外鞘)
        val sheathPath = Path().apply {
            moveTo(14f, h * 0.28f)
            cubicTo(w * 0.35f, h * 0.2f, w * 0.7f, h * 0.2f, w - 14f, h * 0.38f)
            lineTo(w - 14f, h * 0.75f)
            cubicTo(w * 0.7f, h * 0.65f, w * 0.35f, h * 0.65f, 14f, h * 0.82f)
            close()
        }

        // 刀鞘深色金屬漸層
        drawPath(
            path = sheathPath,
            brush = Brush.verticalGradient(
                listOf(Color(0xFF263238), Color(0xFF101416), Color(0xFF0A0D0E))
            )
        )

        // 刀鞘外緣電光霓虹光暈 (Fever 時為耀金，平日為電光藍紫)
        val glowColor = if (isFever) Color(0xFFFFD54F) else Color(0xFF00E5FF)
        drawPath(
            path = sheathPath,
            color = glowColor.copy(alpha = if (isFever) 0.9f else 0.5f),
            style = Stroke(width = if (isFever) 2.5f else 1.8f)
        )

        // 2. 刀身古代發光符文雕刻 (如 ᚲ ᚱ ᚦ ᚾ)
        val runeX = w * 0.32f
        val runeY = h * 0.48f
        drawLine(
            color = glowColor.copy(alpha = 0.8f),
            start = Offset(runeX - 25f, runeY),
            end = Offset(runeX + 25f, runeY),
            strokeWidth = 2f
        )
        drawLine(
            color = glowColor.copy(alpha = 0.8f),
            start = Offset(runeX - 10f, runeY - 5f),
            end = Offset(runeX - 10f, runeY + 5f),
            strokeWidth = 2f
        )
        drawLine(
            color = glowColor.copy(alpha = 0.8f),
            start = Offset(runeX + 10f, runeY - 5f),
            end = Offset(runeX + 10f, runeY + 5f),
            strokeWidth = 2f
        )

        // 3. 刀身充能進度光槽 (四段式能量光條)
        val barStartX = w * 0.48f
        val barTotalW = w * 0.42f
        val segW = barTotalW / 4f - 4f
        for (i in 0 until 4) {
            val segX = barStartX + i * (segW + 4f)
            val segProgress = (progress * 4f - i).coerceIn(0f, 1f)
            // 底槽
            drawRoundRect(
                color = Color(0xFF1A1A1A),
                topLeft = Offset(segX, h * 0.42f),
                size = Size(segW, 6f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            // 充能光條
            if (segProgress > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        if (isFever) listOf(Color(0xFFFF1744), Color(0xFFFFD54F)) else listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF))
                    ),
                    topLeft = Offset(segX, h * 0.42f),
                    size = Size(segW * segProgress, 6f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
        }

        // 4. 刀鞘末端「滿 / MAX」標記點
        if (progress >= 0.98f || isFever) {
            drawCircle(
                color = Color(0xFFFFD54F),
                radius = 4f,
                center = Offset(w - 22f, h * 0.52f)
            )
        }
    }
}

/**
 * 模式三：切片工坊 ASMR 遊玩區域（補齊平滑循環與返回按鈕）
 */
/**
 * 模式三：切片工坊 ASMR 遊玩區域（支援長按連切、刀刃高度校正、榨汁攪拌動畫與特調成果展）
 */
@Composable
private fun SlicingWorkshopPlayArea(
    language: AppLanguage,
    appTheme: AppThemeStyle,
    bestScore: Int,
    onBackToMenu: () -> Unit,
    onSaveScore: (Int) -> Unit,
    onOpenLeaderboard: () -> Unit,
    onGameOver: () -> Unit = {},
    onGameInterrupted: () -> Unit = {}
) {
    val context = LocalContext.current
    var gameSessionId by remember { mutableIntStateOf(0) }
    val engine = remember { SlicingWorkshopEngine() }
    var juiceResult by remember { mutableStateOf<JuiceResult?>(null) }
    var showJuiceDialog by remember { mutableStateOf(false) }

    // 每幀更新觸發器
    var frameTicker by remember { mutableLongStateOf(0L) }

    // 廚刀下斬動態動畫 (0f 閒置抬刀 ~ 60f 下斬觸碰切板)
    val knifeOffset = remember { Animatable(0f) }

    // 長按連切狀態
    var isPressing by remember { mutableStateOf(false) }

    // 輸送帶條紋滾動相位
    val infiniteTransition = rememberInfiniteTransition(label = "conveyor")
    val beltOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 40f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 350, easing = LinearEasing)
        ),
        label = "beltScroll"
    )

    // 長按連切協程迴圈 (每 115ms 自動連續急速下刀，爽快 ASMR 節奏)
    LaunchedEffect(isPressing, engine.state) {
        if (isPressing && engine.state == WorkshopState.SLICING) {
            while (isPressing && engine.state == WorkshopState.SLICING) {
                knifeOffset.snapTo(60f)
                val chop = engine.performChop()
                if (chop.isMetalClang) {
                    SoundManager.playMetalClang()
                    triggerVibration(context, 100)
                } else if (chop.hitItem) {
                    SoundManager.playWoodblockChop()
                    triggerVibration(context, 25)
                }
                knifeOffset.animateTo(0f, tween(50))
                delay(65)
            }
        }
    }

    // 狀態轉移與音效監聽
    LaunchedEffect(engine.state) {
        if (engine.state == WorkshopState.BLENDING) {
            isPressing = false
            SoundManager.playBlenderWhir()
        } else if (engine.state == WorkshopState.RESULT && !showJuiceDialog) {
            juiceResult = engine.evaluateJuiceResult()
            onSaveScore(engine.score)
            showJuiceDialog = true
            onGameOver()
        }
    }

    // 主物理與渲染循環
    LaunchedEffect(engine, gameSessionId) {
        var lastTimeNanos = 0L
        engine.reset()
        while (isActive) {
            withFrameNanos { timeNanos ->
                if (lastTimeNanos != 0L) {
                    val dt = ((timeNanos - lastTimeNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    engine.update(dt)
                    frameTicker = timeNanos
                }
                lastTimeNanos = timeNanos
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        engine.screenWidth = constraints.maxWidth.toFloat()
        engine.screenHeight = constraints.maxHeight.toFloat()

        Column(modifier = Modifier.fillMaxSize()) {
            // 頂部進度與得分資訊 (Compose State 即時響應，每一刀即刻跳動！)
            val progressRatio = (engine.totalCuts.toFloat() / engine.targetCutsForJuice).coerceIn(0f, 1f)
            val progressPercent = (progressRatio * 100).toInt()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            SoundManager.playClick()
                            if (engine.state != WorkshopState.RESULT && !showJuiceDialog && engine.totalCuts > 0) {
                                onGameInterrupted()
                            }
                            onBackToMenu()
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to menu"
                            )
                        }
                        Column {
                            Text(
                                text = "🍹 榨汁進度: $progressPercent% (${engine.totalCuts} / ${engine.targetCutsForJuice} 片)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (engine.comboCuts >= 3) "🔥 PERFECT 連切 x${engine.comboCuts}" else "✨ Perfect: ${engine.perfectCuts}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (engine.comboCuts >= 3) Color(0xFFFF5722) else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${engine.score}",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            )
                            Text(
                                text = "${Localization.getString("best_score", language)}: $bestScore",
                                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(onClick = {
                            SoundManager.playClick()
                            onOpenLeaderboard()
                        }) {
                            Icon(
                                imageVector = Icons.Default.Leaderboard,
                                contentDescription = "Leaderboard",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 榨汁機容量實時進度條
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressRatio)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF00E676), Color(0xFFFFD600), Color(0xFFFF1744))
                                )
                            )
                    )
                }
            }

            // 輸送帶與下刀互動 Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(engine) {
                        detectTapGestures(
                            onPress = {
                                if (engine.state != WorkshopState.SLICING) return@detectTapGestures
                                isPressing = true
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    isPressing = false
                                }
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val _tick = frameTicker
                    val conveyorY = size.height * 0.48f
                    val conveyorHeight = 50f

                    // 1. 繪製輸送帶軌道與動態滾動紋理
                    drawRect(
                        color = Color(0xFF37474F),
                        topLeft = Offset(0f, conveyorY),
                        size = Size(size.width, conveyorHeight)
                    )
                    for (x in -40..(size.width.toInt() + 40) step 40) {
                        val stripeX = x + beltOffset
                        drawLine(
                            color = Color(0xFF263238),
                            start = Offset(stripeX, conveyorY),
                            end = Offset(stripeX - 15f, conveyorY + conveyorHeight),
                            strokeWidth = 4f
                        )
                    }

                    // 2. 繪製輸送帶上的蔬果長條與障礙物 (高度 34f)
                    for (item in engine.items) {
                        val startX = item.x
                        val remainingWidth = (item.totalLength - item.slicedLength).coerceAtLeast(0f)
                        if (remainingWidth > 0f) {
                            if (item.type.isObstacle) {
                                // 金屬砧板障礙物
                                drawRoundRect(
                                    color = item.type.baseColor,
                                    topLeft = Offset(startX, conveyorY - 32f),
                                    size = Size(remainingWidth, 32f),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.5f),
                                    topLeft = Offset(startX + 4f, conveyorY - 30f),
                                    size = Size(remainingWidth - 8f, 6f),
                                    cornerRadius = CornerRadius(2f, 2f)
                                )
                                // 螺栓金屬光斑
                                drawCircle(color = Color(0xFF37474F), radius = 3f, center = Offset(startX + 12f, conveyorY - 16f))
                                drawCircle(color = Color(0xFF37474F), radius = 3f, center = Offset(startX + remainingWidth - 12f, conveyorY - 16f))
                            } else {
                                drawRoundRect(
                                    color = item.type.baseColor,
                                    topLeft = Offset(startX, conveyorY - 34f),
                                    size = Size(remainingWidth, 34f),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                                drawRoundRect(
                                    color = item.type.innerColor,
                                    topLeft = Offset(startX + 2f, conveyorY - 26f),
                                    size = Size(remainingWidth - 4f, 18f),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                            }
                        }
                    }

                    // 3. 繪製掉落中切片
                    for (piece in engine.fallingPieces) {
                        rotate(piece.rotation, pivot = Offset(piece.x, piece.y)) {
                            drawCircle(
                                color = piece.color,
                                radius = 16f,
                                center = Offset(piece.x, piece.y)
                            )
                        }
                    }

                    // 4. 繪製切片工坊主廚大菜刀 (高度校正：閒置時刀刃位於 conveyorY - 60f，下切剛好觸及切板 conveyorY)
                    val knifeX = engine.bladeX
                    val knifeBaseY = conveyorY - 145f + knifeOffset.value

                    val bladePath = Path().apply {
                        moveTo(knifeX - 16f, knifeBaseY)
                        lineTo(knifeX + 16f, knifeBaseY)
                        lineTo(knifeX + 14f, knifeBaseY + 85f)
                        lineTo(knifeX - 14f, knifeBaseY + 85f)
                        close()
                    }
                    drawPath(
                        path = bladePath,
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFFECEFF1), Color(0xFFCFD8DC), Color(0xFFFFFFFF), Color(0xFF90A4AE)),
                            startX = knifeX - 16f,
                            endX = knifeX + 16f
                        )
                    )
                    // 刀刃反光鋒芒線
                    drawLine(
                        color = Color.White,
                        start = Offset(knifeX - 14f, knifeBaseY + 85f),
                        end = Offset(knifeX + 14f, knifeBaseY + 85f),
                        strokeWidth = 2.5f
                    )
                    // 木質刀柄
                    drawRoundRect(
                        color = Color(0xFF5D4037),
                        topLeft = Offset(knifeX - 10f, knifeBaseY - 36f),
                        size = Size(20f, 36f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )

                    // 5. 全螢幕榨汁機旋轉攪拌流體動畫 (進度滿 100% 時觸發，持續 1.8 秒)
                    if (engine.state == WorkshopState.BLENDING) {
                        // 沉浸半透明暗幕
                        drawRect(color = Color.Black.copy(alpha = 0.68f), size = size)

                        val blenderX = size.width / 2f
                        val blenderY = size.height * 0.45f
                        val progress = engine.blendingProgress

                        // 榨汁機透明玻璃杯身
                        val jarPath = Path().apply {
                            moveTo(blenderX - 85f, blenderY - 130f)
                            lineTo(blenderX + 85f, blenderY - 130f)
                            lineTo(blenderX + 65f, blenderY + 90f)
                            lineTo(blenderX - 65f, blenderY + 90f)
                            close()
                        }

                        // 攪拌底座
                        drawRoundRect(
                            color = Color(0xFF37474F),
                            topLeft = Offset(blenderX - 80f, blenderY + 90f),
                            size = Size(160f, 50f),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                        drawCircle(color = Color(0xFF00E676), radius = 6f, center = Offset(blenderX, blenderY + 115f))

                        // 液位自底層向上攀升
                        val liquidHeight = 200f * progress
                        val liquidTopY = (blenderY + 85f) - liquidHeight

                        clipPath(jarPath) {
                            // 漸層融合流體
                            drawRect(
                                brush = Brush.verticalGradient(
                                    listOf(Color(0xFFFF4081), Color(0xFFFFD54F), Color(0xFF00E676)),
                                    startY = liquidTopY,
                                    endY = blenderY + 85f
                                ),
                                topLeft = Offset(blenderX - 90f, liquidTopY),
                                size = Size(180f, liquidHeight + 10f)
                            )

                            // 高速旋轉漩渦氣泡與果粒微粒
                            val spinAngle = progress * 1800f
                            rotate(spinAngle, pivot = Offset(blenderX, blenderY + 20f)) {
                                for (k in 0..5) {
                                    val ra = k * (Math.PI / 3.0)
                                    val rx = blenderX + cos(ra).toFloat() * 40f
                                    val ry = (blenderY + 20f) + sin(ra).toFloat() * 18f
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.7f),
                                        radius = 4.5f,
                                        center = Offset(rx, ry)
                                    )
                                }
                            }
                        }

                        // 玻璃杯邊緣反光
                        drawPath(path = jarPath, color = Color.White.copy(alpha = 0.8f), style = Stroke(width = 3.5f))
                        drawLine(
                            color = Color.White.copy(alpha = 0.5f),
                            start = Offset(blenderX - 70f, blenderY - 110f),
                            end = Offset(blenderX - 52f, blenderY + 70f),
                            strokeWidth = 3f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                // 浮動加分文字
                for (t in engine.floatingTexts) {
                    Text(
                        text = t.text,
                        color = t.color.copy(alpha = t.alpha.coerceIn(0f, 1f)),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        modifier = Modifier
                            .offset(x = (t.x - 40f).dp, y = (t.y - 20f).dp)
                            .scale(t.scale)
                    )
                }

                // 榨汁動畫階段中央提示
                if (engine.state == WorkshopState.BLENDING) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.offset(y = 150.dp)
                        ) {
                            Text(
                                text = "🌀 主廚高速真空榨汁中...",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${(engine.blendingProgress * 100).toInt()}%",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color(0xFFFFD54F)
                            )
                        }
                    }
                }
            }
        }
    }

    // 果汁特調成果彈窗（補齊返回按鈕）
    if (showJuiceDialog && juiceResult != null) {
        JuiceResultDialog(
            result = juiceResult!!,
            finalScore = engine.score,
            language = language,
            onRestart = {
                showJuiceDialog = false
                engine.reset()
                juiceResult = null
                gameSessionId++
            },
            onLeaderboard = {
                showJuiceDialog = false
                onOpenLeaderboard()
            },
            onBackToMenu = {
                showJuiceDialog = false
                onBackToMenu()
            }
        )
    }
}

// =========================================================================
// 次世代日式道場案板環境、電光斬痕與有機爆汁粒子繪製模組
// =========================================================================

