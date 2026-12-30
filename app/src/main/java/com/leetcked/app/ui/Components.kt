package com.leetcked.app.ui

import android.graphics.drawable.Drawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.asImageBitmap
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

internal val PanelShape = RoundedCornerShape(16.dp)
internal val ControlShape = RoundedCornerShape(14.dp)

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
        modifier = modifier.heightIn(min = 56.dp),
        shape = ControlShape,
        enabled = enabled && !loading,
        colors = ButtonDefaults.buttonColors(disabledContainerColor = Elevated, disabledContentColor = Secondary),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(17.dp), color = Orange, strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
        if (icon != null && !loading) {
            Spacer(Modifier.width(8.dp))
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
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (icon != null) Glyph(icon, Modifier.size(15.dp), if (tint == WarmWhite) Secondary else tint)
            Text(label, style = MaterialTheme.typography.bodySmall, color = Secondary)
        }
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = FontFamily.Monospace,
            color = tint,
        )
    }
}

@Composable
internal fun GoalArtwork(unlocked: Boolean, welcome: Boolean = false) {
    val tint by animateColorAsState(if (unlocked) Mint else Orange, tween(350), label = "Goal color")
    val reveal = remember(unlocked) { Animatable(0f) }
    LaunchedEffect(unlocked) { reveal.animateTo(1f, tween(550)) }
    // The same square cells as the activity calendar form a lock around the code mark.
    val rows = remember(unlocked) {
        listOf(
            "....#####....", "...#######...", "..###...###..",
            if (unlocked) "..##........." else "..##.....##..",
            if (unlocked) "..##........." else "..##.....##..",
            ".###########.", "#############", "####.###.####",
            "###.#####.###", "##.#######.##", "###.#####.###",
            "####.###.####", "#############", ".###########.",
        )
    }
    Canvas(Modifier.fillMaxWidth().height(if (welcome) 184.dp else 116.dp).clearAndSetSemantics {
        contentDescription = if (unlocked) "Daily goal complete" else "Daily goal pending"
    }) {
        val pitch = size.height / 16f
        val side = pitch * .84f
        val extent = ((size.width - side) / (2 * pitch)).toInt()
        for (y in rows.indices) for (x in -extent..extent) {
            val mark = rows[y].getOrNull(x + 6) == '#'
            val distance = kotlin.math.abs(x)
            if (!mark && (distance < 9 || (x * x + y * 7) % 5 == 0)) continue
            val opacity = if (mark) .55f + .45f * ((reveal.value * 2 - y / 14f).coerceIn(0f, 1f))
                else (1f - distance.toFloat() / (extent + 1)) * .85f
            val edge = if (mark) side else side * .62f
            drawRoundRect(
                (if (mark) tint else Divider).copy(alpha = opacity),
                center + Offset(x * pitch - edge / 2, (y - 6.5f) * pitch - edge / 2),
                Size(edge, edge),
                androidx.compose.ui.geometry.CornerRadius(edge * .2f),
            )
        }
    }
}

@Composable
internal fun PanelBox(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .background(Panel, PanelShape),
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

@Composable
internal fun GroupLabel(text: String) {
    Text(text.uppercase(), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelSmall, color = Secondary)
}
