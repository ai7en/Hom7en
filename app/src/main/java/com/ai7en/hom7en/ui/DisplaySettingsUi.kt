package com.ai7en.hom7en.ui

import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai7en.hom7en.R
import com.ai7en.hom7en.data.AppRepository
import com.ai7en.hom7en.data.DisplaySettings
import com.ai7en.hom7en.data.IconMode
import com.ai7en.hom7en.data.IconPackInfo
import com.ai7en.hom7en.data.IconShape
import com.ai7en.hom7en.ui.components.ChoiceChip
import com.ai7en.hom7en.ui.components.PillButton
import com.ai7en.hom7en.ui.components.StylePanel
import com.ai7en.hom7en.ui.theme.LocalSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private class Option(val label: String, val selected: Boolean, val onClick: () -> Unit)

@Composable
private fun Group(title: String, options: List<Option>, hint: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 4.dp))
        options.forEach { ChoiceChip(it.label, it.selected, it.onClick) }
        if (hint != null) Text(hint, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Stepper(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text("$label: $value", fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("−", { if (value > range.first) onChange(value - 1) })
            PillButton("+", { if (value < range.last) onChange(value + 1) })
        }
    }
}

@Composable
fun GridSettings(display: DisplaySettings, onChange: ((DisplaySettings) -> DisplaySettings) -> Unit) {
    StylePanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Stepper(stringResource(R.string.grid_columns), display.columns, DisplaySettings.COLUMNS_RANGE) { v -> onChange { it.copy(columns = v) } }
            Stepper(stringResource(R.string.grid_rows), display.rows, DisplaySettings.ROWS_RANGE) { v -> onChange { it.copy(rows = v) } }
        }
    }
}

@Composable
fun BlurSettings(display: DisplaySettings, onChange: ((DisplaySettings) -> DisplaySettings) -> Unit) {
    StylePanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Group(
                stringResource(R.string.blur_title),
                listOf(
                    Option(stringResource(R.string.on), display.blur) { onChange { it.copy(blur = true) } },
                    Option(stringResource(R.string.off), !display.blur) { onChange { it.copy(blur = false) } },
                ),
                hint = stringResource(R.string.blur_hint),
            )
        }
    }
}

@Composable
fun shapeLabel(shape: IconShape): String = stringResource(
    when (shape) {
        IconShape.Circle -> R.string.shape_circle
        IconShape.Squircle -> R.string.shape_squircle
        IconShape.Rounded -> R.string.shape_rounded
        IconShape.Drop -> R.string.shape_drop
    },
)

/** Форма значка в виде самой формы, нарисованной в текущем стиле; выбранная обведена и подписана жирным. */
@Composable
private fun ShapePicker(current: IconShape, onPick: (IconShape) -> Unit) {
    val t = LocalSurface.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.shape_title), fontWeight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconShape.entries.forEach { shape ->
                val selected = shape == current
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.RadioButton; this.selected = selected }
                        .clickable { onPick(shape) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier.size(64.dp).then(if (selected) Modifier.border(2.dp, t.content, shape.shape()) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        StylePanel(Modifier.size(58.dp), reliefInset = 4.dp, reliefDepth = 4.dp, shape = shape.shape()) {}
                    }
                    Text(
                        shapeLabel(shape),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

/** Ползунок размера: сверху живой предпросмотр плитки выбранной формы в натуральную величину. */
@Composable
private fun SizeSlider(display: DisplaySettings, onChange: ((DisplaySettings) -> DisplaySettings) -> Unit) {
    var value by remember(display.iconScale) { mutableFloatStateOf(display.iconScale) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.size_title), fontWeight = FontWeight.Medium)
            Text("${(value * 100).roundToInt()}%", fontWeight = FontWeight.Medium)
        }
        Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) {
            StylePanel(Modifier.size((60 * value).dp), reliefInset = 4.dp, reliefDepth = 4.dp, shape = display.shape.shape()) {}
        }
        Slider(
            value = value,
            onValueChange = { value = (it * 20).roundToInt() / 20f },
            onValueChangeFinished = { onChange { it.copy(iconScale = value) } },
            valueRange = DisplaySettings.SCALE_MIN..DisplaySettings.SCALE_MAX,
            steps = 11,
        )
    }
}

@Composable
fun IconSettings(display: DisplaySettings, repo: AppRepository, onChange: ((DisplaySettings) -> DisplaySettings) -> Unit) {
    val packs by produceState(emptyList<IconPackInfo>()) { value = withContext(Dispatchers.Default) { repo.iconPacks() } }
    StylePanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            ShapePicker(display.shape) { s -> onChange { it.copy(shape = s) } }
            SizeSlider(display, onChange)
            Group(
                stringResource(R.string.mode_title),
                listOfNotNull(
                    Option(stringResource(R.string.mode_system), display.mode == IconMode.System) { onChange { it.copy(mode = IconMode.System) } },
                    Option(stringResource(R.string.mode_adaptive), display.mode == IconMode.Adaptive) { onChange { it.copy(mode = IconMode.Adaptive) } },
                    if (Build.VERSION.SDK_INT >= 33) Option(stringResource(R.string.mode_themed), display.mode == IconMode.Themed) { onChange { it.copy(mode = IconMode.Themed) } } else null,
                ),
                hint = stringResource(R.string.mode_hint) + if (Build.VERSION.SDK_INT >= 33) " " + stringResource(R.string.mode_themed_hint) else "",
            )
            Group(
                stringResource(R.string.tile_title),
                listOf(
                    Option(stringResource(R.string.tile_on), display.tile) { onChange { it.copy(tile = true) } },
                    Option(stringResource(R.string.tile_off), !display.tile) { onChange { it.copy(tile = false) } },
                ),
            )
            Group(
                stringResource(R.string.pack_title),
                listOf(Option(stringResource(R.string.pack_system), display.pack == null) { onChange { it.copy(pack = null) } }) +
                    packs.map { p -> Option(p.label, display.pack == p.pkg) { onChange { it.copy(pack = p.pkg) } } },
                hint = if (packs.isEmpty()) stringResource(R.string.pack_none_hint) else stringResource(R.string.pack_hint),
            )
        }
    }
}
