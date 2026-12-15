package io.github.emilshain.ettle

import android.content.Context
import io.github.emilshain.ettle.data.local.AppearanceSettings
import io.github.emilshain.ettle.data.local.ConnectivityMonitor
import io.github.emilshain.ettle.data.local.CurrencyPreference
import io.github.emilshain.ettle.data.local.ExpenseOutbox
import io.github.emilshain.ettle.data.local.GroupCache
import io.github.emilshain.ettle.data.local.PlainHttpConsent
import io.github.emilshain.ettle.data.local.RecentGroupsRepository
import io.github.emilshain.ettle.data.local.RecentSearches
import io.github.emilshain.ettle.data.local.ServerSettings
import io.github.emilshain.ettle.data.local.UpdateSettings
import io.github.emilshain.ettle.data.model.GroupSummary
import io.github.emilshain.ettle.data.remote.TrpcClient
import io.github.emilshain.ettle.data.remote.UpdateCheck
import io.github.emilshain.ettle.data.remote.UpdateChecker
import io.github.emilshain.ettle.domain.ServerInstance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import okhttp3.Call
import java.util.concurrent.ConcurrentHashMap

/**
 * The composition root: the stores the app reads from, and the clients it talks through.
 *
 * A client belongs to an instance rather than to the app, and there is deliberately no "the
 * app's client": every request belongs to a group, and sending one to the wrong server is a
 * group that appears not to exist. They are cached because building one allocates an HTTP
 * stack, and there are only ever a handful of instances.
 */
