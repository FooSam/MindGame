package com.example.ui.screens.emojiriddle

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.audio.SoundManager
import com.example.data.model.AppLanguage
import com.example.data.model.Localization
import com.example.game.emojiriddle.EmojiRiddleDuration
import com.example.game.emojiriddle.EmojiRiddleItem
import com.example.game.emojiriddle.EmojiRiddlePlayMode
import com.example.game.emojiriddle.EmojiRiddleTool
import com.example.game.emojiriddle.SolvedRiddleHistoryItem
import com.example.ui.components.Fluent3DEmojiIcon
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

private val ObsidianPanelBg = Color(0xFF0F172A)
private val ObsidianCardBg = Color(0xFF1E293B)
private val RoyalAmber = Color(0xFFFFD54F)
private val CyberCyan = Color(0xFF38BDF8)
private val EmeraldGlow = Color(0xFF10B981)
private val VioletAccent = Color(0xFFA855F7)

/**
 * 1. 玩法任務簡報彈窗 (Briefing Dialog)
 */
@Composable
fun EmojiRiddleBriefingDialog(
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .border(
                    width = 1.8.dp,
                    brush = Brush.linearGradient(listOf(RoyalAmber, CyberCyan, VioletAccent)),
                    shape = RoundedCornerShape(24.dp)
                ),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = ObsidianPanelBg)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Fluent3DEmojiIcon(slug = "1f914", fallbackEmoji = "🤔", size = 34.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = Localization.getString("emojiriddle_briefing_title", language),
                        style = MaterialTheme.typographySafeTitle(color = RoyalAmber)
                    )
                }

                if (language != AppLanguage.TRADITIONAL_CHINESE) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RoyalAmber.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = Localization.getString("emojiriddle_chinese_badge", language),
                            color = RoyalAmber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = Localization.getString("emojiriddle_briefing_desc", language),
                        color = Color(0xFFE2E8F0),
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 3 大腦洞道具圖解
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BriefingToolRow(
                        slug = "1f4a1",
                        emoji = "💡",
                        title = Localization.getString("emojiriddle_tool_reveal", language),
                        desc = Localization.getString("emojiriddle_tool_reveal_desc", language),
                        accent = RoyalAmber
                    )
                    BriefingToolRow(
                        slug = "1f9f9",
                        emoji = "🧹",
                        title = Localization.getString("emojiriddle_tool_mist", language),
                        desc = Localization.getString("emojiriddle_tool_mist_desc", language),
                        accent = CyberCyan
                    )
                    BriefingToolRow(
                        slug = "23ed",
                        emoji = "⏭️",
                        title = Localization.getString("emojiriddle_tool_skip", language),
                        desc = Localization.getString("emojiriddle_tool_skip_desc", language),
                        accent = EmeraldGlow
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                ) {
                    Text(
                        text = Localization.getString("confirm", language),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun BriefingToolRow(
    slug: String,
    emoji: String,
    title: String,
    desc: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianCardBg,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Fluent3DEmojiIcon(slug = slug, fallbackEmoji = emoji, size = 28.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(text = desc, color = Color(0xFFCBD5E1), fontSize = 11.5.sp)
            }
        }
    }
}

/**
 * 2. ✨ 腦洞妙解揭曉小卡 (無限闖關模式專屬)
 */
