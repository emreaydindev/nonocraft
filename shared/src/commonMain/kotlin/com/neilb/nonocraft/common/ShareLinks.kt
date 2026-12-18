package com.neilb.nonocraft.common

/**
 * Share links (D§13): the web page `https://nonocraft.emreaydin.dev/p/{id}` (a universal / App Link
 * that opens the app when it is installed) and the app's own `nonocraft://p/{id}` scheme.
 */
object ShareLinks {
    const val WEB_HOST = "nonocraft.emreaydin.dev"
    const val APP_SCHEME = "nonocraft"

    private val puzzleLink = Regex(
        """^(?:https?://(?:www\.)?nonocraft\.emreaydin\.dev/p/|nonocraft://p/)([A-Za-z0-9-]{1,64})/?(?:[?#].*)?$""",
        RegexOption.IGNORE_CASE,
    )

    fun puzzleUrl(puzzleId: String): String = "https://$WEB_HOST/p/$puzzleId"

    /** The puzzle id in a share link, or null when [url] is not one. */
    fun puzzleIdFrom(url: String): String? = puzzleLink.find(url.trim())?.groupValues?.get(1)
}
