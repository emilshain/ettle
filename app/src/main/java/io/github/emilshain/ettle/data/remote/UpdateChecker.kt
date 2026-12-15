package io.github.emilshain.ettle.data.remote

import io.github.emilshain.ettle.domain.AppVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Request

/** What one look at the GitHub releases page found. */
sealed interface UpdateCheck {

    /** A release later than the installed one. [version] is the tag, without its leading `v`. */
    data class Available(val version: String, val pageUrl: String) : UpdateCheck

    /** The installed version is the newest one published. */
    data class UpToDate(val version: String) : UpdateCheck

    /** GitHub knows the repository but has published no release to compare against. */
    data object NoReleases : UpdateCheck

    /** GitHub could not be asked, or answered with something this app does not understand. */
    data object Unreachable : UpdateCheck
}

/**
 * Asks GitHub for the app's newest release.
 *
 * The app ships on F-Droid, which installs and updates it, so this only ever *reads* the release
 * list: a check can say a newer version exists and open its page, and the phone's own installer
 * does the rest. There is no download and no self-install here.
 *
 * The newest version is read from the repository's tags rather than from a GitHub Release, so a
 * version the maintainer has tagged counts even before a release page is written for it. The
 * tags are read as versions, not as strings: `v1.0.0-beta10` is newer than `v1.0.0-beta2`.
 */
class UpdateChecker(
    private val callFactory: Call.Factory = TrpcClient.defaultCallFactory,
) {

    suspend fun latest(currentVersion: String): UpdateCheck = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(TAGS)
            .header("Accept", "application/vnd.github+json")
            // GitHub rejects a request without a user agent.
            .header("User-Agent", "Ettle/$currentVersion")
            .get()
            .build()

        val (status, body) = runCatching {
            callFactory.newCall(request).execute().use { response ->
                response.code to response.body?.string().orEmpty()
            }
        }.getOrElse { return@withContext UpdateCheck.Unreachable }

        if (status == 404) return@withContext UpdateCheck.NoReleases
        if (status !in 200..299) return@withContext UpdateCheck.Unreachable

        val tags = runCatching {
            Json.parseToJsonElement(body).jsonArray
        }.getOrNull() ?: return@withContext UpdateCheck.Unreachable

        // Only a tag that reads as a version counts; the newest of the rest is the release.
        val newest = tags
            .mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.trim() }
            .filter { AppVersion.normalize(it).firstOrNull()?.isDigit() == true }
            .maxWithOrNull { a, b -> AppVersion.compare(a, b) }
            ?: return@withContext UpdateCheck.NoReleases

        val version = AppVersion.normalize(newest)
        if (AppVersion.isNewer(newest, currentVersion)) {
            UpdateCheck.Available(version = version, pageUrl = "$RELEASE_PAGES/$newest")
        } else {
            UpdateCheck.UpToDate(currentVersion)
        }
    }

    private companion object {
        const val TAGS = "https://api.github.com/repos/emilshain/ettle/tags?per_page=100"
        const val RELEASE_PAGES = "https://github.com/emilshain/ettle/releases/tag"
    }
}
