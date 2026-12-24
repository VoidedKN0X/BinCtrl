package com.vknxworks.binctrl.ui.addresses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.binctrl.R
import com.vknxworks.binctrl.container
import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.addresses.MAX_ADDRESSES
import com.vknxworks.binctrl.data.api.ApiException
import com.vknxworks.binctrl.data.api.ApiProblem
import com.vknxworks.binctrl.data.model.Names
import com.vknxworks.binctrl.data.model.NamesSerializer
import com.vknxworks.binctrl.ui.common.AddressesUnreadable
import com.vknxworks.binctrl.ui.common.Format
import com.vknxworks.binctrl.ui.common.IconTile
import com.vknxworks.binctrl.ui.common.SheetRow
import com.vknxworks.binctrl.ui.common.toast
import com.vknxworks.binctrl.ui.components.ConfirmDialog
import com.vknxworks.binctrl.ui.components.CtrlAlertDialog
import com.vknxworks.binctrl.ui.components.CtrlBottomSheet
import com.vknxworks.binctrl.ui.components.CtrlButton
import com.vknxworks.binctrl.ui.components.CtrlSecondaryButton
import com.vknxworks.binctrl.ui.components.CtrlSquareButton
import com.vknxworks.binctrl.ui.components.CtrlSwitch
import com.vknxworks.binctrl.ui.components.CtrlTextField
import com.vknxworks.binctrl.ui.components.Group
import com.vknxworks.binctrl.ui.components.GroupItem
import com.vknxworks.binctrl.ui.components.GroupRow
import com.vknxworks.binctrl.ui.components.GroupSwitch
import com.vknxworks.binctrl.ui.components.MessageView
import com.vknxworks.binctrl.ui.components.ScreenTopBar
import com.vknxworks.binctrl.ui.components.SectionLabel
import com.vknxworks.binctrl.ui.nav.AddNumberRoute
import com.vknxworks.binctrl.ui.nav.AddStreetRoute
import com.vknxworks.binctrl.ui.nav.AddZipcodeRoute
import com.vknxworks.binctrl.ui.nav.LocalNavigator
import com.vknxworks.binctrl.ui.nav.UpcomingRoute
import com.vknxworks.binctrl.ui.theme.CtrlColors
import com.vknxworks.binctrl.ui.theme.Gutter
import com.vknxworks.binctrl.ui.theme.PulseColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.LocalDate

private val namesJson = Json { ignoreUnknownKeys = true }
private fun Names.encode(): String = namesJson.encodeToString(NamesSerializer, this)
private fun decodeNames(s: String): Names = runCatching { namesJson.decodeFromString(NamesSerializer, s) }.getOrDefault(Names())

