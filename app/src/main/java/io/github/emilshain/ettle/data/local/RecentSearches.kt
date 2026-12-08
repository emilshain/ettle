package io.github.emilshain.ettle.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.recentSearchesDataStore by preferencesDataStore(name = "recent_searches")

/**
 * What was looked for in each group, newest first.
 *
 * A search is a question about one group's expenses, so the list is held per group rather than
 * as one history of every word ever typed. It is capped at [LIMIT] entries, holds each query
 * once whatever its case, and a group that leaves this device takes its searches with it — there
 * is no tombstone, because the only copy is this one.
 */
class RecentSearches(
    private val dataStore: DataStore<Preferences>,
) {

    constructor(context: Context) : this(context.recentSearchesDataStore)

    /** The searches kept for a group, newest first. */
    suspend fun of(groupId: String): List<String> =
        decode(dataStore.data.first()[key(groupId)])

    /** Puts a search at the top, dropping any earlier spelling of it and the oldest beyond the cap. */
    suspend fun remember(groupId: String, query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        dataStore.edit { preferences ->
            val next = (listOf(trimmed) + decode(preferences[key(groupId)])
                .filterNot { it.equals(trimmed, ignoreCase = true) })
                .take(LIMIT)
            preferences[key(groupId)] = next.joinToString(SEPARATOR)
        }
    }

    /** Forgets a group's searches, for a group that is no longer on this device. */
    suspend fun clear(groupId: String) {
        dataStore.edit { preferences -> preferences.remove(key(groupId)) }
    }

    private fun key(groupId: String) = stringPreferencesKey("group:$groupId")

    private fun decode(raw: String?): List<String> =
        raw?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()

    private companion object {
        /** Enough to cover the handful of words a person actually repeats, and no more. */
        const val LIMIT = 8

        /** A query is typed into a single-line field, so it can never contain this. */
        const val SEPARATOR = "\n"
    }
}
