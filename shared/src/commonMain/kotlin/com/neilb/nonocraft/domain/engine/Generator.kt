package com.neilb.nonocraft.domain.engine

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Shape families of the offline generator (DECISIONS §6). */
enum class ShapeFamily { NOISE, SYMMETRY, WAVES, GEOMETRY }

data class GeneratedShape(val family: ShapeFamily, val grid: List<List<Int>>)

/**
 * Offline random puzzles from procedural shapes (noise, symmetry, sine waves, geometry), repaired
 * until line logic alone solves them.
 *
 * Line-by-line port of the backend's `src/shared/procedural.ts` (fallback dailies): same PRNG
 * (mulberry32), same order of random draws, and only + - * / floor sqrt abs (sine is a polynomial),
 * so a seed gives the same board on both sides. Change both together; `GeneratorTest` and the
 * backend's `test/procedural.test.ts` pin the same fixtures.
 */
object Generator {
    private const val PI = 3.141592653589793
    private const val TAU = 6.283185307179586
    private const val HALF_PI = 1.5707963267948966
    private const val SQRT_HALF = 0.7071067811865476
    private const val MIN_FILL = 0.25
    private const val MAX_FILL = 0.75

    /** Random board for "Play random"; the family comes from the seed. */
    fun generate(size: Int, seed: Long, maxAttempts: Int = 40): List<List<Int>> =
        generateShape(size, (seed xor (seed ushr 32)).toInt(), null, maxAttempts).grid

    fun generateShape(size: Int, seed: Int, family: ShapeFamily? = null, maxAttempts: Int = 40): GeneratedShape {
        val rand = Mulberry32(seed)
        val families = ShapeFamily.entries
        val picked = family ?: families[(rand.next() * families.size).toInt()]
        val strictFlips = maxOf(3, (size * size * 0.08).roundToInt())
        for (attempt in 0 until maxAttempts) {
            val grid = fitToBoard(drawShape(picked, size, rand))
            bridgeEmptyLines(grid)
            val fill = fillRatio(grid)
            if (fill < MIN_FILL || fill > MAX_FILL) continue
            val budget = if (attempt * 2 < maxAttempts) strictFlips else size * size
            for (flips in 0..budget) {
                val p = Nonogram("gen", "", grid.map { it.toList() })
                val res = LineSolver.solveGrid(p.rowClues, p.colClues)
                if (res.solved) {
                    val after = fillRatio(grid)
                    if (after >= MIN_FILL && after <= MAX_FILL && hasNoEmptyLines(grid)) return GeneratedShape(picked, grid.map { it.toList() })
                    break
                }
                if (flips == budget) break
                val unknown = ArrayList<Pair<Int, Int>>()
                res.grid.forEachIndexed { r, row -> row.forEachIndexed { c, v -> if (v == LineSolver.UNKNOWN) unknown += r to c } }
                val (r, c) = unknown[(rand.next() * unknown.size).toInt()]
                grid[r][c] = if (grid[r][c] > 0) 0 else 1
            }
        }
        error("generation failed")
    }

    /** FNV-1a over UTF-16 units, as the backend's `seedFrom`. */
    fun seedFrom(text: String): Int {
        var h = -2128831035 // 2166136261
        for (ch in text) h = (h xor ch.code) * 16777619
        return h
    }

    /** sin(x) from a fixed polynomial, so the app and the backend get bit-identical values. */
    fun sine(x: Double): Double {
        var y = x - TAU * floor(x / TAU + 0.5)
        if (y > HALF_PI) y = PI - y else if (y < -HALF_PI) y = -PI - y
        val y2 = y * y
        return y * (1 + y2 * (-1.0 / 6 + y2 * (1.0 / 120 + y2 * (-1.0 / 5040 + y2 * (1.0 / 362880 + y2 * (-1.0 / 39916800))))))
    }

    internal class Mulberry32(seed: Int) {
        private var a = seed
        fun next(): Double {
            a += 0x6d2b79f5
            var t = a
            t = (t xor (t ushr 15)) * (t or 1)
            t = t xor (t + (t xor (t ushr 7)) * (t or 61))
            return ((t xor (t ushr 14)).toLong() and 0xffffffffL).toDouble() / 4294967296.0
        }
    }

    private fun drawShape(family: ShapeFamily, size: Int, rand: Mulberry32): Array<IntArray> = when (family) {
        ShapeFamily.NOISE -> noiseShape(size, rand)
        ShapeFamily.SYMMETRY -> symmetryShape(size, rand)
        ShapeFamily.WAVES -> wavesShape(size, rand)
        ShapeFamily.GEOMETRY -> geometryShape(size, rand)
    }

    private fun fillRatio(grid: Array<IntArray>): Double = grid.sumOf { it.sum() }.toDouble() / (grid.size * grid.size)

    /** Every row and every column has at least one filled cell (DECISIONS §4: no empty lines). */
    private fun hasNoEmptyLines(grid: Array<IntArray>): Boolean =
        grid.all { row -> row.any { it > 0 } } && grid.indices.all { c -> grid.any { it[c] > 0 } }

