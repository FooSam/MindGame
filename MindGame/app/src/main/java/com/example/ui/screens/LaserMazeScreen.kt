package com.example.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.audio.SoundManager
import com.example.data.model.AppLanguage
import com.example.data.model.GameDifficulty
import com.example.data.model.LaserBoardState
import com.example.data.model.LaserPiece
import com.example.data.model.Localization
import com.example.data.model.OpticalPieceType
import com.example.game.lasermaze.LaserMazeGenerator
import com.example.game.lasermaze.LaserRaycaster
import com.example.ui.components.AppBackground
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.LaserMazePalette
import com.example.ui.theme.LaserMazeThemePalettes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class MazeParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var alpha: Float,
    val color: Color,
    val radius: Float
)

/**
 * 依關卡難度、通關時間與旋轉步數評定 1~3 顆 3D 金星勳章 (相容既有測試簽名)
 */
fun calculateLaserMazeStars(difficulty: GameDifficulty, timeMs: Long, moves: Int): Int {
    val sec = timeMs / 1000
    return when (difficulty) {
        GameDifficulty.BEGINNER -> when {
            sec <= 25 && moves <= 6 -> 3
            sec <= 50 -> 2
            else -> 1
        }
        GameDifficulty.INTERMEDIATE -> when {
            sec <= 40 && moves <= 10 -> 3
            sec <= 80 -> 2
            else -> 1
        }
        GameDifficulty.ADVANCED -> when {
            sec <= 65 && moves <= 16 -> 3
            sec <= 130 -> 2
            else -> 1
        }
        GameDifficulty.HARD, GameDifficulty.HELL, GameDifficulty.EPIC -> when {
            sec <= 100 && moves <= 24 -> 3
            sec <= 200 -> 2
            else -> 1
        }
    }
}

/**
 * 依本關真實最佳步數 parMoves 與通關耗時精準評定 1~3 顆金星
 */
fun calculateLaserMazeStars(difficulty: GameDifficulty, timeMs: Long, moves: Int, parMoves: Int): Int {
    val sec = timeMs / 1000
    val par = parMoves.coerceAtLeast(2)
    val threeStarSec = when (difficulty) {
        GameDifficulty.BEGINNER -> 30
        GameDifficulty.INTERMEDIATE -> 45
        GameDifficulty.ADVANCED -> 75
        else -> 110
    }
    val twoStarSec = threeStarSec * 2
    return when {
        moves <= par + 2 && sec <= threeStarSec -> 3
        moves <= par + 8 || sec <= twoStarSec -> 2
        else -> 1
    }
}

/**
 * 《雷射迷宮》(Laser Maze) 主畫面 — 統一 3D 透視投影光學實驗台 + 零手勢衝突精準點擊
 */
