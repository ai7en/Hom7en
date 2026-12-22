package com.ai7en.hom7en.data

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

sealed interface HomeItem { val id: String }

@Immutable
data class AppItem(val key: String) : HomeItem {
    override val id: String get() = key
}

@Immutable
data class FolderItem(override val id: String, val name: String, val keys: List<String>) : HomeItem

/** Пустая ячейка: держит место, чтобы значки можно было ставить в любую клетку сетки. */
data object EmptyItem : HomeItem { override val id: String = "empty" }

enum class DragSource { Home, Dock, Drawer }

/** Куда бросили значок: в папку/на значок, между значками или в док. */
sealed interface DropTarget {
    data class Merge(val targetId: String) : DropTarget
    data class Insert(val anchorId: String?, val after: Boolean) : DropTarget
    data class Dock(val index: Int) : DropTarget
    /** Пустая клетка сетки с этим номером (по всем страницам подряд). */
    data class Slot(val index: Int) : DropTarget
}

/**
 * Раскладка рабочего стола: упорядоченный список значков и папок (страницы получаются нарезкой)
 * и список ключей дока. Все операции чистые, без Android-зависимостей, покрыты тестами.
 */
@Immutable
data class HomeLayout(val items: List<HomeItem>, val dock: List<String>) {

    fun isPlaced(key: String): Boolean =
        key in dock || items.any { (it is AppItem && it.key == key) || (it is FolderItem && key in it.keys) }

    private fun insert(rest: List<HomeItem>, item: HomeItem, anchorId: String?, after: Boolean): List<HomeItem>? {
        val index = if (anchorId == null) {
            rest.size
        } else {
            val i = rest.indexOfFirst { it.id == anchorId }
            if (i < 0) return null
            if (after) i + 1 else i
        }
        return rest.toMutableList().also { it.add(index, item) }
    }

    fun moveHome(id: String, anchorId: String?, after: Boolean): HomeLayout {
        if (id == anchorId) return this
        val moving = items.firstOrNull { it.id == id } ?: return this
        val rest = items.filter { it.id != id }
        return insert(rest, moving, anchorId, after)?.let { copy(items = it) } ?: this
    }

    fun dockToHome(key: String, anchorId: String?, after: Boolean): HomeLayout {
        if (key !in dock) return this
        val rest = items.filter { it.id != key }
        val inserted = insert(rest, AppItem(key), anchorId, after) ?: return this
        return copy(items = inserted, dock = dock - key)
    }

    private fun trimmed(list: List<HomeItem>) = list.dropLastWhile { it is EmptyItem }

    /** Переставить значок или папку в пустую клетку; прежнее место остаётся пустым, остальные не сдвигаются. */
    fun moveToSlot(id: String, slot: Int): HomeLayout {
        val o = items.indexOfFirst { it.id == id }
        if (o < 0 || slot < 0) return this
        val list = items.toMutableList()
        val moving = list[o]
        list[o] = EmptyItem
        while (list.size <= slot) list.add(EmptyItem)
        if (list[slot] !is EmptyItem) return this
        list[slot] = moving
        return copy(items = trimmed(list))
    }

    fun dockToSlot(key: String, slot: Int): HomeLayout {
        if (key !in dock || slot < 0) return this
        val list = items.filter { it.id != key }.toMutableList()
        while (list.size <= slot) list.add(EmptyItem)
        if (list[slot] !is EmptyItem) return this
        list[slot] = AppItem(key)
        return copy(items = trimmed(list), dock = dock - key)
    }

    /** Бросить значок на значок или папку: создаётся папка либо значок добавляется в существующую. */
    fun merge(draggedKey: String, targetId: String, folderId: String, name: String): HomeLayout {
        if (draggedKey == targetId) return this
        if (items.any { it is FolderItem && it.id == draggedKey }) return this
        val target = items.firstOrNull { it.id == targetId } ?: return this
        val merged: HomeItem = when (target) {
            EmptyItem -> return this
            is AppItem -> FolderItem(folderId, name, listOf(target.key, draggedKey))
            is FolderItem -> target.copy(keys = (target.keys + draggedKey).distinct())
        }
        val base = items.filter { it.id != draggedKey }
        return copy(items = base.map { if (it.id == targetId) merged else it })
    }

