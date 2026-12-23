package com.vknxworks.binctrl.ui.guide

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Recycling
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vknxworks.binctrl.R
import com.vknxworks.binctrl.data.guide.Guide
import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.model.Fraction
import com.vknxworks.binctrl.data.model.GuideFraction
import com.vknxworks.binctrl.data.model.GuideNode
import com.vknxworks.binctrl.ui.common.AddressHeader
import com.vknxworks.binctrl.ui.common.FractionBadge
import com.vknxworks.binctrl.ui.common.GuidePicture
import com.vknxworks.binctrl.ui.common.NoData
import com.vknxworks.binctrl.ui.common.openUrl
import com.vknxworks.binctrl.ui.common.rememberShown
import com.vknxworks.binctrl.ui.components.CtrlCard
import com.vknxworks.binctrl.ui.components.CtrlSecondaryButton
import com.vknxworks.binctrl.ui.components.CtrlSquareButton
import com.vknxworks.binctrl.ui.components.CtrlTextField
import com.vknxworks.binctrl.ui.components.Group
import com.vknxworks.binctrl.ui.components.GroupItem
import com.vknxworks.binctrl.ui.components.GroupRow
import com.vknxworks.binctrl.ui.components.MessageView
import com.vknxworks.binctrl.ui.components.ScreenTopBar
import com.vknxworks.binctrl.ui.components.bottomClearance
import com.vknxworks.binctrl.ui.nav.GuideEntryRoute
import com.vknxworks.binctrl.ui.nav.GuideListRoute
import com.vknxworks.binctrl.ui.nav.GuideRoute
import com.vknxworks.binctrl.ui.nav.LocalNavigator
import com.vknxworks.binctrl.ui.nav.rememberTabScrollState
import com.vknxworks.binctrl.ui.theme.CtrlColors
import com.vknxworks.binctrl.ui.theme.Gutter

/**
 * The sorting guide ("what goes where"): the fractions your waste company collects with what goes in and what
 * doesn't, as Recycle! has them for your address, and a search through all of it.
 */
@Composable
fun GuideScreen() {
    val shown = rememberShown()
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding()) { AddressHeader(shown) }
        if (NoData(shown)) return@Column
        val d = shown.data ?: return@Column
        if (d.guide.isEmpty()) {
            MessageView(Icons.Outlined.Recycling, stringResource(R.string.no_guide), stringResource(R.string.no_guide_body))
            return@Column
        }
        CtrlTextField(
            value = query,
            onValueChange = { query = it.take(60) },
            placeholder = { Text(stringResource(R.string.guide_search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = if (query.isNotEmpty()) ({ CtrlSquareButton(Icons.Outlined.Close, stringResource(R.string.clear), { query = "" }, size = 36.dp, tint = CtrlColors.Muted) }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 6.dp),
        )
        Column(Modifier.fillMaxSize().verticalScroll(rememberTabScrollState(GuideRoute))) {
            val q = Guide.fold(query.trim())
            if (q.length >= 2) Results(d, q) else Fractions(d)
            Spacer(Modifier.bottomClearance())
        }
    }
}

@Composable
private fun Fractions(d: AddressData) {
    val nav = LocalNavigator.current
    Group(stringResource(R.string.fractions), footer = stringResource(R.string.fractions_footer)) {
        for ((i, gf, apart, not) in remember(d.guide) { Guide.entries(d.guide) }) {
            GroupItem(
                onClick = { openFraction(nav, d, i) },
                leading = { FractionBadge(gf.fraction) },
                trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp), tint = CtrlColors.Muted) },
            ) {
                Text(gf.fraction.name.get(), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = CtrlColors.Text)
                val n = Guide.countLeaves(gf)
                if (apart != null) Text(if (not) stringResource(R.string.not_here, apart) else apart, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                else if (n > 1) Text(LocalContext.current.resources.getQuantityString(R.plurals.kinds, n, n), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
            }
        }
    }
}

/** Opens a fraction at its first choice; one with a single entry opens that entry straight away. */
private fun openFraction(nav: com.vknxworks.binctrl.ui.nav.Navigator, d: AddressData, i: Int) {
    val gf = d.guide.getOrNull(i) ?: return
    openLevel(nav, gf, i, "")
}

/** Opens the level at [path] of fraction [i], past levels that hold a single entry. */
private fun openLevel(nav: com.vknxworks.binctrl.ui.nav.Navigator, gf: GuideFraction, i: Int, path: String) {
    val nodes = if (path.isEmpty()) gf.nodes else Guide.nodeAt(gf.nodes, path)?.children.orEmpty()
    val to = Guide.landing(nodes, path)
    if (to.isNotEmpty() && Guide.nodeAt(gf.nodes, to)?.children.isNullOrEmpty()) nav.navigate(GuideEntryRoute(i, to)) else nav.navigate(GuideListRoute(i, to))
}

