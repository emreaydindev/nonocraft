package com.neilb.nonocraft.domain.engine

/** Drawing tools of the crafting editor. */
enum class EditorTool {
    Pen, Eraser, Fill,
    /** Paints (or clears) the whole row under the finger. */
    Row,
    /** Paints (or clears) the whole column under the finger. */
    Column,
}

/** Mirror drawing: every stroke is repeated across the vertical axis, the horizontal axis, or both. */
enum class MirrorMode { Off, Horizontal, Vertical, Both }

/** Result of the live solvability check. */
data class EditorCheck(
    val status: Status,
    /** Cells line logic can't decide (`r * size + c`); empty when solvable. */
    val unresolved: Set<Int> = emptySet(),
    val filledCount: Int = 0,
    /** Rows and columns (0-based) without a filled cell; a puzzle needs at least one in each. */
    val emptyRows: Set<Int> = emptySet(),
    val emptyCols: Set<Int> = emptySet(),
) {
    enum class Status { Empty, EmptyLines, Solvable, Ambiguous }
    val emptyLineCount: Int get() = emptyRows.size + emptyCols.size
    val isSolvable: Boolean get() = status == Status.Solvable
}

/**
 * Pure board operations for the crafting editor. Boards are square `size × size` lists of
 * 0 (empty) or a 1-based palette index; every operation returns a new board.
 */
object PuzzleEditor {
    val MONO_PALETTE = listOf("#FFFFFF", "#000000")

    /** Background plus eight colours that stay apart in both themes and for common colour blindness pairs. */
    val COLOR_PALETTE = listOf(
        "#FFFFFF", "#111827", "#EF4444", "#F97316", "#FACC15", "#22C55E", "#06B6D4", "#3B82F6", "#A855F7",
    )

    /** Colours a drawing may have, besides the background. */
    const val MAX_COLORS = 12

    /** "#3b82f6" → "#3B82F6"; null when it isn't a colour. */
    fun normalizedColor(hex: String): String? = hex.trim().uppercase().takeIf { it.matches(Regex("#[0-9A-F]{6}")) }

    /** The palette without colour [index]; its cells become empty and the later colours move up. */
    fun removeColor(cells: List<List<Int>>, palette: List<String>, index: Int): Pair<List<List<Int>>, List<String>> =
        cells.map { row -> row.map { v -> if (v == index) 0 else if (v > index) v - 1 else v } } to palette.filterIndexed { i, _ -> i != index }

    fun empty(size: Int): List<List<Int>> = List(size) { List(size) { 0 } }

    /** Keeps the top-left overlap; new cells are empty. */
    fun resize(cells: List<List<Int>>, size: Int): List<List<Int>> =
        List(size) { r -> List(size) { c -> cells.getOrNull(r)?.getOrNull(c) ?: 0 } }

    /** Every filled cell becomes colour 1 (mono). */
    fun toMono(cells: List<List<Int>>): List<List<Int>> = cells.map { row -> row.map { if (it > 0) 1 else 0 } }

    /** The cell and its mirror images under [mirror]. */
    fun mirrored(size: Int, r: Int, c: Int, mirror: MirrorMode): Set<Pair<Int, Int>> {
        val out = linkedSetOf(r to c)
        val mr = size - 1 - r
        val mc = size - 1 - c
        when (mirror) {
            MirrorMode.Off -> Unit
            MirrorMode.Horizontal -> out += r to mc
            MirrorMode.Vertical -> out += mr to c
            MirrorMode.Both -> { out += r to mc; out += mr to c; out += mr to mc }
        }
        return out
    }

    fun paint(cells: List<List<Int>>, r: Int, c: Int, value: Int, mirror: MirrorMode = MirrorMode.Off): List<List<Int>> {
        val size = cells.size
        if (r !in 0 until size || c !in 0 until size) return cells
        val targets = mirrored(size, r, c, mirror)
        if (targets.all { (tr, tc) -> cells[tr][tc] == value }) return cells
        return cells.mapIndexed { y, row -> row.mapIndexed { x, v -> if ((y to x) in targets) value else v } }
    }

    /** Sets a whole row ([isRow]) or column, and its mirror image, to [value]. */
    fun paintLine(cells: List<List<Int>>, r: Int, c: Int, isRow: Boolean, value: Int, mirror: MirrorMode = MirrorMode.Off): List<List<Int>> {
        val size = cells.size
        if (r !in 0 until size || c !in 0 until size) return cells
        val lines = mirrored(size, r, c, mirror).mapTo(mutableSetOf()) { (y, x) -> if (isRow) y else x }
        return cells.mapIndexed { y, row -> row.mapIndexed { x, v -> if ((if (isRow) y else x) in lines) value else v } }
    }

    /** Flood fill (4-neighbour) of the region under each mirrored seed with [value]. */
    fun fill(cells: List<List<Int>>, r: Int, c: Int, value: Int, mirror: MirrorMode = MirrorMode.Off): List<List<Int>> {
        val size = cells.size
        if (r !in 0 until size || c !in 0 until size) return cells
        val g = cells.map { it.toIntArray() }.toTypedArray()
        for ((sr, sc) in mirrored(size, r, c, mirror)) {
            val from = g[sr][sc]
            if (from == value) continue
            val stack = ArrayDeque<Int>().apply { addLast(sr * size + sc) }
            while (stack.isNotEmpty()) {
                val p = stack.removeLast()
                val y = p / size
                val x = p % size
                if (g[y][x] != from) continue
                g[y][x] = value
                if (y > 0) stack.addLast(p - size)
                if (y < size - 1) stack.addLast(p + size)
                if (x > 0) stack.addLast(p - 1)
                if (x < size - 1) stack.addLast(p + 1)
            }
        }
        return g.map { it.toList() }
    }

    /** Line-logic check: solvable means a player can finish without guessing (and the answer is unique). */
    fun check(cells: List<List<Int>>): EditorCheck {
        val filled = cells.sumOf { row -> row.count { it > 0 } }
        if (filled == 0) return EditorCheck(EditorCheck.Status.Empty)
        val emptyRows = cells.indices.filterTo(mutableSetOf()) { r -> cells[r].none { it > 0 } }
        val emptyCols = cells.indices.filterTo(mutableSetOf()) { c -> cells.none { it[c] > 0 } }
        if (emptyRows.isNotEmpty() || emptyCols.isNotEmpty()) {
            return EditorCheck(EditorCheck.Status.EmptyLines, filledCount = filled, emptyRows = emptyRows, emptyCols = emptyCols)
        }
        val p = Nonogram("craft", "", cells)
        val result = LineSolver.solveGrid(p.rowClues, p.colClues)
        if (result.solved) return EditorCheck(EditorCheck.Status.Solvable, filledCount = filled)
        val size = cells.size
        val unresolved = buildSet {
            for (r in 0 until p.rows) for (c in 0 until p.cols) if (result.grid[r][c] == LineSolver.UNKNOWN) add(r * size + c)
        }
        return EditorCheck(EditorCheck.Status.Ambiguous, unresolved, filled)
    }
}
