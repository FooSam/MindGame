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
 * 1. 繪製日式道場檜木案板底盤與沉浸竹林陽光漫射 (Japanese Dojo Hinoki Board)
 */
internal fun DrawScope.drawDojoHinokiBoard(
    themeStyle: AppThemeStyle,
    particles: List<DojoFloatingParticle>
) {
    val w = size.width
    val h = size.height

    // 檜木主色深棕漸層底盤
    drawRect(
        brush = Brush.verticalGradient(
            listOf(
                Color(0xFF2E1C11),
                Color(0xFF22140C),
                Color(0xFF170D08)
            )
        ),
        size = size
    )

    // 精細縱向檜木條紋理 (Japanese Hinoki Woodgrain)
    val grainSpacing = 42f
    var gx = 0f
    while (gx < w) {
        drawLine(
            color = Color(0xFF3E2723).copy(alpha = 0.22f),
            start = Offset(gx, 0f),
            end = Offset(gx, h),
            strokeWidth = 2f
        )
        drawLine(
            color = Color(0xFF1B0F07).copy(alpha = 0.35f),
            start = Offset(gx + 2f, 0f),
            end = Offset(gx + 2f, h),
            strokeWidth = 1.5f
        )
        gx += grainSpacing
    }

    // 頂部神聖陽光漫射 (Volumetric Sunlight God-Rays)
    val rayOrigin = Offset(w * 0.5f, -60f)
    for (i in -4..4) {
        val targetX = w * 0.5f + i * (w * 0.18f)
        val rayPath = Path().apply {
            moveTo(rayOrigin.x - 20f, rayOrigin.y)
            lineTo(rayOrigin.x + 20f, rayOrigin.y)
            lineTo(targetX + 60f, h * 0.85f)
            lineTo(targetX - 60f, h * 0.85f)
            close()
        }
        drawPath(
            path = rayPath,
            brush = Brush.verticalGradient(
                listOf(
                    Color(0xFFFFECB3).copy(alpha = 0.08f),
                    Color(0xFFFFD54F).copy(alpha = 0.03f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = h * 0.85f
            )
        )
    }

    // 四周微倒角厚木道場邊框
    val borderW = 12f
    // 左、右倒角飾框
    drawRect(
        brush = Brush.horizontalGradient(listOf(Color(0xFF4E342E), Color(0xFF2E1C11))),
        topLeft = Offset.Zero,
        size = Size(borderW, h)
    )
    drawRect(
        brush = Brush.horizontalGradient(listOf(Color(0xFF2E1C11), Color(0xFF4E342E))),
        topLeft = Offset(w - borderW, 0f),
        size = Size(borderW, h)
    )
    // 溫潤金光內飾線 (1.5dp)
    drawLine(
        color = Color(0xFFFFD54F).copy(alpha = 0.28f),
        start = Offset(borderW, 0f),
        end = Offset(borderW, h),
        strokeWidth = 2f
    )
    drawLine(
        color = Color(0xFFFFD54F).copy(alpha = 0.28f),
        start = Offset(w - borderW, 0f),
        end = Offset(w - borderW, h),
        strokeWidth = 2f
    )

    // 飄落櫻花瓣與翠綠竹葉微粒 (隨風飄蕩與自轉)
    for (p in particles) {
        rotate(p.rotation, pivot = Offset(p.x, p.y)) {
            if (p.isLeaf) {
                // 翠綠飄逸竹葉
                val leafPath = Path().apply {
                    moveTo(p.x, p.y - p.size)
                    cubicTo(p.x + p.size * 0.45f, p.y - p.size * 0.3f, p.x + p.size * 0.45f, p.y + p.size * 0.3f, p.x, p.y + p.size)
                    cubicTo(p.x - p.size * 0.45f, p.y + p.size * 0.3f, p.x - p.size * 0.45f, p.y - p.size * 0.3f, p.x, p.y - p.size)
                    close()
                }
                drawPath(
                    path = leafPath,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF81C784).copy(alpha = p.alpha), Color(0xFF388E3C).copy(alpha = p.alpha * 0.8f))
                    )
                )
            } else {
                // 粉嫩櫻花瓣 (心形微凹雙瓣)
                val petalPath = Path().apply {
                    moveTo(p.x, p.y + p.size * 0.7f)
                    cubicTo(p.x - p.size * 0.8f, p.y, p.x - p.size * 0.6f, p.y - p.size * 0.7f, p.x, p.y - p.size * 0.3f)
                    cubicTo(p.x + p.size * 0.6f, p.y - p.size * 0.7f, p.x + p.size * 0.8f, p.y, p.x, p.y + p.size * 0.7f)
                    close()
                }
                drawPath(
                    path = petalPath,
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFFF80AB).copy(alpha = p.alpha), Color(0xFFFF4081).copy(alpha = p.alpha * 0.6f)),
                        center = Offset(p.x, p.y),
                        radius = p.size
                    )
                )
            }
        }
    }
}

/**
 * 2. 繪製次世代晶瑩有機水滴爆汁粒子 (Juice Splash Droplets)
 * 具備拉伸有機橢圓水滴、雙層透光色暈、左上方微高光白點 (Specular Highlight)
 */
internal fun DrawScope.drawHyperJuicyParticles(particles: List<JuiceParticle>) {
    for (p in particles) {
        val alpha = p.life.coerceIn(0f, 1f)
        val r = p.currentRadius
        val center = Offset(p.x, p.y)

        // 水滴外層微柔光
        drawCircle(
            color = p.color.copy(alpha = alpha * 0.35f),
            radius = r * 1.55f,
            center = center
        )

        // 水滴有機橢圓主體
        drawOval(
            brush = Brush.radialGradient(
                listOf(
                    p.color.copy(alpha = alpha * 0.95f),
                    p.color.copy(alpha = alpha * 0.7f)
                ),
                center = Offset(center.x - r * 0.25f, center.y - r * 0.25f),
                radius = r
            ),
            topLeft = Offset(center.x - r, center.y - r * 1.25f),
            size = Size(r * 2f, r * 2.5f)
        )

        // 水滴左上角晶亮微高光白點 (Specular Highlight)
        if (r >= 3f) {
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.85f),
                radius = (r * 0.28f).coerceAtLeast(1.2f),
                center = Offset(center.x - r * 0.35f, center.y - r * 0.45f)
            )
        }
    }
}

