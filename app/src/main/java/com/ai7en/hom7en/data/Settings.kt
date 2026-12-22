package com.ai7en.hom7en.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class HomeStyle { SoftGlass, Relief, LiquidGlass }

private val Context.dataStore by preferencesDataStore("hom7en_settings")
private val STYLE_KEY = stringPreferencesKey("style")
private val HOME_KEYS = stringPreferencesKey("home_keys")
private val HIDDEN_KEYS = stringPreferencesKey("hidden_keys")
private val LAYOUT_KEY = stringPreferencesKey("layout_json")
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
}
