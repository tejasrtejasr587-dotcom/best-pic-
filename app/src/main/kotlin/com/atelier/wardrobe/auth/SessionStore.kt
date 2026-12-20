package com.atelier.wardrobe.auth

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.atelierDataStore by preferencesDataStore(name = "atelier_session")

data class ActiveSession(val email: String, val signedInAt: Long = System.currentTimeMillis())

/** Persists the active signed-in profile across launches via DataStore. */
class SessionStore(private val context: Context) {

    private val key = stringPreferencesKey("active_email")

    val activeSession: Flow<ActiveSession?> = context.atelierDataStore.data.map { prefs ->
        prefs[key]?.let { ActiveSession(it) }
    }

    suspend fun current(): ActiveSession? = activeSession.first()

    suspend fun signIn(email: String) {
        context.atelierDataStore.edit { it[key] = email }
    }

    suspend fun signOut() {
        context.atelierDataStore.edit { it.remove(key) }
    }
}
