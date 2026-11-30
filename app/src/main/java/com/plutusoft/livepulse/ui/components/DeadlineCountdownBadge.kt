package com.plutusoft.livepulse.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.plutusoft.livepulse.ui.theme.StatusTokens
import kotlinx.coroutines.delay

@Composable
fun DeadlineCountdownBadge(
    deadlineTimestamp: Long?,
    isClosed: Boolean,
    modifier: Modifier = Modifier
) {
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(deadlineTimestamp, isClosed) {
        if (!isClosed && deadlineTimestamp != null) {
            while (true) {
                delay(30000) // Update every 30 seconds
                currentTime = System.currentTimeMillis()
            }
        }
    }

    val isExpired = deadlineTimestamp != null && currentTime > deadlineTimestamp

    // A11y (grey-palette lens finding): the badge's urgency lives in the color
    // alone — "Ends in 45m" in amber and "Ends in 5h" in green read the same
    // to TalkBack. The semantics label carries the full state explicitly.
    val a11yLabel = when {
        isClosed -> "Poll status: closed"
        isExpired -> "Poll status: expired"
        deadlineTimestamp == null -> "Poll status: open, no deadline"
        else -> {
            val diff = deadlineTimestamp - currentTime
            val hours = diff / (3600 * 1000)
            val minutes = (diff % (3600 * 1000)) / (60 * 1000)
            when {
                diff <= 3600 * 1000 ->
                    if (minutes > 0) "Poll status: open, ends in $minutes minutes — closing soon"
                    else "Poll status: closing now"
                hours < 24 -> "Poll status: open, ends in $hours hours $minutes minutes"
                else -> {
                    val days = hours / 24
                    "Poll status: open, ends in $days days ${hours % 24} hours"
                }
            }
        }
    }

    val (bg, fg, label, icon) = when {
        isClosed -> {
            Tuple4(
                StatusTokens.closedContainer,
                StatusTokens.onClosedContainer,
                "Closed",
                Icons.Default.Lock
            )
        }
        isExpired -> {
            Tuple4(
                StatusTokens.closedContainer,
                StatusTokens.onClosedContainer,
                "Expired",
                Icons.Default.Lock
            )
        }
        deadlineTimestamp == null -> {
            Tuple4(
                StatusTokens.activeContainer,
                StatusTokens.onActiveContainer,
                "Open (No Deadline)",
                Icons.Default.Schedule
            )
        }
        else -> {
            val diff = deadlineTimestamp - currentTime
            val hours = diff / (3600 * 1000)
            val minutes = (diff % (3600 * 1000)) / (60 * 1000)

            when {
                diff <= 3600 * 1000 -> {
                    Tuple4(
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                        if (minutes > 0) "Ends in ${minutes}m" else "Ending now!",
                        Icons.Default.HourglassBottom
                    )
                }
                hours < 24 -> {
                    Tuple4(
                        StatusTokens.activeContainer,
                        StatusTokens.onActiveContainer,
                        "Ends in ${hours}h ${minutes}m",
                        Icons.Default.Schedule
                    )
                }
                else -> {
                    val days = hours / 24
                    Tuple4(
                        StatusTokens.activeContainer,
                        StatusTokens.onActiveContainer,
                        "Ends in ${days}d ${hours % 24}h",
                        Icons.Default.Schedule
                    )
                }
            }
        }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .semantics(mergeDescendants = true) { contentDescription = a11yLabel }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
