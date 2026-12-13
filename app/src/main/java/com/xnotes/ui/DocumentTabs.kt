package com.xnotes.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor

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
) {
    val visibleTabs = if (tabState.tabs.isNotEmpty()) {
        tabState.tabs
    } else {
        listOf(DocumentTab(uri = "__current__", title = "Documento"))
    }
    val active = tabState.activeUri ?: visibleTabs.first().uri
    val palette = LocalPalette.current
    val accent = palette.accent.toComposeColor()
    val border = palette.border.toComposeColor()
    val text = palette.text.toComposeColor()
    val barBg = Color(0xFF1D1D21).copy(alpha = 0.94f)
    val scroll = rememberScrollState()

    Row(
        modifier = modifier
            .zIndex(50f)
            .fillMaxWidth()
            .height(34.dp)
            .background(barBg)
            .border(0.5.dp, border.copy(alpha = 0.55f))
            .horizontalScroll(scroll)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        visibleTabs.forEach { tab ->
            val selected = tab.uri == active
            val shape = RoundedCornerShape(7.dp)
            Row(
                modifier = Modifier
                    .height(26.dp)
                    .widthIn(min = 84.dp, max = 200.dp)
                    .clip(shape)
                    .background(if (selected) accent.copy(alpha = 0.22f) else border.copy(alpha = 0.16f))
                    .border(
                        width = if (selected) 1.dp else 0.5.dp,
                        color = if (selected) accent else border.copy(alpha = 0.5f),
                        shape = shape,
                    )
                    .clickable {
                        if (!selected && tab.uri != "__current__") {
                            tabState.activeUri = tab.uri
                            onSelectTab(tab.uri)
                        }
                    }
                    .padding(start = 10.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                        color = text.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}