@Composable
fun EmojiRiddleExplanationDialog(
    riddle: EmojiRiddleItem,
    earnedPoints: Int,
    combo: Int,
    language: AppLanguage,
    onShareClick: () -> Unit,
    onNextClick: () -> Unit
) {
    Dialog(
        onDismissRequest = onNextClick,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(RoyalAmber, EmeraldGlow, CyberCyan)),
                    shape = RoundedCornerShape(26.dp)
                ),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = ObsidianPanelBg)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = Localization.getString("emojiriddle_explain_title", language),
                    color = RoyalAmber,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 分數與連擊獎勵膠囊
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldGlow.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "+$earnedPoints",
                            color = EmeraldGlow,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (combo >= 2) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFF5722).copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "🔥 COMBO x$combo",
                                color = Color(0xFFFFAB40),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3D Emoji 陳列
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    riddle.emojiSlugs.forEachIndexed { idx, slug ->
                        Fluent3DEmojiIcon(
                            slug = slug,
                            fallbackEmoji = riddle.emojis.getOrElse(idx) { "✨" },
                            size = 44.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 燙金大字答案銘牌
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF422006).copy(alpha = 0.65f),
                    modifier = Modifier.border(1.2.dp, RoyalAmber.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                ) {
                    Text(
                        text = riddle.answer,
                        color = RoyalAmber,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 3.sp,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 幽默腦洞解析
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = riddle.explanation,
                        color = Color(0xFFE2E8F0),
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onShareClick,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = EmeraldGlow,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Button(
                        onClick = onNextClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow)
                    ) {
                        Text(
                            text = Localization.getString("emojiriddle_next_question", language),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * 3. ⏸ 限時衝榜視窗切換防偷看暫停遮罩
 */
@Composable
fun EmojiRiddleWindowPauseDialog(
    language: AppLanguage,
    onResumeClick: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .border(1.8.dp, CyberCyan, RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = ObsidianPanelBg)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Fluent3DEmojiIcon(slug = "23f8", fallbackEmoji = "⏸️", size = 54.dp)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = Localization.getString("emojiriddle_pause_title", language),
                    color = RoyalAmber,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = Localization.getString("emojiriddle_pause_desc", language),
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onResumeClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan)
                ) {
                    Text(
                        text = Localization.getString("emojiriddle_resume_btn", language),
                        color = Color(0xFF0F172A),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

/**
 * 4. 🎬 看獎勵廣告補充道具彈窗
 */
@Composable
fun EmojiRiddleRewardAdDialog(
    tool: EmojiRiddleTool,
    language: AppLanguage,
    onWatchAd: () -> Unit,
    onDismiss: () -> Unit
) {
    val (slug, emoji) = when (tool) {
        EmojiRiddleTool.REVEAL_CHAR -> "1f4a1" to "💡"
        EmojiRiddleTool.CLEAR_MIST -> "1f9f9" to "🧹"
        EmojiRiddleTool.SKIP_RIDDLE -> "23ed" to "⏭️"
    }
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.8.dp, RoyalAmber, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = ObsidianPanelBg)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Fluent3DEmojiIcon(slug = slug, fallbackEmoji = emoji, size = 50.dp)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${Localization.getString("emojiriddle_reward_ad_title", language)}：${Localization.getString(tool.titleKey, language)}",
                    color = RoyalAmber,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = Localization.getString("emojiriddle_reward_ad_desc", language),
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(text = Localization.getString("cancel", language), color = Color(0xFFCBD5E1))
                    }
                    Button(
                        onClick = onWatchAd,
                        modifier = Modifier.weight(1.3f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFF0F172A), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = Localization.getString("watch_ad_button", language),
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * 5. 🏆 次世代成就 3 星結算面板 ＋ 📖 本局題目妙解回顧清單
 */
@Composable
fun EmojiRiddleVictoryDialog(
    mode: EmojiRiddlePlayMode,
    duration: EmojiRiddleDuration,
    score: Int,
    stars: Int,
    solvedCount: Int,
    maxCombo: Int,
    history: List<SolvedRiddleHistoryItem>,
    language: AppLanguage,
    onPlayAgain: () -> Unit,
    onLeaderboardClick: () -> Unit,
    onBackToMenu: () -> Unit
) {
    // 動態逐星點亮音效與動畫
    var revealedStars by remember { mutableIntStateOf(0) }
    LaunchedEffect(stars) {
        revealedStars = 0
        for (i in 1..stars.coerceIn(1, 3)) {
            delay(220)
            revealedStars = i
            SoundManager.playComboChime(i + 2)
        }
    }

    val rankTitleKey = when (stars) {
        3 -> "emojiriddle_rank_3star"
        2 -> "emojiriddle_rank_2star"
        else -> "emojiriddle_rank_1star"
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(RoyalAmber, CyberCyan, VioletAccent)),
                    shape = RoundedCornerShape(26.dp)
                ),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = ObsidianPanelBg)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = Localization.getString("emojiriddle_victory_title", language),
                    color = RoyalAmber,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 3 顆 3D 炫金星章
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (idx in 1..3) {
                        val isLit = idx <= revealedStars
                        val starScale by animateFloatAsState(
                            targetValue = if (isLit) 1.0f else 0.78f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "StarScale$idx"
                        )
                        Gold3DStarBadge(
                            isLit = isLit,
                            modifier = Modifier
                                .size(if (idx == 2) 54.dp else 44.dp)
                                .scale(starScale)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = RoyalAmber.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = Localization.getString(rankTitleKey, language),
                        color = RoyalAmber,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 燙金總分大銘牌 + 數據膠囊
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, RoyalAmber.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (mode == EmojiRiddlePlayMode.TIMED_CHALLENGE) {
                                    Localization.getString(
                                        when (duration) {
                                            EmojiRiddleDuration.THREE_MIN -> "emojiriddle_lb_3m"
                                            EmojiRiddleDuration.FIVE_MIN -> "emojiriddle_lb_5m"
                                            EmojiRiddleDuration.TEN_MIN -> "emojiriddle_lb_10m"
                                        },
                                        language
                                    )
                                } else {
                                    Localization.getString("score_label", language)
                                },
                                color = Color(0xFF94A3B8),
                                fontSize = 11.5.sp
                            )
                            Text(
                                text = "$score",
                                color = RoyalAmber,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 26.sp
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = Localization.getString("emojiriddle_solved_label", language),
                                color = Color(0xFF94A3B8),
                                fontSize = 11.5.sp
                            )
                            Text(
                                text = "$solvedCount",
                                color = EmeraldGlow,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 22.sp
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = Localization.getString("emojiriddle_combo_label", language),
                                color = Color(0xFF94A3B8),
                                fontSize = 11.5.sp
                            )
                            Text(
                                text = "x$maxCombo",
                                color = CyberCyan,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 22.sp
                            )
                        }
                    }
                }

                // 📖 本局題目妙解回顧清單（讓限時衝榜玩家在賽後盡情回味所有題目與解析！）
                if (history.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "${Localization.getString("emojiriddle_review_title", language)} (${history.size})",
                        color = CyberCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 210.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0B1120)),
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(history) { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianCardBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            item.riddle.emojiSlugs.forEachIndexed { idx, slug ->
                                                Fluent3DEmojiIcon(
                                                    slug = slug,
                                                    fallbackEmoji = item.riddle.emojis.getOrElse(idx) { "❓" },
                                                    size = 22.dp
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = item.riddle.answer,
                                                color = RoyalAmber,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 14.sp
                                            )
                                        }

                                        Text(
                                            text = if (item.wasSkipped) {
                                                Localization.getString("emojiriddle_skipped_tag", language)
                                            } else {
                                                "+${item.earnedPoints}"
                                            },
                                            color = if (item.wasSkipped) Color(0xFF94A3B8) else EmeraldGlow,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.riddle.explanation,
                                        color = Color(0xFFCBD5E1),
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(modifier = Modifier.height(12.dp))

                // 底部操作按鈕群
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onBackToMenu,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Home, contentDescription = null, tint = Color(0xFFE2E8F0), modifier = Modifier.size(18.dp))
                    }

                    OutlinedButton(
                        onClick = onLeaderboardClick,
                        modifier = Modifier
                            .weight(1.1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(imageVector = Icons.Default.EmojiEvents, contentDescription = null, tint = RoyalAmber, modifier = Modifier.size(18.dp))
                    }

                    Button(
                        onClick = onPlayAgain,
                        modifier = Modifier
                            .weight(1.6f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow)
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = Localization.getString("play_again", language),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Gold3DStarBadge(
    isLit: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.45f
        val innerR = outerR * 0.44f

        val starPath = Path().apply {
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) outerR else innerR
                val angle = Math.toRadians((i * 36.0) - 90.0)
                val x = cx + (r * cos(angle)).toFloat()
                val y = cy + (r * sin(angle)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }

        if (isLit) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66FFD54F), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = outerR * 1.25f
                ),
                radius = outerR * 1.25f,
                center = Offset(cx, cy)
            )
            drawPath(
                path = starPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFF59D), Color(0xFFFFB300), Color(0xFFF57F17)),
                    start = Offset(cx - outerR, cy - outerR),
                    end = Offset(cx + outerR, cy + outerR)
                ),
                style = Fill
            )
            drawPath(
                path = starPath,
                color = Color.White.copy(alpha = 0.85f),
                style = Stroke(width = 2.2f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = outerR * 0.11f,
                center = Offset(cx - outerR * 0.18f, cy - outerR * 0.22f)
            )
        } else {
            drawPath(
                path = starPath,
                color = Color(0xFF334155),
                style = Fill
            )
            drawPath(
                path = starPath,
                color = Color(0xFF475569),
                style = Stroke(width = 1.5f)
            )
        }
    }
}

private object MaterialTheme {
    fun typographySafeTitle(color: Color) = androidx.compose.ui.text.TextStyle(
        color = color,
        fontSize = 18.sp,
        fontWeight = FontWeight.ExtraBold
    )
}
