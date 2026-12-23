package com.triack.app.core.designsystem.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.triack.app.core.designsystem.theme.TriackColors
import com.triack.app.core.designsystem.theme.TriackShapes
import com.triack.app.core.designsystem.theme.TriackTypography
import com.triack.app.domain.model.MediaType

@Composable
fun EditorialPosterPlate(
    title: String,
    mediaType: MediaType,
    posterUrl: String?,
    modifier: Modifier = Modifier,
    releaseYear: Int? = null,
    creatorOrStudio: String? = null,
    progressFraction: Float? = null,
    progressColor: Color = TriackColors.ChampagneAmber,
    cornerRadius: Dp = TriackShapes.PosterCorner,
    compactFallback: Boolean = false,
    allowPaletteBitmapRead: Boolean = false,
    onBitmapReady: ((Bitmap) -> Unit)? = null,
) {
    val context = LocalContext.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius)
    var imageFailed by remember(posterUrl) { mutableStateOf(false) }
    val shouldLoadImage = !posterUrl.isNullOrBlank() && !imageFailed

    Box(
        modifier = modifier
            .clip(shape)
            .background(TriackColors.SurfaceLowest)
            .hairlineBorder(
                shape = shape,
                borderWidth = 0.75.dp,
                color = TriackColors.Hairline,
            ),
    ) {
        if (shouldLoadImage) {
            val request = remember(posterUrl, allowPaletteBitmapRead, context) {
                ImageRequest.Builder(context)
                    .data(posterUrl)
                    .allowHardware(!allowPaletteBitmapRead)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                onError = { imageFailed = true },
                onSuccess = { success ->
                    onBitmapReady?.invoke(success.result.image.toBitmap())
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            ArchivalFolioCover(
                title = title,
                mediaType = mediaType,
                releaseYear = releaseYear,
                creatorOrStudio = creatorOrStudio,
                compact = compactFallback,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (progressFraction != null && progressFraction > 0f) {
            val clamped = progressFraction.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.Black.copy(alpha = 0.65f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clamped)
                        .height(3.dp)
                        .background(progressColor),
                )
            }
        }
    }
}

@Composable
private fun ArchivalFolioCover(
    title: String,
    mediaType: MediaType,
    releaseYear: Int?,
    creatorOrStudio: String?,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val monogram = remember(title) {
        val words = title.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            words.isEmpty() -> "T"
            words.size == 1 -> words[0].take(2).uppercase()
            else -> "${words[0].first()}${words[1].first()}".uppercase()
        }
    }

    Box(
        modifier = modifier
            .drawWithCache {
                val frameInset = if (compact) 4.dp.toPx() else 7.dp.toPx()
                val hairlineStroke = Stroke(width = 0.75.dp.toPx())
                val subtleTopWash = Brush.verticalGradient(
                    colors = listOf(
                        TriackColors.InteractiveCard,
                        TriackColors.SurfaceLowest,
                    ),
                )
                onDrawBehind {
                    drawRect(subtleTopWash)
                    drawRect(
                        color = TriackColors.Hairline,
                        topLeft = Offset(frameInset, frameInset),
                        size = Size(
                            (size.width - frameInset * 2f).coerceAtLeast(1f),
                            (size.height - frameInset * 2f).coerceAtLeast(1f),
                        ),
                        style = hairlineStroke,
                    )
                }
            }
            .padding(if (compact) 7.dp else 12.dp),
    ) {
        if (compact) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = mediaType.displayName.take(3).uppercase(),
                    style = TriackTypography.NumericMeta.copy(fontSize = 9.sp, letterSpacing = 0.5.sp),
                    color = TriackColors.SubtleGraphite,
                    maxLines = 1,
                )
                Text(
                    text = monogram,
                    style = TriackTypography.EditorialPlateTitle.copy(
                        fontSize = 16.sp,
                        lineHeight = 18.sp,
                    ),
                    color = TriackColors.ObsidianPearl,
                    maxLines = 1,
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = listOfNotNull(
                        mediaType.displayName.uppercase(),
                        releaseYear?.toString(),
                    ).joinToString(" · "),
                    style = TriackTypography.MonoMeta.copy(
                        fontSize = 10.sp,
                        letterSpacing = 0.5.sp,
                    ),
                    color = TriackColors.MutedTitanium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(1.dp)
                            .background(TriackColors.ObsidianPearl.copy(alpha = 0.4f)),
                    )
                    Text(
                        text = monogram,
                        style = TriackTypography.EditorialPlateTitle.copy(
                            fontSize = 28.sp,
                            lineHeight = 32.sp,
                        ),
                        color = TriackColors.ObsidianPearl,
                        maxLines = 1,
                    )
                    if (!creatorOrStudio.isNullOrBlank()) {
                        Text(
                            text = creatorOrStudio,
                            style = TriackTypography.NumericMeta.copy(fontSize = 11.sp),
                            color = TriackColors.SubtleGraphite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TriackProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = TriackColors.ChampagneAmber,
    trackColor: Color = TriackColors.RaisedControl,
    strokeWidth: Dp = 2.dp,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Canvas(modifier = modifier) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(
            (size.width - strokePx).coerceAtLeast(1f),
            (size.height - strokePx).coerceAtLeast(1f),
        )
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx),
        )
        if (clamped > 0f) {
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = clamped * 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
    }
}
