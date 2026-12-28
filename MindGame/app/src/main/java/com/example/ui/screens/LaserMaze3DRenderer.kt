package com.example.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.model.LaserBoardState
import com.example.data.model.LaserPiece
import com.example.data.model.OpticalPieceType
import com.example.ui.theme.LaserMazePalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 統一等距斜角真 3D 透視投影座標轉換器 (Isometric 3D Camera & Exact Analytical Inverse Unprojector)
 * - tiltFraction = 0f -> 0° 精準平面俯視
 * - tiltFraction = 1f -> 經典等距斜角真 3D 立體方塊視角 (Yaw = -28°, Pitch = 34°)，每顆方塊呈現頂面＋左亮面＋右暗面
 * - 支援純數學解析逆矩陣 unprojectToCell()，斜角點擊任何一格 100% 精準零偏位
 */
class LaserMaze3DProjector(
    val canvasWidth: Float,
    val canvasHeight: Float,
    val gridSize: Int,
    tiltFraction: Float
) {
    val clampedTilt: Float = tiltFraction.coerceIn(0f, 1f)
    val pitchDegrees: Float = clampedTilt * 34f
    val yawDegrees: Float = clampedTilt * -28f

    private val pitchRad: Float = (pitchDegrees * PI / 180.0).toFloat()
    private val yawRad: Float = (yawDegrees * PI / 180.0).toFloat()
    private val cosP: Float = cos(pitchRad)
    private val sinP: Float = sin(pitchRad)
    private val cosY: Float = cos(yawRad)
    private val sinY: Float = sin(yawRad)

    private val halfGrid: Float = gridSize / 2f
    private val camDist: Float = gridSize * 3.55f
    private val centerX: Float
    private val centerY: Float
    private val focalLen: Float

    init {
        val pad = 0.16f
        val xs = floatArrayOf(-pad, gridSize + pad)
        val ys = floatArrayOf(-pad, gridSize + pad)
        val zs = floatArrayOf(-0.36f, 0.72f)

        var minNx = Float.POSITIVE_INFINITY
        var maxNx = Float.NEGATIVE_INFINITY
        var minNy = Float.POSITIVE_INFINITY
        var maxNy = Float.NEGATIVE_INFINITY

        for (wx in xs) {
            for (wy in ys) {
                for (wz in zs) {
                    val cx = wx - halfGrid
                    val cy = wy - halfGrid
                    val x1 = cx * cosY - cy * sinY
                    val y1 = cx * sinY + cy * cosY
                    val ry = y1 * cosP - wz * sinP
                    val rz = y1 * sinP + wz * cosP
                    val denom = (camDist - rz).coerceAtLeast(0.5f)
                    val nx = x1 / denom
                    val ny = ry / denom
                    if (nx < minNx) minNx = nx
                    if (nx > maxNx) maxNx = nx
                    if (ny < minNy) minNy = ny
                    if (ny > maxNy) maxNy = ny
                }
            }
        }

        val usableW = canvasWidth * 0.90f
        val usableH = canvasHeight * 0.88f

        val focalByW = usableW / (maxNx - minNx).coerceAtLeast(0.001f)
        val focalByH = usableH / (maxNy - minNy).coerceAtLeast(0.001f)
        focalLen = min(focalByW, focalByH)

        centerX = canvasWidth / 2f - ((minNx + maxNx) / 2f) * focalLen
        centerY = canvasHeight / 2f - ((minNy + maxNy) / 2f) * focalLen
    }

    /**
     * 將世界座標 (wx, wy, wz) 經 Yaw + Pitch 3D 旋轉後透視投影至 2D 螢幕像素座標
     */
    fun project(wx: Float, wy: Float, wz: Float = 0f): Offset {
        val cx = wx - halfGrid
        val cy = wy - halfGrid
        val x1 = cx * cosY - cy * sinY
        val y1 = cx * sinY + cy * cosY
        val ry = y1 * cosP - wz * sinP
        val rz = y1 * sinP + wz * cosP
        val scale = focalLen / (camDist - rz).coerceAtLeast(0.5f)
        return Offset(
            x = centerX + x1 * scale,
            y = centerY + ry * scale
        )
    }

    /**
     * 取得指定世界位置 (wx, wy, wz) 的局部透視縮放比例 (1 世界單位對應像素數)
     */
    fun scaleAt(wx: Float, wy: Float, wz: Float = 0f): Float {
        val cx = wx - halfGrid
        val cy = wy - halfGrid
        val y1 = cx * sinY + cy * cosY
        val rz = y1 * sinP + wz * cosP
        return focalLen / (camDist - rz).coerceAtLeast(0.5f)
    }

    /**
     * 取得該格中心點在攝影機空間中的深度值（值越小越遠，供 Painter's Algorithm 由遠至近排序）
     */
    fun depthOfCell(row: Int, col: Int): Float {
        val cx = col + 0.5f - halfGrid
        val cy = row + 0.5f - halfGrid
        return cx * sinY + cy * cosY
    }

    /**
     * 精準解析逆投影：將螢幕點擊座標 (tapX, tapY) 反推至水平高度 z = targetZ 之棋盤格 (row, col)
     */
    fun unprojectToCell(tapX: Float, tapY: Float, targetZ: Float = 0.22f): Pair<Int, Int>? {
        if (focalLen <= 0f) return null
        val dx = (tapX - centerX) / focalLen
        val dy = (tapY - centerY) / focalLen
        val denom = cosP + dy * sinP
        if (abs(denom) < 1e-5f) return null

        val y1 = (dy * (camDist - targetZ * cosP) + targetZ * sinP) / denom
        val rz = y1 * sinP + targetZ * cosP
        val x1 = dx * (camDist - rz)

        val cx = x1 * cosY + y1 * sinY
        val cy = -x1 * sinY + y1 * cosY

        val col = floor(cx + halfGrid).toInt()
        val row = floor(cy + halfGrid).toInt()
        return if (row in 0 until gridSize && col in 0 until gridSize) {
            Pair(row, col)
        } else {
            null
        }
    }
}

