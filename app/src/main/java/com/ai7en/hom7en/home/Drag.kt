package com.ai7en.hom7en.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.ai7en.hom7en.data.DragSource
import com.ai7en.hom7en.data.DropTarget
import com.ai7en.hom7en.data.EmptyItem
import com.ai7en.hom7en.data.HomeItem
import com.ai7en.hom7en.data.HomeLayout

/**
 * Состояние перетаскивания. Ячейки не двигаются во время жеста (иначе жест оборвётся),
 * поверх рисуется «призрак», а раскладка меняется один раз — при броске.
 */
@Stable
class DragController {
    var activeId by mutableStateOf<String?>(null)
        private set
    var pointer by mutableStateOf(Offset.Zero)
        private set
    var ghost by mutableStateOf<(@Composable () -> Unit)?>(null)
        private set
    var source = DragSource.Home
        private set

    /** Границы ячеек в координатах корня; обычный словарь, чтобы не вызывать перерисовку при раскладке. */
    val bounds = HashMap<String, Rect>()
    var dockPanel: Rect? = null
    var pagerRect: Rect? = null

    var finish: (id: String, source: DragSource, pointer: Offset, moved: Boolean) -> Unit = { _, _, _, _ -> }

    val active: Boolean get() = activeId != null

    fun start(id: String, source: DragSource, ghost: @Composable () -> Unit, at: Offset) {
        this.source = source
        this.ghost = ghost
        pointer = at
        activeId = id
    }

    fun move(delta: Offset) {
        pointer += delta
    }

    fun end(moved: Boolean) {
        val id = activeId ?: return
        val p = pointer
        val s = source
        cancel()
        finish(id, s, p, moved)
    }

    fun cancel() {
        activeId = null
        ghost = null
    }
}

private const val CORE_FRACTION = 0.25f

/** Что находится под пальцем: слияние в папку, вставка между значками или док. */
internal fun resolveDrop(
    p: Offset,
    drag: DragController,
    draggedId: String,
    draggedIsFolder: Boolean,
    visible: List<HomeItem>,
    page: Int,
    dockCount: Int,
    pageSize: Int,
    columns: Int,
    rows: Int,
): DropTarget? {
    drag.dockPanel?.let { r ->
        if (r.contains(p)) {
            if (draggedIsFolder) return null
            val slot = (((p.x - r.left) / r.width) * HomeLayout.DOCK_SIZE).toInt().coerceIn(0, HomeLayout.DOCK_SIZE - 1)
            return DropTarget.Dock(slot.coerceAtMost(dockCount))
        }
    }
    // Цель — вся клетка сетки, а не только сам значок: бросок в промежуток не должен пропадать.
    val r = drag.pagerRect ?: return null
    if (!r.contains(p)) return null
    val col = (((p.x - r.left) / r.width) * columns).toInt().coerceIn(0, columns - 1)
    val row = (((p.y - r.top) / r.height) * rows).toInt().coerceIn(0, rows - 1)
    val index = page * pageSize + row * columns + col
    val item = visible.getOrNull(index)
    if (item == null || item == EmptyItem) return DropTarget.Slot(index)
    if (item.id == draggedId) return null
    val icon = drag.bounds["h:${item.id}"]
    if (!draggedIsFolder && icon != null) {
        val core = Rect(icon.left + icon.width * CORE_FRACTION, icon.top + icon.height * CORE_FRACTION, icon.right - icon.width * CORE_FRACTION, icon.bottom - icon.height * CORE_FRACTION)
        if (core.contains(p)) return DropTarget.Merge(item.id)
    }
    val cellCenterX = r.left + r.width / columns * (col + 0.5f)
    return DropTarget.Insert(item.id, after = p.x > cellCenterX)
}
