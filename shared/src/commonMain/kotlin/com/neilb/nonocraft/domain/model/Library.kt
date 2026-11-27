package com.neilb.nonocraft.domain.model

/** Library tile counts from the server; drafts and downloads are local. */
data class LibraryCounts(
    val liked: Int,
    val solved: Int,
    val shared: Int,
    val dailies: Int,
)

/** The server-backed Library lists. */
enum class LibraryList { LIKED, SOLVED, SHARED }

/** One page of a Library list; [hasMore] says whether another page follows. */
data class LibraryPage(
    val puzzles: List<Puzzle>,
    val hasMore: Boolean,
)
