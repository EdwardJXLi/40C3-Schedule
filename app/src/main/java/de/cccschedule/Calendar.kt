package de.cccschedule

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Duration
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

private val hourHeight = 138.dp
private val laneWidth = 170.dp
private val blockShape = RoundedCornerShape(4.dp)

private data class Slot(val event: Event, val start: Int, val end: Int, val lane: Int)

private fun placeEvents(events: List<Event>, start: ZonedDateTime): List<Slot> {
    val laneEnds = mutableListOf<Int>()
    return events.map { event ->
        val top = Duration.between(start, event.start).toMinutes().toInt()
        val bottom = maxOf(top + 20, Duration.between(start, event.end).toMinutes().toInt())
        val free = laneEnds.indexOfFirst { it <= top }
        val lane = if (free < 0) laneEnds.size else free
        if (free < 0) laneEnds.add(bottom) else laneEnds[lane] = bottom
        Slot(event, top, bottom, lane)
    }
}

@Composable
fun ScheduleCalendar(
    events: List<Event>, favorites: Set<String>, now: ZonedDateTime, jump: Int,
    onEvent: (Event) -> Unit
) {
    val start = events.first().start.truncatedTo(ChronoUnit.HOURS)
    val hours = minOf(24, Duration.between(start, events.maxOf { it.end }).toMinutes().toInt() / 60 + 1)
    val rooms = remember(events) {
        events.groupBy { it.room }.entries.sortedBy { it.key.isBlank() }
            .map { (room, records) -> room to placeEvents(records, start) }
    }
    val vertical = rememberScrollState()
    val horizontal = rememberLazyListState()
    val colors = MaterialTheme.colorScheme
    val minute = Duration.between(start, now).toMinutes()
    val density = LocalDensity.current
    LaunchedEffect(events, jump) {
        val activeRoom = rooms.indexOfFirst { (_, slots) -> slots.any { now >= it.event.start && now < it.event.end } }
        horizontal.scrollToItem(if (jump > 0) activeRoom.coerceAtLeast(0) else 0)
        val target = if (jump > 0 && minute in 0 until hours * 60L) minute.toFloat() / 60f else 0f
        vertical.scrollTo(with(density) { (hourHeight * target - 48.dp).roundToPx().coerceAtLeast(0) })
    }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(58.dp)) {
            RoomTitle(tr("Time", "Zeit"))
            Column(Modifier.verticalScroll(vertical).background(colors.surface)) {
                repeat(hours) { hour ->
                    Text(start.plusHours(hour.toLong()).format(clockTime), fontSize = 12.sp,
                        color = colors.onSurface, modifier = Modifier.height(hourHeight).padding(6.dp))
                }
            }
        }
        LazyRow(state = horizontal) {
            items(rooms, key = { it.first }) { (room, slots) ->
                val width = laneWidth * (slots.maxOf { it.lane } + 1)
                Column(Modifier.width(width)) {
                    RoomTitle(room.ifBlank { tr("No room assigned", "Kein Raum") })
                    RoomEvents(slots, hours, vertical, favorites, minute, onEvent)
                }
            }
        }
    }
}

@Composable
private fun RoomTitle(label: String) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().height(52.dp).background(colors.surfaceVariant)
        .border(.5.dp, colors.outline).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2,
            overflow = TextOverflow.Ellipsis, color = colors.onSurface)
    }
}

@Composable
private fun RoomEvents(
    slots: List<Slot>, hours: Int, vertical: ScrollState, favorites: Set<String>,
    minute: Long, onEvent: (Event) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.verticalScroll(vertical)) {
        Box(Modifier.fillMaxWidth().height(hourHeight * hours).drawBehind {
            repeat(hours) { h ->
                val y = hourHeight.toPx() * h
                drawLine(colors.outline, Offset(0f, y), Offset(size.width, y))
            }
            drawLine(colors.outline, Offset.Zero, Offset(0f, size.height))
        }) {
            slots.forEach { slot ->
                val event = slot.event
                val color = trackColor(event.track) ?: colors.secondary
                val saved = event.id in favorites
                val time = event.start.format(clockTime) + "–" + event.end.format(clockTime)
                val description = time + ", " + event.title + if (saved) tr(", favorite", ", Favorit") else ""
                Column(
                    Modifier.offset(x = laneWidth * slot.lane, y = hourHeight * (slot.start / 60f))
                        .width(laneWidth).height(hourHeight * ((slot.end - slot.start) / 60f))
                        .padding(2.dp).clip(blockShape).background(color.copy(alpha = .19f))
                        .border(if (saved) 3.dp else 1.dp, if (saved) colors.primary else color, blockShape)
                        .clickable { onEvent(event) }.semantics { contentDescription = description }
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(event.title, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold,
                        maxLines = if (slot.end - slot.start < 30) 2 else 3, overflow = TextOverflow.Ellipsis)
                    Text(time, fontSize = 11.sp)
                    if (slot.end - slot.start >= 50)
                        Text(event.speakers.joinToString { it.name }, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (minute in 0 until hours * 60L) {
                Box(Modifier.offset(y = hourHeight * (minute.toFloat() / 60f)).fillMaxWidth()
                    .height(2.dp).background(colors.primary))
            }
        }
    }
}