    /** Stretches the drawing to the edges of the board, so it leaves no empty border (nearest cell). */
    private fun fitToBoard(grid: Array<IntArray>): Array<IntArray> {
        val size = grid.size
        var top = size
        var bottom = -1
        var left = size
        var right = -1
        for (r in 0 until size) for (c in 0 until size) if (grid[r][c] > 0) {
            if (r < top) top = r
            if (r > bottom) bottom = r
            if (c < left) left = c
            if (c > right) right = c
        }
        if (bottom < 0) return grid
        val h = bottom - top + 1
        val w = right - left + 1
        return Array(size) { r ->
            IntArray(size) { c -> grid[top + floor(((r + 0.5) * h) / size).toInt()][left + floor(((c + 0.5) * w) / size).toInt()] }
        }
    }

    /** Gives each empty line inside the drawing one cell: next to the first filled cell of the line before it. */
    private fun bridgeEmptyLines(grid: Array<IntArray>) {
        val size = grid.size
        for (r in 1 until size) if (grid[r].none { it > 0 }) grid[r][maxOf(0, grid[r - 1].indexOfFirst { it > 0 })] = 1
        for (c in 1 until size) {
            if (grid.any { it[c] > 0 }) continue
            grid[maxOf(0, grid.indexOfFirst { it[c - 1] > 0 })][c] = 1
        }
    }

    /** Smooth value noise on a `cells`×`cells` lattice, sampled at x, y in [0, 1]. */
    private fun valueNoise(rand: Mulberry32, cells: Int): (Double, Double) -> Double {
        val n = cells + 1
        val lattice = DoubleArray(n * n) { rand.next() }
        return { x, y ->
            val fx = x * cells
            val fy = y * cells
            var ix = floor(fx).toInt()
            var iy = floor(fy).toInt()
            if (ix > cells - 1) ix = cells - 1
            if (iy > cells - 1) iy = cells - 1
            var tx = fx - ix
            var ty = fy - iy
            tx = tx * tx * (3 - 2 * tx)
            ty = ty * ty * (3 - 2 * ty)
            val a = lattice[iy * n + ix]
            val b = lattice[iy * n + ix + 1]
            val c = lattice[(iy + 1) * n + ix]
            val d = lattice[(iy + 1) * n + ix + 1]
            val top = a + (b - a) * tx
            val bottom = c + (d - c) * tx
            top + (bottom - top) * ty
        }
    }

    /** Fills the `density` share of cells with the highest field values. */
    private fun threshold(size: Int, density: Double, field: (Double, Double) -> Double): Array<IntArray> {
        val values = Array(size) { DoubleArray(size) }
        val flat = DoubleArray(size * size)
        for (r in 0 until size) for (c in 0 until size) {
            val u = ((c + 0.5) / size) * 2 - 1
            val v = ((r + 0.5) / size) * 2 - 1
            val f = field(u, v)
            values[r][c] = f
            flat[r * size + c] = f
        }
        flat.sort()
        var k = floor(size * size * (1 - density)).toInt()
        if (k > flat.size - 1) k = flat.size - 1
        val cut = flat[k]
        return Array(size) { r -> IntArray(size) { c -> if (values[r][c] >= cut) 1 else 0 } }
    }

    /** Highest wave frequency (periods across the board) that still leaves bands about two cells wide. */
    private fun maxPeriods(size: Int): Double {
        val k = size / 4.0
        return if (k < 1) 1.0 else if (k > 3.5) 3.5 else k
    }

    /** Clouds and islands: two octaves of value noise, often pulled towards the centre. */
    private fun noiseShape(size: Int, rand: Mulberry32): Array<IntArray> {
        val cells = 2 + (rand.next() * 2).toInt()
        val n1 = valueNoise(rand, cells)
        val n2 = valueNoise(rand, cells * 2)
        val island = rand.next() < 0.6
        val mirror = rand.next() < 0.4
        val density = 0.45 + rand.next() * 0.15
        return threshold(size, density) { u, v ->
            var x = (u + 1) / 2
            val y = (v + 1) / 2
            if (mirror) x = 0.5 - abs(x - 0.5)
            val falloff = if (island) 0.9 * (u * u + v * v) else 0.0
            n1(x, y) + 0.5 * n2(x, y) - falloff
        }
    }

    /** Mandalas and emblems: noise folded across both axes, into eight slices, or turned four ways. */
    private fun symmetryShape(size: Int, rand: Mulberry32): Array<IntArray> {
        val mode = (rand.next() * 3).toInt()
        val cells = 3 + (rand.next() * 2).toInt()
        val n1 = valueNoise(rand, cells)
        val n2 = valueNoise(rand, cells * 2)
        val density = 0.45 + rand.next() * 0.15
        return threshold(size, density) { u, v ->
            var a: Double
            var b: Double
            when (mode) {
                0 -> {
                    a = abs(u)
                    b = abs(v)
                }
                1 -> {
                    val au = abs(u)
                    val av = abs(v)
                    a = if (au > av) au else av
                    b = if (au > av) av else au
                }
                else -> {
                    // Quarter turns until the point lies in the u > 0, v >= 0 quadrant.
                    a = u
                    b = v
                    var i = 0
                    while (i < 4 && !(a > 0 && b >= 0)) {
                        val t = a
                        a = b
                        b = -t
                        i++
                    }
                    if (a < 0) a = -a
                    if (b < 0) b = -b
                }
            }
            n1(a, b) + 0.5 * n2(a, b) - 0.4 * (u * u + v * v)
        }
    }

