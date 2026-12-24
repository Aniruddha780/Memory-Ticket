package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Clean, modern slightly-wider "<" chevron back icon with rounded stroke caps/joins.
 * Mirrors automatically in RTL layouts and exposes optional accessibility semantics.
 */
@Composable
fun ModernBackIcon(
    contentDescription: String? = "Back",
    tint: Color = LocalContentColor.current,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val semanticModifier = if (contentDescription != null) {
        modifier
            .size(size)
            .semantics { this.contentDescription = contentDescription }
    } else {
        modifier.size(size)
    }

    Canvas(modifier = semanticModifier) {
        val w = this.size.width
        val h = this.size.height
        val strokePx = 1.9.dp.toPx()

        val apexX = if (isRtl) w * 0.72f else w * 0.28f
        val endX = if (isRtl) w * 0.28f else w * 0.72f

        val path = Path().apply {
            moveTo(endX, h * 0.14f)
            lineTo(apexX, h * 0.50f)
            lineTo(endX, h * 0.86f)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
