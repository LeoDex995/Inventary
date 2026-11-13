package com.example.inventary.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "user_session")

class SessionManager(private val context: Context) {
    companion object {
        val LOGGED_IN_USER_ID = longPreferencesKey("logged_in_user_id")
        val SUPABASE_UID = stringPreferencesKey("supabase_uid")
        val REMEMBER_ME = booleanPreferencesKey("remember_me")
        val SAVED_EMAIL = stringPreferencesKey("saved_email")
    }

    val loggedInUserId: Flow<Long?> = context.dataStore.data.map { preferences ->
        preferences[LOGGED_IN_USER_ID]
    }

    val loggedInSupabaseUid: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[SUPABASE_UID]
    }

    val rememberMe: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[REMEMBER_ME] ?: true
    }

    val savedEmail: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[SAVED_EMAIL] ?: ""
    }

    suspend fun saveSession(
        userId: Long,
        supabaseUid: String? = null,
        rememberMe: Boolean = true,
        email: String? = null
    ) {
        context.dataStore.edit { preferences ->
            preferences[LOGGED_IN_USER_ID] = userId
            if (supabaseUid != null) {
                preferences[SUPABASE_UID] = supabaseUid
            }
            preferences[REMEMBER_ME] = rememberMe
            if (rememberMe && !email.isNullOrBlank()) {
                preferences[SAVED_EMAIL] = email
            } else if (!rememberMe) {
                preferences.remove(SAVED_EMAIL)
            }
        }
    }

    /**
     * Si el usuario inició sesión sin marcar "Recordarme", limpia la sesión activa
     * cuando la aplicación se abre en frío.
     */
    suspend fun clearSessionIfNotRemembered(): Boolean {
        val prefs = context.dataStore.data.first()
        val shouldRemember = prefs[REMEMBER_ME] ?: true
        val hasActiveUser = prefs[LOGGED_IN_USER_ID] != null
        if (!shouldRemember && hasActiveUser) {
            context.dataStore.edit { preferences ->
                preferences.remove(LOGGED_IN_USER_ID)
                preferences.remove(SUPABASE_UID)
            }
            return true
        }
        return false
    }

    suspend fun clearSession() {
        context.dataStore.edit { preferences ->
            preferences.remove(LOGGED_IN_USER_ID)
            preferences.remove(SUPABASE_UID)
            // Se conservan REMEMBER_ME y SAVED_EMAIL para autocompletar el correo en el próximo login
        }
    }
}
