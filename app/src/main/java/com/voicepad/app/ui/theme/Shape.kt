package com.voicepad.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

val VoicePadShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * Returns Material 3 Expressive grouped-card rounding: large outer corners (`24.dp`)
 * and tight inner corners (`6.dp`) between adjacent items in a vertical list.
 */
fun expressiveGroupedShape(position: Int, total: Int): Shape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        total <= 1 -> RoundedCornerShape(outer)
        position <= 0 -> RoundedCornerShape(
            topStart = outer,
            topEnd = outer,
            bottomStart = inner,
            bottomEnd = inner,
        )
        position >= total - 1 -> RoundedCornerShape(
            topStart = inner,
            topEnd = inner,
            bottomStart = outer,
            bottomEnd = outer,
        )
        else -> RoundedCornerShape(inner)
    }
}
