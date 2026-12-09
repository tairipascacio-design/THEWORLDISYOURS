package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tugDataStore by preferencesDataStore(name = "tug777_prefs")

class TugPreferences(private val context: Context) {
    private val keyApiBaseUrl = stringPreferencesKey("api_base_url")
    private val keySessionToken = stringPreferencesKey("session_token")
    private val keyAuthUser = stringPreferencesKey("auth_user")
    private val keyAdminUser = stringPreferencesKey("admin_user")
    private val keyAdminPassHash = stringPreferencesKey("admin_pass_hash")
    private val keyEnvJson = stringPreferencesKey("env_json")

    val apiBaseUrlFlow: Flow<String> = context.tugDataStore.data.map { prefs ->
        (prefs[keyApiBaseUrl] ?: BuildConfig.EXPO_PUBLIC_API_URL).trim().trimEnd('/')
    }

    suspend fun getApiBaseUrl(): String {
        val prefs = context.tugDataStore.data.first()
        val stored = prefs[keyApiBaseUrl]?.trim()?.trimEnd('/')
        return if (!stored.isNullOrBlank()) stored else BuildConfig.EXPO_PUBLIC_API_URL.trim().trimEnd('/')
    }

    suspend fun setApiBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        context.tugDataStore.edit { prefs ->
            if (clean.isBlank()) {
                prefs.remove(keyApiBaseUrl)
            } else {
                prefs[keyApiBaseUrl] = clean
            }
        }
    }

    suspend fun getSessionToken(): String? =
        context.tugDataStore.data.first()[keySessionToken]

    suspend fun setSessionToken(token: String?) {
        context.tugDataStore.edit { prefs ->
            if (token.isNullOrBlank()) {
                prefs.remove(keySessionToken)
            } else {
                prefs[keySessionToken] = token
            }
        }
    }

    suspend fun getAuthUser(): String? =
        context.tugDataStore.data.first()[keyAuthUser]

    suspend fun setAuthUser(user: String?) {
        context.tugDataStore.edit { prefs ->
            if (user.isNullOrBlank()) {
                prefs.remove(keyAuthUser)
            } else {
                prefs[keyAuthUser] = user
            }
        }
    }

    suspend fun getLocalAdminCredentials(): Pair<String?, String?> {
        val prefs = context.tugDataStore.data.first()
        return prefs[keyAdminUser] to prefs[keyAdminPassHash]
    }

    suspend fun saveLocalAdminCredentials(user: String, passHash: String) {
        context.tugDataStore.edit { prefs ->
            prefs[keyAdminUser] = user
            prefs[keyAdminPassHash] = passHash
        }
    }

    suspend fun getEnvJson(): String? =
        context.tugDataStore.data.first()[keyEnvJson]

    suspend fun saveEnvJson(json: String) {
        context.tugDataStore.edit { prefs ->
            prefs[keyEnvJson] = json
        }
    }
}
