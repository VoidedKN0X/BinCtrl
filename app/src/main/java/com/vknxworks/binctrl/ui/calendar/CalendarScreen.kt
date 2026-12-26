package com.vknxworks.binctrl.ui.calendar

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.binctrl.R
import com.vknxworks.binctrl.container
import com.vknxworks.binctrl.data.ChosenFile
import com.vknxworks.binctrl.data.Ics
import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.guide.Guide
import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.model.Event
import com.vknxworks.binctrl.data.model.parseDay
import com.vknxworks.binctrl.ui.common.AddressHeader
import com.vknxworks.binctrl.ui.common.Format
import com.vknxworks.binctrl.ui.common.FractionBadge
import com.vknxworks.binctrl.ui.common.NoData
import com.vknxworks.binctrl.ui.common.hexColor
import com.vknxworks.binctrl.ui.common.rememberShown
import com.vknxworks.binctrl.ui.common.rememberToday
import com.vknxworks.binctrl.ui.common.toast
import com.vknxworks.binctrl.ui.components.CtrlCard
import com.vknxworks.binctrl.ui.components.CtrlSecondaryButton
import com.vknxworks.binctrl.ui.components.CtrlSquareButton
import com.vknxworks.binctrl.ui.components.Group
import com.vknxworks.binctrl.ui.components.GroupRow
import com.vknxworks.binctrl.ui.components.bottomClearance
import com.vknxworks.binctrl.ui.lock.AppLock
import com.vknxworks.binctrl.ui.nav.CalendarRoute
import com.vknxworks.binctrl.ui.nav.UiState
import com.vknxworks.binctrl.ui.nav.rememberTabScrollState
import com.vknxworks.binctrl.ui.theme.CtrlColors
import com.vknxworks.binctrl.ui.theme.Gutter
import com.vknxworks.binctrl.ui.upcoming.CollectionRow
import com.vknxworks.binctrl.ui.upcoming.EventDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/**
 * Calendar: a month at a time (buttons or swipe), each day with a dot in the colour of every fraction collected
 * (a mark on changed days), the chosen day's collections below, the month's fractions with how often they come,
 * and the calendar as an .ics file for a calendar app.
 */
@Composable
fun CalendarScreen() {
    val shown = rememberShown()
    val today = rememberToday()
    var month by rememberSaveable { mutableStateOf(today.withDayOfMonth(1).toString()) }
    var selected by rememberSaveable { mutableStateOf(today.toString()) }
    // A reminder or a change in Upcoming asked for a day.
    val ask by UiState.showDay.collectAsStateWithLifecycle()
    LaunchedEffect(ask) {
        ask?.let {
            month = it.withDayOfMonth(1).toString()
            selected = it.toString()
            UiState.showDay.value = null
        }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding()) { AddressHeader(shown) }
        if (NoData(shown)) return@Column
        val d = shown.data ?: return@Column
        val a = shown.address ?: return@Column
        Column(Modifier.fillMaxSize().verticalScroll(rememberTabScrollState(CalendarRoute))) {
            Month(
                d, LocalDate.parse(month), LocalDate.parse(selected), today, shown.settings.showEvents,
                onMonth = { m, s -> month = m.toString(); selected = s.toString() },
            )
            CalendarAppGroup(a, d, shown.settings.showEvents)
            Spacer(Modifier.bottomClearance())
        }
    }
}