@Composable
fun LaserMazeScreen(
    difficulty: GameDifficulty,
    language: AppLanguage,
    appTheme: AppThemeStyle,
    onBackClick: () -> Unit,
    onLeaderboardClick: () -> Unit,
    onGameComplete: (timeMs: Long) -> Unit,
    onGameInterrupted: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val palette = remember(appTheme) { LaserMazeThemePalettes.get(appTheme) }

    fun triggerHaptic(durationMs: Long = 22L) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        } catch (_: Exception) {}
    }

    var currentLevel by remember { mutableIntStateOf(1) }
    var showBriefingDialog by remember { mutableStateOf(true) }

    fun generateValidBoard(diff: GameDifficulty, level: Int): LaserBoardState {
        var state = LaserMazeGenerator.generate(diff, level)
        var retries = 0
        while (state.isCleared && retries < 10) {
            retries++
            state = LaserMazeGenerator.generate(diff, level)
        }
        return state
    }

    var initialLevelBoard by remember { mutableStateOf(generateValidBoard(difficulty, 1)) }
    var boardState by remember { mutableStateOf(initialLevelBoard) }
    val undoStack = remember { mutableStateListOf<List<List<LaserPiece?>>>() }
    val rotationAnimatables = remember { mutableStateMapOf<String, Animatable<Float, *>>() }

    var elapsedTimeMs by remember { mutableLongStateOf(0L) }
    var isTimerRunning by remember { mutableStateOf(false) }
    var moveCount by remember { mutableIntStateOf(0) }
    var isCleared by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    val particles = remember { mutableStateListOf<MazeParticle>() }

    // 鎖定等距斜角真 3D 視角 <-> 0° 平面俯視 一鍵平滑過渡 (徹底根除單指拖曳誤觸晃動)
    var is3DView by remember { mutableStateOf(true) }
    val tiltFraction by animateFloatAsState(
        targetValue = if (is3DView) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "LaserMazeTiltTransition"
    )
    // 邊界終點寶石球柔和呼吸光環動畫
    val infiniteTransition = rememberInfiniteTransition(label = "LaserMazeTargetPulse")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "TargetHaloPulse"
    )

    fun loadLevel(level: Int, showBriefing: Boolean) {
        currentLevel = level.coerceIn(1, 10)
        val generated = generateValidBoard(difficulty, currentLevel)
        initialLevelBoard = generated
        boardState = generated
        undoStack.clear()
        rotationAnimatables.clear()
        elapsedTimeMs = 0L
        isTimerRunning = !showBriefing
        showBriefingDialog = showBriefing
        moveCount = 0
        isCleared = false
        showClearDialog = false
        particles.clear()
    }

    fun resetCurrentLevelBoard() {
        if (isCleared) return
        boardState = initialLevelBoard
        undoStack.clear()
        rotationAnimatables.clear()
        moveCount = 0
    }

    fun undoLastMove() {
        if (isCleared || undoStack.isEmpty()) return
        val prevGrid = undoStack.removeAt(undoStack.lastIndex)
        rotationAnimatables.clear()
        moveCount = (moveCount - 1).coerceAtLeast(0)
        boardState = LaserRaycaster.trace(
            gridSize = boardState.gridSize,
            grid = prevGrid,
            emitterRow = boardState.emitterRow,
            emitterCol = boardState.emitterCol,
            emitterDir = boardState.emitterDir,
            receivers = boardState.receivers,
            moveCount = moveCount,
            receiverColors = boardState.receiverColors,
            parMoves = boardState.parMoves
        )
    }

    LaunchedEffect(difficulty) {
        loadLevel(1, showBriefing = true)
    }

    LaunchedEffect(isTimerRunning) {
        while (isTimerRunning) {
            delay(50)
            elapsedTimeMs += 50
        }
    }

    LaunchedEffect(isCleared) {
        if (isCleared) {
            while (particles.isNotEmpty()) {
                delay(16)
                val it = particles.iterator()
                while (it.hasNext()) {
                    val p = it.next()
                    p.x += p.vx
                    p.y += p.vy
                    p.alpha -= 0.025f
                    if (p.alpha <= 0f) it.remove()
                }
            }
        }
    }

    BackHandler {
        if (!isCleared) onGameInterrupted()
        onBackClick()
    }

    fun onCellTap(r: Int, c: Int, piece: LaserPiece) {
        if (isCleared || piece.isFixed) return

        SoundManager.playMirrorRotateSnap()
        triggerHaptic(22L)
        undoStack.add(boardState.grid)
        moveCount++

        val newRot = (piece.rotation + 1) % 4
        val key = "${r}_$c"
        val anim = rotationAnimatables.getOrPut(key) { Animatable(piece.rotation * 90f) }

        coroutineScope.launch {
            anim.animateTo(
                targetValue = anim.value + 90f,
                animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing)
            )
        }

        val newGrid = boardState.grid.mapIndexed { rowIdx, rowList ->
            rowList.mapIndexed { colIdx, p ->
                if (rowIdx == r && colIdx == c && p != null) p.copy(rotation = newRot) else p
            }
        }

        val prevLitCount = boardState.litReceiverIndices.size
        val updatedState = LaserRaycaster.trace(
            gridSize = boardState.gridSize,
            grid = newGrid,
            emitterRow = boardState.emitterRow,
            emitterCol = boardState.emitterCol,
            emitterDir = boardState.emitterDir,
            receivers = boardState.receivers,
            moveCount = moveCount,
            receiverColors = boardState.receiverColors,
            parMoves = boardState.parMoves
        )
        boardState = updatedState

        // 純淨音效：僅在真正點亮新水晶時播充能音效，不再重複疊音
        if (updatedState.litReceiverIndices.size > prevLitCount) {
            SoundManager.playCrystalActivate()
        }

        if (updatedState.isCleared && !isCleared) {
            isCleared = true
            isTimerRunning = false
            SoundManager.playLaserMazeClear()
            triggerHaptic(75L)

            for (i in 0 until 32) {
                val angle = (i * (360f / 32f)) * (PI.toFloat() / 180f)
                val speed = (3.5f + (i % 5) * 2.2f)
                particles.add(
                    MazeParticle(
                        x = 0f,
                        y = 0f,
                        vx = cos(angle) * speed,
                        vy = sin(angle) * speed,
                        alpha = 1f,
                        color = when (i % 3) {
                            0 -> Color(0xFF00E5FF)
                            1 -> Color(0xFFFFD700)
                            else -> Color(0xFF34D399)
                        },
                        radius = (3.5f + (i % 4) * 1.8f)
                    )
                )
            }

            coroutineScope.launch {
                delay(550)
                onGameComplete(elapsedTimeMs)
                showClearDialog = true
            }
        }
    }

    AppBackground(themeStyle = appTheme) {
        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .statusBarsPadding(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        IconButton(
                            onClick = {
                                SoundManager.playClick()
                                if (!isCleared) onGameInterrupted()
                                onBackClick()
                            },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.88f),
                        border = BorderStroke(
                            1.3.dp,
                            Brush.horizontalGradient(
                                listOf(palette.accentColor.copy(alpha = 0.85f), Color(0xFF38BDF8))
                            )
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "⚡ " + Localization.getString("laser_maze_title", language),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF38BDF8),
                                    fontSize = 13.5.sp
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(shape = RoundedCornerShape(8.dp), color = palette.accentColor) {
                                Text(
                                    text = Localization.getString("laser_maze_level", language, currentLevel),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.Black,
                                        fontSize = 10.5.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // 3D 光學台 / 0° 平面俯視 一鍵平滑切換
                        Surface(
                            onClick = {
                                SoundManager.playClick()
                                is3DView = !is3DView
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (is3DView) palette.accentColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, if (is3DView) palette.accentColor else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = if (is3DView) "3D" else "2D",
                                color = if (is3DView) palette.accentColor else MaterialTheme.colorScheme.onBackground,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                SoundManager.playClick()
                                showBriefingDialog = true
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = "Help",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                SoundManager.playClick()
                                onLeaderboardClick()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Leaderboard,
                                contentDescription = "Leaderboard",
                                tint = palette.accentColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            },
            containerColor = Color.Transparent
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 數據狀態列：碼錶、步數 (對照最佳步數)、水晶充能
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.85f),
                        border = BorderStroke(1.1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1.05f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            val totalSec = elapsedTimeMs / 1000
                            Text(
                                text = String.format("⏱ %02d:%02d.%d", totalSec / 60, totalSec % 60, (elapsedTimeMs % 1000) / 100),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF38BDF8),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp
                                )
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.85f),
                        border = BorderStroke(1.1.dp, Color(0xFFFFD54F).copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1.0f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "🔄 $moveCount / ${boardState.parMoves}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFD54F),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.5.sp
                                )
                            )
                        }
                    }

                    val litCount = boardState.litReceiverIndices.size
                    val totalCount = boardState.receivers.size
                    val isAllLit = litCount == totalCount && totalCount > 0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isAllLit) Color(0xFF064E3B).copy(alpha = 0.9f) else Color(0xFF0F172A).copy(alpha = 0.85f),
                        border = BorderStroke(1.1.dp, if (isAllLit) Color(0xFF34D399) else palette.boardBorderColor.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(0.95f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = (if (isAllLit) "⚡ " else "🎯 ") + "$litCount/$totalCount",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAllLit) Color(0xFF34D399) else Color(0xFFE2E8F0),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.5.sp
                                )
                            )
                        }
                    }
                }

                // 主真 3D 光學實驗台視圖 (全難度 5x5 ~ 9x9 一屏完整呈現，精準逆投影點擊零手勢衝突)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val canvasW = constraints.maxWidth.toFloat()
                    val canvasH = constraints.maxHeight.toFloat()

                    val projector = remember(canvasW, canvasH, boardState.gridSize, tiltFraction) {
                        LaserMaze3DProjector(
                            canvasWidth = canvasW,
                            canvasHeight = canvasH,
                            gridSize = boardState.gridSize,
                            tiltFraction = tiltFraction
                        )
                    }

                    val currentProjector by rememberUpdatedState(projector)
                    val currentBoardState by rememberUpdatedState(boardState)
                    val currentIsCleared by rememberUpdatedState(isCleared)

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures { tapOffset ->
                                    val hit = currentProjector.unprojectToCell(tapOffset.x, tapOffset.y)
                                    if (hit != null && !currentIsCleared) {
                                        val (r, c) = hit
                                        val piece = currentBoardState.grid[r][c]
                                        if (piece != null) {
                                            onCellTap(r, c, piece)
                                        }
                                    }
                                }
                            }
                    ) {
                        drawLaserMaze3DScene(
                            projector = projector,
                            boardState = boardState,
                            pieceAngleProvider = { r, c, piece ->
                                rotationAnimatables["${r}_$c"]?.value ?: (piece.rotation * 90f)
                            },
                            palette = palette,
                            pulsePhase = pulsePhase
                        )

                        // 通關星塵粒子爆發
                        val centerPt = projector.project(boardState.gridSize / 2f, boardState.gridSize / 2f, 0.35f)
                        for (p in particles) {
                            drawCircle(
                                color = p.color.copy(alpha = p.alpha),
                                radius = p.radius,
                                center = Offset(centerPt.x + p.x, centerPt.y + p.y)
                            )
                        }
                    }
                }

                // 底部精簡戰術控制列：單步復原 Undo + 重設本關 + 簡明操作提示
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            if (undoStack.isNotEmpty() && !isCleared) {
                                SoundManager.playTapBack()
                                undoLastMove()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0F172A).copy(alpha = if (undoStack.isNotEmpty()) 0.88f else 0.4f),
                        border = BorderStroke(
                            1.dp,
                            if (undoStack.isNotEmpty()) Color(0xFF38BDF8).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f)
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (undoStack.isNotEmpty()) Color(0xFF38BDF8) else Color(0xFF64748B),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "復原一步",
                                color = if (undoStack.isNotEmpty()) Color.White else Color(0xFF64748B),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            SoundManager.playClick()
                            resetCurrentLevelBoard()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, Color(0xFFFFD54F).copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset",
                                tint = Color(0xFFFFD54F),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = Localization.getString("laser_maze_reset", language),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBriefingDialog) {
        LaserMazeBriefingDialog(
            currentLevel = currentLevel,
            gridSize = boardState.gridSize,
            parMoves = boardState.parMoves,
            language = language,
            palette = palette,
            onDismiss = {
                showBriefingDialog = false
                isTimerRunning = true
            }
        )
    }

    if (showClearDialog) {
        LaserMazeVictoryDialog(
            currentLevel = currentLevel,
            elapsedTimeMs = elapsedTimeMs,
            moveCount = moveCount,
            parMoves = boardState.parMoves,
            litCount = boardState.litReceiverIndices.size,
            totalCount = boardState.receivers.size,
            difficulty = difficulty,
            language = language,
            onNextLevel = {
                showClearDialog = false
                // 點下一關直接開打，不再每關重複跳簡報干擾！
                if (currentLevel < 10) {
                    loadLevel(currentLevel + 1, showBriefing = false)
                } else {
                    loadLevel(1, showBriefing = false)
                }
            },
            onLeaderboard = {
                showClearDialog = false
                onLeaderboardClick()
            },
            onBack = {
                showClearDialog = false
                onBackClick()
            }
        )
    }
}

