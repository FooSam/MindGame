package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * 安全載入離線預製 PBR 材質貼圖 (WebP)，於預覽或無資源測試環境自動平滑降級回傳 null。
 */
@Composable
fun rememberGameTextureBitmap(@DrawableRes resId: Int): ImageBitmap? {
    val context = LocalContext.current
    return remember(resId, context) {
        try {
            ImageBitmap.imageResource(context.resources, resId)
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * 將 PBR 材質貼圖以高品質濾波平鋪/填滿繪製於 DrawScope 畫布。
 */
fun DrawScope.drawPbrTextureBackdrop(
    texture: ImageBitmap?,
    alpha: Float = 0.85f
) {
    if (texture == null || size.width <= 0f || size.height <= 0f) return
    drawImage(
        image = texture,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(texture.width, texture.height),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
        alpha = alpha.coerceIn(0f, 1f),
        filterQuality = FilterQuality.Medium
    )
}

private const val AGSL_BLADE_SHIMMER_SRC = """
    uniform shader inputShader;
    uniform float2 resolution;
    uniform float time;
    uniform float intensity;

    half4 main(float2 fragCoord) {
        half4 base = inputShader.eval(fragCoord);
        float2 uv = fragCoord / max(resolution, float2(1.0, 1.0));
        float wave = sin((uv.x * 3.2 - uv.y * 2.1) + time * 1.4) * 0.5 + 0.5;
        float glow = smoothstep(0.68, 1.0, wave) * intensity;
        half3 tinted = base.rgb + half3(glow * 0.95, glow * 0.85, glow * 0.55);
        return half4(clamp(tinted, half3(0.0), half3(1.0)), base.a);
    }
"""

/**
 * Android 13+ (API 33+) 原生 GPU 著色器 AGSL RuntimeShader 動態流光效應。
 * Android 12 以下裝置自動零負擔跳過，確保 100% 相容與高幀率。
 */
fun Modifier.agslAmbientShimmer(
    timeSeconds: Float,
    intensity: Float = 0.08f
): Modifier = composed {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember {
            try {
                RuntimeShader(AGSL_BLADE_SHIMMER_SRC)
            } catch (_: Throwable) {
                null
            }
        }
        if (shader != null) {
            this.graphicsLayer {
                if (size.width > 0f && size.height > 0f) {
                    shader.setFloatUniform("resolution", size.width, size.height)
                    shader.setFloatUniform("time", timeSeconds)
                    shader.setFloatUniform("intensity", intensity)
                    renderEffect = RenderEffect
                        .createRuntimeShaderEffect(shader, "inputShader")
                        .asComposeRenderEffect()
                }
            }
        } else {
            this
        }
    } else {
        this
    }
}
