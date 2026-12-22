package com.ai7en.hom7en.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ai7en.hom7en.R
import com.ai7en.hom7en.data.HomeStyle
import com.ai7en.hom7en.ui.components.ChoiceChip
import com.ai7en.hom7en.ui.components.PillButton
import com.ai7en.hom7en.ui.components.StylePanel

/** Варианты стоят друг под другом: длинные названия не переносятся по буквам. */
@Composable
fun StylePicker(current: HomeStyle, onPick: (HomeStyle) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.style_title), fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 4.dp))
        ChoiceChip(stringResource(R.string.style_soft_glass), current == HomeStyle.SoftGlass, { onPick(HomeStyle.SoftGlass) })
        ChoiceChip(stringResource(R.string.style_relief), current == HomeStyle.Relief, { onPick(HomeStyle.Relief) })
        ChoiceChip(stringResource(R.string.style_liquid_glass), current == HomeStyle.LiquidGlass, { onPick(HomeStyle.LiquidGlass) })
    }
}

/**
 * Карточка роли. Сначала можно попробовать рабочий стол без назначения; «Не сейчас» убирает предложение.
 * Кнопки во всю ширину и друг под другом: текст не сжимается.
 */
@Composable
fun RoleCard(
    held: Boolean,
    skipped: Boolean,
    onTry: () -> Unit,
    onMakeDefault: () -> Unit,
    onRestore: () -> Unit,
    onSkip: () -> Unit,
    onUnskip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (skipped && !held) {
        PillButton(stringResource(R.string.role_show_again), onUnskip, modifier.fillMaxWidth())
        return
    }
    StylePanel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.role_title), fontWeight = FontWeight.Medium)
            Text(stringResource(if (held) R.string.role_held else R.string.role_not_held))
            if (!held) {
                PillButton(stringResource(R.string.role_try), onTry, Modifier.fillMaxWidth())
                PillButton(stringResource(R.string.role_make_default), onMakeDefault, Modifier.fillMaxWidth())
                PillButton(stringResource(R.string.role_skip), onSkip, Modifier.fillMaxWidth())
            } else {
                PillButton(stringResource(R.string.role_restore), onRestore, Modifier.fillMaxWidth())
                Text(stringResource(R.string.role_restore_hint))
            }
        }
    }
}