/**
 * 繪製對標參考截圖之等距真 3D 獨立方塊世界與光學場景
 * - 1. 柔和聚光氛圍底影
 * - 2. Painter's Algorithm 由遠至近繪製每一格獨立 3D 倒角方塊石磚
 * - 3. 地板雷射光暈漫反射 (Z = 0.01f)
 * - 4. Painter's Algorithm 由遠至近繪製所有高辨識度 3D 光學元件（琥珀轉盤亮白立鏡、加高實心牆磚、邊界 3D 多切面寶石球終點）
 * - 5. 懸浮光軸雷射光束 (Z = 0.32f) 與自然接觸微光點（零紅叉干擾）
 */
fun DrawScope.drawLaserMaze3DScene(
    projector: LaserMaze3DProjector,
    boardState: LaserBoardState,
    pieceAngleProvider: (row: Int, col: Int, piece: LaserPiece) -> Float,
    palette: LaserMazePalette,
    pulsePhase: Float = 0f
) {
    val g = boardState.gridSize.toFloat()

    // 預先依攝影機深度由遠至近排序所有棋盤格 (確保等距斜角 3D 遮擋 100% 精確)
    val sortedCells = buildList(boardState.gridSize * boardState.gridSize) {
        for (r in 0 until boardState.gridSize) {
            for (c in 0 until boardState.gridSize) {
                add(Pair(r, c))
            }
        }
    }.sortedBy { (r, c) -> projector.depthOfCell(r, c) }

    // 計算每個格子是否為光束經過格，供地板柔和微反光用
    val receiverSet = boardState.receivers.toSet()

    // =========================================================================
    // Layer 1: 底部柔和聚光環境陰影 (讓 3D 立體石磚群在畫面中自然浮出)
    // =========================================================================
    val boardCenter = projector.project(g / 2f, g / 2f, -0.25f)
    val haloRadius = max(size.width, size.height) * 0.48f
    drawCircle(
        brush = Brush.radialGradient(
            colors = if (palette.isLightStyle) {
                listOf(palette.accentColor.copy(alpha = 0.12f), Color.Transparent)
            } else {
                listOf(Color(0xFF283520).copy(alpha = 0.32f), Color.Transparent)
            },
            center = boardCenter,
            radius = haloRadius
        ),
        radius = haloRadius,
        center = boardCenter
    )

    // =========================================================================
    // Layer 2: 獨立 3D 倒角石磚方塊棋盤 (Individual 3D Beveled Stone Cube Tiles)
    // =========================================================================
    val tileInset = 0.035f
    val tileDepth = -0.34f

    val tileTopLight = if (palette.isLightStyle) Color(0xFFF1F5F9) else Color(0xFF3E4B52)
    val tileTopDark = if (palette.isLightStyle) Color(0xFFE2E8F0) else Color(0xFF323E45)
    val tileLeftWall = if (palette.isLightStyle) Color(0xFFCBD5E1) else Color(0xFF2A343B)
    val tileRightWall = if (palette.isLightStyle) Color(0xFF94A3B8) else Color(0xFF1A2228)
    val tileBevelHighlight = if (palette.isLightStyle) Color.White.copy(alpha = 0.85f) else Color(0xFF64757E).copy(alpha = 0.55f)
    val tileOutline = if (palette.isLightStyle) Color(0xFF94A3B8).copy(alpha = 0.55f) else Color(0xFF0E1418).copy(alpha = 0.85f)

    for ((r, c) in sortedCells) {
        val x0 = c + tileInset
        val x1 = c + 1f - tileInset
        val y0 = r + tileInset
        val y1 = r + 1f - tileInset

        val tTL = projector.project(x0, y0, 0f)
        val tTR = projector.project(x1, y0, 0f)
        val tBR = projector.project(x1, y1, 0f)
        val tBL = projector.project(x0, y1, 0f)

        val bTL = projector.project(x0, y0, tileDepth)
        val bTR = projector.project(x1, y0, tileDepth)
        val bBR = projector.project(x1, y1, tileDepth)
        val bBL = projector.project(x0, y1, tileDepth)

        // 繪製朝向鏡頭的 3D 磚塊側壁（2D 叉積自動背面剔除，左受光面較亮、右背光面較深）
        if (projector.clampedTilt > 0.02f) {
            val topLoop = listOf(tTL, tTR, tBR, tBL)
            val botLoop = listOf(bTL, bTR, bBR, bBL)
            for (i in 0 until 4) {
                val j = (i + 1) % 4
                val b1 = botLoop[i]; val b2 = botLoop[j]
                val t1 = topLoop[i]; val t2 = topLoop[j]
                val cross = (b2.x - b1.x) * (t1.y - b1.y) - (b2.y - b1.y) * (t1.x - b1.x)
                if (cross < 0f) {
                    val wallPath = Path().apply {
                        moveTo(b1.x, b1.y); lineTo(b2.x, b2.y); lineTo(t2.x, t2.y); lineTo(t1.x, t1.y); close()
                    }
                    // 左側邊面向主光源較亮，右側邊背光較深
                    val isLeftFacing = (b2.y > b1.y)
                    val wallColor = if (isLeftFacing) tileLeftWall else tileRightWall
                    drawPath(wallPath, color = wallColor)
                    drawPath(wallPath, color = tileOutline, style = Stroke(width = 1f))
                }
            }
        }

        // 磚塊頂面 (帶些微棋盤明暗交錯層次，讓每格位置清晰易數)
        val isAlt = (r + c) % 2 == 0
        val isReceiverTile = Pair(r, c) in receiverSet
        val topPath = Path().apply {
            moveTo(tTL.x, tTL.y); lineTo(tTR.x, tTR.y); lineTo(tBR.x, tBR.y); lineTo(tBL.x, tBL.y); close()
        }
        drawPath(
            path = topPath,
            color = if (isAlt) tileTopLight else tileTopDark
        )
        // 頂面左上微倒角受光高光線
        drawLine(color = tileBevelHighlight, start = tTL, end = tTR, strokeWidth = 1.4f)
        drawLine(color = tileBevelHighlight.copy(alpha = 0.7f), start = tTL, end = tBL, strokeWidth = 1.2f)
        drawPath(topPath, color = tileOutline, style = Stroke(width = 1f))

        // 邊界終點格專屬柔和目標呼吸光框（未點亮前即提供 0.1 秒目光導引）
        if (isReceiverTile) {
            val idx = boardState.receivers.indexOf(Pair(r, c))
            val isLit = idx in boardState.litReceiverIndices
            val targetColor = Color(boardState.grid[r][c]?.requiredColorHex ?: 0xFF00E5FFL)
            val pulseAlpha = if (isLit) 0.55f else (0.22f + 0.24f * pulsePhase)
            drawPath(topPath, color = targetColor.copy(alpha = pulseAlpha * 0.45f))
            drawPath(topPath, color = targetColor.copy(alpha = pulseAlpha), style = Stroke(width = if (isLit) 2.6f else 2.0f))
        }
    }

    // =========================================================================
    // Layer 3: 地板光束柔和漫反射光影 (Floor Beam Reflection at Z = 0.01f)
    // =========================================================================
    val beamZ = 0.32f
    for (seg in boardState.segments) {
        val sx = (seg.startCol + 0.5f).coerceIn(0f, g)
        val sy = (seg.startRow + 0.5f).coerceIn(0f, g)
        val ex = (seg.endCol + 0.5f).coerceIn(0f, g)
        val ey = (seg.endRow + 0.5f).coerceIn(0f, g)

        val fStart = projector.project(sx, sy, 0.01f)
        val fEnd = projector.project(ex, ey, 0.01f)
        val beamColor = Color(seg.colorHex)
        val floorW = (projector.scaleAt((sx + ex) / 2f, (sy + ey) / 2f, 0f) * 0.26f).coerceIn(7f, 20f)

        drawLine(
            color = beamColor.copy(alpha = if (palette.isLightStyle) 0.14f else 0.24f),
            start = fStart,
            end = fEnd,
            strokeWidth = floorW,
            cap = StrokeCap.Round
        )
    }

    // =========================================================================
    // Layer 4: Painter's Algorithm 由遠至近繪製所有高辨識度真 3D 光學元件
    // =========================================================================
    for ((r, c) in sortedCells) {
        val piece = boardState.grid[r][c] ?: continue
        val angleDeg = pieceAngleProvider(r, c, piece)
        val receiverIdx = boardState.receivers.indexOf(Pair(r, c))
        val isLit = receiverIdx != -1 && receiverIdx in boardState.litReceiverIndices

        drawOpticalPiece3D(
            projector = projector,
            row = r,
            col = c,
            piece = piece,
            angleDegrees = angleDeg,
            isLit = isLit,
            pulsePhase = pulsePhase
        )
    }

    // =========================================================================
    // Layer 5: 懸浮光軸雷射光束 (Z = 0.32f) 與乾淨自然接觸微光點（無雜亂紅叉）
    // =========================================================================
    for (seg in boardState.segments) {
        val sx = seg.startCol + 0.5f
        val sy = seg.startRow + 0.5f
        // 若光束射出棋盤邊界，延伸少許距離營造如參考圖般自然射向深空的通透感
        val isExitingBoard = seg.endRow !in 0 until boardState.gridSize || seg.endCol !in 0 until boardState.gridSize
        val ex = if (isExitingBoard) seg.startCol + 0.5f + seg.direction.dx * 1.15f else seg.endCol + 0.5f
        val ey = if (isExitingBoard) seg.startRow + 0.5f + seg.direction.dy * 1.15f else seg.endRow + 0.5f

        val pStart = projector.project(sx, sy, beamZ)
        val pEnd = projector.project(ex, ey, beamZ)
        val beamColor = Color(seg.colorHex)
        val baseW = (projector.scaleAt((sx + ex) / 2f, (sy + ey) / 2f, beamZ) * 0.13f).coerceIn(4.5f, 11f)

        // 外層霓虹廣域光暈
        drawLine(
            brush = if (isExitingBoard) {
                Brush.linearGradient(listOf(beamColor.copy(alpha = 0.42f), beamColor.copy(alpha = 0f)), pStart, pEnd)
            } else {
                Brush.linearGradient(listOf(beamColor.copy(alpha = 0.42f), beamColor.copy(alpha = 0.42f)), pStart, pEnd)
            },
            start = pStart,
            end = pEnd,
            strokeWidth = baseW * 2.1f,
            cap = StrokeCap.Round
        )
        // 中層高飽和霓虹光束
        drawLine(
            brush = if (isExitingBoard) {
                Brush.linearGradient(listOf(beamColor.copy(alpha = 0.92f), beamColor.copy(alpha = 0f)), pStart, pEnd)
            } else {
                Brush.linearGradient(listOf(beamColor.copy(alpha = 0.92f), beamColor.copy(alpha = 0.92f)), pStart, pEnd)
            },
            start = pStart,
            end = pEnd,
            strokeWidth = baseW,
            cap = StrokeCap.Round
        )
        // 內層純白高能光芯
        drawLine(
            brush = if (isExitingBoard) {
                Brush.linearGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), pStart, pEnd)
            } else {
                Brush.linearGradient(listOf(Color.White, Color.White), pStart, pEnd)
            },
            start = pStart,
            end = pEnd,
            strokeWidth = (baseW * 0.38f).coerceAtLeast(2.2f),
            cap = StrokeCap.Round
        )

        // 折射轉折焦點星芒 (盤內端點)
        if (!isExitingBoard) {
            drawCircle(color = beamColor.copy(alpha = 0.80f), radius = baseW * 0.72f, center = pEnd)
            drawCircle(color = Color.White, radius = baseW * 0.34f, center = pEnd)
        }
    }

    // 接觸微光點：僅呈現乾淨同色光點，絕不畫干擾視覺的紅叉叉
    for (imp in boardState.impactPoints) {
        val pt = projector.project(imp.col + 0.5f, imp.row + 0.5f, beamZ)
        val dotR = (projector.scaleAt(imp.col + 0.5f, imp.row + 0.5f, beamZ) * 0.11f).coerceIn(4f, 9f)
        val dotColor = Color(imp.colorHex)
        drawCircle(color = dotColor.copy(alpha = 0.45f), radius = dotR * 1.4f, center = pt)
        drawCircle(color = Color.White, radius = dotR * 0.5f, center = pt)
    }
}

