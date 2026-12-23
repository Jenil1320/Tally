package com.tally.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val LINE = 2.dp

/**
 * An icon from [TIcons]. Its line is 2 dp at every [size], as in the design. A
 * plain `Icon` makes the line thinner when the icon is smaller.
 */
@Composable
fun TIcon(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null,
) {
    val drawn = remember(icon, size) { icon.withLine(LINE / size * icon.viewportWidth) }
    Icon(imageVector = drawn, contentDescription = contentDescription, tint = tint, modifier = modifier.size(size))
}

private fun ImageVector.withLine(width: Float): ImageVector =
    ImageVector
        .Builder(name, defaultWidth, defaultHeight, viewportWidth, viewportHeight)
        .also { builder ->
            root.filterIsInstance<VectorPath>().forEach { path ->
                builder.addPath(
                    pathData = path.pathData,
                    stroke = path.stroke,
                    strokeLineWidth = width,
                    strokeLineCap = path.strokeLineCap,
                    strokeLineJoin = path.strokeLineJoin,
                )
            }
        }.build()