@Composable
private fun LaserMazeBriefingDialog(
    currentLevel: Int,
    gridSize: Int,
    parMoves: Int,
    language: AppLanguage,
    palette: LaserMazePalette,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                border = BorderStroke(
                    width = 1.8.dp,
                    brush = Brush.verticalGradient(listOf(Color(0xFF38BDF8), palette.accentColor, Color(0xFF1E293B)))
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "📡 " + Localization.getString("laser_maze_briefing_title", language),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF38BDF8)
                        )
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E293B).copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, palette.accentColor.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = Localization.getString("laser_maze_level", language, currentLevel),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFFD54F)
                                    )
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.accentColor.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, palette.accentColor.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = "${gridSize}×${gridSize} • 最佳 $parMoves 步",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = palette.accentColor,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = Localization.getString("laser_maze_mission_goal", language),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color(0xFF94A3B8),
                                    lineHeight = 18.sp
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BriefingMechanicItem("💎", "邊界發光寶石球（終點目標）", "所有終點皆位於棋盤外圍邊界，將同色雷射導入點亮即過關", Color(0xFFCBD5E1))
                        BriefingMechanicItem("🪞", "琥珀轉盤立鏡（點擊旋轉 90°）", "純白亮面為反射正面、深灰斜塊為阻光背面", Color(0xFFCBD5E1))
                        BriefingMechanicItem("🧱", "立體實心高牆與進階機關", "藍灰高牆會阻擋光束；高難度關卡含分光鏡、濾光拱門與蟲洞", Color(0xFFCBD5E1))
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            SoundManager.playClick()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = "🚀 " + Localization.getString("laser_maze_start_mission", language),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LaserMazeVictoryDialog(
    currentLevel: Int,
    elapsedTimeMs: Long,
    moveCount: Int,
    parMoves: Int,
    litCount: Int,
    totalCount: Int,
    difficulty: GameDifficulty,
    language: AppLanguage,
    onNextLevel: () -> Unit,
    onLeaderboard: () -> Unit,
    onBack: () -> Unit
) {
    val stars = calculateLaserMazeStars(difficulty, elapsedTimeMs, moveCount, parMoves)

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                border = BorderStroke(
                    width = 2.dp,
                    brush = Brush.verticalGradient(listOf(Color(0xFFFFD54F), Color(0xFF38BDF8), Color(0xFFA855F7)))
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "⚡ 光學迷宮任務達成 ⚡",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF38BDF8)
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 1..3) {
                            val earned = i <= stars
                            Canvas(modifier = Modifier.size(if (i == 2) 48.dp else 40.dp)) {
                                val r = size.minDimension / 2f
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val path = Path()
                                val outerR = r * 0.94f
                                val innerR = r * 0.42f
                                for (p in 0 until 10) {
                                    val rad = if (p % 2 == 0) outerR else innerR
                                    val angle = (p * PI / 5 - PI / 2).toFloat()
                                    val x = cx + rad * cos(angle)
                                    val y = cy + rad * sin(angle)
                                    if (p == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                }
                                path.close()
                                if (earned) {
                                    drawPath(
                                        path = path,
                                        brush = Brush.verticalGradient(
                                            listOf(Color(0xFFFFF9C4), Color(0xFFFFD54F), Color(0xFFB58107)),
                                            startY = cy - r,
                                            endY = cy + r
                                        )
                                    )
                                } else {
                                    drawPath(path = path, color = Color(0xFF334155))
                                }
                            }
                        }
                    }

                    val rankTitleKey = when (stars) {
                        3 -> "laser_maze_rank_3star"
                        2 -> "laser_maze_rank_2star"
                        else -> "laser_maze_rank_1star"
                    }
                    Text(
                        text = Localization.getString(rankTitleKey, language),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFFD54F)
                        ),
                        modifier = Modifier.padding(top = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    val totalSec = elapsedTimeMs / 1000
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E293B).copy(alpha = 0.9f),
                        border = BorderStroke(1.2.dp, Color(0xFFFFD54F).copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = Localization.getString("your_time", language),
                                style = MaterialTheme.typography.labelMedium.copy(color = Color(0xFF94A3B8))
                            )
                            Text(
                                text = String.format("%02d:%02d.%d", totalSec / 60, totalSec % 60, (elapsedTimeMs % 1000) / 100),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFFD54F),
                                    fontFamily = FontFamily.Monospace
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1E293B).copy(alpha = 0.75f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("步數 / 最佳", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF94A3B8), fontSize = 10.sp))
                                Text("🔄 $moveCount / $parMoves", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8)))
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1E293B).copy(alpha = 0.75f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("水晶充能", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF94A3B8), fontSize = 10.sp))
                                Text("⚡ $litCount / $totalCount", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = Color(0xFF34D399)))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            SoundManager.playClick()
                            onNextLevel()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = if (currentLevel < 10) "▶ " + Localization.getString("laser_maze_next_level", language)
                            else "🔄 " + Localization.getString("play_again", language),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = Color.Black)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                SoundManager.playClick()
                                onLeaderboard()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF475569)),
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Text("🏆 " + Localization.getString("leaderboard_title", language), color = Color(0xFFE2E8F0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = {
                                SoundManager.playClick()
                                onBack()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF475569)),
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Text("🏠 " + Localization.getString("back_to_menu", language), color = Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BriefingMechanicItem(
    icon: String,
    title: String,
    desc: String,
    textColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = icon, fontSize = 20.sp, modifier = Modifier.padding(end = 10.dp))
        Column {
            Text(text = title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = textColor)
            Text(text = desc, fontSize = 11.sp, color = textColor.copy(alpha = 0.8f))
        }
    }
}
