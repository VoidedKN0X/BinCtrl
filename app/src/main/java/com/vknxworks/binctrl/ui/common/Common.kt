package com.vknxworks.binctrl.ui.common

import androidx.compose.ui.semantics.clearAndSetSemantics
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.binctrl.R
import com.vknxworks.binctrl.container
import com.vknxworks.binctrl.data.CalendarState
import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.model.Fraction
import com.vknxworks.binctrl.data.model.Point
import com.vknxworks.binctrl.data.settings.AppSettings
import com.vknxworks.binctrl.ui.components.ConfirmDialog
import com.vknxworks.binctrl.ui.components.CtrlBottomSheet
import com.vknxworks.binctrl.ui.components.CtrlSquareButton
import com.vknxworks.binctrl.ui.components.CtrlWordmark
import com.vknxworks.binctrl.ui.components.MessageView
import com.vknxworks.binctrl.ui.components.ProfileButton
import com.vknxworks.binctrl.ui.lock.AppLock
import com.vknxworks.binctrl.ui.nav.AddZipcodeRoute
import com.vknxworks.binctrl.ui.nav.AddressesRoute
import com.vknxworks.binctrl.ui.nav.LocalNavigator
import com.vknxworks.binctrl.ui.theme.CtrlColors
import com.vknxworks.binctrl.ui.theme.Gutter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** A "#66C3FA" colour (grey for anything else). */
fun hexColor(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFF8A8F98))

/** Today, checked again every few minutes so screens move on at midnight. */
@Composable
fun rememberToday(): LocalDate {
    val onScreen = rememberOnScreen()
    val today by produceState(LocalDate.now()) {
        while (true) {
            delay(60_000)
            onScreen()
            if (value != LocalDate.now()) value = LocalDate.now()
        }
    }
    return today
}

/** The address the tabs show, its calendar's state, and the settings. */
data class Shown(val address: Address?, val state: CalendarState, val settings: AppSettings) {
    val data: AddressData? get() = state.data
}

/**
 * The address on screen with what's known of it: the kept copy is read, and a refresh starts when it's older than
 * 12 hours (and every 10 minutes while the screen is open, which does nothing while it's fresh).
 */
@Composable
fun rememberShown(): Shown {
    val c = LocalContext.current.container
    val all by c.addresses.all.collectAsStateWithLifecycle()
    val states by c.calendar.states.collectAsStateWithLifecycle()
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    val a = all.current
    val onScreen = rememberOnScreen()
    LaunchedEffect(a?.id, a?.houseNumber) {
        if (a == null) return@LaunchedEffect
        c.calendar.load(a.id)
        while (true) {
            c.calendar.refresh(a, force = false)
            delay(600_000)
            onScreen()
        }
    }
    return Shown(a, a?.let { states[it.id] } ?: CalendarState(), settings)
}

/**
 * The top of every tab: the BinCtrl wordmark, refresh and the profile picture; the address (tap to switch) with
 * when its calendar was updated, or why it couldn't be.
 */