@Composable
private fun Month(d: AddressData, m: LocalDate, sel: LocalDate, today: LocalDate, showEvents: Boolean, onMonth: (LocalDate, LocalDate) -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var event by androidx.compose.runtime.remember { mutableStateOf<Event?>(null) }
    val lo = (parseDay(d.from) ?: today).withDayOfMonth(1)
    val hi = parseDay(d.until) ?: today
    fun go(n: LocalDate) {
        if (n < lo || n > hi) return
        onMonth(n, n)
    }

    // Month and the arrows.
    Row(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(Format.monthTitle(context, m), style = MaterialTheme.typography.titleLarge, color = CtrlColors.Text, modifier = Modifier.weight(1f))
        if (m != today.withDayOfMonth(1)) {
            CtrlSecondaryButton(onClick = { onMonth(today.withDayOfMonth(1), today) }) { Text(stringResource(R.string.today)) }
            Spacer(Modifier.width(8.dp))
        }
        CtrlSquareButton(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.previous_month), { go(m.minusMonths(1)) }, enabled = m > lo)
        Spacer(Modifier.width(8.dp))
        CtrlSquareButton(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.next_month), { go(m.plusMonths(1)) }, enabled = m.plusMonths(1) <= hi)
    }

    // The grid: weekdays, then 5 or 6 weeks from Monday. Swipe sideways for the next or previous month.
    CtrlCard(
        Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp).pointerInput(m) {
            var total = 0f
            detectHorizontalDragGestures(
                onDragStart = { total = 0f },
                onDragEnd = {
                    if (total < -120f) go(m.plusMonths(1)) else if (total > 120f) go(m.minusMonths(1))
                },
            ) { _, dx -> total += dx }
        },
        padding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            for (dow in DayOfWeek.entries) {
                Text(Format.weekdayShort(context, dow), style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = MaterialTheme.typography.labelMedium.fontSize * 0.6f, maxFontSize = MaterialTheme.typography.labelMedium.fontSize, stepSize = 1.sp))
            }
        }
        Spacer(Modifier.height(6.dp))
        val start = m.minusDays((m.dayOfWeek.value - 1).toLong())
        val weeks = ((m.dayOfWeek.value - 1 + m.lengthOfMonth()) + 6) / 7
        for (w in 0 until weeks) {
            Row(Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val day = start.plusDays((w * 7 + i).toLong())
                    val items = d.on(day)
                    val changed = items.any { it.isChanged }
                    val dots = items.filter { !it.isCancelled && (!it.isEvent || showEvents) }.take(4)
                    val inside = day.month == m.month
                    val isSel = day == sel
                    val label = if (items.isEmpty()) Format.dateLong(context, day) else Format.dateLong(context, day) + ": " + items.mapNotNull { d.fraction(it.fraction)?.name?.get() ?: it.event?.title?.get() }.joinToString(", ")
                    Column(
                        Modifier
                            .weight(1f)
                            .aspectRatio(0.9f)
                            .padding(2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .then(if (isSel) Modifier.background(CtrlColors.Accent.copy(alpha = 0.28f)) else Modifier)
                            .then(if (day == today) Modifier.border(1.5.dp, CtrlColors.AccentText, RoundedCornerShape(12.dp)) else Modifier)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val mo = if (day.withDayOfMonth(1) != m && day >= lo && day <= hi) day.withDayOfMonth(1) else m
                                onMonth(mo, day)
                            }
                            .semantics { contentDescription = label },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            day.dayOfMonth.toString(),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (day == today || isSel) FontWeight.Bold else FontWeight.Normal),
                            color = when {
                                changed -> CtrlColors.Warning
                                inside -> CtrlColors.Text
                                else -> CtrlColors.Muted.copy(alpha = 0.5f)
                            },
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(Modifier.height(7.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            for (c in dots) {
                                val col = if (c.isEvent) CtrlColors.Muted else hexColor(d.fraction(c.fraction)?.color ?: "")
                                Box(Modifier.size(7.dp).clip(CircleShape).background(if (inside) col else col.copy(alpha = 0.45f)))
                            }
                        }
                    }
                }
            }
        }
    }

    // The chosen day.
    if (sel.withDayOfMonth(1) == m) {
        val items = d.on(sel).filter { !it.isEvent || showEvents }
        val title = when (sel.toEpochDay() - today.toEpochDay()) {
            in -1..1 -> "${Format.relativeDay(context, sel, today)} · ${Format.dateLong(context, sel)}"
            else -> Format.dateLong(context, sel)
        }
        Group(title) {
            if (items.isEmpty()) GroupRow(stringResource(R.string.nothing_collected), icon = Icons.Outlined.CheckCircle)
            for (c in items) CollectionRow(d, c) { event = it }
        }
    }

    // The month's fractions, with how often they come.
    val seen = d.collections.filter { it.day?.withDayOfMonth(1) == m && !it.isEvent }.map { it.fraction }.distinct()
    if (seen.isNotEmpty()) {
        Group(stringResource(R.string.this_month)) {
            FlowRow(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for ((ids, fr, apart) in Guide.choices(seen.mapNotNull { d.fraction(it) }) { "" }) {
                    val n = d.collections.count { it.fraction in ids && !it.isCancelled && it.day?.withDayOfMonth(1) == m }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FractionBadge(fr, 24.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("${listOfNotNull(fr.name.get(), apart).joinToString(" · ")} ($n)", style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    event?.let { EventDialog(it) { event = null } }
}

/** "Your calendar app": add the collections to a calendar app, or save the .ics file. */
@Composable
fun CalendarAppGroup(a: Address, d: AddressData, showEvents: Boolean) {
    val context = LocalContext.current
    val save = rememberSaveIcs(a, d, showEvents)
    Group(stringResource(R.string.your_calendar_app), footer = stringResource(R.string.calendar_app_footer)) {
        GroupRow(stringResource(R.string.add_to_calendar), stringResource(R.string.add_to_calendar_sub), Icons.Outlined.EditCalendar, showChevron = true, onClick = { addToCalendar(context, a, d, showEvents) })
        GroupRow(stringResource(R.string.export_ics), icon = Icons.Outlined.FileDownload, showChevron = true, onClick = save)
    }
}

private fun icsTexts(context: Context) = Ics.Texts(
    calendarName = { context.getString(R.string.ics_calendar_name, it) },
    insteadOf = { context.getString(R.string.instead_of, it) },
    category = context.getString(R.string.waste_collection),
    dateLabel = { Format.dateLabel(context, it) },
)

fun icsText(context: Context, a: Address, d: AddressData, showEvents: Boolean): String =
    Ics.build(a, d, LocalDate.now(), showEvents, Ics.stamp(Instant.now()), icsTexts(context))

/**
 * Hands the .ics to a calendar app (DateCtrl when it's installed, which shows what's in it and imports it into the
 * calendar you pick), through a link only that app can read.
 */
fun addToCalendar(context: Context, a: Address, d: AddressData, showEvents: Boolean) {
    val c = context.container
    val app = context.applicationContext
    c.appScope.launch {
        val uri = withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(app.cacheDir, "export").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val f = File(dir, Ics.fileName(a))
                f.writeText(icsText(app, a, d, showEvents))
                FileProvider.getUriForFile(app, "${app.packageName}.files", f)
            }.getOrNull()
        }
        withContext(Dispatchers.Main) {
            if (uri == null) {
                toast(context, context.getString(R.string.couldnt_write))
                return@withContext
            }
            val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "text/calendar").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!com.vknxworks.binctrl.ui.common.start(context, view)) {
                toast(context, context.getString(R.string.no_calendar_app, Ics.fileName(a)))
            }
        }
    }
}

/** Saves the .ics where you pick. */
@Composable
fun rememberSaveIcs(a: Address, d: AddressData, showEvents: Boolean): () -> Unit {
    val context = LocalContext.current
    val c = context.container
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/calendar")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val app = context.applicationContext
        c.appScope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    val text = icsText(app, a, d, showEvents)
                    app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: error("no stream")
                }
            }.isSuccess
            if (!ok) withContext(Dispatchers.IO) { ChosenFile.deleteIfEmpty(app.contentResolver, uri) }
            withContext(Dispatchers.Main) { toast(app, app.getString(if (ok) R.string.saved else R.string.couldnt_write)) }
        }
    }
    return {
        AppLock.expectReturn()
        runCatching { launcher.launch(Ics.fileName(a)) }
    }
}
