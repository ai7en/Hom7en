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
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ai7en.hom7en.data.HomeStyle
import com.ai7en.hom7en.ui.theme.LocalSurface

/** Контур любой формы в виде Path (для теней и масок). */
internal fun Outline.toPath(): Path = Path().also { p ->
    when (this) {
        is Outline.Rectangle -> p.addRect(rect)
        is Outline.Rounded -> p.addRoundRect(roundRect)
        is Outline.Generic -> p.addPath(path)
    }
}

/**
 * Выпуклая тень «Рельефа»: Paint.setShadowLayer (API 28+), ниже — плоская поверхность.
 * Родитель с clip режет тени: оставляйте вокруг элемента отступ (reliefInset).
 */
fun Modifier.reliefRaised(shape: Shape, light: Int, dark: Int, base: Int, depth: Dp = 6.dp): Modifier = drawBehind {
    val path = shape.createOutline(size, layoutDirection, this).toPath().asAndroidPath()
    val d = depth.toPx()
    drawIntoCanvas { canvas ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = base }
        if (Build.VERSION.SDK_INT >= 28) {
            p.setShadowLayer(d * 1.5f, -d, -d, light)
            canvas.nativeCanvas.drawPath(path, p)
            p.setShadowLayer(d * 1.5f, d, d, dark)
        }
        canvas.nativeCanvas.drawPath(path, p)
    }
}

/** Панель в текущем стиле: стеклянная или рельефная. Прозрачность применяется только к заливке, не к содержимому. */
@Composable
fun StylePanel(
    modifier: Modifier = Modifier,
    corner: Dp = 28.dp,
    reliefInset: Dp = 8.dp,
    reliefDepth: Dp = 6.dp,
    shape: Shape = RoundedCornerShape(corner),
    content: @Composable () -> Unit,
) {
    val t = LocalSurface.current
    val styled = when (t.style) {
        HomeStyle.Relief ->
            // Внутренний отступ нужен, чтобы тени не обрезались родителем с clip.
            Modifier.padding(reliefInset).reliefRaised(shape, t.shadowLight.toArgb(), t.shadowDark.toArgb(), t.base.toArgb(), reliefDepth)
        else -> Modifier.clip(shape).background(t.fill, shape).border(1.dp, t.stroke, shape)
    }
    Box(modifier.then(styled)) { content() }
}
