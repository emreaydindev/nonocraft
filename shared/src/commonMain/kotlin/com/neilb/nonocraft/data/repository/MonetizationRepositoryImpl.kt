package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.AppScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.model.ProductKind
import com.neilb.nonocraft.domain.model.PurchaseOutcome
import com.neilb.nonocraft.domain.model.PurchaseResult
import com.neilb.nonocraft.domain.model.StoreProduct
import com.neilb.nonocraft.domain.platform.StoreBilling
import com.neilb.nonocraft.domain.platform.StoreFailure
import com.neilb.nonocraft.domain.platform.StorePurchaseResult
import com.neilb.nonocraft.domain.repository.EconomyRepository
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

class MonetizationRepositoryImpl(
    private val billing: StoreBilling,
    private val economy: EconomyRepository,
    sessionManager: SessionManager,
    appScope: AppScope,
    /** How long a purchase waits for the server to see it, and how often it looks. */
    private val serverWait: Duration = 10_000.milliseconds,
    private val serverPoll: Duration = 1_500.milliseconds,
) : MonetizationRepository {

    private val _entitlement = MutableStateFlow(Entitlement())
    override val entitlement: StateFlow<Entitlement> = _entitlement.asStateFlow()

    override val isPro: StateFlow<Boolean> = combine(_entitlement, economy.wallet) { e, w -> e.isPro || w?.isPro == true }
        .stateIn(appScope.scope, SharingStarted.Eagerly, false)

    /**
     * True once the store has answered for the signed-in user. iOS reports the anonymous store user
     * first, so only answers after [identify] count.
     */
    private val storeAnswered = MutableStateFlow(false)
    private var identifiedUser: String? = null

    // Pro is known when either side says Pro, or both the store and the server have answered.
    override val isProKnown: StateFlow<Boolean> = combine(_entitlement, economy.wallet, storeAnswered) { e, w, answered ->
        e.isPro || w?.isPro == true || (answered && w != null)
    }
        .stateIn(appScope.scope, SharingStarted.Eagerly, false)

    init {
        billing.setEntitlementListener {
            _entitlement.value = it
            if (identifiedUser != null) storeAnswered.value = true
        }
        // RevenueCat app user id = our user id; null (logged out / guest) means anonymous.
        sessionManager.userProfile.map { it?.id }.distinctUntilChanged()
            .onEach { identify(it) }
            .launchIn(appScope.scope)
    }

    override fun identify(userId: String?) {
        if (userId != identifiedUser) storeAnswered.value = false
        identifiedUser = userId
        billing.identify(userId)
    }

    override suspend fun products(): Resource<List<StoreProduct>> {
        val result = suspendCancellableCoroutine { cont -> billing.fetchProducts { if (cont.isActive) cont.resume(it) } }
        result.failure?.let { return Resource.Error(it.toErrorCode()) }
        val known = result.products.filter { it.kind != null }
        return if (known.isEmpty()) Resource.Error(ErrorCode.PRODUCT_UNAVAILABLE) else Resource.Success(known)
    }

    override suspend fun purchase(productId: String): Resource<PurchaseResult> {
        val kind = ProductKind.fromProductId(productId)
        val hintsBefore = economy.wallet.value?.hints
        val result = suspendCancellableCoroutine { cont -> billing.purchase(productId) { if (cont.isActive) cont.resume(it) } }
        return finish(result, kind) { isServerUpToDate(kind, hintsBefore) }
    }

    override suspend fun restore(): Resource<PurchaseResult> {
        val result = suspendCancellableCoroutine { cont -> billing.restore { if (cont.isActive) cont.resume(it) } }
        return finish(result, null) { !(result.entitlement?.isPro ?: false) || economy.wallet.value?.isPro == true }
    }

    private suspend fun finish(result: StorePurchaseResult, kind: ProductKind?, serverCaughtUp: () -> Boolean): Resource<PurchaseResult> {
        result.entitlement?.let { _entitlement.value = it }
        if (result.cancelled) return Resource.Success(PurchaseResult(PurchaseOutcome.CANCELLED, kind, _entitlement.value))
        if (result.pending) return Resource.Success(PurchaseResult(PurchaseOutcome.PENDING, kind, _entitlement.value))
        result.failure?.let { return Resource.Error(it.toErrorCode()) }
        val confirmed = waitForServer(serverCaughtUp)
        return Resource.Success(PurchaseResult(PurchaseOutcome.PURCHASED, kind, _entitlement.value, serverConfirmed = confirmed))
    }

    private fun isServerUpToDate(kind: ProductKind?, hintsBefore: Int?): Boolean {
        val wallet = economy.wallet.value ?: return false
        return when {
            kind == null -> true
            kind.isPro -> wallet.isPro
            else -> wallet.unlimitedHints || (hintsBefore != null && wallet.hints >= hintsBefore + kind.hints)
        }
    }

    /** The webhook usually lands within a second or two; the wallet carries Pro and hints. */
    private suspend fun waitForServer(caughtUp: () -> Boolean): Boolean {
        var waited = Duration.ZERO
        while (true) {
            economy.refreshWallet()
            if (caughtUp()) return true
            if (waited >= serverWait) return false
            delay(serverPoll)
            waited += serverPoll
        }
    }

    private fun StoreFailure.toErrorCode(): ErrorCode = when (this) {
        StoreFailure.NETWORK -> ErrorCode.NETWORK
        StoreFailure.NOT_ALLOWED -> ErrorCode.PURCHASE_NOT_ALLOWED
        StoreFailure.UNAVAILABLE -> ErrorCode.STORE_UNAVAILABLE
        StoreFailure.PRODUCT_UNAVAILABLE -> ErrorCode.PRODUCT_UNAVAILABLE
        StoreFailure.ALREADY_OWNED -> ErrorCode.CONFLICT
        StoreFailure.UNKNOWN -> ErrorCode.PURCHASE_FAILED
    }
}