@Composable
private fun Results(d: AddressData, q: String) {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val (yes, no) = Guide.search(d, q)
    if (yes.isEmpty() && no.isEmpty()) {
        MessageView(Icons.Outlined.SearchOff, stringResource(R.string.nothing_found), stringResource(R.string.nothing_found_guide))
        return
    }
    for ((title, list, warn) in listOf(Triple(R.string.goes_in, yes, false), Triple(R.string.doesnt_go_in, no, true))) {
        if (list.isEmpty()) continue
        Group(stringResource(title)) {
            for (h in list) {
                GroupItem(onClick = { nav.navigate(GuideEntryRoute(h.fractionIndex, h.route)) }, leading = { FractionBadge(h.fraction.fraction, 36.dp) }) {
                    Text(h.line(), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = CtrlColors.Text)
                    if (h.snippet.isNotEmpty()) {
                        Text(
                            if (warn) context.getString(R.string.not_here, h.snippet) else h.snippet,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (warn) CtrlColors.Warning else CtrlColors.Muted,
                            maxLines = 3, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** The data of the address on screen (pushed screens read it from here). */
@Composable
private fun guideData(): AddressData? = rememberShown().data

/** A level of the tree: its nodes as rows. */
@Composable
fun GuideListScreen(r: GuideListRoute) {
    val nav = LocalNavigator.current
    val d = guideData()
    val gf = d?.guide?.getOrNull(r.fraction)
    val nodes = if (r.path.isEmpty()) gf?.nodes else gf?.let { Guide.nodeAt(it.nodes, r.path)?.children }
    val title = if (r.path.isEmpty()) gf?.fraction?.name?.get() else gf?.let { Guide.nodeAt(it.nodes, r.path) }?.let(Guide::nodeTitle)
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(title ?: stringResource(R.string.tab_sorting))
        if (gf == null || nodes == null) return@Column
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            FractionHead(gf.fraction, null)
            Group {
                nodes.forEachIndexed { i, n ->
                    val sub = n.subtitle.get().takeIf { it != Guide.nodeTitle(n) }
                    val path = if (r.path.isEmpty()) "$i" else "${r.path}/$i"
                    GroupRow(Guide.nodeTitle(n), sub, showChevron = true, onClick = {
                        openLevel(nav, gf, r.fraction, path)
                    })
                }
            }
        }
    }
}

/** The fraction's badge and name, large. */
@Composable
private fun FractionHead(fr: Fraction, sub: String?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        FractionBadge(fr, 64.dp)
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(fr.name.get(), style = MaterialTheme.typography.headlineSmall, color = CtrlColors.Text)
            if (!sub.isNullOrEmpty()) Text(sub, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
        }
    }
}

/** One entry: its picture, what goes in, what doesn't, good to know, and a link. */
@Composable
fun GuideEntryScreen(r: GuideEntryRoute) {
    val context = LocalContext.current
    val d = guideData()
    val gf = d?.guide?.getOrNull(r.fraction)
    val n: GuideNode? = gf?.let { Guide.nodeAt(it.nodes, r.path) }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(gf?.fraction?.name?.get() ?: stringResource(R.string.tab_sorting))
        if (gf == null || n == null) return@Column
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            val title = Guide.nodeTitle(n)
            val sub = if (title == gf.fraction.name.get()) n.subtitle.get() else title
            FractionHead(gf.fraction, sub)
            val img = n.image.get()
            if (img.isNotEmpty()) GuidePicture(img, Modifier.padding(horizontal = Gutter, vertical = 8.dp))
            for ((label, text, icon, tint) in listOf(
                Rule(R.string.what_goes_in, n.includes.get(), Icons.Outlined.CheckCircle, 0),
                Rule(R.string.what_doesnt, n.excludes.get(), Icons.Outlined.Close, 1),
                Rule(R.string.good_to_know, n.information.get(), Icons.Outlined.Info, 2),
            )) {
                val txt = Guide.plain(text)
                if (txt.isEmpty() || txt == "/" || txt == "-") continue
                CtrlCard(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 6.dp), padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, Modifier.size(20.dp), tint = when (tint) {
                            0 -> CtrlColors.AccentText
                            1 -> CtrlColors.Error
                            else -> CtrlColors.Muted
                        })
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(label), style = MaterialTheme.typography.titleMedium, color = CtrlColors.Text)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(txt, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Text)
                }
            }
            if (!n.hasRules) MessageView(Icons.Outlined.Info, stringResource(R.string.no_details), stringResource(R.string.no_details_body))
            val link = n.link.get()
            if (link.startsWith("https://") || link.startsWith("http://")) {
                CtrlSecondaryButton(onClick = { openUrl(context, link) }, modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 16.dp)) {
                    Icon(Icons.Outlined.Language, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.more_info))
                }
            }
        }
    }
}

private data class Rule(val label: Int, val text: String, val icon: ImageVector, val tint: Int)
