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

/**
 * 水果結算對話框（手遊 3 星榮譽成就面板）
 */
@Composable
internal fun FruitResultDialog(
    score: Int,
    bestScore: Int,
    totalSliced: Int,
    maxCombo: Int,
    language: AppLanguage,
    onRestart: () -> Unit,
    onLeaderboard: () -> Unit,
    onBackToMenu: () -> Unit
) {
    val isNewRecord = score > bestScore && score > 0
    val starCount = when {
        score >= 1200 -> 3
        score >= 500 -> 2
        else -> 1
    }

    AlertDialog(
        onDismissRequest = onRestart,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 3 星榮譽評級展示
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 1..3) {
                        val isLit = i <= starCount
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = if (isLit) Color(0xFFFFD54F) else Color.Gray.copy(alpha = 0.35f),
                            modifier = Modifier.size(if (i == 2) 38.dp else 30.dp)
                        )
                        if (i < 3) Spacer(modifier = Modifier.width(6.dp))
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isNewRecord) "🎉 " + Localization.getString("new_record", language) else Localization.getString("stage_completed", language),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 燙金 3D 浮雕得分
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF2E1C11).copy(alpha = 0.9f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFFFD54F).copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = Localization.getString("final_score", language),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color(0xFFFFE082).copy(alpha = 0.8f),
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$score",
                            fontWeight = FontWeight.Black,
                            fontSize = 32.sp,
                            color = Color(0xFFFFD54F)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 數據統計晶片卡片
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = "🍉 切削數量", style = MaterialTheme.typography.labelSmall)
                            Text(text = "$totalSliced", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = "🔥 最高連擊", style = MaterialTheme.typography.labelSmall)
                            Text(text = "$maxCombo", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }

                if (isNewRecord) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "⭐ " + Localization.getString("record_broken", language),
                        color = Color(0xFFD32F2F),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 返回模式選單按鈕
                OutlinedButton(
                    onClick = onBackToMenu,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = Localization.getString("back_to_mode_menu", language), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onRestart,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = Localization.getString("play_again", language), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onLeaderboard,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(imageVector = Icons.Default.EmojiEvents, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = Localization.getString("leaderboard_title", language), fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * 切片工坊特調漸層果汁成果展彈窗（包含 3 星評級與返回按鈕）
 */
@Composable
internal fun JuiceResultDialog(
    result: JuiceResult,
    finalScore: Int,
    language: AppLanguage,
    onRestart: () -> Unit,
    onLeaderboard: () -> Unit,
    onBackToMenu: () -> Unit
) {
    var canInteract by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(1000L)
        canInteract = true
    }

    AlertDialog(
        onDismissRequest = {
            if (canInteract) onRestart()
        },
        properties = DialogProperties(
            dismissOnClickOutside = false,
            dismissOnBackPress = false
        ),
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "🍹 " + result.customTitleZh,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "主廚評級: ${result.grade} 級特調",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color(0xFFFF9800)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Canvas 精美果汁玻璃杯
                Canvas(modifier = Modifier.size(width = 120.dp, height = 150.dp)) {
                    val glassW = 80f
                    val glassH = 125f
                    val startX = (size.width - glassW) / 2f
                    val startY = 16f

                    val glassPath = Path().apply {
                        moveTo(startX, startY)
                        lineTo(startX + glassW, startY)
                        lineTo(startX + glassW - 8f, startY + glassH)
                        lineTo(startX + 8f, startY + glassH)
                        close()
                    }

                    clipPath(glassPath) {
                        drawRect(
                            brush = Brush.verticalGradient(result.gradientColors),
                            topLeft = Offset(startX, startY + 12f),
                            size = Size(glassW, glassH - 12f)
                        )

                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.45f),
                            topLeft = Offset(startX + 14f, startY + 28f),
                            size = Size(22f, 20f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.45f),
                            topLeft = Offset(startX + 44f, startY + 52f),
                            size = Size(20f, 18f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )

                        val bubbleOffsets = listOf(
                            Offset(startX + 26f, startY + 75f),
                            Offset(startX + 50f, startY + 90f),
                            Offset(startX + 36f, startY + 42f),
                            Offset(startX + 58f, startY + 32f)
                        )
                        for (bo in bubbleOffsets) {
                            drawCircle(color = Color.White.copy(alpha = 0.75f), radius = 2.8f, center = bo)
                        }
                    }

                    drawLine(
                        color = Color(0xFFFF4081),
                        start = Offset(startX + 28f, startY + 85f),
                        end = Offset(startX + glassW + 14f, startY - 12f),
                        strokeWidth = 6.5f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(startX + 28f, startY + 85f),
                        end = Offset(startX + glassW + 14f, startY - 12f),
                        strokeWidth = 2.5f,
                        cap = StrokeCap.Round
                    )

                    val garnishColor = result.garnishType.baseColor
                    val garnishInner = result.garnishType.innerColor
                    drawCircle(color = garnishColor, radius = 13f, center = Offset(startX + 6f, startY + 4f))
                    drawCircle(color = garnishInner, radius = 8f, center = Offset(startX + 6f, startY + 4f))

                    drawPath(
                        path = glassPath,
                        color = Color.White.copy(alpha = 0.85f),
                        style = Stroke(width = 3f)
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.55f),
                        start = Offset(startX + 6f, startY + 8f),
                        end = Offset(startX + 12f, startY + glassH - 8f),
                        strokeWidth = 2.5f,
                        cap = StrokeCap.Round
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    result.ingredientRatios.take(4).forEach { (type, pct) ->
                        val (emoji, name) = when (type) {
                            WorkshopItemType.CARROT -> "🥕" to "胡蘿蔔"
                            WorkshopItemType.BANANA -> "🍌" to "香蕉"
                            WorkshopItemType.CUCUMBER -> "🥒" to "黃瓜"
                            WorkshopItemType.STRAWBERRY_ROLL -> "🍓" to "草莓"
                            WorkshopItemType.RAINBOW_JELLY -> "🔮" to "果凍"
                            else -> "🍎" to "蔬果"
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            Text(
                                text = "$emoji $name $pct%",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = result.flavorDescriptionZh,
                    style = MaterialTheme.typography.bodySmall.copy(
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "${Localization.getString("final_score", language)}: $finalScore (+${result.bonusScore})",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onBackToMenu,
                    enabled = canInteract,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = Localization.getString("back_to_mode_menu", language), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onRestart,
                enabled = canInteract,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = Localization.getString("play_again", language), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onLeaderboard,
                enabled = canInteract,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = Localization.getString("leaderboard_title", language), fontWeight = FontWeight.Bold)
            }
        }
    )
}

internal fun triggerVibration(context: Context, durationMs: Long) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vibrator?.vibrate(durationMs)
        }
    } catch (_: Exception) {}
}
