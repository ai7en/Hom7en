package com.ai7en.hom7en.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class HomeStyle { SoftGlass, Relief, LiquidGlass }

private val Context.dataStore by preferencesDataStore("hom7en_settings")
private val STYLE_KEY = stringPreferencesKey("style")

class SettingsRepository(private val context: Context) {
    val style: Flow<HomeStyle> = context.dataStore.data.map { prefs ->
        prefs[STYLE_KEY]?.let { name -> HomeStyle.entries.firstOrNull { it.name == name } } ?: HomeStyle.SoftGlass
    }

    suspend fun setStyle(style: HomeStyle) {
        context.dataStore.edit { it[STYLE_KEY] = style.name }
    }
}
