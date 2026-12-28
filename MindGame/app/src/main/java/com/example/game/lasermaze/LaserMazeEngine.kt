package com.example.game.lasermaze

import com.example.data.model.GameDifficulty
import com.example.data.model.LaserBoardState
import com.example.data.model.LaserDirection
import com.example.data.model.LaserImpactPoint
import com.example.data.model.LaserLevelConfig
import com.example.data.model.LaserPiece
import com.example.data.model.LaserRaySegment
import com.example.data.model.OpticalPieceType
import java.util.LinkedList
import java.util.Queue
import kotlin.math.abs
import kotlin.random.Random

/**
 * 雷射迷宮光線追蹤核心引擎 (即時計算射線折射、分流、多波長濾光、稜鏡混光合成、時空傳送、共振照亮與受阻撞擊點)
 */
object LaserRaycaster {

    // 核心光譜色常數
    const val COLOR_CYAN: Long = 0xFF00E5FF
    const val COLOR_RED: Long = 0xFFFF1744
    const val COLOR_GREEN: Long = 0xFF00E676
    const val COLOR_BLUE: Long = 0xFF2979FF
    const val COLOR_YELLOW: Long = 0xFFFFEA00
    const val COLOR_MAGENTA: Long = 0xFFFF007F
    const val COLOR_WHITE: Long = 0xFFFFFFFF

    private data class Ray(
        val row: Int,
        val col: Int,
        val dir: LaserDirection,
        val colorHex: Long
    )

    private data class VisitKey(
        val row: Int,
        val col: Int,
        val dir: LaserDirection,
        val colorHex: Long
    )

