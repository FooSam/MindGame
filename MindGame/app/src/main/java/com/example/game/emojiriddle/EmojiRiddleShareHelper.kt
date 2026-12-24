package com.example.game.emojiriddle

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.data.model.AppLanguage
import java.io.File
import java.io.FileOutputStream

/**
 * 免儲存權限自動繪製當前《Emoji 腦洞大猜謎》高畫質 3D 題目求助圖卡，
 * 並透過 Android 官方 FileProvider 安全喚起 LINE / 系統分享向親友求助！
 */
object EmojiRiddleShareHelper {

    private const val LINE_PACKAGE = "jp.naver.line.android"

    fun shareCurrentRiddleToFriends(
        context: Context,
        riddle: EmojiRiddleItem,
        slots: List<AnswerSlot>,
        keycaps: List<KeycapTile>,
        language: AppLanguage
    ) {
        try {
            val bitmap = renderRiddleShareCardBitmap(context, riddle, slots, keycaps)
            val shareDir = File(context.cacheDir, "shared_riddles").apply { mkdirs() }
            val imageFile = File(shareDir, "emoji_riddle_help.png")
            FileOutputStream(imageFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmap.recycle()

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )

            val sharePrompt = when (language) {
                AppLanguage.TRADITIONAL_CHINESE ->
                    "🤔 腦洞急診室！幫我想想這題《Emoji 腦洞大猜謎》是什麼？（提示：${riddle.hintTag}，共 ${riddle.answer.length} 個字）"
                AppLanguage.ENGLISH ->
                    "🤔 Can you help me solve this Chinese Emoji Brain Riddle? (${riddle.emojis.joinToString(" + ")} -> ${riddle.answer.length} characters)"
                AppLanguage.JAPANESE ->
                    "🤔 この『絵文字ひらめき謎解き』わかる人いますか？（${riddle.emojis.joinToString(" + ")} → ${riddle.answer.length}文字）"
                AppLanguage.KOREAN ->
                    "🤔 이 『이모지 뇌동 퀴즈』 정답 아시는 분 도와주세요! (${riddle.emojis.joinToString(" + ")} → ${riddle.answer.length}글자)"
            }

            val baseIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_TEXT, sharePrompt)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(baseIntent, sharePrompt).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
        }
    }

    private fun renderRiddleShareCardBitmap(
        context: Context,
        riddle: EmojiRiddleItem,
        slots: List<AnswerSlot>,
        keycaps: List<KeycapTile>
    ): Bitmap {
        val width = 1080
        val height = 1180
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. 深邃皇家靛紫漸層底板
        paint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            intArrayOf(0xFF141036.toInt(), 0xFF231955.toInt(), 0xFF0F172A.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        // 外框鎏金飾線
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 5f
        paint.color = 0x66FFD54F
        canvas.drawRoundRect(RectF(28f, 28f, width - 28f, height - 28f), 40f, 40f, paint)
        paint.style = Paint.Style.FILL

        // 2. 頂部標題與分類徽章
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        paint.color = 0xFFFFD54F.toInt()
        paint.textSize = 50f
        canvas.drawText("《Emoji 腦洞大猜謎》親友求助卡", width / 2f, 112f, paint)

        paint.color = 0xFFE2E8F0.toInt()
        paint.textSize = 32f
        canvas.drawText("線索：${riddle.hintTag}  •  共 ${riddle.answer.length} 個字，幫我猜猜看！", width / 2f, 170f, paint)

        // 3. 中央 3D Emoji 燈箱舞台
        val stageRect = RectF(64f, 210f, width - 64f, 540f)
        paint.color = 0xFF0B1026.toInt()
        canvas.drawRoundRect(stageRect, 36f, 36f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.5f
        paint.color = 0x9938BDF8.toInt()
        canvas.drawRoundRect(stageRect, 36f, 36f, paint)
        paint.style = Paint.Style.FILL

        val count = riddle.emojiSlugs.size.coerceAtLeast(1)
        val tileSize = when {
            count <= 3 -> 170
            count == 4 -> 146
            else -> 122
        }
        val gap = 36
        val totalEmojiWidth = count * tileSize + (count - 1) * gap
        val startX = (width - totalEmojiWidth) / 2
        val centerY = ((stageRect.top + stageRect.bottom) / 2f).toInt()

        for (i in riddle.emojiSlugs.indices) {
            val left = startX + i * (tileSize + gap)
            val top = centerY - tileSize / 2
            val tileRect = RectF(left.toFloat(), top.toFloat(), (left + tileSize).toFloat(), (top + tileSize).toFloat())

            // 3D 水晶台座
            paint.color = 0x33FFFFFF
            canvas.drawRoundRect(tileRect, 28f, 28f, paint)

            val iconBmp = load3DEmojiBitmapFromAssets(context, riddle.emojiSlugs[i])
            if (iconBmp != null) {
                val pad = (tileSize * 0.13f).toInt()
                val dst = Rect(left + pad, top + pad, left + tileSize - pad, top + tileSize - pad)
                canvas.drawBitmap(iconBmp, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                iconBmp.recycle()
            } else {
                paint.color = 0xFFFFFFFF.toInt()
                paint.textSize = tileSize * 0.56f
                canvas.drawText(riddle.emojis.getOrElse(i) { "❓" }, tileRect.centerX(), tileRect.centerY() + tileSize * 0.2f, paint)
            }

            if (i < count - 1) {
                paint.color = 0xFFFFD54F.toInt()
                paint.textSize = 36f
                canvas.drawText("+", left + tileSize + gap / 2f, centerY + 13f, paint)
            }
        }

        // 4. 答案凹槽區（顯示已鎖定提示字或問號）
        val ansLen = slots.size.coerceAtLeast(2)
        val slotSize = if (ansLen <= 5) 110f else 88f
        val slotGap = 18f
        val totalSlotW = ansLen * slotSize + (ansLen - 1) * slotGap
        var slotStartX = (width - totalSlotW) / 2f
        val slotTop = 585f

        for (slot in slots) {
            val sr = RectF(slotStartX, slotTop, slotStartX + slotSize, slotTop + slotSize)
            paint.color = if (slot.isLockedHint) 0xFF422006.toInt() else 0xFF1E293B.toInt()
            canvas.drawRoundRect(sr, 22f, 22f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3.5f
            paint.color = 0xFFFFD54F.toInt()
            canvas.drawRoundRect(sr, 22f, 22f, paint)
            paint.style = Paint.Style.FILL

            val displayCh = if (slot.isLockedHint && slot.char != null) slot.char.toString() else "？"
            paint.color = if (slot.isLockedHint) 0xFFFFD54F.toInt() else 0x9994A3B8.toInt()
            paint.textSize = slotSize * 0.50f
            canvas.drawText(displayCh, sr.centerX(), sr.centerY() + slotSize * 0.18f, paint)
            slotStartX += slotSize + slotGap
        }

        // 5. 下方候選字塊池（讓 LINE 好友能看著選字盤一起湊答案！）
        paint.color = 0xFF94A3B8.toInt()
        paint.textSize = 28f
        canvas.drawText("▼ 從下方字塊中拼出正確答案 ▼", width / 2f, 758f, paint)

        val activeKeycaps = keycaps.filter { !it.isEliminatedByMistTool }
        val cols = 6
        val keyW = 122f
        val keyH = 98f
        val keyGap = 18f
        val gridW = cols * keyW + (cols - 1) * keyGap
        val gridStartX = (width - gridW) / 2f
        val gridStartY = 790f

        activeKeycaps.forEachIndexed { idx, tile ->
            val r = idx / cols
            val c = idx % cols
            val kx = gridStartX + c * (keyW + keyGap)
            val ky = gridStartY + r * (keyH + keyGap)
            // 玉石鍵帽厚度底影
            paint.color = 0xFF94A3B8.toInt()
            canvas.drawRoundRect(RectF(kx, ky + 7f, kx + keyW, ky + keyH + 7f), 20f, 20f, paint)
            // 玉石鍵帽頂面
            paint.color = 0xFFF8FAFC.toInt()
            val kr = RectF(kx, ky, kx + keyW, ky + keyH)
            canvas.drawRoundRect(kr, 20f, 20f, paint)
            paint.color = 0xFF0F172A.toInt()
            paint.textSize = 46f
            canvas.drawText(tile.char.toString(), kr.centerX(), kr.centerY() + 17f, paint)
        }

        return bmp
    }

    private fun load3DEmojiBitmapFromAssets(context: Context, slug: String): Bitmap? {
        return try {
            context.assets.open("emoji3d/$slug.webp").use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (_: Exception) {
            null
        }
    }
}
