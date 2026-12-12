package nl.markbroeders.journal.desktop.ui

import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import nl.markbroeders.journal.data.EntryKey
import nl.markbroeders.journal.data.TimelineDay
import nl.markbroeders.journal.data.TimelineEntry
import nl.markbroeders.journal.desktop.Platform
import nl.markbroeders.journal.desktop.data.IndexState
import nl.markbroeders.journal.desktop.ui.components.MarkdownView
import nl.markbroeders.journal.desktop.ui.components.MetaChip
import nl.markbroeders.journal.desktop.ui.components.TagChip
import nl.markbroeders.journal.desktop.ui.components.longDate
import nl.markbroeders.journal.desktop.ui.components.moodIcon
import nl.markbroeders.journal.desktop.ui.components.moodName
import nl.markbroeders.journal.desktop.ui.components.timeLabel
import nl.markbroeders.journal.desktop.ui.components.weatherIcon
import nl.markbroeders.journal.desktop.ui.editor.TextColumnWidth
import nl.markbroeders.journal.desktop.ui.theme.JournalType
import nl.markbroeders.journal.desktop.ui.theme.LocalJournalColors
import nl.markbroeders.journal.desktop.ui.theme.reading
import java.time.LocalDate

/**
 * The whole day, read like a page: its entries from the start of the day to the end, each with its
 * title as a heading, with the [selected] entry scrolled into view. The bar on top has the date, the
 * day's mood and star, Open in Obsidian and the newer/older day arrows (Alt+↑/↓).
 */
@Composable
fun DayPane(controller: AppController, state: IndexState, date: LocalDate, selected: EntryKey) {
    val day = state.day(date)
    if (day == null) {
        if (state.loading) return
        Placeholder("This day's note is no longer there. It may have been changed or removed in Obsidian.")
        return
    }
    var confirmDelete by remember { mutableStateOf<TimelineEntry?>(null) }

    Column(Modifier.fillMaxSize()) {
        DayBar(controller, day)
        // A new day starts at the top with its own scroll position.
        key(date) { DayPage(controller, state, day, selected, onDelete = { confirmDelete = it }) }
    }

    confirmDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this entry?") },
            text = { Text("Only this entry is removed from the day's note. The rest of the note stays as it is.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    controller.delete(entry.date, entry.key, entry.raw)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DayBar(controller: AppController, day: TimelineDay) {
    val colors = LocalJournalColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                longDate(day.date),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f, fill = false).testTag("day-title"),
            )
            day.mood?.let {
                Icon(
                    moodIcon(it),
                    contentDescription = "Day mood: ${moodName(it)}",
                    tint = colors.amber,
                    modifier = Modifier.padding(start = 10.dp).size(20.dp),
                )
            }
            if (day.starred) {
                Icon(Icons.Rounded.Star, contentDescription = "Starred day", tint = colors.amber, modifier = Modifier.padding(start = 6.dp).size(20.dp))
            }
        }
        Action(Icons.AutoMirrored.Outlined.OpenInNew, "Open the note in Obsidian") { controller.openInObsidian(day.date) }
        Action(Icons.Outlined.KeyboardArrowUp, "Newer day (Alt+↑)", enabled = controller.hasNeighbourDay(day.date, newer = true)) {
            controller.showNeighbourDay(newer = true)
        }
        Action(Icons.Outlined.KeyboardArrowDown, "Older day (Alt+↓)", enabled = controller.hasNeighbourDay(day.date, newer = false)) {
            controller.showNeighbourDay(newer = false)
        }
    }
    HorizontalDivider(color = LocalJournalColors.current.line)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayPage(
    controller: AppController,
    state: IndexState,
    day: TimelineDay,
    selected: EntryKey,
    onDelete: (TimelineEntry) -> Unit,
) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    // Where each entry starts on the page, to scroll to the selected one; the page's visible height.
    val tops = remember { mutableStateMapOf<EntryKey, Float>() }
    var height by remember { mutableStateOf(0) }
    var placed by remember { mutableStateOf(false) }
    // The page reads from the start of the day: the untimed part first, then by time.
    val entries = day.entries.asReversed()

    LaunchedEffect(selected) {
        val top = snapshotFlow { tops[selected] }.filterNotNull().first()
        val target = if (selected == entries.first().key) 0 else (top - with(density) { 12.dp.toPx() }).toInt()
        // Opening a day jumps to the entry; another entry of the same day scrolls there.
        if (placed) scroll.animateScrollTo(target) else scroll.scrollTo(target)
        placed = true
    }

    Column(
        Modifier
            .fillMaxSize()
            .onSizeChanged { height = it.height }
            .verticalScroll(scroll)
            .padding(horizontal = 32.dp)
            .testTag("day-page"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = TextColumnWidth).fillMaxWidth()) {
            entries.forEachIndexed { i, entry ->
                if (i > 0) {
                    Spacer(Modifier.height(36.dp))
                    HorizontalDivider(color = LocalJournalColors.current.line)
                }
                EntrySection(
                    controller,
                    state,
                    entry,
                    Modifier.onGloballyPositioned { tops[entry.key] = it.positionInParent().y },
                    onDelete = { onDelete(entry) },
                )
            }
            val tags = (day.tags + day.entries.flatMap { it.tags }).distinctBy { it.lowercase() }
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(32.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { tag -> TagChip(tag) { controller.searchTag(tag) } }
                }
            }
            // Room to scroll the last entry up to the top.
            Spacer(Modifier.height(maxOf(32.dp, with(density) { height.toDp() } - 240.dp)))
        }
    }
}

