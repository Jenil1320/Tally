package com.tally.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app's icon set: one line weight, round ends, on a 24 dp grid. `Icon` tints
 * them, so the stroke colour here is only a placeholder.
 */
object TIcons {
    val Home = icon("Home", "M4 11l8-7 8 7v8a1 1 0 0 1-1 1h-4v-6H9v6H5a1 1 0 0 1-1-1z")
    val Activity = icon("Activity", "M4 7h16M4 12h16M4 17h10")
    val Accounts = icon("Accounts", "M4 10h16M6 10v7M10 10v7M14 10v7M18 10v7M4 20h16M12 4l8 4H4z")
    val Report =
        icon(
            "Report",
            listOf(6 to 6, 12 to 6, 18 to 6, 6 to 12, 12 to 12, 18 to 12, 6 to 18, 12 to 18).joinToString("") { circle(it, 1.6f) },
        )
    val Settings = icon("Settings", "M4 8h9M17 8h3M4 16h3M11 16h9" + circle(15 to 8, 2f) + circle(9 to 16, 2f))
    val Search = icon("Search", circle(11 to 11, 6f) + "M20 20l-4.5-4.5")
    val Add = icon("Add", "M12 5v14M5 12h14")
    val Back = icon("Back", "M15 5l-7 7 7 7")
    val Forward = icon("Forward", "M9 5l7 7-7 7")
    val Close = icon("Close", "M6 6l12 12M18 6L6 18")
    val Backspace = icon("Backspace", "M20 6H9l-5 6 5 6h11zM12 10l4 4M16 10l-4 4")

    private fun circle(
        centre: Pair<Int, Int>,
        r: Float,
    ) = "M${centre.first - r} ${centre.second}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

    private fun icon(
        name: String,
        path: String,
    ): ImageVector =
        ImageVector
            .Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ).build()
}