/**
 * 3. 繪製電光疾風斬痕刀光與撕裂星芒粒子 (Electric Plasma Blade Trail & Sparks)
 * 具備 4 層光學渲染：外層等離子光暈、中層電漿流光、核心純白鋒刃光芯、刀尖撕裂火花星芒
 */
internal fun DrawScope.drawElectricPlasmaBladeTrail(
    trailPoints: List<Offset>,
    sparks: List<BladeSparkParticle>,
    bladeCoreColor: Color,
    bladeGlowColor: Color,
    isFever: Boolean
) {
    // 1. 繪製刀刃多層拖尾斬痕
    if (trailPoints.size >= 2) {
        val total = trailPoints.size
        for (i in 0 until total - 1) {
            val p1 = trailPoints[i]
            val p2 = trailPoints[i + 1]
            val progress = i.toFloat() / total
            val strokeW = 18f * progress + 2f

            // 第一層：外層流動等離子廣域霓虹光暈 (Bloom Aura)
            drawLine(
                color = if (isFever) Color(0xFFFF1744).copy(alpha = progress * 0.6f) else bladeGlowColor.copy(alpha = progress * 0.65f),
                start = p1,
                end = p2,
                strokeWidth = strokeW * 2.8f,
                cap = StrokeCap.Round
            )

            // 第二層：中層飽和電漿流光 (Plasma Sheen)
            drawLine(
                color = if (isFever) Color(0xFFFFD54F).copy(alpha = progress * 0.85f) else Color(0xFF00E5FF).copy(alpha = progress * 0.85f),
                start = p1,
                end = p2,
                strokeWidth = strokeW * 1.5f,
                cap = StrokeCap.Round
            )

            // 第三層：核心極致純白鋒刃光芯 (Razor-Sharp White Core)
            drawLine(
                color = bladeCoreColor.copy(alpha = progress * 0.98f),
                start = p1,
                end = p2,
                strokeWidth = strokeW * 0.7f,
                cap = StrokeCap.Round
            )
        }
    }

    // 2. 繪製刀尖撕裂火花星芒 (Sparks Particle System)
    for (sp in sparks) {
        val alpha = sp.life.coerceIn(0f, 1f)
        val c = Offset(sp.x, sp.y)
        val s = sp.size

        // 火花微光暈
        drawCircle(
            color = sp.color.copy(alpha = alpha * 0.5f),
            radius = s * 1.8f,
            center = c
        )
        // 火花核心純白十字星芒
        drawLine(
            color = Color.White.copy(alpha = alpha * 0.95f),
            start = Offset(c.x - s * 1.4f, c.y),
            end = Offset(c.x + s * 1.4f, c.y),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = alpha * 0.95f),
            start = Offset(c.x, c.y - s * 1.4f),
            end = Offset(c.x, c.y + s * 1.4f),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )
    }
}

// =========================================================================
// 擬真水果全面重製與真實斷裂剖面繪製模組
// =========================================================================

/**
 * 繪製水果（未切開擬真水果 vs 切開兩半斷裂剖面）
 */
internal fun DrawScope.drawFruitItem(fruit: FruitItem) {
    if (!fruit.isSliced) {
        rotate(fruit.rotation, pivot = Offset(fruit.x, fruit.y)) {
            when (fruit.specialType) {
                SpecialFruitType.FUNNY_BOMB -> drawFunnyBomb(fruit)
                SpecialFruitType.FREEZE_BANANA -> drawFreezeBanana(fruit)
                SpecialFruitType.RAINBOW_WATERMELON -> drawRainbowWatermelon(fruit)
                SpecialFruitType.NONE -> drawRealisticFruit(fruit)
            }
        }
    } else {
        // 切開半塊 1（帶有剖面結構）
        val p1Center = Offset(fruit.x + fruit.piece1Offset.x, fruit.y + fruit.piece1Offset.y)
        rotate(fruit.piece1Rotation, pivot = p1Center) {
            drawFruitHalfSlice(fruit, isPiece1 = true)
        }
        // 切開半塊 2（帶有剖面結構）
        val p2Center = Offset(fruit.x + fruit.piece2Offset.x, fruit.y + fruit.piece2Offset.y)
        rotate(fruit.piece2Rotation, pivot = p2Center) {
            drawFruitHalfSlice(fruit, isPiece1 = false)
        }
    }
}

/**
 * 完整擬真水果繪製
 */
private fun DrawScope.drawRealisticFruit(fruit: FruitItem) {
    when (fruit.type) {
        FruitType.WATERMELON -> drawRealisticWatermelon(fruit)
        FruitType.BANANA -> drawRealisticBanana(fruit)
        FruitType.STRAWBERRY -> drawRealisticStrawberry(fruit)
        FruitType.PINEAPPLE -> drawRealisticPineapple(fruit)
        FruitType.KIWI -> drawRealisticKiwi(fruit)
        FruitType.DRAGON_FRUIT -> drawRealisticDragonFruit(fruit)
        FruitType.GOLDEN_APPLE -> drawRealisticGoldenApple(fruit)
    }
}

/**
 * 1. 擬真西瓜：立體球形天光漸層、墨綠交錯波浪瓜皮紋路、瓜蒂與立體月牙高光弧
 */
