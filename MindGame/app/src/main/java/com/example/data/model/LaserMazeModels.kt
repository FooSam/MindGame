package com.example.data.model

import java.util.UUID

/**
 * 雷射方向列舉
 */
enum class LaserDirection(val dx: Int, val dy: Int, val degrees: Float) {
    UP(0, -1, 0f),
    RIGHT(1, 0, 90f),
    DOWN(0, 1, 180f),
    LEFT(-1, 0, 270f);

    fun opposite(): LaserDirection = when (this) {
        UP -> DOWN
        RIGHT -> LEFT
        DOWN -> UP
        LEFT -> RIGHT
    }

    fun rotateClockwise(): LaserDirection = when (this) {
        UP -> RIGHT
        RIGHT -> DOWN
        DOWN -> LEFT
        LEFT -> UP
    }

    fun rotate(steps: Int): LaserDirection {
        val s = (steps % 4 + 4) % 4
        var dir = this
        repeat(s) { dir = dir.rotateClockwise() }
        return dir
    }
}

/**
 * 光學元件類型
 */
enum class OpticalPieceType(val titleKey: String) {
    EMPTY("piece_empty"),
    EMITTER("piece_emitter"),
    RECEIVER("piece_receiver"),
    MIRROR_SINGLE("piece_mirror_single"),
    MIRROR_DOUBLE("piece_mirror_double"),
    BEAM_SPLITTER("piece_beam_splitter"),
    TUNNEL("piece_tunnel"),
    OBSTACLE_ABSORBER("piece_obstacle_absorber"),
    OBSTACLE_FIXED_MIRROR("piece_obstacle_fixed_mirror"),
    OBSTACLE_TINTED_GLASS("piece_obstacle_tinted_glass"),
    // 【多維度光學擴充進階機關】
    FILTER_RED("piece_filter_red"),
    FILTER_GREEN("piece_filter_green"),
    FILTER_BLUE("piece_filter_blue"),
    PRISM_SYNTHESIZER("piece_prism_synthesizer"),
    PORTAL("piece_portal")
}

/**
 * 棋盤上的光學方塊實體
 */
data class LaserPiece(
    val id: String = UUID.randomUUID().toString(),
    val type: OpticalPieceType,
    val rotation: Int = 0, // 0: 0°, 1: 90°, 2: 180°, 3: 270°
    val isFixed: Boolean = false, // 是否不可旋轉 (發射器、接收水晶、固定障礙石等)
    val isDecoy: Boolean = false, // 是否為煙霧彈干擾鏡片 (增加推理深度)
    val colorHex: Long = 0xFF00E5FF, // 預設高科技青光
    val portalTarget: Pair<Int, Int>? = null, // 若為傳送門，記錄躍遷目標座標
    val requiredColorHex: Long? = null // 若為多波長共振水晶或特定元件，記錄指定波長顏色
) {
    fun rotateClockwise(): LaserPiece {
        if (isFixed) return this
        return copy(rotation = (rotation + 1) % 4)
    }
}

/**
 * 雷射光束線段 (供渲染引擎繪製發光光束)
 */
data class LaserRaySegment(
    val startRow: Int,
    val startCol: Int,
    val endRow: Int,
    val endCol: Int,
    val direction: LaserDirection,
    val colorHex: Long = 0xFF00E5FF
)

/**
 * 光束受阻撞擊點 (供 3D 渲染引擎繪製明確阻斷火花，讓玩家一眼看懂為何光束中斷)
 */
data class LaserImpactPoint(
    val row: Int,
    val col: Int,
    val colorHex: Long,
    val isColorMismatch: Boolean = false
)

/**
 * 棋盤狀態
 */
data class LaserBoardState(
    val gridSize: Int,
    val grid: List<List<LaserPiece?>>,
    val emitterRow: Int,
    val emitterCol: Int,
    val emitterDir: LaserDirection,
    val receivers: List<Pair<Int, Int>>, // row, col
    val segments: List<LaserRaySegment> = emptyList(),
    val litReceiverIndices: Set<Int> = emptySet(),
    val isCleared: Boolean = false,
    val moveCount: Int = 0,
    val receiverColors: Map<Pair<Int, Int>, Long> = emptyMap(), // 接收水晶所屬波長需求
    val parMoves: Int = 4, // 本關真實最佳最少旋轉步數 (供 3 星評定與 HUD 參考)
    val impactPoints: List<LaserImpactPoint> = emptyList() // 光束遭吸光石/鏡背/錯誤波長阻斷點
)

/**
 * 難度與關卡配置 (5x5 ~ 9x9 全難度一屏完整可視，廢除盲目拖曳平移大空格)
 */
