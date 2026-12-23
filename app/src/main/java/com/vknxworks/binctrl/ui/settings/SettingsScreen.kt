package com.vknxworks.binctrl.ui.settings

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.binctrl.R
import com.vknxworks.binctrl.container
import com.vknxworks.binctrl.data.lock.LockVault
import com.vknxworks.binctrl.data.guide.Guide
import com.vknxworks.binctrl.data.settings.AppSettings
import com.vknxworks.binctrl.data.settings.ClockFormat
import com.vknxworks.binctrl.data.settings.LockTimeout
import com.vknxworks.binctrl.data.settings.UPCOMING_WEEKS
import com.vknxworks.binctrl.remind.Reminders
import com.vknxworks.binctrl.ui.calendar.addToCalendar
import com.vknxworks.binctrl.ui.calendar.rememberSaveIcs
import com.vknxworks.binctrl.ui.common.Format
import com.vknxworks.binctrl.ui.common.FractionBadge
import com.vknxworks.binctrl.ui.common.start
import com.vknxworks.binctrl.ui.common.toast
import com.vknxworks.binctrl.ui.components.ConfirmDialog
import com.vknxworks.binctrl.ui.components.CtrlSwitch
import com.vknxworks.binctrl.ui.components.Group
import com.vknxworks.binctrl.ui.components.GroupChoice
import com.vknxworks.binctrl.ui.components.GroupItem
import com.vknxworks.binctrl.ui.components.GroupRow
import com.vknxworks.binctrl.ui.components.GroupSwitch
import com.vknxworks.binctrl.ui.components.ScreenTopBar
import com.vknxworks.binctrl.ui.lock.AppLock
import com.vknxworks.binctrl.ui.lock.PinRequest
import com.vknxworks.binctrl.ui.lock.findActivity
import com.vknxworks.binctrl.ui.nav.AddressesRoute
import com.vknxworks.binctrl.ui.nav.LocalNavigator
import com.vknxworks.binctrl.ui.theme.CtrlColors
import com.vknxworks.binctrl.ui.theme.PulseAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Half-hour steps from [from] to [to] o'clock ("16:00" … "23:30"). */
private fun times(from: Int, to: Int): List<String> = (from * 2..to * 2 + 1).map { "%02d:%02d".format(it / 2, (it % 2) * 30) }

/**
 * Settings, opened from the You page: reminders (times, addresses, fractions), what's shown, the calendar app,
 * backup and restore, storage, appearance, and privacy and security (the app lock). BinCtrl follows the phone's
 * dark theme setting, like every Ctrl app on Android.
 */
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val c = context.container
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    fun set(transform: (AppSettings) -> AppSettings) {
        c.appScope.launch { c.settings.update(transform) }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.settings))
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(top = 4.dp, bottom = 24.dp),
        ) {
            RemindersGroup(settings, ::set)
            FractionsGroup(settings, ::set)
            ShowGroup(settings, ::set)
            CalendarGroup(settings)
            BackupGroup()
            StorageGroup()
            PrivacyAndSecurityGroup(settings)
        }
    }
}

