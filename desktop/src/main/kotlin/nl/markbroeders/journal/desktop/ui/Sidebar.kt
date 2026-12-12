package nl.markbroeders.journal.desktop.ui

import nl.markbroeders.journal.desktop.ui.theme.JournalType
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import nl.markbroeders.journal.data.EntryKey
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import nl.markbroeders.journal.data.SearchMatcher
import nl.markbroeders.journal.data.SearchQuery
import nl.markbroeders.journal.data.SearchText
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import nl.markbroeders.journal.data.TimelineDay
import nl.markbroeders.journal.data.TimelineEntry
import nl.markbroeders.journal.desktop.data.IndexState
import nl.markbroeders.journal.desktop.ui.components.EntryRow
import nl.markbroeders.journal.desktop.ui.components.ListHeader
import nl.markbroeders.journal.desktop.ui.components.ScreenHeader
import nl.markbroeders.journal.desktop.ui.components.weekdayDayMonth
import nl.markbroeders.journal.desktop.ui.components.monthYear
import nl.markbroeders.journal.desktop.ui.editor.EditorTarget
import nl.markbroeders.journal.desktop.ui.theme.LocalJournalColors
import java.time.LocalDate

/** One entry in the list, with its day and where it falls in the day. */
private data class Row(
    val day: TimelineDay,
    val entry: TimelineEntry,
    val first: Boolean,
    val last: Boolean,
)

/** The entries a search found, with the query they were found for (for the snippets). */
private class Found(val matcher: SearchMatcher, val rows: List<Row>)

