package com.vknxworks.binctrl.ui.upcoming

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vknxworks.binctrl.R
import com.vknxworks.binctrl.data.guide.Guide
import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.model.Collection
import com.vknxworks.binctrl.data.model.Event
import com.vknxworks.binctrl.data.model.Fraction
import com.vknxworks.binctrl.data.model.Organisation
import com.vknxworks.binctrl.data.model.parseDay
import com.vknxworks.binctrl.data.settings.AppSettings
import com.vknxworks.binctrl.ui.common.AddressHeader
import com.vknxworks.binctrl.ui.common.Format
import com.vknxworks.binctrl.ui.common.FractionBadge
import com.vknxworks.binctrl.ui.common.IconTile
import com.vknxworks.binctrl.ui.common.NoData
import com.vknxworks.binctrl.ui.common.dial
import com.vknxworks.binctrl.ui.common.openUrl
import com.vknxworks.binctrl.ui.common.rememberShown
import com.vknxworks.binctrl.ui.common.rememberToday
import com.vknxworks.binctrl.ui.components.CtrlAlertDialog
import com.vknxworks.binctrl.ui.components.CtrlCard
import com.vknxworks.binctrl.ui.components.CtrlHeroCard
import com.vknxworks.binctrl.ui.components.Group
import com.vknxworks.binctrl.ui.components.GroupItem
import com.vknxworks.binctrl.ui.components.GroupRow
import com.vknxworks.binctrl.ui.components.MessageView
import com.vknxworks.binctrl.ui.components.bottomClearance
import com.vknxworks.binctrl.ui.nav.CalendarRoute
import com.vknxworks.binctrl.ui.nav.LocalNavigator
import com.vknxworks.binctrl.ui.nav.UiState
import com.vknxworks.binctrl.ui.nav.UpcomingRoute
import com.vknxworks.binctrl.ui.nav.rememberTabScrollState
import com.vknxworks.binctrl.ui.theme.CtrlColors
import com.vknxworks.binctrl.ui.theme.Gutter
import java.time.LocalDate

/**
 * Upcoming: the next collection large on top (with its fractions' logos), changes (moved for a holiday,
 * cancelled) in their own card, then every collection day of the coming weeks, and the waste company at the end.
 */
@Composable
fun UpcomingScreen() {
    val shown = rememberShown()
    val today = rememberToday()
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding()) { AddressHeader(shown) }
        if (NoData(shown)) return@Column
        val d = shown.data ?: return@Column
        Column(Modifier.fillMaxSize().verticalScroll(rememberTabScrollState(UpcomingRoute))) {
            Upcoming(d, shown.settings, today)
            Spacer(Modifier.bottomClearance())
        }
    }
}

private fun visible(c: Collection, p: AppSettings) = !c.isEvent || p.showEvents

@Composable
private fun Upcoming(d: AddressData, p: AppSettings, today: LocalDate) {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    var event by remember { mutableStateOf<Event?>(null) }
    val end = today.plusDays(7L * p.upcomingWeeks)
    val days = d.daysFrom(today).filter { it <= end && d.on(it).any { c -> visible(c, p) } }

    // The next collection, large.
    val next = days.firstOrNull { day -> d.on(day).any { !it.isCancelled && !it.isEvent } }
    if (next != null) {
        Hero(d, next, today)
    } else if (days.isEmpty()) {
        MessageView(
            Icons.Outlined.Delete,
            stringResource(R.string.no_collections),
            stringResource(if (d.collections.isEmpty()) R.string.no_collections_body else R.string.nothing_coming),
            Modifier.padding(vertical = 8.dp),
        )
    }

    // Changes in the coming weeks (a replacement day shows once, with the day it replaces).
    val changes = d.collections.filter { c ->
        val day = c.day
        c.isChanged && day != null && day >= today && day <= end &&
            !(c.movedFrom != null && d.collections.any { o -> o.movedTo == c.date && o.fraction == c.fraction })
    }
    if (changes.isNotEmpty()) {
        Group(stringResource(R.string.changes)) {
            for (c in changes) {
                val fr = d.fraction(c.fraction) ?: Fraction()
                val from = c.day?.let { Format.dateLabel(context, it) }.orEmpty()
                val line = when {
                    c.movedTo != null -> parseDay(c.movedTo)?.let { "$from → ${Format.dateLabel(context, it)}" } ?: stringResource(R.string.day_cancelled, from)
                    c.movedFrom != null -> parseDay(c.movedFrom)?.let { "${Format.dateLabel(context, it)} → $from" } ?: from
                    else -> from
                }
                val why = c.reason.get()
                GroupItem(
                    onClick = {
                        UiState.showDay.value = c.day ?: today
                        nav.selectTab(CalendarRoute)
                    },
                    leading = { FractionBadge(fr, 32.dp) },
                ) {
                    Text("${fr.name.get()} · $line", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = CtrlColors.Text)
                    if (why.isNotEmpty()) Text(why, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Warning)
                }
            }
        }
    }

    // Every day of the coming weeks.
    for (day in days.filter { it != next }) {
        val items = d.on(day).filter { visible(it, p) }
        val title = if (day.toEpochDay() - today.toEpochDay() < 7) "${Format.relativeDay(context, day, today)} · ${Format.dateLabel(context, day)}" else Format.dateLong(context, day)
        Group(title) {
            for (c in items) CollectionRow(d, c) { event = it }
        }
    }
    if (days.isNotEmpty()) {
        TextButton(onClick = { nav.selectTab(CalendarRoute) }, modifier = Modifier.padding(horizontal = Gutter)) {
            Text(stringResource(R.string.whole_calendar), color = CtrlColors.AccentText)
        }
    }

    d.organisation?.let { OrganisationGroup(it) }
    event?.let { EventDialog(it) { event = null } }
}

