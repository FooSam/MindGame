package com.example.game.emojiriddle

import com.example.data.model.GameDifficulty
import kotlin.random.Random

/**
 * 《Emoji 腦洞大猜謎》核心邏輯與雙模式狀態機
 * - 支援 2~8 字動態答案槽與 12/15/18 格亂序干擾玉石鍵帽生成（100% 保證包含所有答案字元與重覆字數）
 * - 支援 8 大主題分類篩選、題目難度篩選、跨局已解題目去重優先抽取
 * - 支援方案 G-A 雙模式（☕ 無限闖關模式 + ⚡ 限時衝榜模式 3/5/10 分鐘）與 3 大道具
 */
class EmojiRiddleGame(
    private val allRiddles: List<EmojiRiddleItem>,
    initialSolvedIds: Set<Int> = emptySet(),
    private val random: Random = Random.Default
) {
    companion object {
        const val INITIAL_FREE_REVEAL_COUNT = 2
        const val INITIAL_FREE_MIST_COUNT = 2
        const val INITIAL_FREE_SKIP_COUNT = 2
        const val AD_REWARD_TOOL_BONUS = 2
        const val MIST_ELIMINATE_COUNT = 4
    }

    private val distractorPool: List<Char> = EmojiRiddleRepository.getDistractorPool(allRiddles)
    private val categoryCharPools: Map<EmojiRiddleCategory, List<Char>> =
        EmojiRiddleCategory.entries.associateWith { cat ->
            val subset = if (cat == EmojiRiddleCategory.ALL) allRiddles else allRiddles.filter { it.category == cat }
            subset.flatMap { it.answer.toList() }.distinct().ifEmpty { distractorPool }
        }

    val solvedRiddleIds: MutableSet<Int> = initialSolvedIds.toMutableSet()
    private val usedInCurrentSessionIds: MutableSet<Int> = mutableSetOf()

    var playMode: EmojiRiddlePlayMode = EmojiRiddlePlayMode.ENDLESS_STAGE
        private set

    var duration: EmojiRiddleDuration = EmojiRiddleDuration.THREE_MIN
        private set

    var selectedCategory: EmojiRiddleCategory = EmojiRiddleCategory.ALL
        private set

    /** null 代表綜合難度混出（限時衝榜時能同時遇到初100/中180/高280題，或由玩家鎖定單一難度） */
    var questionDifficultyFilter: GameDifficulty? = GameDifficulty.BEGINNER
        private set

    var status: EmojiRiddleStatus = EmojiRiddleStatus.IDLE
        private set

    var currentRiddle: EmojiRiddleItem? = null
        private set

    var answerSlots: List<AnswerSlot> = emptyList()
        private set

    var keycaps: List<KeycapTile> = emptyList()
        private set

    var score: Int = 0
        private set

    var combo: Int = 0
        private set

    var maxCombo: Int = 0
        private set

    var solvedCountInRound: Int = 0
        private set

    var wrongAttemptsInRound: Int = 0
        private set

    var revealToolCount: Int = INITIAL_FREE_REVEAL_COUNT
        private set

    var mistToolCount: Int = INITIAL_FREE_MIST_COUNT
        private set

    var skipToolCount: Int = INITIAL_FREE_SKIP_COUNT
        private set

    var lastEarnedPoints: Int = 0
        private set

    var isWrongAnswerTriggered: Boolean = false
        private set

    val roundHistory: MutableList<SolvedRiddleHistoryItem> = mutableListOf()

    val totalRiddleCount: Int
        get() = allRiddles.size

    fun getCategoryTotalCount(category: EmojiRiddleCategory = selectedCategory): Int {
        return if (category == EmojiRiddleCategory.ALL) {
            allRiddles.size
        } else {
            allRiddles.count { it.category == category }
        }
    }

    fun getCategorySolvedCount(category: EmojiRiddleCategory = selectedCategory): Int {
        return if (category == EmojiRiddleCategory.ALL) {
            allRiddles.count { it.id in solvedRiddleIds }
        } else {
            allRiddles.count { it.category == category && it.id in solvedRiddleIds }
        }
    }

    /**
     * 進入開局準備與次選單大廳（絕不突襲直接開局或偷跑計時）
     */
    fun enterLobby(
        mode: EmojiRiddlePlayMode = playMode,
        selectedDuration: EmojiRiddleDuration = duration,
        category: EmojiRiddleCategory = selectedCategory,
        difficultyFilter: GameDifficulty? = questionDifficultyFilter
    ) {
        playMode = mode
        duration = selectedDuration
        selectedCategory = category
        questionDifficultyFilter = difficultyFilter
        currentRiddle = null
        answerSlots = emptyList()
        keycaps = emptyList()
        isWrongAnswerTriggered = false
        status = EmojiRiddleStatus.LOBBY
    }

    /**
     * 於準備大廳內自由切換主題、遊戲模式與挑戰時長
     */
    fun updateLobbyConfig(
        mode: EmojiRiddlePlayMode = playMode,
        selectedDuration: EmojiRiddleDuration = duration,
        category: EmojiRiddleCategory = selectedCategory
    ) {
        playMode = mode
        duration = selectedDuration
        selectedCategory = category
    }

    fun startSession(
        mode: EmojiRiddlePlayMode = playMode,
        selectedDuration: EmojiRiddleDuration = duration,
        category: EmojiRiddleCategory = selectedCategory,
        difficultyFilter: GameDifficulty? = questionDifficultyFilter
    ) {
        playMode = mode
        duration = selectedDuration
        selectedCategory = category
        questionDifficultyFilter = difficultyFilter

        score = 0
        combo = 0
        maxCombo = 0
        solvedCountInRound = 0
        wrongAttemptsInRound = 0
        lastEarnedPoints = 0
        isWrongAnswerTriggered = false
        revealToolCount = INITIAL_FREE_REVEAL_COUNT
        mistToolCount = INITIAL_FREE_MIST_COUNT
        skipToolCount = INITIAL_FREE_SKIP_COUNT
        usedInCurrentSessionIds.clear()
        roundHistory.clear()

        status = EmojiRiddleStatus.PLAYING
        loadNextRiddle()
    }

    fun changeCategoryInEndless(newCategory: EmojiRiddleCategory) {
        selectedCategory = newCategory
        if (status == EmojiRiddleStatus.PLAYING || status == EmojiRiddleStatus.SHOWING_EXPLANATION) {
            status = EmojiRiddleStatus.PLAYING
            loadNextRiddle()
        }
    }

    fun changeDifficultyFilter(newFilter: GameDifficulty?) {
        questionDifficultyFilter = newFilter
        if (status == EmojiRiddleStatus.PLAYING || status == EmojiRiddleStatus.SHOWING_EXPLANATION) {
            status = EmojiRiddleStatus.PLAYING
            loadNextRiddle()
        }
    }

    fun loadNextRiddle(): EmojiRiddleItem? {
        if (allRiddles.isEmpty()) return null
        isWrongAnswerTriggered = false

        val catFiltered = if (selectedCategory == EmojiRiddleCategory.ALL) {
            allRiddles
        } else {
            allRiddles.filter { it.category == selectedCategory }.ifEmpty { allRiddles }
        }

        val diffAndCatFiltered = questionDifficultyFilter?.let { diff ->
            catFiltered.filter { it.difficulty == diff }.ifEmpty { catFiltered }
        } ?: catFiltered

        // 優先挑「從未解過且本局未出過」的新題 -> 次選「本局未出過」 -> 最後全池隨機
        val freshCandidates = diffAndCatFiltered.filter {
            it.id !in solvedRiddleIds && it.id !in usedInCurrentSessionIds
        }
        val pool = when {
            freshCandidates.isNotEmpty() -> freshCandidates
            else -> {
                val unseenThisSession = diffAndCatFiltered.filter { it.id !in usedInCurrentSessionIds }
                unseenThisSession.ifEmpty {
                    usedInCurrentSessionIds.clear()
                    diffAndCatFiltered
                }
            }
        }

        val chosen = pool[random.nextInt(pool.size)]
        usedInCurrentSessionIds.add(chosen.id)
        currentRiddle = chosen
        setupBoardForRiddle(chosen)
        status = EmojiRiddleStatus.PLAYING
        return chosen
    }

    private fun setupBoardForRiddle(riddle: EmojiRiddleItem) {
        val ansLen = riddle.answer.length
        answerSlots = List(ansLen) { idx -> AnswerSlot(slotIndex = idx) }

        // 強制至少 3 個 Row（6 欄 × 3 列 = 18 格；長題目 6~8 字為 6 欄 × 4 列 = 24 格）
        val targetKeycapCount = if (ansLen <= 5) 18 else 24

        val chars = ArrayList<Char>(targetKeycapCount)
        for (c in riddle.answer) {
            chars.add(c)
        }

        val answerUniqueSet = riddle.answer.toSet()

        // 智慧干擾字選取：優先挑選同分類、相近難度與字數的詞彙用字，在中／高級大幅強化錯誤引導迷惑性
        val sameCatRiddles = allRiddles.filter {
            it.category == riddle.category && it.id != riddle.id
        }
        val similarDifficultyChars = sameCatRiddles
            .filter { it.difficulty == riddle.difficulty || kotlin.math.abs(it.answer.length - ansLen) <= 1 }
            .shuffled(random)
            .take(16)
            .flatMap { it.answer.toList() }
            .distinct()
            .filter { it !in answerUniqueSet }

        val catChars = (categoryCharPools[riddle.category] ?: distractorPool)
            .filter { it !in answerUniqueSet }
            .shuffled(random)

        val globalChars = distractorPool
            .filter { it !in answerUniqueSet }
            .shuffled(random)

        val candidateDistractors = LinkedHashSet<Char>(targetKeycapCount * 2).apply {
            // 中高級優先大量混入同主題近詞干擾字，初級則適度混入同類字
            val prioritizedCount = when (riddle.difficulty) {
                GameDifficulty.BEGINNER -> 6
                GameDifficulty.INTERMEDIATE -> 12
                else -> 18
            }
            addAll(similarDifficultyChars.take(prioritizedCount))
            addAll(catChars)
            addAll(globalChars)
        }.toList()

        if (candidateDistractors.isNotEmpty()) {
            var idx = 0
            while (chars.size < targetKeycapCount) {
                chars.add(candidateDistractors[idx % candidateDistractors.size])
                idx++
            }
        } else {
            val fallbackChars = "天地人山水風火龍虎金玉花月星雲心手口目日月春夏秋冬東西南北大小多少好美樂福".filter { it !in answerUniqueSet }
            var idx = 0
            while (chars.size < targetKeycapCount) {
                chars.add(fallbackChars[idx % fallbackChars.length])
                idx++
            }
        }

        chars.shuffle(random)
        keycaps = chars.mapIndexed { index, c -> KeycapTile(index = index, char = c) }
    }

    /**
     * 點擊選字盤上的 3D 玉石字塊 -> 填入第一個空白答案槽
     * @return Pair<是否成功填入, 是否剛達成答對>
     */
    fun onKeycapTapped(keycapIndex: Int): Pair<Boolean, Boolean> {
        if (status != EmojiRiddleStatus.PLAYING) return false to false
        val tile = keycaps.getOrNull(keycapIndex) ?: return false to false
        if (tile.isUsedInSlot || tile.isEliminatedByMistTool) return false to false

        val firstEmptySlotIdx = answerSlots.indexOfFirst { it.char == null }
        if (firstEmptySlotIdx == -1) return false to false

        isWrongAnswerTriggered = false
        answerSlots = answerSlots.mapIndexed { idx, slot ->
            if (idx == firstEmptySlotIdx) {
                slot.copy(char = tile.char, sourceKeycapIndex = keycapIndex)
            } else {
                slot
            }
        }
        keycaps = keycaps.mapIndexed { idx, k ->
            if (idx == keycapIndex) k.copy(isUsedInSlot = true) else k
        }

        return checkIfSlotsCompleted()
    }

    /**
     * 點擊答案槽中已填入的字塊 -> 退回選字盤
     */
    fun onAnswerSlotTapped(slotIndex: Int): Boolean {
        if (status != EmojiRiddleStatus.PLAYING) return false
        val slot = answerSlots.getOrNull(slotIndex) ?: return false
        if (slot.char == null || slot.isLockedHint) return false

        val srcIdx = slot.sourceKeycapIndex
        isWrongAnswerTriggered = false
        answerSlots = answerSlots.mapIndexed { idx, s ->
            if (idx == slotIndex) s.copy(char = null, sourceKeycapIndex = null) else s
        }
        if (srcIdx != null) {
            keycaps = keycaps.mapIndexed { idx, k ->
                if (idx == srcIdx) k.copy(isUsedInSlot = false) else k
            }
        }
        return true
    }

    /**
     * 一鍵清空所有未鎖定的已填答案字塊（方便填錯後快速重選）
     */
    fun clearUnlockedSlots(): Boolean {
        if (status != EmojiRiddleStatus.PLAYING) return false
        val unlockedFilled = answerSlots.filter { it.char != null && !it.isLockedHint }
        if (unlockedFilled.isEmpty()) return false

        val freedKeycaps = unlockedFilled.mapNotNull { it.sourceKeycapIndex }.toSet()
        isWrongAnswerTriggered = false
        answerSlots = answerSlots.map { slot ->
            if (!slot.isLockedHint) slot.copy(char = null, sourceKeycapIndex = null) else slot
        }
        keycaps = keycaps.map { k ->
            if (k.index in freedKeycaps) k.copy(isUsedInSlot = false) else k
        }
        return true
    }

    private fun checkIfSlotsCompleted(): Pair<Boolean, Boolean> {
        val riddle = currentRiddle ?: return true to false
        if (answerSlots.any { it.char == null }) {
            return true to false
        }

        val playerAnswer = answerSlots.mapNotNull { it.char }.joinToString("")
        return if (playerAnswer == riddle.answer) {
            combo += 1
            if (combo > maxCombo) maxCombo = combo
            val comboBonus = ((combo - 1).coerceAtMost(10)) * 25
            val earned = riddle.basePoints + comboBonus
            lastEarnedPoints = earned
            score += earned
            solvedCountInRound += 1
            solvedRiddleIds.add(riddle.id)
            roundHistory.add(SolvedRiddleHistoryItem(riddle = riddle, wasSkipped = false, earnedPoints = earned))

            if (playMode == EmojiRiddlePlayMode.ENDLESS_STAGE) {
                status = EmojiRiddleStatus.SHOWING_EXPLANATION
            } else {
                loadNextRiddle()
            }
            true to true
        } else {
            combo = 0
            wrongAttemptsInRound += 1
            isWrongAnswerTriggered = true
            true to false
        }
    }

    /**
     * 無限闖關模式下看完「腦洞妙解」點擊「下一題」
     */
    fun proceedAfterExplanation() {
        if (status == EmojiRiddleStatus.SHOWING_EXPLANATION) {
            loadNextRiddle()
        }
    }

    /**
     * 道具 1：💡 靈光一字（直接鎖定填入 1 個正確字）
     * @return Pair<是否成功使用道具, 是否因此直接完成過關>
     */
    fun useRevealCharTool(): Pair<Boolean, Boolean> {
        if (status != EmojiRiddleStatus.PLAYING || revealToolCount <= 0) return false to false
        val riddle = currentRiddle ?: return false to false

        // 找第一個空的或填錯的未鎖定槽位
        val targetSlotIdx = answerSlots.indexOfFirst { slot ->
            !slot.isLockedHint && slot.char != riddle.answer[slot.slotIndex]
        }
        if (targetSlotIdx == -1) return false to false

        val correctChar = riddle.answer[targetSlotIdx]
        val existingSlot = answerSlots[targetSlotIdx]

        // 先把該格原本誤填的字塊退回選字盤
        val tempFreedIdx = existingSlot.sourceKeycapIndex
        var updatedKeycaps = if (tempFreedIdx != null) {
            keycaps.map { if (it.index == tempFreedIdx) it.copy(isUsedInSlot = false) else it }
        } else {
            keycaps
        }

        // 從未使用的按鍵中找一顆等於 correctChar 的按鍵；若已被玩家誤放在別格則從別格拔過來
        var matchKeycapIdx = updatedKeycaps.indexOfFirst { !it.isUsedInSlot && !it.isEliminatedByMistTool && it.char == correctChar }
        var updatedSlots = answerSlots.toMutableList()

        if (matchKeycapIdx == -1) {
            val misplacedSlotIdx = updatedSlots.indexOfFirst {
                it.slotIndex != targetSlotIdx && !it.isLockedHint && it.char == correctChar
            }
            if (misplacedSlotIdx != -1) {
                matchKeycapIdx = updatedSlots[misplacedSlotIdx].sourceKeycapIndex ?: -1
                updatedSlots[misplacedSlotIdx] = updatedSlots[misplacedSlotIdx].copy(char = null, sourceKeycapIndex = null)
            }
        }

        if (matchKeycapIdx != -1) {
            updatedKeycaps = updatedKeycaps.map {
                if (it.index == matchKeycapIdx) it.copy(isUsedInSlot = true, isEliminatedByMistTool = false) else it
            }
        }

        updatedSlots[targetSlotIdx] = AnswerSlot(
            slotIndex = targetSlotIdx,
            char = correctChar,
            sourceKeycapIndex = if (matchKeycapIdx != -1) matchKeycapIdx else null,
            isLockedHint = true
        )

        revealToolCount -= 1
        isWrongAnswerTriggered = false
        keycaps = updatedKeycaps
        answerSlots = updatedSlots

        val (_, solved) = checkIfSlotsCompleted()
        return true to solved
    }

    /**
     * 道具 2：🧹 掃除迷霧（炸飛選字盤上最多 4 個不屬於答案的干擾假字）
     */
    fun useClearMistTool(): Boolean {
        if (status != EmojiRiddleStatus.PLAYING || mistToolCount <= 0) return false
        val riddle = currentRiddle ?: return false

        // 計算答案中每個字所需的總數量，保留足夠數量的正確字塊不被炸掉
        val neededCounts = mutableMapOf<Char, Int>()
        for (c in riddle.answer) {
            neededCounts[c] = (neededCounts[c] ?: 0) + 1
        }
        // 先扣除已在鎖定或已使用槽位中的正確字
        val protectedKeycapIndices = mutableSetOf<Int>()
        for (k in keycaps) {
            val rem = neededCounts[k.char] ?: 0
            if (rem > 0 && !k.isEliminatedByMistTool) {
                protectedKeycapIndices.add(k.index)
                neededCounts[k.char] = rem - 1
            }
        }

        val removableCandidates = keycaps.filter {
            !it.isUsedInSlot && !it.isEliminatedByMistTool && it.index !in protectedKeycapIndices
        }
        if (removableCandidates.isEmpty()) return false

        val toEliminate = removableCandidates.shuffled(random).take(MIST_ELIMINATE_COUNT).map { it.index }.toSet()
        mistToolCount -= 1
        keycaps = keycaps.map { k ->
            if (k.index in toEliminate) k.copy(isEliminatedByMistTool = true) else k
        }
        return true
    }

    /**
     * 道具 3：⏭️ 換一題（不中斷連勝節奏直接換下一題；限時模式會寫入回顧清單方便局末看解答）
     */
    fun useSkipTool(): Boolean {
        if (status != EmojiRiddleStatus.PLAYING || skipToolCount <= 0) return false
        val prev = currentRiddle
        skipToolCount -= 1
        if (prev != null && playMode == EmojiRiddlePlayMode.TIMED_CHALLENGE) {
            roundHistory.add(SolvedRiddleHistoryItem(riddle = prev, wasSkipped = true, earnedPoints = 0))
        }
        loadNextRiddle()
        return true
    }

    fun addToolCountFromAd(tool: EmojiRiddleTool, bonus: Int = AD_REWARD_TOOL_BONUS) {
        when (tool) {
            EmojiRiddleTool.REVEAL_CHAR -> revealToolCount += bonus
            EmojiRiddleTool.CLEAR_MIST -> mistToolCount += bonus
            EmojiRiddleTool.SKIP_RIDDLE -> skipToolCount += bonus
        }
    }

    /**
     * 限時衝榜模式下切出視窗（ON_PAUSE）自動觸發防偷看暫停遮罩
     */
    fun pauseForWindowSwitch(): Boolean {
        if (playMode == EmojiRiddlePlayMode.TIMED_CHALLENGE && status == EmojiRiddleStatus.PLAYING) {
            status = EmojiRiddleStatus.PAUSED_WINDOW
            return true
        }
        return false
    }

    fun resumeFromWindowPause() {
        if (status == EmojiRiddleStatus.PAUSED_WINDOW) {
            status = EmojiRiddleStatus.PLAYING
        }
    }

    /**
     * 時間到或玩家在無限闖關主動點擊階段結算
     */
    fun finishSession() {
        if (playMode == EmojiRiddlePlayMode.TIMED_CHALLENGE) {
            currentRiddle?.let { active ->
                if (roundHistory.none { it.riddle.id == active.id }) {
                    roundHistory.add(SolvedRiddleHistoryItem(riddle = active, wasSkipped = true, earnedPoints = 0))
                }
            }
        }
        status = EmojiRiddleStatus.COMPLETED
    }
}
