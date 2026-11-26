package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AdReward
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.domain.model.FailResult
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.HintResult
import com.neilb.nonocraft.domain.model.PlaySession
import com.neilb.nonocraft.domain.model.SessionResult
import com.neilb.nonocraft.domain.model.Wallet
import kotlinx.coroutines.flow.StateFlow

/** Wallet and server play sessions (DECISIONS.md §1, §2). */
interface EconomyRepository {
    /** The last wallet the server sent; every call that returns one updates it. */
    val wallet: StateFlow<Wallet?>

    suspend fun refreshWallet(): Resource<Wallet>
    suspend fun startSession(puzzleId: String, mode: GameMode): Resource<PlaySession>
    /** An earlier session, e.g. the one a resumed draft was played in. */
    suspend fun getSession(sessionId: String): Resource<PlaySession>
    suspend fun complete(sessionId: String, timeSeconds: Long, mistakes: Int): Resource<SessionResult>
    suspend fun fail(sessionId: String, timeSeconds: Long, mistakes: Int): Resource<FailResult>
    suspend fun abandon(sessionId: String): Resource<Unit>
    /** [adRef]: a revive ad the server already verified (free players); null for Pro. */
    suspend fun revive(sessionId: String, adRef: String?): Resource<PlaySession>

    /**
     * Asks the server what the rewarded ad with this [ref] earned. Success(null) means the SSV
     * callback hasn't landed yet; ask again shortly. A daily-cap answer is `ErrorCode.AD_DAILY_CAP`.
     */
    suspend fun claimAd(ref: String, kind: AdRewardKind): Resource<AdReward?>
    suspend fun hint(sessionId: String, board: List<List<Int>>): Resource<HintResult>

    /** Forget the cached wallet (logout). */
    fun clear()
}
