package io.github.emilshain.spliit.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.emilshain.spliit.domain.ServerInstance
import kotlinx.coroutines.flow.first

private val Context.plainHttpDataStore by preferencesDataStore(name = "plain_http")

/**
 * Which instances this install has been told are unencrypted, and been allowed to use anyway.
 *
 * A group's names and amounts travel in the request and response bodies, so an instance reached
 * over plain http shows them to everybody on the same network. The warning is a one-time thing
 * because the answer belongs to the instance: agreeing to a LAN server in a hallway says nothing
 * about the next address somebody types, and https is never asked about at all.
 */
class PlainHttpConsent(private val dataStore: DataStore<Preferences>) {

    /** The app's own store: the one DataStore the process shares, keyed by name. */
    constructor(context: Context) : this(context.plainHttpDataStore)

    /**
     * Whether [instanceUrl] may be used as it is.
     *
     * True for anything but an http instance; for one of those, true only once it has been
     * agreed to for that same address.
     */
    suspend fun allows(instanceUrl: String): Boolean {
        val normalized = normalized(instanceUrl)
        if (!ServerInstance.isCleartext(normalized)) return true
        return dataStore.data.first()[ALLOWED].orEmpty().contains(normalized)
    }

    /** Records the agreement for [instanceUrl], so it is the last time it is asked. */
    suspend fun allow(instanceUrl: String) {
        val normalized = normalized(instanceUrl)
        dataStore.edit { preferences ->
            preferences[ALLOWED] = preferences[ALLOWED].orEmpty() + normalized
        }
    }

    private fun normalized(instanceUrl: String): String =
        ServerInstance.normalize(instanceUrl) ?: instanceUrl.trimEnd('/')

    private companion object {
        val ALLOWED: Preferences.Key<Set<String>> = stringSetPreferencesKey("plain_http_allowed")
    }
}
