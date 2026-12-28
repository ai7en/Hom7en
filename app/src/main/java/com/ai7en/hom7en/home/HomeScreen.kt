package com.ai7en.hom7en.home

import android.content.Intent
import android.content.pm.ShortcutInfo
import androidx.compose.runtime.produceState
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.hom7en.R
import com.ai7en.hom7en.data.AppEntry
import com.ai7en.hom7en.data.AppItem
import com.ai7en.hom7en.data.AppRepository
import com.ai7en.hom7en.data.DisplaySettings
import com.ai7en.hom7en.data.DragSource
import com.ai7en.hom7en.data.DropTarget
import com.ai7en.hom7en.data.EmptyItem
import com.ai7en.hom7en.data.FolderItem
import com.ai7en.hom7en.data.HomeItem
import com.ai7en.hom7en.data.HomeLayout
import com.ai7en.hom7en.data.SavedLayout
import com.ai7en.hom7en.ui.components.StylePanel
import java.util.UUID
import kotlin.math.roundToInt

internal const val FOLDER_COLUMNS = 4

private data class MenuTarget(val app: AppEntry, val placement: MenuPlacement, val folderId: String?)

@Composable
fun HomeScreen(
    repo: AppRepository,
    saved: SavedLayout?,
    display: DisplaySettings,
    onOverlayChange: (Boolean) -> Unit,
    hiddenKeys: Set<String>,
    onSetLayout: (HomeLayout) -> Unit,
    onHide: (String) -> Unit,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val state by repo.state.collectAsStateWithLifecycle()
    val byKey = remember(state) { state.apps.associateBy { it.key } }
    val defaultFolderName = stringResource(R.string.folder_default)
    val pageSize = display.columns * display.rows

    // Пока раскладка не прочитана из хранилища, не показываем значки (иначе мелькнёт раскладка по умолчанию).
    val layout = remember(saved, state, pageSize) {
        saved?.layout ?: run {
            val dockKeys = state.dock.map { it.key }
            HomeLayout(state.apps.filter { it.key !in dockKeys }.take(pageSize).map { AppItem(it.key) }, dockKeys)
        }
    }
    val visibleItems = remember(layout, byKey, hiddenKeys, saved) {
        if (saved == null) emptyList() else layout.items.filter { item ->
            when (item) {
                EmptyItem -> true
                is AppItem -> byKey.containsKey(item.key) && item.key !in hiddenKeys
                is FolderItem -> item.keys.any { byKey.containsKey(it) && it !in hiddenKeys }
            }
        }
    }
    val visibleTrimmed = visibleItems.dropLastWhile { it is EmptyItem }
    val dockEntries = remember(layout, byKey, hiddenKeys, saved) {
        if (saved == null) emptyList() else layout.dock.mapNotNull { byKey[it] }.filter { it.key !in hiddenKeys }
    }
    val drawerApps = remember(state, hiddenKeys) { state.apps.filter { it.key !in hiddenKeys } }
    val pages = remember(visibleTrimmed, pageSize) { visibleTrimmed.chunked(pageSize) }

    val drag = remember { DragController() }
    // Во время перетаскивания после полной последней страницы появляется пустая: на неё можно бросить значок.
    val extraPage = drag.active && pages.isNotEmpty() && pages.last().size == pageSize
    val pageCount = pages.size.coerceAtLeast(1) + if (extraPage) 1 else 0
    val pagerState = rememberPagerState { pageCount }

    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf<MenuTarget?>(null) }
    var openFolderId by remember { mutableStateOf<String?>(null) }
    val openFolder = layout.items.firstOrNull { it.id == openFolderId } as? FolderItem
    var folderName by remember(openFolderId) { mutableStateOf(openFolder?.name ?: "") }
    var origin by remember { mutableStateOf(Offset.Zero) }

    val openThresholdPx = with(density) { 72.dp.toPx() }
    val edgePx = with(density) { 40.dp.toPx() }
    val tileSize = LocalTileSize.current
    val ghostHalfPx = with(density) { (tileSize / 2).toPx() }

    fun closeFolder() {
        val id = openFolderId
        if (id != null) {
            val n = folderName.trim().ifEmpty { defaultFolderName }
            if (n != openFolder?.name) onSetLayout(layout.renameFolder(id, n))
        }
        openFolderId = null
    }

    // Порядок важен: обработчик, объявленный позже, срабатывает первым (меню → папка → панель → рабочий стол).
    BackHandler(enabled = drawerOpen) { drawerOpen = false }
    BackHandler(enabled = openFolder != null) { closeFolder() }
    BackHandler(enabled = menu != null) { menu = null }

    val hover by remember(visibleItems, dockEntries, layout) {
        derivedStateOf {
            val id = drag.activeId
            if (id == null) null
            else resolveDrop(drag.pointer, drag, id, layout.items.any { it.id == id && it is FolderItem }, visibleItems, pagerState.currentPage, dockEntries.size, pageSize, display.columns, display.rows)
        }
    }

    // Номер клетки считается по видимым значкам; в раскладке есть ещё скрытые, поэтому переводим его.
    fun withSlot(t: DropTarget?): DropTarget? {
        if (t !is DropTarget.Slot) return t
        val g = t.index
        val real = visibleItems.getOrNull(g)
        return DropTarget.Slot(if (real != null) layout.items.indexOf(real) else layout.items.size + (g - visibleItems.size))
    }

    SideEffect {
        drag.finish = { id, source, pointer, moved ->
            if (!moved) {
                byKey[id]?.let { app ->
                    val placement = when {
                        source == DragSource.Dock -> MenuPlacement.Dock
                        source == DragSource.Drawer -> if (layout.isPlaced(app.key)) MenuPlacement.OnHome else MenuPlacement.NotOnHome
                        else -> MenuPlacement.OnHome
                    }
                    menu = MenuTarget(app, placement, null)
                }
            } else if (source == DragSource.Drawer) {
                drawerOpen = false
                val target = resolveDrop(pointer, drag, id, false, visibleItems, pagerState.currentPage, dockEntries.size, pageSize, display.columns, display.rows)
                if (target != null) layout.placeFromDrawer(id, withSlot(target)!!, UUID.randomUUID().toString(), defaultFolderName)?.let(onSetLayout)
            } else {
                val isFolder = layout.items.any { it.id == id && it is FolderItem }
                val target = resolveDrop(pointer, drag, id, isFolder, visibleItems, pagerState.currentPage, dockEntries.size, pageSize, display.columns, display.rows)
                if (target != null) {
                    layout.applyDrop(id, source == DragSource.Dock, withSlot(target)!!, UUID.randomUUID().toString(), defaultFolderName)?.let(onSetLayout)
                }
            }
        }
    }

    // Перелистывание страниц у края экрана во время перетаскивания.
    val edge by remember {
        derivedStateOf {
            val r = drag.pagerRect
            if (!drag.active || r == null) 0
            else if (drag.pointer.x < r.left + edgePx) -1
            else if (drag.pointer.x > r.right - edgePx) 1
            else 0
        }
    }
    LaunchedEffect(edge) {
        if (edge != 0) {
            while (true) {
                kotlinx.coroutines.delay(700)
                val target = pagerState.currentPage + edge
                if (target in 0 until pagerState.pageCount) pagerState.animateScrollToPage(target)
            }
        }
    }

    val drawerDragging = drag.active && drag.source == DragSource.Drawer
    val overlayOpen = (drawerOpen && !drawerDragging) || openFolder != null || menu != null
    LaunchedEffect(overlayOpen) { onOverlayChange(overlayOpen) }

    val allAppsLabel = stringResource(R.string.all_apps)
    val settingsLabel = stringResource(R.string.open_setup)

    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(allAppsLabel) { drawerOpen = true; true },
                    CustomAccessibilityAction(settingsLabel) { onOpenSetup(); true },
                )
            }
            .pointerInput(Unit) {
                // Свайп вверх по рабочему столу открывает панель приложений.
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onVerticalDrag = { _, dy -> total += dy },
                    onDragEnd = { if (total < -openThresholdPx) drawerOpen = true },
                )
            },
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            HorizontalPager(
                pagerState,
                Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { drag.pagerRect = it.boundsInRoot() },
                key = { it },
            ) { index ->
                AppPage(
                    items = pages.getOrNull(index).orEmpty(),
                    byKey = byKey,
                    hiddenKeys = hiddenKeys,
                    repo = repo,
                    drag = drag,
                    hover = hover,
                    onMenu = { app -> menu = MenuTarget(app, if (layout.isPlaced(app.key)) MenuPlacement.OnHome else MenuPlacement.NotOnHome, null) },
                    onOpenFolder = { openFolderId = it },
                    onEmptyLongPress = onOpenSetup,
                    columns = display.columns,
                    rows = display.rows,
                )
            }
            PageDots(pageCount, pagerState.currentPage)
            Dock(dockEntries, repo, drag, Modifier.padding(top = 8.dp, bottom = 8.dp))
        }
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            AppDrawer(
                drawerApps, repo, drag,
                modifier = Modifier.graphicsLayer { alpha = if (drag.active && drag.source == DragSource.Drawer) 0f else 1f },
                onClose = { drawerOpen = false },
                onLongPress = { app ->
                    menu = MenuTarget(app, if (layout.isPlaced(app.key)) MenuPlacement.OnHome else MenuPlacement.NotOnHome, null)
                },
            )
        }
        if (openFolder != null) {
            val entries = openFolder.keys.mapNotNull { byKey[it] }.filter { it.key !in hiddenKeys }
            FolderView(
                name = folderName,
                onNameChange = { folderName = it },
                entries = entries,
                repo = repo,
                onMenu = { app -> menu = MenuTarget(app, MenuPlacement.InFolder, openFolder.id) },
                onClose = { closeFolder() },
            )
        }
        menu?.let { target ->
            val app = target.app
            val pkgUri = Uri.fromParts("package", app.component.packageName, null)
            val shortcuts by produceState(emptyList<ShortcutInfo>(), app.key) { value = repo.shortcuts(app) }
            AppMenu(
                app = app,
                placement = target.placement,
                onToggleHome = {
                    val next = when (target.placement) {
                        MenuPlacement.InFolder -> layout.removeFromFolder(target.folderId.orEmpty(), app.key)
                        MenuPlacement.OnHome -> layout.unplace(app.key)
                        MenuPlacement.NotOnHome -> layout.addApp(app.key)
                        MenuPlacement.Dock -> layout
                    }
                    onSetLayout(next)
                    menu = null
                },
                onInfo = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    menu = null
                },
                onUninstall = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_DELETE, pkgUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    menu = null
                },
                onHide = { onHide(app.key); menu = null },
                shortcuts = shortcuts,
                onShortcut = { repo.startShortcut(it); menu = null },
                onDismiss = { menu = null },
            )
        }
        // «Призрак» перетаскиваемого значка; позиция читается в фазе layout, без перекомпозиции на каждый кадр.
        drag.ghost?.let { ghost ->
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (drag.pointer.x - origin.x - ghostHalfPx).roundToInt(),
                            (drag.pointer.y - origin.y - ghostHalfPx).roundToInt(),
                        )
                    }
                    .size(tileSize)
                    .graphicsLayer { scaleX = 1.15f; scaleY = 1.15f },
            ) { ghost() }
        }
    }
}

