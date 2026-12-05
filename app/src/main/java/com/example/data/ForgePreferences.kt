package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.forgeDataStore by preferencesDataStore(name = "bedrock_forge_prefs")

data class ForgeUserSettings(
    val targetBedrockVersion: String = "1.21.50",
    val includeScriptApi: Boolean = true
)

class ForgePreferences(private val context: Context) {
    private val keyBedrockVersion = stringPreferencesKey("target_bedrock_version")
    private val keyIncludeScript = booleanPreferencesKey("include_script_api")

    val settings: Flow<ForgeUserSettings> = context.forgeDataStore.data.map { prefs ->
        ForgeUserSettings(
            targetBedrockVersion = prefs[keyBedrockVersion] ?: "1.21.50",
            includeScriptApi = prefs[keyIncludeScript] ?: true
        )
    }

    suspend fun setTargetBedrockVersion(version: String) {
        context.forgeDataStore.edit { it[keyBedrockVersion] = version }
    }

    suspend fun setIncludeScriptApi(enabled: Boolean) {
        context.forgeDataStore.edit { it[keyIncludeScript] = enabled }
    }
}