private fun DrawScope.drawRealisticWatermelon(fruit: FruitItem) {
    val center = Offset(fruit.x, fruit.y)
    val r = fruit.radius

    // 球體 3D 天光漸層底色 (左上受光翠綠，右下深林墨綠陰影)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF43A047), Color(0xFF2E7D32), Color(0xFF1B5E20)),
            center = Offset(center.x - r * 0.35f, center.y - r * 0.35f),
            radius = r * 1.15f
        ),
        radius = r,
        center = center
    )

    // 墨綠黑相間波浪西瓜條紋
    for (i in 0 until 6) {
        val angle = i * (Math.PI / 3.0)
        val x1 = center.x + cos(angle).toFloat() * r * 0.92f
        val y1 = center.y + sin(angle).toFloat() * r * 0.92f
        val x2 = center.x + cos(angle + 0.35).toFloat() * r * 0.25f
        val y2 = center.y + sin(angle + 0.35).toFloat() * r * 0.25f
        drawLine(
            color = Color(0xFF0F3813),
            start = Offset(x1, y1),
            end = Offset(x2, y2),
            strokeWidth = r * 0.18f,
            cap = StrokeCap.Round
        )
    }

    // 球體立體天光月牙弧 (次表面反射光)
    drawOval(
        color = Color.White.copy(alpha = 0.28f),
        topLeft = Offset(center.x - r * 0.65f, center.y - r * 0.65f),
        size = Size(r * 0.65f, r * 0.42f)
    )

    // 西瓜深褐果蒂
    drawCircle(color = Color(0xFF3E2723), radius = r * 0.08f, center = Offset(center.x, center.y - r * 0.94f))
}

/**
 * 2. 擬真香蕉：優雅彎月月牙輪廓、熟成金黃與果蒂微青過渡、兩端深褐果蒂、立體稜角光影
 */
private fun DrawScope.drawRealisticBanana(fruit: FruitItem) {
    val center = Offset(fruit.x, fruit.y)
    val r = fruit.radius

    val bananaPath = Path().apply {
        moveTo(center.x - r * 0.88f, center.y + r * 0.35f)
        cubicTo(
            center.x - r * 0.5f, center.y - r * 0.8f,
            center.x + r * 0.5f, center.y - r * 0.8f,
            center.x + r * 0.88f, center.y + r * 0.25f
        )
        cubicTo(
            center.x + r * 0.42f, center.y - r * 0.35f,
            center.x - r * 0.42f, center.y - r * 0.35f,
            center.x - r * 0.88f, center.y + r * 0.35f
        )
        close()
    }

    drawPath(
        path = bananaPath,
        brush = Brush.linearGradient(
            listOf(Color(0xFF81C784), Color(0xFFFFD54F), Color(0xFFFFEE58), Color(0xFFFFC107)),
            start = Offset(center.x - r, center.y),
            end = Offset(center.x + r, center.y)
        )
    )

    // 果蒂深褐尖端
    drawCircle(color = Color(0xFF4E342E), radius = r * 0.1f, center = Offset(center.x - r * 0.88f, center.y + r * 0.35f))
    drawCircle(color = Color(0xFF3E2723), radius = r * 0.08f, center = Offset(center.x + r * 0.88f, center.y + r * 0.25f))

    // 稜角立體高光線
    val ridgePath = Path().apply {
        moveTo(center.x - r * 0.78f, center.y + r * 0.22f)
        cubicTo(
            center.x - r * 0.4f, center.y - r * 0.58f,
            center.x + r * 0.4f, center.y - r * 0.58f,
            center.x + r * 0.78f, center.y + r * 0.12f
        )
    }
    drawPath(path = ridgePath, color = Color.White.copy(alpha = 0.45f), style = Stroke(width = 3.5f))
}

/**
 * 3. 擬真草莓：立體水滴心形輪廓、鮮紅向深紅漸層、5瓣星形立體綠萼、金色微凹小種子
 */
