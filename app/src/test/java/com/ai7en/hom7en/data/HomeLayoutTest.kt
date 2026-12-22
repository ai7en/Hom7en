package com.ai7en.hom7en.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {
    private fun layout(vararg keys: String, dock: List<String> = emptyList()) =
        HomeLayout(keys.map { AppItem(it) }, dock)

    private fun ids(l: HomeLayout) = l.items.map { it.id }

    @Test fun moveBeforeAndAfter() {
        val l = layout("a", "b", "c")
        assertEquals(listOf("c", "a", "b"), ids(l.moveHome("c", "a", false)))
        assertEquals(listOf("b", "a", "c"), ids(l.moveHome("a", "b", true)))
        assertEquals(listOf("b", "c", "a"), ids(l.moveHome("a", null, false)))
        assertEquals(ids(l), ids(l.moveHome("a", "a", false)))
    }

    @Test fun mergeCreatesFolder() {
        val l = layout("a", "b", "c").merge("c", "a", "f1", "Папка")
        assertEquals(2, l.items.size)
        val folder = l.items[0] as FolderItem
        assertEquals(listOf("a", "c"), folder.keys)
        assertEquals("b", l.items[1].id)
    }

    @Test fun mergeIntoExistingFolder() {
        val l = layout("a", "b", "c").merge("b", "a", "f1", "Папка").merge("c", "f1", "f2", "Папка")
        assertEquals(1, l.items.size)
        assertEquals(listOf("a", "b", "c"), (l.items[0] as FolderItem).keys)
    }

    @Test fun folderCannotBeMergedIntoApp() {
        val l = layout("a", "b").merge("b", "a", "f1", "Папка")
        assertEquals(l, l.merge("f1", "a", "f2", "Папка"))
    }

    @Test fun dockHasLimit() {
        var l = layout("a", "b", "c", "d", "e", "f")
        listOf("a", "b", "c", "d").forEach { l = l.homeToDock(it, 99)!! }
        assertEquals(listOf("a", "b", "c", "d"), l.dock)
        assertNull(l.homeToDock("e", 0))
        assertEquals(listOf("e", "f"), ids(l))
    }

    @Test fun dockReorderAndBackToHome() {
        var l = layout("x", dock = listOf("a", "b", "c"))
        l = l.reorderDock("c", 0)!!
        assertEquals(listOf("c", "a", "b"), l.dock)
        l = l.dockToHome("a", "x", false)
        assertEquals(listOf("a", "x"), ids(l))
        assertEquals(listOf("c", "b"), l.dock)
    }

    @Test fun removeFromFolderDissolvesWhenOneLeft() {
        val l = layout("a", "b").merge("b", "a", "f1", "Папка").removeFromFolder("f1", "b")
        assertEquals(listOf("a", "b"), ids(l))
        assertTrue(l.items.all { it is AppItem })
    }

    @Test fun unplaceRemovesEverywhere() {
        val l = layout("a", "b", "c", dock = listOf("d")).merge("b", "a", "f1", "Папка").unplace("a").unplace("d")
        assertEquals(listOf("b", "c"), ids(l))
        assertTrue(l.dock.isEmpty())
    }

    @Test fun applyDropFromDockMerge() {
        val l = layout("a", dock = listOf("d")).applyDrop("d", true, DropTarget.Merge("a"), "f1", "Папка")!!
        assertEquals(listOf("a", "d"), (l.items.single() as FolderItem).keys)
        assertTrue(l.dock.isEmpty())
    }

    @Test fun placeFromDrawerInsertsAndMerges() {
        val l = layout("a", "b")
        assertEquals(listOf("a", "c", "b"), ids(l.placeFromDrawer("c", DropTarget.Insert("b", false), "f", "F")!!))
        val m = l.placeFromDrawer("c", DropTarget.Merge("a"), "f", "F")!!
        assertEquals(listOf("a", "c"), (m.items[0] as FolderItem).keys)
        val moved = layout("a", "b", dock = listOf("c")).placeFromDrawer("c", DropTarget.Insert("a", false), "f", "F")!!
        assertEquals(listOf("c", "a", "b"), ids(moved))
        assertTrue(moved.dock.isEmpty())
    }

    @Test fun moveToSlotKeepsOthersInPlace() {
        val l = layout("a", "b", "c").moveToSlot("a", 5)
        assertEquals(listOf("empty", "b", "c", "empty", "empty", "a"), ids(l))
        val back = l.moveToSlot("a", 0)
        assertEquals(listOf("a", "b", "c"), ids(back))
        assertEquals(ids(l), ids(l.moveToSlot("a", 1)))
        assertEquals(l, HomeLayout.fromJson(l.toJson()))
    }

    @Test fun jsonRoundTrip() {
        val l = layout("a", "b", "c", dock = listOf("d", "e")).merge("c", "a", "f1", "Мои игры")
        val back = HomeLayout.fromJson(l.toJson())
        assertNotNull(back)
        assertEquals(l, back)
        assertNull(HomeLayout.fromJson("не json"))
    }
}
