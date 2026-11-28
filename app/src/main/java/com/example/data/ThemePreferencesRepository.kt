package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.taskflowDataStore: DataStore<Preferences> by preferencesDataStore(name = "taskflow_prefs")

class ThemePreferencesRepository(private val context: Context) {
    private val appContext = context.applicationContext

    private val themeModeKey = stringPreferencesKey("theme_mode")

    val themeMode: Flow<ThemeMode> = appContext.taskflowDataStore.data
        .map { prefs -> ThemeMode.fromName(prefs[themeModeKey]) }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.taskflowDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun hasSeededStarterProjects(uid: String): Boolean {
        val key = booleanPreferencesKey("seeded_projects_$uid")
        var seeded = false
        appContext.taskflowDataStore.edit { prefs ->
            seeded = prefs[key] == true
            if (!seeded) {
                prefs[key] = true
            }
        }
        return seeded
    }
}
