package de.cccschedule

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter

@Composable
private fun MenuEntry(icon: ImageVector, label: String, selected: Boolean = false, action: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val color = if (selected) colors.primary else colors.onSurface
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = action).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = color)
        Text(label, color = color, fontSize = 16.sp)
    }
}

@Composable
fun Navigation(model: ScheduleModel, onSchedule: (Boolean) -> Unit, close: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/calendar")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val favorites = model.events.filter { it.id in model.favorites }
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    checkNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { writer ->
                        writer.write(calendarFile(favorites))
                    }
                }.isSuccess
            }
            if (!saved) {
                val message = if (model.german) "Export fehlgeschlagen" else "Could not save calendar"
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
    var themes by remember { mutableStateOf(false) }
    val hub = HUB + if (model.german) "de/" else "en/"
    ModalDrawerSheet(drawerContainerColor = colors.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text("40C3", Modifier.padding(20.dp), fontWeight = FontWeight.Bold, fontSize = 26.sp, color = colors.primary)
            MenuEntry(Icons.Outlined.DateRange, tr("Schedule", "Fahrplan"), !model.mySchedule) { onSchedule(false) }
            MenuEntry(Icons.Outlined.FavoriteBorder, tr("My Schedule", "Mein Fahrplan") + " (" + model.favorites.size + ")",
                model.mySchedule) { onSchedule(true) }
            if (model.favorites.isNotEmpty()) {
                MenuEntry(Icons.Outlined.FileDownload, tr("Export favorites", "Favoriten exportieren")) {
                    export.launch("40C3.ics")
                }
            }
            MenuEntry(Icons.Outlined.Refresh, if (model.loading) tr("Syncing…", "Synchronisiere…")
                else tr("Sync schedule", "Fahrplan aktualisieren")) {
                model.refresh()
                close()
            }
            if (model.lastSync != 0L) {
                val time = Instant.ofEpochMilli(model.lastSync).atZone(berlin).format(DateTimeFormatter.ofPattern("dd.MM. HH:mm"))
                Text(tr("Last sync ", "Letzte Aktualisierung ") + time, fontSize = 13.sp, color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 54.dp, bottom = 10.dp))
            }
            MenuEntry(Icons.Outlined.Palette, tr("Theme", "Design")) { themes = true }
            MenuEntry(Icons.Outlined.Language, tr("Deutsch", "English")) { model.setLanguage(!model.german) }
            Text("Congress Hub", Modifier.padding(start = 20.dp, top = 24.dp, bottom = 6.dp),
                fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            val links = listOf(
                tr("Welcome", "Startseite") to (hub + "index/"),
                tr("Events", "Veranstaltungen") to (hub + "events/"),
                "Assemblies" to (hub + "assemblies/"),
                tr("Projects", "Projekte") to (hub + "projects/"),
                tr("Exchanges", "Tauschbörse") to (hub + "exchanges/"),
                "Wiki" to (hub + "wiki/start/"),
                tr("Venue", "Gelände") to (hub + "wiki/venue/"),
                "Badges" to (hub + "badges/"),
                "Backoffice" to (HUB + "backoffice/"),
                tr("Login", "Anmelden") to (HUB + "accounts/login/")
            )
            for ((title, url) in links) {
                MenuEntry(Icons.AutoMirrored.Outlined.OpenInNew, title) { context.openLink(url) }
            }
            Text(
                "${stringResource(R.string.app_name)} v${BuildConfig.VERSION_NAME}",
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp),
                fontSize = 13.sp, color = colors.onSurfaceVariant
            )
        }
    }
    if (themes) {
        AlertDialog(
            onDismissRequest = { themes = false }, containerColor = colors.surface,
            title = { Text(tr("Theme", "Design")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    for (theme in Theme.entries) {
                        MenuEntry(if (model.theme == theme) Icons.Outlined.Check else Icons.Outlined.Palette,
                            theme.label, model.theme == theme) {
                            model.chooseTheme(theme)
                            themes = false
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { themes = false }) { Text(tr("Cancel", "Abbrechen")) } }
        )
    }
}

private fun calendarFile(events: List<Event>): String = buildString {
    val utc = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
    val stamp = utc.format(Instant.now())
    fun property(name: String, text: String) {
        val escaped = text.replace("\\", "\\\\").replace("\r", "").replace("\n", "\\n")
            .replace(",", "\\,").replace(";", "\\;")
        append(name).append(':')
        var bytes = name.length + 1
        for (point in escaped.codePoints().toArray()) {
            val char = String(Character.toChars(point))
            val size = char.toByteArray().size
            if (bytes + size > 75) {
                append("\r\n ")
                bytes = 1
            }
            append(char)
            bytes += size
        }
        append("\r\n")
    }
    append("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//CCCSchedule//40C3//EN\r\n")
    for (event in events) {
        append("BEGIN:VEVENT\r\n")
        property("UID", event.id)
        property("DTSTAMP", stamp)
        property("DTSTART", utc.format(event.start))
        property("DTEND", utc.format(event.end))
        property("SUMMARY", event.title)
        property("LOCATION", event.room)
        property("DESCRIPTION", event.url)
        append("END:VEVENT\r\n")
    }
    append("END:VCALENDAR\r\n")
}
