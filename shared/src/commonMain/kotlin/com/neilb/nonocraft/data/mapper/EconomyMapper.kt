package com.neilb.nonocraft.data.mapper

import com.neilb.nonocraft.data.remote.dto.CompletionDto
import com.neilb.nonocraft.data.remote.dto.FailResultDto
import com.neilb.nonocraft.data.remote.dto.HintDto
import com.neilb.nonocraft.data.remote.dto.SessionDto
import com.neilb.nonocraft.data.remote.dto.WalletDto
import com.neilb.nonocraft.domain.model.FailResult
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.HintResult
import com.neilb.nonocraft.domain.model.PlaySession
import com.neilb.nonocraft.domain.model.SessionResult
import com.neilb.nonocraft.domain.model.Wallet
import kotlin.time.Instant

private fun parseMillis(iso: String?): Long? = iso?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }

/**
 * Converts server times to the device clock: `nextCrystalAt` is shifted by the difference between
 * the device's [nowMillis] and the server's `serverTime`, so a wrong device clock can't skew the timer.
 */
fun WalletDto.toDomain(nowMillis: Long): Wallet {
    val offset = parseMillis(serverTime)?.let { nowMillis - it } ?: 0L
    return Wallet(
        crystals = crystals,
        crystalCap = crystalCap,
        unlimitedCrystals = unlimitedCrystals,
        nextCrystalAtMillis = parseMillis(nextCrystalAt)?.plus(offset),
        refillSeconds = crystalRefillSeconds,
        hints = hints,
        unlimitedHints = unlimitedHints,
        freeHintCap = freeHintCap,
        streakFreezes = streakFreezes,
        streakFreezeCap = streakFreezeCap,
        streakCount = streakCount,
        isPro = isPro,
        rewardedAdsLeft = rewardedAds.remainingToday,
    )
}

fun SessionDto.toDomain(): PlaySession = PlaySession(
    id = sessionId,
    mode = GameMode.fromApi(mode),
    hearts = hearts,
    heartsTotal = heartsTotal,
    revivesUsed = revivesUsed,
    revivesAllowed = revivesAllowed,
    reviveNeedsAd = reviveNeedsAd,
    hintsAllowed = hintsAllowed,
    isPro = isPro,
    puzzleId = puzzleId,
    isActive = status == "active",
)

fun CompletionDto.toDomain(): SessionResult = SessionResult(
    rating = rating,
    bestRating = bestRating,
    isNewBest = isNewBest,
    starsEarned = starsEarned,
    totalStars = totalStars,
    streakCount = daily?.streakCount,
    freezeEarned = daily?.freezeEarned ?: false,
    campaign = campaign?.toDomain(),
)

fun FailResultDto.toDomain(nowMillis: Long): FailResult = FailResult(crystalsLost, wallet?.toDomain(nowMillis))

fun HintDto.toDomain(): HintResult = HintResult(row, col, value, hintsLeft, unlimitedHints)

/**
 * The app's board (0 empty, -1 crossed or a marked mistake, > 0 filled) in the server's hint
 * encoding (-1 unknown, 0 crossed, > 0 filled).
 */
fun List<List<Int>>.toHintBoard(): List<List<Int>> = map { row ->
    row.map { v ->
        when {
            v == 0 -> -1
            v < 0 -> 0
            else -> v
        }
    }
}
