package com.xnotes.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import com.xnotes.canvas.SelectionMath
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xnotes.R
import com.xnotes.core.model.Rgba
import com.xnotes.core.tools.Tool
import com.xnotes.core.tools.ToolbarItem
import com.xnotes.platform.ImageDecoder
import com.xnotes.ui.icons.XnotesIcons
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun Toolbar(
    editor: Editor,
    onToggleFullscreen: () -> Unit,
    onOpenBackstage: () -> Unit,
    onInsertImage: () -> Unit,
    onAddStickers: () -> Unit,
    onClosePane: (() -> Unit)? = null,
    onImportTemplate: () -> Unit = {},
    onInsertAudio: () -> Unit = {},
    onRecordAudio: () -> Unit = {},
    onTakePhoto: () -> Unit = {},
) {
    // The five stroke tools use the designed vector drawables (res/drawable/ic_stroke_*),
    // tinted at the call site like every other icon; the rest use the built-in line set.
    val toolIcons: Map<Tool, ImageVector> = mapOf(
        Tool.PEN to ImageVector.vectorResource(R.drawable.ic_stroke_regular),
        Tool.DASHED to ImageVector.vectorResource(R.drawable.ic_stroke_dashed),
        Tool.CALLIGRAPHY to ImageVector.vectorResource(R.drawable.ic_stroke_calligraphy),
        Tool.SPEED to ImageVector.vectorResource(R.drawable.ic_stroke_speed),
        Tool.TAPER to ImageVector.vectorResource(R.drawable.ic_stroke_taper),
        Tool.HIGHLIGHTER to ImageVector.vectorResource(R.drawable.ic_stroke_highlighter),
        Tool.ERASER to XnotesIcons.eraser,
        Tool.PAN to XnotesIcons.pan,
        Tool.SELECT to XnotesIcons.select,
        Tool.LASSO to XnotesIcons.lasso,
        Tool.SCREENSHOT to XnotesIcons.scissors,
        Tool.SHAPE to XnotesIcons.shape,
        Tool.TEXT to XnotesIcons.text,
        Tool.TEXT_BOX to XnotesIcons.textBox,
        Tool.MARKUP to XnotesIcons.markup,
        Tool.TAPE to XnotesIcons.tape,
        Tool.INSERT_SPACE to XnotesIcons.insertSpace,
    )
    var configForTool by remember { mutableStateOf<Tool?>(null) }
    val setConfigForTool: (Tool?) -> Unit = { configForTool = it }
    var switcherIndex by remember { mutableStateOf<Int?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var readingMode by remember { mutableStateOf(false) }
    var lastPenTool by remember { mutableStateOf(Tool.PEN) }
    var lastSelectTool by remember { mutableStateOf(Tool.LASSO) }

    val strokePens = remember {
        listOf(Tool.SPEED, Tool.CALLIGRAPHY, Tool.PEN, Tool.DASHED, Tool.TAPER)
    }
    LaunchedEffect(editor.tool) {
        if (editor.tool in strokePens) lastPenTool = editor.tool
        if (editor.tool == Tool.LASSO || editor.tool == Tool.SELECT) lastSelectTool = editor.tool
    }

    val palette = LocalPalette.current

    Column(Modifier.fillMaxWidth()) {
        // 1. BARRA DE TÍTULO SUPERIOR (Oculta quando a Tela Cheia está ativa)
        // As abas dos documentos moram nesta linha, centralizadas entre o título e os
        // ícones da direita. Em retrato (linha estreita) o título encurta e os ícones
        // ficam mais juntinhos, para sobrar espaço para as abas.
        if (!editor.inAppFullscreen) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 760.dp
                val tabState = LocalDocumentTabs.current
                val showTabs = editor.pane == Pane.PRIMARY && editor.noteOpen &&
                    tabState != null && tabState.tabs.isNotEmpty()
                CompositionLocalProvider(
                    LocalBar provides if (compact) {
                        BarMetrics(34.dp, 28.dp, 19.dp, 24.dp, 20.dp, 11.sp)
                    } else {
                        LocalBar.current
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .background(palette.surface.toComposeColor())
                            .padding(horizontal = if (compact) 2.dp else 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ToolbarIcon(XnotesIcons.prev, stringResource(R.string.toolbar_home)) { onOpenBackstage() }
                        Text(
                            text = if (editor.state.document.displayName == null && editor.state.document.path == null)
                                stringResource(R.string.untitled) else editor.title,
                            color = palette.text.toComposeColor(),
                            fontSize = if (compact) 14.sp else 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = if (compact) 104.dp else 230.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .clickable { renaming = true }
                                .padding(horizontal = if (compact) 4.dp else 8.dp, vertical = 4.dp),
                        )

                        if (showTabs && tabState != null) {
                            TitleTabsStrip(
                                tabState = tabState,
                                onSelectTab = LocalSelectDocumentTab.current,
                                onCloseTab = LocalCloseDocumentTab.current,
                                onNewTab = onOpenBackstage,
                                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }

                        var jumpOpen by remember { mutableStateOf(false) }
                        Box {
                            Tooltip(stringResource(R.string.title_go_to_page)) {
                                PageCounter(
                                    editor.pageIndex + 1,
                                    editor.pageCount,
                                    Modifier
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .clickable { jumpOpen = true },
                                )
                            }
                            if (jumpOpen) PageJumpPopup(editor) { jumpOpen = false }
                        }

                        // Botão Modo Leitura (livro)
                        ToolbarIcon(
                            icon = XnotesIcons.pages,
                            contentDescription = if (readingMode) "Sair do modo leitura" else "Modo leitura",
                            active = readingMode,
                        ) {
                            readingMode = !readingMode
                            if (readingMode) {
                                editor.selectTool(Tool.PAN)
                            } else {
                                editor.selectTool(lastPenTool)
                            }
                        }

                        StylesButton(editor, onImportTemplate)
                        ToolbarIcon(
                            icon = ZoomLockIcon,
                            contentDescription = if (editor.zoomLocked) "Destravar zoom" else "Travar zoom",
                            active = editor.zoomLocked,
                        ) { editor.toggleZoomLock() }

                        ViewButton(editor)
                        ToolbarIcon(
                            XnotesIcons.sidebar,
                            stringResource(R.string.side_panel),
                            active = editor.sidebarVisible,
                            shortcut = Keys.SIDEBAR,
                        ) { editor.toggleSidebar() }
                        ToolbarIcon(
                            XnotesIcons.fullscreen,
                            stringResource(R.string.toolbar_fullscreen),
                            active = editor.inAppFullscreen,
                            shortcut = Keys.FULLSCREEN,
                        ) { editor.toggleFullscreen() }

                        if (onClosePane != null) {
                            ClosePaneButton(onClosePane)
                        }
                    }
                }
            }
        }

        // 2. BARRA DE FERRAMENTAS CENTRALIZADA (No modo Edição)
        if (!readingMode) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val trailingReserve = if (editor.inAppFullscreen) 108.dp else 64.dp
                val centerMinWidth = (maxWidth - trailingReserve).coerceAtLeast(0.dp)

                ToolbarFrame(
                    armed = editor.tool,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Quando em Tela Cheia no modo edição, mostra o cadeado de zoom e o botão de sair da Tela Cheia ao lado do grupo
                            if (editor.inAppFullscreen) {
                                ToolbarIcon(
                                    icon = ZoomLockIcon,
                                    contentDescription = if (editor.zoomLocked) "Destravar zoom" else "Travar zoom",
                                    active = editor.zoomLocked,
                                ) { editor.toggleZoomLock() }
                                ToolbarIcon(
                                    XnotesIcons.fullscreen,
                                    stringResource(R.string.toolbar_fullscreen),
                                    active = true,
                                    shortcut = Keys.FULLSCREEN,
                                ) { editor.toggleFullscreen() }
                            }
                            ToolGroupButton(editor)
                        }
                    },
                ) {
                    Row(
                        modifier = Modifier.widthIn(min = centerMinWidth),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 1) Canetas (unificadas com menu visual das 5 canetas)
                        PenUnifiedButton(
                            editor = editor,
                            activePen = if (editor.tool in strokePens) editor.tool else lastPenTool,
                            toolIcons = toolIcons,
                            configForTool = configForTool,
                            setConfigForTool = setConfigForTool,
                            onPickPen = { chosen ->
                                lastPenTool = chosen
                                editor.selectTool(chosen)
                            },
                        )
                        // 2) Marca-texto
                        ToolButton(editor, Tool.HIGHLIGHTER, toolIcons[Tool.HIGHLIGHTER], configForTool, setConfigForTool)
                        // 3) Apagador (Borracha)
                        ToolButton(editor, Tool.ERASER, toolIcons[Tool.ERASER], configForTool, setConfigForTool)
                        // 4) Modo de Seleção (Laço + Retângulo tracejado)
                        SelectUnifiedButton(
                            editor = editor,
                            activeSelect = if (editor.tool == Tool.LASSO || editor.tool == Tool.SELECT) editor.tool else lastSelectTool,
                            configForTool = configForTool,
                            setConfigForTool = setConfigForTool,
                            onPickSelect = { chosen ->
                                lastSelectTool = chosen
                                editor.selectTool(chosen)
                            },
                        )

                        Separator()

                        // Demais seções (Cores, Desfazer/Refazer, Inserir, etc.)
                        editor.toolbarLayout.visibleSections.forEachIndexed { si, section ->
                            val filteredEntries = section.visibleEntries.filter { e ->
                                e.item !in setOf(
                                    ToolbarItem.HOME, ToolbarItem.TITLE, ToolbarItem.SIDEBAR,
                                    ToolbarItem.PEN, ToolbarItem.DASHED, ToolbarItem.CALLIGRAPHY,
                                    ToolbarItem.SPEED, ToolbarItem.TAPER, ToolbarItem.HIGHLIGHTER,
                                    ToolbarItem.ERASER, ToolbarItem.PAN, ToolbarItem.SELECT,
                                    ToolbarItem.LASSO, ToolbarItem.STYLES, ToolbarItem.MARGINS,
                                    ToolbarItem.VIEW, ToolbarItem.PAGE_NAV, ToolbarItem.ZOOM,
                                    ToolbarItem.FIT, ToolbarItem.ZOOM_LOCK, ToolbarItem.FULLSCREEN,
                                )
                            }
                            if (filteredEntries.isNotEmpty()) {
                                if (si > 0) Separator()
                                filteredEntries.forEach { entry ->
                                    ToolbarItemView(
                                        editor = editor,
                                        item = entry.item,
                                        toolIcons = toolIcons,
                                        configForTool = configForTool,
                                        setConfigForTool = setConfigForTool,
                                        switcherIndex = switcherIndex,
                                        setSwitcherIndex = { switcherIndex = it },
                                        onRename = { renaming = true },
                                        onOpenBackstage = onOpenBackstage,
                                        onInsertImage = onInsertImage,
                                        onAddStickers = onAddStickers,
                                        onToggleFullscreen = { editor.toggleFullscreen() },
                                        onImportTemplate = onImportTemplate,
                                        onInsertAudio = onInsertAudio,
                                        onRecordAudio = onRecordAudio,
                                        onTakePhoto = onTakePhoto,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (editor.inAppFullscreen) {
            // 3. MODO LEITURA + TELA CHEIA: Botão flutuante discreto sobre a página (sem barra preta)
            var hovered by remember { mutableStateOf(false) }
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(-24, 24),
                properties = PopupProperties(focusable = false),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (ev.type == PointerEventType.Enter) hovered = true
                                else if (ev.type == PointerEventType.Exit) hovered = false
                            }
                        }
                    },
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .alpha(if (hovered) 1f else 0.5f)
                            .clip(CircleShape)
                            .background(androidx.compose.ui.graphics.Color(0xFF2B2B2B))
                            .clickable { editor.toggleFullscreen() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = XnotesIcons.fullscreen,
                            contentDescription = stringResource(R.string.toolbar_fullscreen),
                            tint = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (editor.zoomLocked) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .alpha(if (hovered) 1f else 0.5f)
                                .clip(CircleShape)
                                .background(androidx.compose.ui.graphics.Color(0xFF2B2B2B))
                                .clickable { editor.toggleZoomLock() },
                            contentAlignment = Alignment.Center,
                        ) {
                        Icon(
                            imageVector = ZoomLockIcon,
                            contentDescription = "Destravar zoom",
                            tint = androidx.compose.ui.graphics.Color(0xFFFFD600),
                            modifier = Modifier.size(20.dp),
                        )
                        }
                    }
                }
            }
        }
    }

    if (renaming) {
        val renameFailed = stringResource(R.string.err_rename_note)
        RenameDialog(
            initial = editor.title,
            onConfirm = { name ->
                renaming = false
                if (!editor.renameCurrentDocument(name)) editor.message = renameFailed
            },
            onDismiss = { renaming = false },
        )
    }
}