/** One entry on the day's page: its time and fields, its title as a heading, the text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntrySection(
    controller: AppController,
    state: IndexState,
    entry: TimelineEntry,
    modifier: Modifier,
    onDelete: () -> Unit,
) {
    val colors = LocalJournalColors.current
    Column(modifier.fillMaxWidth().padding(top = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MetaChip(Icons.Outlined.Schedule, timeLabel(entry.key))
                entry.mood?.let {
                    MetaChip(moodIcon(it), moodName(it), background = colors.amberSoft, content = colors.amberText, iconTint = colors.amber)
                }
                entry.location?.let { MetaChip(Icons.Outlined.Place, it) }
                entry.weather?.let { MetaChip(weatherIcon(it), it) }
                if (entry.mediaCount > 0) {
                    MetaChip(Icons.Outlined.PhotoCamera, "${entry.mediaCount} ${if (entry.mediaCount == 1) "photo" else "photos"}")
                }
            }
            Action(Icons.Outlined.Delete, "Delete entry", small = true, onClick = onDelete)
            Action(Icons.Outlined.Edit, "Edit entry", small = true) { controller.edit(entry.date, entry.key) }
        }
        if (entry.hasTitle) {
            Text(
                entry.title,
                style = TextStyleTitle.reading(),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
        val body = entry.bodyAfterTitle
        Spacer(Modifier.height(if (entry.hasTitle) 10.dp else 16.dp))
        if (body.isNotBlank()) {
            SelectionContainer {
                MarkdownView(
                    body,
                    resolveMedia = state::resolve,
                    onOpenPhoto = { Platform.open(it.path) },
                    onOpenDate = controller::openDate,
                    onTag = controller::searchTag,
                )
            }
        } else if (!entry.hasTitle) {
            Text("No text.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** An entry's title on the day's page, set in the reading font. */
private val TextStyleTitle = JournalType.title.copy(fontSize = 26.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold)

/** What the pane shows with nothing selected. */
@Composable
fun EmptyPane(controller: AppController) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "Pick an entry on the left, or write a new one.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { controller.newEntry() }) { Text("New entry") }
                OutlinedButton(onClick = { controller.newEntry(LocalDate.now().minusDays(1)) }) { Text("For yesterday") }
            }
            Text(
                "Ctrl+N new entry · Ctrl+S save · Esc cancel · Ctrl+F search · Ctrl+E edit · ↑↓ move · Alt+↑↓ day",
                style = JournalType.meta,
                color = LocalJournalColors.current.faint,
            )
        }
    }
}

@Composable
fun Placeholder(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Action(icon: ImageVector, label: String, enabled: Boolean = true, small: Boolean = false, onClick: () -> Unit) {
    TooltipArea(tooltip = { Tooltip(label) }) {
        IconButton(onClick = onClick, enabled = enabled, modifier = if (small) Modifier.size(36.dp) else Modifier) {
            Icon(
                icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f),
                modifier = if (small) Modifier.size(20.dp) else Modifier,
            )
        }
    }
}

@Composable
fun Tooltip(text: String) {
    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }
}
