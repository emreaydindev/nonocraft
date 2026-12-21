package com.neilb.nonocraft.common

/**
 * Share links (D§13): the web page `https://nonocraft.emreaydin.dev/p/{id}` (a universal / App Link
 * that opens the app when it is installed) and the app's own `nonocraft://p/{id}` scheme.
 */
object ShareLinks {
    /** This build's web host ([AppEnvironment.webHost]): staging builds share staging pages. */
    val WEB_HOST: String get() = Constants.environment.webHost
    const val APP_SCHEME = "nonocraft"

    /** Accepts both hosts, so a production link opened in a staging build (or the reverse) still opens. */
    private val puzzleLink = Regex(
        """^(?:https?://(?:www\.|staging\.)?nonocraft\.emreaydin\.dev/p/|nonocraft://p/)([A-Za-z0-9-]{1,64})/?(?:[?#].*)?$""",
        RegexOption.IGNORE_CASE,
    )

    fun puzzleUrl(puzzleId: String): String = "https://$WEB_HOST/p/$puzzleId"

    /** The puzzle id in a share link, or null when [url] is not one. */
    fun puzzleIdFrom(url: String): String? = puzzleLink.find(url.trim())?.groupValues?.get(1)
}