/** Ícone de Retângulo Tracejado (estilo Samsung Notes) para a seleção em retângulo. */
private val ZoomLockIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ZoomLock",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(androidx.compose.ui.graphics.Color.White),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(7f, 11f); lineTo(17f, 11f); quadTo(19f, 11f, 19f, 13f)
            lineTo(19f, 19f); quadTo(19f, 21f, 17f, 21f)
            lineTo(7f, 21f); quadTo(5f, 21f, 5f, 19f)
            lineTo(5f, 13f); quadTo(5f, 11f, 7f, 11f); close()
            moveTo(8f, 11f); lineTo(8f, 7.5f)
            quadTo(8f, 3.5f, 12f, 3.5f)
            quadTo(16f, 3.5f, 16f, 7.5f)
            lineTo(16f, 11f)
            moveTo(12f, 14.5f); lineTo(12f, 17.5f)
        }
    }.build()
}

private val DashedRectIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "DashedRect",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(androidx.compose.ui.graphics.Color.White),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4f, 8.5f); lineTo(4f, 6f); quadTo(4f, 4f, 6f, 4f); lineTo(8.5f, 4f)
            moveTo(10.8f, 4f); lineTo(13.2f, 4f)
            moveTo(15.5f, 4f); lineTo(18f, 4f); quadTo(20f, 4f, 20f, 6f); lineTo(20f, 8.5f)
            moveTo(20f, 10.8f); lineTo(20f, 13.2f)
            moveTo(20f, 15.5f); lineTo(20f, 18f); quadTo(20f, 20f, 18f, 20f); lineTo(15.5f, 20f)
            moveTo(13.2f, 20f); lineTo(10.8f, 20f)
            moveTo(8.5f, 20f); lineTo(6f, 20f); quadTo(4f, 20f, 4f, 18f); lineTo(4f, 15.5f)
            moveTo(4f, 13.2f); lineTo(4f, 10.8f)
        }
    }.build()
}

