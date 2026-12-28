package com.ai7en.hom7en.home

import android.app.Application
import android.content.ComponentName
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.ai7en.hom7en.R
import com.ai7en.hom7en.data.AppEntry
import com.ai7en.hom7en.data.AppItem
import com.ai7en.hom7en.data.AppRepository
import com.ai7en.hom7en.data.AppsState
import com.ai7en.hom7en.data.DisplaySettings
import com.ai7en.hom7en.data.FolderItem
import com.ai7en.hom7en.data.HomeLayout
import com.ai7en.hom7en.data.SavedLayout
import com.ai7en.hom7en.ui.theme.Hom7enTheme
import com.ai7en.hom7en.data.HomeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Весь рабочий стол под настоящими касаниями: меню по удержанию, перенос, папка. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w400dp-h800dp-mdpi")
class HomeScreenGestureTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: TestRule = RuleChain.outerRule(object : TestWatcher() {
        override fun starting(description: Description) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        }
    }).around(compose)

    private var saved by mutableStateOf(SavedLayout(HomeLayout(listOf(AppItem("Alpha"), AppItem("Beta")), listOf("Dock"))))

    private fun setUp(names: List<String> = listOf("Alpha", "Beta", "Dock")) {
        val repo = AppRepository(ApplicationProvider.getApplicationContext(), autoLoad = false)
        val apps = names.map {
            AppEntry(key = it, label = it, component = ComponentName("p.$it", "p.$it.Main"), user = Process.myUserHandle())
        }
        repo.replaceStateForTest(AppsState(apps, apps.filter { it.key == "Dock" }))
        compose.setContent {
            Hom7enTheme(HomeStyle.SoftGlass) {
                HomeScreen(
                    repo, saved, DisplaySettings(),
                    onOverlayChange = {}, hiddenKeys = emptySet(),
                    onSetLayout = { saved = SavedLayout(it) }, onHide = {}, onOpenSetup = {},
                )
            }
        }
        compose.waitForIdle()
    }

    private fun center(label: String): Offset =
        compose.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.let { Offset(it.x, it.y - 40f) }

    private fun dragFromTo(from: Offset, to: Offset) {
        compose.onRoot().performTouchInput { down(from) }
        compose.mainClock.advanceTimeBy(1_000)
        repeat(20) { compose.onRoot().performTouchInput { moveBy((to - from) / 20f) } }
        compose.mainClock.advanceTimeBy(100)
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
    }

    private fun items() = saved.layout!!.items.map { it.id }

    @Test fun holdOpensMenu() {
        setUp()
        val at = center("Alpha")
        compose.onRoot().performTouchInput { down(at) }
        compose.mainClock.advanceTimeBy(1_000)
        repeat(10) { i -> compose.onRoot().performTouchInput { moveBy(Offset(if (i % 2 == 0) 3f else -3f, 0f)) } }
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
        compose.onNodeWithText(compose.activity.getString(R.string.menu_info)).assertExists()
    }

    @Test fun dragToEmptyCell() {
        setUp()
        dragFromTo(center("Alpha"), Offset(350f, 400f))
        assertEquals("empty", items().first())
        assertTrue("Alpha" in items())
    }

    @Test fun dragOntoIconMakesFolder() {
        setUp()
        dragFromTo(center("Alpha"), center("Beta"))
        val folder = saved.layout!!.items.filterIsInstance<FolderItem>().single()
        assertEquals(listOf("Beta", "Alpha"), folder.keys)
    }

    @Test fun dragFromDockToHome() {
        setUp()
        val node = compose.onNodeWithText("Dock", useUnmergedTree = true).fetchSemanticsNode()
        dragFromTo(node.parent!!.boundsInRoot.center, Offset(350f, 400f))
        assertTrue("items=${items()} dock=${saved.layout!!.dock}", "Dock" in items())
    }

    /** Как на телефоне сразу после установки: раскладка ещё не сохранена, первая страница забита. */
    @Test fun reorderOnFullDefaultPage() {
        saved = SavedLayout(null)
        val names = (10..34).map { "App$it" }
        setUp(names)
        val target = center("App13")
        dragFromTo(center("App10"), Offset(target.x + 35f, target.y))
        assertEquals(listOf("App11", "App12", "App13", "App10"), items().take(4))
    }

    @Test fun dragFromDrawerToHome() {
        setUp(listOf("Alpha", "Beta", "Gamma", "Dock"))
        compose.onRoot().performTouchInput {
            down(Offset(200f, 600f))
            repeat(10) { moveBy(Offset(0f, -30f)) }
            up()
        }
        compose.waitForIdle()
        dragFromTo(center("Gamma"), Offset(350f, 400f))
        assertTrue("items=${items()}", "Gamma" in items())
    }

    @Test fun secondDragAfterReorderStillWorks() {
        setUp(listOf("Alpha", "Beta", "Gamma", "Dock"))
        saved = SavedLayout(HomeLayout(listOf(AppItem("Alpha"), AppItem("Beta"), AppItem("Gamma")), emptyList()))
        compose.waitForIdle()
        dragFromTo(center("Alpha"), Offset(350f, 400f))
        dragFromTo(center("Gamma"), center("Beta"))
        assertEquals(listOf("Beta", "Gamma"), saved.layout!!.items.filterIsInstance<FolderItem>().single().keys)
    }
}
