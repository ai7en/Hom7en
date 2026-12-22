package com.ai7en.hom7en

import android.animation.ValueAnimator
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.hom7en.data.DisplaySettings
import com.ai7en.hom7en.data.HomeStyle
import com.ai7en.hom7en.data.SettingsRepository
import com.ai7en.hom7en.data.isDefaultHome
import com.ai7en.hom7en.home.HomeScreen
import com.ai7en.hom7en.home.IconStyle
import com.ai7en.hom7en.home.LocalIconStyle
import com.ai7en.hom7en.home.LocalTileSize
import com.ai7en.hom7en.ui.theme.Hom7enTheme
import kotlinx.coroutines.launch

/** Рабочий стол: прозрачное окно, страницы со значками и док. */
class HomeActivity : ComponentActivity() {
    private var blurAnimator: ValueAnimator? = null
    private var blurRadius = 0

    /** Размытие обоев за окном (API 31+): включается, пока открыты панель, папка или меню. Ниже — только затемнение. */
    private fun applyBlur(enabled: Boolean) {
        if (Build.VERSION.SDK_INT < 31) return
        val target = if (enabled && windowManager.isCrossWindowBlurEnabled) (32 * resources.displayMetrics.density).toInt() else 0
        if (target == blurRadius && blurAnimator == null) return
        blurAnimator?.cancel()
        blurAnimator = ValueAnimator.ofInt(blurRadius, target).apply {
            duration = 220
            addUpdateListener {
                blurRadius = it.animatedValue as Int
                window.setBackgroundBlurRadius(blurRadius)
            }
            start()
        }
    }

    override fun onStop() {
        super.onStop()
        blurAnimator?.cancel()
        blurAnimator = null
        blurRadius = 0
        if (Build.VERSION.SDK_INT >= 31) window.setBackgroundBlurRadius(0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = SettingsRepository(applicationContext)
        val apps = (application as Hom7enApp).apps
        setContent {
            val style by settings.style.collectAsStateWithLifecycle(HomeStyle.SoftGlass)
            val saved by settings.layout.collectAsStateWithLifecycle(null)
            val hidden by settings.hiddenKeys.collectAsStateWithLifecycle(emptySet())
            val display by settings.display.collectAsStateWithLifecycle(DisplaySettings())
            val scope = rememberCoroutineScope()
            val screenWidthDp = LocalConfiguration.current.screenWidthDp
            // Плитка не шире ячейки: при пяти колонках и крупных значках она ужимается.
            val tileSize = minOf((60 * display.iconScale).dp, ((screenWidthDp - 24) / display.columns - 12).dp)
            val iconStyle = IconStyle(display.iconSpec, display.tile, display.shape.shape())
            // Пока Hom7en главный, «Назад» ничего не закрывает; в режиме пробы — закрывает как обычное окно.
            BackHandler(enabled = isDefaultHome()) { }
            Hom7enTheme(style) {
                CompositionLocalProvider(LocalIconStyle provides iconStyle, LocalTileSize provides tileSize) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        HomeScreen(
                            apps, saved, display,
                            onOverlayChange = { open -> applyBlur(open && display.blur) },
                            hiddenKeys = hidden,
                            onSetLayout = { layout -> scope.launch { settings.setLayout(layout) } },
                            onHide = { key -> scope.launch { settings.setHiddenKeys(hidden + key) } },
                            onOpenSetup = { startActivity(Intent(this@HomeActivity, SetupActivity::class.java).putExtra(SetupActivity.EXTRA_SETTINGS, true)) },
                        )
                    }
                }
            }
        }
    }
}
