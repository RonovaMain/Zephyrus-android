/*
 * Copyright (c) 2026 Ronova
 * Logo.kt is part of Zephyrus.
 *
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package dev.ronova.zephyrus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/** Знак Zephyrus: плоский квадрат акцентного цвета и символ загрузки. Цвета берутся из текущей палитры. */
@Composable
fun ZephyrusLogo(size: Dp, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val bg = cs.primary
    val fg = cs.onPrimary
    Canvas(modifier = modifier.size(size)) { drawLogo(this.size.minDimension, bg, fg) }
}

fun DrawScope.drawLogo(s: Float, background: Color, glyphColor: Color) {
    drawRoundRect(
        color = background,
        size = Size(s, s),
        cornerRadius = CornerRadius(s * 0.22f, s * 0.22f),
    )
    val glyph = Path().apply {
        moveTo(0.50f * s, 0.24f * s); lineTo(0.50f * s, 0.58f * s)
        moveTo(0.34f * s, 0.42f * s); lineTo(0.50f * s, 0.58f * s); lineTo(0.66f * s, 0.42f * s)
        moveTo(0.27f * s, 0.70f * s); lineTo(0.27f * s, 0.78f * s)
        lineTo(0.73f * s, 0.78f * s); lineTo(0.73f * s, 0.70f * s)
    }
    drawPath(glyph, glyphColor, style = Stroke(width = s * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