private fun DrawScope.drawRealisticStrawberry(fruit: FruitItem) {
    val center = Offset(fruit.x, fruit.y)
    val r = fruit.radius

    val berryPath = Path().apply {
        moveTo(center.x, center.y + r * 0.98f) // 底部圓尖
        cubicTo(
            center.x - r * 0.98f, center.y + r * 0.4f,
            center.x - r * 0.88f, center.y - r * 0.68f,
            center.x, center.y - r * 0.68f
        )
        cubicTo(
            center.x + r * 0.88f, center.y - r * 0.68f,
            center.x + r * 0.98f, center.y + r * 0.4f,
            center.x, center.y + r * 0.98f
        )
        close()
    }

    drawPath(
        path = berryPath,
        brush = Brush.radialGradient(
            listOf(Color(0xFFFF5252), Color(0xFFD50000), Color(0xFF880E4F)),
            center = Offset(center.x - r * 0.25f, center.y - r * 0.15f),
            radius = r * 1.18f
        )
    )

    // 金黃微凹草莓種子點
    val seedOffsets = listOf(
        Offset(0f, 0f),
        Offset(-0.4f, -0.3f), Offset(0.4f, -0.3f),
        Offset(-0.45f, 0.2f), Offset(0.45f, 0.2f),
        Offset(-0.25f, 0.55f), Offset(0.25f, 0.55f),
        Offset(0f, 0.75f), Offset(0f, -0.45f)
    )
    for (so in seedOffsets) {
        val sx = center.x + so.x * r * 0.75f
        val sy = center.y + so.y * r * 0.75f
        drawCircle(color = Color(0xFF4A0000), radius = 3.8f, center = Offset(sx + 1f, sy + 1f))
        drawCircle(color = Color(0xFFFFD54F), radius = 2.8f, center = Offset(sx, sy))
        drawCircle(color = Color.White.copy(alpha = 0.8f), radius = 1.0f, center = Offset(sx - 0.8f, sy - 0.8f))
    }

    // 頂部 5 瓣星形立體綠萼蒂頭
    for (i in 0 until 5) {
        val leafAngle = i * (Math.PI * 2 / 5.0) - Math.PI / 2.0
        val lx = center.x + cos(leafAngle).toFloat() * r * 0.58f
        val ly = center.y - r * 0.65f + sin(leafAngle).toFloat() * r * 0.38f
        drawLine(
            color = Color(0xFF43A047),
            start = Offset(center.x, center.y - r * 0.65f),
            end = Offset(lx, ly),
            strokeWidth = 6.5f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * 4. 擬真鳳梨：卵形金黃果身、交錯立體蜂巢鱗甲、頂部層疊鋸齒墨綠葉冠
 */
private fun DrawScope.drawRealisticPineapple(fruit: FruitItem) {
    val center = Offset(fruit.x, fruit.y)
    val r = fruit.radius

    // 卵形果體
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFFFFB300), Color(0xFFFF8F00), Color(0xFFE65100))
        ),
        topLeft = Offset(center.x - r * 0.75f, center.y - r * 0.8f),
        size = Size(r * 1.5f, r * 1.7f),
        cornerRadius = CornerRadius(r * 0.7f, r * 0.8f)
    )

    // 交叉菱形蜂巢網格紋理
    for (row in -3..3) {
        val y = center.y + row * (r * 0.24f)
        drawLine(
            color = Color(0xFFBF360C),
            start = Offset(center.x - r * 0.65f, y - r * 0.2f),
            end = Offset(center.x + r * 0.65f, y + r * 0.2f),
            strokeWidth = 3f
        )
        drawLine(
            color = Color(0xFFBF360C),
            start = Offset(center.x - r * 0.65f, y + r * 0.2f),
            end = Offset(center.x + r * 0.65f, y - r * 0.2f),
            strokeWidth = 3f
        )
        // 蜂巢中心微凸金黃高光點
        drawCircle(color = Color(0xFFFFEE58), radius = 2.5f, center = Offset(center.x, y))
    }

    // 頂部層疊墨綠鋸齒葉冠
    for (i in -2..2) {
        val leafPath = Path().apply {
            val bx = center.x + i * (r * 0.25f)
            moveTo(bx, center.y - r * 0.75f)
            lineTo(bx + i * (r * 0.16f), center.y - r * 1.38f)
            lineTo(bx + 7f, center.y - r * 0.75f)
            close()
        }
        drawPath(path = leafPath, color = Color(0xFF2E7D32))
    }
}

/**
 * 5. 擬真奇異果：棕褐絨毛外皮、立體光澤、細密絨毛斑點、深色果蒂
 */
private fun DrawScope.drawRealisticKiwi(fruit: FruitItem) {
    val center = Offset(fruit.x, fruit.y)
    val r = fruit.radius

    // 橢圓絨毛外皮
    drawRoundRect(
        brush = Brush.radialGradient(
            listOf(Color(0xFF8D6E63), Color(0xFF6D4C41), Color(0xFF4E342E)),
            center = Offset(center.x - r * 0.25f, center.y - r * 0.25f),
            radius = r * 1.1f
        ),
        topLeft = Offset(center.x - r * 0.85f, center.y - r),
        size = Size(r * 1.7f, r * 2f),
        cornerRadius = CornerRadius(r * 0.85f, r)
    )
    // 絨毛細斑光點
    for (i in 0 until 14) {
        val a = i * (Math.PI / 7.0)
        val fx = center.x + cos(a).toFloat() * r * 0.62f
        val fy = center.y + sin(a).toFloat() * r * 0.72f
        drawCircle(color = Color(0xFF3E2723), radius = 2.4f, center = Offset(fx, fy))
    }
    drawCircle(color = Color(0xFF271510), radius = r * 0.12f, center = Offset(center.x, center.y - r * 0.95f))
}

/**
 * 6. 擬真火龍果：概念圖焦點！立體洋紅果體、多層外翹翡翠尖瓣龍鱗（根部洋紅漸層至尖端青翠）
 */
private fun DrawScope.drawRealisticDragonFruit(fruit: FruitItem) {
    val center = Offset(fruit.x, fruit.y)
    val r = fruit.radius

    // 洋紅果體 (天光飽和徑向漸層)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFF4081), Color(0xFFE91E63), Color(0xFF880E4F)),
            center = Offset(center.x - r * 0.22f, center.y - r * 0.22f),
            radius = r * 1.05f
        ),
        radius = r * 0.9f,
        center = center
    )

    // 外翻翡翠龍鱗尖瓣 (6片，外翹立體感)
    for (i in 0 until 6) {
        val angle = i * (Math.PI / 3.0)
        val sx = center.x + cos(angle).toFloat() * r * 0.8f
        val sy = center.y + sin(angle).toFloat() * r * 0.8f
        val tipX = center.x + cos(angle).toFloat() * (r * 1.3f)
        val tipY = center.y + sin(angle).toFloat() * (r * 1.3f)

        val scalePath = Path().apply {
            moveTo(sx - 11f, sy)
            lineTo(tipX, tipY)
            lineTo(sx + 11f, sy)
            close()
        }
        drawPath(
            path = scalePath,
            brush = Brush.linearGradient(
                listOf(Color(0xFFE91E63), Color(0xFF00E676)),
                start = Offset(sx, sy),
                end = Offset(tipX, tipY)
            )
        )
    }
}

/**
 * 7. 擬真金蘋果：奢華純金金屬高光弧、蘋果雙凹造型、神聖星芒環繞
 */
