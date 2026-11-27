package com.neilb.nonocraft.domain.model

/** Explore feed tabs (D§10); [path] is the `/feed/<path>` endpoint. */
enum class FeedKind(val path: String) {
    FEATURED("featured"),
    LATEST("latest"),
    FOLLOWING("following"),
    MOST_LIKED("most-liked"),
}

/** How far back a feed tab looks; [apiValue] is the `range` query value. */
enum class FeedRange(val apiValue: String) {
    TODAY("today"),
    WEEK("week"),
    MONTH("month"),
    ALL("all"),
}
