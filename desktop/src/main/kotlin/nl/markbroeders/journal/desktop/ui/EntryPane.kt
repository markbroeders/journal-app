package nl.markbroeders.journal.desktop.ui

import nl.markbroeders.journal.desktop.ui.components.weekdayDayMonth
import nl.markbroeders.journal.desktop.ui.components.HeaderHeight
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import nl.markbroeders.journal.desktop.ui.theme.ConfirmButton
import nl.markbroeders.journal.desktop.ui.theme.DestructiveButton
import nl.markbroeders.journal.desktop.ui.theme.JournalDialog
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider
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
        JournalDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this entry?") },
            text = { Text("Only this entry is removed from the day's note. The rest of the note stays as it is.") },
            confirmButton = {
                DestructiveButton("Delete") {
                    confirmDelete = null
                    controller.delete(entry.date, entry.key, entry.raw)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}

/** The pane's toolbar, level with the timeline's title: Open in Obsidian, newer and older day. */
@Composable
private fun DayBar(controller: AppController, day: TimelineDay) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(HeaderHeight)
            .padding(end = 16.dp, top = 18.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.Top,
    ) {
        Action(Icons.AutoMirrored.Outlined.OpenInNew, "Open the note in Obsidian") { controller.openInObsidian(day.date) }
        Box(Modifier.padding(horizontal = 6.dp, vertical = 10.dp).width(1.dp).height(20.dp).background(LocalJournalColors.current.line))
        Action(Icons.Outlined.KeyboardArrowUp, "Newer day (Alt+↑)", enabled = controller.hasNeighbourDay(day.date, newer = true)) {
            controller.showNeighbourDay(newer = true)
        }
        Action(Icons.Outlined.KeyboardArrowDown, "Older day (Alt+↓)", enabled = controller.hasNeighbourDay(day.date, newer = false)) {
            controller.showNeighbourDay(newer = false)
        }
    }
}

/** The day's heading on its page, its mood and star, and a line with the year, count and tags. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayHeading(controller: AppController, day: TimelineDay) {
    val colors = LocalJournalColors.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            weekdayDayMonth(day.date),
            style = JournalType.dayHeading,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false).testTag("day-title"),
        )
        day.mood?.let {
            Hint("Day mood: ${moodName(it)}") {
                Icon(moodIcon(it), contentDescription = "Day mood: ${moodName(it)}", tint = colors.amber, modifier = Modifier.padding(start = 12.dp).size(22.dp))
            }
        }
        if (day.starred) {
            Icon(Icons.Rounded.Star, contentDescription = "Starred day", tint = colors.amber, modifier = Modifier.padding(start = 8.dp).size(21.dp))
        }
    }
    val today = LocalDate.now()
    val count = day.entries.size
    val facts = listOfNotNull(
        when (day.date) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> null
        },
        "${day.date.year}",
        if (count == 1) "one entry" else "$count entries",
    ).joinToString(" · ")
    val tags = (day.tags + day.entries.flatMap { it.tags }).distinctBy { it.lowercase() }
    val meta = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)
    FlowRow(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(facts, style = meta, color = muted)
        tags.forEach { tag ->
            Text(
                "#$tag",
                style = meta.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { controller.searchTag(tag) }
                    .pointerHoverIcon(PointerIcon.Hand),
            )
        }
    }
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
            .padding(horizontal = 40.dp)
            .testTag("day-page"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = TextColumnWidth).fillMaxWidth()) {
            DayHeading(controller, day)
            entries.forEach { entry ->
                EntrySection(
                    controller,
                    state,
                    day,
                    entry,
                    Modifier.onGloballyPositioned { tops[entry.key] = it.positionInParent().y },
                    onDelete = { onDelete(entry) },
                )
            }
            // Room to scroll the last entry up to the top.
            Spacer(Modifier.height(maxOf(32.dp, with(density) { height.toDp() } - 240.dp)))
        }
    }
}

/**
 * One entry on the day's page, under a hairline: a quiet line with its time and fields (the
 * entry's mood only when it differs from the day's), Edit and Delete, its title as a heading, the text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntrySection(
    controller: AppController,
    state: IndexState,
    day: TimelineDay,
    entry: TimelineEntry,
    modifier: Modifier,
    onDelete: () -> Unit,
) {
    val colors = LocalJournalColors.current
    Column(modifier.fillMaxWidth().padding(top = 22.dp)) {
        HorizontalDivider(color = colors.line)
        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Fact(Icons.Outlined.Schedule, timeLabel(entry.key), strong = true)
                entry.mood?.takeIf { it != day.mood }?.let { Fact(moodIcon(it), moodName(it), tint = colors.amber, color = colors.amberText) }
                entry.location?.let { Fact(Icons.Outlined.Place, it) }
                entry.weather?.let { Fact(weatherIcon(it), it) }
                if (entry.mediaCount > 0) {
                    Fact(Icons.Outlined.PhotoCamera, "${entry.mediaCount} ${if (entry.mediaCount == 1) "photo" else "photos"}")
                }
            }
            Action(Icons.Outlined.Delete, "Delete entry", small = true, onClick = onDelete)
            Action(Icons.Outlined.Edit, "Edit entry", small = true) { controller.edit(entry.date, entry.key) }
        }
        if (entry.hasTitle) {
            Text(
                entry.title,
                style = JournalType.entryTitle.reading(),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        val body = entry.bodyAfterTitle
        Spacer(Modifier.height(if (entry.hasTitle) 10.dp else 12.dp))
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
        Spacer(Modifier.height(14.dp))
    }
}

/** One of an entry's facts on its page: a small icon and the text. */
@Composable
private fun Fact(
    icon: ImageVector,
    text: String,
    strong: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    color: Color = if (strong) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
            fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal,
            color = color,
            maxLines = 1,
        )
    }
}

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
    TooltipArea(tooltip = { Tooltip(label) }, tooltipPlacement = BesideAnchor) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(if (small) 34.dp else 40.dp)) {
            Icon(
                icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f),
                modifier = Modifier.size(if (small) 18.dp else 20.dp),
            )
        }
    }
}

/** [content] with [label] as a tooltip on hover. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Hint(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    TooltipArea(tooltip = { Tooltip(label) }, modifier = modifier, tooltipPlacement = BesideAnchor, content = content)
}

/**
 * Tooltips go under what they describe, or above it when there's no room below (the editor's
 * bottom toolbar). Never over it: a tooltip on top of its button takes the click, and the default
 * placement (under the mouse pointer) slides up over the pointer at the bottom of the window.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private object BesideAnchor : TooltipPlacement {
    @Composable
    override fun positionProvider(cursorPosition: Offset): PopupPositionProvider {
        val gap = with(LocalDensity.current) { 6.dp.roundToPx() }
        return remember(gap) {
            object : PopupPositionProvider {
                override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                    val x = (anchorBounds.center.x - popupContentSize.width / 2)
                        .coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width))
                    val below = anchorBounds.bottom + gap
                    val y = if (below + popupContentSize.height <= windowSize.height) below else anchorBounds.top - gap - popupContentSize.height
                    return IntOffset(x, y.coerceAtLeast(0))
                }
            }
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