@Composable
fun AddressHeader(shown: Shown) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    var picking by remember { mutableStateOf(false) }
    // "Updated 5 min ago" moves on.
    val onScreen = rememberOnScreen()
    val tick by produceState(0) {
        while (true) {
            delay(60_000)
            onScreen()
            value++
        }
    }
    Column(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 16.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            CtrlWordmark("Bin", Modifier.weight(1f))
            val a = shown.address
            if (a != null) {
                if (shown.state.loading) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = CtrlColors.Muted)
                    }
                } else {
                    CtrlSquareButton(Icons.Outlined.Refresh, stringResource(R.string.refresh), onClick = {
                        // In the app's scope, so leaving the tab doesn't stop it.
                        c.appScope.launch {
                            if (!c.calendar.refresh(a, force = true)) {
                                val p = c.calendar.states.value[a.id]?.error
                                withContext(Dispatchers.Main) { toast(context, Format.problem(context, p)) }
                            }
                        }
                    })
                }
            }
            Spacer(Modifier.width(10.dp))
            ProfileButton()
        }
        val a = shown.address ?: return@Column
        Spacer(Modifier.size(2.dp))
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).clickable { picking = true }.padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                a.title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = CtrlColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Outlined.ExpandMore, stringResource(R.string.addresses), Modifier.size(22.dp), tint = CtrlColors.Muted)
        }
        val now = remember(tick) { System.currentTimeMillis() / 1000 }
        val place = if (!a.nickname.isNullOrBlank()) a.subtitle else a.cityLine
        val d = shown.data
        val err = shown.state.error
        val text = when {
            err != null && d != null -> context.getString(R.string.offline_since, Format.ago(context, d.fetched, shown.settings.clock, now).lowercaseFirst(), Format.problem(context, err))
            err != null -> Format.problem(context, err)
            d != null -> context.getString(R.string.place_updated, place, Format.ago(context, d.fetched, shown.settings.clock, now).lowercaseFirst())
            shown.state.loading -> context.getString(R.string.loading_calendar)
            else -> place
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = if (err != null) CtrlColors.Error else CtrlColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    if (picking) {
        AddressPicker(onDismiss = { picking = false }, onManage = { picking = false; nav.navigate(AddressesRoute) })
    }
}

/** "Just now" → "just now" in the middle of a sentence (not "VAT" style words). */
fun String.lowercaseFirst(): String =
    // "À l'instant" too: anything but an abbreviation ("PMD").
    if (length > 1 && this[0].isUpperCase() && !this[1].isUpperCase()) this[0].lowercase() + substring(1) else this

/** The address switcher: every address, then "Manage addresses". */
@Composable
fun AddressPicker(onDismiss: () -> Unit, onManage: () -> Unit) {
    val c = LocalContext.current.container
    val all by c.addresses.all.collectAsStateWithLifecycle()
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        Text(stringResource(R.string.addresses), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            all.list.forEach { a ->
                val sel = a.id == all.current?.id
                SheetRow(a.title, a.cityLine, if (sel) Icons.Outlined.Check else Icons.Outlined.Delete, selected = sel) {
                    c.addresses.update { it.select(a.id) }
                    onDismiss()
                }
            }
            SheetRow(stringResource(R.string.manage_addresses), null, Icons.Outlined.Settings, selected = false, onClick = onManage)
        }
    }
}

/** A row in a bottom sheet (the series has no dropdown menus). */
@Composable
fun SheetRow(title: String, subtitle: String?, icon: androidx.compose.ui.graphics.vector.ImageVector?, selected: Boolean = false, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp), tint = when {
                danger -> CtrlColors.Error
                selected -> CtrlColors.AccentText
                else -> CtrlColors.Muted
            })
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = when {
                danger -> CtrlColors.Error
                selected -> CtrlColors.AccentText
                else -> CtrlColors.Text
            })
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
        }
    }
}

/**
 * No address yet, or nothing known for it: what to do. Null when there's data to show, else the message was
 * drawn.
 */
@Composable
fun NoData(shown: Shown, modifier: Modifier = Modifier): Boolean {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val c = context.container
    val a = shown.address
    val shut by c.addresses.unreadable.collectAsStateWithLifecycle()
    when {
        shut -> AddressesUnreadable(modifier)
        a == null -> MessageView(
            Icons.Outlined.Delete,
            stringResource(R.string.no_address),
            stringResource(R.string.no_address_body),
            modifier,
            actionLabel = stringResource(R.string.add_your_address),
            onAction = { nav.navigate(AddZipcodeRoute) },
        )
        shown.data != null -> return false
        shown.state.error != null -> MessageView(
            Icons.Outlined.Refresh,
            stringResource(R.string.couldnt_load),
            Format.problem(context, shown.state.error),
            modifier,
            actionLabel = stringResource(R.string.try_again),
            onAction = { c.calendar.refreshLater(a, force = true) },
        )
        else -> Box(modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = CtrlColors.AccentText)
        }
    }
    return true
}

