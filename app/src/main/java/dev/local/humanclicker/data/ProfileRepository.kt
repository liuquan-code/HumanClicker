package dev.local.humanclicker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.local.humanclicker.domain.ClickProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "human_clicker_profiles",
)

private val storeKey = stringPreferencesKey("profile_store_json_v1")

private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

class ProfileRepository(context: Context) {

    private val dataStore = context.applicationContext.profileDataStore

    val store: Flow<ProfileStore> = dataStore.data.map { prefs ->
        prefs[storeKey]?.let { raw ->
            runCatching { json.decodeFromString<ProfileStore>(raw) }.getOrNull()
        } ?: ProfileStore()
    }

    suspend fun updateStore(transform: (ProfileStore) -> ProfileStore) {
        dataStore.edit { prefs ->
            val current = prefs[storeKey]?.let { raw ->
                runCatching { json.decodeFromString<ProfileStore>(raw) }.getOrNull()
            } ?: ProfileStore()
            prefs[storeKey] = json.encodeToString(transform(current))
        }
    }

    suspend fun saveProfile(profile: ClickProfile) {
        updateStore { s ->
            val list = s.profiles.filter { it.id != profile.id } + profile
            s.copy(
                profiles = list,
                selectedProfileId = profile.id,
            )
        }
    }

    suspend fun deleteProfile(id: String) {
        updateStore { s ->
            val list = s.profiles.filter { it.id != id }
            val nextSel = when {
                s.selectedProfileId == id -> list.firstOrNull()?.id
                else -> s.selectedProfileId
            }
            s.copy(profiles = list, selectedProfileId = nextSel)
        }
    }

    suspend fun setSelected(id: String?) {
        updateStore { it.copy(selectedProfileId = id) }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        updateStore { it.copy(onboardingCompleted = done) }
    }

    suspend fun setDoubleTapToStop(value: Boolean) {
        updateStore { it.copy(doubleTapToStop = value) }
    }
}