/** The journal's timeline (newest first) with the search field above it. */
@Composable
fun Sidebar(controller: AppController, state: IndexState, modifier: Modifier) {
    val matcher = remember(controller.query) { SearchMatcher(SearchQuery.parse(controller.query)) }
    val all = remember(state.days) { rows(state, null) }
    // Searching runs off the UI thread, a moment after the last keystroke; until it's done the
    // previous results stay up.
    val found by produceState<Found?>(null, state, matcher) {
        if (matcher.isEmpty) {
            value = null
            return@produceState
        }
        delay(SEARCH_DELAY_MS)
        value = Found(matcher, withContext(Dispatchers.Default) { rows(state, matcher) })
    }
    val results = found.takeUnless { matcher.isEmpty }
    val rows = results?.rows ?: all
    val selected = when (val d = controller.detail) {
        is Detail.View -> d.date to d.key
        is Detail.Edit -> (d.session.target as? EditorTarget.Existing)?.let { it.date to it.key }
        Detail.None -> null
    }

    val listFocus = remember { FocusRequester() }

    Column(modifier) {
        ScreenHeader(
            title = "Journal",
            icon = Icons.AutoMirrored.Outlined.MenuBook,
            tint = MaterialTheme.colorScheme.primary,
            subtitle = weekdayDayMonth(LocalDate.now()),
        ) {
            Hint("Settings") {
                IconButton(onClick = { controller.showSettings = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
                }
            }
            Hint("New entry (Ctrl+N)") {
                FilledIconButton(
                    onClick = { controller.newEntry() },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "New entry (Ctrl+N)", modifier = Modifier.size(22.dp))
                }
            }
        }
        SearchField(controller) {
            // ↓ or Enter in the search field: into the results, opening the first unless one is open.
            if (rows.isEmpty() || (!matcher.isEmpty && results == null)) return@SearchField false
            if (rows.none { selected == (it.day.date to it.entry.key) }) controller.select(rows[0].day.date, rows[0].entry.key)
            runCatching { listFocus.requestFocus() }
            true
        }
        if (results != null) {
            Text(
                when (val n = rows.size) {
                    0 -> "No entries found"
                    1 -> "1 entry"
                    else -> "$n entries"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, top = 8.dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.folderMissing -> Message(
                    "There's no ${state.settings?.journalFolder ?: "journal"} folder in this vault yet. " +
                        "It's created with the first entry, or choose another folder in Settings.",
                )
                state.days.isEmpty() -> Message("No entries yet. Press + (or Ctrl+N) to write the first one.")
                else -> Timeline(controller, rows, results?.matcher, selected, listFocus)
            }
        }
    }
}

/** What the list shows: month headers and entries, in order (their place is the item's index). */
private sealed interface Item {
    val key: String
    data class Month(val text: String, override val key: String) : Item
    data class Entry(val row: Row) : Item {
        override val key = "${row.day.date}-${row.entry.key.time}-${row.entry.key.ordinal}"
    }
}

private fun items(rows: List<Row>): List<Item> = buildList {
    var month: Pair<Int, Int>? = null
    for (row in rows) {
        val m = row.day.date.year to row.day.date.monthValue
        if (m != month && row.first) {
            month = m
            add(Item.Month(monthYear(row.day.date), "month-$m"))
        }
        add(Item.Entry(row))
    }
}

/**
 * The timeline. It takes the keyboard focus as a whole: ↑/↓ move the selection (opening that
 * entry), Home/End go to the newest/oldest, Enter edits; the selected row is kept in view.
 */
@Composable
private fun Timeline(
    controller: AppController,
    rows: List<Row>,
    matcher: SearchMatcher?,
    selected: Pair<LocalDate, EntryKey>?,
    focus: FocusRequester,
) {
    val highlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    val list = rememberLazyListState()
    val items = remember(rows) { items(rows) }
    var focused by remember { mutableStateOf(false) }
    // The ring shows while the list is used with the keyboard, not after a click.
    var keyboard by remember { mutableStateOf(false) }
    var clicked by remember { mutableStateOf(false) }
    val selectedIndex = rows.indexOfFirst { selected == (it.day.date to it.entry.key) }

    fun selectRow(i: Int) {
        val row = rows.getOrNull(i) ?: return
        controller.select(row.day.date, row.entry.key)
    }

    LaunchedEffect(matcher) { list.scrollToItem(0) }
    // Keep the selected entry in view (also when it was chosen in the pane, e.g. Alt+↓).
    LaunchedEffect(selected, items) {
        val index = items.indexOfFirst { it is Item.Entry && selected == (it.row.day.date to it.row.entry.key) }
        if (index < 0) return@LaunchedEffect
        val info = list.layoutInfo
        val shown = info.visibleItemsInfo.firstOrNull { it.index == index }
        when {
            shown == null || shown.offset < info.viewportStartOffset -> {
                // From above, or out of sight: put it at the top, with its month header if it has one.
                list.animateScrollToItem(if (index > 0 && items[index - 1] is Item.Month) index - 1 else index)
            }
            shown.offset + shown.size > info.viewportEndOffset -> list.animateScrollBy((shown.offset + shown.size - info.viewportEndOffset).toFloat())
        }
    }

    LazyColumn(
        state = list,
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.isAltPressed || event.isCtrlPressed) return@onPreviewKeyEvent false
                keyboard = true
                when (event.key) {
                    Key.DirectionDown -> { selectRow(if (selectedIndex < 0) 0 else (selectedIndex + 1).coerceAtMost(rows.lastIndex)); true }
                    Key.DirectionUp -> { selectRow(if (selectedIndex < 0) 0 else (selectedIndex - 1).coerceAtLeast(0)); true }
                    Key.MoveHome -> { selectRow(0); true }
                    Key.MoveEnd -> { selectRow(rows.lastIndex); true }
                    Key.Enter, Key.NumPadEnter -> {
                        rows.getOrNull(selectedIndex)?.let { controller.edit(it.day.date, it.entry.key) }
                        true
                    }
                    else -> false
                }
            }
            .focusRequester(focus)
            .onFocusChanged {
                focused = it.isFocused
                // Coming in from the search field (↓, Enter) or Tab counts as keyboard use.
                if (it.isFocused && !clicked) keyboard = true
                clicked = false
            }
            .focusable()
            .testTag("timeline"),
    ) {
        items(items, key = { it.key }) { item ->
            when (item) {
                is Item.Month -> ListHeader(item.text)
                is Item.Entry -> {
                    val row = item.row
                    EntryRow(
                        day = row.day,
                        entry = row.entry,
                        firstOfDay = row.first,
                        lastOfDay = row.last,
                        // Snippets only for the rows on screen.
                        preview = matcher?.let { m -> remember(row.entry, m, highlight) { snippet(row.entry, m, highlight) } },
                        selected = selected == (row.day.date to row.entry.key),
                        focused = focused && keyboard,
                        onClick = {
                            keyboard = false
                            clicked = true
                            runCatching { focus.requestFocus() }
                            controller.select(row.day.date, row.entry.key)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(controller: AppController, onEnterResults: () -> Boolean) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(controller.searchFocusRequests) { if (controller.searchFocusRequests > 0) focus.requestFocus() }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LocalJournalColors.current.chip,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            .height(40.dp),
    ) {
        Row(Modifier.padding(start = 12.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = muted, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                if (controller.query.isEmpty()) {
                    Hint("Words, \"phrases\" or #tags") {
                        Text("Search", style = MaterialTheme.typography.bodyMedium, color = muted)
                    }
                }
                BasicTextField(
                    value = controller.query,
                    onValueChange = { controller.query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .testTag("search")
                        .onPreviewKeyEvent {
                            when {
                                it.type != KeyEventType.KeyDown -> false
                                it.key == Key.Escape && controller.query.isNotEmpty() -> {
                                    controller.query = ""
                                    true
                                }
                                it.key == Key.DirectionDown || it.key == Key.Enter || it.key == Key.NumPadEnter -> onEnterResults()
                                else -> false
                            }
                        },
                )
            }
            if (controller.query.isNotEmpty()) {
                IconButton(onClick = { controller.query = "" }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = muted, modifier = Modifier.size(18.dp))
                }
            } else {
                KeyCap("Ctrl F")
            }
        }
    }
}

/** A keyboard shortcut drawn as a key: `Ctrl F`. */
@Composable
private fun KeyCap(keys: String) {
    val colors = LocalJournalColors.current
    Text(
        keys,
        style = JournalType.meta.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .border(1.dp, colors.tagBorder, RoundedCornerShape(5.dp))
            .background(colors.card, RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** The list's rows: every entry, or the ones [matcher] finds (in the words the index prepared). */
private fun rows(state: IndexState, matcher: SearchMatcher?): List<Row> =
    state.days.flatMap { day ->
        val entries = if (matcher == null) {
            day.entries
        } else {
            val texts = state.searchTexts[day.date]
            day.entries.filterIndexed { i, entry ->
                val text = texts?.getOrNull(i) ?: SearchText(listOfNotNull(entry.text, entry.location).joinToString("\n"))
                matcher.matches(text, if (matcher.query.tags.isEmpty()) emptyList() else entry.tags + day.tags)
            }
        }
        entries.mapIndexed { i, entry -> Row(day, entry, first = i == 0, last = i == entries.lastIndex) }
    }

private const val SEARCH_DELAY_MS = 60L

/**
 * The entry's preview with the matches marked: the text from a little before the first match
 * (the title stays the title when there is one), like the Android app's search snippets.
 */
private fun snippet(entry: TimelineEntry, matcher: SearchMatcher, highlight: androidx.compose.ui.graphics.Color): AnnotatedString? {
    val text = if (entry.hasTitle) entry.text.substringAfter(entry.title, "").trim() else entry.text
    val flat = text.replace(Regex("""\s+"""), " ")
    val ranges = matcher.highlights(flat)
    if (ranges.isEmpty()) return null
    val start = ranges.first().first.let { first ->
        if (first < SNIPPET_LEAD) 0 else flat.lastIndexOf(' ', first - SNIPPET_LEAD).let { if (it < 0) 0 else it + 1 }
    }
    return buildAnnotatedString {
        if (start > 0) append("…")
        val offset = length - start
        append(flat.substring(start))
        for (range in ranges) if (range.first >= start) {
            addStyle(SpanStyle(background = highlight, fontWeight = FontWeight.SemiBold), range.first + offset, range.last + 1 + offset)
        }
    }
}

private const val SNIPPET_LEAD = 30
