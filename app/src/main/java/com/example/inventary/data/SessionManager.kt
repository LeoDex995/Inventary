package com.example.inventary.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "user_session")

class SessionManager(private val context: Context) {

    companion object {
        val LOGGED_IN_USER_ID = longPreferencesKey("logged_in_user_id")
        val SUPABASE_UID = stringPreferencesKey("supabase_uid")
    }

    val loggedInUserId: Flow<Long?> = context.dataStore.data.map { preferences ->
        preferences[LOGGED_IN_USER_ID]
    }

    val loggedInSupabaseUid: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[SUPABASE_UID]
    }

    suspend fun saveSession(userId: Long, supabaseUid: String? = null) {
        context.dataStore.edit { preferences ->
            preferences[LOGGED_IN_USER_ID] = userId
            if (supabaseUid != null) {
                preferences[SUPABASE_UID] = supabaseUid
            }
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { preferences ->
            preferences.remove(LOGGED_IN_USER_ID)
            preferences.remove(SUPABASE_UID)
        }
    }
}