/**
 * 繪製單一高辨識度真 3D 光學元件（對標參考截圖 screenshot02.jpg / screenshot04.jpg）
 */
private fun DrawScope.drawOpticalPiece3D(
    projector: LaserMaze3DProjector,
    row: Int,
    col: Int,
    piece: LaserPiece,
    angleDegrees: Float,
    isLit: Boolean,
    pulsePhase: Float
) {
    val cx = col + 0.5f
    val cy = row + 0.5f
    val rad = (angleDegrees * PI / 180.0).toFloat()
    val cosA = cos(rad)
    val sinA = sin(rad)

    fun pLocal(lx: Float, ly: Float, z: Float): Offset {
        val wx = cx + lx * cosA - ly * sinA
        val wy = cy + lx * sinA + ly * cosA
        return projector.project(wx, wy, z)
    }

    // 繪製 3D 擠出立體柱體 (自動依面向決定左右亮暗側壁與頂面)
    fun drawExtrudedPoly(
        pts: List<Pair<Float, Float>>,
        zBot: Float,
        zTop: Float,
        topColor: Color,
        wallColorLight: Color,
        wallColorDark: Color,
        strokeColor: Color? = null,
        localRotated: Boolean = true
    ) {
        val botPts = pts.map { (x, y) -> if (localRotated) pLocal(x, y, zBot) else projector.project(cx + x, cy + y, zBot) }
        val topPts = pts.map { (x, y) -> if (localRotated) pLocal(x, y, zTop) else projector.project(cx + x, cy + y, zTop) }

        if (projector.clampedTilt > 0.02f) {
            for (i in pts.indices) {
                val j = (i + 1) % pts.size
                val b1 = botPts[i]; val b2 = botPts[j]
                val t1 = topPts[i]; val t2 = topPts[j]
                val cross = (b2.x - b1.x) * (t1.y - b1.y) - (b2.y - b1.y) * (t1.x - b1.x)
                if (cross < 0f) {
                    val wallPath = Path().apply {
                        moveTo(b1.x, b1.y); lineTo(b2.x, b2.y); lineTo(t2.x, t2.y); lineTo(t1.x, t1.y); close()
                    }
                    val shade = if (b2.y > b1.y) wallColorLight else wallColorDark
                    drawPath(wallPath, color = shade)
                    if (strokeColor != null) {
                        drawPath(wallPath, color = strokeColor.copy(alpha = 0.45f), style = Stroke(width = 1f))
                    }
                }
            }
        }

        val topPath = Path().apply {
            topPts.forEachIndexed { idx, pt -> if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y) }
            close()
        }
        drawPath(topPath, color = topColor)
        if (strokeColor != null) {
            drawPath(topPath, color = strokeColor, style = Stroke(width = 1.2f))
        }
    }

    // 參考圖風格：溫潤高質感「琥珀橘圓形轉盤底座」(可旋轉鏡片統一使用)
    fun drawAmberSwivelBase3D() {
        val segs = 16
        val outerR = 0.36f
        val ringPts = List(segs) { i ->
            val a = (i * 2.0 * PI / segs).toFloat()
            Pair(cos(a) * outerR, sin(a) * outerR)
        }
        drawExtrudedPoly(
            pts = ringPts,
            zBot = 0f,
            zTop = 0.11f,
            topColor = Color(0xFFFFA726),
            wallColorLight = Color(0xFFFB8C00),
            wallColorDark = Color(0xFFBF360C),
            strokeColor = Color(0xFFFFE0B2).copy(alpha = 0.7f),
            localRotated = false
        )
        // 內層旋轉軸心圓環
        val cPt = projector.project(cx, cy, 0.115f)
        val rPx = projector.scaleAt(cx, cy, 0.115f) * 0.20f
        drawCircle(color = Color(0xFFE65100), radius = rPx, center = cPt)
        drawCircle(color = Color(0xFFFFCC80), radius = rPx, center = cPt, style = Stroke(width = 1.5f))
    }

    // 參考圖風格：斜角「琥珀橘方形固定台座」(發射器與終點寶石專用，醒目高貴)
    fun drawAmberPedestal3D(topTint: Color = Color(0xFFFFA726), wallLight: Color = Color(0xFFFB8C00), wallDark: Color = Color(0xFFBF360C)) {
        val r = 0.37f
        val oct = listOf(
            Pair(-r * 0.65f, -r), Pair(r * 0.65f, -r),
            Pair(r, -r * 0.65f), Pair(r, r * 0.65f),
            Pair(r * 0.65f, r), Pair(-r * 0.65f, r),
            Pair(-r, r * 0.65f), Pair(-r, -r * 0.65f)
        )
        drawExtrudedPoly(
            pts = oct,
            zBot = 0f,
            zTop = 0.12f,
            topColor = topTint,
            wallColorLight = wallLight,
            wallColorDark = wallDark,
            strokeColor = Color.White.copy(alpha = 0.65f),
            localRotated = false
        )
    }

    when (piece.type) {
        OpticalPieceType.EMITTER -> {
            drawAmberPedestal3D()
            // 工業級琥珀橘雷射砲本體
            val body = listOf(Pair(-0.20f, -0.18f), Pair(0.20f, -0.18f), Pair(0.22f, 0.22f), Pair(-0.22f, 0.22f))
            drawExtrudedPoly(
                pts = body,
                zBot = 0.12f,
                zTop = 0.44f,
                topColor = Color(0xFFFFB74D),
                wallColorLight = Color(0xFFF57C00),
                wallColorDark = Color(0xFFBF360C),
                strokeColor = Color(0xFFFFE0B2),
                localRotated = true
            )
            // 深槍灰聚焦砲管 (朝局部 -Y 發射方向)
            val barrel = listOf(Pair(-0.11f, -0.42f), Pair(0.11f, -0.42f), Pair(0.13f, -0.10f), Pair(-0.13f, -0.10f))
            drawExtrudedPoly(
                pts = barrel,
                zBot = 0.20f,
                zTop = 0.40f,
                topColor = Color(0xFF475569),
                wallColorLight = Color(0xFF334155),
                wallColorDark = Color(0xFF0F172A),
                strokeColor = Color(0xFF38BDF8),
                localRotated = true
            )
            // 發射口亮藍透鏡核心
            val muzzle = pLocal(0f, -0.40f, 0.31f)
            val mR = (projector.scaleAt(cx, cy, 0.31f) * 0.11f).coerceIn(4f, 9f)
            drawCircle(color = Color(0xFF00E5FF).copy(alpha = 0.55f), radius = mR * 1.6f, center = muzzle)
            drawCircle(color = Color(0xFF00E5FF), radius = mR, center = muzzle)
            drawCircle(color = Color.White, radius = mR * 0.55f, center = muzzle)
        }

        OpticalPieceType.RECEIVER -> {
            // 色彩 100% 對應目標雷射光色（廢除青光配黃終點的錯亂！）
            val gemColor = Color(piece.requiredColorHex ?: 0xFF00E5FFL)

            // 1. 專屬發光斜角能量台座（點亮時整座發白光，如 screenshot04.jpg！）
            if (isLit) {
                drawAmberPedestal3D(
                    topTint = Color.White,
                    wallLight = gemColor.copy(alpha = 0.90f),
                    wallDark = gemColor.copy(alpha = 0.65f)
                )
            } else {
                drawAmberPedestal3D()
            }

            // 2. 3D 多切面立體發光寶石球 (Faceted 3D Crystal Gem Sphere — 全場唯一大圓寶石造型，0.1 秒一眼鎖定！)
            val orbCenter = projector.project(cx, cy, 0.38f)
            val orbR = (projector.scaleAt(cx, cy, 0.38f) * 0.31f).coerceIn(11f, 34f)

            // 未點亮時柔和呼吸目標光環；點亮時綻放濃郁霓虹 Bloom 球體光暈
            if (isLit) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.85f), gemColor.copy(alpha = 0.55f), gemColor.copy(alpha = 0f)),
                        center = orbCenter,
                        radius = orbR * 2.55f
                    ),
                    radius = orbR * 2.55f,
                    center = orbCenter
                )
            } else {
                val ringR = orbR * (1.28f + 0.24f * pulsePhase)
                drawCircle(
                    color = gemColor.copy(alpha = 0.55f * (1f - pulsePhase * 0.5f)),
                    radius = ringR,
                    center = orbCenter,
                    style = Stroke(width = 2.4f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(gemColor.copy(alpha = 0.26f), Color.Transparent),
                        center = orbCenter,
                        radius = orbR * 1.65f
                    ),
                    radius = orbR * 1.65f,
                    center = orbCenter
                )
            }

            // 寶石球體基礎 3D 漸層球面
            val darkShade = Color(
                red = gemColor.red * 0.38f,
                green = gemColor.green * 0.38f,
                blue = gemColor.blue * 0.38f,
                alpha = 1f
            )
            val brightHighlight = Color(
                red = min(1f, gemColor.red * 0.65f + 0.35f),
                green = min(1f, gemColor.green * 0.65f + 0.35f),
                blue = min(1f, gemColor.blue * 0.65f + 0.35f),
                alpha = 1f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (isLit) {
                        listOf(Color.White, brightHighlight, gemColor)
                    } else {
                        listOf(brightHighlight, gemColor, darkShade)
                    },
                    center = Offset(orbCenter.x - orbR * 0.28f, orbCenter.y - orbR * 0.30f),
                    radius = orbR * 1.35f
                ),
                radius = orbR,
                center = orbCenter
            )

            // 鑽石多切面幾何刻紋 (Faceted Crystal Mesh，完美重現截圖的立體水晶切面質感)
            val facetRing = 6
            val outerRingPts = List(facetRing) { i ->
                val a = (i * 2.0 * PI / facetRing - PI / 6.0).toFloat()
                Offset(orbCenter.x + cos(a) * orbR * 0.94f, orbCenter.y + sin(a) * orbR * 0.94f)
            }
            val innerCrownPts = List(facetRing) { i ->
                val a = (i * 2.0 * PI / facetRing - PI / 6.0).toFloat()
                Offset(orbCenter.x + cos(a) * orbR * 0.46f - orbR * 0.08f, orbCenter.y + sin(a) * orbR * 0.46f - orbR * 0.10f)
            }
            // 繪製明暗交錯切面
            for (i in 0 until facetRing) {
                val j = (i + 1) % facetRing
                val facet = Path().apply {
                    moveTo(innerCrownPts[i].x, innerCrownPts[i].y)
                    lineTo(innerCrownPts[j].x, innerCrownPts[j].y)
                    lineTo(outerRingPts[j].x, outerRingPts[j].y)
                    lineTo(outerRingPts[i].x, outerRingPts[i].y)
                    close()
                }
                val facetAlpha = when (i) {
                    0, 5 -> if (isLit) 0.36f else 0.28f
                    1, 4 -> 0.10f
                    else -> 0.0f
                }
                if (facetAlpha > 0f) {
                    drawPath(facet, color = Color.White.copy(alpha = facetAlpha))
                } else {
                    drawPath(facet, color = Color.Black.copy(alpha = if (isLit) 0.06f else 0.22f))
                }
                drawPath(facet, color = Color.White.copy(alpha = if (isLit) 0.55f else 0.32f), style = Stroke(width = 1.0f))
            }
            // 頂部鑽石冠面高光
            val crownPath = Path().apply {
                innerCrownPts.forEachIndexed { idx, pt -> if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y) }
                close()
            }
            drawPath(crownPath, color = Color.White.copy(alpha = if (isLit) 0.72f else 0.42f))
            drawCircle(color = Color.White.copy(alpha = 0.85f), radius = orbR, center = orbCenter, style = Stroke(width = 1.6f))

            // 頂部反光星點
            drawCircle(
                color = Color.White,
                radius = orbR * (if (isLit) 0.24f else 0.16f),
                center = Offset(orbCenter.x - orbR * 0.26f, orbCenter.y - orbR * 0.28f)
            )
            if (isLit) {
                val flare = orbR * 1.45f
                drawLine(color = Color.White, start = Offset(orbCenter.x - flare, orbCenter.y), end = Offset(orbCenter.x + flare, orbCenter.y), strokeWidth = 2.6f, cap = StrokeCap.Round)
                drawLine(color = Color.White, start = Offset(orbCenter.x, orbCenter.y - flare), end = Offset(orbCenter.x, orbCenter.y + flare), strokeWidth = 2.6f, cap = StrokeCap.Round)
            }
        }

        OpticalPieceType.MIRROR_SINGLE -> {
            drawAmberSwivelBase3D()
            // 單面鏡 (rot=0 時 / 方向，反射正面朝右下 (+X, +Y)，深灰裝甲背面朝左上 (-X, -Y))
            // 1. 深色金屬阻光斜背塊（朝左上，明確表達不可反光）
            val armorBack = listOf(
                Pair(-0.30f, 0.30f),
                Pair(0.30f, -0.30f),
                Pair(-0.22f, -0.22f)
            )
            drawExtrudedPoly(
                pts = armorBack,
                zBot = 0.11f,
                zTop = 0.52f,
                topColor = Color(0xFF334155),
                wallColorLight = Color(0xFF1E293B),
                wallColorDark = Color(0xFF0F172A),
                strokeColor = Color(0xFF475569),
                localRotated = true
            )
            // 2. 參考圖風格：外鑲琥珀橘立體金屬框的「極亮純白反光鏡牌」（正面朝右下）
            val frameOuter = listOf(
                Pair(-0.33f, 0.33f),
                Pair(0.33f, -0.33f),
                Pair(0.41f, -0.25f),
                Pair(-0.25f, 0.41f)
            )
            drawExtrudedPoly(
                pts = frameOuter,
                zBot = 0.11f,
                zTop = 0.58f,
                topColor = Color(0xFFFFB74D),
                wallColorLight = Color(0xFFF57C00),
                wallColorDark = Color(0xFFE65100),
                strokeColor = Color(0xFFFFE0B2),
                localRotated = true
            )
            // 正面高反光純白鏡面內板（立體正面反射面）
            val m1 = pLocal(-0.24f, 0.37f, 0.17f)
            val m2 = pLocal(0.37f, -0.24f, 0.17f)
            val m3 = pLocal(0.37f, -0.24f, 0.53f)
            val m4 = pLocal(-0.24f, 0.37f, 0.53f)
            val mirrorFace = Path().apply {
                moveTo(m1.x, m1.y); lineTo(m2.x, m2.y); lineTo(m3.x, m3.y); lineTo(m4.x, m4.y); close()
            }
            drawPath(mirrorFace, color = Color(0xFFF8FAFC))
            drawPath(mirrorFace, color = Color(0xFF38BDF8), style = Stroke(width = 1.6f))
            // 頂緣純白反光條，確保 2D/3D 視角下正面一眼可辨
            drawLine(
                color = Color.White,
                start = pLocal(-0.25f, 0.37f, 0.585f),
                end = pLocal(0.37f, -0.25f, 0.585f),
                strokeWidth = 3.2f,
                cap = StrokeCap.Round
            )
        }

        OpticalPieceType.MIRROR_DOUBLE -> {
            drawAmberSwivelBase3D()
            // 雙面鏡：兩側皆為高反光純白銀藍立鏡
            val blade = listOf(
                Pair(-0.35f, 0.29f),
                Pair(0.29f, -0.35f),
                Pair(0.35f, -0.29f),
                Pair(-0.29f, 0.35f)
            )
            drawExtrudedPoly(
                pts = blade,
                zBot = 0.11f,
                zTop = 0.58f,
                topColor = Color.White,
                wallColorLight = Color(0xFFE0F2FE),
                wallColorDark = Color(0xFF7DD3FC),
                strokeColor = Color(0xFF00E5FF),
                localRotated = true
            )
            // 兩端圓形固定金柱帽
            drawCircle(color = Color(0xFFFF9100), radius = 4.2f, center = pLocal(-0.32f, 0.32f, 0.59f))
            drawCircle(color = Color(0xFFFF9100), radius = 4.2f, center = pLocal(0.32f, -0.32f, 0.59f))
        }

        OpticalPieceType.BEAM_SPLITTER -> {
            drawAmberSwivelBase3D()
            // 纖薄晶透 3D 半透明分光稜鏡片（絕不做笨重大方塊）
            val r = 0.27f
            val cube = listOf(Pair(-r, -r), Pair(r, -r), Pair(r, r), Pair(-r, r))
            drawExtrudedPoly(
                pts = cube,
                zBot = 0.11f,
                zTop = 0.54f,
                topColor = Color(0xFF38BDF8).copy(alpha = 0.26f),
                wallColorLight = Color(0xFF7DD3FC).copy(alpha = 0.36f),
                wallColorDark = Color(0xFF0284C7).copy(alpha = 0.30f),
                strokeColor = Color(0xFF7DD3FC),
                localRotated = true
            )
            // 內部 45° 半透銀鏡斜片
            val p1Bot = pLocal(-r * 0.9f, r * 0.9f, 0.14f)
            val p2Bot = pLocal(r * 0.9f, -r * 0.9f, 0.14f)
            val p2Top = pLocal(r * 0.9f, -r * 0.9f, 0.52f)
            val p1Top = pLocal(-r * 0.9f, r * 0.9f, 0.52f)
            val diag = Path().apply {
                moveTo(p1Bot.x, p1Bot.y); lineTo(p2Bot.x, p2Bot.y); lineTo(p2Top.x, p2Top.y); lineTo(p1Top.x, p1Top.y); close()
            }
            drawPath(diag, color = Color.White.copy(alpha = 0.65f))
            drawLine(color = Color.White, start = p1Top, end = p2Top, strokeWidth = 2.6f)
        }

        OpticalPieceType.PRISM_SYNTHESIZER -> {
            drawAmberSwivelBase3D()
            val r = 0.28f
            val cube = listOf(Pair(-r, -r), Pair(r, -r), Pair(r, r), Pair(-r, r))
            drawExtrudedPoly(
                pts = cube,
                zBot = 0.11f,
                zTop = 0.55f,
                topColor = Color(0xFFE879F9).copy(alpha = 0.30f),
                wallColorLight = Color(0xFFFDE047).copy(alpha = 0.36f),
                wallColorDark = Color(0xFFA855F7).copy(alpha = 0.36f),
                strokeColor = Color(0xFFFDE047),
                localRotated = true
            )
            drawLine(color = Color(0xFFFF1744), start = pLocal(-0.22f, 0.22f, 0.56f), end = pLocal(0.22f, -0.22f, 0.56f), strokeWidth = 3f)
            drawLine(color = Color(0xFF00E676), start = pLocal(-0.18f, 0.26f, 0.56f), end = pLocal(0.26f, -0.18f, 0.56f), strokeWidth = 2f)
            drawLine(color = Color(0xFF2979FF), start = pLocal(-0.26f, 0.18f, 0.56f), end = pLocal(0.18f, -0.26f, 0.56f), strokeWidth = 2f)
        }

        OpticalPieceType.FILTER_RED, OpticalPieceType.FILTER_GREEN, OpticalPieceType.FILTER_BLUE -> {
            // 纖細透明濾光拱門鏡片框（絕不做成跟終點寶石混淆的實心柱）
            val fColor = when (piece.type) {
                OpticalPieceType.FILTER_RED -> Color(0xFFFF1744)
                OpticalPieceType.FILTER_GREEN -> Color(0xFF00E676)
                else -> Color(0xFF2979FF)
            }
            val pillarL = listOf(Pair(-0.36f, -0.10f), Pair(-0.24f, -0.10f), Pair(-0.24f, 0.10f), Pair(-0.36f, 0.10f))
            val pillarR = listOf(Pair(0.24f, -0.10f), Pair(0.36f, -0.10f), Pair(0.36f, 0.10f), Pair(0.24f, 0.10f))
            drawExtrudedPoly(pillarL, 0f, 0.52f, Color(0xFF94A3B8), Color(0xFF64748B), Color(0xFF334155), null, false)
            drawExtrudedPoly(pillarR, 0f, 0.52f, Color(0xFF94A3B8), Color(0xFF64748B), Color(0xFF334155), null, false)
            // 中央彩色透光薄片
            val g1 = projector.project(cx - 0.24f, cy, 0.08f)
            val g2 = projector.project(cx + 0.24f, cy, 0.08f)
            val g3 = projector.project(cx + 0.24f, cy, 0.48f)
            val g4 = projector.project(cx - 0.24f, cy, 0.48f)
            val glassPane = Path().apply {
                moveTo(g1.x, g1.y); lineTo(g2.x, g2.y); lineTo(g3.x, g3.y); lineTo(g4.x, g4.y); close()
            }
            drawPath(glassPane, color = fColor.copy(alpha = 0.52f))
            drawPath(glassPane, color = fColor, style = Stroke(width = 2.4f))
        }

        OpticalPieceType.PORTAL -> {
            // 貼地時空蟲洞漩渦環（低平貼地，絕不與高聳的邊界寶石球終點混淆）
            val ringCenter = projector.project(cx, cy, 0.05f)
            val s = projector.scaleAt(cx, cy, 0.05f)
            drawCircle(color = Color(0xFF3B0764).copy(alpha = 0.85f), radius = s * 0.34f, center = ringCenter)
            drawCircle(color = Color(0xFFC084FC), radius = s * 0.34f, center = ringCenter, style = Stroke(width = 3.0f))
            drawCircle(color = Color(0xFF00E5FF).copy(alpha = 0.65f), radius = s * 0.21f, center = ringCenter, style = Stroke(width = 2.0f))
            drawCircle(color = Color.White, radius = s * 0.08f, center = ringCenter)
        }

        OpticalPieceType.TUNNEL -> {
            val hBar = listOf(Pair(-0.38f, -0.13f), Pair(0.38f, -0.13f), Pair(0.38f, 0.13f), Pair(-0.38f, 0.13f))
            val vBar = listOf(Pair(-0.13f, -0.38f), Pair(0.13f, -0.38f), Pair(0.13f, 0.38f), Pair(-0.13f, 0.38f))
            drawExtrudedPoly(hBar, 0f, 0.44f, Color(0xFF64748B), Color(0xFF475569), Color(0xFF1E293B), Color(0xFF94A3B8), false)
            drawExtrudedPoly(vBar, 0f, 0.44f, Color(0xFF94A3B8), Color(0xFF64748B), Color(0xFF334155), Color(0xFFCBD5E1), false)
        }

        OpticalPieceType.OBSTACLE_ABSORBER -> {
            // 對標 screenshot04.jpg：乾淨、飽滿、高出地板半格的「3D 倒角實心藍灰牆磚方塊」
            val r = 0.455f
            val wallCube = listOf(Pair(-r, -r), Pair(r, -r), Pair(r, r), Pair(-r, r))
            drawExtrudedPoly(
                pts = wallCube,
                zBot = 0f,
                zTop = 0.56f,
                topColor = Color(0xFF5A6FA8),
                wallColorLight = Color(0xFF475A8C),
                wallColorDark = Color(0xFF2B385C),
                strokeColor = Color(0xFF8FA5DE).copy(alpha = 0.65f),
                localRotated = false
            )
            // 頂面高光微倒角內框
            val ir = 0.36f
            val i1 = projector.project(cx - ir, cy - ir, 0.565f)
            val i2 = projector.project(cx + ir, cy - ir, 0.565f)
            val i3 = projector.project(cx + ir, cy + ir, 0.565f)
            val i4 = projector.project(cx - ir, cy + ir, 0.565f)
            drawLine(color = Color.White.copy(alpha = 0.35f), start = i1, end = i2, strokeWidth = 1.6f)
            drawLine(color = Color.White.copy(alpha = 0.25f), start = i1, end = i4, strokeWidth = 1.4f)
            drawLine(color = Color.Black.copy(alpha = 0.18f), start = i3, end = i4, strokeWidth = 1.2f)
        }

        OpticalPieceType.OBSTACLE_FIXED_MIRROR -> {
            val blade = listOf(Pair(-0.34f, 0.28f), Pair(0.28f, -0.34f), Pair(0.34f, -0.28f), Pair(-0.28f, 0.34f))
            drawExtrudedPoly(blade, 0f, 0.54f, Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFF475569), Color.White, true)
        }

        OpticalPieceType.OBSTACLE_TINTED_GLASS -> {
            val r = 0.28f
            val glass = listOf(Pair(-r, -r), Pair(r, -r), Pair(r, r), Pair(-r, r))
            drawExtrudedPoly(glass, 0f, 0.44f, Color(0xFF34D399).copy(alpha = 0.30f), Color(0xFF6EE7B7).copy(alpha = 0.35f), Color(0xFF059669).copy(alpha = 0.35f), Color(0xFF34D399), false)
        }

        OpticalPieceType.EMPTY -> {}
    }
}
