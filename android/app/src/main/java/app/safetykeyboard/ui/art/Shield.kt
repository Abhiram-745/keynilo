package app.safetykeyboard.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import app.safetykeyboard.ui.theme.SafetyColor

/** What stands on the shield. None leaves room for something else, or goes next to a sign that says it already. */
enum class ShieldMark { None, Tick, Careful }

private val Whole = path("M28,0 Q38,9 53,10 V27 Q53,47 28,57 Q3,47 3,27 V10 Q18,9 28,0 Z")
private val RightHalf = path("M28,0 Q38,9 53,10 V27 Q53,47 28,57 Z")
private val Tick = path("M17,29 L25,37 L40,20")

private fun path(data: String): Path = PathParser().parsePathString(data).toPath()

/** Kaution's flat shield, the same shape as spot_shield.xml and shield_careful.xml. Yellow is for a warning, and it is never red. */
@Composable
fun Shield(modifier: Modifier = Modifier, careful: Boolean = false, mark: ShieldMark = if (careful) ShieldMark.Careful else ShieldMark.Tick) =
    Canvas(modifier.aspectRatio(56f / 57f)) {
        scale(size.width / 56f, size.height / 57f, Offset.Zero) {
            drawPath(Whole, if (careful) Color(0xFFF5B93A) else Color(0xFF60B978))
            drawPath(RightHalf, if (careful) SafetyColor.Yellow else SafetyColor.Green)
            when (mark) {
                ShieldMark.None -> Unit
                ShieldMark.Tick -> drawPath(Tick, SafetyColor.Forest, style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                ShieldMark.Careful -> {
                    drawLine(SafetyColor.Forest, Offset(28f, 15f), Offset(28f, 29f), 6.5f, StrokeCap.Round)
                    drawCircle(SafetyColor.Forest, 3.9f, Offset(28f, 40f))
                }
            }
        }
    }