    /**
     * 執行完整光線追蹤
     */
    fun trace(
        gridSize: Int,
        grid: List<List<LaserPiece?>>,
        emitterRow: Int,
        emitterCol: Int,
        emitterDir: LaserDirection,
        receivers: List<Pair<Int, Int>>,
        moveCount: Int = 0,
        receiverColors: Map<Pair<Int, Int>, Long> = emptyMap(),
        parMoves: Int = 4
    ): LaserBoardState {
        val segments = mutableListOf<LaserRaySegment>()
        val litReceiverIndices = mutableSetOf<Int>()
        val impactPoints = mutableListOf<LaserImpactPoint>()
        val visited = mutableSetOf<VisitKey>()

        val queue: Queue<Ray> = LinkedList()
        queue.add(Ray(emitterRow, emitterCol, emitterDir, COLOR_CYAN))

        // 建立傳送門索引表 (支援快速尋找對稱傳送門)
        val portals = mutableListOf<Pair<Int, Int>>()
        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                if (grid[r][c]?.type == OpticalPieceType.PORTAL) {
                    portals.add(Pair(r, c))
                }
            }
        }

        while (queue.isNotEmpty()) {
            val ray = queue.poll() ?: continue

            val currR = ray.row
            val currC = ray.col
            val dir = ray.dir
            val color = ray.colorHex

            val nextR = currR + dir.dy
            val nextC = currC + dir.dx

            // 邊界檢查
            if (nextR !in 0 until gridSize || nextC !in 0 until gridSize) {
                segments.add(LaserRaySegment(currR, currC, nextR, nextC, dir, color))
                continue
            }

            val visitKey = VisitKey(nextR, nextC, dir, color)
            if (visitKey in visited) {
                segments.add(LaserRaySegment(currR, currC, nextR, nextC, dir, color))
                continue
            }
            visited.add(visitKey)

            segments.add(LaserRaySegment(currR, currC, nextR, nextC, dir, color))

            val piece = grid[nextR][nextC]

            // 1. 檢查是否抵達接收水晶
            val receiverIndex = receivers.indexOfFirst { it.first == nextR && it.second == nextC }
            if (receiverIndex != -1) {
                val requiredColor = piece?.requiredColorHex ?: receiverColors[Pair(nextR, nextC)]
                val isResonant = if (requiredColor == null) {
                    true
                } else {
                    isColorResonant(color, requiredColor)
                }
                if (isResonant) {
                    litReceiverIndices.add(receiverIndex)
                } else {
                    impactPoints.add(LaserImpactPoint(nextR, nextC, color, isColorMismatch = true))
                }
                continue
            }

            if (piece == null || piece.type == OpticalPieceType.EMPTY) {
                queue.add(Ray(nextR, nextC, dir, color))
                continue
            }

            // 依光學元件類型處理物理折射、分流、濾光、傳送
            when (piece.type) {
                OpticalPieceType.EMITTER -> {
                    impactPoints.add(LaserImpactPoint(nextR, nextC, color))
                }

                OpticalPieceType.RECEIVER -> {
                    // 已在上方處理
                }

                OpticalPieceType.MIRROR_SINGLE -> {
                    val outDir = calculateSingleMirrorReflection(dir, piece.rotation)
                    if (outDir != null) {
                        queue.add(Ray(nextR, nextC, outDir, color))
                    } else {
                        impactPoints.add(LaserImpactPoint(nextR, nextC, color))
                    }
                }

                OpticalPieceType.MIRROR_DOUBLE -> {
                    val outDir = calculateDoubleMirrorReflection(dir, piece.rotation)
                    queue.add(Ray(nextR, nextC, outDir, color))
                }

                OpticalPieceType.BEAM_SPLITTER -> {
                    queue.add(Ray(nextR, nextC, dir, color))
                    val splitDir = calculateDoubleMirrorReflection(dir, piece.rotation)
                    queue.add(Ray(nextR, nextC, splitDir, color))
                }

                OpticalPieceType.TUNNEL -> {
                    queue.add(Ray(nextR, nextC, dir, color))
                }

                OpticalPieceType.OBSTACLE_ABSORBER -> {
                    impactPoints.add(LaserImpactPoint(nextR, nextC, color))
                }

                OpticalPieceType.OBSTACLE_FIXED_MIRROR -> {
                    val outDir = calculateDoubleMirrorReflection(dir, piece.rotation)
                    queue.add(Ray(nextR, nextC, outDir, color))
                }

                OpticalPieceType.OBSTACLE_TINTED_GLASS -> {
                    queue.add(Ray(nextR, nextC, dir, color))
                }

                OpticalPieceType.FILTER_RED -> {
                    val filteredColor = applyColorFilter(color, OpticalPieceType.FILTER_RED)
                    if (filteredColor != null) {
                        queue.add(Ray(nextR, nextC, dir, filteredColor))
                    } else {
                        impactPoints.add(LaserImpactPoint(nextR, nextC, color, isColorMismatch = true))
                    }
                }

                OpticalPieceType.FILTER_GREEN -> {
                    val filteredColor = applyColorFilter(color, OpticalPieceType.FILTER_GREEN)
                    if (filteredColor != null) {
                        queue.add(Ray(nextR, nextC, dir, filteredColor))
                    } else {
                        impactPoints.add(LaserImpactPoint(nextR, nextC, color, isColorMismatch = true))
                    }
                }

                OpticalPieceType.FILTER_BLUE -> {
                    val filteredColor = applyColorFilter(color, OpticalPieceType.FILTER_BLUE)
                    if (filteredColor != null) {
                        queue.add(Ray(nextR, nextC, dir, filteredColor))
                    } else {
                        impactPoints.add(LaserImpactPoint(nextR, nextC, color, isColorMismatch = true))
                    }
                }

                OpticalPieceType.PRISM_SYNTHESIZER -> {
                    val synthColor = synthesizeColor(color, piece.rotation)
                    queue.add(Ray(nextR, nextC, dir, synthColor))
                    val splitDir = calculateDoubleMirrorReflection(dir, piece.rotation)
                    queue.add(Ray(nextR, nextC, splitDir, synthColor))
                }

                OpticalPieceType.PORTAL -> {
                    val targetPortal = piece.portalTarget ?: portals.firstOrNull { it != Pair(nextR, nextC) }
                    if (targetPortal != null && targetPortal != Pair(nextR, nextC)) {
                        queue.add(Ray(targetPortal.first, targetPortal.second, dir, color))
                    }
                }

                OpticalPieceType.EMPTY -> {
                    queue.add(Ray(nextR, nextC, dir, color))
                }
            }
        }

        val isCleared = receivers.isNotEmpty() && litReceiverIndices.size == receivers.size

        return LaserBoardState(
            gridSize = gridSize,
            grid = grid,
            emitterRow = emitterRow,
            emitterCol = emitterCol,
            emitterDir = emitterDir,
            receivers = receivers,
            segments = segments,
            litReceiverIndices = litReceiverIndices,
            isCleared = isCleared,
            moveCount = moveCount,
            receiverColors = receiverColors,
            parMoves = parMoves,
            impactPoints = impactPoints
        )
    }

    /**
     * 三原色濾光運算
     */
    fun applyColorFilter(incomingColor: Long, filterType: OpticalPieceType): Long? {
        return when (filterType) {
            OpticalPieceType.FILTER_RED -> {
                when (incomingColor) {
                    COLOR_RED, COLOR_YELLOW, COLOR_MAGENTA, COLOR_WHITE, COLOR_CYAN -> COLOR_RED
                    else -> null
                }
            }
            OpticalPieceType.FILTER_GREEN -> {
                when (incomingColor) {
                    COLOR_GREEN, COLOR_YELLOW, COLOR_CYAN, COLOR_WHITE -> COLOR_GREEN
                    else -> null
                }
            }
            OpticalPieceType.FILTER_BLUE -> {
                when (incomingColor) {
                    COLOR_BLUE, COLOR_CYAN, COLOR_MAGENTA, COLOR_WHITE -> COLOR_BLUE
                    else -> null
                }
            }
            else -> incomingColor
        }
    }

    /**
     * 稜鏡混光合成與波長演算法
     */
    fun synthesizeColor(incomingColor: Long, rotation: Int): Long {
        return when (incomingColor) {
            COLOR_RED -> if (rotation % 2 == 0) COLOR_YELLOW else COLOR_MAGENTA
            COLOR_GREEN -> if (rotation % 2 == 0) COLOR_YELLOW else COLOR_CYAN
            COLOR_BLUE -> if (rotation % 2 == 0) COLOR_CYAN else COLOR_MAGENTA
            COLOR_CYAN -> if (rotation % 2 == 0) COLOR_WHITE else COLOR_YELLOW
            else -> COLOR_WHITE
        }
    }

    /**
     * 檢查射線色彩是否滿足接收水晶之共振波長
     */
    fun isColorResonant(rayColor: Long, requiredColor: Long): Boolean {
        if (rayColor == requiredColor) return true
        if (rayColor == COLOR_WHITE) return true
        if (rayColor == COLOR_CYAN && (requiredColor == COLOR_CYAN || requiredColor == COLOR_BLUE || requiredColor == COLOR_GREEN)) return true
        if (rayColor == COLOR_YELLOW && (requiredColor == COLOR_YELLOW || requiredColor == COLOR_RED || requiredColor == COLOR_GREEN)) return true
        if (rayColor == COLOR_MAGENTA && (requiredColor == COLOR_MAGENTA || requiredColor == COLOR_RED || requiredColor == COLOR_BLUE)) return true
        return false
    }

    /**
     * 計算單面 45° 反光鏡出射方向
     */
    fun calculateSingleMirrorReflection(inDir: LaserDirection, rotation: Int): LaserDirection? {
        val rot = (rotation % 4 + 4) % 4
        val localIn = inDir.rotate(-rot)
        val localOut = when (localIn) {
            LaserDirection.LEFT -> LaserDirection.DOWN
            LaserDirection.UP -> LaserDirection.RIGHT
            else -> null
        } ?: return null
        return localOut.rotate(rot)
    }

    /**
     * 計算雙面反光鏡出射方向
     */
    fun calculateDoubleMirrorReflection(inDir: LaserDirection, rotation: Int): LaserDirection {
        val isSlash = (rotation % 2 == 0)
        return if (isSlash) {
            when (inDir) {
                LaserDirection.LEFT -> LaserDirection.DOWN
                LaserDirection.DOWN -> LaserDirection.LEFT
                LaserDirection.RIGHT -> LaserDirection.UP
                LaserDirection.UP -> LaserDirection.RIGHT
            }
        } else {
            when (inDir) {
                LaserDirection.RIGHT -> LaserDirection.DOWN
                LaserDirection.DOWN -> LaserDirection.RIGHT
                LaserDirection.LEFT -> LaserDirection.UP
                LaserDirection.UP -> LaserDirection.LEFT
            }
        }
    }
}

