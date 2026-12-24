package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private object Fluent3DEmojiCache {
    private val cache = LruCache<String, ImageBitmap>(320)

    fun getOrLoad(context: Context, slug: String): ImageBitmap? {
        if (slug.isBlank()) return null
        cache.get(slug)?.let { return it }
        return try {
            context.assets.open("emoji3d/$slug.webp").use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()?.also { bmp ->
                    cache.put(slug, bmp)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * 載入並繪製 Microsoft Fluent Emoji 3D 真立體透明 WebP 圖素（附 LruCache 零延遲快取與 3D 琉璃晶球無縫保底）
 */
@Composable
fun Fluent3DEmojiIcon(
    slug: String,
    fallbackEmoji: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap = remember(slug, context) {
        Fluent3DEmojiCache.getOrLoad(context, slug)
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = fallbackEmoji,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High
            )
        } else {
            // 無資源測試環境下之 3D 琉璃高光晶球保底
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.35f),
                                Color(0xFF38BDF8).copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = fallbackEmoji,
                    fontSize = (size.value * 0.62f).sp
                )
            }
        }
    }
}
