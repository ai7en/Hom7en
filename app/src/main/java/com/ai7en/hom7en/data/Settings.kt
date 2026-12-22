package com.ai7en.hom7en.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

enum class HomeStyle { SoftGlass, Relief, LiquidGlass }

private val Context.dataStore by preferencesDataStore("hom7en_settings")
private val STYLE_KEY = stringPreferencesKey("style")
private val HOME_KEYS = stringPreferencesKey("home_keys")
private val HIDDEN_KEYS = stringPreferencesKey("hidden_keys")
private val LAYOUT_KEY = stringPreferencesKey("layout_json")
private val COLS_KEY = intPreferencesKey("grid_cols")
private val ROWS_KEY = intPreferencesKey("grid_rows")
private val SCALE_KEY = floatPreferencesKey("icon_scale")
private val SHAPE_KEY = stringPreferencesKey("icon_shape")
private val MODE_KEY = stringPreferencesKey("icon_mode")
private val TILE_KEY = booleanPreferencesKey("icon_tile")
private val PACK_KEY = stringPreferencesKey("icon_pack")
private val BLUR_KEY = booleanPreferencesKey("blur")
private val ROLE_SKIPPED_KEY = booleanPreferencesKey("role_skipped")

/** Сохранённая раскладка; layout == null, если пользователь её ещё не менял. */
data class SavedLayout(val layout: HomeLayout?)

class SettingsRepository(private val context: Context) {
    val style: Flow<HomeStyle> = context.dataStore.data.map { prefs ->
        prefs[STYLE_KEY]?.let { name -> HomeStyle.entries.firstOrNull { it.name == name } } ?: HomeStyle.SoftGlass
    }

    suspend fun setStyle(style: HomeStyle) {
        context.dataStore.edit { it[STYLE_KEY] = style.name }
    }

    /** Пользователь отказался от предложения сделать Hom7en главным. */
    val roleSkipped: Flow<Boolean> = context.dataStore.data.map { it[ROLE_SKIPPED_KEY] ?: false }

    suspend fun setRoleSkipped(skipped: Boolean) {
        context.dataStore.edit { it[ROLE_SKIPPED_KEY] = skipped }
    }

    /** Упорядоченные ключи приложений на рабочем столе; null — раскладка ещё не менялась (берём по умолчанию). */
    val homeKeys: Flow<List<String>?> = context.dataStore.data.map { prefs ->
        prefs[HOME_KEYS]?.split('\n')?.filter { it.isNotEmpty() }
    }

    suspend fun setHomeKeys(keys: List<String>) {
        context.dataStore.edit { it[HOME_KEYS] = keys.joinToString("\n") }
    }

