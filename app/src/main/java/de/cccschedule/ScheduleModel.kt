package de.cccschedule

import android.app.Application
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class Filters(
    val kind: Kind? = null,
    val day: Int? = null,
    val recording: Recording? = null,
    val track: String? = null,
    val tag: String? = null,
    val community: String? = null,
    val language: String? = null,
    val room: String? = null,
    val query: String = ""
) {
    fun apply(events: List<Event>, favorites: Set<String>?, calendarDay: Int?): List<Event> {
        val selectedDay = day ?: calendarDay
        val words = query.trim().lowercase().split(Regex("\\s+"))
        return events.filter { event ->
            (favorites == null || event.id in favorites) &&
                (selectedDay == null || event.day == selectedDay) &&
                (kind == null || event.kind == kind) &&
                (recording == null || event.recording == recording) &&
                (track == null || event.track == track) &&
                (tag == null || tag in event.tags) &&
                (community == null || event.assembly == community) &&
                (language == null || language in event.languages.split(", ")) &&
                (room == null || event.room == room) &&
                words.all { it in event.searchText }
        }
    }
}

class ScheduleModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("schedule", 0)
    private val cache = AtomicFile(File(app.filesDir, "schedule.json"))
    var events by mutableStateOf(emptyList<Event>())
        private set
    var loading by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var lastSync by mutableStateOf(0L)
        private set
    var favorites by mutableStateOf(prefs.getStringSet("favorites", null).orEmpty().toSet())
        private set
    var german by mutableStateOf(prefs.getBoolean("german", false))
        private set
    var theme by mutableStateOf(Theme.valueOf(prefs.getString("theme", Theme.Congress.name)!!))
        private set
    var filters by mutableStateOf(Filters())
    var mySchedule by mutableStateOf(false)
    var calendar by mutableStateOf(false)
    var selectedId by mutableStateOf<String?>(null)

    init {
        viewModelScope.launch {
            events = withContext(Dispatchers.IO) {
                runCatching { readEvents(cache.readFully().decodeToString()) }.getOrElse {
                    app.assets.open("schedule.json").bufferedReader().use { readEvents(it.readText()) }
                }
            }
            lastSync = cache.baseFile.lastModified()
            if (lastSync == 0L) refresh()
        }
    }

    fun refresh() {
        if (loading || events.isEmpty()) return
        loading = true
        failed = false
        viewModelScope.launch {
            try {
                events = withContext(Dispatchers.IO) {
                    val data = fetchSchedule()
                    val updated = readEvents(data)
                    val stream = cache.startWrite()
                    try {
                        stream.write(data.toByteArray())
                        cache.finishWrite(stream)
                    } catch (error: Exception) {
                        cache.failWrite(stream)
                        throw error
                    }
                    updated
                }
                lastSync = cache.baseFile.lastModified()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failed = true
            } finally {
                loading = false
            }
        }
    }

    fun toggleFavorite(id: String) {
        favorites = if (id in favorites) favorites - id else favorites + id
        prefs.edit { putStringSet("favorites", favorites) }
    }

    fun setLanguage(useGerman: Boolean) {
        german = useGerman
        prefs.edit { putBoolean("german", german) }
    }

    fun chooseTheme(value: Theme) {
        theme = value
        prefs.edit { putString("theme", value.name) }
    }
}
