package nl.midasvo.gloed.demo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp

/** Draw in a 340 by 224 coordinate space so the luminaire scales with the card. */
@Composable
internal fun Pendant(tint: Color, level: Float) {
    Canvas(Modifier.fillMaxWidth().aspectRatio(340f / 224f)) {
        val scale = size.width / 340f
        withTransform({ scale(scale, scale, Offset.Zero) }) {
            val centre = Offset(170f, 124f)
            if (level > 0) {
                drawCircle(Brush.radialGradient(
                    listOf(tint.copy(alpha = .8f * level), tint.copy(alpha = 0f)),
                    centre, 168f), 168f, centre)
                val beam = Path().apply {
                    moveTo(100f, 113f)
                    lineTo(240f, 113f)
                    lineTo(340f, 224f)
                    lineTo(0f, 224f)
                    close()
                }
                drawPath(beam, Brush.verticalGradient(
                    listOf(tint.copy(alpha = .64f * level), tint.copy(alpha = 0f)), 112f, 222f))
            }
            drawLine(Color(0xFF948A80), Offset(170f, 0f), Offset(170f, 52f), 2f)
            drawRect(Color(0xFF99714E), Offset(161f, 44f), Size(18f, 18f))
            val shade = Path().apply {
                moveTo(94f, 114f)
                cubicTo(106f, 36f, 234f, 36f, 246f, 114f)
                close()
            }
            val edge = lerp(Color(0xFF54514E), tint, level * .65f)
            drawPath(shade, Brush.horizontalGradient(
                listOf(edge, Color(0xFF514942), Color(0xFF272421), edge), 94f, 246f))
            clipPath(shade) {
                for (i in -9..9) {
                    val rib = Path().apply {
                        moveTo(170f + i * 2f, 52f)
                        quadraticTo(170f + i * 7f, 63f, 170f + i * 8f, 114f)
                    }
                    drawPath(rib, Color.White.copy(alpha = .13f), style = Stroke(1f))
                }
            }
            drawOval(edge, Offset(94f, 106f), Size(152f, 18f))
            val glow = lerp(Color(0xFF706A60), tint, level)
            drawOval(glow, Offset(97f, 108f), Size(146f, 14f))
            drawCircle(lerp(glow, Color.White, level), 17f, Offset(170f, 115f))
        }
    }
}
