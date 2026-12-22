package com.triack.app.core.designsystem.components

import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import com.triack.app.core.designsystem.theme.LocalReducedMotion
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class PosterAmbientPalette(
    val dominant: Color = TriackColors.ChampagneAmber,
    val vibrant: Color = TriackColors.SilverMist,
    val muted: Color = TriackColors.ElevatedSurface,
)

object PosterPaletteExtractor {
    private val cache = LruCache<String, PosterAmbientPalette>(48)

    suspend fun extract(
        cacheKey: String,
        sourceBitmap: Bitmap,
    ): PosterAmbientPalette {
        cache.get(cacheKey)?.let { return it }

        return withContext(Dispatchers.Default) {
            val readableBitmap = if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                sourceBitmap.config == Bitmap.Config.HARDWARE
            ) {
                sourceBitmap.copy(Bitmap.Config.ARGB_8888, false) ?: sourceBitmap
            } else {
                sourceBitmap
            }

            val palette = Palette.from(readableBitmap)
                .maximumColorCount(16)
                .generate()

            val dominantRgb = palette.getVibrantColor(
                palette.getDominantColor(0xFFE8C57B.toInt()),
            )
            val secondaryRgb = palette.getLightVibrantColor(
                palette.getMutedColor(0xFFB7BEC9.toInt()),
            )
            val mutedRgb = palette.getDarkMutedColor(0xFF14141C.toInt())

            PosterAmbientPalette(
                dominant = Color(dominantRgb),
                vibrant = Color(secondaryRgb),
                muted = Color(mutedRgb),
            ).also { extracted ->
                cache.put(cacheKey, extracted)
            }
        }
    }
}

@Composable
fun AmbientPosterGlow(
    palette: PosterAmbientPalette,
    modifier: Modifier = Modifier,
    intensity: Float = 0.30f,
) {
    val reducedMotion = LocalReducedMotion.current
    val primaryGlow by animateColorAsState(
        targetValue = palette.dominant,
        animationSpec = if (reducedMotion) snap() else TriackMotion.smoothSettleSpring(),
        label = "ambientPrimaryGlow",
    )
    val secondaryGlow by animateColorAsState(
        targetValue = palette.vibrant,
        animationSpec = if (reducedMotion) snap() else TriackMotion.smoothSettleSpring(),
        label = "ambientSecondaryGlow",
    )

    Canvas(modifier = modifier) {
        val primaryCenter = Offset(x = size.width * 0.5f, y = size.height * 0.32f)
        val radius = maxOf(size.width, size.height) * 0.85f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryGlow.copy(alpha = intensity),
                    secondaryGlow.copy(alpha = intensity * 0.42f),
                    Color.Transparent,
                ),
                center = primaryCenter,
                radius = radius.coerceAtLeast(1f),
            ),
        )
    }
}