    /** Null — в доке нет места или значка нет на рабочем столе. */
    fun homeToDock(key: String, index: Int): HomeLayout? {
        if (items.none { it is AppItem && it.key == key }) return null
        if (key !in dock && dock.size >= DOCK_SIZE) return null
        val newDock = (dock - key).toMutableList()
        newDock.add(index.coerceIn(0, newDock.size), key)
        return copy(items = items.filter { it.id != key }, dock = newDock)
    }

    fun reorderDock(key: String, index: Int): HomeLayout? {
        if (key !in dock) return null
        val newDock = (dock - key).toMutableList()
        newDock.add(index.coerceIn(0, newDock.size), key)
        return copy(dock = newDock)
    }

    fun removeFromFolder(folderId: String, key: String): HomeLayout {
        val i = items.indexOfFirst { it.id == folderId }
        val folder = items.getOrNull(i) as? FolderItem ?: return this
        if (key !in folder.keys) return this
        val left = folder.keys - key
        val out = items.toMutableList()
        when {
            left.isEmpty() -> out[i] = AppItem(key)
            left.size == 1 -> { out[i] = AppItem(left[0]); out.add(i + 1, AppItem(key)) }
            else -> { out[i] = folder.copy(keys = left); out.add(i + 1, AppItem(key)) }
        }
        return copy(items = out)
    }

    fun renameFolder(folderId: String, name: String): HomeLayout =
        copy(items = items.map { if (it is FolderItem && it.id == folderId) it.copy(name = name) else it })

    fun addApp(key: String): HomeLayout = if (isPlaced(key)) this else copy(items = items + AppItem(key))

    /** Убрать приложение отовсюду: с рабочего стола, из папок и из дока. */
    fun unplace(key: String): HomeLayout {
        val out = ArrayList<HomeItem>()
        for (item in items) {
            when {
                item is AppItem && item.key == key -> Unit
                item is FolderItem && key in item.keys -> {
                    val left = item.keys - key
                    when {
                        left.isEmpty() -> Unit
                        left.size == 1 -> out.add(AppItem(left[0]))
                        else -> out.add(item.copy(keys = left))
                    }
                }
                else -> out.add(item)
            }
        }
        return copy(items = out, dock = dock - key)
    }

    /** Результат броска или null, если бросок недопустим (например, док полон). */
    fun applyDrop(id: String, fromDock: Boolean, target: DropTarget, newFolderId: String, folderName: String): HomeLayout? =
        when (target) {
            is DropTarget.Merge -> {
                if (id == target.targetId) null
                else (if (fromDock) dockToHome(id, target.targetId, false) else this).merge(id, target.targetId, newFolderId, folderName)
            }
            is DropTarget.Insert ->
                if (fromDock) dockToHome(id, target.anchorId, target.after) else moveHome(id, target.anchorId, target.after)
            is DropTarget.Slot ->
                if (fromDock) dockToSlot(id, target.index) else moveToSlot(id, target.index)
            is DropTarget.Dock ->
                if (fromDock) reorderDock(id, target.index) else homeToDock(id, target.index)
        }

    /** Бросок значка из панели приложений: значок снимается с прежнего места и ставится в цель. */
    fun placeFromDrawer(key: String, target: DropTarget, newFolderId: String, folderName: String): HomeLayout? =
        unplace(key).addApp(key).applyDrop(key, false, target, newFolderId, folderName)

    fun toJson(): String {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                when (item) {
                    is AppItem -> JSONObject().put("t", "a").put("k", item.key)
                    EmptyItem -> JSONObject().put("t", "e")
                    is FolderItem -> JSONObject().put("t", "f").put("id", item.id).put("n", item.name).put("k", JSONArray(item.keys))
                },
            )
        }
        return JSONObject().put("v", 1).put("items", arr).put("dock", JSONArray(dock)).toString()
    }

    companion object {
        const val DOCK_SIZE = 4

        fun fromJson(json: String): HomeLayout? = runCatching {
            val root = JSONObject(json)
            val arr = root.getJSONArray("items")
            val items = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                if (o.getString("t") == "e") {
                    EmptyItem
                } else if (o.getString("t") == "f") {
                    val ks = o.getJSONArray("k")
                    FolderItem(o.getString("id"), o.getString("n"), (0 until ks.length()).map { ks.getString(it) })
                } else {
                    AppItem(o.getString("k"))
                }
            }
            val d = root.getJSONArray("dock")
            HomeLayout(items, (0 until d.length()).map { d.getString(it) })
        }.getOrNull()
    }
}
