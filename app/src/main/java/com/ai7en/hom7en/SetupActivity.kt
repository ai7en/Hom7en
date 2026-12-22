package com.ai7en.hom7en

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.hom7en.data.DisplaySettings
import com.ai7en.hom7en.data.HomeStyle
import com.ai7en.hom7en.ui.DisplaySettingsSection
import com.ai7en.hom7en.data.SettingsRepository
import com.ai7en.hom7en.data.isDefaultHome
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.ai7en.hom7en.ui.components.PillButton
import com.ai7en.hom7en.ui.components.StylePanel
import com.ai7en.hom7en.ui.RoleCard
import com.ai7en.hom7en.ui.StylePicker
import com.ai7en.hom7en.ui.theme.Hom7enTheme
import kotlinx.coroutines.launch

class SetupActivity : ComponentActivity() {

    private fun isHomeRoleHeld(): Boolean = isDefaultHome()

    private var held by mutableStateOf(false)

    override fun onResume() {
        super.onResume()
        held = isHomeRoleHeld()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = SettingsRepository(applicationContext)
        setContent {
            val style by repo.style.collectAsStateWithLifecycle(HomeStyle.SoftGlass)
            val skipped by repo.roleSkipped.collectAsStateWithLifecycle(false)
            val scope = rememberCoroutineScope()
            val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                held = isHomeRoleHeld()
            }
            Hom7enTheme(style) {
                // Фон для экрана настроек: непрозрачный, чтобы стеклу было что преломлять.
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Color(0xFF3B3A6E), Color(0xFF1D6F72))))
                        .safeDrawingPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    StylePicker(style, { picked -> scope.launch { repo.setStyle(picked) } })
                    val display by repo.display.collectAsStateWithLifecycle(DisplaySettings())
                    DisplaySettingsSection(
                        display = display,
                        repo = (application as Hom7enApp).apps,
                        onChange = { transform -> scope.launch { repo.updateDisplay(transform) } },
                    )
                    val hidden by repo.hiddenKeys.collectAsStateWithLifecycle(emptySet())
                    val appsState by (application as Hom7enApp).apps.state.collectAsStateWithLifecycle()
                    val hiddenApps = appsState.apps.filter { it.key in hidden }
                    if (hiddenApps.isNotEmpty()) {
                        StylePanel(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.hidden_title), fontWeight = FontWeight.Medium)
                                hiddenApps.forEach { app ->
                                    PillButton(
                                        stringResource(R.string.unhide) + ": " + app.label,
                                        { scope.launch { repo.setHiddenKeys(hidden - app.key) } },
                                        Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                    RoleCard(
                        held = held,
                        skipped = skipped,
                        onTry = { startActivity(Intent(this@SetupActivity, HomeActivity::class.java)) },
                        onSkip = { scope.launch { repo.setRoleSkipped(true) } },
                        onUnskip = { scope.launch { repo.setRoleSkipped(false) } },
                        onMakeDefault = {
                            if (Build.VERSION.SDK_INT >= 29) {
                                val rm = getSystemService(RoleManager::class.java)
                                roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                            } else {
                                startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                            }
                        },
                        onRestore = {
                            // Системный экран выбора «Главный экран» — запасной выход всегда.
                            startActivity(Intent(Settings.ACTION_HOME_SETTINGS).also {
                                if (it.resolveActivity(packageManager) == null) {
                                    it.action = Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
                                }
                            })
                        },
                    )
                }
            }
        }
    }
}
