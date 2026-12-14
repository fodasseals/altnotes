package com.xnotes.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

    fun openOrFocus(uri: String, title: String = tabTitleFromUri(uri)) {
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
                        .background(if (selected) accent.copy(alpha = 0.22f) else border.copy(alpha = 0.16f))
                        .border(
                            width = if (selected) 1.dp else 0.6.dp,
                            color = if (selected) accent else border.copy(alpha = 0.5f),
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
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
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
