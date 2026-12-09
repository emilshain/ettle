package io.github.emilshain.ettle.domain

import java.net.URLEncoder

/**
 * How somebody can support the app, and which of the two ways suits where they are.
 *
 * The choice between UPI and Ko-fi is a choice of country, and asking for location would be a
 * permission for something the phone already knows: the SIM's country, the network it is
 * registered on, and the language setting all say where the person is, and none of them needs
 * asking. The first two are the stronger hints, so they are read first.
 */
object Donations {

    const val KOFI_URL = "https://ko-fi.com/emilshain"

    const val UPI_ID = "emil-96@nyes"

    const val GITHUB_URL = "https://github.com/emilshain"

    const val SOURCE_URL = "https://github.com/emilshain/ettle"

    const val ISSUES_URL = "https://github.com/emilshain/ettle/issues/new"

    const val RELEASES_URL = "https://github.com/emilshain/ettle/releases/latest"

    /** Where the phone says it is. [Unknown] is a reason to offer both ways, not a guess. */
    enum class Region { India, Elsewhere, Unknown }

    /**
     * The region, from the hints the system gives without a permission.
     *
     * The SIM is the most specific: a phone with an Indian SIM is used by somebody in India,
     * roaming or not. The network it is registered on comes next — a phone without a SIM still
     * has one — and the language's country last, because somebody abroad may keep the language
     * of home. A hint that says nothing (`""`, `"ZZ"`) is not a hint.
     */
    fun region(
        simCountry: String?,
        networkCountry: String?,
        localeCountry: String?,
    ): Region {
        for (hint in listOf(simCountry, networkCountry, localeCountry)) {
            val country = hint?.trim()?.uppercase() ?: continue
            when {
                country == "IN" -> return Region.India
                country.length == 2 && country != "ZZ" -> return Region.Elsewhere
            }
        }
        return Region.Unknown
    }

    /** Whether this region is offered UPI. A region nobody can name gets both. */
    fun offersUpi(region: Region): Boolean = region != Region.Elsewhere

    /** Whether this region is offered Ko-fi. A region nobody can name gets both. */
    fun offersKofi(region: Region): Boolean = region != Region.India

    /**
     * A UPI payment link: what an Indian app opens to send money to [UPI_ID].
     *
     * `upi://pay` is the scheme every UPI app registers, so the chooser offers the ones installed
     * rather than this app guessing at one. The payee's ID is left as written — the `@` is part
     * of it — and the note is percent-encoded so a space cannot break the query.
     */
    fun upiUri(note: String = "Support Ettle"): String {
        // The `Charset` overload only exists from Android 13. Below that it is a NoSuchMethodError,
        // which no `runCatching` can catch and which took the whole app down on the tap. The
        // charset name is the overload every Android has, and it cannot fail for UTF-8.
        val encoded = URLEncoder.encode(note, "UTF-8").replace("+", "%20")
        return "upi://pay?pa=$UPI_ID&pn=Ettle&cu=INR&tn=$encoded"
    }
}
