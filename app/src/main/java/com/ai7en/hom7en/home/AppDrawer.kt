package com.ai7en.hom7en.home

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.imePadding
import com.ai7en.hom7en.R
import com.ai7en.hom7en.data.AppEntry
import com.ai7en.hom7en.data.AppRepository
import com.ai7en.hom7en.data.DragSource
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.hom7en.data.HomeStyle
import com.ai7en.hom7en.ui.components.StylePanel
import com.ai7en.hom7en.ui.theme.LocalSurface
import kotlinx.coroutines.launch

private fun normalize(s: String) = s.lowercase().replace('ё', 'е')

private fun letterOf(label: String): Char {
    val c = label.firstOrNull { it.isLetterOrDigit() } ?: return '#'
    return if (c.isDigit()) '#' else c.uppercaseChar()
}

/** Панель приложений: поиск по названию и алфавитная полоса. Блюр за панелью — отдельным шагом. */
@Composable
fun AppDrawer(apps: List<AppEntry>, repo: AppRepository, drag: DragController, onClose: () -> Unit, onLongPress: (AppEntry) -> Unit, modifier: Modifier = Modifier) {
    val closeThresholdPx = with(LocalDensity.current) { 64.dp.toPx() }
    val t = LocalSurface.current
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = normalize(query.trim())
        if (q.isEmpty()) apps else apps.filter { normalize(it.label).contains(q) }
    }
    val frequentKeys by repo.frequent.collectAsStateWithLifecycle()
    val byKey = remember(apps) { apps.associateBy { it.key } }
    val frequentApps = remember(frequentKeys, byKey) { frequentKeys.mapNotNull { byKey[it] } }
    val showFrequent = query.isEmpty() && frequentApps.isNotEmpty()
    val header = if (showFrequent) 1 else 0
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val firstIndex = remember(filtered) {
        val map = LinkedHashMap<Char, Int>()
        filtered.forEachIndexed { i, app -> map.getOrPut(letterOf(app.label)) { i } }
        map
    }
    val surface = if (t.style == HomeStyle.Relief) t.base else Color(0xCC101018)
    val textStyle = TextStyle(color = t.content, fontSize = 16.sp)

    Column(
        modifier
            .fillMaxSize()
            .background(surface, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .imePadding()
            .padding(horizontal = 12.dp),
    ) {
        // Ручка: протянуть вниз — закрыть панель.
        Box(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onVerticalDrag = { _, dy -> total += dy },
                        onDragEnd = { if (total > closeThresholdPx) onClose() },
                    )
                }
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(width = 40.dp, height = 4.dp).background(t.content.copy(alpha = 0.5f), CircleShape))
        }
        StylePanel(Modifier.fillMaxWidth().padding(bottom = 8.dp), corner = 28.dp, reliefInset = 4.dp, reliefDepth = 4.dp) {
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = textStyle,
                cursorBrush = SolidColor(t.content),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    // Enter запускает первый найденный результат.
                    filtered.firstOrNull()?.let { repo.launch(it); onClose() }
                }),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 12.dp),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text(stringResource(R.string.search_apps), style = textStyle.copy(color = t.content.copy(alpha = 0.7f)))
                        inner()
                    }
                },
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(end = if (query.isEmpty()) 36.dp else 0.dp, bottom = 16.dp),
            ) {
                if (showFrequent) {
                    item(key = "frequent", span = { GridItemSpan(maxLineSpan) }, contentType = "frequent") {
                        Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                            Text(
                                stringResource(R.string.frequent_title),
                                color = t.content,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                            )
                            Row(Modifier.fillMaxWidth()) {
                                repeat(4) { i ->
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        frequentApps.getOrNull(i)?.let { app ->
                                            AppCell(app, repo, showLabel = true, labelColor = t.content, onLaunched = onClose, onMenu = onLongPress, drag = drag, source = DragSource.Drawer)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                items(filtered, key = { it.key }, contentType = { "app" }) { app ->
                    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                        AppCell(app, repo, showLabel = true, labelColor = t.content, onLaunched = onClose, onMenu = onLongPress, drag = drag, source = DragSource.Drawer)
                    }
                }
            }
            if (query.isEmpty() && firstIndex.size > 1) {
                AlphabetStrip(
                    letters = firstIndex.keys.toList(),
                    textColor = t.content,
                    onLetter = { ch -> firstIndex[ch]?.let { idx -> scope.launch { gridState.scrollToItem(idx + header) } } },
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }
    }
}

/** Полоса букв: касание или протягивание пальцем прыгает к приложениям на эту букву. Для TalkBack заменяет поиск. */
@Composable
private fun AlphabetStrip(letters: List<Char>, textColor: Color, onLetter: (Char) -> Unit, modifier: Modifier = Modifier) {
    var height by remember { mutableIntStateOf(1) }
    fun pick(y: Float) {
        val i = (y / height * letters.size).toInt().coerceIn(0, letters.size - 1)
        onLetter(letters[i])
    }
    Column(
        modifier
            .width(32.dp)
            .fillMaxHeight()
            .onSizeChanged { height = it.height.coerceAtLeast(1) }
            .pointerInput(letters) { detectTapGestures(onTap = { pick(it.y) }) }
            .pointerInput(letters) {
                detectVerticalDragGestures(
                    onDragStart = { pick(it.y) },
                    onVerticalDrag = { change, _ -> pick(change.position.y) },
                )
            }
            .clearAndSetSemantics { },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        letters.forEach { Text(it.toString(), color = textColor, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
    }
}
