package com.ai7en.hom7en

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.hom7en.data.HomeStyle
import com.ai7en.hom7en.data.SettingsRepository
import com.ai7en.hom7en.data.isDefaultHome
import com.ai7en.hom7en.home.HomeScreen
import com.ai7en.hom7en.ui.theme.Hom7enTheme

/** Рабочий стол: прозрачное окно, страницы со значками и док. */
class HomeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = SettingsRepository(applicationContext)
        val apps = (application as Hom7enApp).apps
        setContent {
            val style by settings.style.collectAsStateWithLifecycle(HomeStyle.SoftGlass)
            val homeKeys by settings.homeKeys.collectAsStateWithLifecycle(null)
            val hidden by settings.hiddenKeys.collectAsStateWithLifecycle(emptySet())
            val scope = rememberCoroutineScope()
            // Пока Hom7en главный, «Назад» ничего не закрывает; в режиме пробы — закрывает как обычное окно.
            BackHandler(enabled = isDefaultHome()) { }
            Hom7enTheme(style) {
                Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                    HomeScreen(
                        apps, homeKeys, hidden,
                        onSetHomeKeys = { keys -> scope.launch { settings.setHomeKeys(keys) } },
                        onHide = { key -> scope.launch { settings.setHiddenKeys(hidden + key) } },
                        onOpenSetup = { startActivity(Intent(this@HomeActivity, SetupActivity::class.java)) },
                    )
                }
            }
        }
    }
}
