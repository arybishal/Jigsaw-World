package com.jigsawworld.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Shape tokens from UI_DESIGN.md section 3. */
object JigsawRadii {
    val Small = 14.dp
    val Card = 24.dp
    val Panel = 28.dp
}

val JigsawShapes = Shapes(
    extraSmall = RoundedCornerShape(JigsawRadii.Small),
    small = RoundedCornerShape(JigsawRadii.Small),
    medium = RoundedCornerShape(JigsawRadii.Card),
    large = RoundedCornerShape(JigsawRadii.Panel),
    extraLarge = RoundedCornerShape(JigsawRadii.Panel),
)