private fun DrawScope.drawRealisticGoldenApple(fruit: FruitItem) {
    val center = Offset(fruit.x, fruit.y)
    val r = fruit.radius

    val applePath = Path().apply {
        moveTo(center.x, center.y - r * 0.7f)
        cubicTo(center.x - r * 0.9f, center.y - r * 0.95f, center.x - r * 1.1f, center.y + r * 0.3f, center.x - r * 0.5f, center.y + r * 0.95f)
        cubicTo(center.x - r * 0.2f, center.y + r * 0.85f, center.x + r * 0.2f, center.y + r * 0.85f, center.x + r * 0.5f, center.y + r * 0.95f)
        cubicTo(center.x + r * 1.1f, center.y + r * 0.3f, center.x + r * 0.9f, center.y - r * 0.95f, center.x, center.y - r * 0.7f)
        close()
    }

    drawPath(
        path = applePath,
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFFFF0), Color(0xFFFFD54F), Color(0xFFFFB300), Color(0xFFE65100)),
            center = Offset(center.x - r * 0.28f, center.y - r * 0.28f),
            radius = r * 1.25f
        )
    )

    // 果梗與小綠葉
    drawLine(
        color = Color(0xFF5D4037),
        start = Offset(center.x, center.y - r * 0.7f),
        end = Offset(center.x + r * 0.15f, center.y - r * 1.05f),
        strokeWidth = 4.5f,
        cap = StrokeCap.Round
    )
    drawOval(
        color = Color(0xFF66BB6A),
        topLeft = Offset(center.x + r * 0.08f, center.y - r * 1.1f),
        size = Size(r * 0.35f, r * 0.2f)
    )

    // 金屬高光星芒
    drawCircle(
        color = Color.White.copy(alpha = 0.85f),
        radius = r * 0.22f,
        center = Offset(center.x - r * 0.35f, center.y - r * 0.3f)
    )
}

/**
 * 搞怪炸彈：厚重霧黑金屬球體、金色引信套筒、麻繩引信跳動火花
 */
private fun DrawScope.drawFunnyBomb(fruit: FruitItem) {
    val center = Offset(fruit.x, fruit.y)
    val r = fruit.radius

    // 厚實黑金屬球體
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF546E7A), Color(0xFF263238), Color(0xFF000000)),
            center = Offset(center.x - r * 0.28f, center.y - r * 0.28f),
            radius = r
        ),
        radius = r,
        center = center
    )

    // 金屬引信基座
    drawRoundRect(
        color = Color(0xFFFFB300),
        topLeft = Offset(center.x - 10f, center.y - r - 8f),
        size = Size(20f, 10f),
        cornerRadius = CornerRadius(3f, 3f)
    )

    // 麻繩引信
    drawLine(
        color = Color(0xFF8D6E63),
        start = Offset(center.x, center.y - r - 8f),
        end = Offset(center.x + 18f, center.y - r - 26f),
        strokeWidth = 6f,
        cap = StrokeCap.Round
    )

    // 燃燒火花 (Sparks)
    drawCircle(color = Color(0xFFFF5722), radius = 11f, center = Offset(center.x + 18f, center.y - r - 26f))
    drawCircle(color = Color(0xFFFFEB3B), radius = 6f, center = Offset(center.x + 18f, center.y - r - 26f))
}

private fun DrawScope.drawFreezeBanana(fruit: FruitItem) {
    val center = Offset(fruit.x, fruit.y)
    drawCircle(color = Color(0x6680D8FF), radius = fruit.radius * 1.25f, center = center)
    drawRealisticBanana(fruit)
}

private fun DrawScope.drawRainbowWatermelon(fruit: FruitItem) {
    val center = Offset(fruit.x, fruit.y)
    drawCircle(
        brush = Brush.sweepGradient(
            listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Magenta, Color.Red),
            center = center
        ),
        radius = fruit.radius * 1.2f,
        center = center
    )
    drawRealisticWatermelon(fruit)
}

/**
 * 水果切開後真實斷裂剖面半塊 (Fruit Half Slice)
 * 雙層果肉厚度、瓜皮白層、晶亮水滴高光黑籽、果汁溢出反光
 */