@Composable
private fun AppPage(
    items: List<HomeItem>,
    byKey: Map<String, AppEntry>,
    hiddenKeys: Set<String>,
    repo: AppRepository,
    drag: DragController,
    hover: DropTarget?,
    onMenu: (AppEntry) -> Unit,
    onOpenFolder: (String) -> Unit,
    onEmptyLongPress: () -> Unit,
    columns: Int,
    rows: Int,
) {
    Column(Modifier.fillMaxSize()) {
        repeat(rows) { r ->
            Row(Modifier.weight(1f).fillMaxWidth()) {
                repeat(columns) { c ->
                    val item = items.getOrNull(r * columns + c)
                    // Долгое нажатие на пустое место открывает настройки; на занятых ячейках его обрабатывает сам значок.
                    val emptyGesture = if (item == null || item is EmptyItem) {
                        Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { onEmptyLongPress() }) }
                    } else Modifier
                    Box(Modifier.weight(1f).fillMaxHeight().then(emptyGesture), contentAlignment = Alignment.Center) {
                        // key: после перестановки ячейка должна заново сообщить свои координаты.
                        if (item != null) key(item.id) {
                            val insertSide = (hover as? DropTarget.Insert)?.takeIf { it.anchorId == item.id }?.let { if (it.after) 1 else -1 } ?: 0
                            val highlight = (hover as? DropTarget.Merge)?.targetId == item.id
                            when (item) {
                                EmptyItem -> Unit
                                is AppItem -> byKey[item.key]?.let {
                                    AppCell(
                                        it, repo, showLabel = true, onMenu = onMenu, drag = drag,
                                        source = DragSource.Home, boundsKey = "h:${item.id}", insertSide = insertSide, highlight = highlight,
                                    )
                                }
                                is FolderItem -> {
                                    val entries = item.keys.mapNotNull { byKey[it] }.filter { it.key !in hiddenKeys }
                                    FolderCell(item, entries, repo, drag, onOpen = { onOpenFolder(item.id) }, insertSide = insertSide, highlight = highlight)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Dock(apps: List<AppEntry>, repo: AppRepository, drag: DragController, modifier: Modifier = Modifier) {
    StylePanel(
        modifier.fillMaxWidth().onGloballyPositioned { drag.dockPanel = it.boundsInRoot() },
        corner = 32.dp,
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            apps.take(HomeLayout.DOCK_SIZE).forEach { app ->
                key(app.key) {
                    AppCell(app, repo, showLabel = false, drag = drag, source = DragSource.Dock, boundsKey = "d:${app.key}")
                }
            }
        }
    }
}

/** Индикатор страниц: текущая — вытянутая капсула (отличается формой, не только цветом). */
@Composable
private fun PageDots(count: Int, current: Int) {
    if (count <= 1) return
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
        repeat(count) { i ->
            val selected = i == current
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(width = if (selected) 18.dp else 6.dp, height = 6.dp)
                    .background(if (selected) Color.White else Color(0x80FFFFFF), CircleShape),
            )
        }
    }
}
