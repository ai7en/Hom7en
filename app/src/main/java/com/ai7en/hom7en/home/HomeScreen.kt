package com.ai7en.hom7en.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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

private data class MenuTarget(val app: AppEntry, val fromDock: Boolean)

@Composable
fun HomeScreen(
    repo: AppRepository,
    homeKeys: List<String>?,
    hiddenKeys: Set<String>,
    onSetHomeKeys: (List<String>) -> Unit,
    onHide: (String) -> Unit,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by repo.state.collectAsStateWithLifecycle()
    val apps = remember(state, hiddenKeys) { state.apps.filter { it.key !in hiddenKeys } }
    val dock = remember(state, hiddenKeys) { state.dock.filter { it.key !in hiddenKeys } }
    // На рабочем столе только выбранное: по умолчанию первые приложения по алфавиту, остальные — в панели.
    val homeList = remember(apps, dock, homeKeys) {
        if (homeKeys == null) {
            val docked = dock.map { it.key }.toSet()
            apps.filter { it.key !in docked }.take(COLUMNS * ROWS)
        } else {
            val byKey = apps.associateBy { it.key }
            homeKeys.mapNotNull { byKey[it] }
        }
    }
    val pages = remember(homeList) { homeList.chunked(COLUMNS * ROWS) }
    val pagerState = rememberPagerState { pages.size.coerceAtLeast(1) }
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf<MenuTarget?>(null) }
    val openThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }

    // Порядок важен: обработчик, объявленный позже, срабатывает первым (меню → панель → рабочий стол).
    BackHandler(enabled = drawerOpen) { drawerOpen = false }
    BackHandler(enabled = menu != null) { menu = null }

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
                AppPage(pages.getOrNull(index).orEmpty(), repo) { menu = MenuTarget(it, fromDock = false) }
            }
            PageDots(pages.size.coerceAtLeast(1), pagerState.currentPage)
            Dock(dock, repo, Modifier.padding(top = 8.dp, bottom = 8.dp)) { menu = MenuTarget(it, fromDock = true) }
        }
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            AppDrawer(apps, repo, onClose = { drawerOpen = false }, onLongPress = { menu = MenuTarget(it, fromDock = false) })
        }
        menu?.let { target ->
            val app = target.app
            val onHome = homeList.any { it.key == app.key }
            val placement = when {
                target.fromDock -> MenuPlacement.Dock
                onHome -> MenuPlacement.OnHome
                else -> MenuPlacement.NotOnHome
            }
            val pkgUri = Uri.fromParts("package", app.component.packageName, null)
            AppMenu(
                app = app,
                placement = placement,
                onToggleHome = {
                    val current = homeList.map { it.key }
                    onSetHomeKeys(if (onHome) current - app.key else current + app.key)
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
                onDismiss = { menu = null },
            )
        }
    }
}

@Composable
private fun AppPage(apps: List<AppEntry>, repo: AppRepository, onLongClick: (AppEntry) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        repeat(ROWS) { r ->
            Row(Modifier.weight(1f).fillMaxWidth()) {
                repeat(COLUMNS) { c ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        apps.getOrNull(r * COLUMNS + c)?.let { AppCell(it, repo, showLabel = true, onLongClick = onLongClick) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Dock(apps: List<AppEntry>, repo: AppRepository, modifier: Modifier = Modifier, onLongClick: (AppEntry) -> Unit) {
    StylePanel(modifier.fillMaxWidth(), corner = 32.dp) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            apps.take(COLUMNS).forEach { AppCell(it, repo, showLabel = false, onLongClick = onLongClick) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppCell(
    app: AppEntry,
    repo: AppRepository,
    showLabel: Boolean,
    labelColor: Color = Color.White,
    onLaunched: () -> Unit = {},
    onLongClick: ((AppEntry) -> Unit)? = null,
) {
    Column(
        Modifier
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = stringResource(R.string.menu_info),
                onLongClick = onLongClick?.let { handler -> { handler(app) } },
                onClick = { repo.launch(app); onLaunched() },
            )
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
            Text(
                app.label,
                style = if (labelColor == Color.White) LabelStyle else LabelStyle.copy(color = labelColor, shadow = null),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp).widthIn(max = 72.dp),
            )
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