private fun DrawScope.drawFruitHalfSlice(fruit: FruitItem, isPiece1: Boolean) {
    val offset = if (isPiece1) fruit.piece1Offset else fruit.piece2Offset
    val center = Offset(fruit.x + offset.x, fruit.y + offset.y)
    val r = fruit.radius
    val alpha = fruit.alpha.coerceIn(0f, 1f)
    val sign = if (isPiece1) 1f else -1f

    when (fruit.type) {
        FruitType.BANANA -> {
            // 🍌 香蕉專屬斷截：弧形長條香蕉果身 + 斜切橢圓截面
            val bananaHalfPath = Path().apply {
                moveTo(center.x - r * 0.85f * sign, center.y + r * 0.32f)
                cubicTo(
                    center.x - r * 0.45f * sign, center.y - r * 0.65f,
                    center.x, center.y - r * 0.65f,
                    center.x + r * 0.15f * sign, center.y - r * 0.15f
                )
                lineTo(center.x - r * 0.05f * sign, center.y + r * 0.38f)
                cubicTo(
                    center.x - r * 0.35f * sign, center.y - r * 0.22f,
                    center.x - r * 0.68f * sign, center.y + r * 0.12f,
                    center.x - r * 0.85f * sign, center.y + r * 0.32f
                )
                close()
            }
            drawPath(
                path = bananaHalfPath,
                brush = Brush.linearGradient(
                    listOf(Color(0xFF81C784), Color(0xFFFFD54F), Color(0xFFFFEE58), Color(0xFFFFD54F)),
                    start = Offset(center.x - r * sign, center.y),
                    end = Offset(center.x + r * sign, center.y)
                ),
                alpha = alpha
            )

            // 斜切果肉斷面 (奶油象牙白)
            drawOval(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFFFFF0), Color(0xFFFFF9C4), Color(0xFFFFF176)),
                    center = Offset(center.x + r * 0.05f * sign, center.y + r * 0.1f),
                    radius = r * 0.42f
                ),
                topLeft = Offset(center.x + r * 0.05f * sign - r * 0.35f, center.y + r * 0.1f - r * 0.28f),
                size = Size(r * 0.7f, r * 0.56f),
                alpha = alpha
            )

            // 中心三瓣 Y 字形果核與黑芝麻微粒
            val coreCenter = Offset(center.x + r * 0.05f * sign, center.y + r * 0.1f)
            for (ang in listOf(-Math.PI / 2.0, Math.PI / 6.0, Math.PI * 5.0 / 6.0)) {
                val cx = coreCenter.x + cos(ang).toFloat() * r * 0.16f
                val cy = coreCenter.y + sin(ang).toFloat() * r * 0.12f
                drawLine(
                    color = Color(0xFFD7CCC8).copy(alpha = alpha * 0.9f),
                    start = coreCenter,
                    end = Offset(cx, cy),
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color(0xFF5D4037).copy(alpha = alpha * 0.85f),
                    radius = 2.8f,
                    center = Offset(cx, cy)
                )
            }
        }

        FruitType.WATERMELON -> {
            // 🍉 西瓜雙瓣：深綠瓜皮外緣 + 白綠皮層 + 鮮紅沙瓤 + 水滴高光黑瓜籽 + 溢出果汁光點
            val halfPath = Path().apply {
                arcTo(
                    rect = Rect(center.x - r, center.y - r, center.x + r, center.y + r),
                    startAngleDegrees = if (isPiece1) 0f else 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = true
                )
                close()
            }
            drawPath(path = halfPath, color = Color(0xFF1B5E20).copy(alpha = alpha))

            // 瓜皮墨綠條紋
            for (i in -3..3) {
                val stripeX = center.x + i * (r * 0.28f)
                drawLine(
                    color = Color(0xFF0F3813).copy(alpha = alpha * 0.85f),
                    start = Offset(stripeX, center.y),
                    end = Offset(stripeX, center.y + sign * r * 0.92f),
                    strokeWidth = 5f
                )
            }

            // 白綠瓜皮厚層 (厚度立體感)
            val innerPath = Path().apply {
                arcTo(
                    rect = Rect(center.x - r * 0.88f, center.y - r * 0.88f, center.x + r * 0.88f, center.y + r * 0.88f),
                    startAngleDegrees = if (isPiece1) 0f else 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = true
                )
                close()
            }
            drawPath(path = innerPath, color = Color(0xFFE8F5E9).copy(alpha = alpha))

            // 鮮紅多汁沙瓤果肉
            val pulpPath = Path().apply {
                arcTo(
                    rect = Rect(center.x - r * 0.78f, center.y - r * 0.78f, center.x + r * 0.78f, center.y + r * 0.78f),
                    startAngleDegrees = if (isPiece1) 0f else 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = true
                )
                close()
            }
            drawPath(
                path = pulpPath,
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFF2A48), Color(0xFFEF5350), Color(0xFFD32F2F)),
                    center = center,
                    radius = r * 0.85f
                ),
                alpha = alpha
            )

            // 淚滴狀黑西瓜籽 + 高光點 (概念圖細節)
            for (i in 1..4) {
                val seedX = center.x + (i - 2.5f) * (r * 0.32f)
                val seedY = center.y + sign * r * 0.38f
                drawOval(
                    color = Color(0xFF1A1A1A).copy(alpha = alpha),
                    topLeft = Offset(seedX - 3.5f, seedY - 5f),
                    size = Size(7f, 10f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.85f),
                    radius = 1.4f,
                    center = Offset(seedX - 1.2f, seedY - 2.2f)
                )
            }

            // 溢出晶亮果汁反光小亮點
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.65f),
                radius = 3.2f,
                center = Offset(center.x + r * 0.2f, center.y + sign * r * 0.15f)
            )
        }

        FruitType.STRAWBERRY -> {
            // 🍓 草莓斷面：倒圓錐心形斷面 + 放射狀果髓紋理
            val berryPath = Path().apply {
                if (isPiece1) {
                    moveTo(center.x - r * 0.8f, center.y)
                    cubicTo(
                        center.x - r * 0.85f, center.y - r * 0.7f,
                        center.x, center.y - r * 0.7f,
                        center.x, center.y - r * 0.4f
                    )
                    cubicTo(
                        center.x, center.y - r * 0.7f,
                        center.x + r * 0.85f, center.y - r * 0.7f,
                        center.x + r * 0.8f, center.y
                    )
                    close()
                } else {
                    moveTo(center.x - r * 0.8f, center.y)
                    cubicTo(
                        center.x - r * 0.7f, center.y + r * 0.5f,
                        center.x - r * 0.3f, center.y + r * 0.95f,
                        center.x, center.y + r * 0.95f
                    )
                    cubicTo(
                        center.x + r * 0.3f, center.y + r * 0.95f,
                        center.x + r * 0.7f, center.y + r * 0.5f,
                        center.x + r * 0.8f, center.y
                    )
                    close()
                }
            }
            drawPath(path = berryPath, color = Color(0xFFD32F2F).copy(alpha = alpha))

            // 淡粉紅果肉層
            val innerBerry = Path().apply {
                if (isPiece1) {
                    moveTo(center.x - r * 0.65f, center.y)
                    cubicTo(center.x - r * 0.68f, center.y - r * 0.55f, center.x, center.y - r * 0.55f, center.x, center.y - r * 0.32f)
                    cubicTo(center.x, center.y - r * 0.55f, center.x + r * 0.68f, center.y - r * 0.55f, center.x + r * 0.65f, center.y)
                    close()
                } else {
                    moveTo(center.x - r * 0.65f, center.y)
                    cubicTo(center.x - r * 0.55f, center.y + r * 0.4f, center.x - r * 0.2f, center.y + r * 0.75f, center.x, center.y + r * 0.75f)
                    cubicTo(center.x + r * 0.2f, center.y + r * 0.75f, center.x + r * 0.55f, center.y + r * 0.4f, center.x + r * 0.65f, center.y)
                    close()
                }
            }
            drawPath(path = innerBerry, color = Color(0xFFFFCDD2).copy(alpha = alpha))

            // 白色放射狀果髓紋
            for (i in -3..3) {
                val spokeX = center.x + i * (r * 0.18f)
                val targetY = if (isPiece1) center.y - r * 0.45f else center.y + r * 0.55f
                drawLine(
                    color = Color.White.copy(alpha = alpha * 0.75f),
                    start = Offset(center.x, center.y),
                    end = Offset(spokeX, targetY),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
            }
        }

        FruitType.KIWI -> {
            // 🥝 奇異果剖面：棕褐毛茸外皮 + 翠綠透光果肉 + 乳白果心 + 放射黑籽圈
            val halfPath = Path().apply {
                arcTo(
                    rect = Rect(center.x - r * 0.88f, center.y - r, center.x + r * 0.88f, center.y + r),
                    startAngleDegrees = if (isPiece1) 0f else 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = true
                )
                close()
            }
            drawPath(path = halfPath, color = Color(0xFF6D4C41).copy(alpha = alpha))

            // 翡翠翠綠果肉
            val pulpPath = Path().apply {
                arcTo(
                    rect = Rect(center.x - r * 0.78f, center.y - r * 0.9f, center.x + r * 0.78f, center.y + r * 0.9f),
                    startAngleDegrees = if (isPiece1) 0f else 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = true
                )
                close()
            }
            drawPath(path = pulpPath, color = Color(0xFF81C784).copy(alpha = alpha))

            // 乳白果芯
            drawOval(
                color = Color(0xFFF1F8E9).copy(alpha = alpha),
                topLeft = Offset(center.x - r * 0.22f, center.y + (if (isPiece1) 0f else -r * 0.35f)),
                size = Size(r * 0.44f, r * 0.35f)
            )

            // 放射狀黑籽環 (10顆)
            for (i in 0 until 10) {
                val a = (i * (Math.PI / 9.0)) + (if (isPiece1) 0.0 else Math.PI)
                val sx = center.x + cos(a).toFloat() * (r * 0.42f)
                val sy = center.y + sin(a).toFloat() * (r * 0.38f)
                drawLine(
                    color = Color.White.copy(alpha = alpha * 0.5f),
                    start = Offset(center.x, center.y),
                    end = Offset(sx, sy),
                    strokeWidth = 1.5f
                )
                drawCircle(color = Color(0xFF212121).copy(alpha = alpha), radius = 2.8f, center = Offset(sx, sy))
            }
        }

        FruitType.DRAGON_FRUIT -> {
            // 🐉 火龍果半塊：洋紅龍鱗外皮 + 雪白晶瑩果肉 + 密布黑芝麻籽
            val halfPath = Path().apply {
                arcTo(
                    rect = Rect(center.x - r * 0.9f, center.y - r * 0.9f, center.x + r * 0.9f, center.y + r * 0.9f),
                    startAngleDegrees = if (isPiece1) 0f else 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = true
                )
                close()
            }
            drawPath(path = halfPath, color = Color(0xFFC2185B).copy(alpha = alpha))

            // 外翻翠綠鱗尖
            for (i in 0..3) {
                val angle = (i * (Math.PI / 3.0)) + (if (isPiece1) 0.0 else Math.PI)
                val lx = center.x + cos(angle).toFloat() * r * 0.9f
                val ly = center.y + sin(angle).toFloat() * r * 0.9f
                drawCircle(color = Color(0xFF43A047).copy(alpha = alpha), radius = 6f, center = Offset(lx, ly))
            }

            // 雪白果肉
            val pulpPath = Path().apply {
                arcTo(
                    rect = Rect(center.x - r * 0.78f, center.y - r * 0.78f, center.x + r * 0.78f, center.y + r * 0.78f),
                    startAngleDegrees = if (isPiece1) 0f else 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = true
                )
                close()
            }
            drawPath(path = pulpPath, color = Color(0xFFFAFAFA).copy(alpha = alpha))

            // 散佈芝麻黑點
            val seedOffsets = listOf(
                Offset(-0.4f, 0.2f), Offset(-0.2f, 0.4f), Offset(0f, 0.3f), Offset(0.3f, 0.2f),
                Offset(-0.35f, 0.55f), Offset(0.15f, 0.5f), Offset(0.35f, 0.45f),
                Offset(-0.1f, 0.65f), Offset(0.25f, 0.65f)
            )
            for (so in seedOffsets) {
                val kx = center.x + so.x * r * 0.85f
                val ky = center.y + sign * so.y * r * 0.85f
                drawCircle(color = Color(0xFF212121).copy(alpha = alpha), radius = 2.4f, center = Offset(kx, ky))
            }
        }

        FruitType.PINEAPPLE -> {
            // 🍍 鳳梨切片：金黃鱗格皮層 + 亮黃果肉旋轉纖維紋 + 緊密圓形果心
            val halfPath = Path().apply {
                arcTo(
                    rect = Rect(center.x - r * 0.85f, center.y - r * 0.85f, center.x + r * 0.85f, center.y + r * 0.85f),
                    startAngleDegrees = if (isPiece1) 0f else 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = true
                )
                close()
            }
            drawPath(path = halfPath, color = Color(0xFFFFA000).copy(alpha = alpha))

            val pulpPath = Path().apply {
                arcTo(
                    rect = Rect(center.x - r * 0.75f, center.y - r * 0.75f, center.x + r * 0.75f, center.y + r * 0.75f),
                    startAngleDegrees = if (isPiece1) 0f else 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = true
                )
                close()
            }
            drawPath(path = pulpPath, color = Color(0xFFFFEE58).copy(alpha = alpha))

            // 旋轉螺旋果肉放射纖維
            for (i in 0 until 8) {
                val a = (i * (Math.PI / 7.0)) + (if (isPiece1) 0.0 else Math.PI)
                val fx = center.x + cos(a).toFloat() * (r * 0.65f)
                val fy = center.y + sin(a).toFloat() * (r * 0.65f)
                drawLine(
                    color = Color(0xFFFFD54F).copy(alpha = alpha * 0.7f),
                    start = Offset(center.x, center.y),
                    end = Offset(fx, fy),
                    strokeWidth = 2.5f
                )
            }
            drawCircle(color = Color(0xFFFFF59D).copy(alpha = alpha), radius = r * 0.22f, center = Offset(center.x, center.y + sign * r * 0.15f))
        }

        FruitType.GOLDEN_APPLE -> {
            // 🍏 金蘋果剖面：耀眼奢華金皮 + 象牙白果肉 + 星狀果核室與深褐種子
            val appleHalf = Path().apply {
                arcTo(
                    rect = Rect(center.x - r * 0.85f, center.y - r * 0.85f, center.x + r * 0.85f, center.y + r * 0.85f),
                    startAngleDegrees = if (isPiece1) 0f else 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = true
                )
                close()
            }
            drawPath(
                path = appleHalf,
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFFFDE7), Color(0xFFFFD700), Color(0xFFFFA000)),
                    center = center,
                    radius = r
                ),
                alpha = alpha
            )

            // 象牙白果肉
            val pulpPath = Path().apply {
                arcTo(
                    rect = Rect(center.x - r * 0.76f, center.y - r * 0.76f, center.x + r * 0.76f, center.y + r * 0.76f),
                    startAngleDegrees = if (isPiece1) 0f else 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = true
                )
                close()
            }
            drawPath(path = pulpPath, color = Color(0xFFFFFDE7).copy(alpha = alpha))

            // 星形果核室
            drawCircle(color = Color(0xFFFFE082).copy(alpha = alpha * 0.85f), radius = r * 0.2f, center = Offset(center.x, center.y + sign * r * 0.2f))
            drawOval(
                color = Color(0xFF3E2723).copy(alpha = alpha),
                topLeft = Offset(center.x - 7f, center.y + sign * r * 0.2f - 4f),
                size = Size(6f, 9f)
            )
            drawOval(
                color = Color(0xFF3E2723).copy(alpha = alpha),
                topLeft = Offset(center.x + 2f, center.y + sign * r * 0.2f - 4f),
                size = Size(6f, 9f)
            )
        }
    }
}

