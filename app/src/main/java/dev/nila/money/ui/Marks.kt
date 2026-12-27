package dev.nila.money.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nila.money.domain.Glyph

/** All outline symbols use the same 24-unit grid and rounded joins. */
enum class Mark(val data: String) {
    Scan("M3 9V5Q3 3 5 3H9 M15 3H19Q21 3 21 5V9 M21 15V19Q21 21 19 21H15 M9 21H5Q3 21 3 19V15 M6 12H18"),
    Lock("M5 10H19V21H5Z M8 10V7A4 4 0 0 1 16 7V10 M12 14V17"),
    Sms("M3 4H21V17H10L5 21V17H3Z M7 9H17 M7 13H13"),
    Bank("M2 8L12 3L22 8H2Z M3 21H21 M5 18H19 M6 11V18 M12 11V18 M18 11V18"),
    Camera("M3 7H7L9 4H15L17 7H21V20H3Z M16 13A4 4 0 1 1 8 13A4 4 0 1 1 16 13"),
    Home("M3 10L12 3L21 10V19Q21 21 19 21H15V14H9V21H5Q3 21 3 19Z"),
    Ledger("M5 3H19Q21 3 21 5V19Q21 21 19 21H5Q3 21 3 19V5Q3 3 5 3Z M7 8H17 M7 12H13 M7 16H16"),
    Plus("M5 12H19 M12 5V19"),
    Chart("M4 19V13 M12 19V5 M20 19V9"),
    Plan("M21 12A9 9 0 1 1 12 3V12Z M16 3Q21 4 21 8H16Z"),
    Settings("M3 7H8 M13 7H21 M3 17H12 M17 17H21 M13 7A2.5 2.5 0 1 1 8 7A2.5 2.5 0 1 1 13 7 M17 17A2.5 2.5 0 1 1 12 17A2.5 2.5 0 1 1 17 17"),
    Left("M15 5L8 12L15 19"), Right("M9 5L16 12L9 19"), Close("M6 6L18 18 M18 6L6 18"),
    Search("M17 10A7 7 0 1 1 3 10A7 7 0 1 1 17 10 M15 15L21 21"),
    In("M19 5L5 19 M5 8V19H16"), Out("M5 19L19 5 M8 5H19V16"),
    Eye("M2 12Q12 -3 22 12Q12 27 2 12Z M15 12A3 3 0 1 1 9 12A3 3 0 1 1 15 12"),
    Hidden("M3 3L21 21 M3 9L2 12Q8 21 15 18 M9 6Q16 3 22 12L20 15"),
    Check("M4 13L9 18L20 6"),
    Calendar("M4 5H20V21H4Z M8 3V7 M16 3V7 M4 10H20 M8 15H11"),
    Bell("M4 17Q6 15 6 11V9A6 6 0 0 1 18 9V11Q18 15 20 17Z M10 20Q12 22 14 20"),
    Save("M12 3V15 M7 10L12 15L17 10 M4 16V21H20V16"),
    Open("M12 16V3 M7 8L12 3L17 8 M4 16V21H20V16"),
    Trash("M4 6H20 M9 6V3H15V6 M6 6L7 21H17L18 6 M10 10V17 M14 10V17"),
    Edit("M4 16L16 4Q17 3 18 4L20 6Q21 7 20 8L8 20L3 21Z M14 6L18 10"),
    Food("M3 3V8Q3 12 7 12Q11 12 11 8V3 M7 3V21 M20 3Q15 5 15 13H20 M20 3V21"),
    Travel("M6 3H18Q20 3 20 7V17H4V7Q4 3 6 3Z M4 12H20 M7 17V21 M17 17V21 M7 14.5H8 M16 14.5H17"),
    Bag("M5 8H19L21 21H3Z M8 10V7A4 4 0 0 1 16 7V10"),
    Bolt("M14 2L4 14H11L10 22L20 10H13Z"),
    Health("M9 3H15V9H21V15H15V21H9V15H3V9H9Z"),
    Play("M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12 M10 8L16 12L10 16Z"),
    Book("M3 4Q8 3 12 6Q16 3 21 4V19Q16 18 12 21Q8 18 3 19Z M12 6V21"),
    Gift("M4 10V21H20V10 M3 6H21V10H3Z M12 6V21 M12 6C2 6 9 -3 12 6C15 -3 22 6 12 6"),
    Case("M3 7H21V20H3Z M8 7V4H16V7 M3 12Q12 16 21 12 M12 12V16"),
    Coin("M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12 M9 7H15 M9 10H15 M10 7C15 7 15 13 9 13L14 17"),
    Tag("M3 4H12L21 13L13 21L3 11Z M8 8H8.5"),
    Heart("M12 21L4 13C-2 5 7 0 12 7C17 0 26 5 20 13Z"),
    Star("M12 2L15 9L22 10L17 15L18 22L12 18L6 22L7 15L2 10L9 9Z"),
    Coffee("M3 8H17V15Q17 20 12 20H8Q3 20 3 15Z M17 10H20Q23 14 17 15 M7 3V5 M12 3V5"),
    Car("M3 11L6 5H18L21 11V18H3Z M3 11H21 M6 14H8 M16 14H18 M6 18V21 M18 18V21")
}

fun Glyph.mark(): Mark = when (this) {
    Glyph.HOUSE -> Mark.Home
    else -> Mark.valueOf(name.lowercase().replaceFirstChar { it.uppercase() })
}

@Composable
fun Symbol(mark: Mark, color: Color = LocalContentColor.current, size: Dp = 22.dp, label: String? = null) {
    val path = remember(mark) { PathParser().parsePathString(mark.data).toPath() }
    Canvas(Modifier.size(size).semantics { if (label != null) contentDescription = label }) {
        scale(this.size.minDimension / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
