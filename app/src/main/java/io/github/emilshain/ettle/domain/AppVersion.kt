package io.github.emilshain.ettle.domain

/**
 * A version string, as the app and a release tag write it: `1.0.0-beta2`, `v1.2.0`, `2.0.0-rc1`.
 *
 * Compared the way a release list is read rather than the way a string sorts: `1.10.0` is newer
 * than `1.9.0`, and a release candidate is older than the release it leads to. Nothing here
 * validates the shape of a version; an unreadable part sorts as older than a number, so a tag
 * the app does not understand can never claim to be an update.
 */
object AppVersion {

    /** Strips the `v` GitHub tags often carry, so `v1.2.0` and `1.2.0` compare as one version. */
    fun normalize(raw: String): String = raw.trim().removePrefix("v").removePrefix("V")

    /** True when [candidate] is a later version than [current]. */
    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0

    /** Negative when [a] is older, zero when equal, positive when newer. */
    fun compare(a: String, b: String): Int {
        val left = halves(normalize(a))
        val right = halves(normalize(b))
        val core = compareNumbers(left.first, right.first)
        if (core != 0) return core
        // `1.0.0` is newer than `1.0.0-beta2`: a prerelease comes before its release.
        return when {
            left.second.isEmpty() && right.second.isEmpty() -> 0
            left.second.isEmpty() -> 1
            right.second.isEmpty() -> -1
            else -> compareNumbers(left.second, right.second)
        }
    }

    /** The numbers, and the prerelease labels after a hyphen. */
    private fun halves(version: String): Pair<List<String>, List<String>> {
        val hyphen = version.indexOf('-')
        val core = if (hyphen >= 0) version.take(hyphen) else version
        val pre = if (hyphen >= 0) version.substring(hyphen + 1) else ""
        return core.split('.').filter { it.isNotEmpty() } to
            pre.split('.', '-').filter { it.isNotEmpty() }
    }

    private fun compareNumbers(a: List<String>, b: List<String>): Int {
        for (index in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrNull(index) ?: "0"
            val right = b.getOrNull(index) ?: "0"
            val leftNumber = left.toLongOrNull()
            val rightNumber = right.toLongOrNull()
            val step = when {
                leftNumber != null && rightNumber != null -> leftNumber.compareTo(rightNumber)
                // A label against a number, as in `1.0.0-alpha` against `1.0.0-1`: the number wins.
                leftNumber != null -> 1
                rightNumber != null -> -1
                else -> compareLabels(left, right)
            }
            if (step != 0) return step
        }
        return 0
    }

    /**
     * A label such as `beta2` against `beta10`: the word first, then the number inside it. A
     * plain string compare puts `beta2` after `beta10`, which would call an older prerelease an
     * update.
     */
    private fun compareLabels(a: String, b: String): Int {
        val (aWord, aNumber) = splitLabel(a)
        val (bWord, bNumber) = splitLabel(b)
        val word = aWord.compareTo(bWord)
        return if (word != 0) word else aNumber.compareTo(bNumber)
    }

    private fun splitLabel(label: String): Pair<String, Long> {
        val digit = label.indexOfFirst { it.isDigit() }
        if (digit < 0) return label.lowercase(java.util.Locale.ROOT) to 0L
        return label.take(digit).lowercase(java.util.Locale.ROOT) to
            (label.substring(digit).toLongOrNull() ?: 0L)
    }
}
