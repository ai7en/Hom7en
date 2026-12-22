package com.ai7en.hom7en.data

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape

/** Форма значка. Только скруглённые формы: у «капли» один угол меньше остальных, но не острый. */
enum class IconShape {
    Circle, Squircle, Rounded, Drop;

    fun shape(): Shape = when (this) {
        Circle -> CircleShape
        Squircle -> RoundedCornerShape(percent = 34)
        Rounded -> RoundedCornerShape(percent = 22)
        Drop -> RoundedCornerShape(topStartPercent = 50, topEndPercent = 14, bottomEndPercent = 50, bottomStartPercent = 50)
    }
}

/** Как рисуется значок: как отдала система, перекроен под форму (адаптивный) или одноцветный (тематический, Android 13+). */
enum class IconMode { System, Adaptive, Themed }

/** То, от чего зависит картинка значка; входит в ключ кэша. */
@Immutable
data class IconSpec(
    val mode: IconMode = IconMode.System,
    val shape: IconShape = IconShape.Circle,
    val pack: String? = null,
    val scale: Float = 1f,
)

@Immutable
data class DisplaySettings(
    val columns: Int = 4,
    val rows: Int = 5,
    val iconScale: Float = 1f,
    val shape: IconShape = IconShape.Circle,
    val mode: IconMode = IconMode.System,
    val tile: Boolean = true,
    val pack: String? = null,
    val blur: Boolean = true,
) {
    val iconSpec: IconSpec get() = IconSpec(mode, shape, pack, iconScale)

    companion object {
        val COLUMNS_RANGE = 3..5
        val ROWS_RANGE = 4..7
        const val SCALE_MIN = 0.7f
        const val SCALE_MAX = 1.3f
    }
}
