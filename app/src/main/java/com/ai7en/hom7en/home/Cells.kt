package com.ai7en.hom7en.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai7en.hom7en.R
import com.ai7en.hom7en.data.AppEntry
import com.ai7en.hom7en.data.AppRepository
import com.ai7en.hom7en.data.DragSource
import com.ai7en.hom7en.data.FolderItem
import com.ai7en.hom7en.data.HomeStyle
import com.ai7en.hom7en.data.IconKind
import com.ai7en.hom7en.data.RenderedIcon
import com.ai7en.hom7en.ui.theme.LocalSurface
import com.ai7en.hom7en.ui.components.StylePanel

/** Подпись на обоях: белая с тенью, чтобы читалась на любом фоне. */
private val LabelStyle = TextStyle(
    color = Color.White,
    fontSize = 12.sp,
    textAlign = TextAlign.Center,
    shadow = Shadow(Color(0xCC000000), Offset(0f, 2f), 6f),
)

private class RectHolder { var rect: Rect = Rect.Zero }

/**
 * Общая ячейка: тап — действие, долгое нажатие + движение — перетаскивание, долгое нажатие без движения — меню.
 * Если drag == null (панель, папка), долгое нажатие сразу открывает меню.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CellFrame(
    label: String,
    showLabel: Boolean,
    labelColor: Color,
    onClick: () -> Unit,
    onMenu: (() -> Unit)?,
    drag: DragController?,
    dragId: String?,
    source: DragSource,
    boundsKey: String?,
    insertSide: Int,
    highlight: Boolean,
    tile: @Composable () -> Unit,
) {
    val slop = LocalViewConfiguration.current.touchSlop
    val haptic = LocalHapticFeedback.current
    val holder = remember { RectHolder() }
    val currentTile by rememberUpdatedState(tile)
    val menuLabel = stringResource(R.string.menu_info)

    if (drag != null && boundsKey != null) {
        DisposableEffect(boundsKey) { onDispose { drag.bounds.remove(boundsKey) } }
    }

    val gesture = if (drag != null && dragId != null) {
        Modifier
            .pointerInput(dragId, drag) {
                // Смещение от точки нажатия, а не длина пути: дрожание пальца не должно считаться перетаскиванием.
                var total = Offset.Zero
                var moved = false
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        total = Offset.Zero
                        moved = false
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        drag.start(dragId, source, { currentTile() }, holder.rect.topLeft + offset)
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        total += amount
                        if (total.getDistance() > slop * 2) moved = true
                        drag.move(amount)
                    },
                    onDragEnd = { drag.end(moved) },
                    onDragCancel = { drag.cancel() },
                )
            }
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier.combinedClickable(role = Role.Button, onLongClickLabel = menuLabel, onLongClick = onMenu, onClick = onClick)
    }

    Box(
        Modifier
            .onGloballyPositioned { c ->
                val r = c.boundsInRoot()
                holder.rect = r
                if (drag != null && boundsKey != null) drag.bounds[boundsKey] = r
            }
            .graphicsLayer {
                val s = if (highlight) 1.1f else 1f
                scaleX = s
                scaleY = s
                alpha = if (dragId != null && drag?.activeId == dragId) 0.35f else 1f
            }
            .then(gesture)
            .semantics {
                if (onMenu != null) customActions = listOf(CustomAccessibilityAction(menuLabel) { onMenu(); true })
            }
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            tile()
            if (showLabel) {
                Text(
                    label,
                    style = if (labelColor == Color.White) LabelStyle else LabelStyle.copy(color = labelColor, shadow = null),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp).widthIn(max = 72.dp),
                )
            } else {
                // В доке подписи нет, но TalkBack должен её читать.
                Text(label, modifier = Modifier.size(0.dp), color = Color.Transparent, fontSize = 1.sp)
            }
        }
        if (insertSide != 0) {
            Box(
                Modifier
                    .align(if (insertSide < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .size(width = 3.dp, height = 56.dp)
                    .background(Color.White, CircleShape),
            )
        }
    }
}

@Composable
internal fun AppTile(app: AppEntry, repo: AppRepository) {
    val style = LocalIconStyle.current
    val tileSize = LocalTileSize.current
    val relief = LocalSurface.current.style == HomeStyle.Relief
    val inset = if (style.tile && relief) 4.dp else 0.dp
    val icon by produceState<RenderedIcon?>(null, app.key, style.spec) { value = repo.icon(app, style.spec) }
    Box(Modifier.size(tileSize), contentAlignment = Alignment.Center) {
        val r = icon
        if (r == null) {
            if (style.tile) StylePanel(Modifier.fillMaxSize(), reliefInset = 4.dp, reliefDepth = 4.dp, shape = style.shape) {}
        } else when (r.kind) {
            IconKind.Pack -> Image(r.bitmap, contentDescription = null, modifier = Modifier.fillMaxSize())
            IconKind.Masked -> {
                if (style.tile) StylePanel(Modifier.fillMaxSize(), reliefInset = 4.dp, reliefDepth = 4.dp, shape = style.shape) {}
                Image(r.bitmap, contentDescription = null, modifier = Modifier.fillMaxSize().padding(inset))
            }
            IconKind.Glyph -> {
                if (style.tile) StylePanel(Modifier.fillMaxSize(), reliefInset = 4.dp, reliefDepth = 4.dp, shape = style.shape) {}
                Image(r.bitmap, contentDescription = null, modifier = Modifier.size(tileSize * (if (style.tile) 0.66f else 0.85f)))
            }
        }
    }
}

/** Плитка папки: до четырёх мини-значков 2×2. Подложка есть всегда, форма — как у значков. */
@Composable
internal fun FolderTile(entries: List<AppEntry>, repo: AppRepository) {
    val style = LocalIconStyle.current
    val tileSize = LocalTileSize.current
    StylePanel(Modifier.size(tileSize), reliefInset = 4.dp, reliefDepth = 4.dp, shape = style.shape) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column {
                entries.take(4).chunked(2).forEach { row ->
                    Row { row.forEach { MiniIcon(it, repo, tileSize / 3) } }
                }
            }
        }
    }
}