/**
 * 繪製 ECG 心電圖波形
 */
internal fun DrawScope.drawEcgWave(phase: Float, isCritical: Boolean) {
    val path = Path()
    val width = size.width
    val height = size.height
    val midY = height / 2f

    val color = if (isCritical) Color(0xFFEF5350) else Color(0xFF00E676)

    path.moveTo(0f, midY)
    val pulseX = width * phase
    for (x in 0..width.toInt()) {
        val xf = x.toFloat()
        val dist = xf - pulseX
        val y = if (dist in -10f..10f) {
            when {
                dist < -4f -> midY + 6f
                dist < 2f -> midY - 12f
                else -> midY + 8f
            }
        } else {
            midY
        }
        path.lineTo(xf, y)
    }

    drawPath(path = path, color = color, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
}

/**
 * 繪製心跳立體浮點跳動心臟 (最後 15 秒)
 * - 寬度動態自適應佔螢幕寬度 65% 以上 (大於 60% 規格需求)
 * - 提高透明度 (降低 alpha 至 0.04f ~ 0.12f)，採用由中心向外柔和消融羽化的徑向漸層
 * - 營造深沉迫切的心跳臨場氛圍，柔美朦朧且絕不遮蔽前景水果與手勢視線
 */
internal fun DrawScope.drawHeartbeatPulsingArt(center: Offset, scale: Float, alpha: Float) {
    val heartWidth = size.width * 0.65f
    val r = (heartWidth / 2.2f) * scale
    val path = Path().apply {
        moveTo(center.x, center.y - r * 0.25f)
        cubicTo(center.x - r * 0.6f, center.y - r * 0.8f, center.x - r * 1.1f, center.y - r * 0.2f, center.x - r * 1.1f, center.y + r * 0.25f)
        cubicTo(center.x - r * 1.1f, center.y + r * 0.7f, center.x - r * 0.5f, center.y + r * 1.1f, center.x, center.y + r * 1.4f)
        cubicTo(center.x + r * 0.5f, center.y + r * 1.1f, center.x + r * 1.1f, center.y + r * 0.7f, center.x + r * 1.1f, center.y + r * 0.25f)
        cubicTo(center.x + r * 1.1f, center.y - r * 0.2f, center.x + r * 0.6f, center.y - r * 0.8f, center.x, center.y - r * 0.25f)
        close()
    }
    val heartAlpha = alpha.coerceIn(0.04f, 0.12f)
    // 柔和羽化徑向漸層：核心柔光、邊緣漸層消融至全透明，營造半透明朦朧心跳氛圍
    drawPath(
        path = path,
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFE53935).copy(alpha = heartAlpha),
                Color(0xFFD32F2F).copy(alpha = heartAlpha * 0.5f),
                Color(0xFFC62828).copy(alpha = 0f)
            ),
            center = center,
            radius = r * 1.35f
        )
    )
    // 外層極淡輪廓微光
    drawPath(
        path = path,
        color = Color(0xFFFF5252).copy(alpha = heartAlpha * 0.6f),
        style = Stroke(width = 2f)
    )
}

/**
 * 墨水噴濺視野遮罩 (炸彈被切中後覆蓋 2 秒)
 */
internal fun DrawScope.drawInkSplatterMask(size: Size, alpha: Float) {
    val inkColor = Color(0xFF1A1A1A).copy(alpha = (alpha * 0.85f).coerceIn(0f, 0.85f))
    drawCircle(color = inkColor, radius = size.width * 0.38f, center = Offset(size.width * 0.35f, size.height * 0.4f))
    drawCircle(color = inkColor, radius = size.width * 0.3f, center = Offset(size.width * 0.68f, size.height * 0.55f))
    drawCircle(color = inkColor, radius = size.width * 0.25f, center = Offset(size.width * 0.5f, size.height * 0.3f))
}