/** Your addresses: rename, reorder, remove, and turn reminders on or off for each. */
@Composable
fun AddressesScreen() {
    val c = LocalContext.current.container
    val nav = LocalNavigator.current
    val all by c.addresses.all.collectAsStateWithLifecycle()
    val shut by c.addresses.unreadable.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf<Address?>(null) }
    var renaming by remember { mutableStateOf<Address?>(null) }
    var removing by remember { mutableStateOf<Address?>(null) }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.addresses))
        if (shut) {
            AddressesUnreadable()
            return@Column
        }
        if (all.list.isEmpty()) {
            MessageView(
                Icons.Outlined.Delete, stringResource(R.string.no_address), stringResource(R.string.no_address_short),
                actionLabel = stringResource(R.string.add_your_address), onAction = { nav.navigate(AddZipcodeRoute) },
            )
            return@Column
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            Group(footer = stringResource(R.string.addresses_footer)) {
                for (a in all.list) {
                    val sel = a.id == all.current?.id
                    GroupItem(
                        onClick = {
                            c.addresses.update { it.select(a.id) }
                            nav.home(UpcomingRoute)
                        },
                        leading = { IconTile(if (sel) Icons.Outlined.CheckCircle else Icons.Outlined.Delete, if (sel) CtrlColors.OnAccent else CtrlColors.Text, if (sel) CtrlColors.Accent else PulseColors.Tile, 36.dp) },
                        trailing = {
                            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                    Text(stringResource(R.string.remind), style = MaterialTheme.typography.labelSmall, color = CtrlColors.Muted)
                                    CtrlSwitch(a.remind, onCheckedChange = { on -> c.addresses.update { l -> l.change(a.id) { it.copy(remind = on) } } })
                                }
                                CtrlSquareButton(Icons.Outlined.MoreVert, stringResource(R.string.more), { menu = a }, size = 40.dp, tint = CtrlColors.Muted, modifier = Modifier.padding(start = 6.dp))
                            }
                        },
                    ) {
                        Text(a.title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = CtrlColors.Text)
                        Text(a.subtitle, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
                    }
                }
            }
            if (all.list.size < MAX_ADDRESSES) {
                CtrlSecondaryButton(onClick = { nav.navigate(AddZipcodeRoute) }, modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 12.dp)) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.add_an_address))
                }
            }
        }
    }
    menu?.let { a ->
        val i = all.list.indexOfFirst { it.id == a.id }
        CtrlBottomSheet(onDismissRequest = { menu = null }) {
            Text(a.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            Column(Modifier.padding(bottom = 24.dp)) {
                SheetRow(stringResource(R.string.rename), null, Icons.Outlined.Edit) { menu = null; renaming = a }
                if (i > 0) SheetRow(stringResource(R.string.move_up), null, Icons.Outlined.ArrowUpward) { menu = null; c.addresses.update { it.shift(a.id, -1) } }
                if (i in 0 until all.list.size - 1) SheetRow(stringResource(R.string.move_down), null, Icons.Outlined.ArrowDownward) { menu = null; c.addresses.update { it.shift(a.id, 1) } }
                SheetRow(stringResource(R.string.remove), null, Icons.Outlined.DeleteOutline, danger = true) { menu = null; removing = a }
            }
        }
    }
    renaming?.let { a -> RenameDialog(a) { renaming = null } }
    removing?.let { a ->
        ConfirmDialog(
            title = stringResource(R.string.remove_x, a.title),
            body = stringResource(R.string.remove_body),
            confirm = stringResource(R.string.remove),
            onDismiss = { removing = null },
            onConfirm = {
                removing = null
                c.addresses.update { it.remove(a.id) }
                c.calendar.forget(a.id)
            },
        )
    }
}

@Composable
private fun RenameDialog(a: Address, onDismiss: () -> Unit) {
    val c = LocalContext.current.container
    var text by remember { mutableStateOf(a.nickname.orEmpty()) }
    CtrlAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.rename_body, a.streetLine), style = MaterialTheme.typography.bodyMedium)
                CtrlTextField(
                    value = text,
                    onValueChange = { text = it.take(60) },
                    placeholder = { Text(a.streetLine) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val name = text.trim().take(60).ifEmpty { null }
                c.addresses.update { l -> l.change(a.id) { it.copy(nickname = name) } }
                onDismiss()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
    )
}

/**
 * A search step: a field, a hint, and the results as rows. [search] runs off the main thread a moment after you
 * stop typing (at least [min] characters).
 */
@Composable
private fun <T> SearchStep(
    title: String,
    step: String,
    placeholder: String,
    hint: String,
    min: Int,
    search: (String) -> List<T>,
    row: (T) -> String,
    pick: (T) -> Unit,
    sub: (T) -> String = { "" },
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<T>>(emptyList()) }
    var status by remember { mutableStateOf(hint) }
    var busy by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(query) {
        val q = query.trim()
        results = emptyList()
        if (q.length < min) {
            status = hint
            busy = false
            return@LaunchedEffect
        }
        delay(350)
        busy = true
        status = context.getString(R.string.searching)
        try {
            val list = withContext(Dispatchers.IO) { search(q) }
            results = list.take(60)
            status = if (list.isEmpty()) context.getString(R.string.nothing_found_spelling) else ""
        } catch (e: ApiException) {
            status = Format.problem(context, e.problem)
        } catch (e: Exception) {
            status = Format.problem(context, ApiProblem.NETWORK)
        } finally {
            busy = false
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenTopBar(title)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            SectionLabel(step, Modifier.padding(start = Gutter + 16.dp, top = 6.dp, bottom = 8.dp))
            CtrlTextField(
                value = query,
                onValueChange = { query = it.take(80) },
                placeholder = { Text(placeholder) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = if (busy) ({ CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = CtrlColors.Muted) }) else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter).focusRequester(focus),
            )
            if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = Gutter + 16.dp, vertical = 8.dp))
            if (results.isNotEmpty()) {
                Group {
                    for (r in results) GroupRow(row(r), sub(r).ifEmpty { null }, showChevron = true, onClick = { pick(r) })
                }
            }
        }
    }
}

