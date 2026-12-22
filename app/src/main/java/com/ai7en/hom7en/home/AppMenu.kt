package com.ai7en.hom7en.home

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ai7en.hom7en.R
import com.ai7en.hom7en.data.AppEntry
import com.ai7en.hom7en.ui.components.PillButton
import com.ai7en.hom7en.ui.components.StylePanel

/** Контекстное меню приложения по долгому нажатию. Закрывается тапом по фону или кнопкой «Назад». */
@Composable
fun AppMenu(
    app: AppEntry,
    placement: MenuPlacement,
    onToggleHome: () -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
    onHide: () -> Unit,
    shortcuts: List<ShortcutInfo> = emptyList(),
    onShortcut: (ShortcutInfo) -> Unit = {},
    onDismiss: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center,
    ) {
        StylePanel(Modifier.padding(32.dp).pointerInput(Unit) { detectTapGestures { } }) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(app.label, fontWeight = FontWeight.Medium, maxLines = 1)
                shortcuts.forEach { sc ->
                    PillButton(sc.shortLabel.toString(), { onShortcut(sc) }, Modifier.fillMaxWidth())
                }
                when (placement) {
                    MenuPlacement.OnHome -> PillButton(stringResource(R.string.menu_remove_home), onToggleHome, Modifier.fillMaxWidth())
                    MenuPlacement.NotOnHome -> PillButton(stringResource(R.string.menu_add_home), onToggleHome, Modifier.fillMaxWidth())
                    MenuPlacement.InFolder -> PillButton(stringResource(R.string.menu_remove_folder), onToggleHome, Modifier.fillMaxWidth())
                    MenuPlacement.Dock -> Unit
                }
                PillButton(stringResource(R.string.menu_info), onInfo, Modifier.fillMaxWidth())
                PillButton(stringResource(R.string.menu_uninstall), onUninstall, Modifier.fillMaxWidth())
                PillButton(stringResource(R.string.menu_hide), onHide, Modifier.fillMaxWidth())
            }
        }
    }
}

enum class MenuPlacement { OnHome, NotOnHome, Dock, InFolder }
