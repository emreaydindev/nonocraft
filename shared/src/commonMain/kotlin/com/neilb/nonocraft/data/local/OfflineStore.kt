package com.neilb.nonocraft.data.local

import com.neilb.nonocraft.data.mapper.inkColours
import com.neilb.nonocraft.domain.model.DownloadedPuzzle
import com.neilb.nonocraft.domain.model.OfflineResult
import com.neilb.nonocraft.domain.model.Puzzle
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Downloaded puzzles and the offline result queue, in their own key-value store (not the token
 * store): one key per puzzle, so adding one doesn't rewrite 250 boards, plus an index and the queue.
 */
class OfflineStore(private val settings: Settings) {
    private val _downloads = MutableStateFlow(readDownloads())
    val downloads: StateFlow<List<DownloadedPuzzle>> = _downloads.asStateFlow()

    private val _queue = MutableStateFlow(readQueue())
    val queue: StateFlow<List<OfflineResult>> = _queue.asStateFlow()

    fun put(puzzle: Puzzle, isAuto: Boolean, nowMillis: Long) = putAll(listOf(puzzle), isAuto, nowMillis)

    fun putAll(puzzles: List<Puzzle>, isAuto: Boolean, nowMillis: Long) {
        if (puzzles.isEmpty()) return
        val ids = puzzles.map { it.id }.toSet()
        puzzles.forEach { settings.putString(puzzleKey(it.id), json.encodeToString(StoredPuzzle.serializer(), StoredPuzzle.of(it))) }
        // A manual download of an auto level keeps it manual (it survives the next refresh).
        val kept = _downloads.value.filter { it.puzzle.id !in ids }
        val added = puzzles.map { p ->
            val wasManual = _downloads.value.any { it.puzzle.id == p.id && !it.isAuto }
            DownloadedPuzzle(p, isAuto = isAuto && !wasManual, downloadedAtMillis = nowMillis)
        }
        writeIndex(added + kept)
    }

    fun remove(ids: Set<String>) {
        if (ids.isEmpty()) return
        ids.forEach { settings.remove(puzzleKey(it)) }
        writeIndex(_downloads.value.filter { it.puzzle.id !in ids })
    }

    fun setQueue(results: List<OfflineResult>) {
        settings.putString(QUEUE_KEY, json.encodeToString(queueSerializer, results))
        _queue.value = results
    }

    private fun writeIndex(list: List<DownloadedPuzzle>) {
        val sorted = list.sortedByDescending { it.downloadedAtMillis }
        val index = sorted.map { IndexEntry(it.puzzle.id, it.isAuto, it.downloadedAtMillis) }
        settings.putString(INDEX_KEY, json.encodeToString(indexSerializer, index))
        _downloads.value = sorted
    }

    private fun readDownloads(): List<DownloadedPuzzle> {
        val index = settings.getStringOrNull(INDEX_KEY)?.let { runCatching { json.decodeFromString(indexSerializer, it) }.getOrNull() }.orEmpty()
        return index.mapNotNull { entry ->
            val stored = settings.getStringOrNull(puzzleKey(entry.id))
                ?.let { runCatching { json.decodeFromString(StoredPuzzle.serializer(), it) }.getOrNull() }
                ?: return@mapNotNull null
            DownloadedPuzzle(stored.toPuzzle(), entry.isAuto, entry.downloadedAtMillis)
        }
    }

    private fun readQueue(): List<OfflineResult> =
        settings.getStringOrNull(QUEUE_KEY)?.let { runCatching { json.decodeFromString(queueSerializer, it) }.getOrNull() }.orEmpty()

    @Serializable
    private data class IndexEntry(val id: String, val isAuto: Boolean, val downloadedAtMillis: Long)

    /** What a game needs to play the puzzle and the list needs to show it. */
    @Serializable
    private data class StoredPuzzle(
        val id: String,
        val title: String,
        val description: String? = null,
        val userId: String = "",
        val username: String? = null,
        val size: Int,
        val paletteHex: List<String>,
        val grid: List<List<Int>>,
        val type: String? = null,
        val difficulty: String? = null,
        val dailyDate: String? = null,
        val createdAt: String? = null,
        val likeCount: Int = 0,
        val commentCount: Int = 0,
        val playCount: Int = 0,
        val titleTr: String? = null,
        val backgroundHex: String? = null,
    ) {
        fun toPuzzle() = Puzzle(
            id = id, title = title, description = description, userId = userId, username = username, size = size,
            // Downloads made before the colours were normalised still hold the background first.
            paletteHex = inkColours(paletteHex, grid), grid = grid, type = type, difficulty = difficulty, isPublic = true,
            likeCount = likeCount, commentCount = commentCount, playCount = playCount, isLiked = false, isCompleted = false,
            createdAt = createdAt, dailyDate = dailyDate, titleTr = titleTr, backgroundHex = backgroundHex,
        )

        companion object {
            fun of(p: Puzzle) = StoredPuzzle(
                p.id, p.title, p.description, p.userId, p.username, p.size, p.paletteHex, p.grid, p.type, p.difficulty,
                p.dailyDate, p.createdAt, p.likeCount, p.commentCount, p.playCount, p.titleTr, p.backgroundHex,
            )
        }
    }

    companion object {
        const val STORE_NAME = "nonocraft_offline"
        private const val INDEX_KEY = "downloads_index"
        private const val QUEUE_KEY = "result_queue"
        private fun puzzleKey(id: String) = "puzzle_$id"
        private val json = Json { ignoreUnknownKeys = true }
        private val indexSerializer = ListSerializer(IndexEntry.serializer())
        private val queueSerializer = ListSerializer(OfflineResult.serializer())
    }
}