@Composable
private fun MiniIcon(app: AppEntry, repo: AppRepository, size: androidx.compose.ui.unit.Dp) {
    val spec = LocalIconStyle.current.spec
    val icon by produceState<RenderedIcon?>(null, app.key, spec) { value = repo.icon(app, spec) }
    Box(Modifier.size(size).padding(1.dp)) {
        icon?.let { Image(it.bitmap, contentDescription = null, modifier = Modifier.fillMaxSize()) }
    }
}

@Composable
internal fun AppCell(
    app: AppEntry,
    repo: AppRepository,
    showLabel: Boolean,
    labelColor: Color = Color.White,
    onLaunched: () -> Unit = {},
    onMenu: ((AppEntry) -> Unit)? = null,
    drag: DragController? = null,
    source: DragSource = DragSource.Home,
    boundsKey: String? = null,
    insertSide: Int = 0,
    highlight: Boolean = false,
) {
    CellFrame(
        label = app.label,
        showLabel = showLabel,
        labelColor = labelColor,
        onClick = { repo.launch(app); onLaunched() },
        onMenu = onMenu?.let { handler -> { handler(app) } },
        drag = drag,
        dragId = app.key,
        source = source,
        boundsKey = boundsKey,
        insertSide = insertSide,
        highlight = highlight,
    ) { AppTile(app, repo) }
}

@Composable
internal fun FolderCell(
    folder: FolderItem,
    entries: List<AppEntry>,
    repo: AppRepository,
    drag: DragController,
    onOpen: () -> Unit,
    insertSide: Int,
    highlight: Boolean,
) {
    CellFrame(
        label = folder.name,
        showLabel = true,
        labelColor = Color.White,
        onClick = onOpen,
        onMenu = null,
        drag = drag,
        dragId = folder.id,
        source = DragSource.Home,
        boundsKey = "h:${folder.id}",
        insertSide = insertSide,
        highlight = highlight,
    ) { FolderTile(entries, repo) }
}
