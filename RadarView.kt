package com.example.campusradar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

fun Zone.color(): Color = when (this) {
    Zone.COLD -> Color(0xFF42A5F5)
    Zone.WARM -> Color(0xFFFFA726)
    Zone.HOT -> Color(0xFFEF5350)
}

/** Distance (in metres) that maps to the outer edge of the radar. */
private const val MAX_RANGE_M = 600.0

@Composable
fun RadarView(
    distanceM: Double,
    bearingDeg: Double,
    headingDeg: Float,
    hasFix: Boolean,
    preyColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.aspectRatio(1f)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f * 0.95f
        val green = Color(0xFF2ECC71)

        // Everything inside this block rotates with the phone's compass (BONUS).
        // Rotating by -heading makes "up" on the screen = the direction you are facing.
        rotate(degrees = -headingDeg, pivot = center) {
            // background disc
            drawCircle(color = Color(0xFF0B1F14), radius = radius, center = center)

            // 3 rings: 200 m, 400 m, 600 m
            for (i in 1..3) {
                drawCircle(
                    color = green.copy(alpha = 0.5f),
                    radius = radius * i / 3f,
                    center = center,
                    style = Stroke(width = 2f)
                )
            }

            // crosshair
            drawLine(green.copy(alpha = 0.4f), Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 2f)
            drawLine(green.copy(alpha = 0.4f), Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 2f)

            // "N" marks true north
            val n = textMeasurer.measure("N", TextStyle(color = Color.White, fontSize = 16.sp))
            drawText(
                textMeasurer = textMeasurer,
                text = "N",
                topLeft = Offset(center.x - n.size.width / 2f, center.y - radius + 6f),
                style = TextStyle(color = Color.White, fontSize = 16.sp)
            )

            // prey dot, placed by distance (how far from centre) and bearing (which angle)
            if (hasFix) {
                val r = (min(distanceM, MAX_RANGE_M) / MAX_RANGE_M * radius).toFloat()
                val theta = Math.toRadians(bearingDeg)
                val prey = Offset(
                    x = center.x + r * sin(theta).toFloat(),
                    y = center.y - r * cos(theta).toFloat()
                )
                drawCircle(color = preyColor.copy(alpha = 0.3f), radius = 22f, center = prey)
                drawCircle(color = preyColor, radius = 10f, center = prey)
            }
        }

        // You: always the dot at the centre
        drawCircle(color = Color.White, radius = 10f, center = center)
        drawCircle(color = green, radius = 6f, center = center)
    }
}