/** The next collection: "Tomorrow", the date, the fractions with their logos. */
@Composable
private fun Hero(d: AddressData, day: LocalDate, today: LocalDate) {
    val context = LocalContext.current
    val n = day.toEpochDay() - today.toEpochDay()
    CtrlCard(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 6.dp), padding = PaddingValues(18.dp)) {
        CtrlHeroCard(stringResource(R.string.next_collection).uppercase(), meta = if (n >= 2) Format.inDays(context, n) else null) {
            Column {
                Text(Format.relativeDay(context, day, today), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold), color = CtrlColors.Text)
                Text(Format.dateLong(context, day), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (c in d.on(day).filter { !it.isCancelled && !it.isEvent }) {
                    val fr = d.fraction(c.fraction) ?: Fraction()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FractionBadge(fr, 44.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(fr.name.get(), style = MaterialTheme.typography.titleMedium, color = CtrlColors.Text)
                            changeNote(c)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Warning) }
                        }
                    }
                }
            }
        }
    }
}

/** "Moved to Wed 8 Apr · Public holiday", "Instead of Mon 6 Apr · Public holiday", "Cancelled". */
@Composable
fun changeNote(c: Collection): String? {
    val context = LocalContext.current
    val why = c.reason.get()
    fun withWhy(s: String) = if (why.isEmpty()) s else "$s · $why"
    c.movedTo?.let { to ->
        return withWhy(parseDay(to)?.let { context.getString(R.string.moved_to, Format.dateLabel(context, it)) } ?: context.getString(R.string.cancelled))
    }
    c.movedFrom?.let { from ->
        return withWhy(parseDay(from)?.let { context.getString(R.string.instead_of, Format.dateLabel(context, it)) } ?: context.getString(R.string.changed))
    }
    return null
}

/**
 * One collection as a row: the fraction's badge, its name and what changed (cancelled ones struck through).
 * Events have an info badge; tapping one shows it.
 */
@Composable
fun CollectionRow(d: AddressData, c: Collection, onEvent: (Event) -> Unit) {
    val e = c.event
    if (e != null) {
        GroupItem(onClick = { onEvent(e) }, leading = { IconTile(Icons.Outlined.Info, CtrlColors.AccentText, com.vknxworks.binctrl.ui.theme.PulseColors.Tile) }) {
            Text(e.title.get(), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = CtrlColors.Text)
            val intro = e.introduction.get()
            if (intro.isNotEmpty()) Text(Guide.plain(intro), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    val fr = d.fraction(c.fraction) ?: Fraction()
    GroupItem(
        leading = { FractionBadge(fr) },
        trailing = if (c.isChanged) ({ Icon(Icons.Outlined.WarningAmber, null, Modifier.size(20.dp), tint = CtrlColors.Warning) }) else null,
    ) {
        Text(
            fr.name.get(),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
                textDecoration = if (c.isCancelled) TextDecoration.LineThrough else null,
            ),
            color = if (c.isCancelled) CtrlColors.Muted else CtrlColors.Text,
        )
        changeNote(c)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Warning) }
    }
}

/** An event's details: title, introduction, description and its link. */
@Composable
fun EventDialog(e: Event, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val body = listOf(e.introduction.get(), e.description.get()).filter { it.isNotEmpty() }.joinToString("\n\n")
    val link = e.link.get()
    CtrlAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(e.title.get(), style = MaterialTheme.typography.titleLarge) },
        text = { Text(Guide.plain(body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            if (link.startsWith("https://") || link.startsWith("http://")) {
                TextButton(onClick = { openUrl(context, link); onDismiss() }) { Text(stringResource(R.string.more_info)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            }
        },
        dismissButton = if (link.startsWith("http")) ({ TextButton(onClick = onDismiss) { Text(stringResource(R.string.close), color = CtrlColors.Text) } }) else null,
    )
}

/** The waste company: who collects here, and where to call when your waste wasn't collected. */
@Composable
fun OrganisationGroup(o: Organisation) {
    val context = LocalContext.current
    val url = o.url.get()
    val nc = o.notCollectedUrl.get()
    Group(stringResource(R.string.your_waste_company)) {
        if (url.startsWith("http")) {
            GroupRow(o.name, url.removePrefix("https://").removePrefix("http://").trimEnd('/'), Icons.Outlined.Language, showChevron = true, onClick = { openUrl(context, url) })
        } else {
            GroupRow(o.name, icon = Icons.Outlined.Language)
        }
        if (o.phone.isNotEmpty() || nc.startsWith("http")) {
            val sub = listOf(o.phone, o.phoneInfo.get()).filter { it.isNotEmpty() }.joinToString(" · ")
            GroupRow(stringResource(R.string.waste_not_collected), sub, Icons.Outlined.Call, showChevron = true, onClick = {
                if (nc.startsWith("http")) openUrl(context, nc) else dial(context, o.phone)
            })
            if (o.phone.isNotEmpty() && nc.startsWith("http")) {
                GroupRow(stringResource(R.string.call_x, o.phone), icon = Icons.Outlined.Call, showChevron = true, onClick = { dial(context, o.phone) })
            }
        }
    }
}