/** Botão único de Canetas: abre diretamente o menu visual estilo Samsung Notes com as 5 canetas animadas. */
@Composable
private fun PenUnifiedButton(
    editor: Editor,
    activePen: Tool,
    toolIcons: Map<Tool, ImageVector>,
    configForTool: Tool?,
    setConfigForTool: (Tool?) -> Unit,
    onPickPen: (Tool) -> Unit,
) {
    val strokePens = listOf(Tool.SPEED, Tool.CALLIGRAPHY, Tool.PEN, Tool.DASHED, Tool.TAPER)
    val isPenArmed = editor.tool in strokePens
    val shownPen = if (isPenArmed) editor.tool else activePen
    val popupOpen = configForTool in strokePens

    Box {
        ToolbarIcon(
            icon = toolIcons[shownPen] ?: XnotesIcons.edit,
            contentDescription = stringResource(shownPen.labelRes),
            active = isPenArmed,
            glideKey = shownPen,
            hint = if (isPenArmed) stringResource(R.string.tip_tap_for_settings) else null,
        ) {
            if (isPenArmed) {
                setConfigForTool(if (popupOpen) null else shownPen)
            } else {
                onPickPen(shownPen)
                setConfigForTool(null)
            }
        }
        if (popupOpen) {
            ToolConfigPopup(
                editor = editor,
                tool = shownPen,
                onSelectPen = { chosen ->
                    onPickPen(chosen)
                    setConfigForTool(chosen)
                },
                onDismiss = { setConfigForTool(null) },
            )
        }
    }
}

