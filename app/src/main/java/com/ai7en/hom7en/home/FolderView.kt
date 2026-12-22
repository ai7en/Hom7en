package com.ai7en.hom7en.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai7en.hom7en.data.AppEntry
import com.ai7en.hom7en.data.AppRepository
import com.ai7en.hom7en.ui.components.StylePanel
import com.ai7en.hom7en.ui.theme.LocalSurface

/** Открытая папка: скруглённая панель с названием (редактируется) и приложениями. */
@Composable
internal fun FolderView(
    name: String,
    onNameChange: (String) -> Unit,
    entries: List<AppEntry>,
    repo: AppRepository,
    onMenu: (AppEntry) -> Unit,
    onClose: () -> Unit,
) {
    val t = LocalSurface.current
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(visibleState = visible, enter = scaleIn(initialScale = 0.6f) + fadeIn()) {
            StylePanel(Modifier.padding(24.dp).pointerInput(Unit) { detectTapGestures { } }, corner = 36.dp) {
                Column(
                    Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BasicTextField(
                        value = name,
                        onValueChange = onNameChange,
                        singleLine = true,
                        textStyle = TextStyle(color = t.content, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(t.content),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onClose() }),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    )
                    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                        entries.chunked(FOLDER_COLUMNS).forEach { row ->
                            Row(Modifier.fillMaxWidth()) {
                                row.forEach { app ->
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        AppCell(app, repo, showLabel = true, labelColor = t.content, onLaunched = onClose, onMenu = onMenu)
                                    }
                                }
                                repeat(FOLDER_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
