package com.xnotes.ui

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.xnotes.ui.icons.XnotesIcons
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor

val EXPLORER_SIDEBAR_WIDTH: Dp = 176.dp

val LocalDocumentTabs = staticCompositionLocalOf<DocumentTabBarState?> { null }
val LocalSelectDocumentTab = staticCompositionLocalOf<(String) -> Unit> { {} }
val LocalCloseDocumentTab = staticCompositionLocalOf<(String) -> Unit> { {} }

data class DocumentTab(
    val uri: String,
    val title: String,
    val pinned: Boolean = false,
)

fun tabTitleFromUri(uri: String): String {
    val decoded = Uri.decode(uri)
    val segment = decoded.substringAfterLast('/').substringAfterLast(':')
    val clean = segment.substringBefore('?').ifBlank { "Arquivo" }
    val lower = clean.lowercase()
    return when {
        lower.endsWith(".xnote") -> clean.dropLast(6)
        lower.endsWith(".xcanvas") -> clean.dropLast(8)
        lower.endsWith(".pdf") -> clean.dropLast(4)
        else -> clean
    }.ifBlank { clean }
}

@Stable
class DocumentTabBarState {
    val tabs = mutableStateListOf<DocumentTab>()
    var activeUri by mutableStateOf<String?>(null)

    /** Recently closed tabs, most recent last; long-pressing "+" reopens the latest. */
    private val closedTabs = mutableListOf<DocumentTab>()

    fun popLastClosed(): DocumentTab? =
        if (closedTabs.isEmpty()) null else closedTabs.removeAt(closedTabs.lastIndex)

    /** Pin/unpin a tab; pinned tabs sit first and stay narrow. */
    fun togglePin(uri: String) {
        val idx = tabs.indexOfFirst { it.uri == uri }
        if (idx < 0) return
        tabs[idx] = tabs[idx].copy(pinned = !tabs[idx].pinned)
        val sorted = tabs.sortedByDescending { it.pinned }
        tabs.clear(); tabs.addAll(sorted)
    }

    /** Close every tab except [uri] and the pinned ones. */
    fun closeOthers(uri: String) {
        val keep = tabs.filter { it.uri == uri || it.pinned }
        closedTabs.addAll(tabs.filter { it.uri != uri && !it.pinned })
        if (closedTabs.size > 10) repeat(closedTabs.size - 10) { closedTabs.removeAt(0) }
        tabs.clear(); tabs.addAll(keep)
        if (activeUri != null && tabs.none { it.uri == activeUri }) activeUri = uri
    }

    /** Move a tab one place left (-1) or right (+1), staying inside its pinned group. */
    fun move(uri: String, direction: Int) {
        val idx = tabs.indexOfFirst { it.uri == uri }
        val target = idx + direction
        if (idx < 0 || target !in tabs.indices) return
        if (tabs[idx].pinned != tabs[target].pinned) return
        val tab = tabs.removeAt(idx)
        tabs.add(target, tab)
    }

    /** Serialise for restoring the strip on the next launch (one tab per line). */
    fun serialize(): String = tabs.joinToString("\n") { tab ->
        listOf(
            android.net.Uri.encode(tab.uri),
            android.net.Uri.encode(tab.title),
            if (tab.pinned) "1" else "0",
            if (tab.uri == activeUri) "1" else "0",
        ).joinToString("|")
    }

    /** Restore a strip saved by [serialize]; raw PDF tabs are dropped (they re-import). */
    fun restore(saved: String?) {
        if (saved.isNullOrBlank() || tabs.isNotEmpty()) return
        saved.lineSequence().forEach { line ->
            val parts = line.split("|")
            if (parts.size < 2) return@forEach
            val uri = android.net.Uri.decode(parts[0])
            if (uri.lowercase().endsWith(".pdf")) return@forEach
            tabs.add(
                DocumentTab(
                    uri = uri,
                    title = android.net.Uri.decode(parts[1]),
                    pinned = parts.getOrNull(2) == "1",
                ),
            )
            if (parts.getOrNull(3) == "1") activeUri = uri
        }
    }

