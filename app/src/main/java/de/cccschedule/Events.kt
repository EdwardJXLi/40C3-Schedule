package de.cccschedule

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

fun Context.launchIntent(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_handler, Toast.LENGTH_SHORT).show()
    }
}

fun Context.openLink(address: String) {
    val url = address.toUri()
    if (url.scheme in listOf("https", "http") && !url.host.isNullOrEmpty()) {
        launchIntent(Intent(Intent.ACTION_VIEW, url))
    }
}

fun languageNames(names: String, german: Boolean): String {
    if (!german) return names
    return names.split(", ").joinToString { language ->
        when (language) {
            "German" -> "Deutsch"
            "Swiss German" -> "Schweizerdeutsch"
            "English" -> "Englisch"
            "Spanish" -> "Spanisch"
            "Dutch", "Dutch (Netherlands)" -> "Niederländisch"
            "Italian" -> "Italienisch"
            "French" -> "Französisch"
            "Vietnamese" -> "Vietnamesisch"
            "Chinese" -> "Chinesisch"
            "Indonesian" -> "Indonesisch"
            "Slovenian" -> "Slowenisch"
            "Portuguese (Portugal)" -> "Portugiesisch"
            else -> language
        }
    }
}

@Composable
private fun Fact(
    icon: ImageVector, label: String, modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface, small: Boolean = false, onClick: (() -> Unit)? = null
) {
    val action = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Row(modifier.then(action), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, null, Modifier.size(if (small) 14.dp else 17.dp), tint = color)
        Text(label, color = color, fontSize = if (small) 13.sp else 15.sp, lineHeight = if (small) 17.sp else 21.sp)
    }
}

@Composable
private fun Favorite(event: Event, model: ScheduleModel, current: Boolean = false) {
    val saved = event.id in model.favorites
    IconToggleButton(checked = saved, onCheckedChange = { model.toggleFavorite(event.id) }) {
        Icon(
            if (saved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            if (saved) tr("Remove from My Schedule", "Aus meinem Fahrplan entfernen")
            else tr("Add to My Schedule", "Zu meinem Fahrplan hinzufügen"),
            Modifier.size(22.dp), tint = when {
                current -> MaterialTheme.colorScheme.onPrimary
                saved -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

private val tagShape = RoundedCornerShape(4.dp)
private val rowGap = Arrangement.spacedBy(10.dp)

@Composable
private fun EventFacts(event: Event, model: ScheduleModel, details: Boolean) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val light = colors.background.luminance() > .5f
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (event.room.isNotBlank() || event.assembly.isNotBlank()) {
            FlowRow(horizontalArrangement = rowGap, verticalArrangement = rowGap) {
                if (event.room.isNotBlank()) Fact(Icons.Filled.LocationOn, event.room)
                if (event.assembly.isNotBlank()) {
                    Fact(Icons.Outlined.AccessibilityNew, event.assembly, color = colors.primary) {
                        model.filters = model.filters.copy(community = event.assembly)
                        model.selectedId = null
                        model.calendar = false
                    }
                }
            }
        }
        if (event.speakers.isNotEmpty() || event.languages.isNotEmpty()) {
            FlowRow(horizontalArrangement = rowGap, verticalArrangement = rowGap) {
                event.speakers.forEach { person ->
                    Fact(Icons.Outlined.PersonOutline, person.name, color = colors.primary) { context.openLink(person.url) }
                }
                if (event.languages.isNotEmpty()) {
                    Fact(Icons.Outlined.Translate, languageNames(event.languages, model.german))
                }
            }
        }
        if (event.showRecording || event.track.isNotEmpty() || event.tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = rowGap, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (event.showRecording) {
                    val recorded = event.recording == Recording.Recorded
                    val style = if (recorded) Modifier.background(Color(0xff15ada3), tagShape)
                        else Modifier.border(1.dp, colors.error, tagShape)
                    Fact(
                        if (recorded) Icons.Filled.Videocam else Icons.Outlined.VideocamOff,
                        if (recorded) tr("recorded", "aufgezeichnet") else tr("not recorded", "nicht aufgezeichnet"),
                        style.padding(horizontal = 8.dp, vertical = 3.dp),
                        if (recorded) Color.Black else colors.error, small = true
                    )
                }
                if (event.track.isNotEmpty()) {
                    Text(event.track, Modifier.background(trackColor(event.track) ?: colors.secondary, tagShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp), color = Color(0xff171b1e),
                        fontSize = 13.sp, lineHeight = 17.sp)
                }
                for (tag in if (details) event.tags else event.tags.take(3)) {
                    Fact(Icons.AutoMirrored.Outlined.Label, tag,
                        Modifier.clip(tagShape).background(if (light) colors.surfaceVariant else Color(0xff212529))
                            .border(1.dp, colors.outline.copy(alpha = .55f), tagShape)
                            .padding(horizontal = 7.dp, vertical = 3.dp), small = true) {
                        model.filters = model.filters.copy(tag = tag)
                        model.selectedId = null
                        model.calendar = false
                    }
                }
                if (!details && event.tags.size > 3) {
                    Text("+" + (event.tags.size - 3), fontSize = 13.sp, color = colors.onSurfaceVariant)
                }
            }
        }
        if (details && event.links.isNotEmpty()) {
            FlowRow(horizontalArrangement = rowGap, verticalArrangement = rowGap) {
                for ((label, url) in event.links) {
                    Fact(Icons.Outlined.Link, label, color = colors.primary, small = true) { context.openLink(url) }
                }
            }
        }
    }
}

@Composable
fun EventRow(event: Event, model: ScheduleModel, now: ZonedDateTime, expanded: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val current = now >= event.start && now < event.end
    val timeInk = if (current) colors.onPrimary else colors.onSurface
    Column(
        Modifier.fillMaxWidth().clip(tagShape).background(colors.surface)
            .clickable(onClickLabel = tr("Event details", "Details")) { model.selectedId = event.id }
    ) {
        Row(Modifier.fillMaxWidth().background(if (current) colors.primary else colors.surfaceVariant)
            .padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val spansDays = event.end.toLocalDate().isAfter(event.start.toLocalDate().plusDays(1))
            val finish = if (spansDays) event.end.format(DateTimeFormatter.ofPattern("dd.MM. HH:mm")) else event.end.format(clockTime)
            Text(event.start.format(clockTime) + "–" + finish, color = timeInk,
                fontSize = 16.sp, fontWeight = FontWeight.Bold)
            val day = tr("Day ", "Tag ") + event.day
            Text(if (current) tr("Now", "Jetzt") else day,
                modifier = Modifier.weight(1f).padding(start = 13.dp), color = timeInk, fontSize = 13.sp)
            if (event.description.isNotBlank()) {
                val angle by animateFloatAsState(if (expanded) 180f else 0f, tween(180), label = "Description")
                IconButton(onClick = onToggle) {
                    Icon(
                        Icons.Outlined.ExpandMore,
                        if (expanded) tr("Hide description", "Beschreibung ausblenden")
                        else tr("Show description", "Beschreibung anzeigen"),
                        Modifier.rotate(angle), tint = timeInk
                    )
                }
            }
            Favorite(event, model, current)
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(event.title, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 25.sp,
                color = colors.onSurface, modifier = Modifier.padding(bottom = 9.dp))
            EventFacts(event, model, details = false)
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(200), expandFrom = Alignment.Top) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180), shrinkTowards = Alignment.Top) + fadeOut(tween(130))
            ) {
                Text(event.description, Modifier.padding(top = 12.dp), color = colors.onSurface, lineHeight = 22.sp)
            }
        }
    }
}

