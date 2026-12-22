package com.ai7en.hom7en.home

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.ai7en.hom7en.data.DragSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.rules.TestWatcher
import org.junit.runner.RunWith
import org.junit.runner.Description
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Жесты значка в той же обёртке, что на рабочем столе: свайп-вверх снаружи, пейджер, ячейки. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CellGestureTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    // Пустая activity регистрируется только в тесте, чтобы не добавлять её в APK.
    @get:Rule
    val rules: TestRule = RuleChain.outerRule(object : TestWatcher() {
        override fun starting(description: Description) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        }
    }).around(compose)

    private val drag = DragController()
    private var clicks = 0
    private val finished = mutableListOf<Pair<Boolean, Offset>>()

    private fun setUp() {
        drag.finish = { _, _, pointer, moved -> finished += moved to pointer }
        compose.setContent {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectVerticalDragGestures { _, _ -> } }) {
                HorizontalPager(rememberPagerState { 2 }, Modifier.fillMaxSize()) { page ->
                    if (page == 0) {
                        Row {
                            listOf("a", "b").forEach { id ->
                                CellFrame(
                                    label = id, showLabel = true, labelColor = Color.White,
                                    onClick = { clicks++ }, onMenu = null, drag = drag, dragId = id,
                                    source = DragSource.Home, boundsKey = "h:$id", insertSide = 0, highlight = false,
                                ) { Box(Modifier.size(60.dp).testTag(id)) }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun icon() = compose.onNodeWithTag("a", useUnmergedTree = true)

    private fun hold() {
        icon().performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_000)
    }

    @Test fun tapClicks() {
        setUp()
        icon().performTouchInput { down(center); up() }
        compose.waitForIdle()
        assertEquals(1, clicks)
        assertTrue(finished.isEmpty())
    }

    @Test fun holdWithShakyFingerIsNotADrag() {
        setUp()
        hold()
        repeat(30) { i -> icon().performTouchInput { moveBy(Offset(if (i % 2 == 0) 3f else -3f, 0f)) } }
        icon().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(listOf(false), finished.map { it.first })
        assertEquals(0, clicks)
    }

    @Test fun holdAndMoveDropsOnNeighbour() {
        setUp()
        hold()
        val from = drag.bounds.getValue("h:a").center
        val to = drag.bounds.getValue("h:b").center
        repeat(10) { icon().performTouchInput { moveBy((to - from) / 10f) } }
        icon().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(listOf(true), finished.map { it.first })
        assertTrue(drag.bounds.getValue("h:b").contains(finished.single().second))
        assertEquals(0, clicks)
    }
}
