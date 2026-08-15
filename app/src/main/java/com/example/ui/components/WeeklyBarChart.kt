package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.DayFocusStats
import com.example.ui.theme.FocusPrimary
import com.example.ui.theme.FocusSuccess

@Composable
fun WeeklyBarChart(
    weeklyStats: List<DayFocusStats>,
    dailyGoalMinutes: Int = 180,
    modifier: Modifier = Modifier
) {
    var selectedDayIndex by remember { mutableStateOf<Int?>(null) }
    val maxMinutes = (weeklyStats.maxOfOrNull { it.totalMinutes } ?: 180).coerceAtLeast(120)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_bar_chart_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Weekly Focus Progress",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Goal: ${dailyGoalMinutes / 60}h ${dailyGoalMinutes % 60}m per day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val selected = selectedDayIndex?.let { weeklyStats.getOrNull(it) }
                if (selected != null) {
                    val h = selected.totalMinutes / 60
                    val m = selected.totalMinutes % 60
                    Text(
                        text = "${selected.dayOfWeek}: ${if (h > 0) "${h}h " else ""}${m}m",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = FocusPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Bars Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                weeklyStats.forEachIndexed { index, day ->
                    val isSelected = selectedDayIndex == index
                    val fraction = (day.totalMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0.04f, 1f)
                    val animatedHeight by animateFloatAsState(
                        targetValue = fraction,
                        animationSpec = tween(durationMillis = 600 + index * 50),
                        label = "bar_height_$index"
                    )

                    val isGoalReached = day.totalMinutes >= dailyGoalMinutes && dailyGoalMinutes > 0
                    val barColor = when {
                        isSelected -> FocusPrimary
                        isGoalReached -> FocusSuccess
                        day.totalMinutes > 0 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable {
                                selectedDayIndex = if (selectedDayIndex == index) null else index
                            },
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        // Minute label on top of bar if focused
                        if (day.totalMinutes > 0) {
                            Text(
                                text = "${day.totalMinutes}m",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }

                        // Bar Shape
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .fillMaxHeight(animatedHeight)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(barColor)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Day label
                        Text(
                            text = day.dayOfWeek,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) FocusPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
