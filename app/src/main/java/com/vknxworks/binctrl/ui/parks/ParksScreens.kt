package com.vknxworks.binctrl.ui.parks

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vknxworks.binctrl.R
import com.vknxworks.binctrl.container
import com.vknxworks.binctrl.data.api.ApiException
import com.vknxworks.binctrl.data.api.ApiProblem
import com.vknxworks.binctrl.data.api.RecycleApi
import com.vknxworks.binctrl.data.guide.Guide
import com.vknxworks.binctrl.data.model.Hours
import com.vknxworks.binctrl.data.model.ParkStatus
import com.vknxworks.binctrl.data.model.Point
import com.vknxworks.binctrl.data.model.parseDay
import com.vknxworks.binctrl.data.model.pointsArea
import com.vknxworks.binctrl.data.settings.ClockFormat
import com.vknxworks.binctrl.ui.common.AddressHeader
import com.vknxworks.binctrl.ui.common.Format
import com.vknxworks.binctrl.ui.common.IconTile
import com.vknxworks.binctrl.ui.common.NoData
import com.vknxworks.binctrl.ui.common.openMap
import com.vknxworks.binctrl.ui.common.openUrl
import com.vknxworks.binctrl.ui.common.rememberOnScreen
import com.vknxworks.binctrl.ui.common.rememberShown
import com.vknxworks.binctrl.ui.common.rememberToday
import com.vknxworks.binctrl.ui.components.CtrlButton
import com.vknxworks.binctrl.ui.components.CtrlSecondaryButton
import com.vknxworks.binctrl.ui.components.Group
import com.vknxworks.binctrl.ui.components.GroupItem
import com.vknxworks.binctrl.ui.components.GroupRow
import com.vknxworks.binctrl.ui.components.MessageView
import com.vknxworks.binctrl.ui.components.ScreenTopBar
import com.vknxworks.binctrl.ui.components.bottomClearance
import com.vknxworks.binctrl.ui.nav.LocalNavigator
import com.vknxworks.binctrl.ui.nav.ParkRoute
import com.vknxworks.binctrl.ui.nav.ParksRoute
import com.vknxworks.binctrl.ui.nav.PointRoute
import com.vknxworks.binctrl.ui.nav.PointsRoute
import com.vknxworks.binctrl.ui.nav.UiState
import com.vknxworks.binctrl.ui.nav.rememberTabScrollState
import com.vknxworks.binctrl.ui.theme.CtrlColors
import com.vknxworks.binctrl.ui.theme.Gutter
import com.vknxworks.binctrl.ui.theme.PulseColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

/** "09:30–17:10, 13:00–16:00". */
fun hoursText(context: Context, h: List<Hours>, clock: ClockFormat): String =
    h.joinToString(", ") { "${Format.hm(context, it.from, clock)}–${Format.hm(context, it.until, clock)}" }

/** "Open now · until 17:10", "Closed · opens tomorrow 09:30". */
fun statusText(context: Context, s: ParkStatus, today: LocalDate, clock: ClockFormat): String = when (s) {
    ParkStatus.Unknown -> ""
    ParkStatus.Closed -> context.getString(R.string.closed)
    is ParkStatus.OpenUntil -> context.getString(R.string.open_until, Format.hm(context, s.until, clock))
    is ParkStatus.OpensAt -> context.getString(
        R.string.closed_opens,
        if (s.inDays == 0) Format.hm(context, s.from, clock) else "${Format.relativeDay(context, s.day, today).lowercase()} ${Format.hm(context, s.from, clock)}",
    )
}

/** The time now in minutes after midnight, moving on every minute. */
@Composable
private fun rememberNowMinutes(): Int {
    val onScreen = rememberOnScreen()
    val m by produceState(LocalTime.now().let { it.hour * 60 + it.minute }) {
        while (true) {
            delay(30_000)
            onScreen()
            value = LocalTime.now().let { it.hour * 60 + it.minute }
        }
    }
    return m
}

/**
 * Recycling parks: the ones for your postcode with whether they're open now, their week, changed days
 * (holidays) and what to know before you go, each opening in your maps app. Then other collection points.
 */
