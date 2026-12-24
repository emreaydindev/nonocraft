package com.neilb.nonocraft.presentation.screens.premium

import com.neilb.nonocraft.data.session.SessionManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.use_case.analytics.TrackEvent
import com.neilb.nonocraft.domain.model.PaywallSource
import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.model.ProductKind
import com.neilb.nonocraft.domain.model.PurchaseOutcome
import com.neilb.nonocraft.domain.model.StoreProduct
import com.neilb.nonocraft.domain.use_case.monetization.GetStoreProducts
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.domain.use_case.monetization.PurchaseProduct
import com.neilb.nonocraft.domain.use_case.monetization.RestorePurchases
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The paywall (D§3): monthly / yearly (highlighted, trial) / lifetime and the hint packs, every
 * price from the store. [error] is set when the products couldn't load (retry with [load]).
 */
data class PremiumUiState(
    val isLoading: Boolean = true,
    val error: ErrorCode? = null,
    val plans: List<StoreProduct> = emptyList(),
    val hintPacks: List<StoreProduct> = emptyList(),
    val selectedProductId: String? = null,
    /** A purchase or restore is running (buttons disabled, spinner). */
    val isProcessing: Boolean = false,
    val isPro: Boolean = false,
    val entitlement: Entitlement = Entitlement(),
) {
    val selectedPlan: StoreProduct? get() = plans.firstOrNull { it.id == selectedProductId }
    val yearly: StoreProduct? get() = plans.firstOrNull { it.kind == ProductKind.PRO_YEARLY }

    /** Yearly vs 12 × monthly, rounded percent ("~48 % off"), from store prices; null when unknown. */
    val yearlySavingsPercent: Int?
        get() {
            val monthly = plans.firstOrNull { it.kind == ProductKind.PRO_MONTHLY }?.priceMicros ?: return null
            val year = yearly?.priceMicros ?: return null
            if (monthly <= 0) return null
            val pct = ((1.0 - year.toDouble() / (monthly * 12.0)) * 100).roundToInt()
            return pct.takeIf { it in 1..99 }
        }
}

sealed interface PremiumUiEvent {
    /** Bought: Pro (plans) or hints (packs). [serverConfirmed] false: perks may take a moment. */
    data class PurchaseSuccess(val kind: ProductKind?, val serverConfirmed: Boolean) : PremiumUiEvent
    data object PurchasePending : PremiumUiEvent
    data object PurchaseCancelled : PremiumUiEvent

    /** [restoredPro] false: nothing to restore on this store account. */
    data class RestoreFinished(val restoredPro: Boolean) : PremiumUiEvent
    data class Failed(val code: ErrorCode) : PremiumUiEvent
}

class PremiumViewModel(
    private val getStoreProducts: GetStoreProducts,
    private val purchaseProduct: PurchaseProduct,
    private val restorePurchases: RestorePurchases,
    private val observeEntitlement: ObserveEntitlement,
    private val sessionManager: SessionManager,
    private val track: TrackEvent = TrackEvent(),
) : ViewModel() {

    private var isOpenReported = false

    /** The Pro page is on screen, opened from [source]; the hint pack sheet of a game doesn't count. */
    fun onOpened(source: PaywallSource) {
        if (isOpenReported) return
        isOpenReported = true
        track(AnalyticsEvent.ProOpened(source))
    }

    private val _state = MutableStateFlow(PremiumUiState())
    val state = _state.asStateFlow()

    private val _uiEvent = MutableSharedFlow<PremiumUiEvent>(extraBufferCapacity = 4)
    val uiEvent = _uiEvent.asSharedFlow()

    init {
        load()
        viewModelScope.launch {
            combine(observeEntitlement(), observeEntitlement.isPro) { e, pro -> e to pro }.collect { (e, pro) ->
                _state.update { it.copy(entitlement = e, isPro = pro) }
            }
        }
    }

    fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = getStoreProducts()) {
                is Resource.Success -> {
                    val products = result.data!!
                    val plans = PLAN_ORDER.mapNotNull { k -> products.firstOrNull { it.kind == k } }
                    val packs = PACK_ORDER.mapNotNull { k -> products.firstOrNull { it.kind == k } }
                    _state.update {
                        it.copy(
                            isLoading = false,
                            plans = plans,
                            hintPacks = packs,
                            // Yearly is the highlighted default (D§3).
                            selectedProductId = it.selectedProductId
                                ?: (plans.firstOrNull { p -> p.kind == ProductKind.PRO_YEARLY } ?: plans.firstOrNull())?.id,
                        )
                    }
                }
                is Resource.Error -> _state.update { it.copy(isLoading = false, error = result.error.code) }
                is Resource.Loading -> Unit
            }
        }
    }

    fun selectPlan(productId: String) {
        _state.update { it.copy(selectedProductId = productId) }
    }

    /** Buys the selected plan, or [productId] (a hint pack) when given. */
    fun purchase(productId: String? = null) {
        val id = productId ?: _state.value.selectedProductId ?: return
        if (_state.value.isProcessing) return
        _state.update { it.copy(isProcessing = true) }
        viewModelScope.launch {
            val result = purchaseProduct(id)
            _state.update { it.copy(isProcessing = false) }
            when (result) {
                is Resource.Success -> {
                    val r = result.data!!
                    _uiEvent.emit(
                        when (r.outcome) {
                            PurchaseOutcome.PURCHASED -> {
                                r.kind?.let { track(AnalyticsEvent.Bought(it)) }
                                // D§12: a guest's Pro lives on a guest account; offer to link one afterwards.
                                if (r.kind?.isPro == true) sessionManager.requestLinkAccountPrompt()
                                PremiumUiEvent.PurchaseSuccess(r.kind, r.serverConfirmed)
                            }
                            PurchaseOutcome.PENDING -> PremiumUiEvent.PurchasePending
                            PurchaseOutcome.CANCELLED -> PremiumUiEvent.PurchaseCancelled
                        }
                    )
                }
                is Resource.Error -> _uiEvent.emit(PremiumUiEvent.Failed(result.error.code))
                is Resource.Loading -> Unit
            }
        }
    }

    fun restore() {
        if (_state.value.isProcessing) return
        _state.update { it.copy(isProcessing = true) }
        viewModelScope.launch {
            val result = restorePurchases()
            _state.update { it.copy(isProcessing = false) }
            when (result) {
                is Resource.Success -> _uiEvent.emit(PremiumUiEvent.RestoreFinished(result.data!!.entitlement.isPro))
                is Resource.Error -> _uiEvent.emit(PremiumUiEvent.Failed(result.error.code))
                is Resource.Loading -> Unit
            }
        }
    }

    private companion object {
        val PLAN_ORDER = listOf(ProductKind.PRO_MONTHLY, ProductKind.PRO_YEARLY, ProductKind.PRO_LIFETIME)
        val PACK_ORDER = listOf(ProductKind.HINTS_15, ProductKind.HINTS_60)
    }
}
