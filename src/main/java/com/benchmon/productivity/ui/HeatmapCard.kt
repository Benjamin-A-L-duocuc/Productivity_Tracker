package com.benchmon.productivity.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benchmon.productivity.domain.HeatmapModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val HeatmapNoData = Color(0xFFF0EDE2)
private val HeatmapFuture = Color(0xFFF7F4E9)
private val HeatmapLevelColors = listOf(
    Color(0xFFE1DDCC),
    Color(0xFFD8ECDE),
    Color(0xFFB4D8BD),
    Color(0xFF7FB08D),
    Color(0xFF4F8A63),
    Color(0xFF2F6B4F),
)

private val CellSize = 16.dp
private val CellGap = 3.dp
private val LabelColumnWidth = 24.dp
private val MonthLabelHeight = 13.dp
private val DateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

@Composable
fun HeatmapCard(
    title: String,
    subtitle: String,
    model: HeatmapModel,
    unitLabel: String,
    modifier: Modifier = Modifier,
) {
    val firstWeekStart = model.startDate.with(
        TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY),
    )
    val lastWeekStart = model.endDate.with(
        TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY),
    )
    val weekStarts = remember(model.startDate, model.endDate) {
        generateSequence(firstWeekStart) { it.plusWeeks(1) }
            .takeWhile { !it.isAfter(lastWeekStart) }
            .toList()
    }
    var selectedEpochDay by rememberSaveable(model.endDate) { mutableStateOf<Long?>(null) }
    val selectedDate = selectedEpochDay?.let { LocalDate.ofEpochDay(it) }
    val scrollState = rememberScrollState()

    LaunchedEffect(scrollState.maxValue) {
        if (scrollState.maxValue > 0) scrollState.scrollTo(scrollState.maxValue)
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                detailText(selectedDate, model, unitLabel),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.width(LabelColumnWidth)) {
                    Spacer(Modifier.height(MonthLabelHeight + 2.dp))
                    for (dayIndex in 0..6) {
                        Box(
                            modifier = Modifier
                                .height(CellSize)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (dayIndex == 0 || dayIndex == 2 || dayIndex == 4) {
                                Text(
                                    weekdayLabel(dayIndex),
                                    fontSize = 8.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(CellGap))
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(CellGap),
                ) {
                    weekStarts.forEachIndexed { weekIndex, weekStart ->
                        val previousMonth = weekStarts.getOrNull(weekIndex - 1)?.month
                        val showMonth = weekIndex == 0 || weekStart.month != previousMonth
                        Column {
                            Box(
                                modifier = Modifier
                                    .width(CellSize)
                                    .height(MonthLabelHeight),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (showMonth) {
                                    Text(
                                        weekStart.month.getDisplayName(
                                            TextStyle.SHORT,
                                            Locale.getDefault(),
                                        ),
                                        fontSize = 8.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            for (dayIndex in 0..6) {
                                val date = weekStart.plusDays(dayIndex.toLong())
                                val inRange = !date.isBefore(model.startDate) &&
                                    !date.isAfter(model.endDate)
                                val day = if (inRange) model.day(date) else null
                                val color = when {
                                    !inRange -> HeatmapFuture
                                    day == null || !day.hasData -> HeatmapNoData
                                    else -> HeatmapLevelColors[day.level.coerceIn(0, 5)]
                                }
                                val selected = selectedDate == date
                                Box(
                                    modifier = Modifier
                                        .size(CellSize)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(color)
                                        .then(
                                            if (selected) {
                                                Modifier.border(
                                                    BorderStroke(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.tertiary,
                                                    ),
                                                    RoundedCornerShape(3.dp),
                                                )
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable(enabled = inRange) {
                                            selectedEpochDay = date.toEpochDay()
                                        },
                                )
                                Spacer(Modifier.height(CellGap))
                            }
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    "Less",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HeatmapLevelColors.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(color),
                    )
                }
                Text(
                    "More",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun detailText(
    selectedDate: LocalDate?,
    model: HeatmapModel,
    unitLabel: String,
): String {
    if (selectedDate == null) return "Tap a day for details"
    val day = model.day(selectedDate)
    if (selectedDate.isBefore(model.startDate) || selectedDate.isAfter(model.endDate)) {
        return "Look back further to view $selectedDate"
    }
    val label = selectedDate.format(DateFormatter)
    if (day == null || !day.hasData) return "$label · nothing scheduled"
    return "$label · ${day.completed}/${day.total} $unitLabel (${day.percent}%)"
}

private fun weekdayLabel(dayIndex: Int): String = when (dayIndex) {
    0 -> "Mon"
    2 -> "Wed"
    4 -> "Fri"
    else -> ""
}