/** In the place of your addresses while they can't be opened. */
@Composable
fun AddressesUnreadable(modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext
    val c = app.container
    val mayStartEmpty by c.addresses.mayStartEmpty.collectAsStateWithLifecycle()
    var asking by remember { mutableStateOf(false) }
    MessageView(
        Icons.Outlined.Lock,
        stringResource(R.string.unreadable_title),
        stringResource(R.string.unreadable_body),
        modifier,
        actionLabel = stringResource(R.string.try_again),
        onAction = { c.addresses.retry() },
        secondLabel = if (mayStartEmpty) stringResource(R.string.unreadable_start_empty) else null,
        onSecond = { asking = true },
    )
    if (asking) {
        ConfirmDialog(
            title = stringResource(R.string.unreadable_start_empty_title),
            body = stringResource(R.string.unreadable_start_empty_body),
            confirm = stringResource(R.string.unreadable_start_empty),
            onDismiss = { asking = false },
            onConfirm = {
                asking = false
                c.appScope.launch { if (!c.addresses.startEmpty()) withContext(Dispatchers.Main) { toast(app, app.getString(R.string.start_empty_failed)) } }
            },
        )
    }
}

/** A picture from assets.recycleapp.be (nothing until it's loaded). */
@Composable
fun rememberAsset(path: String): ImageBitmap? {
    val c = LocalContext.current.container
    val bmp by produceState(c.assets.cached(path), path) { if (value == null) value = c.assets.get(path) }
    return bmp
}

/**
 * A fraction's badge: its logo (the white one) on a circle in its colour; the first letter until the logo is there.
 * Decorative: the fraction's name is always written next to it, so TalkBack doesn't read it twice.
 */
@Composable
fun FractionBadge(f: Fraction, size: Dp = 40.dp) {
    val path = f.logoReversed.ifEmpty { f.logo }
    val bmp = rememberAsset(path)
    val name = f.name.get()
    Box(
        Modifier.size(size).clip(CircleShape).background(hexColor(f.color)).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(bmp, null, Modifier.size(size), contentScale = ContentScale.Fit)
        } else {
            Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
        }
    }
}

/** A picture of the sorting guide. */
@Composable
fun GuidePicture(path: String, modifier: Modifier = Modifier) {
    val bmp = rememberAsset(path) ?: return
    Image(bmp, null, modifier.fillMaxWidth().heightIn(max = 180.dp).wrapContentHeight(), contentScale = ContentScale.Fit)
}

/** A row with a coloured circle and an icon in it, for events and parks. */
@Composable
fun IconTile(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, fill: Color, size: Dp = 40.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.5f), tint = tint)
    }
}

fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

/** Opens a link in the browser (doesn't count as leaving BinCtrl for the app lock). */
fun openUrl(context: Context, url: String) {
    if (!url.startsWith("https://") && !url.startsWith("http://")) return
    start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

/** Opens the phone app with [phone] filled in (no call is made). */
fun dial(context: Context, phone: String) {
    val digits = phone.filter { it.isDigit() || it == '+' }
    if (digits.isEmpty()) return
    start(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")))
}

/** Opens a place in the maps app (a geo: link). */
fun openMap(context: Context, p: Point) {
    if (p.lat == 0.0 && p.lon == 0.0) {
        toast(context, context.getString(R.string.no_location))
        return
    }
    val label = p.name.get().filter { it !in "()&?#" }
    val uri = "geo:%.6f,%.6f?q=%.6f,%.6f(%s)".format(java.util.Locale.ROOT, p.lat, p.lon, p.lat, p.lon, Uri.encode(label))
    if (!start(context, Intent(Intent.ACTION_VIEW, Uri.parse(uri)))) toast(context, context.getString(R.string.no_maps_app))
}

fun start(context: Context, intent: Intent): Boolean = try {
    AppLock.expectReturn()
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