    /** Скрытые приложения: пропадают из панели, поиска, дока и рабочего стола; возвращаются в настройках. */
    val hiddenKeys: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[HIDDEN_KEYS]?.split('\n')?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
    }

    suspend fun setHiddenKeys(keys: Set<String>) {
        context.dataStore.edit { it[HIDDEN_KEYS] = keys.joinToString("\n") }
    }

    val layout: Flow<SavedLayout> = context.dataStore.data.map { prefs ->
        SavedLayout(prefs[LAYOUT_KEY]?.let { HomeLayout.fromJson(it) })
    }

    suspend fun setLayout(layout: HomeLayout) {
        context.dataStore.edit { it[LAYOUT_KEY] = layout.toJson() }
    }

    /** Вся настройка и раскладка одним JSON-файлом для резервной копии. */
    suspend fun exportJson(): String {
        val prefs = context.dataStore.data.first()
        val d = prefs.toDisplay()
        val hidden = prefs[HIDDEN_KEYS]?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()
        val o = JSONObject()
            .put("app", "hom7en").put("v", 1)
            .put("style", prefs[STYLE_KEY] ?: HomeStyle.SoftGlass.name)
            .put("hidden", JSONArray(hidden))
            .put(
                "display",
                JSONObject().put("cols", d.columns).put("rows", d.rows).put("scale", d.iconScale.toDouble())
                    .put("shape", d.shape.name).put("mode", d.mode.name).put("tile", d.tile)
                    .put("pack", d.pack.orEmpty()).put("blur", d.blur),
            )
        prefs[LAYOUT_KEY]?.let { o.put("layout", JSONObject(it)) }
        return o.toString(2)
    }

    /** false — файл не похож на копию Hom7en; тогда ничего не меняется. */
    suspend fun importJson(text: String): Boolean {
        val o = runCatching { JSONObject(text) }.getOrNull() ?: return false
        if (o.optString("app") != "hom7en") return false
        val layoutStr = o.optJSONObject("layout")?.toString()
        if (layoutStr != null && HomeLayout.fromJson(layoutStr) == null) return false
        val d = o.optJSONObject("display")
        val hidden = o.optJSONArray("hidden")
        context.dataStore.edit { prefs ->
            HomeStyle.entries.firstOrNull { it.name == o.optString("style") }?.let { prefs[STYLE_KEY] = it.name }
            if (hidden != null) prefs[HIDDEN_KEYS] = (0 until hidden.length()).joinToString("\n") { hidden.getString(it) }
            if (layoutStr != null) prefs[LAYOUT_KEY] = layoutStr
            if (d != null) {
                prefs[COLS_KEY] = d.optInt("cols", 4).coerceIn(DisplaySettings.COLUMNS_RANGE)
                prefs[ROWS_KEY] = d.optInt("rows", 5).coerceIn(DisplaySettings.ROWS_RANGE)
                prefs[SCALE_KEY] = d.optDouble("scale", 1.0).toFloat().coerceIn(DisplaySettings.SCALE_MIN, DisplaySettings.SCALE_MAX)
                IconShape.entries.firstOrNull { it.name == d.optString("shape") }?.let { prefs[SHAPE_KEY] = it.name }
                IconMode.entries.firstOrNull { it.name == d.optString("mode") }?.let { prefs[MODE_KEY] = it.name }
                prefs[TILE_KEY] = d.optBoolean("tile", true)
                prefs[PACK_KEY] = d.optString("pack", "")
                prefs[BLUR_KEY] = d.optBoolean("blur", true)
            }
        }
        return true
    }

    val display: Flow<DisplaySettings> = context.dataStore.data.map { it.toDisplay() }

    suspend fun updateDisplay(transform: (DisplaySettings) -> DisplaySettings) {
        context.dataStore.edit { prefs ->
            val d = transform(prefs.toDisplay())
            prefs[COLS_KEY] = d.columns.coerceIn(DisplaySettings.COLUMNS_RANGE)
            prefs[ROWS_KEY] = d.rows.coerceIn(DisplaySettings.ROWS_RANGE)
            prefs[SCALE_KEY] = d.iconScale
            prefs[SHAPE_KEY] = d.shape.name
            prefs[MODE_KEY] = d.mode.name
            prefs[TILE_KEY] = d.tile
            prefs[PACK_KEY] = d.pack.orEmpty()
            prefs[BLUR_KEY] = d.blur
        }
    }
}

private fun Preferences.toDisplay() = DisplaySettings(
    columns = (this[COLS_KEY] ?: 4).coerceIn(DisplaySettings.COLUMNS_RANGE),
    rows = (this[ROWS_KEY] ?: 5).coerceIn(DisplaySettings.ROWS_RANGE),
    iconScale = (this[SCALE_KEY] ?: 1f).coerceIn(DisplaySettings.SCALE_MIN, DisplaySettings.SCALE_MAX),
    shape = this[SHAPE_KEY]?.let { n -> IconShape.entries.firstOrNull { it.name == n } } ?: IconShape.Circle,
    mode = this[MODE_KEY]?.let { n -> IconMode.entries.firstOrNull { it.name == n } } ?: IconMode.System,
    tile = this[TILE_KEY] ?: true,
    pack = this[PACK_KEY]?.takeIf { it.isNotEmpty() },
    blur = this[BLUR_KEY] ?: true,
)
