package com.ai7en.hom7en.home

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ai7en.hom7en.data.IconSpec

@Immutable
data class IconStyle(val spec: IconSpec, val tile: Boolean, val shape: Shape)

val LocalIconStyle = staticCompositionLocalOf { IconStyle(IconSpec(), true, CircleShape) }

/** Размер плитки значка; зависит от настройки размера и числа колонок. */
val LocalTileSize = compositionLocalOf<Dp> { 60.dp }
