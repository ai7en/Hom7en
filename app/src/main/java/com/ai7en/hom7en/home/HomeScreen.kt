package com.ai7en.hom7en.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.hom7en.R
import com.ai7en.hom7en.data.AppEntry
import com.ai7en.hom7en.data.AppRepository
import com.ai7en.hom7en.ui.components.StylePanel

private const val COLUMNS = 4
private const val ROWS = 5

/** Подпись на обоях: белая с тенью, чтобы читалась на любом фоне. */
private val LabelStyle = TextStyle(
    color = Color.White,
    fontSize = 12.sp,
    textAlign = TextAlign.Center,
    shadow = Shadow(Color(0xCC000000), Offset(0f, 2f), 6f),
)

@Composable
fun HomeScreen(repo: AppRepository, homeKeys: List<String>?, onOpenSetup: () -> Unit, modifier: Modifier = Modifier) {
    val state by repo.state.collectAsStateWithLifecycle()
    // На рабочем столе только выбранное: по умолчанию первые приложения по алфавиту, остальные — в панели приложений.
    val pages = remember(state, homeKeys) {
        val docked = state.dock.map { it.key }.toSet()
        val onHome = if (homeKeys == null) {
            state.apps.filter { it.key !in docked }.take(COLUMNS * ROWS)
        } else {
            val byKey = state.apps.associateBy { it.key }
            homeKeys.mapNotNull { byKey[it] }
        }
        onHome.chunked(COLUMNS * ROWS)
    }
    val pagerState = rememberPagerState { pages.size.coerceAtLeast(1) }
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    val openThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }

    Box(
        modifier.fillMaxSize().pointerInput(Unit) {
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            StylePanel(corner = 24.dp, reliefInset = 4.dp, reliefDepth = 4.dp) {
                Box(
                    Modifier.size(48.dp).clickable(role = Role.Button) { drawerOpen = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Menu, contentDescription = stringResource(R.string.all_apps)) }
            }
            StylePanel(corner = 24.dp, reliefInset = 4.dp, reliefDepth = 4.dp) {
                Box(
                    Modifier.size(48.dp).clickable(role = Role.Button, onClick = onOpenSetup),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.open_setup)) }
            }
        }
        HorizontalPager(pagerState, Modifier.weight(1f).fillMaxWidth(), key = { it }) { index ->
            AppPage(pages.getOrNull(index).orEmpty(), repo)
        }
        PageDots(pages.size.coerceAtLeast(1), pagerState.currentPage)
        Dock(state.dock, repo, Modifier.padding(top = 8.dp, bottom = 8.dp))
    }
    AnimatedVisibility(
        visible = drawerOpen,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        AppDrawer(state.apps, repo, onClose = { drawerOpen = false })
    }
    }
}

@Composable
private fun AppPage(apps: List<AppEntry>, repo: AppRepository) {
    Column(Modifier.fillMaxSize()) {
        repeat(ROWS) { r ->
            Row(Modifier.weight(1f).fillMaxWidth()) {
                repeat(COLUMNS) { c ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        apps.getOrNull(r * COLUMNS + c)?.let { AppCell(it, repo, showLabel = true) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Dock(apps: List<AppEntry>, repo: AppRepository, modifier: Modifier = Modifier) {
    StylePanel(modifier.fillMaxWidth(), corner = 32.dp) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            apps.take(COLUMNS).forEach { AppCell(it, repo, showLabel = false) }
        }
    }
}

@Composable
internal fun AppCell(app: AppEntry, repo: AppRepository, showLabel: Boolean, labelColor: Color = Color.White, onLaunched: () -> Unit = {}) {
    Column(
        Modifier
            .clickable(role = Role.Button) { repo.launch(app); onLaunched() }
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val icon by produceState<ImageBitmap?>(null, app.key) { value = repo.icon(app) }
        StylePanel(corner = 30.dp, reliefInset = 4.dp, reliefDepth = 4.dp, modifier = Modifier.size(60.dp)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(40.dp)) }
            }
        }
        if (showLabel) {
            Text(app.label, style = if (labelColor == Color.White) LabelStyle else LabelStyle.copy(color = labelColor, shadow = null), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp).widthIn(max = 72.dp))
        } else {
            // В доке подписи нет, но TalkBack должен её читать.
            Text(app.label, modifier = Modifier.size(0.dp), color = Color.Transparent, fontSize = 1.sp)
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
