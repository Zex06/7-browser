package com.zex.sevenbrowser.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object BrowserIcons {
    private fun vec(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }

    private fun ImageVector.Builder.strokePath(d: String, width: Float = 2f) {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero
        ) {
            parsePathString(d)
        }
    }

    private fun androidx.compose.ui.graphics.vector.PathBuilder.parsePathString(d: String) {
        val tokens = Regex("[a-zA-Z]|-?\\d*\\.?\\d+").findAll(d).map { it.value }.toList()
        var i = 0
        var cmd = ' '
        while (i < tokens.size) {
            val t = tokens[i]
            if (t.length == 1 && t[0].isLetter()) {
                cmd = t[0]
                i++
            }
            when (cmd) {
                'M' -> {
                    moveTo(tokens[i].toFloat(), tokens[i + 1].toFloat()); i += 2
                }
                'L' -> {
                    lineTo(tokens[i].toFloat(), tokens[i + 1].toFloat()); i += 2
                }
                'H' -> {
                    horizontalLineTo(tokens[i].toFloat()); i += 1
                }
                'V' -> {
                    verticalLineTo(tokens[i].toFloat()); i += 1
                }
                'C' -> {
                    curveTo(
                        tokens[i].toFloat(), tokens[i + 1].toFloat(),
                        tokens[i + 2].toFloat(), tokens[i + 3].toFloat(),
                        tokens[i + 4].toFloat(), tokens[i + 5].toFloat()
                    ); i += 6
                }
                'Z', 'z' -> close()
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        vec("ArrowBack") { strokePath("M19 12 H5 M12 19 L5 12 L12 5") }
    }

    val ArrowForward: ImageVector by lazy {
        vec("ArrowForward") { strokePath("M5 12 H19 M12 5 L19 12 L12 19") }
    }

    val Home: ImageVector by lazy {
        vec("Home") { strokePath("M3 10.5 L12 3 L21 10.5 M5.5 9.5 V20 H18.5 V9.5 M10 20 V14 H14 V20") }
    }

    val Reload: ImageVector by lazy {
        vec("Reload") {
            strokePath("M20 12 C20 16.4 16.4 20 12 20 C7.6 20 4 16.4 4 12 C4 7.6 7.6 4 12 4 C14.9 4 17.5 5.6 18.9 8 M19 4 V8.2 H14.8")
        }
    }

    val Close: ImageVector by lazy {
        vec("Close") { strokePath("M18 6 L6 18 M6 6 L18 18") }
    }

    val Plus: ImageVector by lazy {
        vec("Plus") { strokePath("M12 5 V19 M5 12 H19") }
    }

    val MoreVert: ImageVector by lazy {
        vec("MoreVert") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 5f); arcTo(1.7f, 1.7f, 0f, true, true, 11.99f, 5f); close()
                moveTo(12f, 12f); arcTo(1.7f, 1.7f, 0f, true, true, 11.99f, 12f); close()
                moveTo(12f, 19f); arcTo(1.7f, 1.7f, 0f, true, true, 11.99f, 19f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        vec("Search") {
            strokePath("M11 4 C14.9 4 18 7.1 18 11 C18 14.9 14.9 18 11 18 C7.1 18 4 14.9 4 11 C4 7.1 7.1 4 11 4 Z M20 20 L16 16")
        }
    }

    val Lock: ImageVector by lazy {
        vec("Lock") {
            strokePath("M7 11 V8 C7 5.2 9.2 3 12 3 C14.8 3 17 5.2 17 8 V11 M6 11 H18 V20 H6 Z")
        }
    }

    val Warning: ImageVector by lazy {
        vec("Warning") {
            strokePath("M12 4 L21 19 H3 Z M12 10 V14 M12 16.8 V17")
        }
    }

    val BookmarkOutline: ImageVector by lazy {
        vec("BookmarkOutline") {
            strokePath("M6 4 H18 V20 L12 16 L6 20 Z")
        }
    }

    val BookmarkFilled: ImageVector by lazy {
        vec("BookmarkFilled") {
            path(fill = SolidColor(Color.Black)) {
                parsePathString("M6 4 H18 V20 L12 16 L6 20 Z")
            }
        }
    }

    val History: ImageVector by lazy {
        vec("History") {
            strokePath("M4 12 C4 16.4 7.6 20 12 20 C16.4 20 20 16.4 20 12 C20 7.6 16.4 4 12 4 C9.1 4 6.5 5.6 5.1 8 M4.5 4.5 V8.5 H8.5 M12 8 V12 L15 14")
        }
    }

    val Download: ImageVector by lazy {
        vec("Download") {
            strokePath("M12 4 V15 M7.5 10.5 L12 15 L16.5 10.5 M5 19 H19")
        }
    }

    val Share: ImageVector by lazy {
        vec("Share") {
            strokePath("M12 4 V14 M8 8 L12 4 L16 8 M5 13 V19 H19 V13")
        }
    }

    val Incognito: ImageVector by lazy {
        vec("Incognito") {
            strokePath("M3 12 H21 M6 12 L8 5 H16 L18 12 M8 17 C9.4 17 10.5 15.9 10.5 14.5 M16 17 C14.6 17 13.5 15.9 13.5 14.5 M10.5 15.5 H13.5")
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f) {
                moveTo(8f, 15.5f)
                arcTo(2.2f, 2.2f, 0f, true, true, 7.99f, 15.5f)
                moveTo(16f, 15.5f)
                arcTo(2.2f, 2.2f, 0f, true, true, 15.99f, 15.5f)
            }
        }
    }

    val Desktop: ImageVector by lazy {
        vec("Desktop") {
            strokePath("M3 5 H21 V16 H3 Z M9 19 H15 M12 16 V19")
        }
    }

    val Settings: ImageVector by lazy {
        vec("Settings") {
            strokePath("M12 8.5 C13.9 8.5 15.5 10.1 15.5 12 C15.5 13.9 13.9 15.5 12 15.5 C10.1 15.5 8.5 13.9 8.5 12 C8.5 10.1 10.1 8.5 12 8.5 Z M12 3 V5.5 M12 18.5 V21 M3 12 H5.5 M18.5 12 H21 M5.6 5.6 L7.4 7.4 M16.6 16.6 L18.4 18.4 M18.4 5.6 L16.6 7.4 M7.4 16.6 L5.6 18.4")
        }
    }

    val Trash: ImageVector by lazy {
        vec("Trash") {
            strokePath("M4 7 H20 M9 7 V4 H15 V7 M6 7 L7 20 H17 L18 7 M10 11 V16 M14 11 V16")
        }
    }

    val ChevronUp: ImageVector by lazy {
        vec("ChevronUp") { strokePath("M6 15 L12 9 L18 15") }
    }

    val ChevronDown: ImageVector by lazy {
        vec("ChevronDown") { strokePath("M6 9 L12 15 L18 9") }
    }

    val Edit: ImageVector by lazy {
        vec("Edit") { strokePath("M4 20 H8 L19 9 L15 5 L4 16 Z M13 7 L17 11") }
    }
}