/** Botão único de Seleção: une Laço e Retângulo tracejado com a opção de incluir objetos parcialmente selecionados. */
@Composable
private fun SelectUnifiedButton(
    editor: Editor,
    activeSelect: Tool,
    configForTool: Tool?,
    setConfigForTool: (Tool?) -> Unit,
    onPickSelect: (Tool) -> Unit,
) {
    val isSelectArmed = editor.tool == Tool.LASSO || editor.tool == Tool.SELECT
    val shownSelect = if (isSelectArmed) editor.tool else activeSelect
    val popupOpen = configForTool == Tool.SELECT || configForTool == Tool.LASSO

    val icon = if (shownSelect == Tool.SELECT) DashedRectIcon else XnotesIcons.lasso

    Box {
        ToolbarIcon(
            icon = icon,
            contentDescription = "Modo de seleção",
            active = isSelectArmed,
            glideKey = shownSelect,
            hint = if (isSelectArmed) stringResource(R.string.tip_tap_for_settings) else null,
        ) {
            if (isSelectArmed) {
                setConfigForTool(if (popupOpen) null else shownSelect)
            } else {
                onPickSelect(shownSelect)
                setConfigForTool(null)
            }
        }
        if (popupOpen) {
            val pal = LocalPalette.current
            var includePartial by remember { mutableStateOf(SelectionMath.includePartial) }
            val baseCfg = remember { editor.toolConfig(Tool.SELECT) }
            var switchBack by remember { mutableStateOf(baseCfg.switchBackAfterSelect) }

            DropdownMenu(
                expanded = true,
                onDismissRequest = { setConfigForTool(null) },
            ) {
                Column(Modifier.width(290.dp).padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Modo de seleção",
                            color = pal.text.toComposeColor(),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(pal.surface.toComposeColor())
                                .clickable { setConfigForTool(null) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(XnotesIcons.close, "Fechar", tint = pal.textDim.toComposeColor(), modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        Triple(Tool.LASSO, "Laço", XnotesIcons.lasso),
                        Triple(Tool.SELECT, "Retângulo", DashedRectIcon),
                    ).forEach { (modeTool, label, modeIcon) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onPickSelect(modeTool) }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = shownSelect == modeTool,
                                onClick = { onPickSelect(modeTool) },
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(modeIcon, contentDescription = label, tint = pal.text.toComposeColor(), modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(label, color = pal.text.toComposeColor(), fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Incluir objetos parcialmente selecionados",
                            color = pal.text.toComposeColor(),
                            fontSize = 12.5.sp,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Switch(
                            checked = includePartial,
                            onCheckedChange = {
                                includePartial = it
                                SelectionMath.includePartial = it
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.caption_switch_back),
                            color = pal.text.toComposeColor(),
                            fontSize = 12.5.sp,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Switch(
                            checked = switchBack,
                            onCheckedChange = {
                                switchBack = it
                                editor.updateToolConfig(Tool.SELECT, baseCfg.copy(switchBackAfterSelect = it))
                            },
                        )
                    }
                }
            }
        }
    }
}


/** Renders one toolbar item by id, reusing the same controls/popups the bar has always used. */
@Composable
private fun ToolbarItemView(
    editor: Editor,
    item: ToolbarItem,
    toolIcons: Map<Tool, ImageVector>,
    configForTool: Tool?,
    setConfigForTool: (Tool?) -> Unit,
    switcherIndex: Int?,
    setSwitcherIndex: (Int?) -> Unit,
    onRename: () -> Unit,
    onOpenBackstage: () -> Unit,
    onInsertImage: () -> Unit,
    onAddStickers: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onImportTemplate: () -> Unit,
    onInsertAudio: () -> Unit,
    onRecordAudio: () -> Unit,
    onTakePhoto: () -> Unit,
) {
    when (item) {
        ToolbarItem.WAYPOINTS, ToolbarItem.MINIMAP -> Unit
        ToolbarItem.HOME -> ToolbarIcon(XnotesIcons.prev, stringResource(R.string.toolbar_home)) { onOpenBackstage() }
        ToolbarItem.TITLE -> Unit
        ToolbarItem.SIDEBAR -> ToolbarIcon(XnotesIcons.sidebar, stringResource(R.string.side_panel), active = editor.sidebarVisible, shortcut = Keys.SIDEBAR) { editor.toggleSidebar() }

        ToolbarItem.PEN, ToolbarItem.DASHED, ToolbarItem.CALLIGRAPHY, ToolbarItem.SPEED,
        ToolbarItem.TAPER, ToolbarItem.HIGHLIGHTER, ToolbarItem.ERASER, ToolbarItem.PAN,
        ToolbarItem.SELECT, ToolbarItem.LASSO, ToolbarItem.SCREENSHOT, ToolbarItem.SHAPE,
        ToolbarItem.TEXT, ToolbarItem.TEXT_BOX, ToolbarItem.TAPE, ToolbarItem.INSERT_SPACE -> {
            val tool = Tool.fromId(item.id)
            if (tool != null) ToolButton(editor, tool, toolIcons[tool], configForTool, setConfigForTool)
        }

        ToolbarItem.MARKUP ->
            if (editor.hasPdf) ToolButton(editor, Tool.MARKUP, toolIcons[Tool.MARKUP], configForTool, setConfigForTool)

        ToolbarItem.WAND ->
            ToolbarIcon(XnotesIcons.magicWand, stringResource(R.string.tool_wand), active = editor.wandEnabled) { editor.toggleWand() }
        ToolbarItem.RULER ->
            ToolbarIcon(XnotesIcons.ruler, stringResource(R.string.tool_ruler), active = editor.rulerVisible) { editor.toggleRuler() }

        ToolbarItem.IMAGE -> NoteInsertMenu(editor, onInsertImage, onTakePhoto, onAddStickers, onInsertAudio, onRecordAudio)

        ToolbarItem.UNDO -> ToolbarIcon(XnotesIcons.undo, stringResource(R.string.undo), enabled = editor.canUndo, shortcut = Keys.UNDO) { editor.undo() }
        ToolbarItem.REDO -> ToolbarIcon(XnotesIcons.redo, stringResource(R.string.redo), enabled = editor.canRedo, shortcut = Keys.REDO) { editor.redo() }

        ToolbarItem.PAGE_NAV, ToolbarItem.STYLES, ToolbarItem.MARGINS,
        ToolbarItem.VIEW, ToolbarItem.ZOOM, ToolbarItem.FIT,
        ToolbarItem.ZOOM_LOCK, ToolbarItem.FULLSCREEN -> Unit

        ToolbarItem.COLORS -> editor.toolbarColors.take(editor.toolbarColorCount).forEachIndexed { i, color ->
            Box {
                Swatch(
                    color = color.toComposeColor(),
                    active = i == editor.activeColorIndex,
                    drag = editor,
                    ink = color,
                    onClick = { if (i == editor.activeColorIndex) setSwitcherIndex(i) else editor.pickColor(i) },
                )
                if (switcherIndex == i) ColorSwitcherPopup(editor, i) { setSwitcherIndex(null) }
            }
        }
    }
}


/** A stroke/edit tool button: arms the tool, and re-clicking an armed config tool opens its popup. */
@Composable
private fun ToolButton(
    editor: Editor,
    tool: Tool,
    icon: ImageVector?,
    configForTool: Tool?,
    setConfigForTool: (Tool?) -> Unit,
) {
    if (icon == null) return
    val armed = editor.tool == tool
    val configurable = tool.isStroke || tool == Tool.SHAPE || tool == Tool.ERASER || tool == Tool.SELECT || tool == Tool.TEXT || tool == Tool.MARKUP || tool == Tool.TAPE
    Box {
        ToolbarIcon(
            icon,
            stringResource(tool.labelRes),
            active = armed,
            glideKey = tool,
            hint = if (armed && configurable) stringResource(R.string.tip_tap_for_settings) else null,
            shortcut = PAGED_TOOL_KEYS[tool],
        ) {
            if (armed && configurable) {
                setConfigForTool(tool)
            } else {
                editor.selectTool(tool)
                setConfigForTool(null)
            }
        }
        if (configForTool == tool) {
            when {
                tool == Tool.SHAPE -> ShapeConfigPopup(editor) { setConfigForTool(null) }
                tool == Tool.ERASER -> EraserConfigPopup(editor) { setConfigForTool(null) }
                tool == Tool.SELECT -> SelectConfigPopup(editor) { setConfigForTool(null) }
                tool == Tool.TEXT -> TextToolConfigPopup(editor) { setConfigForTool(null) }
                tool == Tool.MARKUP -> MarkupToolPopup(editor) { setConfigForTool(null) }
                tool == Tool.TAPE -> TapeConfigPopup(editor) { setConfigForTool(null) }
                else -> ToolConfigPopup(editor, tool) { setConfigForTool(null) }
            }
        }
    }
}

/** The single keys that arm a tool in a note (see [Editor.handleKeyDown]). */
private val PAGED_TOOL_KEYS = mapOf(
    Tool.PEN to "P",
    Tool.CALLIGRAPHY to "C",
    Tool.HIGHLIGHTER to "H",
    Tool.ERASER to "E",
    Tool.SELECT to "V",
    Tool.LASSO to "L",
    Tool.SHAPE to "S",
    Tool.TEXT to "T",
)

/** Renames the open note: a small prefilled text field; the ".xnote" suffix is implicit. */
@Composable
private fun RenameDialog(initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_note)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { if (text.isBlank()) onDismiss() else onConfirm(text) }) { Text(stringResource(R.string.rename)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Opens the page-styles popup (paper colour + ruling) for the document and the current page. */
@Composable
private fun StylesButton(editor: Editor, onImportTemplate: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    PrewarmTemplateThumbs(editor, open)
    Box {
        ToolbarIcon(XnotesIcons.sliders, stringResource(R.string.toolbar_styles)) { open = true }
        if (open) StylesPopup(editor, onImportTemplate) { open = false }
    }
}

/** Opens the page-margins popup (extra paper on any edge, for the document or the current page). */
@Composable
private fun MarginsButton(editor: Editor) {
    var open by remember { mutableStateOf(false) }
    Box {
        ToolbarIcon(XnotesIcons.margins, stringResource(R.string.toolbar_margins)) { open = true }
        if (open) MarginsPopup(editor) { open = false }
    }
}

/** Opens the view menu (viewing mode, scroll direction, free movement, PDF filters, rotation, scrollbar). */
@Composable
private fun ViewButton(editor: Editor) {
    var open by remember { mutableStateOf(false) }
    Box {
        ToolbarIcon(XnotesIcons.view, stringResource(R.string.toolbar_view)) { open = true }
        if (open) ViewMenuPopup(editor) { open = false }
    }
}

/**
 * While the hovering pen edge-scrolls the document, a soft glow and arrow at that edge show
 * the direction and how hard it is scrolling, so the pen distance can be dosed by eye.
 * Purely visual: it never takes touches.
 */
@Composable
fun EdgeScrollIndicator(editor: Editor) {
    val v = editor.edgeScrollIndicator
    if (v == 0f) return
    val palette = LocalPalette.current
    val accent = palette.accent.toComposeColor()
    val down = v > 0f
    val strength = abs(v).coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(if (down) Alignment.BottomCenter else Alignment.TopCenter)
                .fillMaxWidth()
                .height(64.dp)
                .background(
                    Brush.verticalGradient(
                        if (down) {
                            listOf(androidx.compose.ui.graphics.Color.Transparent, accent.copy(alpha = 0.28f * strength))
                        } else {
                            listOf(accent.copy(alpha = 0.28f * strength), androidx.compose.ui.graphics.Color.Transparent)
                        },
                    ),
                ),
        )
        Box(
            Modifier
                .align(if (down) Alignment.BottomCenter else Alignment.TopCenter)
                .padding(vertical = 10.dp)
                .size(34.dp)
                .alpha(0.35f + 0.65f * strength)
                .clip(CircleShape)
                .background(palette.surface.toComposeColor().copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (down) "▼" else "▲",
                color = accent,
                fontSize = (13 + 7 * strength).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private const val SELECT_FADE_MS = 150

/**
 * The armed-tool circle of one bar, drawn once behind the row so it can glide from the old tool to
 * the new one. Tool buttons report their centres here and the row paints the circle.
 */
internal class ToolGlide {
    val centers = mutableStateMapOf<Any, Offset>()
    var row: LayoutCoordinates? = null
}

internal val LocalToolGlide = staticCompositionLocalOf<ToolGlide?> { null }

/** One hop of the glide along the bar: where it set out from and is headed, and how far it may stretch. */
private class GlideTrip {
    var from = 0f
    var to = 0f
    /** Where the circle sits across the bar. */
    var across = 0f
    var stretch = 0f
    /** Stretch left over from a hop cut short, let go of over the new one. */
    var carry = 0f

    /** Where the circle's centre is at [t] of the way: eased in and out along a half cosine. */
    fun x(t: Float) = from + (to - from) * (1 - cos(PI * t).toFloat()) / 2

    /** How drawn out it is at [t]: in step with its speed, so it swells and settles smoothly. */
    fun drawnOut(t: Float) = stretch * sin(PI * t).toFloat() + carry * (1 + cos(PI * t).toFloat()) / 2
}

/**
 * Paints [glide]'s circle under the button keyed [armed]. On a change it eases across to the new
 * tool, drawn out in proportion to its speed: the stretch builds slowly, peaks midway and gathers
 * back into a circle as it lands.
 */
@Composable
internal fun Modifier.toolGlide(glide: ToolGlide, armed: Any?): Modifier {
    val target = glide.centers[armed]
    val density = LocalDensity.current
    val bar = LocalBar.current
    val r = with(density) { bar.circle.toPx() / 2 }
    val trip = remember { GlideTrip() }
    val progress = remember { Animatable(1f) }
    val shown = remember { Animatable(0f) }
    LaunchedEffect(target) {
        if (target == null) {
            shown.animateTo(0f, tween(SELECT_FADE_MS))
            return@LaunchedEffect
        }
        val t = progress.value
        val along = if (bar.vertical) target.y else target.x
        trip.carry = if (shown.value == 0f) 0f else trip.drawnOut(t)
        trip.from = if (shown.value == 0f) along else trip.x(t)
        trip.to = along
        trip.across = if (bar.vertical) target.x else target.y
        val hopDp = abs(trip.to - trip.from) / density.density
        // Longer hops stretch further, levelling off towards the cap rather than hitting it.
        trip.stretch = with(density) { GLIDE_MAX_STRETCH.toPx() } * (1 - exp(-hopDp / GLIDE_REACH_DP))
        launch { shown.animateTo(1f, tween(SELECT_FADE_MS)) }
        progress.snapTo(0f)
        progress.animateTo(1f, tween((GLIDE_BASE_MS + hopDp * GLIDE_MS_PER_DP).toInt().coerceAtMost(GLIDE_MAX_MS), easing = LinearEasing))
    }
    val fill = LocalPalette.current.selectionBackground.toComposeColor()
    return onPlaced { glide.row = it }.drawBehind {
        if (shown.value == 0f) return@drawBehind
        val t = progress.value
        val x = trip.x(t)
        val s = trip.drawnOut(t)
        // The leading side takes most of the stretch, so the tail seems to trail behind.
        val ahead = if (trip.to >= trip.from) GLIDE_LEAD else 1 - GLIDE_LEAD
        val start = x - r - s * (1 - ahead)
        drawRoundRect(
            fill.copy(alpha = fill.alpha * shown.value),
            topLeft = if (bar.vertical) Offset(trip.across - r, start) else Offset(start, trip.across - r),
            size = if (bar.vertical) Size(2 * r, 2 * r + s) else Size(2 * r + s, 2 * r),
            cornerRadius = CornerRadius(r),
        )
    }
}

private val GLIDE_MAX_STRETCH = 48.dp
private const val GLIDE_REACH_DP = 120f
private const val GLIDE_LEAD = 0.65f
private const val GLIDE_MS_PER_DP = 0.6f
private const val GLIDE_BASE_MS = 80f
private const val GLIDE_MAX_MS = 300

/**
 * A toolbar button, named by a tooltip when the pen hovers it. With a [glideKey] it is one of the
 * bar's tools and its selection is the bar's gliding circle; otherwise [active] fades in a circle
 * of its own.
 */
@Composable
internal fun ToolbarIcon(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    enabled: Boolean = true,
    glideKey: Any? = null,
    hint: String? = null,
    shortcut: String? = null,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    val bar = LocalBar.current
    val glide = if (glideKey != null) LocalToolGlide.current else null
    val tint by animateColorAsState(
        when {
            !enabled -> palette.disabled.toComposeColor()
            active -> palette.selectionForeground.toComposeColor()
            else -> palette.textDim.toComposeColor()
        },
        // A gliding circle takes a moment to arrive, so the icon turns with it rather than ahead of it.
        tween(if (glide != null) 2 * SELECT_FADE_MS else SELECT_FADE_MS), label = "toolTint",
    )
    val fill by animateFloatAsState(if (active && glide == null) 1f else 0f, tween(SELECT_FADE_MS), label = "toolFill")
    if (glide != null) DisposableEffect(glide, glideKey) { onDispose { glide.centers.remove(glideKey) } }
    val circle = palette.selectionBackground.toComposeColor()
    // No ripple: the circle is the feedback, and a white flash over it reads as a glitch.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.85f else 1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "toolPress")
    Tooltip(contentDescription, hint = hint, shortcut = shortcut) {
        Box(
            Modifier.size(bar.button).clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(bar.circle)
                    .then(
                        if (glide == null || glideKey == null) Modifier
                        else Modifier.onGloballyPositioned { c ->
                            glide.row?.let { glide.centers[glideKey] = it.localPositionOf(c, Offset(c.size.width / 2f, c.size.height / 2f)) }
                        },
                    )
                    .drawBehind { if (fill > 0f) drawCircle(circle.copy(alpha = circle.alpha * fill)) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(bar.icon).graphicsLayer { scaleX = press; scaleY = press })
            }
        }
    }
}

/** Closes this pane of a split, leaving the other one to fill the window. Shown on both toolbars. */
@Composable
internal fun ClosePaneButton(onClose: () -> Unit) {
    Rule()
    ToolbarIcon(XnotesIcons.close, stringResource(R.string.close_pane), onClick = onClose)
}

/** A toolbar ink swatch; given a [drag] host and its [ink], it can also be pulled off the bar onto the page to fill. */
@Composable
internal fun Swatch(
    color: androidx.compose.ui.graphics.Color,
    active: Boolean,
    drag: ColorDropHost? = null,
    ink: Rgba? = null,
    onClick: () -> Unit,
) {
    val bar = LocalBar.current
    Box(
        modifier = Modifier
            .then(if (bar.vertical) Modifier.padding(vertical = 3.dp) else Modifier.padding(horizontal = 3.dp))
            .size(bar.swatch)
            .then(if (drag != null && ink != null) Modifier.colorDragSource(drag, ink, bar.vertical) else Modifier)
            // The selection ring takes the swatch's own colour, not the theme accent.
            .then(if (active) Modifier.border(2.dp, color, CircleShape) else Modifier)
            .padding(4.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(onClick = onClick),
    )
}

@Composable
internal fun Label(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = LocalPalette.current.textDim.toComposeColor(),
        fontSize = LocalBar.current.label,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(horizontal = 4.dp),
    )
}

@Composable
internal fun Separator() {
    Box(Modifier.padding(if (LocalBar.current.vertical) PaddingValues(vertical = 4.dp) else PaddingValues(horizontal = 4.dp))) { Rule() }
}

/** A hairline across the bar. */
@Composable
private fun Rule() {
    val bar = LocalBar.current
    Box(
        Modifier
            .then(if (bar.vertical) Modifier.height(1.dp).width(bar.rule) else Modifier.width(1.dp).height(bar.rule))
            .background(LocalPalette.current.border.toComposeColor()),
    )
}

/** "3 / 12" along the bar; down a side rail, where that is too wide, the two numbers stack. */
@Composable
private fun PageCounter(current: Int, count: Int, modifier: Modifier) {
    if (!LocalBar.current.vertical) {
        Label("$current / $count", modifier)
        return
    }
    Column(modifier.padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label("$current")
        Rule()
        Label("$count")
    }
}

@Composable
private fun NoteInsertMenu(editor: Editor, onInsertImage: () -> Unit, onTakePhoto: () -> Unit, onAddStickers: () -> Unit, onInsertAudio: () -> Unit, onRecordAudio: () -> Unit) {
    var stickersOpen by remember { mutableStateOf(false) }
    InsertButton(
        owner = editor,
        imageRows = listOf(
            InsertRow(XnotesIcons.image, stringResource(R.string.insert_image_ellipsis)) { onInsertImage() },
            InsertRow(XnotesIcons.camera, stringResource(R.string.take_photo)) { onTakePhoto() },
            InsertRow(XnotesIcons.paste, stringResource(R.string.paste_image)) { editor.pasteImage() },
            InsertRow(XnotesIcons.sticker, stringResource(R.string.stickers), more = true) { stickersOpen = true },
        ),
        onAudioFromFile = onInsertAudio,
        onRecord = onRecordAudio,
    ) {
        if (stickersOpen) StickersMenu(editor, onAddStickers) { stickersOpen = false }
    }
}

/**
 * The sticker library popup: a grid of saved images that insert with one tap, so a
 * recurring image never needs the gallery round trip. Stickers live on disk (see
 * [Editor.stickers]); each tile decodes its own small preview off the main thread.
 */
@Composable
private fun StickersMenu(editor: Editor, onAddStickers: () -> Unit, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    DropdownMenu(expanded = true, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.add_stickers)) },
            leadingIcon = { Icon(XnotesIcons.plus, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onAddStickers,
        )
        if (editor.stickers.isEmpty()) {
            Text(
                stringResource(R.string.no_stickers),
                color = palette.textDim.toComposeColor(),
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        } else {
            // Both dimensions must be fixed: the menu measures its content by intrinsics, which a
            // lazy grid cannot answer (it crashes) — a fixed size short-circuits the query.
            val rows = ((editor.stickers.size + 2) / 3).coerceAtMost(3)
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .width(72.dp * 3 + 6.dp * 2)
                    .height(72.dp * rows + 6.dp * (rows - 1)),
            ) {
                items(editor.stickers, key = { it.name }) { file ->
                    StickerTile(
                        file = file,
                        onInsert = { editor.insertSticker(file); onDismiss() },
                        onRemove = { editor.removeSticker(file) },
                    )
                }
            }
            Text(
                stringResource(R.string.stickers_hint),
                color = palette.textDim.toComposeColor(),
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StickerTile(file: java.io.File, onInsert: () -> Unit, onRemove: () -> Unit) {
    val palette = LocalPalette.current
    val thumbPx = with(LocalDensity.current) { 72.dp.roundToPx() }
    val thumb by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            ImageDecoder.decodeSampledFile(file.path, thumbPx, thumbPx)?.asImageBitmap()
        }
    }
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(MaterialTheme.shapes.small)
            .border(1.dp, palette.border.toComposeColor(), MaterialTheme.shapes.small)
            .combinedClickable(onClick = onInsert, onLongClick = onRemove),
        contentAlignment = Alignment.Center,
    ) {
        thumb?.let {
            Image(
                bitmap = it,
                contentDescription = stringResource(R.string.sticker),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(3.dp),
            )
        }
    }
}

@Composable
private fun FitMenu(editor: Editor) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        ToolbarIcon(XnotesIcons.fit, stringResource(R.string.toolbar_fit)) { expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.fit_page)) }, onClick = { editor.fitPage(); expanded = false })
            DropdownMenuItem(text = { Text(stringResource(R.string.fit_width)) }, onClick = { editor.fitWidth(); expanded = false })
            DropdownMenuItem(text = { Text(stringResource(R.string.fit_height)) }, onClick = { editor.fitHeight(); expanded = false })
        }
    }
}
/**
 * Botão e menu de Grupos de Ferramentas Personalizados:
 * Permite alternar entre "Mostrar todas", grupos salvos pelo usuário e criar/editar grupos
 * escolhendo exatamente quais ferramentas ficam visíveis na barra.
 */