    fun openOrFocus(uri: String, title: String = tabTitleFromUri(uri)) {
        // A raw PDF tab for the same document (from before the duplicate-tab fix) would
        // re-import on tap; the opened note's tab replaces it.
        if (!uri.lowercase().endsWith(".pdf")) {
            tabs.removeAll { it.uri.lowercase().endsWith(".pdf") && it.title == title }
        }
        val existing = tabs.indexOfFirst { it.uri == uri }
        if (existing >= 0) {
            if (tabs[existing].title.isBlank() && title.isNotBlank()) {
                tabs[existing] = tabs[existing].copy(title = title)
            }
        } else {
            tabs.add(DocumentTab(uri = uri, title = title))
        }
        activeUri = uri
    }

    /** Fecha [uri]. Se era a aba ativa, retorna a URI da aba vizinha para abrir (ou null). */
    fun close(uri: String): String? {
        val idx = tabs.indexOfFirst { it.uri == uri }
        if (idx < 0) return null
        val wasActive = activeUri == uri
        closedTabs.add(tabs[idx])
        if (closedTabs.size > 10) closedTabs.removeAt(0)
        tabs.removeAt(idx)
        if (!wasActive) return null
        val next = tabs.getOrNull(idx.coerceAtMost(tabs.lastIndex))?.uri
        activeUri = next
        return next
    }
}

