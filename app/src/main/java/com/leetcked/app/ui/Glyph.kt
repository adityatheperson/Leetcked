package com.leetcked.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal enum class Symbol {
    Logo, Lock, Unlock, Home, Apps, Activity, Settings, Code, ArrowRight, ArrowLeft, External,
    Search, Check, Shield, Flame, Clock, User, Alert, Close, Calendar, Refresh,
}

@Composable
internal fun Glyph(
    symbol: Symbol,
    modifier: Modifier = Modifier.size(24.dp),
    tint: Color = WarmWhite,
    description: String? = null,
) {
    Canvas(
        modifier = if (description == null) modifier else modifier.semantics {
            contentDescription = description
        },
    ) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            val stroke = Stroke(width = 1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (symbol) {
                Symbol.Logo, Symbol.Lock, Symbol.Unlock -> {
                    val shackle = Path().apply {
                        moveTo(7.5f, 10f)
                        lineTo(7.5f, 7.1f)
                        cubicTo(7.5f, 1.8f, 16.5f, 1.8f, 16.5f, 7.1f)
                        lineTo(16.5f, if (symbol == Symbol.Unlock) 7.3f else 10f)
                    }
                    drawPath(shackle, tint, style = stroke)
                    drawRoundRect(tint, Offset(3.4f, 10f), Size(17.2f, 11.2f), CornerRadius(2.1f), style = stroke)
                    if (symbol == Symbol.Logo) {
                        trace(tint, stroke, 9.7f, 13.8f, 7.8f, 15.6f, 9.7f, 17.5f)
                        trace(tint, stroke, 14.3f, 13.8f, 16.2f, 15.6f, 14.3f, 17.5f)
                    } else {
                        drawCircle(tint, 1f, Offset(12f, 15f))
                        trace(tint, stroke, 12f, 15.6f, 12f, 17.5f)
                    }
                }
                Symbol.Home -> {
                    trace(
                        tint, stroke, 3f, 10.5f, 12f, 3f, 21f, 10.5f, 21f, 20.5f,
                        15.3f, 20.5f, 15.3f, 14.5f, 8.7f, 14.5f, 8.7f, 20.5f, 3f, 20.5f, 3f, 10.5f,
                    )
                }
                Symbol.Apps -> {
                    for (x in listOf(3.5f, 13.2f)) {
                        for (y in listOf(3.5f, 13.2f)) {
                            drawRoundRect(tint, Offset(x, y), Size(7.3f, 7.3f), CornerRadius(1.3f), style = stroke)
                        }
                    }
                }
                Symbol.Activity -> {
                    trace(tint, stroke, 3.5f, 19.5f, 20.5f, 19.5f)
                    trace(tint, stroke, 6f, 15.5f, 6f, 10f)
                    trace(tint, stroke, 12f, 15.5f, 12f, 5f)
                    trace(tint, stroke, 18f, 15.5f, 18f, 8f)
                }
                Symbol.Settings -> {
                    trace(
                        tint, stroke, 9.5f, 3.5f, 14.5f, 3.5f, 15.3f, 6.4f, 18.2f, 6.1f, 20.7f, 10.4f,
                        18.7f, 12f, 20.7f, 13.7f, 18.2f, 17.9f, 15.3f, 17.6f, 14.5f, 20.5f,
                        9.5f, 20.5f, 8.7f, 17.6f, 5.8f, 17.9f, 3.3f, 13.7f, 5.3f, 12f,
                        3.3f, 10.4f, 5.8f, 6.1f, 8.7f, 6.4f, 9.5f, 3.5f,
                    )
                    drawCircle(tint, 2.8f, Offset(12f, 12f), style = stroke)
                }
                Symbol.Code -> {
                    trace(tint, stroke, 8f, 6.5f, 2.8f, 12f, 8f, 17.5f)
                    trace(tint, stroke, 16f, 6.5f, 21.2f, 12f, 16f, 17.5f)
                    trace(tint, stroke, 13.8f, 4.5f, 10.2f, 19.5f)
                }
                Symbol.ArrowRight -> {
                    trace(tint, stroke, 4.5f, 12f, 19f, 12f)
                    trace(tint, stroke, 12.5f, 5.5f, 19f, 12f, 12.5f, 18.5f)
                }
                Symbol.ArrowLeft -> {
                    trace(tint, stroke, 19.5f, 12f, 5f, 12f)
                    trace(tint, stroke, 11.5f, 5.5f, 5f, 12f, 11.5f, 18.5f)
                }
                Symbol.External -> {
                    trace(tint, stroke, 13f, 4f, 20f, 4f, 20f, 11f)
                    trace(tint, stroke, 20f, 4f, 10f, 14f)
                    trace(tint, stroke, 9f, 5f, 4.5f, 5f, 4.5f, 19.5f, 19f, 19.5f, 19f, 15f)
                }
                Symbol.Search -> {
                    drawCircle(tint, 5.7f, Offset(10.2f, 10.2f), style = stroke)
                    trace(tint, stroke, 14.4f, 14.4f, 20f, 20f)
                }
                Symbol.Check -> trace(tint, stroke, 5f, 12.5f, 9.5f, 17f, 19.6f, 6.9f)
                Symbol.Shield -> {
                    val shield = Path().apply {
                        moveTo(12f, 2.9f)
                        lineTo(20f, 6f)
                        lineTo(20f, 11f)
                        cubicTo(20f, 15.4f, 16.3f, 19.6f, 12f, 21.1f)
                        cubicTo(7.7f, 19.6f, 4f, 15.4f, 4f, 11f)
                        lineTo(4f, 6f)
                        close()
                    }
                    drawPath(shield, tint, style = stroke)
                    trace(tint, stroke, 8.8f, 11.8f, 11f, 14f, 15.5f, 9.7f)
                }
                Symbol.Flame -> {
                    val flame = Path().apply {
                        moveTo(12.5f, 3f)
                        cubicTo(12.8f, 7f, 16.5f, 8.4f, 18.3f, 11.2f)
                        cubicTo(22f, 17f, 17.8f, 21f, 12.2f, 21f)
                        cubicTo(6.4f, 21f, 3.4f, 17f, 5.5f, 12.7f)
                        cubicTo(6.9f, 10f, 9.2f, 8.8f, 9f, 6.2f)
                        cubicTo(10.3f, 7f, 10.8f, 8.3f, 10.7f, 9.7f)
                        cubicTo(12.6f, 7.8f, 13.1f, 5.7f, 12.5f, 3f)
                        close()
                    }
                    drawPath(flame, tint, style = stroke)
                    trace(tint, stroke, 12.3f, 12.4f, 9.7f, 16.3f, 12.3f, 18.2f, 14.6f, 16.3f, 12.3f, 12.4f)
                }
                Symbol.Clock -> {
                    drawCircle(tint, 8f, Offset(12f, 12f), style = stroke)
                    trace(tint, stroke, 12f, 7f, 12f, 12f, 15.3f, 14.2f)
                }
                Symbol.User -> {
                    drawCircle(tint, 3.6f, Offset(12f, 7.3f), style = stroke)
                    val shoulders = Path().apply {
                        moveTo(4.5f, 20f)
                        lineTo(4.5f, 17.8f)
                        cubicTo(4.5f, 12.4f, 19.5f, 12.4f, 19.5f, 17.8f)
                        lineTo(19.5f, 20f)
                    }
                    drawPath(shoulders, tint, style = stroke)
                }
                Symbol.Alert -> {
                    drawCircle(tint, 8.5f, Offset(12f, 12f), style = stroke)
                    trace(tint, stroke, 12f, 7.7f, 12f, 12.5f)
                    drawCircle(tint, .86f, Offset(12f, 16.2f))
                }
                Symbol.Close -> {
                    trace(tint, stroke, 6f, 6f, 18f, 18f)
                    trace(tint, stroke, 18f, 6f, 6f, 18f)
                }
                Symbol.Calendar -> {
                    drawRoundRect(tint, Offset(4f, 5.5f), Size(16f, 15f), CornerRadius(1.8f), style = stroke)
                    trace(tint, stroke, 4f, 10f, 20f, 10f)
                    trace(tint, stroke, 8f, 3.6f, 8f, 7f)
                    trace(tint, stroke, 16f, 3.6f, 16f, 7f)
                }
                Symbol.Refresh -> {
                    drawArc(tint, -45f, 290f, false, Offset(4f, 4f), Size(16f, 16f), style = stroke)
                    trace(tint, stroke, 20f, 4f, 20f, 10f, 14f, 10f)
                }
            }
        }
    }
}

private fun DrawScope.trace(tint: Color, stroke: Stroke, vararg coordinates: Float) {
    val path = Path().apply {
        moveTo(coordinates[0], coordinates[1])
        for (index in 2 until coordinates.size step 2) {
            lineTo(coordinates[index], coordinates[index + 1])
        }
    }
    drawPath(path, tint, style = stroke)
}
