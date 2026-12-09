package io.github.emilshain.ettle.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.util.Locale

private val Context.currencyDataStore by preferencesDataStore(name = "currency")

/**
 * The currency the last group was created in.
 *
 * A person who keeps their groups in euros makes a second one in euros, not in whatever the
 * region of the phone says; and the region is only the answer until the first group has been
 * made. The ISO code is stored rather than the symbol, because a symbol is a display choice and
 * the code is what amounts are actually denominated in.
 *
 * Only a group's own currency counts as a use: an expense paid in another currency, or a group
 * that only ever had a typed symbol, says nothing about what the next group should be in.
 */
class CurrencyPreference(private val dataStore: DataStore<Preferences>) {

    /** The app's own store: the one DataStore the process shares, keyed by name. */
    constructor(context: Context) : this(context.currencyDataStore)

    /** The code last used, or null when no group has been made on this install yet. */
    suspend fun last(): String? = dataStore.data.first()[LAST_CODE]

    /** Remembers [code], if it is an ISO-4217 code rather than a typed symbol. */
    suspend fun set(code: String) {
        if (code.length != 3) return
        dataStore.edit { preferences -> preferences[LAST_CODE] = code.uppercase(Locale.ROOT) }
    }

    private companion object {
        val LAST_CODE: Preferences.Key<String> = stringPreferencesKey("last_currency_code")
    }
}
