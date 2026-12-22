package com.ai7en.hom7en.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import com.ai7en.hom7en.ui.theme.LocalSurface

/** Кнопка-капсула, тап не меньше 48dp. */
@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    StylePanel(modifier = modifier, corner = 24.dp) {
        Box(
            Modifier
                .heightIn(min = 48.dp)
                .widthIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text(text, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center) }
    }
}

/** Вариант выбора. «Выбрано» — жирный шрифт и контур, не только цвет. */
@Composable
fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = LocalSurface.current
    val outline = if (selected) Modifier.border(2.dp, t.content, RoundedCornerShape(24.dp)) else Modifier
    StylePanel(modifier = modifier, corner = 24.dp) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .then(outline)
                .semantics { role = Role.RadioButton; this.selected = selected }
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text(text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center) }
    }
}
