package com.neilb.nonocraft.presentation.screens.dashboard.account

import kotlinx.coroutines.flow.takeWhile
import com.neilb.nonocraft.data.session.ReloadSignal
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.domain.use_case.profile.GetAvatar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Your own numbers from `GET /users/me`. */
data class AccountStats(
    val puzzles: Int = 0,
    val likes: Int = 0,
    val followers: Int = 0,
    val following: Int = 0,
    val solved: Int = 0,
)

data class AccountUiState(
    val isGuest: Boolean = false,
    /** Signed-in user id: the follow lists and the public profile open with it. */
    val userId: String? = null,
    val username: String = "",
    /** The user's own bio; null shows the UI's localized placeholder. */
    val bio: String? = null,
    /** The avatar puzzle drawn as pixels; null shows the initial. */
    val avatar: Avatar? = null,
    /** Active Pro entitlement: the banner reads "You're Pro" instead of the upsell. */
    val isPro: Boolean = false,
    val stats: AccountStats? = null,
    /** 1–3: place in last week's leaderboard top 3, worn this week (D§9). */
    val weeklyBadge: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModel(
    private val tokenManager: TokenManager,
    private val sessionManager: SessionManager,
    observeEntitlement: ObserveEntitlement,
    getAvatar: GetAvatar,
    reload: ReloadSignal = ReloadSignal(),
) : ViewModel() {

    private val avatar = sessionManager.userProfile
        .map { it?.avatarPuzzleId }
        .distinctUntilChanged()
        .flatMapLatest { puzzleId ->
            if (puzzleId == null) flowOf<Avatar?>(null) else flow<Avatar?> {
                // Tried again after a failed load (offline launch) whenever the connection is back.
                var loaded = (getAvatar(puzzleId) as? Resource.Success)?.data
                emit(loaded)
                if (loaded == null) reload.events.takeWhile { loaded == null }.collect {
                    loaded = (getAvatar(puzzleId) as? Resource.Success)?.data
                    emit(loaded)
                }
            }
        }

    val uiState: StateFlow<AccountUiState> = combine(sessionManager.userProfile, observeEntitlement.isPro, avatar) { profile, isPro, avatar ->
            // A silent guest account (D§12) still shows the guest card with the link-account prompt.
            if (profile != null && !profile.isAnonymous) {
                AccountUiState(
                    isGuest = false,
                    userId = profile.id,
                    username = "@${profile.username}",
                    bio = profile.bio?.takeIf { it.isNotBlank() },
                    avatar = avatar,
                    isPro = isPro,
                    weeklyBadge = profile.weeklyBadge,
                    stats = AccountStats(
                        puzzles = profile.postsCount,
                        likes = profile.likesCount,
                        followers = profile.followersCount,
                        following = profile.followingCount,
                        solved = profile.solvedPuzzles,
                    ),
                )
            } else {
                AccountUiState(isGuest = tokenManager.isGuest, isPro = isPro)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AccountUiState(isGuest = tokenManager.isGuest)
        )

    /** The Account tab came on screen: fetch fresh stats (follows and likes elsewhere change them). */
    fun refresh() {
        viewModelScope.launch { reloadAll() }
    }

    /** Returns when the stats are there (pull to refresh). */
    suspend fun reloadAll() {
        if (tokenManager.isLoggedIn) sessionManager.refreshProfile()
    }
}
