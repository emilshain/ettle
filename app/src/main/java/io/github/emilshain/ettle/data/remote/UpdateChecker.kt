package io.github.emilshain.ettle.data.remote

import io.github.emilshain.ettle.domain.AppVersion
import io.github.emilshain.ettle.domain.Donations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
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
 * `releases/latest` is GitHub's own "newest non-draft, non-prerelease" answer, which is exactly
 * the thing a released build should be compared against. A 404 means no release has been
 * published yet, and is not an error worth showing.
 */
class UpdateChecker(
    private val callFactory: Call.Factory = TrpcClient.defaultCallFactory,
) {

    suspend fun latest(currentVersion: String): UpdateCheck = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(LATEST_RELEASE)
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

        val release = runCatching {
            Json.parseToJsonElement(body).jsonObject
        }.getOrNull() ?: return@withContext UpdateCheck.Unreachable

        val tag = release["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (tag.isEmpty()) return@withContext UpdateCheck.Unreachable
        if (release["draft"]?.jsonPrimitive?.booleanOrNull == true) {
            return@withContext UpdateCheck.Unreachable
        }

        val version = AppVersion.normalize(tag)
        if (AppVersion.isNewer(tag, currentVersion)) {
            UpdateCheck.Available(
                version = version,
                pageUrl = release["html_url"]?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.startsWith("https://") }
                    ?: Donations.RELEASES_URL,
            )
        } else {
            UpdateCheck.UpToDate(currentVersion)
        }
    }

    private companion object {
        const val LATEST_RELEASE = "https://api.github.com/repos/emilshain/ettle/releases/latest"
    }
}
