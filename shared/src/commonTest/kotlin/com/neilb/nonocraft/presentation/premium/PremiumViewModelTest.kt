package com.neilb.nonocraft.presentation.premium

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.model.ProductKind
import com.neilb.nonocraft.domain.model.PurchaseOutcome
import com.neilb.nonocraft.domain.model.PurchaseResult
import com.neilb.nonocraft.domain.model.StoreProduct
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import com.neilb.nonocraft.domain.use_case.monetization.GetStoreProducts
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.domain.use_case.monetization.PurchaseProduct
import com.neilb.nonocraft.domain.use_case.monetization.RestorePurchases
import com.neilb.nonocraft.presentation.library.testSession
import com.neilb.nonocraft.presentation.screens.premium.PremiumUiEvent
import com.neilb.nonocraft.presentation.screens.premium.PremiumViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun product(kind: ProductKind, micros: Long) = StoreProduct(kind.productId, "$micros", micros)

private class FakeStore : MonetizationRepository {
    override val entitlement = MutableStateFlow(Entitlement())
    override val isPro = MutableStateFlow(false)
    var products: Resource<List<StoreProduct>> = Resource.Success(
        // Out of order, as a store may answer.
        listOf(
            product(ProductKind.HINTS_60, 4_990_000), product(ProductKind.PRO_LIFETIME, 49_990_000),
            product(ProductKind.PRO_YEARLY, 24_990_000), product(ProductKind.HINTS_15, 1_990_000),
            product(ProductKind.PRO_MONTHLY, 3_990_000),
        ),
    )
    var result: Resource<PurchaseResult> = Resource.Success(PurchaseResult(PurchaseOutcome.CANCELLED))
    val bought = mutableListOf<String>()
    override fun identify(userId: String?) = Unit
    override suspend fun products() = products
    override suspend fun purchase(productId: String): Resource<PurchaseResult> { bought += productId; return result }
    override suspend fun restore() = result
}

@OptIn(ExperimentalCoroutinesApi::class)
class PremiumViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private suspend fun viewModel(store: FakeStore) = PremiumViewModel(
        GetStoreProducts(store), PurchaseProduct(store), RestorePurchases(store), ObserveEntitlement(store), testSession(loggedIn = true),
    )

    @Test
    fun plansAreOrderedYearlyIsSelectedAndSavingsComeFromPrices() = runTest(dispatcher) {
        val vm = viewModel(FakeStore())
        runCurrent()
        val s = vm.state.value
        assertEquals(listOf(ProductKind.PRO_MONTHLY, ProductKind.PRO_YEARLY, ProductKind.PRO_LIFETIME), s.plans.map { it.kind })
        assertEquals(listOf(ProductKind.HINTS_15, ProductKind.HINTS_60), s.hintPacks.map { it.kind })
        assertEquals(ProductKind.PRO_YEARLY, s.selectedPlan?.kind)
        assertEquals(48, s.yearlySavingsPercent)
    }

    @Test
    fun aStoreErrorShowsAndRetryLoads() = runTest(dispatcher) {
        val store = FakeStore()
        val good = store.products
        store.products = Resource.Error(ErrorCode.STORE_UNAVAILABLE)
        val vm = viewModel(store)
        runCurrent()
        assertEquals(ErrorCode.STORE_UNAVAILABLE, vm.state.value.error)
        assertNull(vm.state.value.selectedProductId)
        store.products = good
        vm.load()
        runCurrent()
        assertNull(vm.state.value.error)
        assertEquals(3, vm.state.value.plans.size)
    }

    @Test
    fun everyPurchaseAndRestoreOutcomeIsReported() = runTest(dispatcher) {
        val store = FakeStore()
        val vm = viewModel(store)
        val events = mutableListOf<PremiumUiEvent>()
        backgroundScope.launch { vm.uiEvent.collect { events += it } }
        runCurrent()

        vm.purchase()
        assertTrue(vm.state.value.isProcessing)
        vm.purchase() // a double tap buys once
        runCurrent()
        assertEquals(listOf(ProductKind.PRO_YEARLY.productId), store.bought)

        store.result = Resource.Success(PurchaseResult(PurchaseOutcome.PENDING))
        vm.purchase(); runCurrent()
        store.result = Resource.Success(PurchaseResult(PurchaseOutcome.PURCHASED, ProductKind.HINTS_15, serverConfirmed = true))
        vm.purchase(ProductKind.HINTS_15.productId); runCurrent()
        assertEquals(ProductKind.HINTS_15.productId, store.bought.last())
        store.result = Resource.Error(ErrorCode.NETWORK)
        vm.purchase(); runCurrent()
        store.result = Resource.Success(PurchaseResult(PurchaseOutcome.PURCHASED, entitlement = Entitlement(isPro = true)))
        vm.restore(); runCurrent()

        assertEquals(
            listOf(
                PremiumUiEvent.PurchaseCancelled, PremiumUiEvent.PurchasePending,
                PremiumUiEvent.PurchaseSuccess(ProductKind.HINTS_15, serverConfirmed = true),
                PremiumUiEvent.Failed(ErrorCode.NETWORK), PremiumUiEvent.RestoreFinished(restoredPro = true),
            ),
            events,
        )
        assertEquals(false, vm.state.value.isProcessing)
    }

    @Test
    fun proFollowsTheEntitlement() = runTest(dispatcher) {
        val store = FakeStore()
        val vm = viewModel(store)
        runCurrent()
        store.isPro.value = true
        runCurrent()
        assertTrue(vm.state.value.isPro)
        store.isPro.value = false // refund or expiry while the screen is open
        runCurrent()
        assertEquals(false, vm.state.value.isPro)
    }
}
