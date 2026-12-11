package de.wirzwei.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "wirzwei")

class Repository(private val context: Context) {
    private val stateKey = stringPreferencesKey("state")
    private val notifiedKey = stringSetPreferencesKey("notified")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val state: Flow<AppState> = context.dataStore.data.map { prefs ->
        prefs[stateKey]?.let { runCatching { json.decodeFromString<AppState>(it) }.getOrNull() } ?: AppState()
    }

    suspend fun current(): AppState = state.first()

    suspend fun update(transform: (AppState) -> AppState) {
        context.dataStore.edit { prefs ->
            val old = prefs[stateKey]?.let { runCatching { json.decodeFromString<AppState>(it) }.getOrNull() } ?: AppState()
            prefs[stateKey] = json.encodeToString(AppState.serializer(), transform(old))
        }
    }

    /** Kennung dieses Handys – wird beim ersten Aufruf erzeugt. */
    suspend fun deviceId(): String {
        current().deviceId.takeIf { it.isNotBlank() }?.let { return it }
        val id = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
        update { if (it.deviceId.isBlank()) it.copy(deviceId = id) else it }
        return current().deviceId
    }

    /** Merkt sich, welche Erinnerungen schon verschickt wurden (damit keine doppelt kommt). */
    suspend fun markNotified(key: String): Boolean {
        var isNew = false
        context.dataStore.edit { prefs ->
            val set = prefs[notifiedKey] ?: emptySet()
            if (key !in set) {
                isNew = true
                // Nur die letzten ~200 Einträge behalten
                prefs[notifiedKey] = (set.toList().takeLast(200) + key).toSet()
            }
        }
        return isNew
    }

    companion object {
        @Volatile private var instance: Repository? = null
        fun get(context: Context): Repository =
            instance ?: synchronized(this) {
                instance ?: Repository(context.applicationContext).also { instance = it }
            }
    }
}
