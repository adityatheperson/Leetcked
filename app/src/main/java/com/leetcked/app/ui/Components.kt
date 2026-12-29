package com.leetcked.app.ui

import android.graphics.drawable.Drawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.leetcked.app.domain.Difficulty
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

internal val PanelShape = RoundedCornerShape(18.dp)
internal val ControlShape = RoundedCornerShape(12.dp)

@Composable
internal fun Brand(modifier: Modifier = Modifier, compact: Boolean = false) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(if (compact) 34.dp else 42.dp)
                .background(Orange, RoundedCornerShape(if (compact) 9.dp else 12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Glyph(Symbol.Logo, Modifier.size(if (compact) 22.dp else 26.dp), Ink)
        }
        Text(
            "Leetcked",
            style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun ScreenHeading(title: String, description: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Secondary) }
    }
}

@Composable
internal fun SectionHeading(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier, style = MaterialTheme.typography.titleMedium, color = WarmWhite)
}

@Composable
internal fun PrimaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: Symbol? = null,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = ControlShape,
        enabled = enabled && !loading,
        colors = ButtonDefaults.buttonColors(disabledContainerColor = Elevated, disabledContentColor = Secondary),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(17.dp), color = Orange, strokeWidth = 2.dp)
            Spacer(Modifier.width(9.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
        if (icon != null && !loading) {
            Spacer(Modifier.width(9.dp))
            Glyph(
                icon,
                Modifier.size(16.dp),
                if (enabled) MaterialTheme.colorScheme.onPrimary else Secondary,
            )
        }
    }
}

@Composable
internal fun SecondaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    icon: Symbol? = null,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = ControlShape,
        enabled = enabled,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmWhite),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
        if (icon != null) {
            Spacer(Modifier.width(8.dp))
            Glyph(icon, Modifier.size(15.dp), if (enabled) Secondary else Muted)
        }
    }
}

@Composable
internal fun LineNotice(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = Secondary,
    icon: Symbol = Symbol.Alert,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(tint.copy(alpha = .085f), ControlShape)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Glyph(icon, Modifier.padding(top = 2.dp).size(17.dp), tint)
        Text(text, style = MaterialTheme.typography.bodySmall, color = tint)
    }
}

@Composable
internal fun Badge(label: String, tint: Color, symbol: Symbol? = null, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(tint.copy(alpha = .10f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (symbol != null) Glyph(symbol, Modifier.size(13.dp), tint)
        Text(label, color = tint, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun DifficultyBadge(difficulty: Difficulty) {
    val (label, tint) = when (difficulty) {
        Difficulty.EASY -> "Easy" to Mint
        Difficulty.MEDIUM -> "Medium" to Warning
        Difficulty.HARD -> "Hard" to ErrorRed
    }
    Badge(label, tint)
}

@Composable
internal fun AppGlyph(drawable: Drawable, size: Dp = 38.dp) {
    val imageSize = with(LocalDensity.current) { size.roundToPx() }
    val bitmap = remember(drawable, imageSize) {
        runCatching { drawable.toBitmap(imageSize, imageSize).asImageBitmap() }.getOrNull()
    }
    if (bitmap != null) {
        Image(bitmap, contentDescription = null, Modifier.size(size))
    } else {
        Box(
            Modifier.size(size).background(Elevated, ControlShape),
            contentAlignment = Alignment.Center,
        ) {
            Glyph(Symbol.Apps, Modifier.size(19.dp), Secondary)
        }
    }
}

@Composable
internal fun Stat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: Symbol? = null,
    tint: Color = WarmWhite,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (icon != null) Glyph(icon, Modifier.size(17.dp), tint)
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = FontFamily.Monospace,
            color = tint,
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = Secondary)
    }
}

@Composable
internal fun LockDial(unlocked: Boolean, modifier: Modifier = Modifier, welcome: Boolean = false) {
    val sweep by animateFloatAsState(
        targetValue = if (unlocked) 360f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "Daily progress",
    )
    val tint by animateColorAsState(if (unlocked) Mint else Orange, tween(350), label = "Lock color")
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(unlocked) {
        pulse.snapTo(1f)
        if (unlocked || welcome) pulse.animateTo(1f, keyframes {
            durationMillis = 600
            0.86f at 90
            1.18f at 250
            0.97f at 420
        })
    }
    Box(modifier.size(if (welcome) 158.dp else 136.dp), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.matchParentSize().clearAndSetSemantics {
                contentDescription = if (unlocked) "Daily goal complete" else "Daily goal pending"
            },
        ) {
            val radius = size.minDimension * .39f
            drawCircle(tint.copy(alpha = .035f), radius * .81f)
            drawCircle(tint.copy(alpha = .14f), radius * .73f, style = Stroke(1.dp.toPx()))
            drawCircle(Divider, radius, style = Stroke(2.dp.toPx()))
            repeat(36) { index ->
                val angle = (index * 10 - 90) * Math.PI / 180
                val x = cos(angle).toFloat()
                val y = sin(angle).toFloat()
                val inner = radius * if (index % 9 == 0) 1.12f else 1.16f
                val outer = radius * 1.21f
                drawLine(
                    if (index % 9 == 0) tint.copy(alpha = .55f) else Divider,
                    center + Offset(x * inner, y * inner),
                    center + Offset(x * outer, y * outer),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            if (sweep > 0f) {
                drawArc(
                    tint,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = center - Offset(radius, radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
                )
            } else {
                drawCircle(tint, 3.dp.toPx(), center - Offset(0f, radius))
            }
        }
        Glyph(
            if (welcome) Symbol.Logo else if (unlocked) Symbol.Unlock else Symbol.Lock,
            Modifier.size(if (welcome) 52.dp else 42.dp).graphicsLayer {
                scaleX = pulse.value
                scaleY = pulse.value
                rotationZ = (pulse.value - 1f) * 36f
            },
            tint,
        )
    }
}

@Composable
internal fun PanelBox(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .background(Panel, PanelShape)
            .border(1.dp, Divider, PanelShape),
        content = content,
    )
}

@Composable
internal fun EmptyState(title: String, detail: String, icon: Symbol) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Glyph(icon, Modifier.size(26.dp), Muted)
        Text(title, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = Secondary, textAlign = TextAlign.Center)
    }
}

internal fun Instant.timeLabel(zone: ZoneId): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(zone).format(this)

internal fun Instant.dateTimeLabel(zone: ZoneId): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withZone(zone).format(this)

internal fun countdown(now: Instant, end: Instant, seconds: Boolean = false): String {
    val difference = Duration.between(now, end).seconds.coerceAtLeast(0)
    val hours = difference / 3600
    val minutes = difference % 3600 / 60
    return when {
        seconds && hours == 0L -> String.format(Locale.ROOT, "%d:%02d", minutes, difference % 60)
        hours == 0L && minutes == 0L && difference > 0 -> "<1m"
        hours == 0L -> "${minutes}m"
        else -> String.format(Locale.ROOT, "%dh %02dm", hours, minutes)
    }
}
