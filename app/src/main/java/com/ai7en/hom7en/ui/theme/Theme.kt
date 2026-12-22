package com.ai7en.hom7en.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ai7en.hom7en.data.HomeStyle

/** Токены поверхностей для трёх стилей. Только скругления, острых углов нет. */
@Immutable
data class SurfaceTokens(
    val style: HomeStyle,
    val fill: Color,
    val stroke: Color,
    val content: Color,
    val shadowLight: Color,
    val shadowDark: Color,
    val base: Color,
)

private fun tokens(style: HomeStyle, dark: Boolean): SurfaceTokens = when (style) {
    HomeStyle.SoftGlass -> SurfaceTokens(
        style, Color(0x2EFFFFFF), Color(0x66FFFFFF), Color.White,
        Color.Transparent, Color.Transparent, Color.Transparent,
    )
    HomeStyle.LiquidGlass -> SurfaceTokens(
        style, Color(0x1AFFFFFF), Color(0xCCFFFFFF), Color.White,
        Color.Transparent, Color.Transparent, Color.Transparent,
    )
    HomeStyle.Relief -> {
        val bg = if (dark) Color(0xFF23262C) else Color(0xFFE9EAEE)
        SurfaceTokens(
            style, bg, Color.Transparent,
            if (dark) Color(0xFFE6E8EE) else Color(0xFF1B1B1F),
            if (dark) Color(0xFF30343C) else Color.White,
            if (dark) Color(0xFF16181C) else Color(0xFFC3C6D0),
            bg,
        )
    }
}

val LocalSurface = staticCompositionLocalOf { tokens(HomeStyle.SoftGlass, true) }

private val Hom7enShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun Hom7enTheme(style: HomeStyle, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val t = tokens(style, dark)
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    CompositionLocalProvider(LocalSurface provides t) {
        MaterialTheme(colorScheme = scheme, shapes = Hom7enShapes) {
            CompositionLocalProvider(LocalContentColor provides t.content, content = content)
        }
    }
}
