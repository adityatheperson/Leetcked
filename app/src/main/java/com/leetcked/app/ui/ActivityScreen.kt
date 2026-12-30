package com.leetcked.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.leetcked.app.domain.RestrictionState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters

@Composable
internal fun ActivityScreen(
    state: RestrictionState,
    onOpenProblem: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val verifiedSubmissionIds = state.history.mapTo(HashSet()) { it.submissionId }
    LazyColumn(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { ScreenHeading("Activity", "Your accepted submissions and verified days.") }
        item {
            Box {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Stat("Current streak", state.streak.current.toString(), Modifier.weight(1f), Symbol.Flame, Orange)
                    Stat("Longest streak", state.streak.longest.toString(), Modifier.weight(1f), Symbol.Activity)
                    Stat("Verified days", state.streak.total.toString(), Modifier.weight(1f), Symbol.Calendar)
                }
            }
        }
        item {
            CompletionHeatmap(state.today, state.history.mapTo(HashSet()) { it.date })
        }
        item { SectionHeading("Recent accepted submissions") }
        if (state.submissions.isEmpty()) {
            item {
                Box {
                    EmptyState("No recent submissions", "Verify a solution to see your accepted submissions here.", Symbol.Code)
                }
            }
        } else {
            items(state.submissions, key = { it.id }) { submission ->
                Column {
                    SubmissionRow(submission, state.zone, submission.id in verifiedSubmissionIds, onOpenProblem)
                    HorizontalDivider(color = Divider)
                }
            }
        }
    }
}

@Composable
private fun CompletionHeatmap(today: LocalDate, verified: Set<LocalDate>) {
    val weeks = 12
    val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks((weeks - 1).toLong())
    val recent = verified.filter { it in start..today }.sorted()
    val dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    val announcement = if (recent.isEmpty()) {
        "No verified days in the last 12 calendar weeks."
    } else {
        val formatted = recent.joinToString { dateFormatter.format(it) }
        "Verified days in the last 12 calendar weeks. $formatted"
    }
    PanelBox {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionHeading("Completion calendar", Modifier.weight(1f))
                Text("12 weeks", color = Secondary, style = MaterialTheme.typography.bodySmall)
            }
            Column(
                Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = announcement },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { day, label ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, Modifier.width(12.dp), color = Muted, style = MaterialTheme.typography.labelSmall)
                        repeat(weeks) { week ->
                            val date = start.plusDays((week * 7L) + day)
                            val shape = RoundedCornerShape(3.dp)
                            val fill = when {
                                date > today -> Color.Transparent
                                date in verified -> Mint
                                else -> Elevated
                            }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(15.dp)
                                    .background(fill, shape)
                                    .then(if (date == today) Modifier.border(1.dp, Orange, shape) else Modifier),
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(Mint, RoundedCornerShape(2.dp)))
                Text("Verified day", color = Secondary, style = MaterialTheme.typography.bodySmall)
                Box(Modifier.size(9.dp).border(1.dp, Orange, RoundedCornerShape(2.dp)))
                Text("Today", color = Secondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
