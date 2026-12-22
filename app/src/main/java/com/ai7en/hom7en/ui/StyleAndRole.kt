package com.ai7en.hom7en.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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

@Composable
fun StylePicker(current: HomeStyle, onPick: (HomeStyle) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.style_title), fontWeight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(stringResource(R.string.style_soft_glass), current == HomeStyle.SoftGlass, { onPick(HomeStyle.SoftGlass) })
            ChoiceChip(stringResource(R.string.style_relief), current == HomeStyle.Relief, { onPick(HomeStyle.Relief) })
            ChoiceChip(stringResource(R.string.style_liquid_glass), current == HomeStyle.LiquidGlass, { onPick(HomeStyle.LiquidGlass) })
        }
    }
}

@Composable
fun RoleCard(held: Boolean, onMakeDefault: () -> Unit, onRestore: () -> Unit, modifier: Modifier = Modifier) {
    StylePanel(modifier) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.role_title), fontWeight = FontWeight.Medium)
            Text(stringResource(if (held) R.string.role_held else R.string.role_not_held))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!held) PillButton(stringResource(R.string.role_make_default), onMakeDefault)
                PillButton(stringResource(R.string.role_restore), onRestore)
            }
            Text(stringResource(R.string.role_restore_hint))
        }
    }
}