@Composable
fun ParksScreen() {
    val shown = rememberShown()
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val today = rememberToday()
    val now = rememberNowMinutes()
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding()) { AddressHeader(shown) }
        if (NoData(shown)) return@Column
        val d = shown.data ?: return@Column
        Column(Modifier.fillMaxSize().verticalScroll(rememberTabScrollState(ParksRoute))) {
            Group(stringResource(R.string.recycling_parks)) {
                if (d.parks.isEmpty()) GroupRow(stringResource(R.string.no_parks), stringResource(R.string.no_parks_body), Icons.Outlined.Info)
                d.parks.forEachIndexed { i, p ->
                    val st = ParkStatus.of(p, today, now)
                    GroupItem(
                        onClick = { nav.navigate(ParkRoute(i)) },
                        leading = {
                            IconTile(Icons.Outlined.LocationOn, if (st.isOpen) CtrlColors.OnAccent else CtrlColors.Text, if (st.isOpen) CtrlColors.Accent else PulseColors.Tile)
                        },
                        trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp), tint = CtrlColors.Muted) },
                    ) {
                        Text(p.name.get(), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = CtrlColors.Text)
                        Text(p.address(), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
                        val text = statusText(context, st, today, shown.settings.clock)
                        if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodySmall, color = if (st.isOpen) CtrlColors.AccentText else CtrlColors.Muted)
                    }
                }
            }
            Group(stringResource(R.string.other_points)) {
                GroupRow(stringResource(R.string.other_points_row), stringResource(R.string.other_points_sub), Icons.Outlined.TravelExplore, showChevron = true, onClick = { nav.navigate(PointsRoute) })
            }
            Spacer(Modifier.bottomClearance())
        }
    }
}

@Composable
fun ParkScreen(r: ParkRoute) {
    val p = rememberShown().data?.parks?.getOrNull(r.index)
    if (p == null) {
        Column(Modifier.fillMaxSize()) { ScreenTopBar(stringResource(R.string.recycling_parks)) }
        return
    }
    PointScreen(p)
}

@Composable
fun PickedPointScreen() {
    val p = UiState.pickedPoint
    if (p == null) {
        Column(Modifier.fillMaxSize()) { ScreenTopBar(stringResource(R.string.collection_points)) }
        return
    }
    PointScreen(p)
}

/** A park (or another point): where, open now, the week, changed days, what to know, map. */
@Composable
fun PointScreen(p: Point) {
    val context = LocalContext.current
    val clock = context.container.settings.settings.value.clock
    val today = rememberToday()
    val now = rememberNowMinutes()
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(p.name.get())
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val kind = p.kindName.get()
                Text(if (kind.isEmpty()) p.address() else "$kind · ${p.address()}", style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
                val st = ParkStatus.of(p, today, now)
                val text = statusText(context, st, today, clock)
                if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.titleMedium, color = if (st.isOpen) CtrlColors.AccentText else CtrlColors.Muted)
            }
            CtrlButton(stringResource(R.string.open_in_maps), onClick = { openMap(context, p) }, icon = Icons.Outlined.Map, modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 10.dp))

            if (p.hasHours) {
                val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
                Group(stringResource(R.string.hours_this_week)) {
                    for (i in 0 until 7) {
                        val day = monday.plusDays(i.toLong())
                        val h = p.hoursOn(day)
                        val other = p.regularHours(day) != h
                        GroupItem(trailing = {
                            Text(
                                if (h.isEmpty()) stringResource(R.string.closed) else hoursText(context, h, clock),
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    other -> CtrlColors.Warning
                                    h.isEmpty() -> CtrlColors.Muted
                                    else -> CtrlColors.Text
                                },
                            )
                        }) {
                            Text(
                                Format.weekday(context, day),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (day == today) FontWeight.Bold else FontWeight.Medium),
                                color = if (day == today) CtrlColors.AccentText else CtrlColors.Text,
                            )
                            if (other) Text(context.getString(R.string.other_hours_on, Format.dateLabel(context, day)), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Warning)
                        }
                    }
                }
                // Days with other hours coming up (holidays).
                val ex = p.exceptions.mapNotNull { e -> parseDay(e.date)?.let { it to e } }
                    .filter { (d, _) -> d >= today && d.toEpochDay() - today.toEpochDay() <= 90 }
                    .sortedBy { it.first }
                if (ex.isNotEmpty()) {
                    Group(stringResource(R.string.other_hours_coming)) {
                        for ((d, e) in ex) {
                            GroupRow(
                                Format.dateLong(context, d),
                                icon = Icons.Outlined.WarningAmber,
                                value = if (e.open && e.hours.isNotEmpty()) hoursText(context, e.hours, clock) else stringResource(R.string.closed),
                            )
                        }
                    }
                }
            }

            val info = listOf(p.access.get(), p.info.get()).map(Guide::plain).filter { it.length > 1 }.distinct()
            if (info.isNotEmpty()) {
                Group(stringResource(R.string.good_to_know)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (s in info) Text(s, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Text)
                    }
                }
            }
            val link = p.moreLink.get()
            if (link.startsWith("http")) {
                CtrlSecondaryButton(onClick = { openUrl(context, link) }, modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 16.dp)) {
                    Icon(Icons.Outlined.Language, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(p.moreTitle.get().ifEmpty { stringResource(R.string.more_info) })
                }
            }
        }
    }
}