@Composable
private fun ToolGroupButton(editor: Editor) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("altnotes_tool_groups", 0) }
    var menuOpen by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf(false) }
    var activeGroup by remember { mutableStateOf(prefs.getString("active_group", "all") ?: "all") }
    var savedGroups by remember {
        mutableStateOf<List<String>>(prefs.getStringSet("group_names", null)?.toList()?.sorted() ?: emptyList())
    }

    fun applyItems(visibleSet: Set<ToolbarItem>?) {
        val base = com.xnotes.core.tools.ToolbarLayout.DEFAULT
        if (visibleSet == null) {
            editor.applyToolbarLayout(base)
        } else {
            // Mantém sempre o botão Início (HOME) e Cores (COLORS) + as ferramentas escolhidas no grupo
            val next = base.copy(
                sections = base.sections.map { sec ->
                    sec.copy(
                        entries = sec.entries.map { e ->
                            e.copy(visible = e.item == ToolbarItem.HOME || e.item in visibleSet)
                        }
                    )
                }
            )
            editor.applyToolbarLayout(next)
        }
    }

    fun selectGroup(name: String) {
        activeGroup = name
        prefs.edit().putString("active_group", name).apply()
        if (name == "all") {
            applyItems(null)
        } else {
            val raw = prefs.getString("group_$name", "") ?: ""
            val items = raw.split(",").mapNotNull { ToolbarItem.fromId(it.trim()) }.toSet()
            if (items.isNotEmpty()) applyItems(items)
        }
    }

    fun deleteGroup(name: String) {
        val next = savedGroups.filter { it != name }
        savedGroups = next
        prefs.edit().putStringSet("group_names", next.toSet()).remove("group_$name").apply()
        if (activeGroup == name) selectGroup("all")
    }

    Box {
        ToolbarIcon(
            icon = XnotesIcons.layers,
            contentDescription = "Grupos de ferramentas",
            active = activeGroup != "all",
        ) {
            menuOpen = true
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (activeGroup == "all") "✓ Mostrar todas" else "Mostrar todas",
                    )
                },
                onClick = {
                    menuOpen = false
                    selectGroup("all")
                },
            )
            savedGroups.forEach { groupName ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (activeGroup == groupName) "✓ $groupName" else groupName,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "✕",
                                color = LocalPalette.current.danger.toComposeColor(),
                                modifier = Modifier
                                    .padding(start = 12.dp)
                                    .clickable { deleteGroup(groupName) },
                            )
                        }
                    },
                    onClick = {
                        menuOpen = false
                        selectGroup(groupName)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("+ Criar / Editar grupo…") },
                onClick = {
                    menuOpen = false
                    editingGroup = true
                },
            )
        }
    }

    if (editingGroup) {
        var groupName by remember { mutableStateOf("") }
        val selectableTools = remember {
            listOf(
                ToolbarItem.PEN to "Caneta",
                ToolbarItem.HIGHLIGHTER to "Marca-texto",
                ToolbarItem.ERASER to "Borracha",
                ToolbarItem.SCREENSHOT to "Captura / Recorte",
                ToolbarItem.LASSO to "Laço",
                ToolbarItem.SELECT to "Selecionar",
                ToolbarItem.PAN to "Mover tela",
                ToolbarItem.TAPE to "Fita adesiva",
                ToolbarItem.INSERT_SPACE to "Inserir espaço",
                ToolbarItem.SHAPE to "Formas",
                ToolbarItem.RULER to "Régua",
                ToolbarItem.TEXT to "Texto",
                ToolbarItem.TEXT_BOX to "Caixa de texto",
                ToolbarItem.MARKUP to "Marcação de PDF",
                ToolbarItem.WAND to "Tinta mágica",
                ToolbarItem.CALLIGRAPHY to "Caligrafia",
                ToolbarItem.DASHED to "Tracejado",
                ToolbarItem.IMAGE to "Inserir Imagem/Áudio",
                ToolbarItem.COLORS to "Paleta de Cores",
                ToolbarItem.UNDO to "Desfazer",
                ToolbarItem.REDO to "Refazer",
                ToolbarItem.PAGE_NAV to "Navegação de páginas",
                ToolbarItem.ZOOM to "Zoom",
                ToolbarItem.FIT to "Ajustar página",
                ToolbarItem.VIEW to "Modo de visualização",
                ToolbarItem.SIDEBAR to "Painel lateral",
                ToolbarItem.FULLSCREEN to "Tela cheia",
            )
        }
        var checkedItems by remember {
            mutableStateOf(
                setOf(
                    ToolbarItem.PEN,
                    ToolbarItem.HIGHLIGHTER,
                    ToolbarItem.ERASER,
                    ToolbarItem.SCREENSHOT,
                    ToolbarItem.LASSO,
                    ToolbarItem.COLORS,
                    ToolbarItem.UNDO,
                    ToolbarItem.REDO,
                )
            )
        }

        AlertDialog(
            onDismissRequest = { editingGroup = false },
            title = { Text("Novo grupo de ferramentas") },
            text = {
                Column(
                    modifier = Modifier
                        .height(340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        singleLine = true,
                        label = { Text("Nome do grupo (ex: Leitura, Resumo)") },
                    )
                    selectableTools.forEach { (item, label) ->
                        val isChecked = item in checkedItems
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable {
                                    checkedItems = if (isChecked) checkedItems - item else checkedItems + item
                                }
                                .padding(vertical = 2.dp),
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { on ->
                                    checkedItems = if (on) checkedItems + item else checkedItems - item
                                },
                            )
                            Text(label, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleanName = groupName.trim()
                        if (cleanName.isNotEmpty() && checkedItems.isNotEmpty()) {
                            val nextNames = (savedGroups + cleanName).distinct().sorted()
                            savedGroups = nextNames
                            val serialized = checkedItems.joinToString(",") { it.id }
                            prefs.edit()
                                .putStringSet("group_names", nextNames.toSet())
                                .putString("group_$cleanName", serialized)
                                .apply()
                            selectGroup(cleanName)
                            editingGroup = false
                        }
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingGroup = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}