@Composable
fun EventPage(event: Event, model: ScheduleModel) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val locale = if (model.german) Locale.GERMAN else Locale.ENGLISH
    val date = remember(event, locale) { event.start.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale)) }
    val url = if (model.german) event.url.replace("/hub/en/", "/hub/de/") else event.url
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(event.title, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
        Text(tr("Day ", "Tag ") + event.day + ", " + date + "  " + event.start.format(clockTime) +
            "–" + event.end.format(if (event.start.toLocalDate() == event.end.toLocalDate()) clockTime
                else DateTimeFormatter.ofPattern("d MMM HH:mm", locale)),
            fontSize = 17.sp, color = colors.primary, lineHeight = 23.sp)
        EventFacts(event, model, details = true)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = rowGap) {
            Favorite(event, model)
            Fact(Icons.Outlined.Share, tr("Share", "Teilen"),
                Modifier.sizeIn(minHeight = 48.dp), colors.primary) {
                val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, event.title + "\n" + url)
                context.launchIntent(Intent.createChooser(share, null))
            }
            Fact(Icons.Outlined.Event, tr("Add to calendar", "Zum Kalender"),
                Modifier.sizeIn(minHeight = 48.dp), colors.primary) {
                context.launchIntent(Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                    .putExtra(CalendarContract.Events.TITLE, event.title)
                    .putExtra(CalendarContract.Events.EVENT_LOCATION, event.room)
                    .putExtra(CalendarContract.Events.DESCRIPTION, url)
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.start.toInstant().toEpochMilli())
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end.toInstant().toEpochMilli()))
            }
        }
        if (event.description.isNotEmpty()) {
            SelectionContainer { Text(event.description, fontSize = 16.sp, lineHeight = 24.sp) }
        }
        Fact(Icons.AutoMirrored.Outlined.OpenInNew, tr("Event in the Hub", "Veranstaltung im Hub"),
                Modifier.sizeIn(minHeight = 48.dp), colors.primary) { context.openLink(url) }
    }
}
