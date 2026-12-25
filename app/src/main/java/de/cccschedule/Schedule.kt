package de.cccschedule

import java.net.URI
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

const val HUB = "https://events.ccc.de/congress/2026/hub/"
private const val LIST = HUB + "en/schedule/mode:list/"
private const val ICAL = "https://api.events.ccc.de/congress/2026/ical/events/"
val berlin: ZoneId = ZoneId.of("Europe/Berlin")
private val utcTime = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmssX")
val clockTime: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

enum class Kind { Curated, Assembly, SelfOrganized }
enum class Recording { Recorded, NotRecorded }
data class Person(val name: String, val url: String)

data class Event(
    val id: String,
    val title: String,
    val day: Int,
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val url: String,
    val room: String,
    val assembly: String,
    val speakers: List<Person>,
    val languages: String,
    val track: String,
    val kind: Kind,
    val recording: Recording?,
    val showRecording: Boolean,
    val tags: List<String>,
    val links: Map<String, String>,
    val description: String
) {
    val searchText = listOf(title, room, assembly, track, languages, speakers.joinToString { it.name },
        tags.joinToString(), description).joinToString("\n").lowercase()
}

private fun JSONArray.objects() = List(length()) { getJSONObject(it) }

fun readEvents(data: String): List<Event> = JSONArray(data).objects().map { row ->
    fun time(key: String) = ZonedDateTime.parse(row.getString(key), utcTime).withZoneSameInstant(berlin)
    val tags = row.getJSONArray("tags")
    Event(
        id = row.getString("id"), title = row.getString("title"), day = row.getInt("day"),
        start = time("start"), end = time("end"), url = row.getString("url"),
        room = row.getString("room"), assembly = row.getString("assembly"),
        speakers = row.getJSONArray("speakers").objects().map { Person(it.getString("name"), it.getString("url")) },
        languages = row.getString("languages"), track = row.getString("track"),
        kind = Kind.valueOf(row.getString("kind")),
        recording = row.getString("recording").takeIf { it.isNotEmpty() }?.let(Recording::valueOf),
        showRecording = row.getBoolean("showRecording"),
        tags = List(tags.length()) { tags.getString(it) },
        links = row.getJSONArray("links").objects().associate { it.getString("name") to it.getString("url") },
        description = row.getString("description")
    )
}.sortedBy { it.start }.also { require(it.isNotEmpty()) }

private fun download(url: String): String = URI(url).toURL().openConnection().apply {
    connectTimeout = 10_000
    readTimeout = 15_000
    setRequestProperty("User-Agent", "CCCSchedule/1.0 (Android)")
}.getInputStream().bufferedReader().use { it.readText() }

private fun Element.eventId() = selectFirst("button[id^=fav_]")?.id()?.removePrefix("fav_")

private fun Element.linkJson() = JSONObject().put("name", text()).put("url", absUrl("href"))

// Hub lists carry the filter membership, tags and profile links omitted from iCalendar.
fun fetchSchedule(): String {
    val button = Regex("""id="fav_([a-f0-9-]+)"""")
    fun ids(filter: String) = button.findAll(download(LIST + filter))
        .map { it.groupValues[1] }.toSet().also { require(it.isNotEmpty()) }
    val curated = ids("")
    val selfOrganized = ids("kind:sos/")
    val unrecorded = ids("kind:all/recorded:0/")
    val rows = mutableMapOf<String, JSONObject>()
    for (item in Jsoup.parse(download(LIST + "kind:all/"), HUB).select("li.hub-event")) {
        val id = item.eventId() ?: continue
        val kind = when (id) {
            in curated -> Kind.Curated
            in selfOrganized -> Kind.SelfOrganized
            else -> Kind.Assembly
        }
        fun fact(icon: String) = item.selectFirst(".bi-$icon")?.parent()?.text().orEmpty()
        val recorded = item.selectFirst(".bi-camera-video-fill") != null
        val noCamera = item.selectFirst(".bi-camera-video-off") != null
        val recording = when {
            recorded -> Recording.Recorded.name
            noCamera || id in unrecorded -> Recording.NotRecorded.name
            else -> ""
        }
        rows[id] = JSONObject()
            .put("id", id).put("kind", kind.name)
            .put("day", item.selectFirst(".hub-event__day")!!.text().substringAfterLast(" ").toInt())
            .put("title", item.selectFirst(".hub-event__name")!!.text())
            .put("room", fact("geo-alt-fill")).put("assembly", fact("person-arms-up"))
            .put("languages", fact("translate"))
            .put("speakers", JSONArray(item.select("a.hub-person").map { it.linkJson() }))
            .put("tags", JSONArray(item.select("a.hub-tag--name").eachText()))
            .put("links", JSONArray(item.select("a.hub-tag:not(.hub-tag--name)").map { it.linkJson() }))
            .put("track", item.selectFirst(".hub-tag[style*=background-color]")?.text().orEmpty())
            .put("recording", recording).put("showRecording", recorded || noCamera)
    }

    val escape = Regex("""\\(.)""")
    val calendar = download(ICAL).replace(Regex("""\r?\n[ \t]"""), "")
    for (entry in calendar.split("BEGIN:VEVENT").drop(1)) {
        val fields = entry.substringBefore("END:VEVENT").lineSequence().filter { ':' in it }
            .associate { it.substringBefore(':') to it.substringAfter(':') }
        val row = rows[fields["UID"]] ?: continue
        val description = fields["DESCRIPTION"].orEmpty().substringAfter("Description:", "")
            .replace(escape) { if (it.groupValues[1].equals("n", true)) "\n" else it.groupValues[1] }
        row.put("start", fields.getValue("DTSTART")).put("end", fields.getValue("DTEND"))
            .put("url", fields.getValue("URL")).put("description", description.trim())
    }
    require(rows.isNotEmpty() && rows.values.all { it.has("start") })
    return JSONArray(rows.values).toString()
}