class AppContainer(
    context: Context,
    /** The on-disk stores, overridable so a test can give a screen an in-memory one. */
    recentGroupStore: RecentGroupsRepository = RecentGroupsRepository(context.applicationContext),
    serverSettingsStore: ServerSettings = ServerSettings(context.applicationContext),
    /** The plain-http instances this person agreed to, one by one. */
    plainHttpConsentStore: PlainHttpConsent = PlainHttpConsent(context.applicationContext),
    /** How the app should look: following the phone, or light/dark as chosen on the home screen. */
    appearanceSettingsStore: AppearanceSettings = AppearanceSettings(context.applicationContext),
    /** The currency the last group was made in, so the next form opens there. */
    private val currencyStore: CurrencyPreference = CurrencyPreference(context.applicationContext),
    /** Where HTTP goes: the default client in the app, a canned instance in a test. */
    private val callFactory: Call.Factory = TrpcClient.defaultCallFactory,
    /** The last good read of each group, so its page opens with no network. */
    val groupCache: GroupCache = GroupCache(context.applicationContext),
    /** Expense changes that could not be sent yet, kept until an instance answers. */
    val outbox: ExpenseOutbox = ExpenseOutbox(context.applicationContext),
    /** When a network comes back, so the backlog can go without reopening a screen. */
    val connectivity: ConnectivityMonitor = ConnectivityMonitor(context.applicationContext),
    /** What was looked for in each group, so the search page can offer it back. */
    val recentSearches: RecentSearches = RecentSearches(context.applicationContext),
    /** Whether the app asks GitHub for new releases by itself, and when it last did. */
    updateSettingsStore: UpdateSettings = UpdateSettings(context.applicationContext),
) {

    /** The version this phone installed, read from the package rather than written twice. */
    val appVersion: String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "1.0.0"

    /** The auto-check switch, and the bookkeeping that keeps it to once a day. */
    val updates: UpdateSettings = updateSettingsStore

    private val updateChecker = UpdateChecker(callFactory)

    private val _availableUpdate = MutableStateFlow<UpdateCheck.Available?>(null)

    /** A newer release found by a check, for the home screen to offer. */
    val availableUpdate: StateFlow<UpdateCheck.Available?> = _availableUpdate

    /** The home screen has offered the found release once; it need not stay on offer. */
    fun dismissAvailableUpdate() {
        _availableUpdate.value = null
    }

    val serverSettings = serverSettingsStore
    val plainHttp = plainHttpConsentStore
    val appearance = appearanceSettingsStore
    val recentGroups = recentGroupStore

    private val clients = ConcurrentHashMap<String, TrpcClient>()

    /**
     * The group details the home list last got back, so returning to it shows the counts and
     * dates it showed before while the instances are asked again. A cache of a read, not a
     * store: nothing is written to disk and losing it costs one round trip.
     */
    var lastGroupSummaries: Map<String, GroupSummary> = emptyMap()

    /**
     * The currency the last group was made in, read once at start.
     *
     * The create form is filled in on its first frame, and a form that opened in the region's
     * currency and then changed under the person's eyes would be worse than one that waits.
     * [prepare] fills this in before any screen reads it.
     */
    var lastGroupCurrencyCode: String? = null
        private set

    /** That currency in this language, or null until a group has been made. */
    fun lastGroupCurrency(locale: java.util.Locale = java.util.Locale.getDefault()):
        io.github.emilshain.ettle.domain.CurrencyInfo? =
        lastGroupCurrencyCode?.let { io.github.emilshain.ettle.domain.CurrencyCatalog.named(it, locale) }

    /**
     * Remembers the currency a group was just saved in, so the next one starts there.
     *
     * Called for a created group and for an edited one: moving a group to another currency is
     * the same statement about what this person's money is in. A typed symbol is not a currency
     * this can remember, and is skipped.
     */
    suspend fun noteCurrencyUsed(code: String?) {
        val trimmed = code?.trim().orEmpty()
        if (trimmed.length != 3) return
        currencyStore.set(trimmed)
        lastGroupCurrencyCode = trimmed.uppercase(java.util.Locale.ROOT)
    }

    /** Where a group with no address of its own is taken to be, and where new ones start. */
    val defaultInstanceUrl: Flow<String> = serverSettings.baseUrl

    suspend fun defaultInstance(): String = serverSettings.baseUrl.first()

    /** A client for an instance named directly: a group being created or added from a link. */
    fun client(instanceUrl: String): TrpcClient {
        val normalized = ServerInstance.normalize(instanceUrl) ?: instanceUrl.trimEnd('/')
        return clients.getOrPut(normalized) { TrpcClient(normalized, callFactory) }
    }

    /** The instance a group is on: the address stored with it, or the default. */
    suspend fun instanceForGroup(groupId: String): String =
        recentGroups.instanceUrl(groupId) ?: defaultInstance()

    /** A client for the instance a group is on. */
    suspend fun clientForGroup(groupId: String): TrpcClient = client(instanceForGroup(groupId))

    /**
     * Remembers where the last group was deliberately created, so the form opens there next
     * time. Only the create form calls this: adding a group somebody else made says nothing
     * about where this person makes theirs.
     */
    suspend fun noteInstanceUsedForNewGroup(instanceUrl: String) {
        serverSettings.setBaseUrl(instanceUrl)
    }

    /**
     * The instances worth offering in the create form: everywhere this list already has a
     * group, the default, and spliit.app — which is where most people are, whatever else is
     * here.
     */
    suspend fun knownInstances(): List<String> {
        val fallback = defaultInstance()
        val seen = LinkedHashSet<String>()
        seen += fallback
        for (group in recentGroups.snapshot()) seen += group.instanceURL ?: fallback
        seen += ServerInstance.DEFAULT_BASE_URL
        return seen.toList()
    }

    /**
     * Everything that has to happen once, before the first screen reads a store.
     *
     * A group written by an older build (or restored from elsewhere) carries no address; filling
     * it in now means changing the default can never move somebody's groups out from under them.
     */
    suspend fun prepare() {
        recentGroups.stampInstances(defaultInstance())
        lastGroupCurrencyCode = currencyStore.last()
    }

    /**
     * Asks GitHub whether a newer release exists, now.
     *
     * The check is a read of the release page only; installing is the phone's job, through
     * F-Droid or the APK on the release. A failed check is reported as [UpdateCheck.Unreachable]
     * rather than as a reason the app cannot run: being offline is not a fault here.
     */
    suspend fun checkForUpdates(): UpdateCheck {
        val result = updateChecker.latest(appVersion)
        updates.noteChecked(System.currentTimeMillis(), upToDate = result is UpdateCheck.UpToDate)
        _availableUpdate.value = result as? UpdateCheck.Available
        return result
    }

    /**
     * The look at GitHub the app makes on its own: only when the switch is on, and at most once
     * a day. A switch turned off after a check has run still stops the next one.
     */
    suspend fun autoCheckForUpdates() {
        if (!updates.isAutoCheckEnabled()) return
        if (System.currentTimeMillis() - updates.lastCheckAt() < DAY_MILLIS) return
        checkForUpdates()
    }

    private companion object {
        const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    }
}