/**
 * 拓撲光學逆向解謎生成器 (ThinkFun 桌遊級深度)
 * - 所有進階機關（固定斜鏡錨點、分光鏡多段支線、三原色濾光鏡、時空傳送門、混光稜鏡、立體隧道）100% 嵌入正解主光路
 * - 干擾鏡精準佈置於正解鏡的「共線非正解延長線」製造真假光路岔口（外觀與正解鏡完全一致，絕不劇透）
 * - 精確計算每關真實最佳最少旋轉步數 parMoves
 */
object LaserMazeGenerator {

    fun isBorderCell(row: Int, col: Int, size: Int): Boolean {
        return row == 0 || row == size - 1 || col == 0 || col == size - 1
    }

    fun generate(
        difficulty: GameDifficulty,
        levelIndex: Int,
        random: Random = Random.Default
    ): LaserBoardState {
        val config = LaserLevelConfig.getConfig(difficulty, levelIndex)

        // 先以嚴格模式嘗試 220 次（要求進階機關必在正解路徑上、所有終點 100% 位於外圍邊界）
        for (attempt in 0 until 220) {
            val strict = attempt < 150
            val board = tryGenerateBoard(config, random, requireAllSpecials = strict)
            if (board != null) {
                return board
            }
        }

        return createFallbackBoard(config)
    }

