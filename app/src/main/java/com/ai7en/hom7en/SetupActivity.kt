package com.ai7en.hom7en

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.hom7en.data.DisplaySettings
import com.ai7en.hom7en.data.HomeStyle
import com.ai7en.hom7en.data.SettingsRepository
import com.ai7en.hom7en.data.isDefaultHome
import com.ai7en.hom7en.ui.BlurSettings
import com.ai7en.hom7en.ui.GridSettings
import com.ai7en.hom7en.ui.IconSettings
import com.ai7en.hom7en.ui.RoleCard
import com.ai7en.hom7en.ui.StylePicker
import com.ai7en.hom7en.ui.components.PillButton
import com.ai7en.hom7en.ui.components.StylePanel
import com.ai7en.hom7en.ui.shapeLabel
import com.ai7en.hom7en.ui.theme.Hom7enTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class Section { Appearance, Grid, Icons, Hidden, Backup, Default }

class SetupActivity : ComponentActivity() {
    companion object {
        const val EXTRA_SETTINGS = "settings"
    }


    private var held by mutableStateOf(false)

    override fun onResume() {
        super.onResume()
        held = isDefaultHome()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Тап по значку Hom7en открывает рабочий стол, а не настройки. Настройки: долгое нажатие на пустое место,
        // быстрое действие «Настройки» на значке или явный запуск из рабочего стола.
        if (savedInstanceState == null && intent.action == Intent.ACTION_MAIN && !intent.hasExtra(EXTRA_SETTINGS)) {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
            return
        }
        enableEdgeToEdge()
        val repo = SettingsRepository(applicationContext)
        val appRepo = (application as Hom7enApp).apps
        setContent {
            val style by repo.style.collectAsStateWithLifecycle(HomeStyle.SoftGlass)
            val display by repo.display.collectAsStateWithLifecycle(DisplaySettings())
            val skipped by repo.roleSkipped.collectAsStateWithLifecycle(false)
            val hidden by repo.hiddenKeys.collectAsStateWithLifecycle(emptySet())
            val appsState by appRepo.state.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                held = isDefaultHome()
            }
            var section by rememberSaveable { mutableStateOf<Section?>(null) }
            BackHandler(enabled = section != null) { section = null }
            var backupStatus by remember { mutableStateOf<Int?>(null) }
            val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
                if (uri != null) scope.launch {
                    val text = repo.exportJson()
                    val ok = withContext(Dispatchers.IO) {
                        runCatching { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess
                    }
                    backupStatus = if (ok) R.string.backup_saved else R.string.backup_failed
                }
            }
            val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) scope.launch {
                    val text = withContext(Dispatchers.IO) {
                        runCatching { contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }.getOrNull()
                    }
                    backupStatus = if (text != null && repo.importJson(text)) R.string.backup_restored else R.string.backup_failed
                }
            }
            val change: ((DisplaySettings) -> DisplaySettings) -> Unit = { t -> scope.launch { repo.updateDisplay(t) } }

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
                    val current = section
                    if (current == null) {
                        val styleName = stringResource(
                            when (style) {
                                HomeStyle.SoftGlass -> R.string.style_soft_glass
                                HomeStyle.Relief -> R.string.style_relief
                                HomeStyle.LiquidGlass -> R.string.style_liquid_glass
                            },
                        )
                        val hiddenCount = appsState.apps.count { it.key in hidden }
                        SectionRow(stringResource(R.string.sec_appearance), styleName) { section = Section.Appearance }
                        SectionRow(stringResource(R.string.sec_grid), "${display.columns} × ${display.rows}") { section = Section.Grid }
                        SectionRow(stringResource(R.string.sec_icons), shapeLabel(display.shape) + ", " + (display.iconScale * 100).roundToInt() + "%") { section = Section.Icons }
                        SectionRow(stringResource(R.string.sec_hidden), if (hiddenCount == 0) stringResource(R.string.none) else hiddenCount.toString()) { section = Section.Hidden }
                        SectionRow(stringResource(R.string.sec_backup), stringResource(R.string.backup_summary)) { section = Section.Backup }
                        SectionRow(
                            stringResource(R.string.sec_default),
                            stringResource(if (held) R.string.role_held else R.string.role_not_held),
                        ) { section = Section.Default }
                    } else {
                        PillButton(stringResource(R.string.back), { section = null })
                        Text(
                            stringResource(
                                when (current) {
                                    Section.Appearance -> R.string.sec_appearance
                                    Section.Grid -> R.string.sec_grid
                                    Section.Icons -> R.string.sec_icons
                                    Section.Hidden -> R.string.sec_hidden
                                    Section.Backup -> R.string.sec_backup
                                    Section.Default -> R.string.sec_default
                                },
                            ),
                            fontWeight = FontWeight.Medium,
                        )
                        when (current) {
                            Section.Appearance -> {
                                StylePicker(style, { picked -> scope.launch { repo.setStyle(picked) } })
                                BlurSettings(display, change)
                            }
                            Section.Grid -> GridSettings(display, change)
                            Section.Icons -> IconSettings(display, appRepo, change)
                            Section.Hidden -> {
                                val hiddenApps = appsState.apps.filter { it.key in hidden }
                                StylePanel(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (hiddenApps.isEmpty()) Text(stringResource(R.string.none))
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
                            Section.Backup -> StylePanel(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(stringResource(R.string.backup_hint))
                                    PillButton(stringResource(R.string.backup_export), { backupStatus = null; exportLauncher.launch("hom7en-backup.json") }, Modifier.fillMaxWidth())
                                    PillButton(stringResource(R.string.backup_import), { backupStatus = null; importLauncher.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth())
                                    backupStatus?.let { Text(stringResource(it), fontWeight = FontWeight.Medium) }
                                }
                            }
                            Section.Default -> RoleCard(
                                held = held,
                                skipped = false,
                                onTry = { startActivity(Intent(this@SetupActivity, HomeActivity::class.java)) },
                                onSkip = { scope.launch { repo.setRoleSkipped(true) }; section = null },
                                onUnskip = { },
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
    }
}

/** Строка главного списка настроек: название и краткое текущее значение. */
@Composable
private fun SectionRow(title: String, summary: String, onClick: () -> Unit) {
    StylePanel(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(summary)
        }
    }
}
