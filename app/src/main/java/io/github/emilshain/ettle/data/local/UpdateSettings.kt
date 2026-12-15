package io.github.emilshain.ettle.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.updateDataStore by preferencesDataStore(name = "updates")

/**
 * Whether the app may ask GitHub about new releases on its own, and when it last did.
 *
 * On by default: a check is one read of a public page, it carries nothing about the person, and
 * an app that tells you when it has a new version is doing what a store would do for it. Turning
 * it off leaves the row in the settings working, so a check is still one tap away.
 */
class UpdateSettings(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.updateDataStore)

    val autoCheck: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[AUTO_CHECK] ?: true
    }

    suspend fun setAutoCheck(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[AUTO_CHECK] = enabled }
    }

    suspend fun isAutoCheckEnabled(): Boolean = autoCheck.first()

    /** When the last check of either kind ran, so the automatic one stays once a day. */
    val lastCheck: Flow<Long> = dataStore.data.map { it[LAST_CHECK] ?: 0L }

    /** Whether that last check found the installed version to be the newest one. */
    val lastUpToDate: Flow<Boolean> = dataStore.data.map { it[LAST_UP_TO_DATE] ?: false }

    suspend fun lastCheckAt(): Long = lastCheck.first()

    suspend fun noteChecked(at: Long, upToDate: Boolean) {
        dataStore.edit { preferences ->
            preferences[LAST_CHECK] = at
            preferences[LAST_UP_TO_DATE] = upToDate
        }
    }

    private companion object {
        val AUTO_CHECK: Preferences.Key<Boolean> = booleanPreferencesKey("auto_check")
        val LAST_CHECK: Preferences.Key<Long> = longPreferencesKey("last_check")
        val LAST_UP_TO_DATE: Preferences.Key<Boolean> = booleanPreferencesKey("last_up_to_date")
    }
}
