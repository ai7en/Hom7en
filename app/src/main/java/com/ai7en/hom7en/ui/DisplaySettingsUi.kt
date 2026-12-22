package com.ai7en.hom7en.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ai7en.hom7en.R
import com.ai7en.hom7en.data.AppRepository
import com.ai7en.hom7en.data.DisplaySettings
import com.ai7en.hom7en.data.IconMode
import com.ai7en.hom7en.data.IconPackInfo
import com.ai7en.hom7en.data.IconShape
import com.ai7en.hom7en.ui.components.ChoiceChip
import com.ai7en.hom7en.ui.components.PillButton
import com.ai7en.hom7en.ui.components.StylePanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

/** Настройки сетки, значков и размытия. Изменения применяются сразу. */
@Composable
fun DisplaySettingsSection(
    display: DisplaySettings,
    repo: AppRepository,
    onChange: ((DisplaySettings) -> DisplaySettings) -> Unit,
) {
    val packs by produceState(emptyList<IconPackInfo>()) { value = withContext(Dispatchers.Default) { repo.iconPacks() } }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        StylePanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.grid_title), fontWeight = FontWeight.Medium)
                Stepper(stringResource(R.string.grid_columns), display.columns, DisplaySettings.COLUMNS_RANGE) { v -> onChange { it.copy(columns = v) } }
                Stepper(stringResource(R.string.grid_rows), display.rows, DisplaySettings.ROWS_RANGE) { v -> onChange { it.copy(rows = v) } }
            }
        }
        StylePanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.icons_title), fontWeight = FontWeight.Medium)
                Group(
                    stringResource(R.string.shape_title),
                    listOf(
                        Option(stringResource(R.string.shape_circle), display.shape == IconShape.Circle) { onChange { it.copy(shape = IconShape.Circle) } },
                        Option(stringResource(R.string.shape_squircle), display.shape == IconShape.Squircle) { onChange { it.copy(shape = IconShape.Squircle) } },
                        Option(stringResource(R.string.shape_rounded), display.shape == IconShape.Rounded) { onChange { it.copy(shape = IconShape.Rounded) } },
                        Option(stringResource(R.string.shape_drop), display.shape == IconShape.Drop) { onChange { it.copy(shape = IconShape.Drop) } },
                    ),
                )
                Group(
                    stringResource(R.string.size_title),
                    listOf(
                        Option(stringResource(R.string.size_s), display.iconScale == 0.85f) { onChange { it.copy(iconScale = 0.85f) } },
                        Option(stringResource(R.string.size_m), display.iconScale == 1f) { onChange { it.copy(iconScale = 1f) } },
                        Option(stringResource(R.string.size_l), display.iconScale == 1.2f) { onChange { it.copy(iconScale = 1.2f) } },
                    ),
                )
                Group(
                    stringResource(R.string.mode_title),
                    listOf(
                        Option(stringResource(R.string.mode_system), display.mode == IconMode.System) { onChange { it.copy(mode = IconMode.System) } },
                        Option(stringResource(R.string.mode_adaptive), display.mode == IconMode.Adaptive) { onChange { it.copy(mode = IconMode.Adaptive) } },
                    ),
                    hint = stringResource(R.string.mode_hint),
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
}
