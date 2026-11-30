package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.WinArch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "windesk_prefs")

data class WinDeskPrefs(
    val isSetupDone: Boolean = false,
    val arch: WinArch = WinArch.X64,
    val wallpaperId: String = "bloom",
    val mountedTreeUri: String? = null
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val IS_SETUP_DONE = booleanPreferencesKey("is_setup_done")
        val ARCHITECTURE = stringPreferencesKey("architecture")
        val WALLPAPER_ID = stringPreferencesKey("wallpaper_id")
        val MOUNTED_TREE_URI = stringPreferencesKey("mounted_tree_uri")
    }

    val prefsFlow: Flow<WinDeskPrefs> = context.dataStore.data.map { prefs ->
        WinDeskPrefs(
            isSetupDone = prefs[Keys.IS_SETUP_DONE] ?: false,
            arch = WinArch.fromCode(prefs[Keys.ARCHITECTURE]),
            wallpaperId = prefs[Keys.WALLPAPER_ID] ?: "bloom",
            mountedTreeUri = prefs[Keys.MOUNTED_TREE_URI]
        )
    }

    suspend fun completeInitialSetup(arch: WinArch) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_SETUP_DONE] = true
            prefs[Keys.ARCHITECTURE] = arch.code
        }
    }

    suspend fun setArchitecture(arch: WinArch) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ARCHITECTURE] = arch.code
        }
    }

    suspend fun setWallpaper(wallpaperId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_ID] = wallpaperId
        }
    }

    suspend fun setMountedTreeUri(uriString: String?) {
        context.dataStore.edit { prefs ->
            if (uriString == null) {
                prefs.remove(Keys.MOUNTED_TREE_URI)
            } else {
                prefs[Keys.MOUNTED_TREE_URI] = uriString
            }
        }
    }
}
