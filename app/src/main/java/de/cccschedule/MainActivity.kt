package de.cccschedule

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import java.time.ZonedDateTime
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model: ScheduleModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScheduleTheme(model.theme, model.german) {
                val light = MaterialTheme.colorScheme.background.luminance() > .5
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = light
                        isAppearanceLightNavigationBars = light
                    }
                }
                ScheduleApp(model)
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleApp(model: ScheduleModel) {
    val colors = MaterialTheme.colorScheme
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val pullState = rememberPullToRefreshState()
    val context = LocalContext.current
    val filters = model.filters
    val detail = model.events.firstOrNull { it.id == model.selectedId }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    val now by produceState(ZonedDateTime.now(berlin)) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            value = ZonedDateTime.now(berlin)
        }
    }
    var jump by remember { mutableStateOf(0) }
    val defaultDay = ChronoUnit.DAYS.between(LocalDate.of(2026, 12, 27), now.minusHours(6).toLocalDate())
        .toInt().plus(1).coerceIn(1, 4)
    val calendarDay = if (model.calendar) filters.day ?: defaultDay else null
    val saved = if (model.mySchedule) model.favorites else null
    val results = remember(filters, saved, calendarDay, model.events) {
        filters.apply(model.events, saved, calendarDay)
    }
    fun resetSearch() {
        searching = false
        model.filters = model.filters.copy(query = "")
    }
    fun navigate(favorites: Boolean) {
        model.mySchedule = favorites
        model.filters = Filters()
        model.calendar = false
        model.selectedId = null
        searching = false
        scope.launch { drawer.close() }
    }

    BackHandler(drawer.isOpen || detail != null || searching || model.mySchedule || model.calendar) {
        when {
            drawer.isOpen -> scope.launch { drawer.close() }
            detail != null -> model.selectedId = null
            searching -> resetSearch()
            model.calendar -> model.calendar = false
            else -> navigate(false)
        }
    }

    var handledJump by remember { mutableStateOf(0) }
    LaunchedEffect(filters, model.mySchedule, searching, jump) {
        if (jump == handledJump || results.isEmpty()) {
            list.requestScrollToItem(0)
        } else {
            val active = results.lastOrNull { it.start <= now && now < it.end }
            val target = active ?: results.firstOrNull { it.start > now }
            if (active == null) {
                val message = when {
                    target == null -> if (model.german) "Keine weiteren Veranstaltungen" else "No upcoming events"
                    model.german -> "Nächste Veranstaltung am " + target.start.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM. HH:mm"))
                    else -> "Next event on " + target.start.format(java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm", java.util.Locale.ENGLISH))
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
            if (!model.calendar && target != null) {
                list.scrollToItem(results.indexOfFirst { it.start == target.start && it.end > now })
            }
        }
        handledJump = jump
    }

    ModalNavigationDrawer(
        drawerState = drawer, gesturesEnabled = drawer.isOpen || (!model.calendar && detail == null),
        drawerContent = {
            Navigation(model, onSchedule = ::navigate, close = { scope.launch { drawer.close() } })
        }
    ) {
        AnimatedContent(
            targetState = detail,
            contentKey = { it?.id },
            modifier = Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.safeDrawing),
            transitionSpec = {
                val direction = if (targetState == null) -1 else 1
                val enter = fadeIn(tween(180)) + slideInHorizontally(tween(200)) { direction * it / 14 }
                val exit = fadeOut(tween(130)) + slideOutHorizontally(tween(160)) { -direction * it / 20 }
                enter togetherWith exit
            },
            label = "Event details"
        ) { page ->
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    when {
                        page != null -> {
                            IconButton(onClick = { model.selectedId = null }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, tr("Back", "Zurück"), tint = colors.onBackground)
                            }
                            Text(tr("Event", "Veranstaltung"), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        }
                        searching -> SearchBar(model, ::resetSearch)
                        else -> {
                            IconButton(onClick = { scope.launch { drawer.open() } }) {
                                Icon(Icons.Outlined.Menu, tr("Menu", "Menü"), Modifier.size(28.dp), tint = colors.onBackground)
                            }
                            val title = if (model.mySchedule) tr("My Schedule", "Mein Fahrplan") else tr("Schedule", "Fahrplan")
                            Text(title, Modifier.weight(1f).padding(start = 8.dp), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            val timeLabel = now.format(clockTime)
                            val jumpLabel = tr("Jump to current event", "Zur aktuellen Veranstaltung")
                            Column(
                                Modifier.clickable(role = Role.Button, onClickLabel = jumpLabel) {
                                    if (filters.day != null && filters.day != defaultDay) {
                                        model.filters = filters.copy(day = if (model.calendar) defaultDay else null)
                                    }
                                    jump++
                                }.padding(horizontal = 7.dp, vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(timeLabel, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                                Text(tr("Now", "Jetzt"), fontSize = 12.sp, color = colors.primary)
                            }
                            IconButton(onClick = { searching = true }) {
                                Icon(Icons.Outlined.Search, tr("Search", "Suchen"), tint = colors.onBackground)
                            }
                        }
                    }
                }
                if (page != null) {
                    EventPage(page, model)
                    return@Column
                }
                if (model.failed) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Update failed. Showing saved schedule.", "Aktualisierung fehlgeschlagen. Gespeicherter Fahrplan."),
                            Modifier.weight(1f), fontSize = 13.sp, color = colors.onSurfaceVariant)
                        Text(tr("Retry", "Erneut"), Modifier.clickable(role = Role.Button) { model.refresh() }.padding(10.dp),
                            color = colors.primary)
                    }
                }
                if (!searching) {
                    Column(Modifier.padding(start = 15.dp, end = 15.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        ViewModes(model) { showFilters = true }
                        DayFilters(calendarDay ?: filters.day, model.calendar) { model.filters = filters.copy(day = it) }
                    }
                }
                ActiveFilters(model)
                PullToRefreshBox(
                    model.loading, model::refresh, Modifier.fillMaxSize(), state = pullState,
                    indicator = {
                        if (model.loading) {
                            LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.primary, trackColor = colors.surface)
                        } else if (pullState.distanceFraction > 0f) {
                            PullToRefreshDefaults.Indicator(pullState, false, Modifier.align(Alignment.TopCenter),
                                containerColor = colors.surface, color = colors.primary)
                        }
                    }
                ) {
                    if (model.events.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    } else if (model.calendar && results.isNotEmpty()) {
                        ScheduleCalendar(results, model.favorites, now, jump) { model.selectedId = it.id }
                    } else {
                        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 15.dp),
                            state = list, verticalArrangement = Arrangement.spacedBy(15.dp)) {
                            if (results.isEmpty()) item { EmptyResults(model) }
                            items(results, key = { it.id }) { event ->
                                val expanded = event.id == expandedId
                                EventRow(event, model, now, expanded) {
                                    expandedId = if (expanded) null else event.id
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showFilters) {
        ModalBottomSheet(
            onDismissRequest = { showFilters = false }, containerColor = colors.background,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Filters", "Filter"), Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        color = colors.onBackground)
                    Text(if (results.size == 1) tr("Show 1 event", "1 anzeigen")
                        else tr("Show " + results.size + " events", results.size.toString() + " anzeigen"),
                        Modifier.clickable(role = Role.Button) { showFilters = false }.padding(10.dp), color = colors.primary)
                }
                ScheduleFilters(model)
            }
        }
    }
}

@Composable
private fun RowScope.SearchBar(model: ScheduleModel, close: () -> Unit) {
    val focus = remember { FocusRequester() }
    val hint = tr("Search schedule", "Fahrplan durchsuchen")
    val colors = MaterialTheme.colorScheme
    IconButton(onClick = close) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, tr("Back", "Zurück"), tint = colors.onBackground)
    }
    BasicTextField(value = model.filters.query, onValueChange = { model.filters = model.filters.copy(query = it) },
        modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = hint },
        textStyle = LocalTextStyle.current.copy(fontSize = 17.sp), cursorBrush = SolidColor(colors.primary),
        singleLine = true, decorationBox = { field ->
            Box {
                if (model.filters.query.isEmpty()) Text(hint, color = colors.onSurfaceVariant)
                field()
            }
        })
    if (model.filters.query.isNotEmpty()) {
        IconButton(onClick = { model.filters = model.filters.copy(query = "") }) {
            Icon(Icons.Outlined.Close, tr("Clear", "Löschen"), tint = colors.onBackground)
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun EmptyResults(model: ScheduleModel) {
    val text = if (model.mySchedule && model.favorites.isEmpty())
        tr("No favorite events yet", "Noch keine Favoriten") else tr("No matching events", "Keine passenden Veranstaltungen")
    Text(text, Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
}
