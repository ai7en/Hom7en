package com.ai7en.hom7en

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.hom7en.data.HomeStyle
import com.ai7en.hom7en.data.SettingsRepository
import com.ai7en.hom7en.data.isDefaultHome
import com.ai7en.hom7en.ui.components.PillButton
import com.ai7en.hom7en.ui.components.StylePanel
import com.ai7en.hom7en.ui.theme.Hom7enTheme

/** Шаг 1: пустой рабочий стол с прозрачным окном; сетка, док и панель приложений — следующими шагами. */
class HomeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = SettingsRepository(applicationContext)
        setContent {
            val style by repo.style.collectAsStateWithLifecycle(HomeStyle.SoftGlass)
            // Пока Hom7en главный, «Назад» ничего не закрывает; в режиме пробы — закрывает как обычное окно.
            BackHandler(enabled = isDefaultHome()) { }
            Hom7enTheme(style) {
                Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                    Column(
                        Modifier.align(Alignment.Center),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        StylePanel {
                            Text(stringResource(R.string.home_placeholder), Modifier.padding(24.dp))
                        }
                    }
                    PillButton(
                        stringResource(R.string.open_setup),
                        { startActivity(Intent(this@HomeActivity, SetupActivity::class.java)) },
                        Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}