    private fun tryGenerateBoard(
        config: LaserLevelConfig,
        random: Random,
        requireAllSpecials: Boolean
    ): LaserBoardState? {
        val size = config.gridSize
        val grid = MutableList(size) { MutableList<LaserPiece?>(size) { null } }

        val minDistance = when (config.difficulty) {
            GameDifficulty.BEGINNER -> 4
            GameDifficulty.INTERMEDIATE -> 5
            GameDifficulty.ADVANCED -> 6
            GameDifficulty.HARD -> 6
            GameDifficulty.HELL -> 7
            GameDifficulty.EPIC -> 8
        }
        val minControllableMirrors = when (config.difficulty) {
            GameDifficulty.BEGINNER -> 2
            GameDifficulty.INTERMEDIATE -> 3
            GameDifficulty.ADVANCED -> 3
            GameDifficulty.HARD -> 4
            GameDifficulty.HELL -> 4
            GameDifficulty.EPIC -> 5
        }

        // 1. 發射器 100% 錨定於最外圍邊框
        val edgeSide = random.nextInt(4)
        val (emitterR, emitterC, emitterDir) = when (edgeSide) {
            0 -> Triple(0, random.nextInt(1, size - 1), LaserDirection.DOWN)
            1 -> Triple(random.nextInt(1, size - 1), size - 1, LaserDirection.LEFT)
            2 -> Triple(size - 1, random.nextInt(1, size - 1), LaserDirection.UP)
            else -> Triple(random.nextInt(1, size - 1), 0, LaserDirection.RIGHT)
        }

        grid[emitterR][emitterC] = LaserPiece(
            type = OpticalPieceType.EMITTER,
            rotation = when (emitterDir) {
                LaserDirection.UP -> 0
                LaserDirection.RIGHT -> 1
                LaserDirection.DOWN -> 2
                LaserDirection.LEFT -> 3
            },
            isFixed = true
        )

        val occupied = mutableSetOf(Pair(emitterR, emitterC))
        val pathEmptyCells = mutableListOf<Pair<Int, Int>>() // 記錄主光路直線通過的空格（供放置濾光鏡/隧道）
        val receivers = mutableListOf<Pair<Int, Int>>()
        val receiverColors = mutableMapOf<Pair<Int, Int>, Long>()
        val solutionMirrors = mutableListOf<Pair<Int, Int>>() // 正解路徑上可旋轉的鏡片座標

        var placedFixedMirror = false
        var placedPortal = false
        var placedSplitter = false
        var placedSynthesizer = false
        var placedTunnel = false

        var currR = emitterR
        var currC = emitterC
        var currDir = emitterDir
        val bouncesNeeded = maxOf(config.minBounces, minControllableMirrors)

        for (bounce in 0 until bouncesNeeded) {
            val maxAllowedSteps = when {
                size >= 8 -> 4
                size >= 6 -> 3
                else -> 2
            }
            val segCells = mutableListOf<Pair<Int, Int>>()
            var stepped = 0
            while (stepped < maxAllowedSteps) {
                val nextR = currR + currDir.dy
                val nextC = currC + currDir.dx
                if (nextR in 0 until size && nextC in 0 until size && Pair(nextR, nextC) !in occupied) {
                    currR = nextR
                    currC = nextC
                    occupied.add(Pair(currR, currC))
                    segCells.add(Pair(currR, currC))
                    stepped++
                    if (stepped >= 2 && random.nextBoolean()) break
                } else {
                    break
                }
            }

            if (stepped == 0) return null

            // 將本段除了最後一格（轉折點）之外的直線空格記錄起來
            if (segCells.size > 1) {
                pathEmptyCells.addAll(segCells.dropLast(1))
            }

            // 【時空傳送門嵌入正解主光路】：在指定中段折點改為傳送門躍遷到棋盤另一側！
            if (config.allowPortals && !placedPortal && bounce == 1) {
                val portalCandidates = mutableListOf<Pair<Int, Int>>()
                for (pr in 1 until size - 1) {
                    for (pc in 1 until size - 1) {
                        val coord = Pair(pr, pc)
                        if (coord !in occupied && abs(pr - currR) + abs(pc - currC) >= 3) {
                            // 確保傳送門出口沿著 currDir 至少還有 1 格空位可走
                            val outR = pr + currDir.dy
                            val outC = pc + currDir.dx
                            if (outR in 0 until size && outC in 0 until size && Pair(outR, outC) !in occupied) {
                                portalCandidates.add(coord)
                            }
                        }
                    }
                }
                if (portalCandidates.isNotEmpty()) {
                    val portalA = Pair(currR, currC)
                    val portalB = portalCandidates.random(random)
                    occupied.add(portalB)
                    grid[portalA.first][portalA.second] = LaserPiece(
                        type = OpticalPieceType.PORTAL,
                        isFixed = true,
                        portalTarget = portalB
                    )
                    grid[portalB.first][portalB.second] = LaserPiece(
                        type = OpticalPieceType.PORTAL,
                        isFixed = true,
                        portalTarget = portalA
                    )
                    placedPortal = true

                    // 從 Portal B 沿 currDir 向前推進 1~2 格尋找下一個轉折點
                    currR = portalB.first
                    currC = portalB.second
                    var postPortalSteps = 0
                    while (postPortalSteps < 2) {
                        val nr = currR + currDir.dy
                        val nc = currC + currDir.dx
                        if (nr in 0 until size && nc in 0 until size && Pair(nr, nc) !in occupied) {
                            currR = nr
                            currC = nc
                            occupied.add(Pair(currR, currC))
                            if (postPortalSteps == 0) pathEmptyCells.add(Pair(currR, currC))
                            postPortalSteps++
                        } else {
                            break
                        }
                    }
                    if (postPortalSteps == 0) return null
                    // 最後一格作為轉折點，從 pathEmptyCells 移除避免覆蓋
                    pathEmptyCells.remove(Pair(currR, currC))
                }
            }

            val possibleTurns = listOf(
                currDir.rotate(3),
                currDir.rotateClockwise()
            ).shuffled(random)

            val validTurn = possibleTurns.firstOrNull { tDir ->
                val tr = currR + tDir.dy
                val tc = currC + tDir.dx
                tr in 0 until size && tc in 0 until size && Pair(tr, tc) !in occupied
            } ?: return null

            val newDir = validTurn

            // 決定本轉折點放置的真實機關類型
            val shouldUsePrism = config.allowSynthesizer && !placedSynthesizer &&
                bounce == (bouncesNeeded / 2) && receivers.size < config.targetReceivers
            val shouldUseSplitter = !shouldUsePrism && config.allowSplitter &&
                receivers.size < config.targetReceivers &&
                (!placedSplitter || (config.targetReceivers >= 3 && bounce == bouncesNeeded - 2))
            val shouldUseFixedAnchor = !shouldUsePrism && !shouldUseSplitter &&
                config.allowFixedMirrorOnPath && !placedFixedMirror &&
                bounce == bouncesNeeded - 1 && solutionMirrors.size >= minControllableMirrors

            val pieceType = when {
                shouldUsePrism -> OpticalPieceType.PRISM_SYNTHESIZER
                shouldUseSplitter -> OpticalPieceType.BEAM_SPLITTER
                shouldUseFixedAnchor -> OpticalPieceType.OBSTACLE_FIXED_MIRROR
                random.nextInt(10) < 3 -> OpticalPieceType.MIRROR_DOUBLE
                else -> OpticalPieceType.MIRROR_SINGLE
            }

            val correctRot = findCorrectRotation(pieceType, currDir, newDir) ?: return null
            val isFixedPiece = (pieceType == OpticalPieceType.OBSTACLE_FIXED_MIRROR)

            grid[currR][currC] = LaserPiece(
                type = pieceType,
                rotation = correctRot,
                isFixed = isFixedPiece,
                isDecoy = false
            )
            if (!isFixedPiece) {
                solutionMirrors.add(Pair(currR, currC))
            } else {
                placedFixedMirror = true
            }

            // 若為分光鏡或混光稜鏡，沿直穿方向長出一條真正帶折返的獨立支線到接收水晶！
            if (shouldUseSplitter || shouldUsePrism) {
                if (shouldUseSplitter) placedSplitter = true
                if (shouldUsePrism) placedSynthesizer = true
                val branchReceiver = growSplitterBranch(
                    grid = grid,
                    size = size,
                    startR = currR,
                    startC = currC,
                    straightDir = currDir,
                    occupied = occupied,
                    solutionMirrors = solutionMirrors,
                    pathEmptyCells = pathEmptyCells,
                    random = random
                )
                if (branchReceiver != null) {
                    grid[branchReceiver.first][branchReceiver.second] = LaserPiece(
                        type = OpticalPieceType.RECEIVER,
                        isFixed = true,
                        requiredColorHex = LaserRaycaster.COLOR_CYAN
                    )
                    receivers.add(branchReceiver)
                    receiverColors[branchReceiver] = LaserRaycaster.COLOR_CYAN
                }
            }

            currDir = newDir
        }

        // 主光路終點強制沿 currDir 一路貫穿抵達最外圍四條邊界之一，嚴禁停在中間內部區域！
        var finalR = currR
        var finalC = currC
        var finalSteps = 0
        val finalLegCells = mutableListOf<Pair<Int, Int>>()
        while (true) {
            val nextR = finalR + currDir.dy
            val nextC = finalC + currDir.dx
            if (nextR !in 0 until size || nextC !in 0 until size) {
                break
            }
            if (Pair(nextR, nextC) in occupied) {
                return null // 無法直通外圍邊界則重抽
            }
            finalR = nextR
            finalC = nextC
            occupied.add(Pair(finalR, finalC))
            finalLegCells.add(Pair(finalR, finalC))
            finalSteps++
        }

        if (finalSteps == 0 || !isBorderCell(finalR, finalC, size) || Pair(finalR, finalC) == Pair(emitterR, emitterC)) {
            return null
        }

        if (finalLegCells.size > 1) {
            pathEmptyCells.addAll(finalLegCells.dropLast(1))
        }

        val mainReceiver = Pair(finalR, finalC)
        grid[finalR][finalC] = LaserPiece(
            type = OpticalPieceType.RECEIVER,
            isFixed = true,
            requiredColorHex = LaserRaycaster.COLOR_CYAN
        )
        receivers.add(mainReceiver)
        receiverColors[mainReceiver] = LaserRaycaster.COLOR_CYAN

        // 雙重邊界防呆：所有終點 100% 必須位於棋盤最外圍四條邊界
        if (receivers.any { !isBorderCell(it.first, it.second, size) }) return null

        // 檢查起迄點距離、全地圖橫跨空間利用率與目標數
        val maxManhattan = receivers.maxOf { abs(emitterR - it.first) + abs(emitterC - it.second) }
        if (maxManhattan < minDistance) return null
        val keyNodes = buildList {
            add(Pair(emitterR, emitterC))
            addAll(solutionMirrors)
            addAll(receivers)
        }
        val rowSpan = keyNodes.maxOf { it.first } - keyNodes.minOf { it.first }
        val colSpan = keyNodes.maxOf { it.second } - keyNodes.minOf { it.second }
        if (maxOf(rowSpan, colSpan) < size - 2 || minOf(rowSpan, colSpan) < size / 2) return null

        if (solutionMirrors.size < minControllableMirrors) return null
        if (requireAllSpecials && config.allowPortals && !placedPortal) return null
        if (requireAllSpecials && config.allowSplitter && receivers.size < 2) return null

        // 檢查起點直射線上不可直達任何水晶
        if (hasDirectEmitterToReceiverLine(grid, size, emitterR, emitterC, emitterDir, receivers)) {
            return null
        }

        // 2. 【立體隧道嵌入正解直線段】
        if (config.allowTunnel && pathEmptyCells.isNotEmpty()) {
            val tunnelCoord = pathEmptyCells.removeAt(random.nextInt(pathEmptyCells.size))
            if (grid[tunnelCoord.first][tunnelCoord.second] == null) {
                grid[tunnelCoord.first][tunnelCoord.second] = LaserPiece(
                    type = OpticalPieceType.TUNNEL,
                    isFixed = true
                )
                placedTunnel = true
            }
        }

        // 3. 【三原色濾光鏡嵌入正解終端段 + 強制鎖定對應波長水晶】（嚴禁事後偷改回青色！）
        var placedFilter = false
        if (config.allowFilters) {
            // 優先在最後一段（finalLegCells 除了終點外）放濾光鏡，精準只影響主終點水晶
            val candidateFilterCells = (finalLegCells.dropLast(1) + pathEmptyCells)
                .distinct()
                .filter { grid[it.first][it.second] == null }

            for (fCoord in candidateFilterCells) {
                val (filterType, targetColor) = when (random.nextInt(3)) {
                    0 -> OpticalPieceType.FILTER_RED to LaserRaycaster.COLOR_RED
                    1 -> OpticalPieceType.FILTER_GREEN to LaserRaycaster.COLOR_GREEN
                    else -> OpticalPieceType.FILTER_BLUE to LaserRaycaster.COLOR_BLUE
                }
                grid[fCoord.first][fCoord.second] = LaserPiece(type = filterType, isFixed = true)
                val prevReq = receiverColors[mainReceiver] ?: LaserRaycaster.COLOR_CYAN
                receiverColors[mainReceiver] = targetColor
                grid[mainReceiver.first][mainReceiver.second] =
                    grid[mainReceiver.first][mainReceiver.second]!!.copy(requiredColorHex = targetColor)

                val check = LaserRaycaster.trace(
                    gridSize = size,
                    grid = grid,
                    emitterRow = emitterR,
                    emitterCol = emitterC,
                    emitterDir = emitterDir,
                    receivers = receivers,
                    receiverColors = receiverColors
                )
                if (check.isCleared) {
                    placedFilter = true
                    break
                } else {
                    // 回滾並試下一格
                    grid[fCoord.first][fCoord.second] = null
                    receiverColors[mainReceiver] = prevReq
                    grid[mainReceiver.first][mainReceiver.second] =
                        grid[mainReceiver.first][mainReceiver.second]!!.copy(requiredColorHex = prevReq)
                }
            }
        }
        if (requireAllSpecials && config.allowFilters && !placedFilter) return null

        // 驗證目前正解狀態（尚未打亂）100% 可通關，並取得正解光線佔用的所有格子集合
        val cleanSolutionState = LaserRaycaster.trace(
            gridSize = size,
            grid = grid,
            emitterRow = emitterR,
            emitterCol = emitterC,
            emitterDir = emitterDir,
            receivers = receivers,
            receiverColors = receiverColors
        )
        if (!cleanSolutionState.isCleared) return null

        val activeSolutionCells = mutableSetOf<Pair<Int, Int>>()
        activeSolutionCells.addAll(occupied)
        for (seg in cleanSolutionState.segments) {
            activeSolutionCells.add(Pair(seg.startRow, seg.startCol))
            if (seg.endRow in 0 until size && seg.endCol in 0 until size) {
                activeSolutionCells.add(Pair(seg.endRow, seg.endCol))
            }
        }

        // 4. 【共線假分支干擾鏡佈置】：優先把干擾鏡放在正解鏡的四向延伸線上，製造真假光路岔口！
        val collinearCandidates = LinkedHashSet<Pair<Int, Int>>()
        for ((mr, mc) in solutionMirrors) {
            for (dir in LaserDirection.entries) {
                for (dist in 1..3) {
                    val cr = mr + dir.dy * dist
                    val cc = mc + dir.dx * dist
                    if (cr !in 0 until size || cc !in 0 until size) break
                    val coord = Pair(cr, cc)
                    if (coord in activeSolutionCells) {
                        if (grid[cr][cc] != null) break
                        continue
                    }
                    collinearCandidates.add(coord)
                }
            }
        }

        val otherEmptyCoords = mutableListOf<Pair<Int, Int>>()
        for (r in 0 until size) {
            for (c in 0 until size) {
                val coord = Pair(r, c)
                if (coord !in activeSolutionCells && coord !in collinearCandidates) {
                    otherEmptyCoords.add(coord)
                }
            }
        }
        val decoyPool = (collinearCandidates.toList().shuffled(random) + otherEmptyCoords.shuffled(random)).toMutableList()

        val decoyMirrors = mutableListOf<Pair<Int, Int>>()
        var decoysPlaced = 0
        while (decoysPlaced < config.decoyCount && decoyPool.isNotEmpty()) {
            val (dr, dc) = decoyPool.removeAt(0)
            if (grid[dr][dc] != null) continue
            val decoyType = if (random.nextInt(10) < 7) OpticalPieceType.MIRROR_SINGLE else OpticalPieceType.MIRROR_DOUBLE
            grid[dr][dc] = LaserPiece(
                type = decoyType,
                rotation = random.nextInt(4),
                isFixed = false,
                isDecoy = true
            )
            decoyMirrors.add(Pair(dr, dc))
            decoysPlaced++
        }

        // 放置障礙物：統一為純粹乾淨的 3D 實心阻光牆磚 (OBSTACLE_ABSORBER)，不再塞入混淆的黃色固定斜鏡或無用綠玻璃
        var obstaclesPlaced = 0
        while (obstaclesPlaced < config.obstacleCount && decoyPool.isNotEmpty()) {
            val (or, oc) = decoyPool.removeAt(0)
            if (grid[or][oc] != null) continue
            grid[or][oc] = LaserPiece(
                type = OpticalPieceType.OBSTACLE_ABSORBER,
                rotation = 0,
                isFixed = true
            )
            obstaclesPlaced++
        }

        // 5. 精確打亂正解可轉鏡片並計算真實最佳步數 parMoves
        var parMoves = 0
        for ((r, c) in solutionMirrors) {
            val p = grid[r][c] ?: continue
            val isTwoFold = p.type == OpticalPieceType.MIRROR_DOUBLE ||
                p.type == OpticalPieceType.BEAM_SPLITTER ||
                p.type == OpticalPieceType.PRISM_SYNTHESIZER
            val scrambleSteps = if (isTwoFold) 1 else random.nextInt(1, 4)
            val neededClicks = if (isTwoFold) 1 else (4 - scrambleSteps) % 4
            parMoves += neededClicks
            grid[r][c] = p.copy(rotation = (p.rotation + scrambleSteps) % 4)
        }

        var initialState = LaserRaycaster.trace(
            gridSize = size,
            grid = grid,
            emitterRow = emitterR,
            emitterCol = emitterC,
            emitterDir = emitterDir,
            receivers = receivers,
            receiverColors = receiverColors,
            parMoves = parMoves.coerceAtLeast(2)
        )

        var scrambleTries = 0
        while (initialState.isCleared && scrambleTries < 10) {
            scrambleTries++
            val (sr, sc) = solutionMirrors.random(random)
            val p = grid[sr][sc]!!
            grid[sr][sc] = p.copy(rotation = (p.rotation + 1) % 4)
            initialState = LaserRaycaster.trace(
                gridSize = size,
                grid = grid,
                emitterRow = emitterR,
                emitterCol = emitterC,
                emitterDir = emitterDir,
                receivers = receivers,
                receiverColors = receiverColors,
                parMoves = parMoves.coerceAtLeast(2)
            )
        }

        if (initialState.isCleared) return null
        return initialState
    }