@Composable
private fun RemindersGroup(p: AppSettings, set: ((AppSettings) -> AppSettings) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val all by c.addresses.all.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(Reminders.allowed(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = Reminders.allowed(context)
        onPauseOrDispose { }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    fun askIfNeeded() {
        if (!Reminders.allowed(context)) {
            AppLock.expectReturn()
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val wanted = Reminders.wanted(p, all)
    val how = when {
        !p.background -> stringResource(R.string.reminders_off_background)
        !wanted -> stringResource(R.string.reminders_turn_on)
        else -> stringResource(R.string.reminders_how)
    }
    Group(stringResource(R.string.reminders), footer = how + " " + stringResource(R.string.reminders_footer)) {
        GroupSwitch(stringResource(R.string.run_in_background), stringResource(R.string.run_in_background_sub), p.background, Icons.Outlined.Sync) { on ->
            set { it.copy(background = on) }
        }
        GroupSwitch(stringResource(R.string.evening_before), stringResource(R.string.evening_before_sub), p.remindEvening, Icons.Outlined.Bedtime) { on ->
            if (on) askIfNeeded()
            set { it.copy(remindEvening = on) }
        }
        if (p.remindEvening) {
            GroupChoice(stringResource(R.string.at), times(16, 23).map { it to Format.hm(context, it, p.clock) }, p.eveningTime, Icons.Outlined.AccessTime) { t ->
                set { it.copy(eveningTime = t) }
            }
        }
        GroupSwitch(stringResource(R.string.morning_of), stringResource(R.string.morning_of_sub), p.remindMorning, Icons.Outlined.WbTwilight) { on ->
            if (on) askIfNeeded()
            set { it.copy(remindMorning = on) }
        }
        if (p.remindMorning) {
            GroupChoice(stringResource(R.string.at), times(4, 11).map { it to Format.hm(context, it, p.clock) }, p.morningTime, Icons.Outlined.AccessTime) { t ->
                set { it.copy(morningTime = t) }
            }
        }
        GroupRow(
            stringResource(R.string.addresses),
            stringResource(R.string.reminders_for_n_of, all.list.count { it.remind }, all.list.size),
            Icons.Outlined.Home,
            showChevron = true,
            onClick = { nav.navigate(AddressesRoute) },
        )
        if (wanted && !allowed) {
            GroupRow(stringResource(R.string.notifications_off), stringResource(R.string.notifications_off_sub), Icons.Outlined.NotificationsOff, iconTint = CtrlColors.Error, showChevron = true, onClick = {
                start(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            })
        }
        GroupRow(stringResource(R.string.send_test), stringResource(R.string.send_test_sub), Icons.Outlined.NotificationsActive, onClick = {
            if (!Reminders.allowed(context)) {
                askIfNeeded()
            } else {
                val a = all.current
                val ok = a != null && Reminders.sendTest(context, a, c.calendar.data(a.id), p)
                if (!ok) toast(context, context.getString(R.string.no_collection_to_remind))
            }
        })
    }
}

/** Per fraction: the ones you put out yourself; and events. */
@Composable
private fun FractionsGroup(p: AppSettings, set: ((AppSettings) -> AppSettings) -> Unit) {
    val c = LocalContext.current.container
    val all by c.addresses.all.collectAsStateWithLifecycle()
    val states by c.calendar.states.collectAsStateWithLifecycle()
    val choices = remember(all, states) {
        Guide.choices(c.calendar.allFractions(all.list.map { it.id })) { id ->
            all.list.filter { a -> c.calendar.data(a.id)?.collections.orEmpty().any { it.fraction == id } }.joinToString(", ") { it.title }
        }
    }
    if (choices.isEmpty()) return
    Group(stringResource(R.string.remind_me_about), footer = stringResource(R.string.remind_me_about_footer)) {
        for ((ids, fr, apart) in choices) {
            val on = ids.any { it !in p.mutedFractions }
            GroupItem(onClick = {
                set { s -> s.copy(mutedFractions = s.mutedFractions.filter { it !in ids } + if (on) ids else emptyList()) }
            }, leading = { FractionBadge(fr, 32.dp) }, trailing = { CtrlSwitch(on, onCheckedChange = null) }) {
                Text(fr.name.get(), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = CtrlColors.Text)
                if (apart != null) Text(apart, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
            }
        }
        GroupSwitch(stringResource(R.string.events), stringResource(R.string.remind_events_sub), p.remindEvents, Icons.Outlined.Event) { on -> set { it.copy(remindEvents = on) } }
    }
}

@Composable
private fun ShowGroup(p: AppSettings, set: ((AppSettings) -> AppSettings) -> Unit) {
    val context = LocalContext.current
    Group(stringResource(R.string.show)) {
        GroupSwitch(stringResource(R.string.events), stringResource(R.string.show_events_sub), p.showEvents, Icons.Outlined.Info) { on -> set { it.copy(showEvents = on) } }
        GroupChoice(
            stringResource(R.string.weeks_in_upcoming),
            UPCOMING_WEEKS.map { it to context.resources.getQuantityString(R.plurals.weeks, it, it) },
            p.upcomingWeeks,
            Icons.AutoMirrored.Outlined.ViewList,
        ) { w -> set { it.copy(upcomingWeeks = w) } }
        GroupChoice(stringResource(R.string.time), ClockFormat.entries.map { it to stringResource(it.label) }, p.clock, Icons.Outlined.AccessTime) { k ->
            set { it.copy(clock = k) }
        }
    }
}

/** The calendar of the address on screen in a calendar app. */
@Composable
private fun CalendarGroup(p: AppSettings) {
    val context = LocalContext.current
    val c = context.container
    val all by c.addresses.all.collectAsStateWithLifecycle()
    val states by c.calendar.states.collectAsStateWithLifecycle()
    val a = all.current ?: return
    val d = states[a.id]?.data ?: return
    val save = rememberSaveIcs(a, d, p.showEvents)
    Group(stringResource(R.string.your_calendar_app), footer = stringResource(R.string.calendar_app_footer)) {
        GroupRow(stringResource(R.string.add_to_calendar), a.title, Icons.Outlined.EditCalendar, showChevron = true, onClick = { addToCalendar(context, a, d, p.showEvents) })
        GroupRow(stringResource(R.string.export_ics), icon = Icons.Outlined.FileDownload, showChevron = true, onClick = save)
    }
}

@Composable
private fun StorageGroup() {
    val context = LocalContext.current
    val c = context.container
    var confirm by remember { mutableStateOf(false) }
    Group(stringResource(R.string.storage), footer = stringResource(R.string.storage_footer)) {
        GroupRow(stringResource(R.string.clear_saved_data), icon = Icons.Outlined.DeleteSweep, onClick = { confirm = true })
    }
    if (confirm) {
        ConfirmDialog(
            title = stringResource(R.string.clear_saved_data),
            body = stringResource(R.string.storage_footer),
            confirm = stringResource(R.string.clear),
            onDismiss = { confirm = false },
            onConfirm = {
                confirm = false
                c.appScope.launch {
                    c.calendar.clearAll()
                    withContext(Dispatchers.IO) { c.assets.clear() }
                    c.addresses.all.value.current?.let { c.calendar.refresh(it, force = true) }
                }
                Toast.makeText(context, R.string.cleared, Toast.LENGTH_SHORT).show()
            },
        )
    }
}

/** Appearance, then privacy and security: the shared Ctrl series app lock and hiding BinCtrl. */
@Composable
private fun PrivacyAndSecurityGroup(settings: AppSettings) {
    val context = LocalContext.current
    val c = context.container
    val bioAvailable = remember { AppLock.biometricAvailable(context) }
    val lockOn = c.vault.enabled
    Group(stringResource(R.string.pulse_appearance)) {
        GroupSwitch(
            stringResource(R.string.pulse_wallpaper),
            stringResource(R.string.pulse_wallpaper_subtitle),
            checked = PulseAccent.enabled,
            onChange = { PulseAccent.set(it) },
        )
        GroupSwitch(
            stringResource(R.string.island_reduce_transparency),
            stringResource(R.string.island_reduce_transparency_subtitle),
            checked = PulseAccent.reduceTransparency,
            onChange = { PulseAccent.changeReduceTransparency(it) },
        )
    }
    Group(stringResource(R.string.group_privacy), footer = stringResource(if (lockOn) R.string.privacy_footer_locked else R.string.privacy_footer)) {
        GroupSwitch(
            stringResource(R.string.app_lock),
            stringResource(R.string.app_lock_subtitle),
            checked = lockOn,
            icon = Icons.Outlined.Lock,
        ) { on -> AppLock.request = if (on) PinRequest.ENABLE else PinRequest.DISABLE }
        if (lockOn) {
            GroupRow(
                stringResource(R.string.lock_change_pin),
                stringResource(R.string.lock_change_pin_subtitle, LockVault.PIN_MIN),
                icon = Icons.Outlined.Password,
                showChevron = true,
                onClick = { AppLock.request = PinRequest.CHANGE },
            )
            GroupSwitch(
                stringResource(R.string.lock_fingerprint),
                stringResource(if (bioAvailable || c.vault.biometricEnabled) R.string.lock_fingerprint_subtitle else R.string.lock_fingerprint_unavailable),
                checked = c.vault.biometricEnabled,
                icon = Icons.Outlined.Fingerprint,
            ) { on ->
                if (!on) {
                    c.vault.disableBiometric()
                } else if (bioAvailable) {
                    val activity = context.findActivity()
                    val cipher = c.vault.biometricEnrolCipher()
                    if (activity == null || cipher == null) {
                        Toast.makeText(context, context.getString(R.string.lock_fingerprint_setup_failed), Toast.LENGTH_SHORT).show()
                    } else {
                        AppLock.biometricPrompt(
                            activity,
                            context.getString(R.string.lock_fingerprint_enable_title),
                            context.getString(R.string.lock_fingerprint_enable_subtitle),
                            cipher,
                        ) { unlocked ->
                            if (!c.vault.finishBiometricEnrol(unlocked)) {
                                Toast.makeText(context, context.getString(R.string.lock_fingerprint_setup_failed), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
            GroupChoice(
                stringResource(R.string.lock_again),
                LockTimeout.entries.map { it to stringResource(it.label) },
                settings.lockTimeout,
                icon = Icons.Outlined.Timer,
            ) { t -> c.appScope.launch { c.settings.update { it.copy(lockTimeout = t) } } }
        }
        GroupSwitch(
            stringResource(R.string.hide_screenshots),
            stringResource(R.string.hide_screenshots_subtitle),
            checked = settings.hideScreenshots,
            icon = Icons.Outlined.VisibilityOff,
        ) { on -> c.appScope.launch { c.settings.update { it.copy(hideScreenshots = on) } } }
        GroupSwitch(
            stringResource(R.string.hide_recents),
            stringResource(R.string.hide_recents_subtitle),
            checked = settings.hideRecents,
            icon = Icons.Outlined.Layers,
        ) { on -> c.appScope.launch { c.settings.update { it.copy(hideRecents = on) } } }
    }
}
