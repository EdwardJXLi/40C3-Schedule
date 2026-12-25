package de.cccschedule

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ViewModes(model: ScheduleModel, onFilters: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        listOf(tr("List", "Liste"), tr("Calendar", "Kalender")).forEachIndexed { index, title ->
            val selected = model.calendar == (index == 1)
            Text(
                title, color = if (selected) colors.onPrimary else colors.primary, fontSize = 16.sp,
                modifier = Modifier.clip(RoundedCornerShape(6.dp))
                    .background(if (selected) colors.primary else Color.Transparent)
                    .selectable(selected, role = Role.Tab) { model.calendar = index == 1 }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            IconToggleButton(checked = model.mySchedule, onCheckedChange = { model.mySchedule = it }) {
                Icon(if (model.mySchedule) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    tr("My Schedule", "Mein Fahrplan"), Modifier.size(23.dp), tint = colors.primary)
            }
            Row(
                Modifier.clip(RoundedCornerShape(4.dp)).clickable(role = Role.Button, onClick = onFilters)
                    .padding(horizontal = 6.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tint = if (model.filters.copy(day = null, query = "") == Filters()) colors.primary else colors.tertiary
                Icon(Icons.Outlined.Tune, null, Modifier.size(19.dp), tint = tint)
                Text(tr("Filters", "Filter"), color = tint, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, color: Color? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val outline = when {
        selected -> colors.tertiary
        color == null -> colors.secondary
        colors.background.luminance() > 0.5f -> color.copy(red = color.red * .55f, green = color.green * .55f, blue = color.blue * .55f)
        else -> color
    }
    val shape = RoundedCornerShape(4.dp)
    Text(
        label, fontSize = 14.sp, lineHeight = 18.sp, color = if (selected) colors.onTertiary else outline,
        modifier = Modifier.clip(shape)
            .background(if (selected) colors.tertiary else Color.Transparent)
            .border(if (color == null) 1.dp else 2.dp, outline, shape)
            .selectable(selected, role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = if (color == null) 6.dp else 7.dp)
    )
}

private val filterGap = Arrangement.spacedBy(10.dp)

@Composable
fun DayFilters(day: Int?, calendar: Boolean, onDay: (Int?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (number in (if (calendar) 1 else 0)..4) {
            val value = number.takeIf { it != 0 }
            val selected = day == value
            val shape = RoundedCornerShape(4.dp)
            Text(
                if (number == 0) tr("All", "Alle") else tr("Day $number", "Tag $number"),
                fontSize = 14.sp, textAlign = TextAlign.Center, color = if (selected) colors.onTertiary else colors.secondary,
                modifier = Modifier.weight(1f).clip(shape)
                    .background(if (selected) colors.tertiary else Color.Transparent)
                    .border(1.dp, if (selected) colors.tertiary else colors.secondary, shape)
                    .selectable(selected, role = Role.Tab) { onDay(value) }
                    .padding(vertical = 10.dp)
            )
        }
    }
}

@Composable
fun ScheduleFilters(model: ScheduleModel) {
    val filters = model.filters
    fun change(value: Filters) { model.filters = value }
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        FlowRow(horizontalArrangement = filterGap, verticalArrangement = filterGap) {
            Choice(tr("All", "Alle"), filters.kind == null) { change(filters.copy(kind = null)) }
            for (kind in Kind.entries) {
                val label = when (kind) {
                    Kind.Curated -> tr("Curated only", "Nur kuratierte")
                    Kind.Assembly -> tr("Assembly only", "Nur Assemblies")
                    Kind.SelfOrganized -> tr("Self-organized only", "Nur selbstorganisierte")
                }
                Choice(label, kind == filters.kind) {
                    change(filters.copy(kind = kind.takeUnless { it == filters.kind }))
                }
            }
        }
        FlowRow(horizontalArrangement = filterGap, verticalArrangement = filterGap) {
            Picker(tr("Community", "Community"), filters.community, model.events, { listOf(it.assembly) }) {
                change(filters.copy(community = it))
            }
            Picker(tr("Language", "Sprache"), filters.language, model.events, { it.languages.split(", ") },
                translateLanguage = model.german) { change(filters.copy(language = it)) }
            Picker(tr("Room", "Raum"), filters.room, model.events, { listOf(it.room) }) {
                change(filters.copy(room = it))
            }
            Picker(tr("Tag", "Schlagwort"), filters.tag, model.events, { it.tags }) { change(filters.copy(tag = it)) }
        }
        FlowRow(horizontalArrangement = filterGap, verticalArrangement = filterGap) {
            for (mode in Recording.entries) {
                val label = if (mode == Recording.Recorded) tr("Recorded only", "Mit Aufzeichnung")
                    else tr("Not recorded only", "Ohne Aufzeichnung")
                Choice(label, filters.recording == mode) {
                    change(filters.copy(recording = mode.takeUnless { it == filters.recording }))
                }
            }
        }
        FlowRow(horizontalArrangement = filterGap, verticalArrangement = filterGap) {
            Text("Tracks", Modifier.align(Alignment.CenterVertically).padding(end = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            tracks.forEach { (track, color) ->
                Choice(track, track == filters.track, color) {
                    change(filters.copy(track = track.takeUnless { it == filters.track }))
                }
            }
        }
        val canReset = filters.copy(query = "", day = null) != Filters()
        Text(
            tr("Clear filters", "Filter löschen"),
            color = if (canReset) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clickable(enabled = canReset, role = Role.Button) {
                change(Filters(query = filters.query, day = filters.day))
            }.padding(vertical = 12.dp)
        )
    }
}

@Composable
fun ActiveFilters(model: ScheduleModel) {
    val f = model.filters
    val kind = when (f.kind) {
        Kind.Curated -> tr("Curated", "Kuratiert")
        Kind.Assembly -> "Assembly"
        Kind.SelfOrganized -> tr("Self-organized", "Selbstorganisiert")
        null -> null
    }
    val recording = when (f.recording) {
        Recording.Recorded -> tr("Recorded", "Mit Aufzeichnung")
        Recording.NotRecorded -> tr("Not recorded", "Ohne Aufzeichnung")
        null -> null
    }
    val choices = listOfNotNull(
        kind?.let { it to f.copy(kind = null) },
        f.community?.let { it to f.copy(community = null) },
        f.language?.let { languageNames(it, model.german) to f.copy(language = null) },
        f.room?.let { it to f.copy(room = null) },
        f.tag?.let { it to f.copy(tag = null) },
        recording?.let { it to f.copy(recording = null) },
        f.track?.let { it to f.copy(track = null) }
    )
    if (choices.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    Row(Modifier.padding(start = 15.dp, end = 15.dp, bottom = 12.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = filterGap) {
        choices.forEach { (label, cleared) ->
            Row(
                Modifier.clip(RoundedCornerShape(4.dp)).background(colors.tertiary)
                    .clickable(role = Role.Button, onClickLabel = tr("Remove filter", "Filter entfernen")) {
                        model.filters = cleared
                    }.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(label, fontSize = 14.sp, color = colors.onTertiary)
                Icon(Icons.Outlined.Close, null, Modifier.size(16.dp), tint = colors.onTertiary)
            }
        }
    }
}

@Composable
private fun Picker(
    title: String, selection: String?, events: List<Event>, values: (Event) -> List<String>,
    translateLanguage: Boolean = false, onSelect: (String?) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(4.dp)
    val color = if (selection == null) colors.secondary else colors.onTertiary
    fun label(value: String) = if (translateLanguage) languageNames(value, true) else value
    Row(
        Modifier.clip(shape).border(1.dp, if (selection == null) color else colors.tertiary, shape)
            .background(if (selection == null) Color.Transparent else colors.tertiary)
            .clickable(role = Role.Button) { open = true }.padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(selection?.let(::label) ?: title, fontSize = 14.sp, lineHeight = 18.sp, color = color)
        Icon(Icons.Outlined.ExpandMore, null, Modifier.size(16.dp), tint = color)
    }
    if (!open) return
    val options = remember(events, translateLanguage) {
        events.flatMap(values).filter(String::isNotBlank).distinct().sortedBy { label(it).lowercase() }
    }
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { open = false }, containerColor = colors.surface, shape = RoundedCornerShape(8.dp),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = filterGap) {
                OutlinedTextField(query, { query = it }, label = { Text(tr("Search", "Suchen")) }, singleLine = true)
                LazyColumn {
                    val shown = options.filter { label(it).contains(query, ignoreCase = true) }
                    if (query.isBlank()) item {
                        Text(tr("All", "Alle"), Modifier.fillMaxWidth().clickable {
                            open = false
                            onSelect(null)
                        }
                            .padding(vertical = 13.dp), color = colors.primary)
                    }
                    items(shown) { option ->
                        Text(label(option), Modifier.fillMaxWidth().selectable(selection == option) {
                            open = false
                            onSelect(option)
                        }.padding(vertical = 13.dp), color = if (selection == option) colors.primary else colors.onSurface)
                    }
                    if (shown.isEmpty()) item { Text(tr("No matches", "Keine Treffer")) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(tr("Cancel", "Abbrechen")) } }
    )
}
