package app.isma.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// Things that belong together are joined: a small gap between them, and round corners outside.

val JoinedGap = 4.dp

/** The height of everything that can be pressed. */
val ControlHeight = 56.dp

val OuterCorner = 28.dp
private val InnerCorner = 8.dp

/** The shape of something that stands alone. */
val SingleShape: Shape = RoundedCornerShape(OuterCorner)

/** The shape in the middle of a group. */
val InnerShape: Shape = RoundedCornerShape(InnerCorner)

/** The shape of one of [count] things below each other. */
fun shapeInColumn(index: Int, count: Int): Shape {
    val top = if (index == 0) OuterCorner else InnerCorner
    val bottom = if (index == count - 1) OuterCorner else InnerCorner
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** The shape of one of [count] things next to each other. */
fun shapeInRow(index: Int, count: Int): Shape {
    val start = if (index == 0) OuterCorner else InnerCorner
    val end = if (index == count - 1) OuterCorner else InnerCorner
    return RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)
}