@Composable
fun DocumentTabsBar(
    tabState: DocumentTabBarState,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    modifier: Modifier = Modifier,
    inline: Boolean = false,
    onOpenExplorer: (() -> Unit)? = null,
) {
    val visibleTabs = if (inline) {
        tabState.tabs
    } else if (tabState.tabs.isNotEmpty()) {
        tabState.tabs
    } else {
        listOf(DocumentTab(uri = "__current__", title = "Documento"))
    }
    if (inline && visibleTabs.isEmpty()) {
        Spacer(modifier = modifier.height(34.dp))
        return
    }
    val active = if (inline) tabState.activeUri else (tabState.activeUri ?: visibleTabs.first().uri)
    val palette = LocalPalette.current
    val accent = palette.accent.toComposeColor()
    val border = palette.border.toComposeColor()
    val text = palette.text.toComposeColor()
    val scroll = rememberScrollState()

    val tabsList: @Composable (Modifier) -> Unit = { listModifier ->
        Row(
            modifier = listModifier.horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            visibleTabs.forEach { tab ->
                val selected = active != null && tab.uri == active
                val shape = RoundedCornerShape(
                    topStart = 8.dp,
                    topEnd = 8.dp,
                    bottomStart = 4.dp,
                    bottomEnd = 4.dp,
                )
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .widthIn(min = 84.dp, max = 190.dp)
                        .clip(shape)
                        .background(
                            when {
                                tab.pinned -> pinnedColor.copy(alpha = if (selected) 0.5f else 0.32f)
                                selected -> accent.copy(alpha = 0.22f)
                                else -> border.copy(alpha = 0.16f)
                            },
                        )
                        .border(
                            width = if (selected || tab.pinned) 1.dp else 0.6.dp,
                            color = when {
                                tab.pinned -> pinnedColor
                                selected -> accent
                                else -> border.copy(alpha = 0.5f)
                            },
                            shape = shape,
                        )
                        .clickable {
                            if (tab.uri != "__current__" && (inline || !selected)) {
                                tabState.activeUri = tab.uri
                                onSelectTab(tab.uri)
                            }
                        }

                        .padding(start = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = tab.title,
                        color = if (selected) text else text.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    if (!tab.pinned) Box(
                        modifier = Modifier
                            .align(Alignment.Top)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                if (tab.uri != "__current__") {
                                    onCloseTab(tab.uri)
                                }
                            }
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "×",
                            color = text.copy(alpha = 0.75f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }

    if (inline) {
        tabsList(
            modifier
                .height(34.dp)
                .background(Color.Transparent)
                .padding(horizontal = 2.dp, vertical = 2.dp),
        )
        return
    }

    val barBg = Color(0xFF1D1D21).copy(alpha = 0.96f)
    val barShape = RoundedCornerShape(bottomEnd = 8.dp)
    BoxWithConstraints(modifier = modifier.zIndex(50f)) {
        val trailingToolsReserve = if (maxWidth < 600.dp) 180.dp else (maxWidth * 0.27f).coerceIn(280.dp, 340.dp)
        val maxBarWidth = (maxWidth - trailingToolsReserve).coerceAtLeast(160.dp)
        Row(
            modifier = Modifier
                .widthIn(max = maxBarWidth)
                .height(34.dp)
                .background(barBg, barShape)
                .border(0.5.dp, border.copy(alpha = 0.55f), barShape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onOpenExplorer != null) {
                val explorerShape = RoundedCornerShape(7.dp)
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(explorerShape)
                        .background(border.copy(alpha = 0.22f))
                        .border(0.6.dp, border.copy(alpha = 0.6f), explorerShape)
                        .clickable(onClick = onOpenExplorer)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = XnotesIcons.home,
                        contentDescription = "Explorador",
                        tint = accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "Explorador",
                        color = text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
            tabsList(Modifier.weight(1f, fill = false))
        }
    }
}

/** Pinned tabs are told apart by colour alone — a deep teal no other tab uses. */
private val pinnedColor = androidx.compose.ui.graphics.Color(0xFF14B8A6)

/** A small mark telling the document kind apart at a glance in the tab strip. */
private fun tabGlyph(uri: String): String {
    val lower = uri.lowercase()
    return when {
        lower.contains(".pdf") -> "📄"
        lower.contains(".xcanvas") -> "▦"
        else -> "✎"
    }
}

/**
 * The tabs as they sit in the document's title row: centred in the space between the title
 * and the row's icons. Tabs share the width evenly, shrinking as more open (Chrome-style);
 * once they reach their minimum width the strip scrolls sideways instead, with a fade at
 * whichever end hides more tabs. The active tab is scrolled back into view whenever it
 * changes. "+" at the end opens the explorer to pick another document; long-pressing it
 * reopens the most recently closed tab.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TitleTabsStrip(
    tabState: DocumentTabBarState,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val accent = palette.accent.toComposeColor()
    val border = palette.border.toComposeColor()
    val text = palette.text.toComposeColor()
    val surface = palette.surface.toComposeColor()
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val tabs = tabState.tabs
    val active = tabState.activeUri

    BoxWithConstraints(modifier = modifier.height(36.dp)) {
        val stripWidth = maxWidth
        val spacing = 5.dp
        val plusWidth = 30.dp
        val count = tabs.size.coerceAtLeast(1)
        // Every tab gets an equal share of what's left after the "+"; the share is capped
        // wide for few tabs and floored generously so titles never shrink to a stub —
        // past that floor the strip scrolls sideways instead.
        val tabWidth = ((stripWidth - plusWidth - spacing) / count - spacing)
            .coerceIn(150.dp, 210.dp)
        var menuFor by androidx.compose.runtime.remember { mutableStateOf<String?>(null) }

        LaunchedEffect(active, tabWidth, maxWidth, tabs.size) {
            val idx = tabs.indexOfFirst { it.uri == active }
            if (idx >= 0 && scroll.maxValue in 1 until Int.MAX_VALUE) {
                val centre = with(density) {
                    (spacing + (tabWidth + spacing) * idx.toFloat() + tabWidth / 2 - stripWidth / 2).toPx()
                }
                scroll.animateScrollTo(centre.toInt().coerceIn(0, scroll.maxValue))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(scroll),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.widthIn(min = stripWidth),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (tabs.size == 1) Spacer(Modifier.width(plusWidth + spacing))
                tabs.forEach { tab ->
                    val selected = tab.uri == active
                    val shape = RoundedCornerShape(
                        topStart = 8.dp,
                        topEnd = 8.dp,
                        bottomStart = 4.dp,
                        bottomEnd = 4.dp,
                    )
                    Box {
                    Row(
                        modifier = Modifier
                            .width(tabWidth)
                            .height(30.dp)
                            .clip(shape)
                            .background(
                                when {
                                    tab.pinned -> pinnedColor.copy(alpha = if (selected) 0.5f else 0.32f)
                                    selected -> accent.copy(alpha = 0.22f)
                                    else -> border.copy(alpha = 0.16f)
                                },
                            )
                            .border(
                                width = if (selected || tab.pinned) 1.dp else 0.6.dp,
                                color = when {
                                    tab.pinned -> pinnedColor
                                    selected -> accent
                                    else -> border.copy(alpha = 0.5f)
                                },
                                shape = shape,
                            )
                            .combinedClickable(
                                onClick = {
                                    tabState.activeUri = tab.uri
                                    onSelectTab(tab.uri)
                                },
                                onLongClick = { menuFor = tab.uri },
                            )
                            .padding(start = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = tabGlyph(tab.uri),
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                        Text(
                            text = tab.title,
                            color = if (selected) text else text.copy(alpha = 0.72f),
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        if (!tab.pinned) Box(
                            modifier = Modifier
                                .align(Alignment.Top)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onCloseTab(tab.uri) }
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "×",
                                color = text.copy(alpha = 0.75f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = menuFor == tab.uri,
                        onDismissRequest = { menuFor = null },
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (tab.pinned) "Desafixar aba" else "Fixar aba") },
                            onClick = { menuFor = null; tabState.togglePin(tab.uri) },
                        )
                        DropdownMenuItem(
                            text = { Text("Mover para a esquerda") },
                            onClick = { menuFor = null; tabState.move(tab.uri, -1) },
                        )
                        DropdownMenuItem(
                            text = { Text("Mover para a direita") },
                            onClick = { menuFor = null; tabState.move(tab.uri, 1) },
                        )
                        DropdownMenuItem(
                            text = { Text("Fechar as outras abas") },
                            onClick = {
                                menuFor = null
                                val wasActive = tabState.activeUri
                                tabState.closeOthers(tab.uri)
                                if (wasActive != null && wasActive != tab.uri &&
                                    tabState.tabs.none { it.uri == wasActive }
                                ) {
                                    tabState.activeUri = tab.uri
                                    onSelectTab(tab.uri)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Fechar aba") },
                            onClick = { menuFor = null; onCloseTab(tab.uri) },
                        )
                    }
                    }
                    Spacer(Modifier.width(spacing))
                }
                Box(
                    modifier = Modifier
                        .width(plusWidth)
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .combinedClickable(
                            onClick = onNewTab,
                            onLongClick = {
                                tabState.popLastClosed()?.let { closed ->
                                    tabState.activeUri = closed.uri
                                    onSelectTab(closed.uri)
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+",
                        color = text.copy(alpha = 0.8f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Fades marking that the strip continues past that end.
        if (scroll.canScrollBackward) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(26.dp)
                    .fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(surface, Color.Transparent))),
            )
        }
        if (scroll.canScrollForward) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(26.dp)
                    .fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, surface))),
            )
        }
    }
}

@Composable
fun ExplorerTopArea(
    tabState: DocumentTabBarState?,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    breadcrumb: @Composable RowScope.() -> Unit,
    filters: @Composable RowScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            breadcrumb()
            Spacer(modifier = Modifier.width(8.dp))
            if (tabState != null) {
                DocumentTabsBar(
                    tabState = tabState,
                    onSelectTab = onSelectTab,
                    onCloseTab = onCloseTab,
                    inline = true,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = filters,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}