private sealed interface PointsState {
    data object Loading : PointsState
    data object NoArea : PointsState
    data class Failed(val p: ApiProblem) : PointsState
    data class Done(val list: List<Point>) : PointsState
}

/** Other collection points of one type in the area of your recycling parks, those in your postcode first. */
@Composable
fun PointsScreen() {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val shown = rememberShown()
    val api = context.container.api
    var type by rememberSaveable { mutableStateOf(RecycleApi.GLASS) }
    var state by androidx.compose.runtime.remember { mutableStateOf<PointsState>(PointsState.Loading) }
    val area = shown.data?.let { pointsArea(it.parks) }
    val zip = shown.address?.zipcode.orEmpty()
    LaunchedEffect(type, area?.toList()) {
        if (area == null) {
            state = PointsState.NoArea
            return@LaunchedEffect
        }
        state = PointsState.Loading
        state = try {
            val list = withContext(Dispatchers.IO) { api.points(type, area[0], area[1], area[2], area[3]) }
            PointsState.Done(list.sortedWith(compareBy<Point>({ it.zipcode != zip }, { it.zipcode }, { it.name.get().lowercase() })))
        } catch (e: ApiException) {
            PointsState.Failed(e.problem)
        } catch (e: Exception) {
            PointsState.Failed(ApiProblem.NETWORK)
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.collection_points))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((id, label) in listOf(RecycleApi.GLASS to R.string.glass_bins, RecycleApi.BATTERIES to R.string.bebat, RecycleApi.THRIFT to R.string.thrift_stores)) {
                FilterChip(
                    selected = type == id,
                    onClick = { type = id },
                    label = { Text(stringResource(label)) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PulseColors.TabFill, selectedLabelColor = PulseColors.TabInk),
                )
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            when (val s = state) {
                PointsState.Loading -> Column(Modifier.fillMaxWidth().padding(48.dp), horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator(color = CtrlColors.AccentText) }
                PointsState.NoArea -> MessageView(Icons.Outlined.Info, stringResource(R.string.no_area), stringResource(R.string.no_area_body))
                is PointsState.Failed -> MessageView(Icons.Outlined.WarningAmber, stringResource(R.string.couldnt_load_them), Format.problem(context, s.p))
                is PointsState.Done -> if (s.list.isEmpty()) {
                    MessageView(Icons.Outlined.TravelExplore, stringResource(R.string.none_around))
                } else {
                    Group(footer = context.getString(R.string.n_found, s.list.size)) {
                        for (p in s.list.take(150)) {
                            GroupRow(p.name.get(), p.address(), showChevron = true, onClick = {
                                if (p.hasHours || !p.info.isEmpty()) {
                                    UiState.pickedPoint = p
                                    nav.navigate(PointRoute)
                                } else {
                                    openMap(context, p)
                                }
                            })
                        }
                    }
                }
            }
        }
    }
}