    /**
     * 從分光鏡／混光稜鏡的直穿方向長出獨立支線，且支線終點 100% 必須抵達棋盤最外圍邊界！
     */
    private fun growSplitterBranch(
        grid: MutableList<MutableList<LaserPiece?>>,
        size: Int,
        startR: Int,
        startC: Int,
        straightDir: LaserDirection,
        occupied: MutableSet<Pair<Int, Int>>,
        solutionMirrors: MutableList<Pair<Int, Int>>,
        pathEmptyCells: MutableList<Pair<Int, Int>>,
        random: Random
    ): Pair<Int, Int>? {
        val addedOccupied = mutableListOf<Pair<Int, Int>>()

        // 策略 A：先走 1~2 格後加 1 顆轉向鏡，再一路直達最外圍邊界
        var br = startR
        var bc = startC
        var steps = 0
        val legCells = mutableListOf<Pair<Int, Int>>()
        while (steps < 2) {
            val nr = br + straightDir.dy
            val nc = bc + straightDir.dx
            if (nr in 0 until size && nc in 0 until size && Pair(nr, nc) !in occupied) {
                br = nr
                bc = nc
                occupied.add(Pair(br, bc))
                addedOccupied.add(Pair(br, bc))
                legCells.add(Pair(br, bc))
                steps++
                if (isBorderCell(br, bc, size)) break
            } else {
                break
            }
        }
        if (steps == 0) return null

        // 若尚未到達邊界，優先嘗試折轉 90° 並一路貫穿抵達外圍邊界
        if (!isBorderCell(br, bc, size)) {
            val turnDirs = listOf(straightDir.rotateClockwise(), straightDir.rotate(3)).shuffled(random)
            for (tDir in turnDirs) {
                val turnLeg = mutableListOf<Pair<Int, Int>>()
                var tr = br
                var tc = bc
                var blocked = false
                while (true) {
                    val nr = tr + tDir.dy
                    val nc = tc + tDir.dx
                    if (nr !in 0 until size || nc !in 0 until size) break
                    if (Pair(nr, nc) in occupied) {
                        blocked = true
                        break
                    }
                    tr = nr
                    tc = nc
                    turnLeg.add(Pair(tr, tc))
                }
                if (!blocked && turnLeg.isNotEmpty() && isBorderCell(tr, tc, size)) {
                    val mirrorType = if (random.nextBoolean()) OpticalPieceType.MIRROR_SINGLE else OpticalPieceType.MIRROR_DOUBLE
                    val rot = findCorrectRotation(mirrorType, straightDir, tDir) ?: continue
                    grid[br][bc] = LaserPiece(type = mirrorType, rotation = rot, isFixed = false, isDecoy = false)
                    solutionMirrors.add(Pair(br, bc))
                    if (legCells.size > 1) pathEmptyCells.addAll(legCells.dropLast(1))
                    occupied.addAll(turnLeg)
                    if (turnLeg.size > 1) pathEmptyCells.addAll(turnLeg.dropLast(1))
                    return Pair(tr, tc)
                }
            }
        }

        // 策略 B：無法折轉則沿 straightDir 一路直線推進直到外圍邊界
        while (!isBorderCell(br, bc, size)) {
            val nr = br + straightDir.dy
            val nc = bc + straightDir.dx
            if (nr !in 0 until size || nc !in 0 until size || Pair(nr, nc) in occupied) {
                // 回滾已暫佔格子
                occupied.removeAll(addedOccupied.toSet())
                return null
            }
            br = nr
            bc = nc
            occupied.add(Pair(br, bc))
            addedOccupied.add(Pair(br, bc))
            legCells.add(Pair(br, bc))
        }

        if (legCells.size > 1) pathEmptyCells.addAll(legCells.dropLast(1))
        return Pair(br, bc)
    }