data class LaserLevelConfig(
    val difficulty: GameDifficulty,
    val levelIndex: Int, // 1..10
    val gridSize: Int,
    val targetReceivers: Int,
    val minBounces: Int,
    val decoyCount: Int,
    val allowSplitter: Boolean,
    val allowTunnel: Boolean,
    val obstacleCount: Int,
    val allowFilters: Boolean = false,
    val allowSynthesizer: Boolean = false,
    val allowPortals: Boolean = false,
    val allowResonance: Boolean = false,
    val allowFixedMirrorOnPath: Boolean = false
) {
    companion object {
        fun getConfig(difficulty: GameDifficulty, levelIndex: Int): LaserLevelConfig {
            val clampedLevel = levelIndex.coerceIn(1, 10)
            return when (difficulty) {
                GameDifficulty.BEGINNER -> LaserLevelConfig(
                    difficulty = difficulty,
                    levelIndex = clampedLevel,
                    gridSize = 5, // 初級 5x5
                    targetReceivers = 1,
                    minBounces = 2 + (clampedLevel / 4), // 2~4 次轉折
                    decoyCount = 1 + (clampedLevel / 6), // 1~2 個共線干擾鏡（保持盤面乾淨）
                    allowSplitter = false,
                    allowTunnel = false,
                    obstacleCount = if (clampedLevel >= 3) 2 else 1, // 立體實心高牆方塊
                    allowFilters = false,
                    allowSynthesizer = false,
                    allowPortals = false,
                    allowResonance = false,
                    allowFixedMirrorOnPath = false
                )
                GameDifficulty.INTERMEDIATE -> LaserLevelConfig(
                    difficulty = difficulty,
                    levelIndex = clampedLevel,
                    gridSize = 6, // 中級 6x6
                    targetReceivers = if (clampedLevel >= 7) 2 else 1,
                    minBounces = 3 + (clampedLevel / 4), // 3~5 次轉折
                    decoyCount = 2 + (clampedLevel / 6), // 2~3 個共線干擾鏡
                    allowSplitter = clampedLevel >= 7,
                    allowTunnel = false,
                    obstacleCount = 2 + (clampedLevel / 5),
                    allowFilters = clampedLevel >= 6,
                    allowSynthesizer = false,
                    allowPortals = false,
                    allowResonance = clampedLevel >= 6,
                    allowFixedMirrorOnPath = false
                )
                GameDifficulty.ADVANCED -> LaserLevelConfig(
                    difficulty = difficulty,
                    levelIndex = clampedLevel,
                    gridSize = 7, // 高級 7x7 (一屏清晰可視)
                    targetReceivers = 2,
                    minBounces = 4 + (clampedLevel / 4),
                    decoyCount = 2 + (clampedLevel / 5),
                    allowSplitter = true, // 十字分光鏡必經雙支線
                    allowTunnel = false,
                    obstacleCount = 2 + (clampedLevel / 4),
                    allowFilters = true, // 三原色濾光鏡嵌入支線
                    allowSynthesizer = false,
                    allowPortals = false,
                    allowResonance = true,
                    allowFixedMirrorOnPath = false
                )
                GameDifficulty.HARD -> LaserLevelConfig(
                    difficulty = difficulty,
                    levelIndex = clampedLevel,
                    gridSize = 7, // 困難級 7x7 高密度光學拓撲
                    targetReceivers = 2,
                    minBounces = 4 + (clampedLevel / 3),
                    decoyCount = 3,
                    allowSplitter = true,
                    allowTunnel = true,
                    obstacleCount = 3,
                    allowFilters = true,
                    allowSynthesizer = clampedLevel >= 6,
                    allowPortals = true, // 時空傳送門嵌入正解光路
                    allowResonance = true,
                    allowFixedMirrorOnPath = false
                )
                GameDifficulty.HELL -> LaserLevelConfig(
                    difficulty = difficulty,
                    levelIndex = clampedLevel,
                    gridSize = 8, // 地獄級 8x8 一屏極致燒腦
                    targetReceivers = if (clampedLevel >= 5) 3 else 2,
                    minBounces = 5 + (clampedLevel / 4),
                    decoyCount = 3 + (clampedLevel / 6),
                    allowSplitter = true,
                    allowTunnel = true,
                    obstacleCount = 3 + (clampedLevel / 5),
                    allowFilters = true,
                    allowSynthesizer = true,
                    allowPortals = true,
                    allowResonance = true,
                    allowFixedMirrorOnPath = false
                )
                GameDifficulty.EPIC -> LaserLevelConfig(
                    difficulty = difficulty,
                    levelIndex = clampedLevel,
                    gridSize = 9, // 史詩級 9x9 全機關總動員一屏可視
                    targetReceivers = 3,
                    minBounces = 6 + (clampedLevel / 4),
                    decoyCount = 4,
                    allowSplitter = true,
                    allowTunnel = true,
                    obstacleCount = 4,
                    allowFilters = true,
                    allowSynthesizer = true,
                    allowPortals = true,
                    allowResonance = true,
                    allowFixedMirrorOnPath = false
                )
            }
        }
    }
}