/** Step 1: the postcode or the town's name; one row per place of a postcode ("8800 Rumbeke"). */
@Composable
fun AddZipcodeScreen() {
    val c = LocalContext.current.container
    val nav = LocalNavigator.current
    SearchStep(
        title = stringResource(R.string.add_an_address),
        step = stringResource(R.string.step_postcode),
        placeholder = stringResource(R.string.postcode_or_town),
        hint = stringResource(R.string.postcode_hint),
        min = 2,
        search = { c.api.zipcodes(it) },
        row = { "${it.code} ${it.city.get()}" },
        sub = { it.municipalityLine },
        pick = { z -> nav.navigate(AddStreetRoute(z.id, z.code, z.city.encode())) },
    )
}

/** Step 2: the street in that postcode. */
@Composable
fun AddStreetScreen(r: AddStreetRoute) {
    val c = LocalContext.current.container
    val nav = LocalNavigator.current
    val city = decodeNames(r.city)
    SearchStep(
        title = "${r.code} ${city.get()}",
        step = stringResource(R.string.step_street),
        placeholder = stringResource(R.string.street),
        hint = stringResource(R.string.street_hint),
        min = 2,
        search = { c.api.streets(it, r.zipcodeId) },
        row = { it.name.get() },
        pick = { s -> nav.navigate(AddNumberRoute(r.zipcodeId, r.code, r.city, s.id, s.name.encode())) },
    )
}

/** Step 3: the house number, checked with Recycle! before it's added. */
@Composable
fun AddNumberScreen(r: AddNumberRoute) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val all by c.addresses.all.collectAsStateWithLifecycle()
    val city = decodeNames(r.city)
    val street = decodeNames(r.street)
    var house by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var remind by rememberSaveable { mutableStateOf(all.list.isEmpty() || all.list.any { it.remind }) }
    var status by remember { mutableStateOf(context.getString(R.string.house_hint)) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Address?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun add(a: Address) {
        val id = c.addresses.add(a) ?: run {
            // They can't be opened: what you typed stays here.
            status = context.getString(R.string.address_not_added)
            return
        }
        c.addresses.all.value.find(id)?.let { c.calendar.refreshLater(it, force = true) }
        nav.home(UpcomingRoute)
        toast(context, context.getString(R.string.added_x, a.title))
    }

    fun save() {
        val h = house.trim().take(20)
        if (h.isEmpty()) {
            status = context.getString(R.string.enter_house)
            return
        }
        if (busy) return
        busy = true
        status = context.getString(R.string.checking)
        val a = Address(
            zipcodeId = r.zipcodeId, zipcode = r.code, city = city, streetId = r.streetId, street = street,
            houseNumber = h, nickname = name.trim().take(60).ifEmpty { null }, remind = remind,
        )
        scope.launch {
            try {
                val today = LocalDate.now()
                val (list, _) = withContext(Dispatchers.IO) { c.api.collections(a.zipcodeId, a.streetId, a.houseNumber, today, today.plusDays(90)) }
                status = ""
                if (list.isEmpty()) confirm = a else add(a)
            } catch (e: ApiException) {
                status = Format.problem(context, e.problem)
            } catch (e: Exception) {
                status = Format.problem(context, ApiProblem.NETWORK)
            } finally {
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenTopBar(stringResource(R.string.house_number))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            SectionLabel(stringResource(R.string.step_house), Modifier.padding(start = Gutter + 16.dp, top = 6.dp, bottom = 8.dp))
            Text("${street.get()}\n${r.code} ${city.get()}", style = MaterialTheme.typography.titleLarge, color = CtrlColors.Text, modifier = Modifier.padding(horizontal = Gutter, vertical = 4.dp))
            CtrlTextField(
                value = house,
                onValueChange = { house = it.take(20) },
                placeholder = { Text(stringResource(R.string.house_number)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp).focusRequester(focus),
            )
            if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = Gutter + 16.dp))
            CtrlTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                placeholder = { Text(stringResource(R.string.name_optional)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp),
            )
            Group {
                GroupSwitch(stringResource(R.string.remind_this_address), stringResource(R.string.remind_this_address_sub), remind, Icons.Outlined.Alarm) { remind = it }
            }
            CtrlButton(
                stringResource(R.string.add_address),
                onClick = { save() },
                icon = Icons.Outlined.Add,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 12.dp),
            )
        }
    }
    confirm?.let { a ->
        CtrlAlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.no_collections_found), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.no_collections_found_body), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { confirm = null; add(a) }) { Text(stringResource(R.string.add_anyway)) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
        )
    }
}
