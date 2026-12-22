package com.ai7en.hom7en.ui.components

import android.graphics.Paint
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ai7en.hom7en.data.HomeStyle
import com.ai7en.hom7en.ui.theme.LocalSurface

/**
 * Выпуклая тень «Рельефа»: Paint.setShadowLayer (API 28+), ниже — плоская поверхность.
 * Рисуется до содержимого и не клипуется родителем только при отступе (reliefBleed) вокруг элемента.
 */
fun Modifier.reliefRaised(corner: Dp, light: Int, dark: Int, base: Int, depth: Dp = 6.dp): Modifier = drawBehind {
    val r = corner.toPx()
    val d = depth.toPx()
    drawIntoCanvas { canvas ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = base }
        if (Build.VERSION.SDK_INT >= 28) {
            p.setShadowLayer(d * 1.5f, -d, -d, light)
            canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, p)
            p.setShadowLayer(d * 1.5f, d, d, dark)
        }
        canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, p)
    }
}

/** Панель в текущем стиле: стеклянная или рельефная. Прозрачность применяется только к заливке, не к содержимому. */
@Composable
fun StylePanel(
    modifier: Modifier = Modifier,
    corner: Dp = 28.dp,
    reliefInset: Dp = 8.dp,
    reliefDepth: Dp = 6.dp,
    content: @Composable () -> Unit,
) {
    val t = LocalSurface.current
    val shape = RoundedCornerShape(corner)
    val styled = when (t.style) {
        HomeStyle.Relief ->
            // Внутренний отступ нужен, чтобы тени не обрезались родителем с clip.
            Modifier.padding(reliefInset).reliefRaised(corner, t.shadowLight.toArgb(), t.shadowDark.toArgb(), t.base.toArgb(), reliefDepth)
        else -> Modifier.clip(shape).background(t.fill, shape).border(1.dp, t.stroke, shape)
    }
    Box(modifier.then(styled)) { content() }
}