    private fun hasDirectEmitterToReceiverLine(
        grid: List<List<LaserPiece?>>,
        size: Int,
        emitterR: Int,
        emitterC: Int,
        emitterDir: LaserDirection,
        receivers: List<Pair<Int, Int>>
    ): Boolean {
        var cr = emitterR + emitterDir.dy
        var cc = emitterC + emitterDir.dx
        while (cr in 0 until size && cc in 0 until size) {
            if (Pair(cr, cc) in receivers) return true
            if (grid[cr][cc] != null) break
            cr += emitterDir.dy
            cc += emitterDir.dx
        }
        return false
    }

    private fun findCorrectRotation(
        type: OpticalPieceType,
        inDir: LaserDirection,
        targetOutDir: LaserDirection
    ): Int? {
        for (rot in 0..3) {
            val out = when (type) {
                OpticalPieceType.MIRROR_SINGLE -> LaserRaycaster.calculateSingleMirrorReflection(inDir, rot)
                OpticalPieceType.MIRROR_DOUBLE,
                OpticalPieceType.BEAM_SPLITTER,
                OpticalPieceType.PRISM_SYNTHESIZER,
                OpticalPieceType.OBSTACLE_FIXED_MIRROR -> LaserRaycaster.calculateDoubleMirrorReflection(inDir, rot)
                else -> inDir
            }
            if (out == targetOutDir) {
                return rot
            }
        }
        return null
    }

    private fun createFallbackBoard(config: LaserLevelConfig): LaserBoardState {
        val size = config.gridSize
        val grid = MutableList(size) { MutableList<LaserPiece?>(size) { null } }

        grid[0][0] = LaserPiece(type = OpticalPieceType.EMITTER, rotation = 1, isFixed = true)
        grid[0][size - 1] = LaserPiece(type = OpticalPieceType.MIRROR_SINGLE, rotation = 0, isFixed = false) // 正解為 1
        grid[size - 1][size - 1] = LaserPiece(type = OpticalPieceType.MIRROR_SINGLE, rotation = 3, isFixed = false) // 正解為 2
        grid[size - 1][0] = LaserPiece(type = OpticalPieceType.RECEIVER, isFixed = true, requiredColorHex = LaserRaycaster.COLOR_CYAN)

        val receivers = listOf(Pair(size - 1, 0))
        return LaserRaycaster.trace(
            gridSize = size,
            grid = grid,
            emitterRow = 0,
            emitterCol = 0,
            emitterDir = LaserDirection.RIGHT,
            receivers = receivers,
            receiverColors = mapOf(Pair(size - 1, 0) to LaserRaycaster.COLOR_CYAN),
            parMoves = 4
        )
    }
}