    /** Wavy stripes, interference blobs or ripples from sine waves. */
    private fun wavesShape(size: Int, rand: Mulberry32): Array<IntArray> {
        val mode = (rand.next() * 3).toInt()
        val kMax = maxPeriods(size)
        val density = 0.42 + rand.next() * 0.16
        val p = rand.next() * TAU
        val q = rand.next() * TAU
        if (mode == 0) {
            val dir = (rand.next() * 3).toInt()
            val k = 1 + rand.next() * (kMax - 1)
            val amp = 0.15 + rand.next() * 0.3
            val w = 1 + rand.next() * 2
            return threshold(size, density) { u, v ->
                val t = if (dir == 0) v else if (dir == 1) u else (u + v) * SQRT_HALF
                val s = if (dir == 0) u else if (dir == 1) v else (u - v) * SQRT_HALF
                sine(PI * k * (t + amp * sine(PI * w * s + p)) + q)
            }
        }
        if (mode == 1) {
            val a = 0.5 + rand.next() * (kMax - 0.5)
            val b = 0.5 + rand.next() * (kMax - 0.5)
            return threshold(size, density) { u, v -> sine(PI * a * u + p) + sine(PI * b * v + q) }
        }
        val cx = (rand.next() - 0.5) * 0.8
        val cy = (rand.next() - 0.5) * 0.8
        val k = 1 + rand.next() * (kMax - 1)
        return threshold(size, density) { u, v ->
            val du = u - cx
            val dv = v - cy
            val r = sqrt(du * du + dv * dv)
            sine(PI * k * r + p) - 0.3 * r
        }
    }

    private enum class Primitive { CIRCLE, RING, DIAMOND, SQUARE, FRAME, PLUS, HEART, STAR, TRIANGLE, MOON }

    /** Whether local point (x, y) lies inside the primitive (unit size; y grows downwards). */
    private fun inside(kind: Primitive, x: Double, y: Double, band: Double): Boolean {
        val r2 = x * x + y * y
        val ax = abs(x)
        val ay = abs(y)
        return when (kind) {
            Primitive.CIRCLE -> r2 <= 1
            Primitive.RING -> {
                val inner = 1 - band
                r2 <= 1 && (inner <= 0 || r2 >= inner * inner)
            }
            Primitive.DIAMOND -> ax + ay <= 1
            Primitive.SQUARE -> ax <= 0.8 && ay <= 0.8
            Primitive.FRAME -> {
                val m = if (ax > ay) ax else ay
                m <= 0.8 && m >= 0.8 - band
            }
            Primitive.PLUS -> (ax <= 0.33 && ay <= 1) || (ay <= 0.33 && ax <= 1)
            Primitive.HEART -> {
                val hx = x * 1.15
                val hy = -y * 1.15 + 0.12
                val s = hx * hx + hy * hy - 1
                s * s * s - hx * hx * hy * hy * hy <= 0
            }
            Primitive.STAR -> {
                if (r2 == 0.0) return true
                val r = sqrt(r2)
                val c = -y / r
                val c2 = c * c
                val cos5 = c * (16 * c2 * c2 - 20 * c2 + 5)
                r <= 0.62 + 0.38 * cos5
            }
            Primitive.TRIANGLE -> y <= 0.75 && y >= -0.9 && ax <= (y + 0.9) / 1.65
            Primitive.MOON -> {
                val mx = x - 0.45
                val my = y + 0.15
                r2 <= 1 && mx * mx + my * my > 0.49
            }
        }
    }

    /** Circles, hearts, stars, frames and friends, alone or two combined (union or cut-out). */
    private fun geometryShape(size: Int, rand: Mulberry32): Array<IntArray> {
        val count = if (rand.next() < 0.55) 1 else 2
        val grid = Array(size) { IntArray(size) }
        val kinds = Primitive.entries
        for (i in 0 until count) {
            val kind = kinds[(rand.next() * kinds.size).toInt()]
            val spread = if (i == 0) (if (count == 1) 0.2 else 0.4) else 1.0
            val cx = (rand.next() - 0.5) * spread
            val cy = (rand.next() - 0.5) * spread
            val radius = if (i == 0) 0.7 + rand.next() * 0.25 else 0.3 + rand.next() * 0.3
            val xor = i > 0 && rand.next() < 0.5
            // About 1.5 cells, in the primitive's own units.
            val band = 3 / (size * radius)
            for (r in 0 until size) for (c in 0 until size) {
                val u = ((c + 0.5) / size) * 2 - 1
                val v = ((r + 0.5) / size) * 2 - 1
                if (!inside(kind, (u - cx) / radius, (v - cy) / radius, band)) continue
                grid[r][c] = if (xor) 1 - grid[r][c] else 1
            }
        }
        return grid
    }
}
