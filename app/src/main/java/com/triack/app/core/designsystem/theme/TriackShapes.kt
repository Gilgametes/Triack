package com.triack.app.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.triack.app.domain.preferences.CardCornerStyle

@Immutable
data class TriackCustomShapes(
    val heroCorner: Dp = 20.dp,
    val cardCorner: Dp = 16.dp,
    val posterCorner: Dp = 8.dp,
    val controlCorner: Dp = 12.dp,
    val heroShape: RoundedCornerShape = RoundedCornerShape(heroCorner),
    val cardShape: RoundedCornerShape = RoundedCornerShape(cardCorner),
    val posterShape: RoundedCornerShape = RoundedCornerShape(posterCorner),
    val controlShape: RoundedCornerShape = RoundedCornerShape(controlCorner),
) {
    companion object {
        fun fromStyle(style: CardCornerStyle): TriackCustomShapes {
            val h = style.heroCornerDp.dp
            val c = style.cardCornerDp.dp
            val p = style.posterCornerDp.dp
            val k = style.controlCornerDp.dp
            return TriackCustomShapes(
                heroCorner = h,
                cardCorner = c,
                posterCorner = p,
                controlCorner = k,
                heroShape = RoundedCornerShape(h),
                cardShape = RoundedCornerShape(c),
                posterShape = RoundedCornerShape(p),
                controlShape = RoundedCornerShape(k),
            )
        }
    }
}

object TriackShapes {
    val PosterCorner = 8.dp
    val HeroCorner = 20.dp
    val CardCorner = 16.dp
    val ControlCorner = 12.dp
    val ChipCorner = 8.dp

    val PosterShape = RoundedCornerShape(PosterCorner)
    val HeroShape = RoundedCornerShape(HeroCorner)
    val CardShape = RoundedCornerShape(CardCorner)
    val ControlShape = RoundedCornerShape(ControlCorner)
    val ChipShape = RoundedCornerShape(ChipCorner)
    val ActionPillShape = CircleShape
    val PillShape = CircleShape
}
